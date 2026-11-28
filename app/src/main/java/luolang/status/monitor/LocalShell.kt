package luolang.status.monitor

import java.util.concurrent.TimeUnit

/**
 * 普通模式（应用自身 uid）执行 shell。
 *
 * 不需要任何授权，能读取 /proc 中对应用可见的部分：CPU、内存、热区、部分 sysfs。
 */
object LocalShell {

    fun exec(command: String, timeoutMs: Long = 8000L): String? = runCatching {
        val builder = ProcessBuilder("/system/bin/sh", "-c", command)
            .redirectErrorStream(true)
        builder.environment()["PATH"] =
            "/system/bin:/system/xbin:/system_ext/bin:/vendor/bin:/product/bin" +
                ":/apex/com.android.runtime/bin:/data/adb/ksu/bin:/data/adb/magisk"
        val proc = builder.start()
        val sb = StringBuilder()
        val reader = Thread {
            runCatching {
                proc.inputStream.bufferedReader().forEachLine { sb.append(it).append('\n') }
            }
        }
        reader.isDaemon = true
        reader.start()
        reader.join(timeoutMs)
        if (reader.isAlive) {
            runCatching { proc.destroy() }
            reader.join(500)
        }
        proc.waitFor(300, TimeUnit.MILLISECONDS)
        sb.toString()
    }.getOrNull()
}
