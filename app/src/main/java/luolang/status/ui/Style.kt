package luolang.status.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import luolang.status.data.UiStyle

/**
 * 界面风格参数。
 *
 * MIUIX：大圆角 + 纯色卡片（当前默认）
 * MD3：标准圆角 + 色调卡片，更贴近 Material You
 */
data class AppStyle(
    val style: UiStyle,
    val cardCorner: Dp,
    val tileCorner: Dp,
    val chipCorner: Dp,
    val dialogCorner: Dp,
    val cardTonal: Boolean,
    /** 顶栏高度：MIUIX 紧凑，MD3 Small TopAppBar 为 64dp。 */
    val topBarHeight: Dp,
)

val MiuixStyle = AppStyle(
    style = UiStyle.MIUIX,
    cardCorner = 26.dp,
    tileCorner = 22.dp,
    chipCorner = 50.dp,
    dialogCorner = 28.dp,
    cardTonal = false,
    topBarHeight = 56.dp,
)

val Material3Style = AppStyle(
    style = UiStyle.MATERIAL3,
    // M3 容器圆角：medium 12dp，大容器 16dp
    cardCorner = 16.dp,
    tileCorner = 12.dp,
    chipCorner = 8.dp,
    dialogCorner = 28.dp,
    // MD3 Filled Card = surfaceContainerHighest，无阴影
    cardTonal = true,
    topBarHeight = 64.dp,
)

val LocalAppStyle = staticCompositionLocalOf { MiuixStyle }

@Composable
fun appStyle(): AppStyle = LocalAppStyle.current

@Composable
fun appCardShape() = RoundedCornerShape(LocalAppStyle.current.cardCorner)

@Composable
fun appTileShape() = RoundedCornerShape(LocalAppStyle.current.tileCorner)

/** 胶囊 / Chip：MIUIX 全圆角，MD3 8dp。 */
@Composable
fun appChipShape() = if (LocalAppStyle.current.style == UiStyle.MIUIX) {
    CircleShape
} else {
    RoundedCornerShape(LocalAppStyle.current.chipCorner)
}

@Composable
fun appDialogShape() = RoundedCornerShape(LocalAppStyle.current.dialogCorner)

/** 卡片底色：MIUIX 用低层表面（近白），MD3 用更高一层的色调表面。 */
@Composable
fun appCardColor(): Color =
    if (LocalAppStyle.current.cardTonal) {
        // MD3 Filled Card 规范色
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

/** 次级卡片 / 内嵌面板的底色。 */
@Composable
fun appPanelColor(): Color =
    if (LocalAppStyle.current.cardTonal) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
