package luolang.status.monitor

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.ParcelFileDescriptor
import android.util.Log
import moe.shizuku.server.IShizukuService
import rikka.shizuku.Shizuku

/**
 * Shizuku 模式：借用 Shizuku 的 shell 身份（uid 2000）执行命令。
 *
 * 能力介于普通模式与 Root 之间：/proc、大部分 sysfs、`dumpsys`、`cmd` 可用；
 * debugfs（NPU）等需要真正 root 的路径不可用。
 *
 * 授权判定不只依赖 `checkSelfPermission()`：部分第三方 Shizuku 分支（如
 * Shizuku NEXT / Shizuku+）的授权状态与这个查询不同步，会出现「弹窗里点了允许，
 * 应用这边仍一直显示未授权」。因此这里再做一次真实能力探测——能成功以 shell
 * 身份起一个进程，就说明授权确实生效了。
 */
object ShizukuShell {

    const val REQUEST_CODE = 0x5A1

    private const val MANAGER_PACKAGE = "moe.shizuku.privileged.api"

    /** 上次能力探测结果，避免每次刷新都去起进程。 */
    @Volatile
    private var probeResult: Boolean = false

    @Volatile
    private var probeAt: Long = 0L

    private const val PROBE_CACHE_MS = 3000L

    private const val TAG = "WatchShizuku"

    /** 最近一次失败的原始信息，诊断用。 */
    @Volatile
    var lastError: String? = null
        private set

    /** Shizuku 服务是否在线（不判断授权）。 */
    fun available(): Boolean = runCatching {
        val ping = Shizuku.pingBinder()
        Log.d(TAG, "pingBinder=$ping version=${runCatching { Shizuku.getVersion() }.getOrDefault(-1)}")
        ping
    }.onFailure { lastError = "pingBinder: ${it.javaClass.simpleName}: ${it.message}"; Log.w(TAG, "pingBinder failed", it) }
        .getOrDefault(false)

    /** 单纯的权限查询结果（可能不准，见类注释）。 */
    fun selfGranted(): Boolean = runCatching {
        val r = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        Log.d(TAG, "checkSelfPermission granted=$r")
        r
    }.onFailure { lastError = "checkSelfPermission: ${it.javaClass.simpleName}: ${it.message}"; Log.w(TAG, "checkSelfPermission failed", it) }
        .getOrDefault(false)

    /** 已获得 Shizuku 授权：权限查询或真实能力探测任一为真。 */
    fun granted(): Boolean {
        if (!available()) return false
        if (selfGranted()) return true
        return shellAccess()
    }

    /**
     * 真实能力探测：以 shell 身份执行一次 `id`。
     * 能起来（uid=2000 / uid=0）就说明授权真的生效，与权限查询无关。
     */
    fun shellAccess(): Boolean {
        if (!available()) return false
        val now = System.currentTimeMillis()
        if (now - probeAt < PROBE_CACHE_MS) return probeResult
        val out = runCatching { exec("id", 2000L) }.getOrNull().orEmpty()
        val ok = out.contains("uid=2000") || out.contains("uid=0")
        probeResult = ok
        probeAt = now
        return ok
    }

    /** 已安装 Shizuku（用于界面提示）。 */
    fun installed(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(MANAGER_PACKAGE, 0)
        true
    }.getOrDefault(false)

    /** Shizuku 版本号（诊断用，服务不在线时返回 -1）。 */
    fun version(): Int = runCatching { Shizuku.getVersion() }.getOrDefault(-1)

    /** 拉起 Shizuku 的授权弹窗。 */
    fun requestPermission(): Boolean {
        if (!available()) {
            lastError = "requestPermission: binder 不在线"
            Log.w(TAG, "requestPermission skipped: binder offline")
            return false
        }
        return runCatching {
            Log.d(TAG, "requestPermission code=$REQUEST_CODE")
            Shizuku.requestPermission(REQUEST_CODE)
            true
        }.onFailure {
            lastError = "requestPermission: ${it.javaClass.simpleName}: ${it.message}"
            Log.w(TAG, "requestPermission failed", it)
        }.getOrDefault(false)
    }

    /** 一行诊断信息，便于用户反馈问题。 */
    fun diagnose(context: Context): String {
        val sb = StringBuilder()
        sb.append("installed=").append(installed(context))
        sb.append(" ping=").append(available())
        sb.append(" version=").append(version())
        sb.append(" selfGranted=").append(selfGranted())
        sb.append(" shell=").append(shellAccess())
        lastError?.let { sb.append(" lastError=").append(it) }
        return sb.toString()
    }

    /** 打开 Shizuku 管理器，方便用户去启动服务。 */
    fun openManager(context: Context): Boolean = runCatching {
        val intent = context.packageManager.getLaunchIntentForPackage(MANAGER_PACKAGE)
            ?: Intent(Intent.ACTION_VIEW)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    /**
     * 以 shell 身份执行命令，合并 stdout / stderr 返回。
     */
    fun exec(command: String, timeoutMs: Long = 8000L): String? {
        if (!available()) return null
        val binder = runCatching { Shizuku.getBinder() }.getOrNull()
        if (binder == null) {
            lastError = "getBinder 返回 null"
            Log.w(TAG, "getBinder is null")
            return null
        }
        val service = runCatching { IShizukuService.Stub.asInterface(binder) }.getOrNull() ?: return null
        val proc = runCatching {
            service.newProcess(arrayOf("/system/bin/sh", "-c", command), null, "/")
        }.onFailure {
            if (it is SecurityException) lastError = "newProcess: SecurityException（未授权）"
            Log.w(TAG, "newProcess failed", it)
        }.getOrNull() ?: return null

        val sb = StringBuilder()
        val reader = Thread {
            runCatching {
                ParcelFileDescriptor.AutoCloseInputStream(proc.inputStream).use { input ->
                    input.bufferedReader().forEachLine { sb.append(it).append('\n') }
                }
                ParcelFileDescriptor.AutoCloseInputStream(proc.errorStream).use { input ->
                    input.bufferedReader().forEachLine { sb.append(it).append('\n') }
                }
            }
        }
        reader.isDaemon = true
        reader.start()
        reader.join(timeoutMs)
        if (reader.isAlive) {
            runCatching { proc.destroy() }
            reader.join(500)
        }
        runCatching { proc.waitFor() }
        runCatching { proc.destroy() }
        return sb.toString()
    }
}
