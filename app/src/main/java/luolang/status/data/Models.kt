package luolang.status.data

/**
 * 设备静态信息（启动时读取一次）。
 */
data class DeviceInfo(
    val model: String,
    val hardware: String,
    val gpu: String,
    val opengl: String,
    val kernel: String,
    val diskModel: String = "",
    val diskVendor: String = "",
    val ramModel: String = "",
    val ramVendor: String = "",
    val ramType: String = "",
)

/** 功耗计算设置（不同设备单位/方向不一致，允许手动校准）。 */
data class PowerSettings(
    val unit: String = "auto",   // auto / ua / ma
    val invert: Boolean = false,
    val scale: Float = 1.0f,
)

/** /proc/diskstats 的原始累计值。 */
data class DiskStatRaw(
    val reads: Long,
    val sectorsRead: Long,
    val writes: Long,
    val sectorsWritten: Long,
    val inflight: Int,
    val ioTicks: Long,
)

/** 磁盘 / 存储。 */
data class DiskInfo(
    val available: Boolean = false,
    val device: String = "",
    val fsType: String = "",
    val readBps: Double = 0.0,
    val writeBps: Double = 0.0,
    val readIops: Double = 0.0,
    val writeIops: Double = 0.0,
    val busyPct: Double = 0.0,
    val inflight: Int = 0,
    val totalBytes: Long = 0,
    val freeBytes: Long = 0,
    /** UFS life_time_estimation_a 原始值（0x01..0x0B），-1 表示不可用。 */
    val life: Int = -1,
    /** UFS eol_info：1 正常 / 2 警告 / 3 紧急，-1 表示不可用。 */
    val eol: Int = -1,
    /** 本次开机写入量（字节，部分厂商提供）。 */
    val sessionWriteBytes: Long = 0,
    /** 本次开机读取量（字节，部分厂商提供）。 */
    val sessionReadBytes: Long = 0,
    val raw: DiskStatRaw? = null,
) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0)
    val usedPct: Float get() = if (totalBytes > 0) usedBytes.toFloat() / totalBytes * 100f else 0f
    /** 由 life_time_estimation 估计的损耗区间上限（%）。 */
    val wearPct: Int get() = if (life in 1..11) (life - 1) * 10 else -1
}


/**
 * 单个 CPU 核心的当前频率与最高频率（单位 kHz）。
 */
data class CpuCore(
    val index: Int,
    val freqKhz: Long,
    val maxKhz: Long = 0L,
)

/** 一个 cpufreq policy（频率簇）。 */
data class CpuPolicy(
    val cpus: String,
    val governor: String,
    val minKhz: Long,
    val maxKhz: Long,
)

/** GPU（Adreno kgsl）信息。 */
data class GpuInfo(
    val available: Boolean = false,
    val loadPct: Double = 0.0,
    val curKhz: Long = 0L,
    val maxKhz: Long = 0L,
    val minKhz: Long = 0L,
    val governor: String = "",
    val tempMillis: Long = 0L,
    val model: String = "",
)

/**
 * /proc/stat 第一行（cpu 总计）的原始累计值，用于两次采样间计算占用率。
 */
data class CpuStat(
    val user: Long,
    val nice: Long,
    val system: Long,
    val idle: Long,
    val iowait: Long,
    val irq: Long,
    val softirq: Long,
    val steal: Long,
) {
    val total: Long get() = user + nice + system + idle + iowait + irq + softirq + steal
    val idleTotal: Long get() = idle + iowait
}

/** 热区（type 为内核命名，temp 单位为 0.001 °C）。 */
data class ThermalZone(
    val type: String,
    val tempMillis: Long,
)

data class MemoryInfo(
    val totalKb: Long,
    val availableKb: Long,
    val freeKb: Long,
    val swapTotalKb: Long,
    val swapFreeKb: Long,
    val zramAlgo: String?,
    val zramOrigBytes: Long,
    val zramComprBytes: Long,
    val zramMemUsedBytes: Long,
    val zramExtBytes: Long,
    val pswpinPages: Long,
    val pswpoutPages: Long,
) {
    val usedKb: Long get() = (totalKb - availableKb).coerceAtLeast(0)
    val ramPct: Float get() = if (totalKb > 0) usedKb.toFloat() / totalKb * 100f else 0f
    val swapUsedKb: Long get() = (swapTotalKb - swapFreeKb).coerceAtLeast(0)
    val swapPct: Float get() = if (swapTotalKb > 0) swapUsedKb.toFloat() / swapTotalKb * 100f else 0f
    /** 压缩率：压缩后 / 原始，越小压缩效果越好。 */
    val zramRatioPct: Float
        get() = if (zramOrigBytes > 0) zramComprBytes.toFloat() / zramOrigBytes * 100f else 0f
}

