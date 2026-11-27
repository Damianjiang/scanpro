package com.scanpro.scanner.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.scanpro.scanner.util.PaperSize

enum class AccentTone(
    val label: String,
    val primary: Long,
    val container: Long,
    val onContainer: Long,
) {
    GREEN("青绿", 0xFF008F76, 0xFFD8F5EE, 0xFF00382D),
    BLUE("蓝色", 0xFF2563EB, 0xFFDCE7FF, 0xFF001A41),
    ORANGE("橙色", 0xFFC2410C, 0xFFFFE1D6, 0xFF3B0900),
    PURPLE("紫色", 0xFF7C3AED, 0xFFEDE0FF, 0xFF23005C),
}

enum class FontScale(val label: String, val scale: Float) {
    SMALL("小", 0.90f),
    NORMAL("标准", 1.00f),
    LARGE("大", 1.12f),
    HUGE("特大", 1.25f),
}

enum class StartPage(val label: String) {
    DOCS("文档"),
    SETTINGS("设置"),
}

enum class ThemeMode(val label: String, val desc: String) {
    SYSTEM("跟随系统", "跟随手机的深色模式设置"),
    LIGHT("浅色", "始终使用浅色界面"),
    DARK("深色", "始终使用深色界面"),
}

enum class MotionLevel(val label: String, val desc: String, val weight: Float) {
    FULL("完整", "页面转场、弹层和按压反馈全部开启", 1.0f),
    SUBTLE("轻柔", "保留必要过渡，位移和时长都收一点", 0.68f),
    OFF("关闭", "去掉页面转场和装饰动画，操作立即完成", 0f),
}

enum class MotionSpeed(val label: String, val desc: String, val weight: Float) {
    SLOW("慢", "动画更舒缓，适合慢慢看", 1.3f),
    NORMAL("标准", "默认速度", 1.0f),
    FAST("快", "过渡更干脆，适合老手机", 0.72f),
}

data class AppSettings(
    val accent: AccentTone = AccentTone.GREEN,
    val fontSize: FontScale = FontScale.NORMAL,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val startPage: StartPage = StartPage.DOCS,
    val startInCamera: Boolean = false,
    val recentCount: Int = 6,
    val defaultFilter: ScanFilter = ScanFilter.ENHANCE,
    val defaultPaper: PaperSize = PaperSize.A4,
    val defaultBatch: Boolean = false,
    val watermark: Boolean = false,
    val idCard: Boolean = false,
    val cameraGrid: Boolean = true,
    val keepScreenOn: Boolean = true,
    val warnExamReflow: Boolean = true,
    val motionLevel: MotionLevel = MotionLevel.FULL,
    val motionSpeed: MotionSpeed = MotionSpeed.NORMAL,
)

object SettingsStore {
    private const val FILE = "scanpro_settings"
    private lateinit var prefs: SharedPreferences

    var settings by mutableStateOf(AppSettings())
        private set

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        settings = load()
    }

    fun save(value: AppSettings) {
        settings = value
        if (!::prefs.isInitialized) return
        prefs.edit()
            .putString("accent", value.accent.name)
            .putString("font", value.fontSize.name)
            .putString("theme_mode", value.themeMode.name)
            .putString("start", value.startPage.name)
            .putBoolean("start_camera", value.startInCamera)
            .putInt("recent", value.recentCount)
            .putString("filter", value.defaultFilter.name)
            .putString("paper", value.defaultPaper.name)
            .putBoolean("batch", value.defaultBatch)
            .putBoolean("watermark", value.watermark)
            .putBoolean("id_card", value.idCard)
            .putBoolean("camera_grid", value.cameraGrid)
            .putBoolean("keep_screen_on", value.keepScreenOn)
            .putBoolean("warn_exam_reflow", value.warnExamReflow)
            .putString("motion_level", value.motionLevel.name)
            .putString("motion_speed", value.motionSpeed.name)
            .apply()
    }

    fun reset() = save(AppSettings())

    private fun load(): AppSettings {
        fun accent() = runCatching {
            AccentTone.valueOf(prefs.getString("accent", AccentTone.GREEN.name)!!)
        }.getOrDefault(AccentTone.GREEN)

        fun font() = runCatching {
            FontScale.valueOf(prefs.getString("font", FontScale.NORMAL.name)!!)
        }.getOrDefault(FontScale.NORMAL)

        fun start() = runCatching {
            StartPage.valueOf(prefs.getString("start", StartPage.DOCS.name)!!)
        }.getOrDefault(StartPage.DOCS)

        fun themeMode() = runCatching {
            ThemeMode.valueOf(prefs.getString("theme_mode", ThemeMode.SYSTEM.name)!!)
        }.getOrDefault(ThemeMode.SYSTEM)

        fun filter() = runCatching {
            ScanFilter.valueOf(prefs.getString("filter", ScanFilter.ENHANCE.name)!!)
        }.getOrDefault(ScanFilter.ENHANCE)

        fun paper() = runCatching {
            PaperSize.valueOf(prefs.getString("paper", PaperSize.A4.name)!!)
        }.getOrDefault(PaperSize.A4)

        fun motionLevel() = runCatching {
            MotionLevel.valueOf(prefs.getString("motion_level", MotionLevel.FULL.name)!!)
        }.getOrDefault(MotionLevel.FULL)

        fun motionSpeed() = runCatching {
            MotionSpeed.valueOf(prefs.getString("motion_speed", MotionSpeed.NORMAL.name)!!)
        }.getOrDefault(MotionSpeed.NORMAL)

        return AppSettings(
            accent = accent(),
            fontSize = font(),
            themeMode = themeMode(),
            startPage = start(),
            startInCamera = prefs.getBoolean("start_camera", false),
            recentCount = prefs.getInt("recent", 6).coerceIn(3, 10),
            defaultFilter = filter(),
            defaultPaper = paper(),
            defaultBatch = prefs.getBoolean("batch", false),
            watermark = prefs.getBoolean("watermark", false),
            idCard = prefs.getBoolean("id_card", false),
            cameraGrid = prefs.getBoolean("camera_grid", true),
            keepScreenOn = prefs.getBoolean("keep_screen_on", true),
            warnExamReflow = prefs.getBoolean("warn_exam_reflow", true),
            motionLevel = motionLevel(),
            motionSpeed = motionSpeed(),
        )
    }
}
