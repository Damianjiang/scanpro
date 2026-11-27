package com.scanpro.scanner.ui.welcome

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TextSnippet
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.scanpro.scanner.R
import com.scanpro.scanner.ui.components.LightSystemBars
import com.scanpro.scanner.ui.components.LoadingPill
import com.scanpro.scanner.ui.settings.LegalAssets
import com.scanpro.scanner.ui.settings.LegalDoc
import com.scanpro.scanner.ui.theme.MotionSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun WelcomeFlow(onFinish: () -> Unit) {
    LightSystemBars()
    var step by remember { mutableIntStateOf(0) }

    BackHandler(enabled = step > 0) { step -= 1 }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                    ),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
        ) {
            AnimatedContent(
                targetState = step,
                modifier = Modifier.fillMaxWidth().weight(1f),
                transitionSpec = {
                    if (!MotionSpec.enabled) {
                        androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                    } else {
                        (
                            fadeIn(MotionSpec.tweenSpec(260)) +
                                slideInHorizontally(MotionSpec.tweenSpec(320)) { (it * MotionSpec.distance / 8).toInt() }
                            ).togetherWith(
                            fadeOut(MotionSpec.tweenSpec(160)) +
                                slideOutHorizontally(MotionSpec.tweenSpec(220)) { (-it * MotionSpec.distance / 10).toInt() },
                        )
                    }
                },
                label = "welcome_step",
            ) { current ->
                when (current) {
                    0 -> WelcomeStart(onNext = { step = 1 })
                    1 -> LegalStep(onAgree = { step = 2 })
                    2 -> PermissionStep(onContinue = { step = 3 })
                    else -> ReadyStep(onFinish = onFinish)
                }
            }

            Spacer(Modifier.height(8.dp))
            StepDots(step)
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun WelcomeStart(onNext: () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = MotionSpec.tweenSpec(500),
        label = "welcome_alpha",
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(136.dp)
                .graphicsLayer { this.alpha = alpha },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground_new),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(104.dp),
                )
            }
        }
        Spacer(Modifier.height(30.dp))
        Text(
            "扫描王",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "本地处理，不上传",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(52.dp))
        PrimaryWelcomeButton("下一步", onClick = onNext)
    }
}

