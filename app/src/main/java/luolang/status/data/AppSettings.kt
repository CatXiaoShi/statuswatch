package luolang.status.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 显示方式：列表 / 磁贴。 */
enum class DisplayMode(val label: String) { LIST("列表"), TILE("磁贴") }

/** 深色模式：跟随系统 / 浅色 / 深色。 */
enum class DarkModeSetting(val label: String) {
    SYSTEM("跟随系统"), LIGHT("浅色"), DARK("深色")
}

/** 取色方式：跟随系统莫奈 / 自定义。 */
enum class ThemeMode(val label: String) { MONET("莫奈取色"), CUSTOM("自定义颜色") }

/** 背景模糊强度。 */
enum class BlurLevel(val label: String, val radius: Float) {
    OFF("无", 0f), LIGHT("轻", 8f), MEDIUM("中", 18f), STRONG("强", 32f)
}

/** 界面语言。 */
enum class AppLanguage(val label: String) {
    ZH("中文"),
    EN("English"),
}

/** 界面风格：MIUIX（大圆角、白卡片）或 Material 3（标准圆角、色调卡片）。 */
enum class UiStyle(val label: String) {
    MIUIX("MIUIX"),
    MATERIAL3("MD3"),
}

/** NPU 利用率取哪个指标（部分机型 HMX 不上报，需要看 HVX / Q6）。 */
enum class NpuMetric(val label: String) {
    AUTO("自动（取最大）"),
    HMX("HMX 张量"),
    HVX("HVX 向量"),
    Q6("Q6 标量"),
    ;

    companion object {
        fun of(name: String): NpuMetric = entries.firstOrNull { it.name == name } ?: AUTO
    }
}

/** 权限模式。 */
enum class PermissionMode(val label: String) {
    AUTO("自动"), NORMAL("普通模式"), SHIZUKU("Shizuku 模式")
}

/** 悬浮窗可显示的指标。 */
enum class OverlayItem(val key: String, val label: String) {
    CPU("cpu", "CPU 占用"),
    CPU_TEMP("cpu_temp", "CPU 温度"),
    GPU("gpu", "GPU 占用"),
    GPU_TEMP("gpu_temp", "GPU 温度"),
    NPU("npu", "NPU 占用"),
    MEM("mem", "内存占用"),
    DISK("disk", "存储读写"),
    BATTERY_TEMP("batt_temp", "电池温度"),
    POWER("power", "整机功耗"),
    NET("net", "网络速率"),
    ;

    companion object {
        fun of(key: String): OverlayItem? = entries.firstOrNull { it.key == key }
    }
}

/**
 * 全部可持久化设置。
 */
data class AppSettings(
    val intervalMs: Int = 1000,
    val displayMode: DisplayMode = DisplayMode.LIST,
    val darkMode: DarkModeSetting = DarkModeSetting.SYSTEM,
    val themeMode: ThemeMode = ThemeMode.MONET,
    val seedColor: Int = 0xFF3482FF.toInt(),
    val backgroundPath: String? = null,
    val blurLevel: BlurLevel = BlurLevel.MEDIUM,
    val backgroundDim: Float = 0.55f,
    val overlayEnabled: Boolean = false,
    val overlayItems: Set<String> = setOf("cpu", "cpu_temp", "gpu", "mem"),
    val overlayAlpha: Float = 0.84f,
    val overlayX: Int = -1,
    val overlayY: Int = -1,
    val permissionMode: PermissionMode = PermissionMode.AUTO,
    /** 是否启用 Shizuku：关闭后不会向 Shizuku 请求授权，也不会出现在其授权列表。 */
    val shizukuEnabled: Boolean = false,
    /** 自定义 su 可执行文件（可带参数），例如 `su` / `/system/xbin/su`。 */
    val suPath: String = "su",
    val uiStyle: UiStyle = UiStyle.MIUIX,
    val language: AppLanguage = AppLanguage.ZH,
    val npuMetric: NpuMetric = NpuMetric.AUTO,
    val powerUnit: String = "auto",
    val powerInvert: Boolean = false,
    val powerScale: Float = 1f,
) {
    /** 与采集器匹配的功耗校准模型。 */
    fun toPowerSettings(): PowerSettings = PowerSettings(
        unit = powerUnit,
        invert = powerInvert,
        scale = powerScale,
    )

    /** 已启用的悬浮窗项目（保持枚举顺序）。 */
    fun overlayItemList(): List<OverlayItem> =
        OverlayItem.entries.filter { it.key in overlayItems }
}

/**
 * 设置的单一来源：进程内共享一份 Compose 状态，改动即时写入 SharedPreferences。
 */
object SettingsStore {

    private const val PREF_NAME = "watch_settings"

    private var prefs: SharedPreferences? = null
    private val listeners = mutableListOf<(AppSettings) -> Unit>()

    var state by mutableStateOf(AppSettings())
        private set