data class NpuInfo(
    val available: Boolean,
    val hmxPct: Double,
    val hvxPct: Double,
    val q6Kcps: Double,
    /** Q6 折算出的利用率（%），-1 表示无法可信折算。 */
    val q6Pct: Double = -1.0,
    val clockKhz: Long,
    val powerState: String,
    val lpmCount: Long,
) {
    /** Q6 折算值是否可信。 */
    val q6Known: Boolean get() = q6Pct >= 0.0

    /** 按选择的指标计算利用率（%）。 */
    fun usagePct(metric: NpuMetric): Double = when (metric) {
        NpuMetric.HMX -> hmxPct
        NpuMetric.HVX -> hvxPct
        NpuMetric.Q6 -> if (q6Known) q6Pct else 0.0
        NpuMetric.AUTO -> maxOf(
            hmxPct,
            hvxPct,
            if (q6Known) q6Pct else 0.0,
        )
    }

    /** 自动模式下当前由哪个指标主导。 */
    fun dominantMetric(): NpuMetric {
        val candidates = listOfNotNull(
            NpuMetric.HMX to hmxPct,
            NpuMetric.HVX to hvxPct,
            if (q6Known) NpuMetric.Q6 to q6Pct else null,
        )
        return candidates.maxByOrNull { it.second }?.first ?: NpuMetric.HMX
    }
}

data class BatteryInfo(
    val capacityPct: Int,
    val tempMillis: Long,
    /** 当前功耗（W）。充电为正，放电为负。 */
    val powerW: Double = 0.0,
    val charging: Boolean = false,
)

data class NetInfo(
    val rxBytes: Long,
    val txBytes: Long,
)

/**
 * 一次采样得到的完整快照。
 */
