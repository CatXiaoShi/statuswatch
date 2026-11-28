package luolang.status.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import luolang.status.data.AppSettings
import luolang.status.data.DeviceInfo
import luolang.status.data.DisplayMode
import luolang.status.data.Snapshot
import luolang.status.monitor.Monitor
import luolang.status.ui.cards.CpuCard
import luolang.status.ui.cards.DiskCard
import luolang.status.ui.cards.FooterCard
import luolang.status.ui.cards.GpuCard
import luolang.status.ui.cards.HeaderCard
import luolang.status.ui.cards.MemoryCard
import luolang.status.ui.cards.NpuCard
import luolang.status.ui.cards.PowerCard
import luolang.status.ui.components.MetricTile
import luolang.status.ui.components.ModeBanner
import luolang.status.ui.components.SamplingErrorBanner
import java.util.Locale

private val CpuBlue = Color(0xFF3482FF)
private val GpuGreen = Color(0xFF2BB673)
private val MemCyan = Color(0xFF4FC3F7)
private val DiskOrange = Color(0xFFFF8A00)
private val NpuPurple = Color(0xFF8A5CF6)
private val PowerPink = Color(0xFFF05D8C)

/**
 * 概览页：列表（大卡片）/ 磁贴（网格）两种显示方式，宽屏自动双列。
 */
@Composable
fun DashboardScreen(
    state: Monitor.State,
    settings: AppSettings,
    onOpenSettings: () -> Unit,
) {
    val snapshot = state.snapshot
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        if (settings.displayMode == DisplayMode.TILE) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (wide) 3 else 2),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    ModeBanner(onOpenSettings = onOpenSettings)
                }
                state.error?.let { err ->
                    item(span = { GridItemSpan(maxLineSpan) }) { SamplingErrorBanner(err) }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    HeaderCard(device = state.device, snapshot = snapshot)
                }
                items(tiles(state, settings)) { tile ->
                    MetricTile(
                        title = tile.title,
                        value = tile.value,
                        unit = tile.unit,
                        subtitle = tile.subtitle,
                        color = tile.color,
                        history = tile.history,
                        maxValue = tile.maxValue,
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    FooterCard(snapshot = snapshot)
                }
            }
        } else {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(if (wide) 2 else 1),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalItemSpacing = 12.dp,
                modifier = Modifier.fillMaxSize(),
            ) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    ModeBanner(onOpenSettings = onOpenSettings)
                }
                state.error?.let { err ->
                    item(span = StaggeredGridItemSpan.FullLine) { SamplingErrorBanner(err) }
                }
                item(span = StaggeredGridItemSpan.FullLine) {
                    HeaderCard(device = state.device, snapshot = snapshot)
                }
                item { CpuCard(snapshot = snapshot, history = state.cpuHistory) }
                item { GpuCard(snapshot = snapshot, history = state.gpuHistory) }
                item { MemoryCard(mem = snapshot?.mem, history = state.memHistory, device = state.device) }
                item {
                    DiskCard(
                        disk = snapshot?.disk,
                        device = state.device,
                        snapshot = snapshot,
                        readHistory = state.diskReadHistory,
                        writeHistory = state.diskWriteHistory,
                    )
                }
                item { NpuCard(npu = snapshot?.npu, snapshot = snapshot, history = state.npuHistory) }
                item {
                    PowerCard(
                        snapshot = snapshot,
                        history = state.powerHistory,
                        settings = settings.toPowerSettings(),
                        onSettingsChange = { ps ->
                            luolang.status.data.SettingsStore.update {
                                it.copy(
                                    powerUnit = ps.unit,
                                    powerInvert = ps.invert,
                                    powerScale = ps.scale,
                                )
                            }
                        },
                    )
                }
                item(span = StaggeredGridItemSpan.FullLine) { FooterCard(snapshot = snapshot) }
            }
        }
    }
}

private data class Tile(
    val title: String,
    val value: String,
    val unit: String?,
    val subtitle: String?,
    val color: Color,
    val history: List<Float>,
    val maxValue: Float = 100f,
)

