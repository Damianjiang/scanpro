package com.scanpro.scanner.util

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.File

object TextPdfExporter {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 46f

    fun build(title: String, text: String, output: File): Boolean {
        if (text.isBlank()) return false
        val document = PdfDocument()
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(28, 32, 30)
            textSize = 11.2f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val heading = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 110, 70)
            textSize = 17f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val meta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 128, 124)
            textSize = 8.5f
            typeface = Typeface.SANS_SERIF
        }
        val maxWidth = PAGE_W - MARGIN * 2
        val lineHeight = 18.2f
        var pageNo = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
        var canvas = page.canvas
        var y = MARGIN + 10f

        canvas.drawText(title.take(28), MARGIN, y, heading)
        y += 24f
        canvas.drawText("扫描王，本地 OCR 文字重排", MARGIN, y, meta)
        y += 20f
        canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, meta)
        y += 24f

        fun newPage() {
            drawFooter(canvas, pageNo, meta)
            document.finishPage(page)
            pageNo += 1
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
            canvas = page.canvas
            y = MARGIN
        }

        val paragraphs = text.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        paragraphs.forEach { paragraph ->
            val trimmed = paragraph.trimEnd()
            if (trimmed.isBlank()) {
                y += lineHeight * 0.8f
                return@forEach
            }
            wrap(trimmed, body, maxWidth).forEach { line ->
                if (y > PAGE_H - MARGIN - 8f) newPage()
                canvas.drawText(line, MARGIN, y, body)
                y += lineHeight
            }
            y += lineHeight * 0.35f
        }
        drawFooter(canvas, pageNo, meta)
        document.finishPage(page)
        return runCatching {
            output.outputStream().use { document.writeTo(it) }
            document.close()
            true
        }.getOrElse {
            document.close()
            false
        }
    }

    private fun drawFooter(canvas: Canvas, pageNo: Int, paint: Paint) {
        canvas.drawText("第 $pageNo 页", PAGE_W - MARGIN - 36f, PAGE_H - 24f, paint)
    }

    private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = ArrayList<String>()
        var start = 0
        var lastFit = 0
        var i = 0
        while (i < text.length) {
            val candidate = text.substring(start, i + 1)
            if (paint.measureText(candidate) <= maxWidth) {
                lastFit = i + 1
            } else {
                if (lastFit <= start) lastFit = i + 1
                result.add(text.substring(start, lastFit).trimEnd())
                start = lastFit
                i = start
                continue
            }
            i++
        }
        if (start < text.length) result.add(text.substring(start).trimEnd())
        return result.ifEmpty { listOf("") }
    }
}
