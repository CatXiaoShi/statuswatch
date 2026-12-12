package luolang.status.ui

import android.widget.Toast
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import luolang.status.BuildConfig
import luolang.status.data.AppLanguage
import luolang.status.data.AppSettings
import luolang.status.data.BlurLevel
import luolang.status.data.DarkModeSetting
import luolang.status.data.DisplayMode
import luolang.status.data.OverlayItem
import luolang.status.data.PermissionMode
import luolang.status.data.SettingsStore
import luolang.status.data.ThemeMode
import luolang.status.data.NpuMetric
import luolang.status.data.UiStyle
import luolang.status.monitor.Engine
import luolang.status.monitor.Probes
import luolang.status.monitor.RootShell
import luolang.status.monitor.Mode
import luolang.status.monitor.Monitor
import luolang.status.monitor.ShizukuShell
import luolang.status.ui.components.Badge
import luolang.status.ui.components.ChipGroup
import luolang.status.ui.components.GlassCard
import luolang.status.ui.components.InfoRow
import luolang.status.ui.components.SectionTitle
import luolang.status.ui.components.SettingRow
import luolang.status.ui.components.SwitchRow
import luolang.status.ui.components.ValueSlider
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val OkGreen = Color(0xFF43A047)
private val WarnOrange = Color(0xFFFF8A00)

