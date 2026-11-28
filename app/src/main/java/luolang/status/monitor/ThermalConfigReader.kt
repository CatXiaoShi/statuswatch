package luolang.status.monitor

import android.os.SystemClock
import luolang.status.data.ThermalConfig
import luolang.status.data.ThermalRow
import luolang.status.data.ThermalSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 只读读取系统温控配置：温控服务状态、内核热区与阈值、降温设备、限频策略、厂商温控参数。
 *
 * 所有访问都是读；普通模式下只能拿到内核热区与降温设备，root / Shizuku 才能看到
 * ThermalService 与 HAL 侧数据。
 */
object ThermalConfigReader {

    @Volatile
    private var cache: ThermalConfig = ThermalConfig()

    fun cached(): ThermalConfig = cache

    /** 读取一次，失败时保留旧数据。 */
    suspend fun read(force: Boolean = false): ThermalConfig = withContext(Dispatchers.IO) {
        val started = SystemClock.elapsedRealtime()
        val out = Engine.exec(SCRIPT, timeoutMs = 12_000L)
        if (out.isNullOrBlank()) {
            val fallback = cache.copy(
                error = "读取失败：当前模式（${Engine.mode.label}）无法访问温控参数",
                sampledAt = System.currentTimeMillis(),
            )
            cache = fallback
            return@withContext fallback
        }
        val rows = mutableListOf<Triple<String, String, String>>()
        for (raw in out.lineSequence()) {
            val line = raw.trim()
            if (!line.startsWith("TC=")) continue
            val body = line.removePrefix("TC=")
            val parts = body.split('|')
            if (parts.size < 3) continue
            rows += Triple(parts[0].trim(), parts[1].trim(), parts[2].trim())
        }
        val config = parse(rows, SystemClock.elapsedRealtime() - started)
        if (config.isEmpty) {
            cache = cache.copy(error = "未读到温控参数", sampledAt = System.currentTimeMillis())
            return@withContext cache
        }
        cache = config
        config
    }

    private fun parse(rows: List<Triple<String, String, String>>, costMs: Long): ThermalConfig {
        val grouped = linkedMapOf<String, MutableList<ThermalRow>>()
        for ((section, label, value) in rows) {
            if (label.isBlank() || value.isBlank()) continue
            grouped.getOrPut(section) { mutableListOf() } += ThermalRow(label, value)
        }
        // 状态类信息排在最前面；Thermal Status 转成中文说明
        val order = listOf("温控状态", "温控服务", "HAL 温度", "HAL 降温设备")
        val sections = order.mapNotNull { key ->
            grouped.remove(key)?.let { rows ->
                val mapped = if (key == "温控状态") {
                    rows.map { row ->
                        if (row.label == "Thermal Status" && row.value != "不可用") {
                            ThermalRow(row.label, statusLabel(row.value) + " · " + row.value)
                        } else {
                            row
                        }
                    }
                } else {
                    rows
                }
                ThermalSection(key, mapped)
            }
        } + grouped.map { (k, v) -> ThermalSection(k, v, note = noteFor(k)) }

        val status = sections.firstOrNull { it.title == "温控状态" }
            ?.rows?.firstOrNull { it.label == "Thermal Status" }?.value ?: ""
        val zoneCount = sections.firstOrNull { it.title == "内核热区" }?.rows?.size ?: 0
        val limit = sections.firstOrNull { it.title == "温控状态" }
            ?.rows?.firstOrNull { it.label == "CPU 阈值" }?.value
            ?.let { Regex("""(\d+)""").find(it)?.value?.toFloatOrNull() }
        return ThermalConfig(
            sections = sections,
            status = status,
            zoneCount = zoneCount,
            limitTempC = limit,
            sampledAt = System.currentTimeMillis(),
            error = if (costMs > 6000) "读取耗时 ${costMs}ms" else null,
        )
    }

