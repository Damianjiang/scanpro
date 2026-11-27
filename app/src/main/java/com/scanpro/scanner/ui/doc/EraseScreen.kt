package com.scanpro.scanner.ui.doc

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.scanpro.scanner.data.DocumentStore
import com.scanpro.scanner.ui.MainViewModel
import com.scanpro.scanner.ui.components.DarkSystemBars
import com.scanpro.scanner.ui.components.LoadingIndicator
import com.scanpro.scanner.ui.components.LoadingOverlay
import com.scanpro.scanner.ui.components.rememberZoomState
import com.scanpro.scanner.util.ErasePoint
import com.scanpro.scanner.util.EraseStroke
import com.scanpro.scanner.util.ImageOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

private enum class EraseMode { ERASE, MOVE }

@Composable
fun EraseScreen(
    vm: MainViewModel,
    nav: NavController,
    docId: String,
    pageId: String,
) {
    val docs by vm.docs.collectAsStateWithLifecycle()
    val doc = docs.firstOrNull { it.id == docId }
    val page = doc?.pages?.firstOrNull { it.id == pageId }

    LaunchedEffect(docs, docId, pageId) {
        if (docs.isNotEmpty() && (doc == null || page == null)) {
            delay(300)
            if (vm.docs.value.none { it.id == docId && it.pages.any { p -> p.id == pageId } }) {
                nav.popBackStack()
            }
        }
    }

    if (doc == null || page == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color(0xFF0D0F10)),
            contentAlignment = Alignment.Center,
        ) {
            LoadingIndicator(size = 24.dp, color = Color.White)
        }
        return
    }

    var bitmap by remember(page.finalFile) { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf(EraseMode.ERASE) }
    var brush by remember { mutableFloatStateOf(0.012f) }
    var strokes by remember { mutableStateOf<List<EraseStroke>>(emptyList()) }
    var current by remember { mutableStateOf<List<ErasePoint>>(emptyList()) }
    val zoom = rememberZoomState()
    val scope = rememberCoroutineScope()

    DarkSystemBars()

    LaunchedEffect(page.finalFile) {
        loading = true
        zoom.reset()
        strokes = emptyList()
        current = emptyList()
        bitmap = withContext(Dispatchers.IO) {
            ImageOps.decodeSampled(DocumentStore.file(docId, page.finalFile), 2200)
        }
        loading = false
    }

    fun save() {
        if (saving) return
        if (strokes.isEmpty()) {
            nav.popBackStack()
            return
        }
        saving = true
        errorText = null
        scope.launch {
            val ok = vm.saveErasedPage(docId, page, strokes)
            saving = false
            if (ok) {
                nav.popBackStack()
            } else {
                errorText = "保存失败，请确认存储空间后重试"
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0D0F10)),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { nav.popBackStack() }) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭", tint = Color.White)
                }
                Text(
                    "去手写",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.weight(1f))
                if (zoom.isZoomed) {
                    TextButton(onClick = { zoom.reset() }) {
                        Text("还原", color = Color.White.copy(alpha = 0.8f))
                    }
                }
                IconButton(
                    onClick = {
                        if (strokes.isNotEmpty()) strokes = strokes.dropLast(1)
                    },
                    enabled = strokes.isNotEmpty(),
                ) {
                    Icon(
                        Icons.Outlined.Undo,
                        contentDescription = "撤销",
                        tint = if (strokes.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.28f),
                    )
                }
                TextButton(onClick = ::save, enabled = !saving) {
                    Text(
                        if (saving) "保存中" else "保存",
                        color = if (saving) Color.White.copy(alpha = 0.5f) else Color(0xFF67E8B9),
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    )
                }
            }

            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                val cw = constraints.maxWidth.toFloat()
                val ch = constraints.maxHeight.toFloat()
                val bmp = bitmap
                if (bmp == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        LoadingIndicator(size = 24.dp, color = Color.White)
                    }
                } else {
                    val imageRect = remember(bmp, cw, ch) { fitRect(bmp, cw, ch) }
                    val image = remember(bmp) { bmp.asImageBitmap() }
                    fun screenToNormalized(pos: Offset): ErasePoint? {
                        val cx = cw / 2f
                        val cy = ch / 2f
                        val local = Offset(
                            (pos.x - cx - zoom.offset.x) / zoom.scale + cx,
                            (pos.y - cy - zoom.offset.y) / zoom.scale + cy,
                        )
                        if (local.x < imageRect.left || local.x > imageRect.right ||
                            local.y < imageRect.top || local.y > imageRect.bottom
                        ) return null
                        return ErasePoint(
                            ((local.x - imageRect.left) / imageRect.width).coerceIn(0f, 1f),
                            ((local.y - imageRect.top) / imageRect.height).coerceIn(0f, 1f),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                            .onSizeChanged { zoom.updateViewport(it) }
                            .pointerInput(bmp, imageRect, mode, cw, ch) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    var drawing = false
                                    if (mode == EraseMode.ERASE) {
                                        val point = screenToNormalized(down.position)
                                        if (point != null) {
                                            current = listOf(point)
                                            drawing = true
                                        }
                                    }
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val pressed = event.changes.count { it.pressed }
                                        if (pressed >= 2) {
                                            if (current.isNotEmpty()) current = emptyList()
                                            drawing = false
                                            val zoomChange = event.calculateZoom()
                                            val panChange = event.calculatePan()
                                            zoom.applyGesture(zoomChange, panChange)
                                            event.changes.forEach { it.consume() }
                                        } else if (pressed == 1) {
                                            val change = event.changes.firstOrNull { it.pressed } ?: break
                                            if (drawing) {
                                                val point = screenToNormalized(change.position)
                                                if (point != null) {
                                                    val last = current.lastOrNull()
                                                    val far = last == null ||
                                                        (kotlin.math.abs(last.x - point.x) + kotlin.math.abs(last.y - point.y)) > 0.001f
                                                    if (far) {
                                                        current = current + point
                                                    }
                                                }
                                                change.consume()
                                            } else if (mode == EraseMode.MOVE && zoom.scale > 1f) {
                                                zoom.panBy(change.positionChange())
                                                change.consume()
                                            }
                                        }
                                        if (event.changes.none { it.pressed }) break
                                    }
                                    val points = current
                                    if (drawing && points.isNotEmpty()) {
                                        strokes = strokes + EraseStroke(points, brush)
                                    }
                                    current = emptyList()
                                }
                            },
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoom.scale
                                    scaleY = zoom.scale
                                    translationX = zoom.offset.x
                                    translationY = zoom.offset.y
                                },
                        ) {
                            Image(
                                bitmap = image,
                                contentDescription = "待擦除页面",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Canvas(Modifier.fillMaxSize()) {
                                strokes.forEach { drawEraseStroke(it, imageRect) }
                                if (current.isNotEmpty()) {
                                    drawEraseStroke(EraseStroke(current, brush), imageRect)
                                }
                            }
                        }
                    }
                }
            }

            EraseToolbar(
                mode = mode,
                onMode = { mode = it },
                brush = brush,
                onBrush = { brush = it },
                brushLabel = "${(brush * 1000).roundToInt()}",
            )
        }

        LoadingOverlay(visible = loading || saving, text = if (saving) "正在用白色覆盖笔迹" else "正在载入页面")
    }

    errorText?.let { message ->
        AlertDialog(
            onDismissRequest = { errorText = null },
            title = { Text("保存失败") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { errorText = null }) { Text("知道了") }
            },
        )
    }
}

