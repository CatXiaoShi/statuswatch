package luolang.status.monitor

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import luolang.status.data.PermissionMode
import luolang.status.data.SettingsStore
import moe.shizuku.server.IShizukuService
import rikka.shizuku.Shizuku

/** 数据采集的工作模式。 */
enum class Mode(val label: String, val detail: String) {
    ROOT("Root", "以 root 身份采样，能力最完整"),
    SHIZUKU("Shizuku", "以 shell 身份采样，需 Shizuku 授权"),
    NORMAL("普通", "仅本应用可见的数据，无需授权"),
}

/**
 * 采集引擎：负责模式探测与命令执行的分发。
 */
object Engine {

    var mode by mutableStateOf(Mode.NORMAL)
        private set

    var rootAvailable by mutableStateOf(false)
        private set

    var shizukuGranted by mutableStateOf(false)
        private set

    var shizukuInstalled by mutableStateOf(false)
        private set

    var detecting by mutableStateOf(false)
        private set

    /** Shizuku 授权结果回调（由 Activity / Application 注册）。 */
    @Volatile
    var onModeChanged: (() -> Unit)? = null

    /**
     * 探测可用模式。pref 为「自动」时按 Root → Shizuku → 普通 顺序择优。
     *
     * 该函数会阻塞（可能触发 root 授权弹窗），必须放在 IO 线程调用。
     */
    fun detect(context: Context, pref: PermissionMode = SettingsStore.state.permissionMode): Mode {
        detecting = true
        try {
            // 关闭 Shizuku 支持时完全不接触 Shizuku，也不会出现在其授权列表中
            val shizukuOn = SettingsStore.state.shizukuEnabled
            shizukuInstalled = shizukuOn && ShizukuShell.installed(context)
            shizukuGranted = shizukuInstalled && ShizukuShell.granted()
            rootAvailable = when (pref) {
                PermissionMode.NORMAL -> false
                else -> RootManager.hasRoot()
            }
            val next = when (pref) {
                // 显式选择 Shizuku 时优先按 Shizuku 跑（即使设备也有 Root），
                // 这样用户能直接验证 Shizuku 能拿到哪些数据。
                PermissionMode.SHIZUKU -> when {
                    shizukuGranted -> Mode.SHIZUKU
                    rootAvailable -> Mode.ROOT
                    else -> Mode.NORMAL
                }

                PermissionMode.NORMAL -> Mode.NORMAL

                PermissionMode.AUTO -> when {
                    rootAvailable -> Mode.ROOT
                    shizukuGranted -> Mode.SHIZUKU
                    else -> Mode.NORMAL
                }
            }
            mode = next
            return next
        } finally {
            detecting = false
        }
    }

    /** 按当前模式执行一条 shell 脚本。 */
    fun exec(command: String, timeoutMs: Long = 8000L): String? {
        val full = PREAMBLE + "\n" + command
        return when (mode) {
            Mode.ROOT -> RootManager.execShell(full) ?: LocalShell.exec(full, timeoutMs)
            Mode.SHIZUKU -> ShizukuShell.exec(full, timeoutMs) ?: LocalShell.exec(full, timeoutMs)
            Mode.NORMAL -> LocalShell.exec(full, timeoutMs)
        }
    }

    /**
     * 统一入口前导：部分设备 / 普通模式下 PATH 里没有 awk，这里显式兜底，
     * 否则依赖 awk 的整段采集会失败。
     */
    private val PREAMBLE = """
        awk() {
          if [ -x /system/bin/awk ]; then /system/bin/awk "${'$'}@";
          elif [ -x /system/xbin/awk ]; then /system/xbin/awk "${'$'}@";
          else busybox awk "${'$'}@"; fi
        }
    """.trimIndent()

    /** Shizuku 是否可用但尚未授权。 */
    fun shizukuNeedsPermission(): Boolean = shizukuInstalled && available() && !shizukuGranted

    private fun available(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    /** 请求 Shizuku 授权；返回是否成功拉起。关闭 Shizuku 支持时不做任何事。 */
    fun requestShizuku(): Boolean {
        if (!SettingsStore.state.shizukuEnabled) return false
        val ok = runCatching {
            if (!Shizuku.pingBinder()) return false
            Shizuku.requestPermission(ShizukuShell.REQUEST_CODE)
            true
        }.getOrDefault(false)
        return ok
    }

    /** 绑定 Shizuku 授权结果监听（重复调用安全）。 */
    fun bindShizukuListeners() {
        runCatching {
            Shizuku.addRequestPermissionResultListener { _, grantResult ->
                shizukuGranted = grantResult == PackageManager.PERMISSION_GRANTED
                if (shizukuGranted) {
                    mode = if (rootAvailable) Mode.ROOT else Mode.SHIZUKU
                }
                onModeChanged?.invoke()
            }
        }
        runCatching {
            Shizuku.addBinderReceivedListener {
                shizukuGranted = ShizukuShell.granted()
                onModeChanged?.invoke()
            }
        }
    }

    /** 当前模式的简要说明，用于界面展示。 */
    fun modeTitle(): String = when (mode) {
        Mode.ROOT -> "Root 模式"
        Mode.SHIZUKU -> "Shizuku 模式"
        Mode.NORMAL -> "普通模式"
    }
}
