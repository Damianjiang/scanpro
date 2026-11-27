package com.scanpro.scanner.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

data class ErasePoint(val x: Float, val y: Float)

data class EraseStroke(
    val points: List<ErasePoint>,
    val width: Float,
)

object Eraser {

    suspend fun apply(src: Bitmap, strokes: List<EraseStroke>): Bitmap = withContext(Dispatchers.Default) {
        if (strokes.isEmpty()) return@withContext src

        val out = src.copy(Bitmap.Config.ARGB_8888, true) ?: return@withContext src
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        strokes.forEach { stroke ->
            val points = stroke.points
            if (points.isEmpty()) return@forEach
            paint.strokeWidth = (stroke.width * out.width).coerceAtLeast(1f)
            if (points.size == 1) {
                val p = points.first()
                canvas.drawCircle(
                    p.x.coerceIn(0f, 1f) * out.width,
                    p.y.coerceIn(0f, 1f) * out.height,
                    paint.strokeWidth / 2f,
                    paint,
                )
            } else {
                for (i in 1 until points.size) {
                    val a = points[i - 1]
                    val b = points[i]
                    canvas.drawLine(
                        a.x.coerceIn(0f, 1f) * out.width,
                        a.y.coerceIn(0f, 1f) * out.height,
                        b.x.coerceIn(0f, 1f) * out.width,
                        b.y.coerceIn(0f, 1f) * out.height,
                        paint,
                    )
                }
            }
        }
        out
    }
}