/**
 * 设置页：采样、显示、权限、悬浮窗、个性化、功耗校准、关于。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: Monitor.State,
    settings: AppSettings,
    actions: AppActions,
    onAbout: () -> Unit,
) {
    val context = LocalContext.current
    val overlayGranted = Settings.canDrawOverlays(context)
    var probeResult by remember { mutableStateOf<String?>(null) }
    var probing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val settingsStore = SettingsStore

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 0.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // ---- 采样与显示 ----
        item { SectionTitle("采样与显示") }
        item {
            GlassCard {
                Txt("采样间隔", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                ChipGroup(
                    options = SAMPLE_INTERVALS,
                    selected = settings.intervalMs,
                    label = { formatInterval(it) },
                    onSelect = { ms -> settingsStore.update { it.copy(intervalMs = ms) } },
                )
                Spacer(Modifier.height(10.dp))
                InfoRow("本轮采集耗时", "${state.lastCostMs} ms")
                Txt(
                    text = "间隔越短曲线越细腻，但耗电与 CPU 占用也会上升；0.1s 建议只在排查问题时使用。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )

                Spacer(Modifier.height(14.dp))
                Txt("显示方式", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                ChipGroup(
                    options = DisplayMode.entries,
                    selected = settings.displayMode,
                    label = { it.label },
                    onSelect = { mode -> settingsStore.update { it.copy(displayMode = mode) } },
                )

                Spacer(Modifier.height(14.dp))
                Txt("深色模式", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                ChipGroup(
                    options = DarkModeSetting.entries,
                    selected = settings.darkMode,
                    label = { it.label },
                    onSelect = { mode -> settingsStore.update { it.copy(darkMode = mode) } },
                )

                Spacer(Modifier.height(14.dp))
                Txt("语言 / Language", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                ChipGroup(
                    options = AppLanguage.entries,
                    selected = settings.language,
                    label = { it.label },
                    onSelect = { lang -> settingsStore.update { it.copy(language = lang) } },
                )

                Spacer(Modifier.height(14.dp))
                Txt("界面风格", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                ChipGroup(
                    options = UiStyle.entries,
                    selected = settings.uiStyle,
                    label = { style -> if (style == UiStyle.MATERIAL3) "MD3" else "MIUIX" },
                    onSelect = { style -> settingsStore.update { it.copy(uiStyle = style) } },
                )
                Txt(
                    text = "MIUIX：大圆角 + 纯色卡片；MD3：标准圆角 + 色调卡片（跟随取色）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        // ---- 权限与模式 ----
        item { SectionTitle("权限与采集模式") }
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Txt("当前模式", style = MaterialTheme.typography.bodyLarge)
                        Txt(
                            text = modeDescription(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Badge(
                        text = Engine.modeTitle(),
                        color = when (Engine.mode) {
                            Mode.ROOT -> OkGreen
                            Mode.SHIZUKU -> MaterialTheme.colorScheme.primary
                            Mode.NORMAL -> WarnOrange
                        },
                    )
                }

                Spacer(Modifier.height(12.dp))
                SwitchRow(
                    title = "启用 Shizuku 支持",
                    subtitle = "开启后才会向 Shizuku 请求授权；关闭时不会出现在 Shizuku 的授权列表里",
                    checked = settings.shizukuEnabled,
                    onCheckedChange = { on ->
                        settingsStore.update {
                            it.copy(
                                shizukuEnabled = on,
                                permissionMode = if (!on && it.permissionMode == PermissionMode.SHIZUKU) {
                                    PermissionMode.AUTO
                                } else {
                                    it.permissionMode
                                },
                            )
                        }
                        actions.retryMode()
                    },
                )

                Spacer(Modifier.height(8.dp))
                Txt("采集模式", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                ChipGroup(
                    options = PermissionMode.entries,
                    selected = settings.permissionMode,
                    label = { it.label },
                    onSelect = { mode -> settingsStore.update { it.copy(permissionMode = mode) } },
                )

                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(onClick = actions.retryMode) {
                        Txt(if (Engine.detecting) "检测中…" else "重新检测")
                    }
                    if (Engine.shizukuInstalled && !Engine.shizukuGranted) {
                        OutlinedButton(onClick = actions.requestShizuku) {
                            Txt("Shizuku 授权")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            probing = true
                            scope.launch {
                                probeResult = withContext(Dispatchers.IO) {
                                    Engine.exec(Probes.SCRIPT, timeoutMs = 6000L)?.ifBlank { "无输出" }
                                        ?: "执行失败（无输出）"
                                }
                                probing = false
                            }
                        },
                    ) { Txt(if (probing) "自检中…" else "采样自检") }
                    if (Engine.mode == Mode.NORMAL && settings.permissionMode != PermissionMode.NORMAL) {
                        OutlinedButton(onClick = actions.useNormalMode) { Txt("使用普通模式") }
                    }
                }

                if (settings.shizukuEnabled) {
                    Spacer(Modifier.height(8.dp))
                    Txt(
                        text = when {
                            !Engine.shizukuInstalled -> "未检测到 Shizuku（未安装或应用列表不可见）"
                            !ShizukuShell.available() -> "Shizuku 服务未运行：请先打开 Shizuku 并启动服务"
                            Engine.shizukuGranted -> "Shizuku 已授权 · 服务版本 ${ShizukuShell.version()}"
                            else -> "Shizuku 服务在线（v${ShizukuShell.version()}），尚未授权"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = {
                            val info = ShizukuShell.diagnose(context)
                            runCatching {
                                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                        as android.content.ClipboardManager
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("Shizuku", info))
                            }
                            Toast.makeText(context, "Shizuku 诊断已复制：$info", Toast.LENGTH_LONG).show()
                        },
                    ) { Txt("复制 Shizuku 诊断") }
                }

                Spacer(Modifier.height(12.dp))
                Txt("自定义 su 命令", style = MaterialTheme.typography.bodyLarge)
                Txt(
                    text = "默认 su；可以填 /system/xbin/su、ksu 等路径（可带参数）。改完会自动重建常驻 shell。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                var suDraft by remember { mutableStateOf(settings.suPath) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = suDraft,
                        onValueChange = { value ->
                            suDraft = value
                            settingsStore.update { it.copy(suPath = value.ifBlank { "su" }) }
                            RootShell.restart()
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = {
                            probing = true
                            scope.launch {
                                RootShell.restart()
                                probeResult = withContext(Dispatchers.IO) {
                                    val out = Engine.exec("id; echo PATH=" + System.getenv("PATH"), 6000) ?: "无输出"
                                    "当前 su: " + settingsStore.state.suPath + "\n\n" + out
                                }
                                probing = false
                            }
                        },
                    ) { Txt("测试") }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
                Spacer(Modifier.height(6.dp))
                Txt(
                    text = "各模式能拿到的数据",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                CapabilityRow("CPU 占用 / 频率", state.snapshot?.cpuAvailable == true)
                CapabilityRow("内存 / 交换 / ZRAM", state.snapshot?.mem?.totalKb?.let { it > 0 } == true)
                CapabilityRow("温度热区", state.snapshot?.thermalZones?.isNotEmpty() == true)
                CapabilityRow("GPU 占用 / 频率", state.snapshot?.gpu?.available == true)
                CapabilityRow("NPU 利用率", state.snapshot?.npu?.available == true)
                CapabilityRow(
                    "存储型号 / UFS 健康",
                    state.snapshot?.disk?.life?.let { it >= 0 } == true ||
                        state.device?.diskModel?.isNotBlank() == true,
                )
                CapabilityRow(
                    "温控服务 (ThermalService)",
                    Engine.mode != Mode.NORMAL,
                )
                Txt(
                    text = "以上为实际读到的能力；换模式后需重新采样一次才会刷新。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        // ---- 悬浮窗 ----
        item { SectionTitle("悬浮窗") }
        item {
            GlassCard {
                SwitchRow(
                    title = "桌面悬浮窗",
                    subtitle = "在其他应用上层显示实时指标",
                    checked = settings.overlayEnabled,
                    onCheckedChange = { on ->
                        settingsStore.update { it.copy(overlayEnabled = on) }
                        if (on && !Settings.canDrawOverlays(context)) actions.requestOverlay()
                    },
                )
                InfoRow(
                    "悬浮窗权限",
                    if (overlayGranted) "已授予" else "未授予",
                )
                if (!overlayGranted) {
                    TextButton(onClick = actions.requestOverlay) { Txt("去授予悬浮窗权限") }
                }

                Spacer(Modifier.height(8.dp))
                Txt("显示内容", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OverlayItem.entries.forEach { item ->
                        val selected = item.key in settings.overlayItems
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                                .clickable {
                                    val next = if (selected) settings.overlayItems - item.key
                                    else settings.overlayItems + item.key
                                    settingsStore.update { it.copy(overlayItems = next) }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Txt(
                                text = item.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                ValueSlider(
                    title = "悬浮窗不透明度",
                    value = settings.overlayAlpha,
                    valueText = String.format(Locale.US, "%.0f%%", settings.overlayAlpha * 100),
                    range = 0.3f..1f,
                    onValueChange = { v -> settingsStore.update { it.copy(overlayAlpha = v) } },
                )
                Txt(
                    text = "拖动可移动位置，点击回到应用，长按立即隐藏。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // ---- 个性化 ----
        item { SectionTitle("个性化") }
        item {
            GlassCard {
                SettingRow(
                    title = "背景图片",
                    subtitle = if (settings.backgroundPath != null) "已应用自定义底图" else "使用纯色背景",
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = actions.pickBackground) {
                        Txt(if (settings.backgroundPath != null) "更换图片" else "选择图片")
                    }
                    if (settings.backgroundPath != null) {
                        TextButton(onClick = {
                            settingsStore.update { it.copy(backgroundPath = null) }
                        }) { Txt("移除") }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Txt("背景模糊", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                ChipGroup(
                    options = BlurLevel.entries,
                    selected = settings.blurLevel,
                    label = { it.label },
                    onSelect = { level -> settingsStore.update { it.copy(blurLevel = level) } },
                )

                Spacer(Modifier.height(10.dp))
                ValueSlider(
                    title = "背景暗化",
                    value = settings.backgroundDim,
                    valueText = String.format(Locale.US, "%.0f%%", settings.backgroundDim * 100),
                    range = 0f..0.9f,
                    onValueChange = { v -> settingsStore.update { it.copy(backgroundDim = v) } },
                )

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
                Spacer(Modifier.height(12.dp))

                Txt("取色方式", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                ChipGroup(
                    options = ThemeMode.entries,
                    selected = settings.themeMode,
                    label = { mode -> if (mode == ThemeMode.MONET) "莫奈取色" else "自定义颜色" },
                    onSelect = { mode -> settingsStore.update { it.copy(themeMode = mode) } },
                )
                if (settings.themeMode == ThemeMode.MONET && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    Txt(
                        text = "当前系统版本低于 Android 12，莫奈取色不可用，将使用默认配色。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                if (settings.themeMode == ThemeMode.CUSTOM) {
                    Spacer(Modifier.height(10.dp))
                    SeedColorPicker(
                        seed = settings.seedColor,
                        onSeedChange = { c -> settingsStore.update { it.copy(seedColor = c) } },
                    )
                }
            }
        }

        // ---- 功耗校准 ----
        item { SectionTitle("功耗校准") }
        item {
            GlassCard {
                Txt("单位", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                ChipGroup(
                    options = listOf("auto", "ua", "ma"),
                    selected = settings.powerUnit,
                    label = { when (it) { "ua" -> "µA" ; "ma" -> "mA" ; else -> "自动" } },
                    onSelect = { unit -> settingsStore.update { it.copy(powerUnit = unit) } },
                )
                Spacer(Modifier.height(8.dp))
                SwitchRow(
                    title = "反转充放电方向",
                    subtitle = "显示与实际相反时打开",
                    checked = settings.powerInvert,
                    onCheckedChange = { v -> settingsStore.update { it.copy(powerInvert = v) } },
                )
                ValueSlider(
                    title = "倍率",
                    value = settings.powerScale,
                    valueText = String.format(Locale.US, "%.2fx", settings.powerScale),
                    range = 0.1f..5f,
                    onValueChange = { v -> settingsStore.update { it.copy(powerScale = v) } },
                )
            }
        }

        // ---- 其他 ----
        item { SectionTitle("其他") }
        item {
            GlassCard {
                SettingRow(
                    title = "通知权限",
                    subtitle = "后台采样需要一个低优先级常驻通知",
                    onClick = actions.requestNotifications,
                )
                SettingRow(title = "关于", subtitle = "版本 ${BuildConfig.VERSION_NAME}", onClick = onAbout)
                SettingRow(title = "退出应用", onClick = actions.exit)
            }
        }

        item {
            GlassCard {
                DisclaimerBlock()
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }

    probeResult?.let { result ->
        AlertDialog(
            onDismissRequest = { probeResult = null },
            containerColor = (LocalOpaqueScheme.current ?: MaterialTheme.colorScheme).surfaceContainerLow,
            title = { Txt("采样自检（${Engine.mode.label} 模式）") },
            text = {
                Txt(
                    text = result,
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = { probeResult = null }) { Txt("关闭") }
            },
        )
    }
}

@Composable
private fun CapabilityRow(label: String, ok: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (ok) OkGreen else Color(0xFFB0B0B8)),
        )
        Txt(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(start = 8.dp),
        )
        Txt(
            text = if (ok) "可用" else "不可用",
            style = MaterialTheme.typography.labelMedium,
            color = if (ok) OkGreen else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 自定义取色：预设色板 + 色相 / 饱和度滑条。
 */
