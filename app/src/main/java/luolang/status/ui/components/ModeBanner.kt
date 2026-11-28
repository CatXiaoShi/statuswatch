package luolang.status.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import luolang.status.monitor.Engine
import luolang.status.monitor.Mode
import luolang.status.ui.Txt

/**
 * 顶部模式提示：不是 Root 时告诉用户哪些数据会缺失，点一下去设置。
 */
@Composable
fun ModeBanner(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val mode = Engine.mode
    if (mode == Mode.ROOT) return
    val (title, desc, color) = when (mode) {
        Mode.SHIZUKU -> Triple(
            "Shizuku 模式",
            "shell 身份：CPU / GPU / 内存 / 存储 / 温度 / dumpsys 都能读；NPU 取决于 debugfs 是否已挂载可读",
            MaterialTheme.colorScheme.primary,
        )
        else -> Triple(
            "普通模式",
            "仅能读取应用可见的数据：CPU、内存、热区温度；GPU / NPU / 存储详情缺失",
            Color(0xFFFF8A00),
        )
    }
    GlassCard(modifier = modifier.fillMaxWidth(), onClick = onOpenSettings) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                Txt(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Txt(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.size(8.dp))
            Txt(
                text = "去设置 ›",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** 采样异常提示（例如普通模式下脚本无法执行）。 */
@Composable
fun SamplingErrorBanner(text: String, modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Txt(
            text = "采样异常：$text",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFFF6B63),
        )
        Txt(
            text = "可在设置页点「采样自检」查看当前模式能执行哪些命令。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
