package com.scanpro.scanner.ui

import android.app.Application
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.scanpro.scanner.BuildConfig
import com.scanpro.scanner.data.DocumentStore
import com.scanpro.scanner.data.ScanDoc
import com.scanpro.scanner.data.ScanFilter
import com.scanpro.scanner.data.ScanPage
import com.scanpro.scanner.data.SettingsStore
import com.scanpro.scanner.ocr.OcrEngine
import com.scanpro.scanner.update.UpdateChecker
import com.scanpro.scanner.update.UpdateInfo
import com.scanpro.scanner.update.UpdateInstaller
import com.scanpro.scanner.util.DocDetector
import com.scanpro.scanner.util.EraseStroke
import com.scanpro.scanner.util.Eraser
import com.scanpro.scanner.util.Filters
import com.scanpro.scanner.util.ImageOps
import com.scanpro.scanner.util.MediaExporter
import com.scanpro.scanner.util.PdfExporter
import com.scanpro.scanner.util.PdfImporter
import com.scanpro.scanner.util.Perspective
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val context get() = getApplication<Application>()

    val docs = DocumentStore.docs

    var importing by mutableStateOf(false)
        private set
    var importStatus by mutableStateOf("")
        private set

    var originalPath by mutableStateOf<String?>(null)
        private set
    var workingPath by mutableStateOf<String?>(null)
        private set
    var quad by mutableStateOf<FloatArray?>(null)
        private set
    var filter by mutableStateOf(ScanFilter.ENHANCE)
        private set
    var targetDocId by mutableStateOf<String?>(null)
        private set
    var editingPageId by mutableStateOf<String?>(null)
        private set
    var editReturnRoute by mutableStateOf<String?>(null)
        private set
    var lastSavedPageId by mutableStateOf<String?>(null)
        private set

    val isEditingPage: Boolean get() = editingPageId != null

    var busy by mutableStateOf(false)
        private set
    var busyStatus by mutableStateOf("")
        private set

    var updateChecking by mutableStateOf(false)
        private set
    var updateInfo by mutableStateOf<UpdateInfo?>(null)
        private set
    var updateVisible by mutableStateOf(false)
        private set
    var updateStatus by mutableStateOf("")
        private set
    var updateError by mutableStateOf<String?>(null)
        private set
    var updateDownloading by mutableStateOf(false)
        private set
    var updateProgress by mutableStateOf(0f)
        private set

    var preferBatch by mutableStateOf(false)
        private set

    var preferExam by mutableStateOf(false)
        private set

    var ocrBusy by mutableStateOf(false)
        private set
    var ocrStatus by mutableStateOf("")
        private set
    var ocrText by mutableStateOf("")
        private set
    var ocrDocId by mutableStateOf<String?>(null)
        private set

    var exportBusy by mutableStateOf(false)
        private set
    var exportStatus by mutableStateOf("")
        private set

    fun resetScan(target: String? = null) {
        originalPath = null
        workingPath = null
        quad = null
        filter = SettingsStore.settings.defaultFilter
        targetDocId = target
        editingPageId = null
        editReturnRoute = null
        busy = false
        busyStatus = ""
    }

    fun checkForUpdates(manual: Boolean = false) {
        if (updateChecking || updateDownloading) return
        updateChecking = true
        updateStatus = if (manual) "正在检查更新" else ""
        updateError = null
        viewModelScope.launch {
            val result = UpdateChecker.check(BuildConfig.VERSION_NAME)
            updateChecking = false
            val info = result.info
            if (info != null) {
                updateInfo = info
                updateStatus = "发现新版本 v${info.versionName}"
                updateVisible = true
            } else if (manual) {
                updateStatus = result.error ?: "当前已是最新版本"
            }
        }
    }

    fun dismissUpdate() {
        if (updateDownloading) return
        updateVisible = false
    }

    fun openUpdatePage() {
        val url = updateInfo?.releaseUrl ?: UpdateChecker.RELEASES_URL
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            updateError = "没有找到可打开链接的应用"
        }
    }

    fun installUpdate() {
        val info = updateInfo ?: return
        val asset = info.asset ?: run {
            openUpdatePage()
            return
        }
        if (updateDownloading) return
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val dest = File(dir, "scanpro-${info.versionName}.apk")
        if (dest.exists()) {
            val cachedError = UpdateInstaller.verify(context, dest)
            if (cachedError == null) {
                updateProgress = 1f
                val installMessage = UpdateInstaller.install(context, dest)
                if (installMessage == null) {
                    updateVisible = false
                    updateStatus = "已打开系统安装器"
                } else {
                    updateStatus = installMessage
                    if (installMessage.contains("无法")) updateError = installMessage
                }
                return
            }
            dest.delete()
        }
        updateDownloading = true
        updateProgress = 0f
        updateError = null
        updateStatus = "正在测试下载节点"
        viewModelScope.launch {
            var shownPercent = -1
            val result = UpdateChecker.download(
                asset = asset,
                preferredNode = info.downloadNode,
                dest = dest,
                onNode = { node ->
                    viewModelScope.launch { updateStatus = "正在通过 $node 下载" }
                },
                onProgress = { done, total ->
                    val percent = if (total > 0) ((done * 100) / total).toInt() else 0
                    if (percent != shownPercent) {
                        shownPercent = percent
                        val value = if (total > 0) done.toFloat() / total else 0f
                        viewModelScope.launch {
                            updateProgress = value
                            updateStatus = if (total > 0) "正在下载 $percent%" else "正在下载"
                        }
                    }
                },
            )
            updateDownloading = false
            result.onSuccess { file ->
                val verifyError = UpdateInstaller.verify(context, file)
                if (verifyError != null) {
                    updateError = verifyError
                    updateStatus = "安装包校验失败"
                    file.delete()
                    return@onSuccess
                }
                updateProgress = 1f
                val installMessage = UpdateInstaller.install(context, file)
                if (installMessage == null) {
                    updateVisible = false
                    updateStatus = "已打开系统安装器"
                } else {
                    updateStatus = installMessage
                    if (installMessage.contains("无法")) updateError = installMessage
                }
            }.onFailure { failure ->
                updateError = failure.message ?: "下载失败，请换一个网络或前往 GitHub 下载"
                updateStatus = "下载失败"
            }
        }
    }

    fun beginPageEdit(docId: String, page: ScanPage, returnRoute: String? = null): Boolean {
        val base = DocumentStore.file(docId, page.baseFile)
        if (!base.exists()) return false
        val temp = File(context.cacheDir, "edit_${System.currentTimeMillis()}.jpg")
        runCatching { base.copyTo(temp, overwrite = true) }.onFailure { return false }
        originalPath = temp.absolutePath
        workingPath = null
        quad = null
        filter = page.filter
        targetDocId = docId
        editingPageId = page.id
        editReturnRoute = returnRoute
        busy = false
        busyStatus = ""
        return true
    }

    fun cancelPageEdit() {
        editingPageId = null
        editReturnRoute = null
        discardWorking()
        originalPath?.let { path ->
            val file = File(path)
            if (file.name.startsWith("edit_")) file.delete()
        }
        originalPath = null
    }

    fun setCaptured(path: String, target: String? = null) {
        originalPath = path
        workingPath = null
        quad = null
        filter = SettingsStore.settings.defaultFilter
        targetDocId = target
    }

    fun armBatchMode() {
        preferBatch = true
    }

    fun consumeBatchPreference(): Boolean {
        val value = preferBatch
        preferBatch = false
        return value
    }

    fun armExamMode() {
        preferExam = true
    }

    fun consumeExamPreference(): Boolean {
        val value = preferExam
        preferExam = false
        return value
    }

    suspend fun prepareBatchDoc(target: String?): String =
        target ?: withContext(Dispatchers.IO) { DocumentStore.createDocument().id }

    suspend fun appendAutoPage(
        path: String,
        docId: String,
        maxDim: Int = 2800,
        filter: ScanFilter = SettingsStore.settings.defaultFilter,
    ): Boolean = withContext(Dispatchers.IO) {
        processImported(File(path), docId, maxDim, filter)
    }

    fun updateQuad(q: FloatArray) { quad = q }

    fun updateFilter(f: ScanFilter) { filter = f }

    suspend fun detectQuad(): FloatArray? {
        val path = originalPath ?: return null
        val bmp = withContext(Dispatchers.IO) { ImageOps.decodeSampled(path, 1400) } ?: return null
        val q = withContext(Dispatchers.Default) { DocDetector.detectOrNull(bmp) }
        bmp.recycle()
        if (q != null) quad = q
        return q
    }

    suspend fun rotateOriginal(degrees: Int): Boolean {
        val path = originalPath ?: return false
        busy = true
        busyStatus = "正在旋转"
        val ok = withContext(Dispatchers.IO) { ImageOps.rotateFileInPlace(path, degrees) }
        busy = false
        if (ok) {
            quad = null
            detectQuad()
        }
        return ok
    }

    suspend fun warpToWorking(): Boolean {
        val path = originalPath ?: return false
        val q = quad ?: DocDetector.fullFrame()
        busy = true
        busyStatus = "正在校正透视"
        val savedPath = withContext(Dispatchers.IO) {
            val src = ImageOps.decodeSampled(path, 2800) ?: return@withContext null
            val out = Perspective.warp(src, q, 2800)
            val cache = File(context.cacheDir, "work_${System.currentTimeMillis()}.jpg")
            val saved = ImageOps.saveJpeg(out, cache, 94)
            if (out !== src) out.recycle()
            src.recycle()
            if (saved) cache.absolutePath else null
        }
        busy = false
        if (savedPath != null) {
            workingPath = savedPath
            return true
        }
        return false
    }

    suspend fun savePage(): String? {
        val work = workingPath ?: return null
        busy = true
        busyStatus = if (editingPageId != null) "正在保存页面修改" else "正在保存页面"
        val docId = targetDocId ?: withContext(Dispatchers.IO) { DocumentStore.createDocument().id }
        val editId = editingPageId
        val existingPage = if (editId != null) {
            DocumentStore.get(docId)?.pages?.firstOrNull { it.id == editId }
        } else null
        var savedPageId: String? = null
        val result = withContext(Dispatchers.IO) {
            val docDir = DocumentStore.docDir(docId)
            docDir.mkdirs()
            val page = existingPage ?: ScanPage.create()
            val base = File(work)
            if (!base.exists()) return@withContext null
            base.copyTo(File(docDir, page.baseFile), overwrite = true)

            val src = ImageOps.decodeSampled(work, 2800) ?: return@withContext null
            val filtered = Filters.apply(src, filter)
            val finalFile = File(docDir, page.finalFile)
            ImageOps.saveJpeg(filtered, finalFile, 92)

            val thumb = ImageOps.thumbnail(filtered, 420)
            ImageOps.saveJpeg(thumb, File(docDir, page.thumbFile), 86)
            if (thumb !== filtered) thumb.recycle()

            val updated = page.copy(
                filter = filter,
                width = filtered.width,
                height = filtered.height,
                ocrText = null,
            )
            if (filtered !== src) filtered.recycle()
            src.recycle()
            if (existingPage != null) {
                DocumentStore.updatePage(docId, existingPage.id) { updated }
            } else {
                DocumentStore.addPage(docId, updated)
            }
            savedPageId = updated.id
            docId
        }
        if (result != null) {
            lastSavedPageId = savedPageId
            editingPageId = null
            editReturnRoute = null
            originalPath?.let { path ->
                val file = File(path)
                if (file.name.startsWith("edit_")) file.delete()
            }
        }
        busy = false
        return result
    }

    fun discardWorking() {
        workingPath?.let { File(it).delete() }
        workingPath = null
    }

    private val importLock = Mutex()

    fun importIncoming(
        uris: List<Uri>,
        target: String?,
        onDone: (String?) -> Unit = {},
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            importLock.withLock {
                importing = true
                var docId = target ?: withContext(Dispatchers.IO) { DocumentStore.createDocument().id }
                var success = 0
                try {
                    for ((index, uri) in uris.withIndex()) {
                        val isPdf = isPdf(uri)
                        if (isPdf) {
                            importStatus = "正在读取 PDF ${index + 1}/${uris.size}"
                            val pages = runCatching {
                                PdfImporter.render(context, uri, 2200) { current, total ->
                                    importStatus = "PDF 第 ${current + 1}/$total 页"
                                }
                            }.getOrDefault(emptyList())
                            for ((pageIndex, file) in pages.withIndex()) {
                                importStatus = "正在处理 PDF 第 ${pageIndex + 1}/${pages.size} 页"
                                val added = withContext(Dispatchers.IO) {
                                    processImported(file, docId, 2200).also { file.delete() }
                                }
                                if (added) success++
                            }
                        } else {
                            importStatus = "正在处理 ${index + 1}/${uris.size}"
                            val temp = File(context.cacheDir, "import_${System.currentTimeMillis()}_$index.jpg")
                            val added = withContext(Dispatchers.IO) {
                                if (!ImageOps.copyUriToFile(context, uri, temp)) return@withContext false
                                ImageOps.normalizePhoto(temp.absolutePath, 2800)
                                processImported(temp, docId).also { temp.delete() }
                            }
                            if (added) success++
                        }
                    }
                } finally {
                    importing = false
                    importStatus = ""
                }
                if (success == 0 && target == null) {
                    withContext(Dispatchers.IO) { DocumentStore.deleteDocument(docId) }
                    onDone(null)
                } else {
                    onDone(docId)
                }
            }
        }
    }

    fun importImages(uris: List<Uri>, target: String?, onDone: (String?) -> Unit = {}) {
        importIncoming(uris, target, onDone)
    }

    private fun isPdf(uri: Uri): Boolean {
        val mime = context.contentResolver.getType(uri)
        if (mime == "application/pdf") return true
        val name = uri.lastPathSegment ?: return false
        return name.endsWith(".pdf", ignoreCase = true)
    }

    private suspend fun processImported(
        temp: File,
        docId: String,
        maxDim: Int = 2800,
        filter: ScanFilter = SettingsStore.settings.defaultFilter,
    ): Boolean = withContext(Dispatchers.IO) {
        val src = ImageOps.decodeOrientedSampled(temp.absolutePath, maxDim) ?: return@withContext false
        val q = DocDetector.detect(src)
        val warped = Perspective.warp(src, q, maxDim)
        if (warped !== src) src.recycle()

        val docDir = DocumentStore.docDir(docId)
        docDir.mkdirs()
        val page = ScanPage.create()
        ImageOps.saveJpeg(warped, File(docDir, page.baseFile), 94)

        val filtered = Filters.apply(warped, filter)
        ImageOps.saveJpeg(filtered, File(docDir, page.finalFile), 92)
        val thumb = ImageOps.thumbnail(filtered, 420)
        ImageOps.saveJpeg(thumb, File(docDir, page.thumbFile), 86)
        if (thumb !== filtered) thumb.recycle()

        val updated = page.copy(
            filter = filter,
            width = filtered.width,
            height = filtered.height,
        )
        if (filtered !== warped) filtered.recycle()
        warped.recycle()
        DocumentStore.addPage(docId, updated)
        true
    }

    suspend fun setPageFilter(docId: String, doc: ScanDoc, page: ScanPage, f: ScanFilter) {
        busy = true
        busyStatus = "正在应用滤镜"
        withContext(Dispatchers.IO) { applyPageFilter(docId, page, f) }
        busy = false
    }

    suspend fun saveErasedPage(docId: String, page: ScanPage, strokes: List<EraseStroke>): Boolean {
        if (strokes.isEmpty()) return true
        busy = true
        busyStatus = "正在覆盖笔迹"
        val result = withContext(Dispatchers.IO) {
            val target = DocumentStore.file(docId, page.finalFile)
            val src = ImageOps.decodeSampled(target, 2200) ?: return@withContext false
            val out = Eraser.apply(src, strokes)
            val ok = ImageOps.saveJpeg(out, target, 92)
            val thumb = ImageOps.thumbnail(out, 420)
            ImageOps.saveJpeg(thumb, DocumentStore.file(docId, page.thumbFile), 86)
            val width = out.width
            val height = out.height
            if (thumb !== out) thumb.recycle()
            if (out !== src) out.recycle()
            src.recycle()
            if (ok) {
                DocumentStore.updatePage(docId, page.id) {
                    it.copy(width = width, height = height, ocrText = null)
                }
            }
            ok
        }
        busy = false
        return result
    }

    suspend fun setAllPagesFilter(doc: ScanDoc, f: ScanFilter) {
        if (doc.pages.isEmpty()) return
        val pending = doc.pages.filter { it.filter != f }
        if (pending.isEmpty()) return

        var completedCount = 0
        val total = pending.size
        busy = true
        busyStatus = "正在准备 $total 页"
        try {
            withContext(Dispatchers.IO) {
                val memoryClass = (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)
                    ?.memoryClass ?: 192
                val parallel = if (memoryClass >= 256 && total > 1) 2 else 1
                val gate = Semaphore(parallel)
                val done = AtomicInteger(0)
                coroutineScope {
                    pending.map { page ->
                        async(Dispatchers.IO) {
                            gate.withPermit {
                                runCatching { applyPageFilter(doc.id, page, f, maxDim = 2200) }
                                completedCount = done.incrementAndGet()
                                withContext(Dispatchers.Main) {
                                    busyStatus = "正在应用滤镜 $completedCount/$total"
                                }
                            }
                        }
                    }.awaitAll()
                }
            }
        } finally {
            busy = false
            busyStatus = ""
        }
    }

    private suspend fun applyPageFilter(
        docId: String,
        page: ScanPage,
        f: ScanFilter,
        maxDim: Int = 2800,
    ) {
        val baseFile = DocumentStore.file(docId, page.baseFile)
        if (!baseFile.exists()) return
        val src = ImageOps.decodeSampled(baseFile, maxDim) ?: return
        val filtered = Filters.apply(src, f)
        val w = filtered.width
        val h = filtered.height
        ImageOps.saveJpeg(filtered, DocumentStore.file(docId, page.finalFile), 92)
        val thumb = ImageOps.thumbnail(filtered, 420)
        ImageOps.saveJpeg(thumb, DocumentStore.file(docId, page.thumbFile), 86)
        if (thumb !== filtered) thumb.recycle()
        if (filtered !== src) filtered.recycle()
        src.recycle()
        DocumentStore.updatePage(docId, page.id) {
            it.copy(filter = f, ocrText = null, width = w, height = h)
        }
    }

    suspend fun rotatePage(docId: String, page: ScanPage, degrees: Int = 90) {
        busy = true
        busyStatus = "正在旋转页面"
        withContext(Dispatchers.IO) {
            val base = DocumentStore.file(docId, page.baseFile)
            val fin = DocumentStore.file(docId, page.finalFile)
            ImageOps.rotateFileInPlace(base.absolutePath, degrees)
            ImageOps.rotateFileInPlace(fin.absolutePath, degrees)
            val bmp = ImageOps.decodeSampled(fin, 520)
            if (bmp != null) {
                ImageOps.saveJpeg(bmp, DocumentStore.file(docId, page.thumbFile), 86)
                val w = bmp.width
                val h = bmp.height
                bmp.recycle()
                DocumentStore.updatePage(docId, page.id) { it.copy(rotation = (it.rotation + degrees) % 360, ocrText = null, width = w, height = h) }
            }
        }
        busy = false
    }

    suspend fun exportPdf(docId: String, options: PdfExporter.Options): Uri? {
        val doc = DocumentStore.get(docId)
        if (doc == null) {
            exportBusy = false
            return null
        }
        exportBusy = true
        exportStatus = "正在生成 PDF"
        val files = doc.pages.map { DocumentStore.file(docId, it.finalFile) }
        val cache = File(context.cacheDir, "export_${System.currentTimeMillis()}.pdf")
        val ok = withContext(Dispatchers.IO) { PdfExporter.build(files, cache, options) }
        exportBusy = false
        if (!ok) return null
        val uri = withContext(Dispatchers.IO) { MediaExporter.copyPdfToDownloads(context, cache, doc.name) }
        cache.delete()
        return uri
    }

    suspend fun exportImages(docId: String): List<Uri> {
        val doc = DocumentStore.get(docId)
        if (doc == null) {
            exportBusy = false
            return emptyList()
        }
        exportBusy = true
        exportStatus = "正在导出图片"
        val files = doc.pages.map { DocumentStore.file(docId, it.finalFile) }
        val result = withContext(Dispatchers.IO) { MediaExporter.exportImages(context, files, doc.name) }
        exportBusy = false
        return result
    }

    suspend fun exportPngImages(docId: String): List<Uri> {
        val doc = DocumentStore.get(docId) ?: return emptyList()
        exportBusy = true
        exportStatus = "正在导出 PNG"
        val files = doc.pages.map { DocumentStore.file(docId, it.finalFile) }
        val result = withContext(Dispatchers.IO) { MediaExporter.exportPngImages(context, files, doc.name) }
        exportBusy = false
        return result
    }

    suspend fun exportDocx(docId: String): Uri? {
        val doc = DocumentStore.get(docId) ?: return null
        if (doc.pages.isEmpty()) return null
        exportBusy = true
        exportStatus = "正在生成 Word 文档"
        val files = doc.pages.map { DocumentStore.file(docId, it.finalFile) }
        val uri = withContext(Dispatchers.IO) { MediaExporter.exportDocx(context, files, doc.name) }
        exportBusy = false
        return uri
    }

    suspend fun exportExamReflow(docId: String): Uri? {
        val doc = DocumentStore.get(docId) ?: return null
        if (doc.pages.isEmpty()) return null
        exportBusy = true
        exportStatus = "正在识别试卷文字"
        val text = runOcr(docId)
        if (text.isBlank()) {
            exportBusy = false
            return null
        }
        exportStatus = "正在重排文字版面"
        val uri = withContext(Dispatchers.IO) { MediaExporter.exportReflowPdf(context, doc.name, text) }
        exportBusy = false
        return uri
    }

    suspend fun exportLongImage(docId: String): Uri? {
        val doc = DocumentStore.get(docId)
        if (doc == null) {
            exportBusy = false
            return null
        }
        exportBusy = true
        exportStatus = "正在生成长图"
        val files = doc.pages.map { DocumentStore.file(docId, it.finalFile) }
        val uri = withContext(Dispatchers.IO) { MediaExporter.exportLongImage(context, files, doc.name) }
        exportBusy = false
        return uri
    }

    suspend fun exportText(docId: String, text: String): Uri? {
        val doc = DocumentStore.get(docId) ?: return null
        return withContext(Dispatchers.IO) { MediaExporter.exportText(context, doc.name, text) }
    }

    suspend fun runOcr(docId: String): String {
        val doc = DocumentStore.get(docId) ?: return ""
        ocrDocId = docId
        ocrBusy = true
        val sb = StringBuilder()
        val total = doc.pages.size
        doc.pages.forEachIndexed { index, page ->
            ocrStatus = "正在识别 ${index + 1}/$total"
            val text = withContext(Dispatchers.IO) {
                OcrEngine.recognizeFile(DocumentStore.file(docId, page.baseFile))
            }
            DocumentStore.updatePage(docId, page.id) { it.copy(ocrText = text) }
            if (total > 1) sb.append("【第 ${index + 1} 页】\n")
            sb.append(text).append("\n\n")
        }
        ocrStatus = ""
        ocrBusy = false
        return sb.toString().trim()
    }

    fun cachedOcr(): String = ocrText

    fun updateOcrText(text: String) { ocrText = text }

    fun deleteDoc(doc: ScanDoc, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            DocumentStore.deleteDocument(doc.id)
            onDone()
        }
    }

    fun deleteDocs(ids: Set<String>, onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            DocumentStore.deleteDocuments(ids)
            onDone(ids.size)
        }
    }

    fun mergeDocs(ids: List<String>, onDone: (String?) -> Unit = {}) {
        viewModelScope.launch {
            val merged = DocumentStore.mergeDocuments(ids)
            onDone(merged?.id)
        }
    }

    fun renameDoc(doc: ScanDoc, name: String) {
        viewModelScope.launch { DocumentStore.rename(doc.id, name) }
    }

    fun movePage(docId: String, from: Int, to: Int) {
        viewModelScope.launch { DocumentStore.movePage(docId, from, to) }
    }

    fun deletePage(docId: String, pageId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            DocumentStore.deletePage(docId, pageId)
            onDone()
        }
    }
}
