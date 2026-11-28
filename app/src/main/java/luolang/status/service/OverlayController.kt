package luolang.status.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import luolang.status.data.AppSettings
import luolang.status.data.DarkModeSetting
import luolang.status.data.OverlayItem
import luolang.status.data.SettingsStore
import luolang.status.monitor.Monitor
import luolang.status.ui.formatRate
import luolang.status.ui.formatSpeedShort
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 桌面悬浮窗：以系统级窗口显示若干实时指标。
 *
 * 使用原生 View 实现（不依赖 Compose 生命周期），可拖动、点击回到应用、长按隐藏。
 */
class OverlayController(private val context: Context) {

    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val main = Handler(Looper.getMainLooper())

    private var root: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var itemViews = mutableMapOf<OverlayItem, TextView>()
    private var lastItems: List<OverlayItem> = emptyList()
    private var lastDark: Boolean? = null

    fun permissionGranted(): Boolean = Settings.canDrawOverlays(context)

    /** 由服务在每次采样后调用；内部切到主线程。 */
    fun sync(settings: AppSettings, state: Monitor.State) {
        main.post { apply(settings, state) }
    }

    fun remove() {
        main.post {
            root?.let { view -> runCatching { windowManager.removeView(view) } }
            root = null
            params = null
            itemViews.clear()
            lastItems = emptyList()
        }
    }

    fun show(settings: AppSettings) {
        sync(settings, Monitor.state)
    }

