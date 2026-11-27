package com.scanpro.scanner.update

import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class UpdateAsset(
    val name: String,
    val url: String,
    val size: Long,
    val digest: String?,
)

data class UpdateInfo(
    val tagName: String,
    val versionName: String,
    val changelog: String,
    val releaseUrl: String,
    val asset: UpdateAsset?,
    val apiNode: String,
    val downloadNode: String,
)

data class UpdateCheck(
    val info: UpdateInfo? = null,
    val error: String? = null,
)

object UpdateChecker {
    const val PROJECT = "Damianjiang/scanpro"
    const val PROJECT_URL = "https://github.com/$PROJECT"
    const val RELEASES_URL = "$PROJECT_URL/releases"
    const val LATEST_RELEASE_URL = "$RELEASES_URL/latest"

    private const val USER_AGENT = "ScanPro-Android"

    private val apiNodes = listOf(
        "https://api.github.com/repos/$PROJECT/releases/latest",
        "https://gh-proxy.com/https://api.github.com/repos/$PROJECT/releases/latest",
        "https://gh-proxy.org/https://api.github.com/repos/$PROJECT/releases/latest",
        "https://ghfast.top/https://api.github.com/repos/$PROJECT/releases/latest",
        "https://ghproxy.net/https://api.github.com/repos/$PROJECT/releases/latest",
        "https://ghproxy.cn/https://api.github.com/repos/$PROJECT/releases/latest",
        "https://ghproxy.link/https://api.github.com/repos/$PROJECT/releases/latest",
        "https://gh.ddlc.top/https://api.github.com/repos/$PROJECT/releases/latest",
        "https://ghproxy.1888866.xyz/https://api.github.com/repos/$PROJECT/releases/latest",
        "https://gh.h233.eu.org/https://api.github.com/repos/$PROJECT/releases/latest",
    )

    private val downloadNodes = listOf(
        "",
        "https://gh-proxy.com/",
        "https://gh-proxy.org/",
        "https://ghfast.top/",
        "https://ghproxy.net/",
        "https://ghproxy.cn/",
        "https://ghproxy.link/",
        "https://gh.ddlc.top/",
        "https://ghproxy.1888866.xyz/",
        "https://gh.h233.eu.org/",
    )

    suspend fun check(currentVersion: String): UpdateCheck {
        val latest = firstOf(apiNodes) { node -> fetchRelease(node) }
            ?: return UpdateCheck(error = "无法连接 GitHub 更新接口，请检查网络")
        val json = latest.second
        val tag = json.optString("tag_name").trim()
        if (tag.isBlank()) return UpdateCheck(error = "更新信息不完整")
        val version = versionFromTag(tag)
        if (!isNewer(version, currentVersion)) return UpdateCheck()

        val changelog = cleanChangelog(json.optString("body"))
        val releaseUrl = json.optString("html_url").ifBlank { RELEASES_URL }
        val asset = pickAsset(json)
        val downloadNode = if (asset != null) {
            firstOf(downloadNodes) { prefix -> probeDownload(prefix, asset.url) }
                ?.first
                ?: ""
        } else {
            ""
        }

        return UpdateCheck(
            info = UpdateInfo(
                tagName = tag,
                versionName = version,
                changelog = changelog,
                releaseUrl = releaseUrl,
                asset = asset,
                apiNode = nodeName(latest.first),
                downloadNode = nodeName(downloadNode),
            ),
        )
    }

    suspend fun download(
        asset: UpdateAsset,
        preferredNode: String,
        dest: File,
        onNode: (String) -> Unit = {},
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ): Result<File> = withContext(Dispatchers.IO) {
        val preferredPrefix = downloadNodes.firstOrNull { nodeName(it) == preferredNode } ?: preferredNode
        val ordered = buildList {
            add(preferredPrefix)
            downloadNodes.filterNot { it == preferredPrefix }.forEach { add(it) }
        }
        var lastError = "下载失败"
        ordered.forEach { prefix ->
            onNode(nodeName(prefix))
            val result = downloadOne(prefix, asset, dest, onProgress)
            result.onSuccess { return@withContext Result.success(it) }
            result.onFailure { lastError = it.message ?: lastError }
            if (dest.exists()) dest.delete()
        }
        Result.failure(IllegalStateException(lastError))
    }

