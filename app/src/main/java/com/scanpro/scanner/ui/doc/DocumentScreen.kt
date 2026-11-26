package com.scanpro.scanner.ui.doc

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.automirrored.outlined.TextSnippet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.scanpro.scanner.data.DocumentStore
import com.scanpro.scanner.data.ScanDoc
import com.scanpro.scanner.data.ScanFilter
import com.scanpro.scanner.data.ScanPage
import com.scanpro.scanner.data.SettingsStore
import com.scanpro.scanner.ui.MainViewModel
import com.scanpro.scanner.ui.components.ConfirmDialog
import com.scanpro.scanner.ui.components.ExperimentalPromptDialog
import com.scanpro.scanner.ui.components.ExportFeedback
import com.scanpro.scanner.ui.components.ExportResultDialog
import com.scanpro.scanner.ui.components.LoadingOverlay
import com.scanpro.scanner.ui.components.LocalImage
import com.scanpro.scanner.ui.components.formatDate
import com.scanpro.scanner.ui.components.formatSize
import com.scanpro.scanner.ui.nav.Routes
import com.scanpro.scanner.ui.theme.MotionSpec
import com.scanpro.scanner.util.MediaExporter
import com.scanpro.scanner.util.PaperSize
import com.scanpro.scanner.util.PdfExporter
import kotlinx.coroutines.launch
import java.io.File

private sealed interface DocSheet {
    data object None : DocSheet
    data object Add : DocSheet
    data object Pdf : DocSheet
    data object Images : DocSheet
    data object More : DocSheet
    data class PageMenu(val pageId: String, val index: Int) : DocSheet
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DocumentScreen(vm: MainViewModel, nav: NavController, docId: String) {
    val docs by vm.docs.collectAsStateWithLifecycle()
    val doc = docs.firstOrNull { it.id == docId }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var sheet by remember { mutableStateOf<DocSheet>(DocSheet.None) }
    var menuOpen by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var deleteOpen by remember { mutableStateOf(false) }
    var deletePageId by remember { mutableStateOf<String?>(null) }
    var viewingPageId by remember { mutableStateOf<String?>(null) }
    var paper by remember { mutableStateOf(SettingsStore.settings.defaultPaper) }
    var watermark by remember { mutableStateOf(SettingsStore.settings.watermark) }
    var idCardMode by remember { mutableStateOf(SettingsStore.settings.idCard) }
    var filterAllOpen by remember { mutableStateOf(false) }
    var allFilter by remember { mutableStateOf(ScanFilter.ENHANCE) }
    var exportFeedback by remember { mutableStateOf<ExportFeedback?>(null) }
    var examPromptOpen by remember { mutableStateOf(false) }
    var globalHandwritingPromptOpen by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.isAppearanceLightStatusBars = false
        onDispose { }
    }

