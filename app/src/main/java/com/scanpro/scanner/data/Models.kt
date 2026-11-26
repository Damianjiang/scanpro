package com.scanpro.scanner.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ScanFilter(val label: String) {
    ORIGINAL("原图"),
    ENHANCE("智能高清"),
    SHADOW("去阴影"),
    BW("黑白"),
    GRAY("灰度"),
    MAGIC("增强色彩"),
    INK("省墨"),
    EXAM("试卷清晰"),
    HANDWRITING("去手写"),
}

data class ScanPage(
    val id: String,
    val baseFile: String,
    val finalFile: String,
    val thumbFile: String,
    val filter: ScanFilter = ScanFilter.ENHANCE,
    val rotation: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
    val ocrText: String? = null,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("baseFile", baseFile)
        put("finalFile", finalFile)
        put("thumbFile", thumbFile)
        put("filter", filter.name)
        put("rotation", rotation)
        put("width", width)
        put("height", height)
        put("addedAt", addedAt)
        ocrText?.let { put("ocr", it) }
    }

    companion object {
        fun fromJson(o: JSONObject): ScanPage = ScanPage(
            id = o.getString("id"),
            baseFile = o.getString("baseFile"),
            finalFile = o.getString("finalFile"),
            thumbFile = o.getString("thumbFile"),
            filter = runCatching { ScanFilter.valueOf(o.optString("filter", "ENHANCE")) }
                .getOrDefault(ScanFilter.ENHANCE),
            rotation = o.optInt("rotation", 0),
            width = o.optInt("width", 0),
            height = o.optInt("height", 0),
            addedAt = o.optLong("addedAt", System.currentTimeMillis()),
            ocrText = o.optString("ocr").takeIf { it.isNotEmpty() && o.has("ocr") },
        )

        fun create(): ScanPage {
            val pid = UUID.randomUUID().toString().replace("-", "").take(12)
            return ScanPage(
                id = pid,
                baseFile = "p_${pid}_base.jpg",
                finalFile = "p_${pid}.jpg",
                thumbFile = "p_${pid}_thumb.jpg",
            )
        }
    }
}

data class ScanDoc(
    val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pages: List<ScanPage>,
) {
    val pageCount: Int get() = pages.size

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("createdAt", createdAt)
        put("updatedAt", updatedAt)
        put("pages", JSONArray().apply { pages.forEach { put(it.toJson()) } })
    }

    companion object {
        fun fromJson(o: JSONObject): ScanDoc = ScanDoc(
            id = o.getString("id"),
            name = o.getString("name"),
            createdAt = o.optLong("createdAt"),
            updatedAt = o.optLong("updatedAt"),
            pages = buildList {
                val arr = o.optJSONArray("pages") ?: JSONArray()
                for (i in 0 until arr.length()) add(ScanPage.fromJson(arr.getJSONObject(i)))
            },
        )
    }
}
