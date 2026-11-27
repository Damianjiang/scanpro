package com.scanpro.scanner.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.security.MessageDigest

object UpdateInstaller {

    fun verify(context: Context, file: File): String? {
        if (!file.exists() || file.length() < 1_000_000L) return "安装包不完整"
        val pm = context.packageManager
        val flags = signatureFlags()
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: return "无法读取安装包"
        if (archive.packageName != context.packageName) return "安装包包名不一致"

        val current = runCatching { pm.getPackageInfo(context.packageName, flags) }.getOrNull()
            ?: return "无法读取当前应用签名"
        val currentCode = current.longVersionCodeCompat()
        val archiveCode = archive.longVersionCodeCompat()
        if (archiveCode <= currentCode) return "安装包版本没有高于当前版本"

        val currentSignatures = current.signaturesCompat()
        val archiveSignatures = archive.signaturesCompat()
        if (currentSignatures.isEmpty() || archiveSignatures.isEmpty()) return "无法校验安装包签名"
        if (currentSignatures != archiveSignatures) return "安装包签名与当前应用不一致"
        return null
    }

    fun install(context: Context, file: File): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(settings) }
                .onFailure { return "请手动允许安装未知应用后重试" }
            return "已打开安装权限设置，允许后返回再点“立即更新”"
        }
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(intent)
            null
        } catch (t: Throwable) {
            "无法打开系统安装器：${t.message ?: "未知错误"}"
        }
    }

    private fun signatureFlags(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        PackageManager.GET_SIGNING_CERTIFICATES
    } else {
        @Suppress("DEPRECATION")
        PackageManager.GET_SIGNATURES
    }

    private fun PackageInfo.longVersionCodeCompat(): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) longVersionCode else versionCode.toLong()

    @Suppress("DEPRECATION")
    private fun PackageInfo.signaturesCompat(): Set<String> {
        val list: Array<Signature>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            signingInfo?.apkContentsSigners
        } else {
            signatures
        }
        return list.orEmpty().map { signature ->
            val digest = MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
            digest.joinToString("") { "%02x".format(it) }
        }.toSet()
    }
}
