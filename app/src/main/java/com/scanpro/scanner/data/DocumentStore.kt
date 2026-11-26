package com.scanpro.scanner.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object DocumentStore {

    private lateinit var root: File
    private val mutex = Mutex()
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _docs = MutableStateFlow<List<ScanDoc>>(emptyList())
    val docs: StateFlow<List<ScanDoc>> = _docs.asStateFlow()

    private const val INDEX_NAME = "index.json"

    fun init(context: Context) {
        if (::root.isInitialized) return
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        root = File(base, "documents")
        if (!root.exists()) root.mkdirs()

        io.launch {
            mutex.withLock { _docs.value = readIndex() }
        }
    }

    fun docDir(docId: String): File = File(root, docId)

    fun file(docId: String, name: String): File = File(docDir(docId), name)

    fun defaultDocName(): String =
        "扫描_" + SimpleDateFormat("MMdd_HHmm", Locale.CHINA).format(Date())

    suspend fun get(docId: String): ScanDoc? = withContext(Dispatchers.IO) {
        _docs.value.firstOrNull { it.id == docId }
    }

    suspend fun createDocument(name: String = defaultDocName()): ScanDoc = withContext(Dispatchers.IO) {
        mutex.withLock {
            val id = UUID.randomUUID().toString().replace("-", "").take(12)
            File(root, id).mkdirs()
            val now = System.currentTimeMillis()
            val doc = ScanDoc(id = id, name = name, createdAt = now, updatedAt = now, pages = emptyList())
            persist(_docs.value + doc)
            doc
        }
    }

    suspend fun rename(docId: String, name: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            persist(_docs.value.map {
                if (it.id == docId) it.copy(name = name.trim().ifEmpty { it.name }, updatedAt = now()) else it
            })
        }
    }

    suspend fun deleteDocument(docId: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            docDir(docId).deleteRecursively()
            persist(_docs.value.filterNot { it.id == docId })
        }
    }

    suspend fun deleteDocuments(docIds: Collection<String>) = withContext(Dispatchers.IO) {
        if (docIds.isEmpty()) return@withContext
        mutex.withLock {
            val ids = docIds.toSet()
            ids.forEach { docDir(it).deleteRecursively() }
            persist(_docs.value.filterNot { it.id in ids })
        }
    }

    suspend fun mergeDocuments(docIds: List<String>): ScanDoc? = withContext(Dispatchers.IO) {
        val sources = docIds.distinct()
            .mapNotNull { id -> _docs.value.firstOrNull { it.id == id } }
            .filter { it.pages.isNotEmpty() }
        if (sources.size < 2) return@withContext null

        val name = "合并_" + SimpleDateFormat("MMdd_HHmm", Locale.CHINA).format(Date())
        val target = createDocument(name)
        val targetDir = docDir(target.id)
        var copied = 0

        sources.forEach { source ->
            val sourceDir = docDir(source.id)
            source.pages.forEach { page ->
                val finalSrc = File(sourceDir, page.finalFile)
                if (!finalSrc.exists()) return@forEach
                val fresh = ScanPage.create()
                val finalDst = File(targetDir, fresh.finalFile)
                if (!runCatching { finalSrc.copyTo(finalDst, overwrite = true) }.isSuccess) return@forEach

                val baseSrc = File(sourceDir, page.baseFile).takeIf { it.exists() } ?: finalSrc
                val thumbSrc = File(sourceDir, page.thumbFile).takeIf { it.exists() } ?: finalSrc
                runCatching { baseSrc.copyTo(File(targetDir, fresh.baseFile), overwrite = true) }
                runCatching { thumbSrc.copyTo(File(targetDir, fresh.thumbFile), overwrite = true) }

                addPage(
                    target.id,
                    fresh.copy(
                        filter = page.filter,
                        rotation = page.rotation,
                        width = page.width,
                        height = page.height,
                        ocrText = page.ocrText,
                    ),
                )
                copied++
            }
        }

        if (copied == 0) {
            deleteDocument(target.id)
            null
        } else {
            get(target.id)
        }
    }

    suspend fun addPage(docId: String, page: ScanPage) = withContext(Dispatchers.IO) {
        mutex.withLock {
            persist(_docs.value.map {
                if (it.id == docId) it.copy(pages = it.pages + page, updatedAt = now()) else it
            })
        }
    }

    suspend fun updatePage(docId: String, pageId: String, block: (ScanPage) -> ScanPage) =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                persist(_docs.value.map { doc ->
                    if (doc.id != docId) doc
                    else doc.copy(
                        pages = doc.pages.map { if (it.id == pageId) block(it) else it },
                        updatedAt = now(),
                    )
                })
            }
        }

    suspend fun deletePage(docId: String, pageId: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val doc = _docs.value.firstOrNull { it.id == docId } ?: return@withLock
            val page = doc.pages.firstOrNull { it.id == pageId } ?: return@withLock
            listOf(page.baseFile, page.finalFile, page.thumbFile).forEach {
                File(docDir(docId), it).delete()
            }
            persist(_docs.value.map {
                if (it.id == docId) it.copy(pages = it.pages.filterNot { p -> p.id == pageId }, updatedAt = now())
                else it
            })
        }
    }

    suspend fun movePage(docId: String, from: Int, to: Int) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val doc = _docs.value.firstOrNull { it.id == docId } ?: return@withLock
            if (from !in doc.pages.indices || to !in doc.pages.indices || from == to) return@withLock
            val mutable = doc.pages.toMutableList()
            val item = mutable.removeAt(from)
            mutable.add(to, item)
            persist(_docs.value.map {
                if (it.id == docId) it.copy(pages = mutable, updatedAt = now()) else it
            })
        }
    }

    fun docSizeBytes(doc: ScanDoc): Long =
        doc.pages.sumOf { p ->
            File(docDir(doc.id), p.finalFile).length() + File(docDir(doc.id), p.baseFile).length()
        }

    private fun now() = System.currentTimeMillis()

    private fun persist(list: List<ScanDoc>) {
        _docs.value = list.sortedByDescending { it.updatedAt }
        runCatching {
            val arr = JSONArray()
            _docs.value.forEach { arr.put(it.toJson()) }
            val json = JSONObject().put("version", 1).put("documents", arr)
            File(root, INDEX_NAME).writeText(json.toString(), Charsets.UTF_8)
        }
    }

    private fun readIndex(): List<ScanDoc> {
        val f = File(root, INDEX_NAME)
        if (!f.exists()) return emptyList()
        return runCatching {
            val json = JSONObject(f.readText(Charsets.UTF_8))
            val arr = json.optJSONArray("documents") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) add(ScanDoc.fromJson(arr.getJSONObject(i)))
            }
        }.getOrElse { emptyList() }.sortedByDescending { it.updatedAt }
    }
}
