package luolang.status.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import luolang.status.data.TempSeries
import luolang.status.data.ThermalConfig
import luolang.status.monitor.Engine
import luolang.status.monitor.Monitor
import luolang.status.monitor.ThermalConfigReader
import luolang.status.ui.components.Badge
import luolang.status.ui.components.ChartSeries
import luolang.status.ui.components.ExpandHint
import luolang.status.ui.components.GlassCard
import luolang.status.ui.components.InfoRow
import luolang.status.ui.components.MultiLineChart
import luolang.status.ui.formatInterval
import java.util.Locale

/** 温度序列的配色（与磁贴区分，尽量彼此可辨）。 */
fun tempColor(series: TempSeries): Color = when (series) {
    TempSeries.CPU -> Color(0xFF3482FF)
    TempSeries.GPU -> Color(0xFF2BB673)
    TempSeries.NPU -> Color(0xFF8A5CF6)
    TempSeries.DISK -> Color(0xFFFF8A00)
    TempSeries.BATTERY -> Color(0xFFF05D8C)
    TempSeries.BOARD -> Color(0xFF6B7280)
}

/**
 * 工具页：温度合并曲线（一级）与温控参数入口（二级）。
 */
@Composable
fun ToolsScreen(
    state: Monitor.State,
    onOpenThermal: () -> Unit,
) {
    var hidden by remember { mutableStateOf(setOf<String>()) }
    val config by produceState<ThermalConfig>(ThermalConfigReader.cached()) {
        value = ThermalConfigReader.read()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TemperatureChartCard(
                state = state,
                hidden = hidden,
                onToggle = { label ->
                    hidden = if (label in hidden) hidden - label else hidden + label
                },
            )
        }
        item {
            ThermalConfigCard(config = config, onOpen = onOpenThermal)
        }
        item {
            SamplingStatusCard(state = state)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemperatureChartCard(
    state: Monitor.State,
    hidden: Set<String>,
    onToggle: (String) -> Unit,
) {
    val series = TempSeries.entries.map { s ->
        ChartSeries(
            label = s.label,
            color = tempColor(s),
            values = state.tempHistory[s].orEmpty(),
            visible = s.label !in hidden,
        )
    }
    val visibleCount = series.count { it.visible && it.values.isNotEmpty() }
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "温度曲线",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "把各传感器里可能是真实温度的读数合并到一张图",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Badge(text = "$visibleCount 路", color = MaterialTheme.colorScheme.primary)
        }

        Spacer(Modifier.height(12.dp))

        if (visibleCount == 0) {
            Text(
                text = "暂无温度数据，请确认当前模式下能读取 /sys/class/thermal",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            MultiLineChart(
                series = series,
                modifier = Modifier.fillMaxWidth().height(170.dp),
            )
        }

        Spacer(Modifier.height(10.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            series.forEach { s ->
                val values = s.values
                val current = values.lastOrNull()
                val enabled = s.label !in hidden
                val color = if (enabled) s.color else s.color.copy(alpha = 0.35f)
                Row(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                        .background(
                            if (enabled) s.color.copy(alpha = 0.12f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                        )
                        .clickable { onToggle(s.label) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(color),
                    )
                    Text(
                        text = s.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 5.dp),
                    )
                    Text(
                        text = if (current != null) String.format(Locale.US, " %.0f°", current) else " —",
                        style = MaterialTheme.typography.labelMedium,
                        color = color,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThermalConfigCard(config: ThermalConfig, onOpen: () -> Unit) {
    GlassCard(onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "温控参数",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "只读读取系统的温控服务、热区阈值与降温设备",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Badge(text = "只读", color = Color(0xFF43A047))
        }

        Spacer(Modifier.height(10.dp))
        if (config.isEmpty) {
            Text(
                text = config.error ?: "正在读取…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val statusRow = config.sections.firstOrNull { it.title == "温控状态" }
                ?.rows?.firstOrNull { it.label == "Thermal Status" }?.value
            InfoRow("温控状态", ThermalConfigReader.statusLabel(statusRow.orEmpty()))
            InfoRow("热区数量", if (config.zoneCount > 0) "${config.zoneCount} 个" else "—")
            config.limitTempC?.let {
                InfoRow("CPU 触发阈值", String.format(Locale.US, "%.0f°C 起", it))
            }
        }

        Spacer(Modifier.height(10.dp))
        ExpandHint(text = "点击查看全部温控参数")
    }
}

@Composable
private fun SamplingStatusCard(state: Monitor.State) {
    GlassCard {
        Text(
            text = "采样状态",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
        Spacer(Modifier.height(6.dp))
        InfoRow("采集模式", Engine.modeTitle())
        InfoRow("采样间隔", formatInterval(luolang.status.data.SettingsStore.state.intervalMs))
        InfoRow("本轮耗时", "${state.lastCostMs} ms")
        InfoRow("后台运行", if (state.sampling) "是（前台服务）" else "否")
        InfoRow("曲线点数", "${state.cpuHistory.size} / ${Monitor.POINTS}")
        state.error?.let { InfoRow("最近错误", it) }
    }
}

/** 供设置页复用的小节分隔。 */
@Composable
fun SectionSpacer() {
    Spacer(Modifier.height(4.dp))
}