private fun fitRect(bitmap: Bitmap, cw: Float, ch: Float): Rect {
    val scale = min(cw / bitmap.width, ch / bitmap.height)
    val w = bitmap.width * scale
    val h = bitmap.height * scale
    return Rect((cw - w) / 2f, (ch - h) / 2f, (cw + w) / 2f, (ch + h) / 2f)
}

private fun DrawScope.drawEraseStroke(stroke: EraseStroke, rect: Rect) {
    if (stroke.points.isEmpty()) return
    val width = (stroke.width * rect.width).coerceAtLeast(2f)
    val path = Path()
    stroke.points.forEachIndexed { index, point ->
        val x = rect.left + point.x * rect.width
        val y = rect.top + point.y * rect.height
        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    if (stroke.points.size > 1) {
        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.94f),
            style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
    stroke.points.forEach { point ->
        val center = Offset(
            rect.left + point.x * rect.width,
            rect.top + point.y * rect.height,
        )
        drawCircle(Color.White.copy(alpha = 0.94f), radius = width / 2f, center = center)
    }
}

@Composable
private fun EraseToolbar(
    mode: EraseMode,
    onMode: (EraseMode) -> Unit,
    brush: Float,
    onBrush: (Float) -> Unit,
    brushLabel: String,
) {
    Surface(
        color = Color(0xFF191C1E),
        tonalElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModeChip(
                    label = "橡皮擦",
                    selected = mode == EraseMode.ERASE,
                    onClick = { onMode(EraseMode.ERASE) },
                )
                ModeChip(
                    label = "移动",
                    selected = mode == EraseMode.MOVE,
                    onClick = { onMode(EraseMode.MOVE) },
                )
                Spacer(Modifier.weight(1f))
                Text("笔刷 $brushLabel", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("细", color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp)
                Slider(
                    value = brush,
                    onValueChange = onBrush,
                    valueRange = 0.004f..0.04f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFF67E8B9),
                        activeTrackColor = Color(0xFF67E8B9),
                        inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                    ),
                )
                Text("粗", color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp)
            }
            Text(
                "双指缩放 · 单指用白色覆盖笔迹 · 适合试卷重新打印",
                color = Color.White.copy(alpha = 0.45f),
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (selected) Color(0xFF1F8A65) else Color.White.copy(alpha = 0.08f),
        contentColor = Color.White,
        shape = CircleShape,
        modifier = Modifier.clip(CircleShape).clickable(onClick = onClick),
    ) {
        Text(
            label,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}
