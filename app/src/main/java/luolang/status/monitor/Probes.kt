package luolang.status.monitor

/**
 * 采样自检脚本：在设置页里跑一遍，确认当前模式到底能读到什么。
 */
object Probes {

    val SCRIPT = """
        set +e
        echo "MODE=${'$'}(id 2>&1 | head -n 1)"
        echo "PATH=${'$'}PATH"
        echo "AWK=${'$'}(command -v awk 2>/dev/null)"
        echo "AWK_TRY=${'$'}(awk 'BEGIN{print "ok"}' 2>&1 | head -n 1)"
        echo "STAT=${'$'}(awk '${'$'}1=="cpu"{print ${'$'}2+${'$'}3+${'$'}4; exit}' /proc/stat 2>&1 | head -n 1)"
        echo "MEM=${'$'}(awk '/MemTotal/{print ${'$'}2}' /proc/meminfo 2>&1 | head -n 1)"
        echo "THERM=${'$'}(ls /sys/class/thermal 2>&1 | wc -l)"
        echo "ZONE=${'$'}(cat /sys/class/thermal/thermal_zone0/temp 2>&1 | head -n 1)"
        echo "GPU=${'$'}(cat /sys/class/kgsl/kgsl-3d0/gpu_busy_percentage 2>&1 | head -n 1)"
        echo "BATTERY=${'$'}(cat /sys/class/power_supply/battery/current_now 2>&1 | head -n 1)"
        echo "DUMPSYS=${'$'}(dumpsys thermalservice 2>&1 | head -n 1)"
        echo "DEBUGFS=${'$'}(ls /sys/kernel/debug 2>&1 | head -n 1)"
        echo "NETDEV=${'$'}(wc -l < /proc/net/dev 2>&1)"
    """.trimIndent()
}
