package com.scanpro.scanner.data

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object ImportInbox {
    var pending by mutableStateOf<List<Uri>>(emptyList())
        private set

    fun push(uris: List<Uri>) {
        val valid = uris.filter { it.scheme != null }
        if (valid.isNotEmpty()) pending = (pending + valid).distinct()
    }

    fun take(): List<Uri> {
        val value = pending
        pending = emptyList()
        return value
    }
}
