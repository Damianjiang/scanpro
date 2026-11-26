package com.scanpro.scanner.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object MediaExporter {

    private fun stamp(): String = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(Date())

    private fun safeName(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifEmpty { "扫描文档" }

    suspend fun exportImages(context: Context, files: List<File>, docName: String): List<Uri> =
        withContext(Dispatchers.IO) {
            val out = ArrayList<Uri>()
            files.forEachIndexed { index, file ->
                val bmp = ImageOps.decodeSampled(file, 3000) ?: return@forEachIndexed
                val name = "${safeName(docName)}_${index + 1}.jpg"
                val uri = runCatching {
                    saveBitmap(context, bmp, name, Bitmap.CompressFormat.JPEG, "image/jpeg")
                }.getOrNull()
                bmp.recycle()
                if (uri != null) out.add(uri)
            }
            out
        }

    suspend fun exportPngImages(context: Context, files: List<File>, docName: String): List<Uri> =
        withContext(Dispatchers.IO) {
            val out = ArrayList<Uri>()
            files.forEachIndexed { index, file ->
                val bmp = ImageOps.decodeSampled(file, 3000) ?: return@forEachIndexed
                val name = "${safeName(docName)}_${index + 1}.png"
                val uri = runCatching {
                    saveBitmap(context, bmp, name, Bitmap.CompressFormat.PNG, "image/png")
                }.getOrNull()
                bmp.recycle()
                if (uri != null) out.add(uri)
            }
            out
        }

    suspend fun exportDocx(context: Context, files: List<File>, docName: String): Uri? =
        withContext(Dispatchers.IO) {
            val cache = File(context.cacheDir, "docx_${stamp()}.docx")
            if (!DocxExporter.build(files, cache)) {
                cache.delete()
                return@withContext null
            }
            val uri = runCatching {
                cache.inputStream().use { input ->
                    saveStreamToDownloads(
                        context,
                        "${safeName(docName)}_${stamp()}.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        input,
                    )
                }
            }.getOrNull()
            cache.delete()
            uri
        }

    suspend fun exportReflowPdf(context: Context, docName: String, text: String): Uri? =
        withContext(Dispatchers.IO) {
            val cache = File(context.cacheDir, "reflow_${stamp()}.pdf")
            if (!TextPdfExporter.build(docName, text, cache)) {
                cache.delete()
                return@withContext null
            }
            val uri = runCatching {
                cache.inputStream().use { input ->
                    saveStreamToDownloads(context, "${safeName(docName)}_文字重排_${stamp()}.pdf", "application/pdf", input)
                }
            }.getOrNull()
            cache.delete()
            uri
        }

    suspend fun exportLongImage(context: Context, files: List<File>, docName: String): Uri? =
        withContext(Dispatchers.IO) {
            val cache = File(context.cacheDir, "long_${stamp()}.jpg")
            if (!PdfExporter.buildLongImage(files, cache)) return@withContext null
            val bmp = ImageOps.decodeSampled(cache, 3000) ?: return@withContext null
            val uri = runCatching {
                saveBitmap(context, bmp, "${safeName(docName)}_长图.jpg", Bitmap.CompressFormat.JPEG, "image/jpeg")
            }.getOrNull()
            bmp.recycle()
            cache.delete()
            uri
        }

    suspend fun exportText(context: Context, docName: String, text: String): Uri? =
        withContext(Dispatchers.IO) {
            val name = "${safeName(docName)}_${stamp()}.txt"
            runCatching { saveBytesToDownloads(context, name, "text/plain", text.toByteArray()) }.getOrNull()
        }

    suspend fun copyPdfToDownloads(context: Context, pdf: File, docName: String): Uri? =
        withContext(Dispatchers.IO) {
            val name = "${safeName(docName)}_${stamp()}.pdf"
            runCatching {
                pdf.inputStream().use { input ->
                    saveStreamToDownloads(context, name, "application/pdf", input)
                }
            }.getOrNull()
        }

    fun shareFile(context: Context, uri: Uri, mime: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun shareImages(context: Context, uris: List<Uri>, title: String, mime: String = "image/jpeg") {
        if (uris.isEmpty()) return
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = mime
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun uriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()


    private fun saveBitmap(
        context: Context,
        bitmap: Bitmap,
        name: String,
        format: Bitmap.CompressFormat,
        mime: String,
    ): Uri {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/ScanPro")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("无法写入相册")
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(format, if (format == Bitmap.CompressFormat.PNG) 100 else 94, out)
            } ?: error("无法打开输出流")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
            return uri
        }
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "ScanPro")
        dir.mkdirs()
        val file = File(dir, name)
        file.outputStream().use { out -> bitmap.compress(format, if (format == Bitmap.CompressFormat.PNG) 100 else 94, out) }
        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mime), null)
        return Uri.fromFile(file)
    }

    private fun saveBytesToDownloads(context: Context, name: String, mime: String, bytes: ByteArray): Uri =
        saveStreamToDownloads(context, name, mime, bytes.inputStream())

    private fun saveStreamToDownloads(context: Context, name: String, mime: String, input: java.io.InputStream): Uri {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/ScanPro")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("无法写入下载目录")
            context.contentResolver.openOutputStream(uri)?.use { out -> input.copyTo(out) }
                ?: error("无法打开输出流")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
            return uri
        }
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "ScanPro")
        dir.mkdirs()
        val file = File(dir, name)
        file.outputStream().use { out -> input.copyTo(out) }
        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mime), null)
        return Uri.fromFile(file)
    }
}
