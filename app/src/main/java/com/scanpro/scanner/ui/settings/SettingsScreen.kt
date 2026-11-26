package com.scanpro.scanner.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.TextSnippet
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scanpro.scanner.BuildConfig
import com.scanpro.scanner.data.AccentTone
import com.scanpro.scanner.data.AppSettings
import com.scanpro.scanner.data.FontScale
import com.scanpro.scanner.data.MotionLevel
import com.scanpro.scanner.data.MotionSpeed
import com.scanpro.scanner.data.ScanFilter
import com.scanpro.scanner.data.SettingsStore
import com.scanpro.scanner.data.StartPage
import com.scanpro.scanner.ui.theme.MotionSpec
import com.scanpro.scanner.ui.components.ExperimentalPromptDialog
import com.scanpro.scanner.util.PaperSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val IconBlue = Color(0xFF2563EB)
private val IconGreen = Color(0xFF0F9D58)
private val IconOrange = Color(0xFFD97706)
private val IconPurple = Color(0xFF7C3AED)
private val IconRed = Color(0xFFDC2626)
private val IconSlate = Color(0xFF64748B)

private enum class SettingsPage(val title: String) {
    THEME("主题色"),
    FONT("文字大小"),
    MOTION("动画效果"),
    MOTION_SPEED("动画速度"),
    FILTER("默认滤镜"),
    PAPER("默认纸张"),
    CAPTURE("默认拍摄模式"),
    RECENT("首页最近文档"),
    START("启动页"),
    CACHE("存储与缓存"),
}

private data class SettingOption(
    val label: String,
    val desc: String? = null,
    val swatch: Color? = null,
)

@Composable
fun SettingsScreen(
    onAbout: () -> Unit,
    onMessage: (String) -> Unit,
    onFileImport: (() -> Unit)? = null,
    onDetailChanged: (Boolean) -> Unit = {},
) {
    val setting = SettingsStore.settings
    val updateSetting: (AppSettings) -> Unit = { SettingsStore.save(it) }
    var page by remember { mutableStateOf<SettingsPage?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cacheBytes by remember { mutableLongStateOf(0L) }
    var clearing by remember { mutableStateOf(false) }

    LaunchedEffect(page) { onDetailChanged(page != null) }
    BackHandler(enabled = page != null) { page = null }

    LaunchedEffect(Unit) {
        cacheBytes = withContext(Dispatchers.IO) { cacheSize(context.cacheDir, context.externalCacheDir) }
    }

    val clearCache: () -> Unit = {
        if (!clearing) {
            clearing = true
            scope.launch {
                withContext(Dispatchers.IO) {
                    context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                    context.externalCacheDir?.listFiles()?.forEach { it.deleteRecursively() }
                }
                cacheBytes = withContext(Dispatchers.IO) { cacheSize(context.cacheDir, context.externalCacheDir) }
                clearing = false
                onMessage("缓存已清理")
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = page,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                if (!MotionSpec.enabled) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val shift = MotionSpec.distance
                    if (targetState != null) {
                        (slideInHorizontally(MotionSpec.tweenSpec(260)) { (it * shift / 8).toInt() } + fadeIn(MotionSpec.tweenSpec(200)))
                            .togetherWith(slideOutHorizontally(MotionSpec.tweenSpec(220)) { (-it * shift / 12).toInt() } + fadeOut(MotionSpec.tweenSpec(160)))
                    } else {
                        (slideInHorizontally(MotionSpec.tweenSpec(260)) { (-it * shift / 8).toInt() } + fadeIn(MotionSpec.tweenSpec(200)))
                            .togetherWith(slideOutHorizontally(MotionSpec.tweenSpec(220)) { (it * shift / 12).toInt() } + fadeOut(MotionSpec.tweenSpec(160)))
                    }
                }
            },
            label = "settings_page",
        ) { target ->
            if (target == null) {
                SettingsRoot(
                    draft = setting,
                    cacheBytes = cacheBytes,
                    onOpenPage = { page = it },
                    onDraft = updateSetting,
                    onAbout = onAbout,
                    onFileImport = onFileImport,
                )
            } else if (target == SettingsPage.CACHE) {
                CacheDetail(
                    cacheBytes = cacheBytes,
                    clearing = clearing,
                    onBack = { page = null },
                    onClear = clearCache,
                )
            } else {
                SettingsDetail(
                    page = target,
                    draft = setting,
                    onBack = { page = null },
                    onDraft = updateSetting,
                )
            }
        }
    }
}