    val ready: Boolean get() = prefs != null

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs = sp
        state = read(sp)
    }

    fun addListener(listener: (AppSettings) -> Unit) {
        listeners += listener
    }

    fun removeListener(listener: (AppSettings) -> Unit) {
        listeners -= listener
    }

    /** 以不可变方式更新设置并持久化。 */
    fun update(block: (AppSettings) -> AppSettings) {
        val next = block(state)
        if (next == state) return
        state = next
        prefs?.let { write(it, next) }
        listeners.toList().forEach { runCatching { it(next) } }
    }

    fun reset() {
        update { AppSettings() }
    }

    private fun read(sp: SharedPreferences): AppSettings {
        val d = AppSettings()
        return AppSettings(
            intervalMs = sp.getInt(K_INTERVAL, d.intervalMs),
            displayMode = sp.getString(K_DISPLAY, d.displayMode.name)
                ?.let { runCatching { DisplayMode.valueOf(it) }.getOrNull() } ?: d.displayMode,
            darkMode = sp.getString(K_DARK, d.darkMode.name)
                ?.let { runCatching { DarkModeSetting.valueOf(it) }.getOrNull() } ?: d.darkMode,
            themeMode = sp.getString(K_THEME, d.themeMode.name)
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.themeMode,
            seedColor = sp.getInt(K_SEED, d.seedColor),
            backgroundPath = sp.getString(K_BG_PATH, null),
            blurLevel = sp.getString(K_BLUR, d.blurLevel.name)
                ?.let { runCatching { BlurLevel.valueOf(it) }.getOrNull() } ?: d.blurLevel,
            backgroundDim = sp.getFloat(K_BG_DIM, d.backgroundDim),
            overlayEnabled = sp.getBoolean(K_OV_ENABLED, d.overlayEnabled),
            overlayItems = sp.getStringSet(K_OV_ITEMS, null) ?: d.overlayItems,
            overlayAlpha = sp.getFloat(K_OV_ALPHA, d.overlayAlpha),
            overlayX = sp.getInt(K_OV_X, -1),
            overlayY = sp.getInt(K_OV_Y, -1),
            permissionMode = sp.getString(K_MODE, d.permissionMode.name)
                ?.let { runCatching { PermissionMode.valueOf(it) }.getOrNull() } ?: d.permissionMode,
            shizukuEnabled = sp.getBoolean(K_SHIZUKU, d.shizukuEnabled),
            suPath = sp.getString(K_SU_PATH, d.suPath) ?: d.suPath,
            uiStyle = sp.getString(K_UI_STYLE, d.uiStyle.name)
                ?.let { runCatching { UiStyle.valueOf(it) }.getOrNull() } ?: d.uiStyle,
            language = sp.getString(K_LANGUAGE, d.language.name)
                ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() } ?: d.language,
            npuMetric = NpuMetric.of(sp.getString(K_NPU_METRIC, d.npuMetric.name) ?: d.npuMetric.name),
            powerUnit = sp.getString(K_POWER_UNIT, d.powerUnit) ?: d.powerUnit,
            powerInvert = sp.getBoolean(K_POWER_INVERT, d.powerInvert),
            powerScale = sp.getFloat(K_POWER_SCALE, d.powerScale),
        )
    }

    private fun write(sp: SharedPreferences, s: AppSettings) {
        sp.edit()
            .putInt(K_INTERVAL, s.intervalMs)
            .putString(K_DISPLAY, s.displayMode.name)
            .putString(K_DARK, s.darkMode.name)
            .putString(K_THEME, s.themeMode.name)
            .putInt(K_SEED, s.seedColor)
            .putString(K_BG_PATH, s.backgroundPath)
            .putString(K_BLUR, s.blurLevel.name)
            .putFloat(K_BG_DIM, s.backgroundDim)
            .putBoolean(K_OV_ENABLED, s.overlayEnabled)
            .putStringSet(K_OV_ITEMS, s.overlayItems)
            .putFloat(K_OV_ALPHA, s.overlayAlpha)
            .putInt(K_OV_X, s.overlayX)
            .putInt(K_OV_Y, s.overlayY)
            .putString(K_MODE, s.permissionMode.name)
            .putBoolean(K_SHIZUKU, s.shizukuEnabled)
            .putString(K_SU_PATH, s.suPath)
            .putString(K_UI_STYLE, s.uiStyle.name)
            .putString(K_LANGUAGE, s.language.name)
            .putString(K_NPU_METRIC, s.npuMetric.name)
            .putString(K_POWER_UNIT, s.powerUnit)
            .putBoolean(K_POWER_INVERT, s.powerInvert)
            .putFloat(K_POWER_SCALE, s.powerScale)
            .apply()
    }

    private const val K_INTERVAL = "sample_interval_ms"
    private const val K_DISPLAY = "display_mode"
    private const val K_DARK = "dark_mode"
    private const val K_THEME = "theme_mode"
    private const val K_SEED = "seed_color"
    private const val K_BG_PATH = "background_path"
    private const val K_BLUR = "background_blur"
    private const val K_BG_DIM = "background_dim"
    private const val K_OV_ENABLED = "overlay_enabled"
    private const val K_OV_ITEMS = "overlay_items"
    private const val K_OV_ALPHA = "overlay_alpha"
    private const val K_OV_X = "overlay_x"
    private const val K_OV_Y = "overlay_y"
    private const val K_MODE = "permission_mode"
    private const val K_SHIZUKU = "shizuku_enabled"
    private const val K_SU_PATH = "su_path"
    private const val K_UI_STYLE = "ui_style"
    private const val K_LANGUAGE = "language"
    private const val K_NPU_METRIC = "npu_metric"
    private const val K_POWER_UNIT = "power_unit"
    private const val K_POWER_INVERT = "power_invert"
    private const val K_POWER_SCALE = "power_scale"
}
