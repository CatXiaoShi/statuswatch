package luolang.status.monitor

import android.content.Context
import android.content.pm.PackageManager
import android.os.ParcelFileDescriptor
import java.util.concurrent.TimeUnit
import moe.shizuku.server.IShizukuService
import rikka.shizuku.Shizuku

/**
 * Shizuku 模式：借用 Shizuku 的 shell 身份（uid 2000）执行命令。
 *
 * 能力介于普通模式与 Root 之间：/proc、大部分 sysfs、`dumpsys`、`cmd` 可用；
 * debugfs（NPU）等需要真正 root 的路径不可用。
 */
object ShizukuShell {

    const val REQUEST_CODE = 0x5A1

    /** Shizuku 服务是否在线（不判断授权）。 */
    fun available(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    /** 已获得 Shizuku 授权。 */
    fun granted(): Boolean = available() && runCatching {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    /** 已安装 Shizuku（用于界面提示）。 */
    fun installed(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
        true
    }.getOrDefault(false)

    /** 拉起 Shizuku 的授权弹窗。 */
    fun requestPermission(): Boolean = runCatching {
        if (!available()) return false
        Shizuku.requestPermission(REQUEST_CODE)
        true
    }.getOrDefault(false)

    /**
     * 以 shell 身份执行命令，合并 stdout / stderr 返回。
     */
    fun exec(command: String, timeoutMs: Long = 8000L): String? {
        if (!available()) return null
        val binder = runCatching { Shizuku.getBinder() }.getOrNull() ?: return null
        val service = runCatching { IShizukuService.Stub.asInterface(binder) }.getOrNull() ?: return null
        val proc = runCatching {
            service.newProcess(arrayOf("/system/bin/sh", "-c", command), null, "/")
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
