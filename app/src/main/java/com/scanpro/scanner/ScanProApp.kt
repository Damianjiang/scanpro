package com.scanpro.scanner

import android.app.Application
import android.os.Build
import com.scanpro.scanner.crash.CrashHandler
import com.scanpro.scanner.data.DocumentStore

class ScanProApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (processName().endsWith(":crash")) return
        CrashHandler.install(this)
        DocumentStore.init(this)
    }

    private fun processName(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) return getProcessName()
        return runCatching {
            java.io.File("/proc/self/cmdline").readText().trimEnd('\u0000')
        }.getOrDefault(packageName)
    }
}
