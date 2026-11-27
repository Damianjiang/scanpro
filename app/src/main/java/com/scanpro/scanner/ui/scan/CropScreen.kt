package com.scanpro.scanner.ui.scan

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.scanpro.scanner.ui.MainViewModel
import com.scanpro.scanner.ui.nav.Routes
import com.scanpro.scanner.ui.theme.MotionSpec
import com.scanpro.scanner.util.DocDetector
import com.scanpro.scanner.util.ImageOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

@Composable
fun CropScreen(vm: MainViewModel, nav: NavController) {
    val path = vm.originalPath
    var exiting by remember { mutableStateOf(false) }
    if (path == null) {
        if (!exiting) {
            LaunchedEffect(Unit) { nav.popBackStack() }
        }
        return
    }

    var bitmap by remember(path) { mutableStateOf<Bitmap?>(null) }
    var quad by remember { mutableStateOf(vm.quad ?: DocDetector.fullFrame()) }
    var detecting by remember { mutableStateOf(vm.quad == null) }
    var detectFailed by remember { mutableStateOf(false) }
    var activeCorner by remember { mutableIntStateOf(-1) }
    var cropZoom by remember { mutableFloatStateOf(1f) }
    var cropPan by remember { mutableStateOf(Offset.Zero) }
    val scope = rememberCoroutineScope()

    fun leaveEdit() {
        exiting = true
        val returnRoute = vm.editReturnRoute
        vm.cancelPageEdit()
        if (returnRoute != null) nav.popBackStack(returnRoute, false) else nav.popBackStack()
    }

    com.scanpro.scanner.ui.components.DarkSystemBars()

    suspend fun reload() {
        bitmap = withContext(Dispatchers.IO) { ImageOps.decodeSampled(path, 1600) }
    }

    LaunchedEffect(path) {
        cropZoom = 1f
        cropPan = Offset.Zero
        reload()
        if (vm.quad == null) {
            detecting = true
            val found = vm.detectQuad()
            if (found != null) {
                quad = found
                detectFailed = false
            } else {
                detectFailed = true
            }
            detecting = false
        }
    }

    val bmp = bitmap
    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF121316)).systemBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {
                if (vm.isEditingPage) {
                    leaveEdit()
                } else {
                    nav.popBackStack()
                }
            }) {
                Icon(Icons.Outlined.Close, contentDescription = "关闭", tint = Color.White)
            }
            Text(
                if (vm.isEditingPage) "编辑页面" else "调整边缘",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = {
                if (vm.isEditingPage) {
                    leaveEdit()
                } else {
                    vm.discardWorking()
                    nav.popBackStack()
                }
            }) {
                Text(if (vm.isEditingPage) "取消" else "重拍", color = Color.White.copy(alpha = 0.75f))
            }
            TextButton(onClick = { quad = DocDetector.fullFrame() }) {
                Text("全选", color = Color.White.copy(alpha = 0.85f))
            }
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (bmp == null) {
                com.scanpro.scanner.ui.components.LoadingIndicator(size = 24.dp, color = Color.White)
            } else {
                val density = LocalDensity.current
                val cw = constraints.maxWidth.toFloat()
                val ch = constraints.maxHeight.toFloat()
                val baseScale = min(cw / bmp.width, ch / bmp.height)
                val baseW = bmp.width * baseScale
                val baseH = bmp.height * baseScale
                val center = Offset(cw / 2f, ch / 2f)
                fun clampPan(value: Offset, zoom: Float): Offset {
                    val maxX = max(0f, (baseW * zoom - cw) / 2f)
                    val maxY = max(0f, (baseH * zoom - ch) / 2f)
                    return Offset(
                        value.x.coerceIn(-maxX, maxX),
                        value.y.coerceIn(-maxY, maxY),
                    )
                }
                fun currentRect(): Rect {
                    val dw = baseW * cropZoom
                    val dh = baseH * cropZoom
                    return Rect(
                        center.x - dw / 2f + cropPan.x,
                        center.y - dh / 2f + cropPan.y,
                        center.x + dw / 2f + cropPan.x,
                        center.y + dh / 2f + cropPan.y,
                    )
                }
                val imgRect = currentRect()
                val image: ImageBitmap = remember(bmp) { bmp.asImageBitmap() }
                var imageShown by remember(bmp) { mutableStateOf(false) }
                LaunchedEffect(bmp) { imageShown = true }
                val imageAlpha by animateFloatAsState(
                    targetValue = if (imageShown) 1f else 0f,
                    animationSpec = MotionSpec.tweenSpec(240),
                    label = "crop_image_alpha",
                )
                val touchRadius = with(density) { 40.dp.toPx() }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(alpha = imageAlpha)
                        .pointerInput(bmp, cw, ch) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val rect = currentRect()
                                var best = -1
                                var bestDist = touchRadius
                                for (i in 0 until 4) {
                                    val px = rect.left + quad[i * 2] * rect.width
                                    val py = rect.top + quad[i * 2 + 1] * rect.height
                                    val ddx = down.position.x - px
                                    val ddy = down.position.y - py
                                    val d = sqrt(ddx * ddx + ddy * ddy)
                                    if (d < bestDist) {
                                        bestDist = d
                                        best = i
                                    }
                                }
                                activeCorner = best
                                var pinching = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.count { it.pressed }
                                    if (pressed >= 2) {
                                        pinching = true
                                        activeCorner = -1
                                        val zoom = event.calculateZoom()
                                        val pan = event.calculatePan()
                                        val nextZoom = (cropZoom * zoom).coerceIn(1f, 4f)
                                        cropZoom = nextZoom
                                        cropPan = if (nextZoom <= 1f) {
                                            Offset.Zero
                                        } else {
                                            clampPan(cropPan + pan, nextZoom)
                                        }
                                        event.changes.forEach { it.consume() }
                                    } else if (pressed == 1) {
                                        val change = event.changes.firstOrNull { it.pressed } ?: break
                                        val drag = change.positionChange()
                                        val liveRect = currentRect()
                                        if (!pinching && best >= 0) {
                                            val nx = (quad[best * 2] + drag.x / liveRect.width).coerceIn(0f, 1f)
                                            val ny = (quad[best * 2 + 1] + drag.y / liveRect.height).coerceIn(0f, 1f)
                                            val copy = quad.copyOf()
                                            copy[best * 2] = nx
                                            copy[best * 2 + 1] = ny
                                            quad = copy
                                            change.consume()
                                        } else if (cropZoom > 1f) {
                                            cropPan = clampPan(cropPan + drag, cropZoom)
                                            change.consume()
                                        }
                                    }
                                    if (event.changes.none { it.pressed }) break
                                }
                                activeCorner = -1
                            }
                        },
                ) {
                    drawImage(
                        image = image,
                        srcOffset = IntOffset(0, 0),
                        srcSize = IntSize(bmp.width, bmp.height),
                        dstOffset = IntOffset(imgRect.left.toInt(), imgRect.top.toInt()),
                        dstSize = IntSize(imgRect.width.toInt(), imgRect.height.toInt()),
                    )

                    val points = List(4) {
                        Offset(
                            imgRect.left + quad[it * 2] * imgRect.width,
                            imgRect.top + quad[it * 2 + 1] * imgRect.height,
                        )
                    }
                    val inner = Path().apply {
                        moveTo(points[0].x, points[0].y)
                        lineTo(points[1].x, points[1].y)
                        lineTo(points[2].x, points[2].y)
                        lineTo(points[3].x, points[3].y)
                        close()
                    }
                    val outer = Path().apply {
                        addRect(Rect(0f, 0f, size.width, size.height))
                        addPath(inner)
                        fillType = PathFillType.EvenOdd
                    }
                    drawPath(outer, Color.Black.copy(alpha = 0.55f))
                    drawPath(inner, Color.White.copy(alpha = 0.85f), style = Stroke(1.5.dp.toPx()))

                    points.forEachIndexed { index, p ->
                        drawCircle(Color.White, radius = 9.dp.toPx(), center = p)
                        drawCircle(
                            Color.White,
                            radius = if (index == activeCorner) 5.dp.toPx() else 4.dp.toPx(),
                            center = p,
                        )
                    }

                    if (activeCorner >= 0) {
                        val focus = points[activeCorner]
                        val radius = 52.dp.toPx()
                        val cx = 70.dp.toPx()
                        val cy = size.height - 70.dp.toPx()
                        val srcHalf = 70f
                        val fx = (focus.x - imgRect.left) / imgRect.width * bmp.width
                        val fy = (focus.y - imgRect.top) / imgRect.height * bmp.height
                        val srcX = (fx - srcHalf).toInt().coerceIn(0, (bmp.width - srcHalf * 2).toInt().coerceAtLeast(0))
                        val srcY = (fy - srcHalf).toInt().coerceIn(0, (bmp.height - srcHalf * 2).toInt().coerceAtLeast(0))
                        val srcSize = (srcHalf * 2).toInt().coerceAtMost(min(bmp.width, bmp.height))
                        clipPath(Path().apply { addOval(Rect(cx - radius, cy - radius, cx + radius, cy + radius)) }) {
                            drawImage(
                                image = image,
                                srcOffset = IntOffset(srcX, srcY),
                                srcSize = IntSize(srcSize, srcSize),
                                dstOffset = IntOffset((cx - radius).toInt(), (cy - radius).toInt()),
                                dstSize = IntSize((radius * 2).toInt(), (radius * 2).toInt()),
                            )
                        }
                        drawCircle(Color.White, radius = radius, center = Offset(cx, cy), style = Stroke(2.dp.toPx()))
                    }
                }
            }

            AnimatedContent(
                targetState = detecting,
                transitionSpec = {
                    (
                        fadeIn(MotionSpec.tweenSpec(160)) +
                            scaleIn(initialScale = 0.92f, animationSpec = MotionSpec.tweenSpec(200))
                        ).togetherWith(
                        fadeOut(MotionSpec.tweenSpec(140)) +
                            scaleOut(targetScale = 0.95f, animationSpec = MotionSpec.tweenSpec(160)),
                    )
                },
                label = "crop_detecting",
            ) { show ->
                if (show) {
                    com.scanpro.scanner.ui.components.LoadingPill("正在找边", dark = true)
                }
            }

            com.scanpro.scanner.ui.components.LoadingOverlay(
                visible = vm.busy,
                text = vm.busyStatus.ifBlank { "正在处理" },
            )
        }

        Text(
            if (detectFailed) "未找到纸边，拖动四角调整 · 双指缩放" else "拖动四角微调 · 双指缩放",
            color = Color.White.copy(alpha = 0.72f),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp),
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FilledTonalIconButton(onClick = {
                    scope.launch {
                        detecting = true
                        val found = vm.detectQuad()
                        if (found != null) {
                            quad = found
                            detectFailed = false
                        } else {
                            detectFailed = true
                        }
                        detecting = false
                    }
                }) {
                    Icon(Icons.Outlined.AutoFixHigh, contentDescription = "自动找边")
                }
                Text("自动", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FilledTonalIconButton(onClick = {
                    scope.launch {
                        vm.rotateOriginal(90)
                        quad = vm.quad ?: DocDetector.fullFrame()
                        detectFailed = vm.quad == null
                        reload()
                    }
                }) {
                    Icon(Icons.Outlined.RotateRight, contentDescription = "旋转")
                }
                Text("旋转", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FilledTonalIconButton(onClick = { quad = DocDetector.fullFrame() }) {
                    Icon(Icons.Outlined.CropFree, contentDescription = "全选")
                }
                Text("全选", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
            }

            Button(
                onClick = {
                    vm.updateQuad(quad)
                    scope.launch {
                        if (vm.warpToWorking()) nav.navigate(Routes.FILTER)
                    }
                },
                                modifier = Modifier.height(52.dp),
            ) {
                Text("下一步")
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}