@Composable
private fun SettingsRoot(
    draft: AppSettings,
    cacheBytes: Long,
    onOpenPage: (SettingsPage) -> Unit,
    onDraft: (AppSettings) -> Unit,
    onAbout: () -> Unit,
    onFileImport: (() -> Unit)?,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Column {
                Text("设置", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(
                    "外观、扫描默认值、相机与存储",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SettingsGroup("外观") {
                SettingsRow(
                    icon = Icons.Outlined.Palette,
                    iconTint = IconPurple,
                    title = "主题色",
                    value = draft.accent.label,
                    onClick = { onOpenPage(SettingsPage.THEME) },
                    showDivider = true,
                )
                SettingsRow(
                    icon = Icons.Outlined.TextFields,
                    iconTint = IconBlue,
                    title = "文字大小",
                    value = draft.fontSize.label,
                    onClick = { onOpenPage(SettingsPage.FONT) },
                    showDivider = true,
                )
                SettingsRow(
                    icon = Icons.Outlined.Animation,
                    iconTint = IconOrange,
                    title = "动画效果",
                    subtitle = draft.motionLevel.desc,
                    value = draft.motionLevel.label,
                    onClick = { onOpenPage(SettingsPage.MOTION) },
                    showDivider = true,
                )
                SettingsRow(
                    icon = Icons.Outlined.Speed,
                    iconTint = IconBlue,
                    title = "动画速度",
                    subtitle = "转场和反馈的持续时间",
                    value = draft.motionSpeed.label,
                    onClick = { onOpenPage(SettingsPage.MOTION_SPEED) },
                    showDivider = true,
                )
                SettingsRow(
                    icon = Icons.Outlined.Folder,
                    iconTint = IconGreen,
                    title = "首页最近文档",
                    value = "${draft.recentCount} 份",
                    onClick = { onOpenPage(SettingsPage.RECENT) },
                    showDivider = false,
                )
            }
        }

        item {
            SettingsGroup("扫描") {
                SettingsRow(
                    icon = Icons.Outlined.Tune,
                    iconTint = IconBlue,
                    title = "默认滤镜",
                    value = draft.defaultFilter.label,
                    onClick = { onOpenPage(SettingsPage.FILTER) },
                    showDivider = true,
                )
                SettingsRow(
                    icon = Icons.AutoMirrored.Outlined.TextSnippet,
                    iconTint = IconGreen,
                    title = "默认纸张",
                    value = draft.defaultPaper.label,
                    onClick = { onOpenPage(SettingsPage.PAPER) },
                    showDivider = true,
                )
                SettingsRow(
                    icon = Icons.Outlined.CameraAlt,
                    iconTint = IconOrange,
                    title = "默认拍摄模式",
                    value = if (draft.defaultBatch) "连拍" else "单张",
                    onClick = { onOpenPage(SettingsPage.CAPTURE) },
                    showDivider = true,
                )
                SettingsRow(
                    icon = Icons.Outlined.Image,
                    iconTint = IconPurple,
                    title = "PDF 默认加水印",
                    onClick = { onDraft(draft.copy(watermark = !draft.watermark)) },
                    trailing = {
                        Switch(
                            checked = draft.watermark,
                            onCheckedChange = { onDraft(draft.copy(watermark = it)) },
                        )
                    },
                    showDivider = true,
                )
                SettingsRow(
                    icon = Icons.Outlined.DocumentScanner,
                    iconTint = IconRed,
                    title = "证件模式",
                    onClick = { onDraft(draft.copy(idCard = !draft.idCard)) },
                    trailing = {
                        Switch(
                            checked = draft.idCard,
                            onCheckedChange = { onDraft(draft.copy(idCard = it)) },
                        )
                    },
                    showDivider = false,
                )
            }
        }

        item {
            SettingsGroup("实验功能") {
                SettingsRow(
                    icon = Icons.Outlined.TextFields,
                    iconTint = IconBlue,
                    title = "去手写提示",
                    subtitle = "选滤镜前说明效果限制",
                    onClick = { onDraft(draft.copy(warnHandwriting = !draft.warnHandwriting)) },
                    trailing = {
                        Switch(
                            checked = draft.warnHandwriting,
                            onCheckedChange = { onDraft(draft.copy(warnHandwriting = it)) },
                        )
                    },
                    showDivider = true,
                )
                SettingsRow(
                    icon = Icons.AutoMirrored.Outlined.TextSnippet,
                    iconTint = IconGreen,
                    title = "试卷重排 PDF 提示",
                    subtitle = "导出前说明排版限制",
                    onClick = { onDraft(draft.copy(warnExamReflow = !draft.warnExamReflow)) },
                    trailing = {
                        Switch(
                            checked = draft.warnExamReflow,
                            onCheckedChange = { onDraft(draft.copy(warnExamReflow = it)) },
                        )
                    },
                    showDivider = false,
                )
            }
        }

        item {
            SettingsGroup("相机") {
                SettingsRow(
                    icon = Icons.Outlined.FilterNone,
                    iconTint = IconBlue,
                    title = "九宫格辅助线",
                    onClick = { onDraft(draft.copy(cameraGrid = !draft.cameraGrid)) },
                    trailing = {
                        Switch(
                            checked = draft.cameraGrid,
                            onCheckedChange = { onDraft(draft.copy(cameraGrid = it)) },
                        )
                    },
                    showDivider = true,
                )
                SettingsRow(
                    icon = Icons.Outlined.PlayArrow,
                    iconTint = IconOrange,
                    title = "拍摄时屏幕常亮",
                    onClick = { onDraft(draft.copy(keepScreenOn = !draft.keepScreenOn)) },
                    trailing = {
                        Switch(
                            checked = draft.keepScreenOn,
                            onCheckedChange = { onDraft(draft.copy(keepScreenOn = it)) },
                        )
                    },
                    showDivider = false,
                )
            }
        }

        item {
            SettingsGroup("启动") {
                SettingsRow(
                    icon = Icons.Outlined.PlayArrow,
                    iconTint = IconGreen,
                    title = "启动页",
                    value = draft.startPage.label,
                    onClick = { onOpenPage(SettingsPage.START) },
                    showDivider = true,
                )
                SettingsRow(
                    icon = Icons.Outlined.CameraAlt,
                    iconTint = IconBlue,
                    title = "启动直接进相机",
                    onClick = { onDraft(draft.copy(startInCamera = !draft.startInCamera)) },
                    trailing = {
                        Switch(
                            checked = draft.startInCamera,
                            onCheckedChange = { onDraft(draft.copy(startInCamera = it)) },
                        )
                    },
                    showDivider = false,
                )
            }
        }

        item {
            SettingsGroup("存储") {
                if (onFileImport != null) {
                    SettingsRow(
                        icon = Icons.Outlined.PhotoLibrary,
                        iconTint = IconBlue,
                        title = "从文件导入",
                        subtitle = "支持 PDF、JPG、PNG",
                        onClick = onFileImport,
                        showDivider = true,
                    )
                }
                SettingsRow(
                    icon = Icons.Outlined.Delete,
                    iconTint = IconOrange,
                    title = "存储与缓存",
                    subtitle = "查看占用并清理临时文件",
                    value = formatBytes(cacheBytes),
                    onClick = { onOpenPage(SettingsPage.CACHE) },
                    showDivider = true,
                )
                SettingsRow(
                    icon = Icons.Outlined.Folder,
                    iconTint = IconGreen,
                    title = "文档保存位置",
                    value = "仅本机",
                    showDivider = false,
                )
            }
        }

        item {
            SettingsGroup("关于") {
                SettingsRow(
                    icon = Icons.Outlined.Info,
                    iconTint = IconSlate,
                    title = "关于扫描王",
                    subtitle = "Damian2012 制作",
                    onClick = onAbout,
                    showDivider = true,
                )
                SettingsRow(
                    icon = Icons.AutoMirrored.Outlined.TextSnippet,
                    iconTint = IconGreen,
                    title = "当前版本",
                    value = "v${BuildConfig.VERSION_NAME}",
                    showDivider = false,
                )
            }
        }
    }
}

@Composable
private fun SettingsDetail(
    page: SettingsPage,
    draft: AppSettings,
    onBack: () -> Unit,
    onDraft: (AppSettings) -> Unit,
) {
    val options: List<SettingOption>
    val selected: Int
    var handwritingPromptOpen by remember { mutableStateOf(false) }
    when (page) {
        SettingsPage.THEME -> {
            options = AccentTone.entries.map {
                SettingOption(it.label, swatch = Color(it.primary))
            }
            selected = AccentTone.entries.indexOf(draft.accent)
        }
        SettingsPage.FONT -> {
            options = FontScale.entries.map {
                SettingOption(it.label, "界面文字比例 ${(it.scale * 100).toInt()}%")
            }
            selected = FontScale.entries.indexOf(draft.fontSize)
        }
        SettingsPage.MOTION -> {
            options = MotionLevel.entries.map { SettingOption(it.label, it.desc) }
            selected = MotionLevel.entries.indexOf(draft.motionLevel)
        }
        SettingsPage.MOTION_SPEED -> {
            options = MotionSpeed.entries.map { SettingOption(it.label, it.desc) }
            selected = MotionSpeed.entries.indexOf(draft.motionSpeed)
        }
        SettingsPage.FILTER -> {
            options = ScanFilter.entries.map { SettingOption(it.label) }
            selected = ScanFilter.entries.indexOf(draft.defaultFilter)
        }
        SettingsPage.PAPER -> {
            options = PaperSize.entries.map { paper ->
                SettingOption(
                    paper.label,
                    when (paper) {
                        PaperSize.A4 -> "210 × 297 mm"
                        PaperSize.A5 -> "148 × 210 mm"
                        PaperSize.LETTER -> "216 × 279 mm"
                    },
                )
            }
            selected = PaperSize.entries.indexOf(draft.defaultPaper)
        }
        SettingsPage.CAPTURE -> {
            options = listOf(
                SettingOption("单张拍摄", "拍一张后进入裁边确认"),
                SettingOption("连续拍摄", "连续快门，拍完统一处理"),
            )
            selected = if (draft.defaultBatch) 1 else 0
        }
        SettingsPage.RECENT -> {
            options = listOf(3, 6, 10).map { SettingOption("$it 份", "首页展示最近 $it 份文档") }
            selected = listOf(3, 6, 10).indexOf(draft.recentCount).coerceAtLeast(0)
        }
        SettingsPage.START -> {
            options = StartPage.entries.map { SettingOption(it.label) }
            selected = StartPage.entries.indexOf(draft.startPage)
        }
        SettingsPage.CACHE -> {
            options = emptyList()
            selected = 0
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
            }
            Spacer(Modifier.width(4.dp))
            Text(page.title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(
                "修改即保存",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 18.dp),
        ) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = Color.White,
                ) {
                    Column {
                        options.forEachIndexed { index, option ->
                            OptionRow(
                                option = option,
                                selected = index == selected,
                                showDivider = index != options.lastIndex,
                                onClick = {
                                    val updated = when (page) {
                                        SettingsPage.THEME -> draft.copy(accent = AccentTone.entries[index])
                                        SettingsPage.FONT -> draft.copy(fontSize = FontScale.entries[index])
                                        SettingsPage.MOTION -> draft.copy(motionLevel = MotionLevel.entries[index])
                                        SettingsPage.MOTION_SPEED -> draft.copy(motionSpeed = MotionSpeed.entries[index])
                                        SettingsPage.FILTER -> draft.copy(defaultFilter = ScanFilter.entries[index])
                                        SettingsPage.PAPER -> draft.copy(defaultPaper = PaperSize.entries[index])
                                        SettingsPage.CAPTURE -> draft.copy(defaultBatch = index == 1)
                                        SettingsPage.RECENT -> draft.copy(recentCount = listOf(3, 6, 10)[index])
                                        SettingsPage.START -> draft.copy(startPage = StartPage.entries[index])
                                        SettingsPage.CACHE -> draft
                                    }
                                    if (page == SettingsPage.FILTER &&
                                        ScanFilter.entries[index] == ScanFilter.HANDWRITING &&
                                        SettingsStore.settings.warnHandwriting
                                    ) {
                                        handwritingPromptOpen = true
                                    } else {
                                        onDraft(updated)
                                    }
                                },
                            )
                        }
                    }
                }
            }
            if (page == SettingsPage.FONT) {
                item {
                    Text(
                        "预览：扫描王，本地处理不上传",
                        fontSize = (16 * draft.fontSize.scale).sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp, top = 16.dp),
                    )
                }
            }
        }
    }

    if (handwritingPromptOpen) {
        ExperimentalPromptDialog(
            title = "实验功能：去手写",
            message = "这个滤镜还在实验阶段，蓝红笔迹和浅铅笔通常能去掉，重黑笔迹可能保留。默认滤镜会先设为「去手写」。",
            onCancel = { handwritingPromptOpen = false },
            onContinue = { dontShowAgain ->
                val current = SettingsStore.settings
                val updated = current.copy(
                    defaultFilter = ScanFilter.HANDWRITING,
                    warnHandwriting = if (dontShowAgain) false else current.warnHandwriting,
                )
                handwritingPromptOpen = false
                onDraft(updated)
            },
        )
    }
}

