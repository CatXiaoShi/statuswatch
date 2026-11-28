package luolang.status.ui.cards

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import luolang.status.data.NpuInfo
import luolang.status.data.Snapshot
import luolang.status.ui.components.Sparkline
import luolang.status.ui.formatFreqMhz
import luolang.status.ui.formatInt
import java.util.Locale
import luolang.status.ui.appCardColor
import luolang.status.ui.appCardShape
import luolang.status.ui.Txt

private val NpuNormal = Color(0xFFBA68C8)
private val NpuHot = Color(0xFFE91E63)

@Composable
fun NpuCard(npu: NpuInfo?, snapshot: Snapshot?, history: List<Float>) {
    var showHelp by remember { mutableStateOf(false) }

    val metric = luolang.status.data.SettingsStore.state.npuMetric
    val usage = npu?.usagePct(metric) ?: 0.0
    val npuAvailable = npu?.available == true
    val accent = if (usage > 80.0) NpuHot else NpuNormal
    // 自动模式下标注当前由哪个指标主导（部分机型 HMX 不上报，实际负载在 Q6 / HVX 上）
    val drivenBy = if (metric == luolang.status.data.NpuMetric.AUTO && npuAvailable) {
        npu?.dominantMetric()
    } else {
        null
    }
    val powerOn = (npu?.powerState?.uppercase() ?: "OFF") == "ON"

    Card(
        shape = appCardShape(),
        colors = CardDefaults.cardColors(containerColor = appCardColor()),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Txt(
                        text = "NPU利用率",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Txt(
                            text = if (npuAvailable) String.format(Locale.US, "%.0f%%", usage) else "—",
                            style = MaterialTheme.typography.headlineSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                        )
                        if (drivenBy != null) {
                            Spacer(Modifier.size(6.dp))
                            Txt(
                                text = when (drivenBy) {
                                    luolang.status.data.NpuMetric.Q6 -> "Q6"
                                    luolang.status.data.NpuMetric.HVX -> "HVX"
                                    else -> "HMX"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                    }
                }
                if (npuAvailable) {
                    Sparkline(
                        values = history,
                        color = accent,
                        modifier = Modifier
                            .weight(1.6f)
                            .height(48.dp),
                    )
                } else {
                    Spacer(Modifier.weight(1.2f))
                }
            }

            // 状态行：HMX 电源 + 温度
            val temp = snapshot?.npuTempC()
            if (temp != null || npu != null) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // HMX 电源状态胶囊
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (powerOn) Color(0xFF43A047).copy(alpha = 0.18f)
                                else MaterialTheme.colorScheme.surfaceContainerHighest,
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Txt(
                            text = "HMX 电源: ${if (powerOn) "ON" else "OFF"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (powerOn) Color(0xFF43A047)
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (temp != null) {
                        Spacer(Modifier.size(8.dp))
                        TempPill(temp = temp)
                    }
                    if (npu != null && npu.lpmCount > 0) {
                        Spacer(Modifier.size(8.dp))
                        Txt(
                            text = "休眠 " + formatInt(npu.lpmCount),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 次级数据 2×2 网格
            NpuStatGrid(npu = npu)
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showHelp = !showHelp }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Txt(
                    text = "参数说明",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(if (showHelp) 180f else 0f),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (showHelp) {
                Column(modifier = Modifier.animateContentSize()) {
                    HelpRow("HMX", "张量核心利用率（NPU 主算力，Hexagon Matrix eXtension，本卡片显示的利用率为该值）")
                    HelpRow("HVX", "向量扩展核心利用率")
                    HelpRow("Q6", "标量核心负载：内核给 KCPS 时按当前时钟折算成百分比，无法折算则显示原始 KCPS")
                    HelpRow("时钟", "CDSP 当前核心频率")
                    HelpRow("HMX电源", "NPU 张量核电源状态（ON/OFF）")
                    HelpRow("休眠计数", "子系统低功耗模式累计进入次数")
                }
            }
        }
    }
}

@Composable
private fun NpuStatGrid(npu: NpuInfo?) {
    if (npu == null || !npu.available) {
        Txt(
            text = "NPU 不可用（未挂载 debugfs 或设备不支持 CDSP 监控）",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    val items = listOf(
        "HMX 张量" to String.format(Locale.US, "%.0f%%", npu.hmxPct),
        "HVX 向量" to String.format(Locale.US, "%.0f%%", npu.hvxPct),
        "Q6 标量" to when {
            npu.q6Pct >= 0.0 -> String.format(Locale.US, "%.0f%%", npu.q6Pct)
            npu.q6Kcps > 0.0 -> String.format(Locale.US, "%.0f KCPS", npu.q6Kcps)
            else -> "—"
        },
        "时钟" to formatFreqMhz(npu.clockKhz),
    )

    Column {
        items.chunked(2).forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { (label, value) ->
                    Column(modifier = Modifier.weight(1f)) {
                        Txt(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Txt(
                            text = value,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun HelpRow(term: String, desc: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Txt(
            text = term,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(0.9f),
        )
        Spacer(Modifier.size(8.dp))
        Txt(
            text = desc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1.6f),
        )
    }
}
