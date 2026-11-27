package com.scanpro.scanner.ui.doc

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.scanpro.scanner.data.DocumentStore
import com.scanpro.scanner.data.ScanDoc
import com.scanpro.scanner.data.ScanFilter
import com.scanpro.scanner.data.ScanPage
import com.scanpro.scanner.ui.MainViewModel
import com.scanpro.scanner.ui.components.ConfirmDialog
import com.scanpro.scanner.ui.components.DarkSystemBars
import com.scanpro.scanner.ui.components.ZoomableBox
import com.scanpro.scanner.ui.components.rememberZoomState
import com.scanpro.scanner.ui.theme.MotionSpec
import com.scanpro.scanner.util.ImageOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PageViewerDialog(
    vm: MainViewModel,
    docId: String,
    doc: ScanDoc,
    page: ScanPage,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onErase: () -> Unit,
    onDelete: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val zoom = rememberZoomState()
    var bitmap by remember(page.id, page.rotation, page.filter) { mutableStateOf<Bitmap?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var filterMenu by remember { mutableStateOf(false) }
    var entered by remember { mutableStateOf(false) }
    var imageShown by remember { mutableStateOf(false) }
    val pageNumber = doc.pages.indexOfFirst { it.id == page.id } + 1
    val panelAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = MotionSpec.tweenSpec(240),
        label = "viewer_panel_alpha",
    )
    val imageAlpha by animateFloatAsState(
        targetValue = if (imageShown) 1f else 0f,
        animationSpec = MotionSpec.tweenSpec(260),
        label = "viewer_image_alpha",
    )
    val imageScale by animateFloatAsState(
        targetValue = if (imageShown) 1f else 0.96f,
        animationSpec = MotionSpec.tweenSpec(300),
        label = "viewer_image_scale",
    )

    LaunchedEffect(Unit) { entered = true }
    DarkSystemBars()
    LaunchedEffect(page.id, page.rotation, page.filter) {
        zoom.reset()
        imageShown = false
        bitmap = withContext(Dispatchers.IO) {
            ImageOps.decodeSampled(DocumentStore.file(docId, page.finalFile), 2400)
        }
        imageShown = true
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0D0F0E))) {
            val bmp = bitmap
            if (bmp != null) {
                ZoomableBox(
                    state = zoom,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 56.dp, bottom = 160.dp),
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "第 $pageNumber 页",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(alpha = imageAlpha, scaleX = imageScale, scaleY = imageScale),
                    )
                }
            } else {
                com.scanpro.scanner.ui.components.LoadingPill(
                    "正在打开页面",
                    dark = true,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭", tint = Color.White)
                }
                Spacer(Modifier.width(4.dp))
                Column {
                    Text(
                        doc.name,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        "第 $pageNumber 页",
                        color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            Surface(
                color = Color(0xFF171B1A),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 48.dp)
                    .graphicsLayer {
                        alpha = panelAlpha
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "$pageNumber / ${doc.pageCount}，${page.filter.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.CropFree, contentDescription = "调整尺寸与位置", tint = Color.White)
                    }
                    Box {
                        IconButton(onClick = { filterMenu = true }) {
                            Icon(Icons.Outlined.FilterAlt, contentDescription = "滤镜", tint = Color.White)
                        }
                        DropdownMenu(
                            expanded = filterMenu,
                            onDismissRequest = { filterMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("去手写（打开画板）") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Brush, contentDescription = null)
                                },
                                onClick = {
                                    filterMenu = false
                                    onErase()
                                },
                            )
                            HorizontalDivider()
                            ScanFilter.entries.forEach { f ->
                                DropdownMenuItem(
                                    text = { Text(f.label) },
                                    onClick = {
                                        filterMenu = false
                                        scope.launch { vm.setPageFilter(docId, doc, page, f) }
                                    },
                                    trailingIcon = {
                                        if (page.filter == f) {
                                            Icon(Icons.Outlined.Check, contentDescription = null)
                                        }
                                    },
                                )
                            }
                        }
                    }
                    IconButton(onClick = onErase) {
                        Icon(Icons.Outlined.Brush, contentDescription = "去手写 / 橡皮擦", tint = Color.White)
                    }
                    IconButton(onClick = { scope.launch { vm.rotatePage(docId, page) } }) {
                        Icon(Icons.AutoMirrored.Outlined.RotateRight, contentDescription = "旋转", tint = Color.White)
                    }
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "删除", tint = Color.White)
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "删除此页",
            text = "这一页会被永久删除。",
            confirmText = "删除",
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