@Composable
private fun LegalStep(onAgree: () -> Unit) {
    val context = LocalContext.current
    val scroll = rememberScrollState()
    var countdown by remember { mutableIntStateOf(3) }
    var legalText by remember { mutableStateOf<String?>(null) }
    var legalFailed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    val atEnd by remember { derivedStateOf { scroll.maxValue > 0 && scroll.value >= scroll.maxValue - 8 } }
    val canAgree = countdown <= 0 && atEnd && legalText != null

    LaunchedEffect(Unit) {
        while (countdown > 0) {
            delay(1000)
            countdown -= 1
        }
    }

    LaunchedEffect(reload) {
        legalText = withContext(Dispatchers.IO) {
            LegalAssets.read(context, LegalDoc.TERMS, LegalDoc.PRIVACY)
        }
        legalFailed = legalText == null
    }

    Column(modifier = Modifier.fillMaxSize().padding(top = 22.dp)) {
        Spacer(Modifier.height(14.dp))
        Text(
            "使用条款与隐私",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "以下内容与「关于」页中的用户协议、隐私政策一致。",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))

        Surface(
            modifier = Modifier.fillMaxWidth().weight(1f),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
        ) {
            when {
                legalFailed -> Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "条款读取失败",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "请重试，未读到条款前不能继续。",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = { reload += 1 }) {
                        Text("重新读取")
                    }
                }

                legalText == null -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingPill("正在读取条款")
                }

                else -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scroll)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    Text(
                        legalText.orEmpty(),
                        fontSize = 12.5.sp,
                        lineHeight = 21.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Button(
            onClick = onAgree,
            enabled = canAgree,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        ) {
            Text(
                when {
                    legalFailed -> "条款读取失败"
                    legalText == null -> "正在读取条款"
                    countdown > 0 -> "请阅读，${countdown} 秒后继续"
                    !atEnd -> "滑到条款底部继续"
                    else -> "同意并继续"
                },
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private data class PermissionState(
    val camera: Boolean,
    val storage: Boolean,
    val needsStorage: Boolean,
) {
    val ready: Boolean get() = camera && (!needsStorage || storage)
}

@Composable
private fun PermissionStep(onContinue: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshTick by remember { mutableIntStateOf(0) }
    val state = remember(refreshTick) {
        PermissionState(
            camera = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
            storage = Build.VERSION.SDK_INT > Build.VERSION_CODES.P ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED,
            needsStorage = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P,
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refreshTick += 1
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick += 1
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(modifier = Modifier.fillMaxSize().padding(top = 22.dp)) {
        Text("权限", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(16.dp))

        PermissionRow(
            icon = Icons.Outlined.CameraAlt,
            title = "相机",
            desc = "拍照和扫描",
            status = state.camera,
            optional = false,
        )
        Spacer(Modifier.height(10.dp))
        PermissionRow(
            icon = Icons.Outlined.Folder,
            title = "存储",
            desc = if (state.needsStorage) "保存导出文件" else "由系统媒体库处理",
            status = if (state.needsStorage) state.storage else null,
            optional = true,
        )

        Spacer(Modifier.weight(1f))

        Button(
            onClick = {
                if (state.ready) {
                    onContinue()
                } else {
                    val permissions = buildList {
                        if (!state.camera) add(Manifest.permission.CAMERA)
                        if (state.needsStorage && !state.storage) add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    }
                    if (permissions.isNotEmpty()) launcher.launch(permissions.toTypedArray()) else onContinue()
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        ) {
            Text(if (state.ready) "下一步" else "申请权限", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(4.dp))
        TextButton(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().height(44.dp),
        ) {
            Text("忽略并继续", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    desc: String,
    status: Boolean?,
    optional: Boolean,
    neutralLabel: String = "无需申请",
) {
    val statusColor = when (status) {
        true -> Color(0xFF0C8F70)
        false -> Color(0xFFC27A12)
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val label = when (status) {
        true -> "已允许"
        false -> "未允许"
        null -> neutralLabel
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                    if (optional) {
                        Spacer(Modifier.width(6.dp))
                        Text("可选", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(desc, fontSize = 11.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = statusColor.copy(alpha = 0.1f),
            ) {
                Text(
                    label,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    fontSize = 10.sp,
                    color = statusColor,
                )
            }
        }
    }
}

@Composable
private fun ReadyStep(onFinish: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(top = 16.dp)) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        ) {
            Text(
                "开始扫描",
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(20.dp))

            ScanPreview()

            Spacer(Modifier.height(16.dp))
            Text(
                "裁边、识别和导出都在本机完成。",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))

            ReadyFeature(
                icon = Icons.Outlined.AutoFixHigh,
                title = "自动裁边与增强",
                desc = "纸张歪了也能拉正，去阴影和底灰",
            )
            ReadyFeature(
                icon = Icons.AutoMirrored.Outlined.TextSnippet,
                title = "本地文字识别",
                desc = "中文印刷体离线识别，可复制和搜索",
            )
            ReadyFeature(
                icon = Icons.Outlined.PictureAsPdf,
                title = "PDF 和 Word",
                desc = "导出 PDF、Word、PNG，也能拼长图",
            )
            ReadyFeature(
                icon = Icons.Outlined.CheckCircle,
                title = "试卷清晰",
                desc = "试卷模式压平底灰，文字更实",
            )
            Spacer(Modifier.height(12.dp))
        }

        PrimaryWelcomeButton("开始使用", onClick = onFinish)
    }
}

@Composable
private fun ReadyFeature(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    desc: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
            modifier = Modifier.size(38.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(2.dp))
            Text(desc, fontSize = 11.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ScanPreview() {
    Box(
        modifier = Modifier.fillMaxWidth().height(196.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(244.dp)
                .height(176.dp)
                .graphicsLayer {
                    rotationZ = -5f
                    alpha = 0.35f
                }
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)),
        )
        Surface(
            modifier = Modifier.width(250.dp).height(178.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp,
        ) {
            Box {
                Column(modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 26.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.52f)
                            .height(8.dp)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f), RoundedCornerShape(3.dp)),
                    )
                    Spacer(Modifier.height(14.dp))
                    repeat(5) { index ->
                        Box(
                            Modifier
                                .fillMaxWidth(if (index == 4) 0.68f else 0.9f)
                                .height(4.dp)
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(2.dp)),
                        )
                        Spacer(Modifier.height(9.dp))
                    }
                }
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 2.dp.toPx()
                    val inset = 9.dp.toPx()
                    val arm = 18.dp.toPx()
                    val color = Color(0xFF008F76)
                    drawLine(color, Offset(inset, inset), Offset(inset + arm, inset), stroke)
                    drawLine(color, Offset(inset, inset), Offset(inset, inset + arm), stroke)
                    drawLine(color, Offset(size.width - inset, inset), Offset(size.width - inset - arm, inset), stroke)
                    drawLine(color, Offset(size.width - inset, inset), Offset(size.width - inset, inset + arm), stroke)
                    drawLine(color, Offset(inset, size.height - inset), Offset(inset + arm, size.height - inset), stroke)
                    drawLine(color, Offset(inset, size.height - inset), Offset(inset, size.height - inset - arm), stroke)
                    drawLine(color, Offset(size.width - inset, size.height - inset), Offset(size.width - inset - arm, size.height - inset), stroke)
                    drawLine(color, Offset(size.width - inset, size.height - inset), Offset(size.width - inset, size.height - inset - arm), stroke)
                    drawLine(
                        color.copy(alpha = 0.28f),
                        Offset(12.dp.toPx(), size.height * 0.56f),
                        Offset(size.width - 12.dp.toPx(), size.height * 0.56f),
                        3.dp.toPx(),
                    )
                }
            }
        }
    }
}

@Composable
private fun PrimaryWelcomeButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(15.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StepDots(step: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(4) { index ->
            val color by animateColorAsState(
                if (index == step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                animationSpec = MotionSpec.tweenSpec(180),
                label = "step_dot",
            )
            val dotWidth by animateDpAsState(
                targetValue = if (index == step) 20.dp else 7.dp,
                animationSpec = MotionSpec.tweenSpec(220),
                label = "step_dot_width",
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .size(width = dotWidth, height = 7.dp)
                    .background(color, CircleShape),
            )
        }
    }
}
