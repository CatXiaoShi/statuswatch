package luolang.status.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import luolang.status.monitor.Engine

private val OkGreen = Color(0xFF43A047)
private val WarnOrange = Color(0xFFFF8A00)

/** 启动检测中的过渡页。 */
@Composable
fun SplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(16.dp))
            Txt(
                text = "正在检测权限…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 未获得高级权限时的拦截页。
 *
 * 提供三个出口：重试授权、以普通模式进入（功能受限）、退出。
 */
@Composable
fun RootBlockScreen(
    onRetry: () -> Unit,
    onUseNormal: () -> Unit,
    onExit: () -> Unit,
    requesting: Boolean = false,
    onRequestShizuku: () -> Unit = {},
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Txt(
                    text = "汐",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(Modifier.height(16.dp))
            Txt(
                text = "还没有采集权限",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Txt(
                text = "洛水流汐需要 Root 或 Shizuku 才能读取完整的性能与温度数据。\n没有授权也可以先用普通模式体验。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(18.dp))

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Txt(text = "检测结果", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    StatusRow(
                        "Root",
                        if (Engine.rootAvailable) "已授权" else "不可用",
                        Engine.rootAvailable,
                    )
                    Spacer(Modifier.height(6.dp))
                    StatusRow(
                        "Shizuku",
                        when {
                            Engine.shizukuGranted -> "已授权"
                            Engine.shizukuInstalled -> "已安装，未授权"
                            else -> "未安装"
                        },
                        Engine.shizukuGranted,
                    )
                    Spacer(Modifier.height(6.dp))
                    StatusRow("普通模式", "无需授权，仅部分数据", true)
                }
            }

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth(),
                enabled = !requesting,
            ) {
                if (requesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.size(8.dp))
                }
                Txt(if (requesting) "检测中…" else "重试授权")
            }
            if (Engine.shizukuInstalled && !Engine.shizukuGranted) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onRequestShizuku, modifier = Modifier.fillMaxWidth()) {
                    Txt("Shizuku 授权")
                }
                Spacer(Modifier.height(6.dp))
                Txt(
                    text = "在 Shizuku 的弹窗里点「允许」后，这里会自动变成已授权。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onUseNormal, modifier = Modifier.fillMaxWidth()) {
                Txt("使用普通模式")
            }
            TextButton(onClick = onExit) { Txt("退出") }

            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
            Spacer(Modifier.height(14.dp))
            DisclaimerBlock()
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String, ok: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Txt(text = label, style = MaterialTheme.typography.bodyMedium)
        Txt(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = if (ok) OkGreen else WarnOrange,
        )
    }
}
