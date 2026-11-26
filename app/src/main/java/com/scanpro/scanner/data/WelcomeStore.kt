package com.scanpro.scanner.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object WelcomeStore {
    private const val FILE = "scanpro_welcome"
    private lateinit var prefs: SharedPreferences

    var completed by mutableStateOf(false)
        private set

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        completed = prefs.getBoolean("completed", false)
    }

    fun complete(version: String) {
        completed = true
        if (!::prefs.isInitialized) return
        prefs.edit()
            .putBoolean("completed", true)
            .putString("accepted_version", version)
            .putLong("accepted_at", System.currentTimeMillis())
            .apply()
    }

    fun reset() {
        completed = false
        if (::prefs.isInitialized) prefs.edit().clear().apply()
    }
}
