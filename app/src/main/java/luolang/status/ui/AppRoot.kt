package luolang.status.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import luolang.status.R
import luolang.status.AppInfo
import luolang.status.data.AppSettings
import luolang.status.data.UiStyle
import luolang.status.monitor.Engine
import luolang.status.monitor.Mode
import luolang.status.monitor.Monitor
import luolang.status.ui.components.PillButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private enum class Route { Main, Settings, Thermal }

/** 设置页里需要跳回 Activity 的动作。 */
data class AppActions(
    val showAbout: () -> Unit,
    val retryMode: () -> Unit,
    val useNormalMode: () -> Unit,
    val requestShizuku: () -> Unit,
    val requestOverlay: () -> Unit,
    val requestNotifications: () -> Unit,
    val pickBackground: () -> Unit,
    val exit: () -> Unit,
)

@Composable
fun AppRoot(
    state: Monitor.State,
    settings: AppSettings,
    actions: AppActions,
) {
    var route by rememberSaveable { mutableStateOf(Route.Main.name) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showAbout by remember { mutableStateOf(false) }
    val current = Route.valueOf(route)

    BackHandler(enabled = current != Route.Main) { route = Route.Main.name }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            AppTopBar(
                route = current,
                onBack = { route = Route.Main.name },
                onSettings = { route = Route.Settings.name },
                onAbout = { showAbout = true },
            )
        },
        bottomBar = {
            if (current == Route.Main) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    NavigationBarItem(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_dashboard),
                                contentDescription = "概览",
                            )
                        },
                        label = { Txt("概览") },
                        colors = navColors(),
                    )
                    NavigationBarItem(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_thermo),
                                contentDescription = "工具",
                            )
                        },
                        label = { Txt("工具") },
                        colors = navColors(),
                    )
                }
            }
        },
    ) { padding ->
        AnimatedContent(
            targetState = current,
            transitionSpec = {
                if (targetState == Route.Main) {
                    (slideInHorizontally(tween(260)) { -it / 6 } + fadeIn(tween(200)))
                        .togetherWith(slideOutHorizontally(tween(260)) { it / 6 } + fadeOut(tween(160)))
                } else {
                    (slideInHorizontally(tween(260)) { it / 6 } + fadeIn(tween(200)))
                        .togetherWith(slideOutHorizontally(tween(260)) { -it / 6 } + fadeOut(tween(160)))
                }
            },
            label = "route",
        ) { target ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                when (target) {
                    Route.Main -> if (tab == 0) {
                        DashboardScreen(
                            state = state,
                            settings = settings,
                            onOpenSettings = { route = Route.Settings.name },
                        )
                    } else {
                        ToolsScreen(
                            state = state,
                            onOpenThermal = { route = Route.Thermal.name },
                        )
                    }

                    Route.Settings -> SettingsScreen(
                        state = state,
                        settings = settings,
                        actions = actions,
                        onAbout = { showAbout = true },
                    )

                    Route.Thermal -> ThermalConfigScreen()
                }
            }
        }
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
}

@Composable
private fun navColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.primary,
    selectedTextColor = MaterialTheme.colorScheme.primary,
    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun AppTopBar(
    route: Route,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
) {
    val title = when (route) {
        Route.Main -> "洛水流汐"
        Route.Settings -> "设置"
        Route.Thermal -> "温控参数"
    }
    val subtitle = when (route) {
        Route.Main -> "v" + AppInfo.VERSION
        Route.Settings -> "首页 › 设置 · 采样、显示、个性化与权限"
        Route.Thermal -> "工具 › 温控参数 · 只读读取系统温控配置"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = appStyle().topBarHeight)
            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (route != Route.Main) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_back),
                    contentDescription = "返回",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            val style = appStyle()
            Txt(
                text = title,
                style = if (style.style == UiStyle.MATERIAL3) {
                    MaterialTheme.typography.titleLarge.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Normal,
                    )
                } else {
                    MaterialTheme.typography.titleLarge
                },
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Txt(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        if (route == Route.Main) {
            ModePill()
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onAbout) {
                Icon(
                    painter = painterResource(R.drawable.ic_info),
                    contentDescription = "关于",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onSettings) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = "设置",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

@Composable
private fun ModePill() {
    val mode = Engine.mode
    val color = when (mode) {
        Mode.ROOT -> Color(0xFF43A047)
        Mode.SHIZUKU -> MaterialTheme.colorScheme.primary
        Mode.NORMAL -> Color(0xFFFF8A00)
    }
    val text = when (mode) {
        Mode.ROOT -> "Root"
        Mode.SHIZUKU -> "Shizuku"
        Mode.NORMAL -> "普通"
    }
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Txt(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(start = 5.dp),
        )
    }
}

/** 供设置页跳转时显示模式说明。 */
@Composable
fun modeDescription(): String = when (Engine.mode) {
    Mode.ROOT -> "Root：可读取全部 /proc、debugfs 与 sysfs 数据"
    Mode.SHIZUKU -> "Shizuku：shell 身份，可读大部分 /proc 与 sysfs、dumpsys"
    Mode.NORMAL -> "普通：仅应用自身可见数据，无需任何授权"
}