private fun tiles(state: Monitor.State, settings: AppSettings): List<Tile> {
    val snap: Snapshot? = state.snapshot
    val device: DeviceInfo? = state.device
    val cpuTemp = snap?.socTempC()
    val gpuTemp = snap?.gpuTempC()
    val npuTemp = snap?.npuTempC()
    val gpu = snap?.gpu
    val npu = snap?.npu
    return listOf(
        Tile(
            title = "CPU",
            value = if (snap?.cpuAvailable != false) String.format(Locale.US, "%.0f", snap?.cpuUsagePct ?: 0.0) else "—",
            unit = if (snap?.cpuAvailable != false) "%" else null,
            subtitle = if (snap?.cpuAvailable == false) {
                "当前模式读不到 /proc/stat"
            } else {
                listOfNotNull(
                    cpuTemp?.let { String.format(Locale.US, "%.0f°C", it) },
                    snap?.cores?.size?.takeIf { it > 0 }?.let { "$it 核" },
                ).joinToString(" · ").ifEmpty { null }
            },
            color = CpuBlue,
            history = if (snap?.cpuAvailable != false) state.cpuHistory else emptyList(),
        ),
        Tile(
            title = "GPU",
            value = if (gpu?.available == true) String.format(Locale.US, "%.0f", gpu.loadPct) else "—",
            unit = if (gpu?.available == true) "%" else null,
            subtitle = if (gpu?.available == true) {
                listOfNotNull(
                    gpuTemp?.let { String.format(Locale.US, "%.0f°C", it) },
                    gpu.curKhz.takeIf { it > 0 }?.let { formatFreqMhz(it) },
                ).joinToString(" · ")
            } else {
                "当前模式不可用"
            },
            color = GpuGreen,
            history = if (gpu?.available == true) state.gpuHistory else emptyList(),
        ),
        Tile(
            title = "内存",
            value = String.format(Locale.US, "%.0f", snap?.mem?.ramPct ?: 0f),
            unit = "%",
            subtitle = snap?.mem?.let { "${formatKb(it.usedKb)} / ${formatKb(it.totalKb)}" },
            color = MemCyan,
            history = state.memHistory,
        ),
        Tile(
            title = "存储",
            value = String.format(Locale.US, "%.1f", (snap?.disk?.readBps ?: 0.0) / 1048576.0),
            unit = "MB/s",
            subtitle = "写 ${String.format(Locale.US, "%.1f", (snap?.disk?.writeBps ?: 0.0) / 1048576.0)} MB/s",
            color = DiskOrange,
            history = state.diskReadHistory,
        ),
        Tile(
            title = "NPU",
            value = if (npu?.available == true) {
                String.format(Locale.US, "%.0f", npu.usagePct(settings.npuMetric))
            } else {
                "—"
            },
            unit = if (npu?.available == true) "%" else null,
            subtitle = if (npu?.available == true) {
                listOfNotNull(
                    when (settings.npuMetric) {
                        luolang.status.data.NpuMetric.HMX -> "HMX"
                        luolang.status.data.NpuMetric.HVX -> "HVX"
                        luolang.status.data.NpuMetric.Q6 -> "Q6"
                        luolang.status.data.NpuMetric.AUTO -> npu.dominantMetric().let {
                            if (it == luolang.status.data.NpuMetric.Q6) "Q6" else it.name
                        }
                    },
                    npuTemp?.let { String.format(Locale.US, "%.0f°C", it) },
                ).joinToString(" · ")
            } else {
                "当前模式不可用"
            },
            color = NpuPurple,
            history = if (npu?.available == true) state.npuHistory else emptyList(),
        ),
        Tile(
            title = "功耗",
            value = String.format(Locale.US, "%.2f", kotlin.math.abs(snap?.battery?.powerW ?: 0.0)),
            unit = "W",
            subtitle = if (snap?.battery?.charging == true) "充电中" else "放电中",
            color = PowerPink,
            history = state.powerHistory,
            maxValue = (state.powerHistory.maxOrNull() ?: 1f).coerceAtLeast(1f),
        ),
    )
}