    if (doc == null) {
        Scaffold(topBar = {
            Surface(color = MaterialTheme.colorScheme.primary) {
                Row(
                    modifier = Modifier.fillMaxWidth().statusBarsPadding().height(56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = Color.White)
                    }
                    Text("文档", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("文档不存在或已删除", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    val addPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(30),
    ) { uris ->
        if (uris.isNotEmpty()) {
            vm.importImages(uris, docId) { id ->
                scope.launch {
                    snackbar.showSnackbar(if (id != null) "已添加页面" else "导入失败")
                }
            }
        }
    }

    fun fileSavedMessage(label: String, uri: Uri, folder: String): String {
        val name = MediaExporter.displayName(context, uri)
        return buildString {
            append(label)
            append("\n位置：").append(folder)
            if (!name.isNullOrBlank()) append("\n文件名：").append(name)
        }
    }

    fun imagesSavedMessage(label: String, uris: List<Uri>): String {
        val firstName = uris.firstOrNull()?.let { MediaExporter.displayName(context, it) }
        return buildString {
            append(label)
            append("\n位置：相册 Pictures/ScanPro")
            append("\n数量：").append(uris.size).append(" 张")
            if (!firstName.isNullOrBlank()) append("\n文件名：").append(firstName).append(" 等")
        }
    }

    fun doExportText() {
        val text = doc.pages.mapNotNull { it.ocrText?.takeIf { t -> t.isNotBlank() } }.joinToString("\n\n")
        if (text.isBlank()) {
            exportFeedback = ExportFeedback("导出 TXT 失败", "还没有识别到文字，请先点「识别」完成 OCR。")
            return
        }
        scope.launch {
            val uri = vm.exportText(docId, text)
            exportFeedback = if (uri == null) {
                ExportFeedback("导出 TXT 失败", "文件没有写入成功，请稍后重试。")
            } else {
                ExportFeedback(
                    title = "TXT 导出成功",
                    message = fileSavedMessage("TXT 已保存", uri, "下载/ScanPro"),
                    shareUri = uri,
                    mime = "text/plain",
                )
            }
        }
    }

    fun doExamReflow() {
        scope.launch {
            val uri = vm.exportExamReflow(docId)
            exportFeedback = if (uri == null) {
                ExportFeedback("试卷重排失败", "没有识别到文字，或文字版 PDF 生成失败。")
            } else {
                ExportFeedback(
                    title = "试卷重排导出成功",
                    message = fileSavedMessage("文字版 PDF 已保存", uri, "下载/ScanPro"),
                    shareUri = uri,
                    mime = "application/pdf",
                )
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.primary) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(54.dp).padding(end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { nav.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                doc.name,
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${doc.pageCount} 页，${formatDate(doc.updatedAt)}",
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 10.sp,
                            )
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "更多", tint = Color.White)
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("重命名") },
                                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                    onClick = { menuOpen = false; renameOpen = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("删除") },
                                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                                    onClick = { menuOpen = false; deleteOpen = true },
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HeaderPill("${doc.pageCount} 页")
                        HeaderPill(formatSize(DocumentStore.docSizeBytes(doc)))
                        HeaderPill("本地")
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        },
        bottomBar = {
            DocActionBar(
                onAdd = { sheet = DocSheet.Add },
                onOcr = { nav.navigate(Routes.ocr(docId)) },
                onPdf = { sheet = DocSheet.Pdf },
                onImages = { sheet = DocSheet.Images },
                onMore = { sheet = DocSheet.More },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (doc.pages.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.DocumentScanner,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("还没有页面", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "点「添加」拍照，或直接连拍",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(doc.pages, key = { _, p -> p.id }) { index, page ->
                        PageCard(
                            docId = docId,
                            page = page,
                            index = index,
                            modifier = Modifier.animateItem(
                                fadeInSpec = MotionSpec.tweenSpec(180),
                                placementSpec = MotionSpec.offsetSpec(220),
                                fadeOutSpec = MotionSpec.tweenSpec(140),
                            ),
                            onClick = { viewingPageId = page.id },
                            onLongClick = { sheet = DocSheet.PageMenu(page.id, index) },
                        )
                    }
                }
            }
        }
    }

    when (val s = sheet) {
        DocSheet.None -> Unit

        DocSheet.Add -> ModalBottomSheet(onDismissRequest = { sheet = DocSheet.None }) {
            Column(Modifier.padding(bottom = 28.dp)) {
                Text(
                    "添加页面",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
                HorizontalDivider()
                SheetRow(Icons.Outlined.PhotoCamera, "拍照 / 连拍") {
                    sheet = DocSheet.None
                    vm.resetScan(docId)
                    nav.navigate(Routes.CAMERA)
                }
                SheetRow(Icons.Outlined.PhotoLibrary, "从相册导入") {
                    sheet = DocSheet.None
                    addPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            }
        }

        DocSheet.Pdf -> ModalBottomSheet(onDismissRequest = { sheet = DocSheet.None }) {
            Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 28.dp)) {
                Text("导出 PDF", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(14.dp))
                Text("纸张", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaperSize.entries.forEach { p ->
                        FilterChip(selected = paper == p, onClick = { paper = p }, label = { Text(p.label) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                ToggleRow("水印", watermark) { watermark = it }
                ToggleRow("证件模式", idCardMode) { idCardMode = it }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        sheet = DocSheet.None
                        scope.launch {
                            val uri = vm.exportPdf(
                                docId,
                                PdfExporter.Options(paper = paper, watermark = watermark, idCardMode = idCardMode),
                            )
                            exportFeedback = if (uri == null) {
                                ExportFeedback("PDF 导出失败", "没有生成文件，请确认页面完整后重试。")
                            } else {
                                ExportFeedback(
                                    title = "PDF 导出成功",
                                    message = fileSavedMessage("普通 PDF 已保存", uri, "下载/ScanPro"),
                                    shareUri = uri,
                                    mime = "application/pdf",
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("生成 PDF")
                }
            }
        }

        DocSheet.Images -> ModalBottomSheet(onDismissRequest = { sheet = DocSheet.None }) {
            Column(Modifier.padding(bottom = 28.dp)) {
                Text(
                    "导出图片",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
                HorizontalDivider()
                SheetRow(Icons.Outlined.Image, "逐页 JPG") {
                    sheet = DocSheet.None
                    scope.launch {
                        val uris = vm.exportImages(docId)
                        exportFeedback = if (uris.isEmpty()) {
                            ExportFeedback("JPG 导出失败", "没有可导出的页面。")
                        } else {
                            ExportFeedback(
                                title = "JPG 导出成功",
                                message = imagesSavedMessage("逐页 JPG 已保存", uris),
                                shareUris = uris,
                                mime = "image/jpeg",
                            )
                        }
                    }
                }
                SheetRow(Icons.Outlined.Image, "逐页 PNG") {
                    sheet = DocSheet.None
                    scope.launch {
                        val uris = vm.exportPngImages(docId)
                        exportFeedback = if (uris.isEmpty()) {
                            ExportFeedback("PNG 导出失败", "没有可导出的页面。")
                        } else {
                            ExportFeedback(
                                title = "PNG 导出成功",
                                message = imagesSavedMessage("逐页 PNG 已保存", uris),
                                shareUris = uris,
                                mime = "image/png",
                            )
                        }
                    }
                }
                SheetRow(Icons.AutoMirrored.Outlined.TextSnippet, "拼成一张长图") {
                    sheet = DocSheet.None
                    scope.launch {
                        val uri = vm.exportLongImage(docId)
                        exportFeedback = if (uri == null) {
                            ExportFeedback("长图导出失败", "长图没有生成成功。")
                        } else {
                            ExportFeedback(
                                title = "长图导出成功",
                                message = fileSavedMessage("长图已保存", uri, "相册 Pictures/ScanPro"),
                                shareUri = uri,
                                mime = "image/jpeg",
                            )
                        }
                    }
                }
            }
        }

        DocSheet.More -> ModalBottomSheet(onDismissRequest = { sheet = DocSheet.None }) {
            Column(Modifier.padding(bottom = 28.dp)) {
                Text(
                    "更多操作",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
                HorizontalDivider()
                if (doc.pages.size > 1) {
                    SheetRow(Icons.Outlined.FilterAlt, "全局滤镜") {
                        sheet = DocSheet.None
                        allFilter = doc.pages.first().filter
                        filterAllOpen = true
                    }
                }
                SheetRow(Icons.Outlined.PictureAsPdf, "导出 PDF（普通）") {
                    sheet = DocSheet.Pdf
                }
                SheetRow(Icons.AutoMirrored.Outlined.TextSnippet, "导出 Word (.docx)") {
                    sheet = DocSheet.None
                    scope.launch {
                        val uri = vm.exportDocx(docId)
                        exportFeedback = if (uri == null) {
                            ExportFeedback("Word 导出失败", "文档没有生成成功。")
                        } else {
                            ExportFeedback(
                                title = "Word 导出成功",
                                message = fileSavedMessage("Word 文档已保存", uri, "下载/ScanPro"),
                                shareUri = uri,
                                mime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            )
                        }
                    }
                }
                SheetRow(Icons.Outlined.DocumentScanner, "试卷重排（文字版 PDF）") {
                    sheet = DocSheet.None
                    if (SettingsStore.settings.warnExamReflow) examPromptOpen = true else doExamReflow()
                }
                SheetRow(Icons.Outlined.Image, "导出长图") {
                    sheet = DocSheet.None
                    scope.launch {
                        val uri = vm.exportLongImage(docId)
                        exportFeedback = if (uri == null) {
                            ExportFeedback("长图导出失败", "长图没有生成成功。")
                        } else {
                            ExportFeedback(
                                title = "长图导出成功",
                                message = fileSavedMessage("长图已保存", uri, "相册 Pictures/ScanPro"),
                                shareUri = uri,
                                mime = "image/jpeg",
                            )
                        }
                    }
                }
                SheetRow(Icons.AutoMirrored.Outlined.TextSnippet, "导出 TXT") { sheet = DocSheet.None; doExportText() }
                SheetRow(Icons.Outlined.Edit, "重命名") { sheet = DocSheet.None; renameOpen = true }
                SheetRow(Icons.Outlined.Delete, "删除", MaterialTheme.colorScheme.error) {
                    sheet = DocSheet.None
                    deleteOpen = true
                }
            }
        }

        is DocSheet.PageMenu -> {
            val page = doc.pages.firstOrNull { it.id == s.pageId }
            ModalBottomSheet(onDismissRequest = { sheet = DocSheet.None }) {
                Column(Modifier.padding(bottom = 28.dp)) {
                    Text(
                        "第 ${s.index + 1} 页",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                    HorizontalDivider()
                    SheetRow(Icons.Outlined.Visibility, "查看") {
                        sheet = DocSheet.None
                        viewingPageId = s.pageId
                    }
                    SheetRow(Icons.Outlined.CropFree, "调整大小 / 重新裁边") {
                        sheet = DocSheet.None
                        page?.let {
                            if (vm.beginPageEdit(docId, it, Routes.doc(docId))) {
                                viewingPageId = null
                                nav.navigate(Routes.CROP)
                            } else {
                                scope.launch { snackbar.showSnackbar("页面文件丢失，无法编辑") }
                            }
                        }
                    }
                    SheetRow(Icons.AutoMirrored.Outlined.RotateRight, "旋转 90°") {
                        sheet = DocSheet.None
                        page?.let { scope.launch { vm.rotatePage(docId, it) } }
                    }
                    SheetRow(Icons.Outlined.ArrowUpward, "上移") {
                        sheet = DocSheet.None
                        vm.movePage(docId, s.index, s.index - 1)
                    }
                    SheetRow(Icons.Outlined.ArrowDownward, "下移") {
                        sheet = DocSheet.None
                        vm.movePage(docId, s.index, s.index + 1)
                    }
                    SheetRow(Icons.Outlined.Delete, "删除", MaterialTheme.colorScheme.error) {
                        sheet = DocSheet.None
                        deletePageId = s.pageId
                    }
                }
            }
        }
    }

    if (filterAllOpen) {
        AlertDialog(
            onDismissRequest = { filterAllOpen = false },
            title = { Text("全局滤镜") },
            text = {
                Column {
                    Text("应用到 ${doc.pageCount} 页", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    ScanFilter.entries.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { f ->
                                FilterChip(
                                    selected = allFilter == f,
                                    onClick = { allFilter = f },
                                    label = { Text(f.label) },
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val needsWarning = allFilter == ScanFilter.HANDWRITING && SettingsStore.settings.warnHandwriting
                    filterAllOpen = false
                    if (needsWarning) {
                        globalHandwritingPromptOpen = true
                    } else {
                        scope.launch {
                            vm.setAllPagesFilter(doc, allFilter)
                            snackbar.showSnackbar("已应用到 ${doc.pageCount} 页")
                        }
                    }
                }) { Text("应用") }
            },
            dismissButton = { TextButton(onClick = { filterAllOpen = false }) { Text("取消") } },
        )
    }

    if (globalHandwritingPromptOpen) {
        ExperimentalPromptDialog(
            title = "实验功能：去手写",
            message = "这个滤镜还在实验阶段，蓝红笔迹和浅铅笔通常能去掉，重黑笔迹可能保留。确定后会应用到全部 ${doc.pageCount} 页。",
            onCancel = { globalHandwritingPromptOpen = false },
            onContinue = { dontShowAgain ->
                if (dontShowAgain) {
                    SettingsStore.save(SettingsStore.settings.copy(warnHandwriting = false))
                }
                globalHandwritingPromptOpen = false
                scope.launch {
                    vm.setAllPagesFilter(doc, ScanFilter.HANDWRITING)
                    snackbar.showSnackbar("已应用到 ${doc.pageCount} 页")
                }
            },
        )
    }

    if (renameOpen) {
        var name by remember(doc.id) { mutableStateOf(doc.name) }
        AlertDialog(
            onDismissRequest = { renameOpen = false },
            title = { Text("重命名文档") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) vm.renameDoc(doc, name.trim())
                    renameOpen = false
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { renameOpen = false }) { Text("取消") } },
        )
    }

    if (deleteOpen) {
        ConfirmDialog(
            title = "删除文档",
            text = "「${doc.name}」及全部页面图片会被永久删除。",
            confirmText = "删除",
            onConfirm = { vm.deleteDoc(doc) { nav.popBackStack() } },
            onDismiss = { deleteOpen = false },
        )
    }

    deletePageId?.let { pid ->
        ConfirmDialog(
            title = "删除此页",
            text = "这一页的图片会被永久删除。",
            confirmText = "删除",
            onConfirm = { vm.deletePage(docId, pid) },
            onDismiss = { deletePageId = null },
        )
    }

    viewingPageId?.let { pid ->
        val page = doc.pages.firstOrNull { it.id == pid }
        if (page != null) {
            PageViewerDialog(
                vm = vm,
                docId = docId,
                doc = doc,
                page = page,
                onClose = { viewingPageId = null },
                onEdit = {
                    if (vm.beginPageEdit(docId, page, Routes.doc(docId))) {
                        viewingPageId = null
                        nav.navigate(Routes.CROP)
                    } else {
                        scope.launch { snackbar.showSnackbar("页面文件丢失，无法编辑") }
                    }
                },
                onDelete = {
                    vm.deletePage(docId, page.id)
                    viewingPageId = null
                },
            )
        } else {
            viewingPageId = null
        }
    }

    if (examPromptOpen) {
        ExperimentalPromptDialog(
            title = "实验功能：试卷重排 PDF",
            message = "试卷重排还在实验阶段，只导出识别到的文字，不保留原图；表格、公式和版式可能不准确。确定后继续生成文字版 PDF。",
            onCancel = { examPromptOpen = false },
            onContinue = { dontShowAgain ->
                if (dontShowAgain) {
                    SettingsStore.save(SettingsStore.settings.copy(warnExamReflow = false))
                }
                examPromptOpen = false
                doExamReflow()
            },
        )
    }

    exportFeedback?.let { feedback ->
        val shareUris = feedback.shareUris
        val shareUri = feedback.shareUri
        val shareAction: (() -> Unit)? = if (shareUris != null) {
            {
                MediaExporter.shareImages(context, shareUris, doc.name, feedback.mime)
                exportFeedback = null
            }
        } else if (shareUri != null) {
            {
                MediaExporter.shareFile(context, shareUri, feedback.mime, doc.name)
                exportFeedback = null
            }
        } else {
            null
        }
        ExportResultDialog(
            feedback = feedback,
            onDismiss = { exportFeedback = null },
            onShare = shareAction,
        )
    }

    LoadingOverlay(visible = vm.busy, text = vm.busyStatus.ifBlank { "正在处理" })
    LoadingOverlay(visible = vm.exportBusy, text = vm.exportStatus.ifBlank { "正在导出" })
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PageCard(
    docId: String,
    page: ScanPage,
    index: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = MotionSpec.floatSpec(140),
        label = "page_card_scale",
    )
    val borderColor by animateColorAsState(
        targetValue = if (pressed) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = MotionSpec.tweenSpec(160),
        label = "page_card_border",
    )
    Card(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .combinedClickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .clip(MaterialTheme.shapes.small)
                .background(Color(0xFFEDF1EF)),
        ) {
            val file = DocumentStore.file(docId, page.thumbFile)
            if (file.exists()) {
                LocalImage(file = file, contentDescription = "第 ${index + 1} 页")
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Image, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Surface(
                color = Color.Black.copy(alpha = 0.5f),
                contentColor = Color.White,
                shape = MaterialTheme.shapes.extraSmall,
                modifier = Modifier.align(Alignment.TopStart).padding(5.dp),
            ) {
                Text(
                    page.filter.label,
                    fontSize = 8.sp,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp).size(20.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("${index + 1}", fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun DocActionBar(
    onAdd: () -> Unit,
    onOcr: () -> Unit,
    onPdf: () -> Unit,
    onImages: () -> Unit,
    onMore: () -> Unit,
) {
    BottomAppBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            BarAction(Icons.Outlined.Add, "添加", onAdd)
            BarAction(Icons.AutoMirrored.Outlined.TextSnippet, "识别", onOcr)
            BarAction(Icons.Outlined.PictureAsPdf, "PDF", onPdf)
            BarAction(Icons.Outlined.Image, "图片", onImages)
            BarAction(Icons.Outlined.MoreVert, "更多", onMore)
        }
    }
}

@Composable
private fun BarAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clip(MaterialTheme.shapes.small).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun HeaderPill(text: String) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.16f),
    ) {
        Text(
            text,
            fontSize = 10.sp,
            color = Color.White.copy(alpha = 0.92f),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun SheetRow(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (tint == MaterialTheme.colorScheme.onSurface) MaterialTheme.colorScheme.primary else tint)
        Spacer(Modifier.width(20.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
