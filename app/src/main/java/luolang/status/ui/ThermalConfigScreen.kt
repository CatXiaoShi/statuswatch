package luolang.status.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import luolang.status.data.ThermalConfig
import luolang.status.data.ThermalSection
import luolang.status.monitor.Engine
import luolang.status.monitor.ThermalConfigReader
import luolang.status.ui.components.Badge
import luolang.status.ui.components.GlassCard
import luolang.status.ui.components.InfoRow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 温控参数二级页：只读展示系统里所有能找到的温控配置。
 */
@Composable
fun ThermalConfigScreen() {
    var config by remember { mutableStateOf(ThermalConfigReader.cached()) }
    var loading by remember { mutableStateOf(true) }
    var reload by remember { mutableStateOf(0) }

    androidx.compose.runtime.LaunchedEffect(reload) {
        loading = true
        config = ThermalConfigReader.read()
        loading = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 0.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "系统温控配置",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "全部为只读读取，不修改任何系统设置",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Badge(text = Engine.mode.label, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
                Spacer(Modifier.height(6.dp))
                val statusRow = config.sections.firstOrNull { it.title == "温控状态" }
                    ?.rows?.firstOrNull { it.label == "Thermal Status" }?.value
                InfoRow("温控状态", ThermalConfigReader.statusLabel(statusRow.orEmpty()))
                InfoRow("热区 / 降温设备", "${config.zoneCount} / " + coolingCount(config))
                config.limitTempC?.let {
                    InfoRow("CPU 阈值", String.format(Locale.US, "%.0f°C 起", it))
                }
                if (config.sampledAt > 0) {
                    InfoRow(
                        "读取时间",
                        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(config.sampledAt)),
                    )
                }
                TextButton(onClick = { reload++ }) { Text("重新读取") }
                config.error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        if (config.isEmpty && !loading) {
            item {
                GlassCard {
                    Text(
                        text = "没有读到温控参数。普通模式下 /sys/class/thermal 通常仍可读，若这里为空说明内核没有导出热区。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        items(config.sections) { section ->
            ThermalSectionCard(section)
        }
    }
}

private fun coolingCount(config: ThermalConfig): String {
    val n = config.sections.firstOrNull { it.title == "内核降温设备" }?.rows?.size
    return if (n != null) "$n" else "—"
}

@Composable
private fun ThermalSectionCard(section: ThermalSection) {
    var expanded by remember(section.title) { mutableStateOf(section.rows.size <= 10) }
    val visible = if (expanded) section.rows else section.rows.take(8)

    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = section.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${section.rows.size} 项",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        section.note?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Column(modifier = Modifier.animateContentSize()) {
            visible.forEachIndexed { index, row ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = row.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = row.value,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }
        }
        if (section.rows.size > 8) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "收起" else "展开全部 ${section.rows.size} 项")
            }
        }
    }
}
