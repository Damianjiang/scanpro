package com.scanpro.scanner.util

import org.opencv.android.OpenCVLoader

object OpenCvEngine {

    @Volatile
    var ready: Boolean = false
        private set

    fun init(): Boolean {
        if (ready) return true
        ready = runCatching { OpenCVLoader.initLocal() }.getOrDefault(false)
        return ready
    }

    fun ensure(): Boolean = ready || init()
}