    private fun fetchRelease(node: String): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(node).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 8000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (conn.responseCode !in 200..299) return null
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            if (text.length > 1_000_000) null else JSONObject(text)
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun probeDownload(prefix: String, assetUrl: String): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(prefix + assetUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 6000
                instanceFollowRedirects = true
                setRequestProperty("Range", "bytes=0-0")
                setRequestProperty("User-Agent", USER_AGENT)
            }
            val code = conn.responseCode
            if (code != 200 && code != 206) return false
            conn.inputStream.use { it.read() }
            true
        } catch (_: Throwable) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    private fun downloadOne(
        prefix: String,
        asset: UpdateAsset,
        dest: File,
        onProgress: (Long, Long) -> Unit,
    ): Result<File> {
        var conn: HttpURLConnection? = null
        return try {
            dest.parentFile?.mkdirs()
            conn = (URL(prefix + asset.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 20000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (conn.responseCode !in 200..299) return Result.failure(IllegalStateException("HTTP ${conn.responseCode}"))
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: asset.size
            var written = 0L
            FileOutputStream(dest).use { out ->
                conn.inputStream.use { input ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        written += read
                        onProgress(written, total)
                    }
                }
            }
            if (asset.size > 0 && written != asset.size) {
                return Result.failure(IllegalStateException("文件大小不一致"))
            }
            val digest = asset.digest?.removePrefix("sha256:")?.lowercase()
            if (!digest.isNullOrBlank() && sha256(dest) != digest) {
                return Result.failure(IllegalStateException("SHA256 校验失败"))
            }
            Result.success(dest)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            conn?.disconnect()
        }
    }

    private fun pickAsset(json: JSONObject): UpdateAsset? {
        val assets = json.optJSONArray("assets") ?: return null
        val apks = buildList {
            for (i in 0 until assets.length()) {
                val item = assets.optJSONObject(i) ?: continue
                val name = item.optString("name")
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                val url = item.optString("browser_download_url")
                if (url.isBlank()) continue
                add(
                    UpdateAsset(
                        name = name,
                        url = url,
                        size = item.optLong("size"),
                        digest = item.optString("digest").takeIf { it.isNotBlank() },
                    ),
                )
            }
        }
        if (apks.isEmpty()) return null
        val abis = Build.SUPPORTED_ABIS.orEmpty()
        val wantsArm64 = abis.any { it.contains("arm64", true) || it.contains("aarch64", true) }
        val wants32 = abis.any { it.contains("armeabi", true) || it.contains("armv7", true) }
        val named = if (wantsArm64) {
            apks.firstOrNull { it.name.contains("arm64", true) || it.name.contains("v8a", true) }
        } else if (wants32) {
            apks.firstOrNull { it.name.contains("armeabi", true) || it.name.contains("v7a", true) || it.name.contains("32", true) }
        } else null
        return named
            ?: apks.firstOrNull { asset ->
                !asset.name.contains("arm64", true) &&
                    !asset.name.contains("v8a", true) &&
                    !asset.name.contains("armeabi", true) &&
                    !asset.name.contains("v7a", true) &&
                    !asset.name.contains("32", true)
            }
            ?: apks.first()
    }

    private fun versionFromTag(tag: String): String {
        val dotted = Regex("""(?<![0-9])(\d+(?:\.\d+){1,3})(?![0-9])""")
            .findAll(tag)
            .map { it.groupValues[1] }
            .toList()
        if (dotted.isNotEmpty()) return dotted.last()
        return Regex("""\d+""").findAll(tag).lastOrNull()?.value ?: tag
    }

    private fun isNewer(latest: String, current: String): Boolean {
        val a = latest.split('.').mapNotNull { it.toIntOrNull() }
        val b = current.split('.').mapNotNull { it.toIntOrNull() }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun cleanChangelog(body: String): String {
        if (body.isBlank()) return "开发者没有填写本次更新说明。"
        return body
            .replace(Regex("""!\[[^\]]*]\([^)]*\)"""), "")
            .replace(Regex("""\[([^\]]+)]\([^)]*\)"""), "$1")
            .replace(Regex("""(?m)^#{1,6}\s*"""), "")
            .replace("**", "")
            .replace("`", "")
            .trim()
            .ifBlank { "开发者没有填写本次更新说明。" }
    }

    private fun nodeName(node: String): String {
        if (node.isBlank()) return "GitHub 直连"
        return runCatching { URL(node).host }.getOrDefault(node)
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private suspend fun <T : Any> firstOf(
        nodes: List<String>,
        block: (String) -> T?,
    ): Pair<String, T>? {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val channel = Channel<Pair<String, T>?>(nodes.size)
        nodes.forEach { node ->
            scope.launch {
                channel.send(runCatching { block(node) }.getOrNull()?.let { node to it })
            }
        }
        return try {
            withTimeoutOrNull(15000) {
                var received = 0
                while (received < nodes.size) {
                    val result = channel.receive()
                    received++
                    if (result != null) return@withTimeoutOrNull result
                }
                null
            }
        } finally {
            scope.cancel()
        }
    }
}