data class Snapshot(
    val cpuUsagePct: Double,
    /** 是否能读到 /proc/stat（普通模式下部分系统会禁止）。 */
    val cpuAvailable: Boolean = true,
    val cores: List<CpuCore>,
    /** 每核占用率（与 cores 的 index 对齐）。 */
    val coreLoads: List<Float> = emptyList(),
    /** 每核原始累计值，供下一次采样计算增量。 */
    val coreStats: Map<Int, CpuStat> = emptyMap(),
    val cpuStat: CpuStat,
    val policies: List<CpuPolicy> = emptyList(),
    val onlineCpus: String = "",
    val load1: Double = 0.0,
    val load5: Double = 0.0,
    val load15: Double = 0.0,
    val procsRunning: Int = 0,
    val procsBlocked: Int = 0,
    val mem: MemoryInfo,
    val npu: NpuInfo,
    val gpu: GpuInfo = GpuInfo(),
    val disk: DiskInfo = DiskInfo(),
    val battery: BatteryInfo,
    val thermalZones: List<ThermalZone>,
    val uptimeSec: Long,
    val net: NetInfo,
    val netRxRateBps: Double,
    val netTxRateBps: Double,
) {
    /** 挑选 SoC/CPU 相关热区温度（°C），跳过读数为 0 的 cpuss 等无效传感器。 */
    fun socTempC(): Float? {
        val valid = thermalZones.filter { it.tempMillis > 0 }
        val cpuZones = valid.filter { it.type.lowercase().startsWith("cpu-") }
        val key = cpuZones.maxByOrNull { it.tempMillis }
            ?: valid.firstOrNull {
                val t = it.type.lowercase()
                t.contains("soc") || t.contains("cpu") || t.contains("tsens") ||
                    t.contains("mtkts") || t.contains("quiet") ||
                    t.contains("tj") || t.contains("soc_thermal")
            }
            ?: valid.firstOrNull()
        return key?.let { it.tempMillis / 1000f }
    }

    /** GPU 温度（°C）：优先 kgsl 自带 temp，其次 gpuss 热区。 */
    fun gpuTempC(): Float? {
        if (gpu.tempMillis > 0) return gpu.tempMillis / 1000f
        val key = thermalZones.filter { it.tempMillis > 0 }
            .firstOrNull { it.type.lowercase().contains("gpuss") || it.type.lowercase().contains("gpu") }
        return key?.let { it.tempMillis / 1000f }
    }

    /** 存储温度（°C）：查找 ufs / emmc / storage 类热区。 */
    fun diskTempC(): Float? {
        val key = thermalZones.filter { it.tempMillis > 0 }.firstOrNull {
            val t = it.type.lowercase()
            t.contains("ufs") || t.contains("emmc") || t.contains("storage") ||
                t.contains("nvme") || t.contains("mmc")
        }
        return key?.let { it.tempMillis / 1000f }
    }

    fun npuTempC(): Float? {
        // 只认可信范围内的读数，并排除 CPU / SoC 相关热区，避免拿到 100°C 的假值
        val valid = thermalZones.filter { it.tempMillis in 1000L..110_000L }
        val zones = valid.filter { z ->
            val t = z.type.lowercase()
            val matches = t.contains("nsp") || t.contains("npu") || t.contains("hmx") ||
                t.contains("hvx") || t.contains("cdsp") || t.contains("aie")
            val isCpu = t.contains("cpu") || t.contains("soc") || t.contains("cpuss")
            matches && !isCpu
        }
        if (zones.isEmpty()) return null
        // 优先带 nsp / npu 的名字，再取中位数，避免单个虚高传感器带偏
        val preferred = zones.filter {
            val t = it.type.lowercase()
            t.contains("nsp") || t.contains("npu")
        }
        val list = (if (preferred.isNotEmpty()) preferred else zones)
            .map { it.tempMillis / 1000f }
            .sorted()
        return list[list.size / 2]
    }

    fun batteryTempC(): Float? = if (battery.tempMillis > 0) battery.tempMillis / 10f else null

    /**
     * 合并所有「可能是真实温度」的来源，返回按序列去重后的温度（°C）。
     *
     * 每个序列只取该类别中数值最高的热区；主板 / 环境取未被前几类占用的热区，
     * 避免同一传感器在图表里重复出现。
     */
    fun temps(): Map<TempSeries, Float> {
        val out = linkedMapOf<TempSeries, Float>()
        val valid = thermalZones.filter { it.tempMillis > 0 }
        val used = mutableSetOf<String>()

        fun pick(series: TempSeries, vararg needles: String): Float? {
            val zone = valid
                .filter { z ->
                    val t = z.type.lowercase()
                    needles.any { t.contains(it) } && z.type !in used
                }
                .maxByOrNull { it.tempMillis }
                ?: return null
            used += zone.type
            val v = zone.tempMillis / 1000f
            out[series] = v
            return v
        }

        // CPU：内核通常命名为 cpu-0-0 / cpuss-0 / soc_thermal
        pick(
            TempSeries.CPU,
            "cpu-", "cpuss", "cpu_", "mtktscpu", "tsens", "soc_thermal", "soc",
            "ap_thermal", "cluster", "big", "little", "gold", "silver",
        )
        pick(TempSeries.GPU, "gpuss", "gpu")
        pick(TempSeries.NPU, "npu", "nsp", "cdsp", "aie", "mdm")
        pick(TempSeries.DISK, "ufs", "emmc", "storage", "nvme", "mmc")
        // 电池：优先 power_supply 的电池温度
        val batt = batteryTempC()
        if (batt != null && batt > 0f) out[TempSeries.BATTERY] = batt
        // 主板 / 环境：剩余热区中最高者
        val board = valid.filter { it.type !in used }.maxByOrNull { it.tempMillis }
        if (board != null) out[TempSeries.BOARD] = board.tempMillis / 1000f

        // 兜底：一个热区都没有时，至少给出 SoC 温度
        if (out.isEmpty()) socTempC()?.let { out[TempSeries.CPU] = it }
        return out
    }
}

/** 温度图表的序列。 */
enum class TempSeries(val label: String) {
    CPU("CPU"),
    GPU("GPU"),
    NPU("NPU"),
    DISK("存储"),
    BATTERY("电池"),
    BOARD("主板"),
}

/** 二阶展开页里的一行只读参数。 */
data class ThermalRow(val label: String, val value: String)

/** 温控参数分组。 */
data class ThermalSection(val title: String, val rows: List<ThermalRow>, val note: String? = null)

/** 系统温控配置快照（只读）。 */
data class ThermalConfig(
    val sections: List<ThermalSection> = emptyList(),
    val status: String = "",
    val zoneCount: Int = 0,
    val limitTempC: Float? = null,
    val sampledAt: Long = 0L,
    val error: String? = null,
) {
    val isEmpty: Boolean get() = sections.isEmpty()
}
