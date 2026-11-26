package com.scanpro.scanner.ui.settings

import android.content.Context

enum class LegalDoc(val title: String, val asset: String) {
    TERMS("用户协议", "legal/terms.txt"),
    PRIVACY("隐私政策", "legal/privacy.txt"),
    PERMISSIONS("权限说明", "legal/permissions.txt"),
    LICENSES("开源许可", "legal/licenses.txt"),
}

object LegalAssets {
    fun read(context: Context, vararg docs: LegalDoc): String? = runCatching {
        docs.joinToString("\n\n\n") { doc ->
            context.assets.open(doc.asset).bufferedReader().use { it.readText() }
        }
    }.getOrNull()
}
