package com.scanpro.scanner.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min

enum class PaperSize(val w: Int, val h: Int, val label: String) {
    A4(1240, 1754, "A4"),
    A5(874, 1240, "A5"),
    LETTER(1275, 1650, "Letter")
}

object PdfExporter {

    data class Options(
        val paper: PaperSize = PaperSize.A4,
        val marginPx: Int = 56,
        val watermark: Boolean = false,
        val idCardMode: Boolean = false,
    )

    suspend fun build(pageFiles: List<File>, out: File, options: Options): Boolean =
        withContext(Dispatchers.IO) {
            if (pageFiles.isEmpty()) return@withContext false
            val doc = PdfDocument()
            var pageIndex = 1
            try {
                if (options.idCardMode) {
                    var i = 0
                    while (i < pageFiles.size) {
                        val first = pageFiles[i]
                        val second = pageFiles.getOrNull(i + 1)
                        val info = PdfDocument.PageInfo.Builder(options.paper.w, options.paper.h, pageIndex).create()
                        val page = doc.startPage(info)
                        val canvas = page.canvas
                        canvas.drawColor(Color.WHITE)
                        val halfH = options.paper.h / 2
                        drawFitted(canvas, first, 0, 0, options.paper.w, halfH, options.marginPx)
                        if (second != null) {
                            drawFitted(canvas, second, 0, halfH, options.paper.w, halfH, options.marginPx)
                        }
                        if (options.watermark) drawWatermark(canvas, options.paper.w, options.paper.h)
                        doc.finishPage(page)
                        pageIndex++
                        i += 2
                    }
                } else {
                    for (file in pageFiles) {
                        val info = PdfDocument.PageInfo.Builder(options.paper.w, options.paper.h, pageIndex).create()
                        val page = doc.startPage(info)
                        val canvas = page.canvas
                        canvas.drawColor(Color.WHITE)
                        drawFitted(canvas, file, 0, 0, options.paper.w, options.paper.h, options.marginPx)
                        if (options.watermark) drawWatermark(canvas, options.paper.w, options.paper.h)
                        doc.finishPage(page)
                        pageIndex++
                    }
                }
                out.parentFile?.mkdirs()
                out.outputStream().use { doc.writeTo(it) }
                true
            } catch (t: Throwable) {
                false
            } finally {
                doc.close()
            }
        }

    private fun drawFitted(canvas: Canvas, file: File, left: Int, top: Int, width: Int, height: Int, margin: Int) {
        val maxW = width - margin * 2
        val maxH = height - margin * 2
        val bmp = ImageOps.decodeSampled(file, maxOf(maxW, maxH)) ?: return
        val scale = min(maxW.toFloat() / bmp.width, maxH.toFloat() / bmp.height)
        val dw = (bmp.width * scale).toInt()
        val dh = (bmp.height * scale).toInt()
        val dx = left + (width - dw) / 2f
        val dy = top + (height - dh) / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bmp, null, android.graphics.RectF(dx, dy, dx + dw, dy + dh), paint)
        bmp.recycle()
    }

    private fun drawWatermark(canvas: Canvas, w: Int, h: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 0, 0, 0)
            textSize = 54f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.save()
        canvas.rotate(-28f, w / 2f, h / 2f)
        canvas.drawText("扫描王 ScanPro", w / 2f, h / 2f, paint)
        canvas.restore()
    }

    suspend fun buildLongImage(pageFiles: List<File>, out: File, maxWidth: Int = 1240, maxHeight: Int = 8000): Boolean =
        withContext(Dispatchers.IO) {
            if (pageFiles.isEmpty()) return@withContext false
            val bitmaps = pageFiles.mapNotNull { ImageOps.decodeSampled(it, maxWidth) }
            if (bitmaps.isEmpty()) return@withContext false
            val heights = bitmaps.map { (maxWidth.toFloat() / it.width * it.height).toInt() }
            var total = heights.sum()
            var scale = 1f
            if (total > maxHeight) {
                scale = maxHeight.toFloat() / total
                total = maxHeight
            }
            val bmp = Bitmap.createBitmap(maxWidth, total, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.WHITE)
            var y = 0f
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            for (i in bitmaps.indices) {
                val src = bitmaps[i]
                val dstW = maxWidth
                val dstH = heights[i] * scale
                canvas.drawBitmap(src, null, android.graphics.RectF(0f, y, dstW.toFloat(), y + dstH), paint)
                y += dstH
            }
            out.parentFile?.mkdirs()
            val ok = ImageOps.saveJpeg(bmp, out, 92)
            bmp.recycle()
            bitmaps.forEach { it.recycle() }
            ok
        }
}