    private fun noteFor(section: String): String? = when (section) {
        "内核热区" -> "来自 /sys/class/thermal/thermal_zone*，含内核驱动上报的温度与触发阈值（最多列出 80 个）"
        "内核降温设备" -> "来自 /sys/class/thermal/cooling_device*，状态 / 档位上限（最多列出 30 个）"
        "限频状态" -> "cpufreq policy 的当前上限与硬件上限，被温控压低时两者不等"
        "内核温控参数" -> "温控驱动模块参数（只读），不同内核命名差异较大"
        "厂商温控" -> "厂商私有温控节点（OPPO / 小米 / MTK 等），通常只在自家机型存在"
        else -> null
    }

    /** 温控状态的中文说明。 */
    fun statusLabel(raw: String): String {
        val n = raw.filter { it.isDigit() }.toIntOrNull()
        return when (n) {
            0 -> "正常（NONE）"
            1 -> "轻度限制（LIGHT）"
            2 -> "中度限制（MODERATE）"
            3 -> "重度限制（SEVERE）"
            4 -> "临界（CRITICAL）"
            5 -> "紧急（EMERGENCY）"
            6 -> "关机（SHUTDOWN）"
            else -> raw.ifBlank { "未知" }
        }
    }

    private val SCRIPT = """
        set +e
        emit() { printf 'TC=%s|%s|%s\n' "${'$'}1" "${'$'}2" "${'$'}3"; }
        clean() { printf '%s' "${'$'}1" | tr '|\n' '  ' | cut -c1-160; }

        SVC=${'$'}(dumpsys thermalservice 2>/dev/null)
        STATUS=${'$'}(printf '%s\n' "${'$'}SVC" | sed -n 's/^Thermal Status:[[:space:]]*//p' | head -n 1)
        emit "温控状态" "Thermal Status" "${'$'}(clean "${'$'}{STATUS:-不可用}")"
        OVR=${'$'}(printf '%s\n' "${'$'}SVC" | sed -n 's/^IsStatusOverride:[[:space:]]*//p' | head -n 1)
        [ -n "${'$'}OVR" ] && emit "温控状态" "状态覆盖" "${'$'}(clean "${'$'}OVR")"
        HALCNT=${'$'}(printf '%s\n' "${'$'}SVC" | awk '/Current temperatures from HAL/{f=1;next} f&&/^[[:space:]]*$/{exit} f' | grep -c .)
        [ -n "${'$'}HALCNT" ] && [ "${'$'}HALCNT" -gt 0 ] 2>/dev/null && emit "温控状态" "HAL 温度条目" "${'$'}HALCNT"

        HAL=${'$'}(printf '%s\n' "${'$'}SVC" | awk '/Current temperatures from HAL/{f=1;next} f&&/^[[:space:]]*$/{exit} f')
        [ -n "${'$'}HAL" ] && printf '%s\n' "${'$'}HAL" | head -n 24 | while IFS= read -r l; do
          n=${'$'}(printf '%s' "${'$'}l" | sed 's/^[[:space:]]*//;s/^[0-9]*:[[:space:]]*//')
          [ -z "${'$'}n" ] && continue
          case "${'$'}n" in *:*) emit "HAL 温度" "${'$'}{n%%:*}" "${'$'}(clean "${'$'}{n#*:}")";; esac
        done
        COOL=${'$'}(printf '%s\n' "${'$'}SVC" | awk '/Current cooling devices from HAL/{f=1;next} f&&/^[[:space:]]*$/{exit} f')
        [ -n "${'$'}COOL" ] && printf '%s\n' "${'$'}COOL" | head -n 24 | while IFS= read -r l; do
          n=${'$'}(printf '%s' "${'$'}l" | sed 's/^[[:space:]]*//;s/^[0-9]*:[[:space:]]*//')
          [ -z "${'$'}n" ] && continue
          case "${'$'}n" in *:*) emit "HAL 降温设备" "${'$'}{n%%:*}" "${'$'}(clean "${'$'}{n#*:}")";; esac
        done

        ZN=0; CD=0; MINTRIP=""; MAXTRIP=""
        for z in /sys/class/thermal/thermal_zone*; do
          [ -d "${'$'}z" ] || continue
          t=${'$'}(cat "${'$'}z/type" 2>/dev/null)
          [ -z "${'$'}t" ] && continue
          ZN=${'$'}((ZN + 1))
          v=${'$'}(cat "${'$'}z/temp" 2>/dev/null)
          trip=""
          for i in 0 1 2 3 4 5 6 7; do
            f="${'$'}z/trip_point_${'$'}i_temp"
            [ -f "${'$'}f" ] || continue
            tv=${'$'}(cat "${'$'}f" 2>/dev/null)
            case "${'$'}tv" in ''|*[!0-9]*) continue;; esac
            tt=${'$'}((tv / 1000))
            trip="${'$'}trip${'$'}{trip:+, }${'$'}tt"
            case "${'$'}t" in
              cpu*|cpuss*|soc*)
                [ -z "${'$'}MINTRIP" ] && MINTRIP=${'$'}tt
                [ "${'$'}tt" -lt "${'$'}MINTRIP" ] 2>/dev/null && MINTRIP=${'$'}tt
                [ -z "${'$'}MAXTRIP" ] && MAXTRIP=${'$'}tt
                [ "${'$'}tt" -gt "${'$'}MAXTRIP" ] 2>/dev/null && MAXTRIP=${'$'}tt
                ;;
            esac
          done
          cur=${'$'}(awk -v v="${'$'}{v:-0}" 'BEGIN{printf "%.1f", v/1000}')
          [ "${'$'}ZN" -le 80 ] && emit "内核热区" "${'$'}t" "${'$'}cur°C${'$'}{trip:+ · 阈值 ${'$'}{trip}°C}"
        done

        for c in /sys/class/thermal/cooling_device*; do
          [ -d "${'$'}c" ] || continue
          t=${'$'}(cat "${'$'}c/type" 2>/dev/null)
          cur=${'$'}(cat "${'$'}c/cur_state" 2>/dev/null)
          mx=${'$'}(cat "${'$'}c/max_state" 2>/dev/null)
          [ -z "${'$'}t" ] && continue
          CD=${'$'}((CD + 1))
          [ "${'$'}CD" -le 30 ] && emit "内核降温设备" "${'$'}t" "状态 ${'$'}{cur:-?}/${'$'}{mx:-?}"
        done

        for p in /sys/devices/system/cpu/cpufreq/policy*; do
          [ -d "${'$'}p" ] || continue
          max=${'$'}(cat "${'$'}p/cpuinfo_max_freq" 2>/dev/null)
          smx=${'$'}(cat "${'$'}p/scaling_max_freq" 2>/dev/null)
          gov=${'$'}(cat "${'$'}p/scaling_governor" 2>/dev/null)
          idx=${'$'}(basename "${'$'}p" | tr -dc 0-9)
          if [ -n "${'$'}smx" ] && [ -n "${'$'}max" ] && [ "${'$'}max" -gt 0 ] 2>/dev/null; then
            emit "限频状态" "policy${'$'}idx" "上限 ${'$'}((smx / 1000))MHz / 硬件 ${'$'}((max / 1000))MHz · ${'$'}{gov:-?}"
          fi
        done

        for p in /sys/module/*thermal*/parameters/* /sys/module/thermal_zone/parameters/*; do
          [ -f "${'$'}p" ] || continue
          n=${'$'}(basename "${'$'}p")
          v=${'$'}(cat "${'$'}p" 2>/dev/null | tr '\n' ' ')
          emit "内核温控参数" "${'$'}n" "${'$'}(clean "${'$'}{v:-?}")"
        done

        for p in /proc/oplus_thermal/* /sys/class/thermal/thermal_message/* /sys/kernel/thermal/* /proc/driver/thermal/* /proc/mtk_thermal/*; do
          [ -f "${'$'}p" ] || continue
          n=${'$'}(basename "${'$'}p")
          v=${'$'}(cat "${'$'}p" 2>/dev/null | tr '\n' ' ')
          emit "厂商温控" "${'$'}n" "${'$'}(clean "${'$'}{v:-?}")"
        done

        emit "温控状态" "热区数量" "${'$'}ZN"
        emit "温控状态" "降温设备" "${'$'}CD"
        [ -n "${'$'}MINTRIP" ] && emit "温控状态" "CPU 阈值" "${'$'}{MINTRIP}~${'$'}{MAXTRIP}°C"
    """.trimIndent()
}