@Composable
private fun SeedColorPicker(seed: Int, onSeedChange: (Int) -> Unit) {
    var hue by remember(seed) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(seed, hsv)
        mutableFloatStateOf(hsv[0])
    }
    var sat by remember(seed) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(seed, hsv)
        mutableFloatStateOf(hsv[1])
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SEED_PRESETS.forEach { (name, color) ->
            val selected = seed == color
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(color))
                    .then(
                        if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                        else Modifier.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                    )
                    .clickable { onSeedChange(color) },
            )
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color(seed)),
        )
        Txt(
            text = String.format(Locale.US, "#%06X", seed and 0xFFFFFF),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
    ValueSlider(
        title = "色相",
        value = hue,
        valueText = "${hue.toInt()}°",
        range = 0f..360f,
        onValueChange = { v ->
            hue = v
            onSeedChange(hsvToArgb(hue, sat, 0.85f))
        },
    )
    ValueSlider(
        title = "饱和度",
        value = sat,
        valueText = String.format(Locale.US, "%.0f%%", sat * 100),
        range = 0f..1f,
        onValueChange = { v ->
            sat = v
            onSeedChange(hsvToArgb(hue, sat, 0.85f))
        },
    )
}

private fun hsvToArgb(h: Float, s: Float, v: Float): Int =
    android.graphics.Color.HSVToColor(255, floatArrayOf(h, s, v))
