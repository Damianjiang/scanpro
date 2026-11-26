package com.scanpro.scanner.crash

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CrashHandler {

    private const val LOG_NAME = "last_crash.txt"
    @Volatile
    private var installed = false

    fun install(app: Application) {
        if (installed) return
        installed = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { writeLog(app, thread, error) }
            runCatching {
                app.startActivity(
                    Intent(app, CrashActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    },
                )
            }
            if (previous != null) {
                previous.uncaughtException(thread, error)
            } else {
                Process.killProcess(Process.myPid())
            }
        }
    }

    fun logFile(context: Context): File = File(context.filesDir, LOG_NAME)

    fun readLog(context: Context): String =
        runCatching { logFile(context).readText() }.getOrDefault("没有读取到崩溃日志")

    private fun writeLog(context: Context, thread: Thread, error: Throwable) {
        val sw = StringWriter()
        val pkg = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0)
        }.getOrNull()
        val versionName = pkg?.versionName ?: "1.0.0"
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkg?.longVersionCode ?: 1L
        } else {
            @Suppress("DEPRECATION")
            (pkg?.versionCode ?: 1)
        }
        PrintWriter(sw).use { pw ->
            pw.println("扫描王崩溃报告")
            pw.println("时间: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date())}")
            pw.println("版本: $versionName ($versionCode)")
            pw.println("设备: ${Build.MANUFACTURER} ${Build.MODEL}")
            pw.println("系统: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            pw.println("线程: ${thread.name} (id=${thread.id})")
            pw.println("异常: ${error.javaClass.name}: ${error.message}")
            pw.println()
            error.printStackTrace(pw)
        }
        logFile(context).writeText(sw.toString())
    }
}
