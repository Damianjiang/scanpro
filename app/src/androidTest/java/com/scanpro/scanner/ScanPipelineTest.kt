package com.scanpro.scanner

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.scanpro.scanner.data.ScanFilter
import com.scanpro.scanner.util.DocDetector
import com.scanpro.scanner.util.Filters
import com.scanpro.scanner.util.ImageOps
import com.scanpro.scanner.util.OpenCvEngine
import com.scanpro.scanner.util.PaperSize
import com.scanpro.scanner.util.PdfExporter
import com.scanpro.scanner.util.Perspective
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ScanPipelineTest {

    @Before
    fun setUp() {
        assertTrue("OpenCV 原生库未加载", OpenCvEngine.init())
    }

    @Test
    fun detect_warp_filter_pdf_works() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val src = syntheticDocument(1400, 1000)
        assertNotNull(src)

        val quad = DocDetector.detect(src)
        val area = area(quad)
        assertTrue("自动找边面积过小: $area", area > 0.15f)

        val warped = Perspective.warp(src, quad, 2200)
        assertTrue(warped.width > 300 && warped.height > 300)
        assertTrue("校正后宽高比异常", warped.width.toFloat() / warped.height in 0.4f..2.5f)

        val base = File(ctx.cacheDir, "test_base.jpg")
        assertTrue(ImageOps.saveJpeg(warped, base, 92))

        for (filter in ScanFilter.entries) {
            val out = runBlocking { Filters.apply(warped, filter) }
            assertEquals(warped.width, out.width)
            assertEquals(warped.height, out.height)
            if (filter == ScanFilter.BW) {
                assertTrue("黑白滤镜输出不像二值图", isMostlyBinary(out))
            }
            out.recycle()
        }

        val pdf = File(ctx.cacheDir, "test_export.pdf")
        val ok = runBlocking {
            PdfExporter.build(listOf(base), pdf, PdfExporter.Options(paper = PaperSize.A4))
        }
        assertTrue("PDF 生成失败", ok)
        assertTrue("PDF 体积异常: ${pdf.length()}", pdf.length() > 5000)

        base.delete()
        pdf.delete()
        warped.recycle()
        src.recycle()
    }

    private fun syntheticDocument(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(64, 66, 70))

        val path = Path()
        path.moveTo(w * 0.16f, h * 0.10f)
        path.lineTo(w * 0.90f, h * 0.17f)
        path.lineTo(w * 0.83f, h * 0.93f)
        path.lineTo(w * 0.09f, h * 0.86f)
        path.close()
        canvas.drawPath(path, Paint().apply { color = Color.WHITE })

        val textPaint = Paint().apply {
            color = Color.rgb(40, 40, 40)
            textSize = w * 0.045f
        }
        for (i in 0 until 12) {
            canvas.drawRect(
                w * 0.18f,
                h * (0.16f + i * 0.055f),
                w * (0.80f - (i % 3) * 0.12f),
                h * (0.16f + i * 0.055f) + h * 0.012f,
                textPaint,
            )
        }
        return bmp
    }

    private fun area(q: FloatArray): Float {
        var s = 0f
        for (i in 0 until 4) {
            val j = (i + 1) % 4
            s += q[i * 2] * q[j * 2 + 1] - q[j * 2] * q[i * 2 + 1]
        }
        return kotlin.math.abs(s) / 2f
    }

    private fun isMostlyBinary(bmp: Bitmap): Boolean {
        val pixels = IntArray(bmp.width * bmp.height)
        bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        var off = 0
        for (p in pixels) {
            val r = (p shr 16) and 0xFF
            if (r > 40 && r < 215) off++
        }
        return off.toFloat() / pixels.size < 0.1f
    }
}