@Composable
private fun OptionRow(
    option: SettingOption,
    selected: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    val rowColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.07f) else Color.Transparent,
        animationSpec = MotionSpec.tweenSpec(180),
        label = "option_row",
    )
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(rowColor)
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (option.swatch != null) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .background(option.swatch, CircleShape),
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(option.label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                if (option.desc != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        option.desc,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            RadioButton(selected = selected, onClick = null)
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = if (option.swatch != null) 56.dp else 14.dp, end = 14.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            )
        }
    }
}

@Composable
private fun CacheDetail(
    cacheBytes: Long,
    clearing: Boolean,
    onBack: () -> Unit,
    onClear: () -> Unit,
) {
    val context = LocalContext.current
    var usage by remember { mutableStateOf<CacheUsage?>(null) }

    LaunchedEffect(cacheBytes) {
        usage = withContext(Dispatchers.IO) { inspectCache(context.cacheDir, context.externalCacheDir) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
            }
            Spacer(Modifier.width(4.dp))
            Text("存储与缓存", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = Color.White,
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            "临时缓存占用",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            formatBytes(cacheBytes),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(12.dp))
                        val parts = listOf(
                            (usage?.capture ?: 0L) to IconPurple,
                            (usage?.imports ?: 0L) to IconBlue,
                            (usage?.working ?: 0L) to IconGreen,
                            (usage?.exports ?: 0L) to IconOrange,
                            (usage?.other ?: 0L) to IconSlate,
                        ).filter { it.first > 0L }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                        ) {
                            if (parts.isEmpty()) {
                                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
                            } else {
                                Row(Modifier.fillMaxSize()) {
                                    parts.forEach { (bytes, color) ->
                                        Box(
                                            modifier = Modifier
                                                .weight(bytes.toFloat())
                                                .fillMaxHeight()
                                                .background(color),
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "缓存为拍摄、导入、处理时产生的临时文件，文档原图不受影响。",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                SettingsGroup("占用明细") {
                    CacheRow("拍摄临时图片", usage?.capture ?: 0L, showDivider = true)
                    CacheRow("导入与转换临时文件", usage?.imports ?: 0L, showDivider = true)
                    CacheRow("裁边与滤镜中间文件", usage?.working ?: 0L, showDivider = true)
                    CacheRow("PDF / 导出临时文件", usage?.exports ?: 0L, showDivider = true)
                    CacheRow("其他缓存", usage?.other ?: 0L, showDivider = false)
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                ) {
                    Text(
                        "清理只删除上面这些临时文件，不会删除你的文档、页面原图和导出到「下载/ScanPro」的文件。",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            item {
                Button(
                    onClick = onClear,
                    enabled = !clearing && cacheBytes > 0,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    if (clearing) {
                        com.scanpro.scanner.ui.components.LoadingIndicator(size = 18.dp)
                    } else {
                        Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(if (clearing) "正在清理" else "清理全部缓存")
                }
            }
        }
    }
}

@Composable
private fun CacheRow(label: String, bytes: Long, showDivider: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(formatBytes(bytes), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (showDivider) {
        HorizontalDivider(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        )
    }
}

private data class CacheUsage(
    val capture: Long,
    val imports: Long,
    val working: Long,
    val exports: Long,
    val other: Long,
) {
    val total: Long get() = capture + imports + working + exports + other
}

private fun inspectCache(vararg dirs: File?): CacheUsage {
    var capture = 0L
    var imports = 0L
    var working = 0L
    var exports = 0L
    var other = 0L
    dirs.filterNotNull().forEach { dir ->
        if (!dir.exists()) return@forEach
        dir.walkTopDown().filter { it.isFile }.forEach { file ->
            val length = runCatching { file.length() }.getOrDefault(0L)
            when {
                file.name.startsWith("cap_") || file.name.startsWith("capture") -> capture += length
                file.name.startsWith("gal_") || file.name.startsWith("import_") -> imports += length
                file.name.startsWith("work_") || file.name.startsWith("filter_") -> working += length
                file.name.startsWith("export_") || file.extension.equals("pdf", true) -> exports += length
                else -> other += length
            }
        }
    }
    return CacheUsage(capture, imports, working, exports, other)
}

@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = Color.White,
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showDivider: Boolean,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val rowBg by animateColorAsState(
        targetValue = if (pressed) MaterialTheme.colorScheme.primary.copy(alpha = 0.06f) else Color.Transparent,
        animationSpec = MotionSpec.tweenSpec(120),
        label = "setting_row_press",
    )
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(rowBg)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                            onClick = onClick,
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = iconTint.copy(alpha = 0.12f),
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(21.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (trailing != null) {
                trailing()
            } else {
                if (value != null) {
                    AnimatedContent(
                        targetState = value,
                        transitionSpec = {
                            fadeIn(MotionSpec.tweenSpec(180)) togetherWith fadeOut(MotionSpec.tweenSpec(120))
                        },
                        label = "setting_value",
                    ) { shownValue ->
                        Text(
                            shownValue,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }
                if (onClick != null) {
                    Icon(
                        Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 64.dp, end = 14.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            )
        }
    }
}

private fun cacheSize(vararg dirs: File?): Long = dirs.sumOf { dir ->
    runCatching {
        if (dir == null || !dir.exists()) 0L
        else dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }.getOrDefault(0L)
}

private fun formatBytes(bytes: Long): String = when {
    bytes <= 0L -> "0 B"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.CHINA, "%.1f KB", bytes / 1024.0)
    bytes < 1024L * 1024L * 1024L -> String.format(Locale.CHINA, "%.1f MB", bytes / (1024.0 * 1024.0))
    else -> String.format(Locale.CHINA, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}
