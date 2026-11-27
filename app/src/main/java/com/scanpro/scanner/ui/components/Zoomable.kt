package com.scanpro.scanner.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlin.math.max

private const val MAX_SCALE = 5f

@Stable
class ZoomState {
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    var viewport by mutableStateOf(IntSize.Zero)
        private set

    val isZoomed: Boolean get() = scale > 1.001f

    fun reset() {
        scale = 1f
        offset = Offset.Zero
    }

    fun updateViewport(size: IntSize) {
        viewport = size
        clampOffsetNow()
    }

    fun applyGesture(zoomChange: Float, panChange: Offset) {
        if (!zoomChange.isFinite() || zoomChange <= 0f) return
        val next = (scale * zoomChange).coerceIn(1f, MAX_SCALE)
        scale = next
        if (next <= 1.001f) {
            offset = Offset.Zero
        } else {
            offset = clampOffset(offset + panChange)
        }
    }

    fun panBy(delta: Offset) {
        if (scale <= 1f) return
        offset = clampOffset(offset + delta)
    }

    fun clampOffsetNow() {
        offset = clampOffset(offset)
    }

    private fun clampOffset(value: Offset): Offset {
        val maxX = max(0f, viewport.width.toFloat() * (scale - 1f) / 2f)
        val maxY = max(0f, viewport.height.toFloat() * (scale - 1f) / 2f)
        return Offset(
            value.x.coerceIn(-maxX, maxX),
            value.y.coerceIn(-maxY, maxY),
        )
    }
}

@Composable
fun rememberZoomState(): ZoomState = remember { ZoomState() }

@Composable
fun ZoomableBox(
    state: ZoomState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged {
                state.updateViewport(it)
            }
            .pointerInput(state, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed >= 2) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            state.applyGesture(zoom, pan)
                            event.changes.forEach { it.consume() }
                        } else if (pressed == 1 && state.scale > 1f) {
                            val change = event.changes.firstOrNull { it.pressed } ?: break
                            val delta = change.positionChange()
                            if (delta != Offset.Zero) {
                                state.panBy(delta)
                                change.consume()
                            }
                        }
                        if (event.changes.none { it.pressed }) break
                    }
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = state.scale
                    scaleY = state.scale
                    translationX = state.offset.x
                    translationY = state.offset.y
                    transformOrigin = TransformOrigin.Center
                },
        ) {
            content()
        }
    }
}
