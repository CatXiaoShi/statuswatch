package luolang.status.monitor

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import luolang.status.data.PermissionMode
import luolang.status.data.SettingsStore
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
            // 是否「已安装」始终如实反映，方便界面引导；开关只决定要不要去请求授权
            shizukuInstalled = ShizukuShell.installed(context)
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

    /**
     * 重新查询一次 Shizuku 授权状态并同步到界面状态。
     *
     * 授权弹窗是另一个应用（Shizuku 管理器）弹出的，回调在我们这边不一定能收到，
     * 所以界面会在请求后轮询这个函数，直到真的变成已授权或超时。
     *
     * @return 当前是否已授权
     */
    fun recheckShizuku(): Boolean {
        val now = shizukuInstalled && ShizukuShell.granted()
        val pref = SettingsStore.state.permissionMode
        if (now) {
            shizukuGranted = true
            val useShizuku = when (pref) {
                PermissionMode.SHIZUKU -> true
                PermissionMode.AUTO -> !rootAvailable
                PermissionMode.NORMAL -> false
            }
            if (useShizuku && mode != Mode.SHIZUKU) {
                mode = Mode.SHIZUKU
                onModeChanged?.invoke()
            }
        } else if (shizukuGranted) {
            shizukuGranted = false
            if (mode == Mode.SHIZUKU) {
                mode = if (rootAvailable) Mode.ROOT else Mode.NORMAL
            }
            onModeChanged?.invoke()
        }
        return shizukuGranted
    }

    /** 请求 Shizuku 授权；返回是否成功拉起。 */
    fun requestShizuku(): Boolean {
        if (!available()) return false
        // 已经授权过就直接同步状态，不再弹窗
        if (ShizukuShell.granted()) {
            shizukuGranted = true
            recheckShizuku()
            return true
        }
        return ShizukuShell.requestPermission()
    }

    /** 绑定 Shizuku 授权结果监听（重复调用会先清掉旧的，避免回调叠加）。 */
    fun bindShizukuListeners() {
        runCatching {
            Shizuku.addRequestPermissionResultListener { _, grantResult ->
                // 不管结果码如何都以真实能力为准，避免分支实现返回码不一致
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    shizukuGranted = true
                }
                recheckShizuku()
            }
        }
        runCatching {
            Shizuku.addBinderReceivedListener {
                recheckShizuku()
            }
        }
        runCatching {
            Shizuku.addBinderDeadListener {
                shizukuGranted = false
                if (mode == Mode.SHIZUKU) {
                    mode = if (rootAvailable) Mode.ROOT else Mode.NORMAL
                }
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