    private fun isDark(s: AppSettings): Boolean = when (s.darkMode) {
        DarkModeSetting.DARK -> true
        DarkModeSetting.LIGHT -> false
        DarkModeSetting.SYSTEM -> {
            val night = (context.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            night
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun apply(s: AppSettings, state: Monitor.State) {
        val enabled = s.overlayEnabled && permissionGranted()
        if (!enabled) {
            if (root != null) {
                root?.let { runCatching { windowManager.removeView(it) } }
                root = null
                params = null
                itemViews.clear()
                lastItems = emptyList()
            }
            return
        }

        val dark = isDark(s)
        val items = s.overlayItemList()
        if (root == null) {
            build(s, dark)
        } else if (items != lastItems || dark != lastDark) {
            rebuildContent(s, dark, items)
        }
        if (root == null) return

        updateValues(state, items)
        updateAlpha(s)
    }

    private fun build(s: AppSettings, dark: Boolean) {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(9), dp(7), dp(9), dp(7))
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        val savedX = s.overlayX
        val savedY = s.overlayY
        if (savedX >= 0 && savedY >= 0) {
            lp.x = savedX
            lp.y = savedY
        }

        attachTouch(container, lp)
        root = container
        params = lp
        rebuildContent(s, dark, s.overlayItemList())

        container.post {
            if (params?.x == 0 && params?.y == 0) {
                val dm = context.resources.displayMetrics
                params?.x = (dm.widthPixels - container.width - dp(8)).coerceAtLeast(dp(4))
                params?.y = (dm.heightPixels / 3)
                runCatching { windowManager.updateViewLayout(container, params) }
            }
        }
        runCatching { windowManager.addView(container, lp) }
    }

    private fun rebuildContent(s: AppSettings, dark: Boolean, items: List<OverlayItem>) {
        val container = root ?: return
        lastItems = items
        lastDark = dark
        container.removeAllViews()
        itemViews = mutableMapOf()

        val bg = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            setColor(if (dark) 0xF21B1B1E.toInt() else 0xF7F6F6F8.toInt())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                setStroke(dp(1), if (dark) 0x33FFFFFF else 0x22000000)
            }
        }
        container.background = bg

        val labelColor = if (dark) 0xB3FFFFFF.toInt() else 0x99000000.toInt()
        val valueColor = if (dark) 0xFFFFFFFF.toInt() else 0xFF1A1A1A.toInt()

        // 两列网格：固定列宽，避免 wrap_content 窗口下 weight 测量错乱
        val cellWidth = dp(82)
        var index = 0
        while (index < items.size) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                )
            }
            for (col in 0..1) {
                val item = items.getOrNull(index + col) ?: break
                val cell = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(4), dp(2), dp(4), dp(2))
                    layoutParams = LinearLayout.LayoutParams(cellWidth, dp(22))
                }
                val label = TextView(context).apply {
                    text = item.shortLabel
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                    setTextColor(labelColor)
                    maxLines = 1
                }
                val value = TextView(context).apply {
                    text = "—"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setTextColor(valueColor)
                    setPadding(dp(4), 0, 0, 0)
                    maxLines = 1
                    isSingleLine = true
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    )
                }
                cell.addView(label)
                cell.addView(value)
                row.addView(cell)
                itemViews[item] = value
            }
            container.addView(row)
            index += 2
        }
    }

    private fun updateValues(state: Monitor.State, items: List<OverlayItem>) {
        val snap = state.snapshot ?: return
        for (item in items) {
            val tv = itemViews[item] ?: continue
            val text = when (item) {
                OverlayItem.CPU -> "${snap.cpuUsagePct.roundToInt()}%"
                OverlayItem.CPU_TEMP -> snap.socTempC()?.let { "${it.roundToInt()}°" } ?: "—"
                OverlayItem.GPU -> if (snap.gpu.available) "${snap.gpu.loadPct.roundToInt()}%" else "—"
                OverlayItem.GPU_TEMP -> snap.gpuTempC()?.let { "${it.roundToInt()}°" } ?: "—"
                OverlayItem.NPU -> if (snap.npu.available) {
                    "${snap.npu.usagePct(SettingsStore.state.npuMetric).roundToInt()}%"
                } else {
                    "—"
                }
                OverlayItem.MEM -> "${snap.mem.ramPct.roundToInt()}%"
                OverlayItem.DISK -> "${formatSpeedShort(snap.disk.readBps)}/${formatSpeedShort(snap.disk.writeBps)}"
                OverlayItem.BATTERY_TEMP -> snap.batteryTempC()?.let { "${it.roundToInt()}°" } ?: "—"
                OverlayItem.POWER -> String.format(java.util.Locale.US, "%.2fW", kotlin.math.abs(snap.battery.powerW))
                OverlayItem.NET -> "↓${formatRate(snap.netRxRateBps)}"
            }
            if (tv.text != text) tv.text = text
        }
    }

    private fun updateAlpha(s: AppSettings) {
        root?.alpha = s.overlayAlpha.coerceIn(0.3f, 1f)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachTouch(view: View, lp: WindowManager.LayoutParams) {
        var startX = 0
        var startY = 0
        var downRawX = 0f
        var downRawY = 0f
        var dragging = false
        var downAt = 0L
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = lp.x
                    startY = lp.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    downAt = android.os.SystemClock.uptimeMillis()
                    dragging = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!dragging && (abs(dx) > dp(4) || abs(dy) > dp(4))) dragging = true
                    if (dragging) {
                        lp.x = startX + dx.toInt()
                        lp.y = startY + dy.toInt()
                        runCatching { windowManager.updateViewLayout(v, lp) }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    val held = android.os.SystemClock.uptimeMillis() - downAt
                    when {
                        dragging -> SettingsStore.update { it.copy(overlayX = lp.x, overlayY = lp.y) }
                        held > 550L -> {
                            SettingsStore.update { it.copy(overlayEnabled = false) }
                            Toast.makeText(context, "已隐藏悬浮窗，可在设置里重新开启", Toast.LENGTH_SHORT).show()
                        }
                        else -> openApp()
                    }
                    true
                }

                else -> false
            }
        }
    }

    private fun openApp() {
        runCatching {
            val intent = Intent()
            intent.setClassName(context.packageName, "luolang.status.ui.MainActivity")
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            context.startActivity(intent)
        }
    }

    private fun dp(v: Int): Int =
        (v * context.resources.displayMetrics.density).roundToInt()

    private val OverlayItem.shortLabel: String
        get() = when (this) {
            OverlayItem.CPU -> "CPU"
            OverlayItem.CPU_TEMP -> "CPU温"
            OverlayItem.GPU -> "GPU"
            OverlayItem.GPU_TEMP -> "GPU温"
            OverlayItem.NPU -> "NPU"
            OverlayItem.MEM -> "内存"
            OverlayItem.DISK -> "读写"
            OverlayItem.BATTERY_TEMP -> "电池温"
            OverlayItem.POWER -> "功耗"
            OverlayItem.NET -> "网络"
        }
}

/** 供悬浮窗复用的颜色常量（避免引入 Compose 依赖）。 */
internal fun overlayTextColor(dark: Boolean): Int =
    if (dark) Color.WHITE else Color.BLACK
