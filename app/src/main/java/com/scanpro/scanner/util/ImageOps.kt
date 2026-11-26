package com.scanpro.scanner.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream

object ImageOps {

    fun decodeSampled(path: String, maxDim: Int = 2800): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return runCatching { BitmapFactory.decodeFile(path, opts) }.getOrNull()
    }

    fun decodeSampled(file: File, maxDim: Int = 2800): Bitmap? = decodeSampled(file.absolutePath, maxDim)

    fun decodeOrientedSampled(path: String, maxDim: Int = 2800): Bitmap? {
        val degrees = exifDegrees(path)
        val src = decodeSampled(path, maxDim) ?: return null
        if (degrees == 0) return src
        val out = rotate(src, degrees)
        if (out !== src) src.recycle()
        return out
    }

    fun bitmapSize(path: String): Pair<Int, Int> {
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, b)
        return b.outWidth to b.outHeight
    }

    fun saveJpeg(bitmap: Bitmap, file: File, quality: Int = 92): Boolean {
        file.parentFile?.mkdirs()
        return runCatching {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                out.flush()
            }
            true
        }.getOrDefault(false)
    }

    fun rotate(bitmap: Bitmap, degrees: Int): Bitmap {
        val d = ((degrees % 360) + 360) % 360
        if (d == 0) return bitmap
        val matrix = Matrix().apply { postRotate(d.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun applyExifRotation(path: String): Int {
        val degrees = exifDegrees(path)
        if (degrees != 0) rotateFileInPlace(path, degrees)
        return degrees
    }

    fun exifDegrees(path: String): Int = runCatching {
        val exif = ExifInterface(path)
        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    }.getOrDefault(0)

    fun normalizePhoto(path: String, maxDim: Int = 2800, quality: Int = 95): Boolean {
        val degrees = exifDegrees(path)
        val src = decodeSampled(path, maxDim) ?: return false
        var out = rotate(src, degrees)
        if (out !== src) src.recycle()
        if (maxOf(out.width, out.height) > maxDim) {
            val scale = maxDim.toFloat() / maxOf(out.width, out.height)
            val scaled = Bitmap.createScaledBitmap(
                out,
                (out.width * scale).toInt().coerceAtLeast(1),
                (out.height * scale).toInt().coerceAtLeast(1),
                true,
            )
            if (scaled !== out) out.recycle()
            out = scaled
        }
        val ok = saveJpeg(out, File(path), quality)
        out.recycle()
        return ok
    }

    fun rotateFileInPlace(path: String, degrees: Int): Boolean {
        val src = decodeSampled(path, 3200) ?: return false
        val out = rotate(src, degrees)
        val tmp = File(path + ".tmp")
        val ok = saveJpeg(out, tmp, 96)
        if (ok) {
            File(path).delete()
            tmp.renameTo(File(path))
        } else {
            tmp.delete()
        }
        if (out !== src) out.recycle()
        src.recycle()
        return ok
    }

    fun thumbnail(bitmap: Bitmap, maxDim: Int = 480): Bitmap {
        val scale = maxDim.toFloat() / maxOf(bitmap.width, bitmap.height)
        if (scale >= 1f) return bitmap
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true,
        )
    }

    fun copyUriToFile(context: Context, uri: Uri, target: File): Boolean = runCatching {
        target.parentFile?.mkdirs()
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(target).use { output -> input.copyTo(output) }
        } ?: return false
        true
    }.getOrDefault(false)
}
