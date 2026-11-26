package com.scanpro.scanner.ui.ocr

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.scanpro.scanner.ui.MainViewModel
import com.scanpro.scanner.ui.components.ExportFeedback
import com.scanpro.scanner.ui.components.ExportResultDialog
import com.scanpro.scanner.ui.components.LightSystemBars
import com.scanpro.scanner.ui.theme.MotionSpec
import com.scanpro.scanner.util.MediaExporter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrScreen(vm: MainViewModel, nav: NavController, docId: String) {
    val docs by vm.docs.collectAsStateWithLifecycle()
    val doc = docs.firstOrNull { it.id == docId }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var text by remember(docId) { mutableStateOf("") }
    var started by remember(docId) { mutableStateOf(false) }
    var exportFeedback by remember { mutableStateOf<ExportFeedback?>(null) }

    LightSystemBars()
    LaunchedEffect(docId) {
        if (!started) {
            started = true
            text = vm.runOcr(docId)
            vm.updateOcrText(text)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                title = {
                    Column {
                        Text("文字识别", fontWeight = FontWeight.SemiBold)
                        Text(
                            "ML Kit 中文离线识别",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { clipboard.setText(AnnotatedString(text)) }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "复制")
                    }
                    IconButton(
                        onClick = {
                            if (text.isNotBlank()) {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(intent, "分享文字"))
                            }
                        },
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = "分享")
                    }
                },
            )
        },
        bottomBar = {
            BottomAppBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 3.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(text))
                            scope.launch { snackbar.showSnackbar("已复制") }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("复制")
                    }
                    FilledTonalButton(
                        onClick = {
                            if (text.isBlank()) {
                                exportFeedback = ExportFeedback("TXT 导出失败", "没有可保存的文字，请先完成识别。")
                            } else {
                                scope.launch {
                                    val uri = vm.exportText(docId, text)
                                    exportFeedback = if (uri == null) {
                                        ExportFeedback("TXT 导出失败", "文件没有写入成功，请稍后重试。")
                                    } else {
                                        val name = MediaExporter.displayName(context, uri)
                                        ExportFeedback(
                                            title = "TXT 导出成功",
                                            message = buildString {
                                                append("TXT 已保存\n位置：下载/ScanPro")
                                                if (!name.isNullOrBlank()) append("\n文件名：").append(name)
                                            },
                                            shareUri = uri,
                                            mime = "text/plain",
                                        )
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("保存 TXT")
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            AnimatedContent(
                targetState = vm.ocrBusy,
                transitionSpec = {
                    fadeIn(MotionSpec.tweenSpec(180)) togetherWith fadeOut(MotionSpec.tweenSpec(120))
                },
                label = "ocr_header",
            ) { busy ->
                if (busy) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        com.scanpro.scanner.ui.components.LoadingIndicator(size = 14.dp)
                        Text(
                            vm.ocrStatus.ifBlank { "正在识别" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Text(
                        "${doc?.pageCount ?: 0} 页，共 ${text.length} 字",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth().weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                val state = when {
                    vm.ocrBusy && text.isEmpty() -> 0
                    text.isBlank() -> 1
                    else -> 2
                }
                AnimatedContent(
                    targetState = state,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        fadeIn(MotionSpec.tweenSpec(240)) togetherWith fadeOut(MotionSpec.tweenSpec(160))
                    },
                    label = "ocr_content",
                ) { target ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        when (target) {
                            0 -> Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                com.scanpro.scanner.ui.components.LoadingPill("正在识别")
                            }
                            1 -> Column(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    Icons.Outlined.TextSnippet,
                                    contentDescription = null,
                                    modifier = Modifier.size(40.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    "未识别到文字，请检查图片清晰度",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            else -> SelectionContainer {
                                Text(
                                    text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(20.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.TextSnippet,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "可选中、复制、导出 TXT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    exportFeedback?.let { feedback ->
        val shareUri = feedback.shareUri
        ExportResultDialog(
            feedback = feedback,
            onDismiss = { exportFeedback = null },
            onShare = shareUri?.let { uri ->
                {
                    MediaExporter.shareFile(context, uri, "text/plain", doc?.name ?: "扫描文档")
                    exportFeedback = null
                }
            },
        )
    }
}
