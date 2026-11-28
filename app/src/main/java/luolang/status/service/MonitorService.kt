package luolang.status.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import luolang.status.R
import luolang.status.data.AppSettings
import luolang.status.data.OverlayItem
import luolang.status.data.PermissionMode
import luolang.status.data.SettingsStore
import luolang.status.monitor.Engine
import luolang.status.monitor.Mode
import luolang.status.monitor.Monitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 常驻前台服务：驱动采样循环并托管悬浮窗。
 *
 * 采样与界面生命周期解耦，因此小窗、分屏、切到后台时数据不会暂停。
 */
class MonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loopJob: Job? = null
    private var overlay: OverlayController? = null
    private var lastNotifAt = 0L
    private var lastOverlaySettings: AppSettings? = null
    private var lastMode: Mode = Mode.NORMAL
    private var lastPermissionMode = PermissionMode.AUTO

    private val settingsListener: (AppSettings) -> Unit = { s ->
        overlay?.sync(s, Monitor.state)
        lastOverlaySettings = s
    }

    override fun onCreate() {
        super.onCreate()
        SettingsStore.init(applicationContext)
        Monitor.appContext = applicationContext
        startInForeground()
        overlay = OverlayController(this)
        SettingsStore.addListener(settingsListener)
        Engine.bindShizukuListeners()
        Engine.onModeChanged = {
            scope.launch {
                if (Engine.mode != lastMode) {
                    lastMode = Engine.mode
                    Monitor.resetBaseline()
                    val device = Monitor.loadDevice()
                    Monitor.applyDevice(device)
                }
            }
        }
        startLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureLoop()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        SettingsStore.removeListener(settingsListener)
        loopJob?.cancel()
        overlay?.remove()
        scope.cancel()
        Monitor.setSampling(false)
        super.onDestroy()
    }

    private fun startLoop() {
        if (loopJob?.isActive == true) return
        loopJob = scope.launch {
            Monitor.setSampling(true)
            // 首次启动先探测模式，再读取静态设备信息
            if (Monitor.state.device == null) {
                Engine.detect(applicationContext)
                lastMode = Engine.mode
                Monitor.resetBaseline()
                Monitor.applyDevice(Monitor.loadDevice())
            }
            while (isActive) {
                val interval = SettingsStore.state.intervalMs.coerceIn(100, 5000)
                val startedAt = SystemClock.elapsedRealtime()
                val timeout = (interval * 2L + 2000L).coerceIn(2500L, 8000L)
                if (Engine.mode != lastMode) {
                    lastMode = Engine.mode
                    Monitor.resetBaseline()
                    runCatching { Monitor.applyDevice(Monitor.loadDevice()) }
                }
                runCatching { Monitor.collect(timeoutMs = timeout) }
                val spent = SystemClock.elapsedRealtime() - startedAt
                val s = SettingsStore.state
                overlay?.sync(s, Monitor.state)
                maybeReloadForMode(s)
                maybeUpdateNotification()
                delay((interval - spent).coerceAtLeast(50L))
            }
        }
    }

    /** 权限模式变化时重新探测并按新模式刷新静态信息。 */
    private fun maybeReloadForMode(s: AppSettings) {
        if (s.permissionMode == lastPermissionMode) return
        lastPermissionMode = s.permissionMode
        scope.launch {
            Engine.detect(applicationContext, s.permissionMode)
            if (Engine.mode != lastMode) {
                lastMode = Engine.mode
                Monitor.resetBaseline()
                Monitor.applyDevice(Monitor.loadDevice())
            }
        }
    }

    private fun ensureLoop() {
        if (loopJob?.isActive != true) startLoop()
    }

    private fun startInForeground() {
        createChannel()
        val notification = buildNotification("正在后台采样")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "后台采样",
                NotificationManager.IMPORTANCE_MIN,
            ).apply {
                description = "保持采样与悬浮窗在后台运行"
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val intent = Intent().apply {
            setClassName(packageName, "luolang.status.ui.MainActivity")
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pending = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_monitor)
            .setContentTitle("洛水流汐 · ${Engine.mode.label} 模式")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(pending)
            .build()
    }

    private fun maybeUpdateNotification() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastNotifAt < 3000) return
        lastNotifAt = now
        val snap = Monitor.state.snapshot ?: return
        val parts = mutableListOf<String>()
        parts += "CPU ${snap.cpuUsagePct.roundToInt()}%"
        snap.socTempC()?.let { parts += "${it.roundToInt()}°C" }
        parts += "内存 ${snap.mem.ramPct.roundToInt()}%"
        if (snap.gpu.available) parts += "GPU ${snap.gpu.loadPct.roundToInt()}%"
        runCatching {
            val manager = getSystemService(NotificationManager::class.java)
            manager.notify(NOTIF_ID, buildNotification(parts.joinToString(" · ")))
        }
    }

    companion object {
        const val CHANNEL_ID = "monitor"
        const val NOTIF_ID = 0x5101

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, MonitorService::class.java)) }
        }

        fun start(context: Context) {
            val intent = Intent(context, MonitorService::class.java)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        /** 悬浮窗权限状态。 */
        fun canOverlay(context: Context): Boolean = Settings.canDrawOverlays(context)

        /** 提醒用户后台采样需要的通知权限（可选）。 */
        fun notificationsAllowed(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
            return context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        }

        /** 悬浮窗项目 → 是否可用（未授权时不显示具体值）。 */
        fun itemEnabled(items: Set<String>, item: OverlayItem): Boolean = item.key in items
    }
}
