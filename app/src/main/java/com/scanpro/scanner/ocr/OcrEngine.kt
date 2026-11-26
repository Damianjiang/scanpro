package com.scanpro.scanner.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.scanpro.scanner.data.ScanFilter
import com.scanpro.scanner.util.Filters
import com.scanpro.scanner.util.ImageOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

object OcrEngine {

    private val recognizer: TextRecognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    suspend fun recognizeFile(file: File): String = withContext(Dispatchers.IO) {
        val bmp = ImageOps.decodeSampled(file, 3000) ?: return@withContext ""
        val enhanced = Filters.apply(bmp, ScanFilter.ENHANCE)
        if (enhanced !== bmp) bmp.recycle()
        val prepared = prepare(enhanced)
        val text = recognize(prepared)
        if (prepared !== enhanced) prepared.recycle()
        enhanced.recycle()
        text
    }

    suspend fun recognize(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        val input = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(input)
            .addOnSuccessListener { result ->
                val sb = StringBuilder()
                for (block in result.textBlocks) {
                    val lines = block.lines
                    if (lines.isNotEmpty()) {
                        lines.forEach { line -> sb.append(line.text).append('\n') }
                        sb.append('\n')
                    }
                }
                if (cont.isActive) cont.resume(sb.toString().trim())
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume("")
            }
    }

    private fun prepare(src: Bitmap): Bitmap {
        val minSide = minOf(src.width, src.height)
        if (minSide >= 1200) return src
        val scale = 1200f / minSide
        val w = (src.width * scale).toInt().coerceAtMost(3200)
        val h = (src.height * scale).toInt().coerceAtMost(3200)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }
}
