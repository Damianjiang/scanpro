package com.scanpro.scanner.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object PdfImporter {
    const val MAX_PAGES = 50

    suspend fun render(
        context: Context,
        uri: Uri,
        maxDim: Int = 2200,
        onPage: (current: Int, total: Int) -> Unit = { _, _ -> },
    ): List<File> = withContext(Dispatchers.IO) {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: return@withContext emptyList()
        val renderer = try {
            PdfRenderer(descriptor)
        } catch (t: Throwable) {
            descriptor.close()
            throw t
        }

        val outputDir = File(context.cacheDir, "pdf_${System.currentTimeMillis()}").apply { mkdirs() }
        val files = mutableListOf<File>()
        renderer.use { pdf ->
            val total = min(pdf.pageCount, MAX_PAGES)
            for (index in 0 until total) {
                onPage(index, total)
                pdf.openPage(index).use { page ->
                    val scale = min(maxDim.toFloat() / max(page.width, page.height), 1f)
                    val width = max(1, (page.width * scale).roundToInt())
                    val height = max(1, (page.height * scale).roundToInt())
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    val file = File(outputDir, "page_${index + 1}.jpg")
                    ImageOps.saveJpeg(bitmap, file, 92)
                    bitmap.recycle()
                    files += file
                }
            }
        }
        files
    }
}
