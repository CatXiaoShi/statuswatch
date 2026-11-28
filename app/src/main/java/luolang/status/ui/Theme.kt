package luolang.status.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import luolang.status.data.AppSettings
import luolang.status.data.DarkModeSetting
import luolang.status.data.ThemeMode
import luolang.status.data.UiStyle

/**
 * MIUIX / HyperOS 风格主题：
 *  - 中性灰底 + 纯白 / 近黑卡片
 *  - MIUI 蓝 (#3482FF) 作为默认强调色
 *  - 支持莫奈取色与自定义种子色
 */
private val MiuixBlue = Color(0xFF3482FF)
private val MiuixBlueDark = Color(0xFF5B9BFF)

val MiuixLight = lightColorScheme(
    primary = MiuixBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEAFF),
    onPrimaryContainer = Color(0xFF0A2A57),
    secondary = Color(0xFF5B8DEF),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4EEFF),
    onSecondaryContainer = Color(0xFF12345F),
    tertiary = Color(0xFFFF8A00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEBD6),
    onTertiaryContainer = Color(0xFF5A3200),
    background = Color(0xFFF2F3F5),
    onBackground = Color(0xFF161616),
    surface = Color(0xFFF2F3F5),
    onSurface = Color(0xFF161616),
    surfaceVariant = Color(0xFFE6E8EB),
    onSurfaceVariant = Color(0xFF7A7A80),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF7F8FA),
    surfaceContainerHigh = Color(0xFFEDEEF1),
    surfaceContainerHighest = Color(0xFFE3E5E9),
    outline = Color(0xFFD5D7DC),
    error = Color(0xFFFF3B30),
    onError = Color.White,
    errorContainer = Color(0xFFFFE0DE),
    onErrorContainer = Color(0xFF6B0F0A),
)

val MiuixDark = darkColorScheme(
    primary = MiuixBlueDark,
    onPrimary = Color(0xFF00214D),
    primaryContainer = Color(0xFF1B3A66),
    onPrimaryContainer = Color(0xFFD8E6FF),
    secondary = Color(0xFF8FB7FF),
    onSecondary = Color(0xFF001B3D),
    secondaryContainer = Color(0xFF203A5E),
    onSecondaryContainer = Color(0xFFD8E4FF),
    tertiary = Color(0xFFFFB454),
    onTertiary = Color(0xFF472A00),
    tertiaryContainer = Color(0xFF5A3A10),
    onTertiaryContainer = Color(0xFFFFDDAD),
    background = Color(0xFF000000),
    onBackground = Color(0xFFE9E9EC),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFE9E9EC),
    surfaceVariant = Color(0xFF1E1E22),
    onSurfaceVariant = Color(0xFF98989F),
    surfaceContainerLowest = Color(0xFF0A0A0A),
    surfaceContainerLow = Color(0xFF1A1A1C),
    surfaceContainer = Color(0xFF1F1F22),
    surfaceContainerHigh = Color(0xFF26262A),
    surfaceContainerHighest = Color(0xFF2E2E33),
    outline = Color(0xFF3A3A40),
    error = Color(0xFFFF6B63),
    onError = Color(0xFF3A0000),
    errorContainer = Color(0xFF4A1414),
    onErrorContainer = Color(0xFFFFD9D6),
)

/** 预设色板：自定义取色时的快捷选项。 */
val SEED_PRESETS = listOf(
    "小米蓝" to 0xFF3482FF.toInt(),
    "青竹" to 0xFF00A87E.toInt(),
    "暖橙" to 0xFFFF8A00.toInt(),
    "曜石紫" to 0xFF8A5CF6.toInt(),
    "樱粉" to 0xFFF05D8C.toInt(),
    "湖绿" to 0xFF2AA6B8.toInt(),
    "沙金" to 0xFFC9A227.toInt(),
    "石墨" to 0xFF6B7280.toInt(),
)

/**
 * 二级页面（设置、温控参数、弹窗、底部详情）使用的不透明配色：
 * 有背景图时不透出底图，避免正文看不清。
 */
val LocalOpaqueScheme = staticCompositionLocalOf<ColorScheme?> { null }

@Composable
fun WatchTheme(
    settings: AppSettings = AppSettings(),
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.darkMode) {
        DarkModeSetting.DARK -> true
        DarkModeSetting.LIGHT -> false
        DarkModeSetting.SYSTEM -> systemDark
    }
    val context = LocalContext.current
    val scheme = remember(settings.themeMode, settings.seedColor, dark, settings.backgroundPath) {
        val base = when {
            settings.themeMode == ThemeMode.MONET && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                runCatching {
                    if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                }.getOrNull()

            settings.themeMode == ThemeMode.CUSTOM ->
                schemeFromSeed(Color(settings.seedColor), dark)

            else -> null
        } ?: if (dark) MiuixDark else MiuixLight

        if (settings.backgroundPath != null) base.glassify(dark) else base
    }
    val opaque = remember(settings.themeMode, settings.seedColor, dark) {
        when {
            settings.themeMode == ThemeMode.MONET && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                runCatching {
                    if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                }.getOrNull()

            settings.themeMode == ThemeMode.CUSTOM ->
                schemeFromSeed(Color(settings.seedColor), dark)

            else -> null
        } ?: if (dark) MiuixDark else MiuixLight
    }

    CompositionLocalProvider(
        LocalOpaqueScheme provides opaque,
        LocalAppStyle provides if (settings.uiStyle == UiStyle.MATERIAL3) Material3Style else MiuixStyle,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            content = content,
        )
    }
}

/** 二级页面容器：不透明的主题色背景，不使用玻璃质感。 */
@Composable
fun OpaquePage(content: @Composable () -> Unit) {
    val scheme = LocalOpaqueScheme.current ?: MaterialTheme.colorScheme
    MaterialTheme(colorScheme = scheme) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background),
        ) {
            content()
        }
    }
}

/** 有背景图时把卡片改成半透明，露出底图。 */
fun ColorScheme.glassify(dark: Boolean): ColorScheme = copy(
    surfaceContainerLowest = surfaceContainerLowest.copy(alpha = 0.72f),
    surfaceContainerLow = surfaceContainerLow.copy(alpha = 0.72f),
    surfaceContainer = surfaceContainer.copy(alpha = 0.66f),
    surfaceContainerHigh = surfaceContainerHigh.copy(alpha = 0.78f),
    surfaceContainerHighest = surfaceContainerHighest.copy(alpha = 0.84f),
    surfaceVariant = surfaceVariant.copy(alpha = 0.6f),
    surface = Color.Transparent,
    background = Color.Transparent,
)

/**
 * 由单一颜色生成完整配色（近似 Material You 的色调关系，不做复杂的色彩量化）。
 */
fun schemeFromSeed(seed: Color, dark: Boolean): ColorScheme {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(seed.toArgb(), hsv)
    val h = hsv[0]
    val s = hsv[1].coerceIn(0.2f, 1f)

    fun tone(hue: Float, sat: Float, value: Float, alpha: Float = 1f): Color {
        val argb = android.graphics.Color.HSVToColor(
            (alpha * 255).toInt().coerceIn(0, 255),
            floatArrayOf(((hue % 360f) + 360f) % 360f, sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f)),
        )
        return Color(argb)
    }

    val primary = if (dark) tone(h, s * 0.8f, 0.95f) else tone(h, s, 0.72f)
    val onPrimary = if (dark) tone(h, s * 0.9f, 0.14f) else Color.White
    val primaryContainer = if (dark) tone(h, s * 0.55f, 0.26f) else tone(h, s * 0.22f, 0.93f)
    val onPrimaryContainer = if (dark) tone(h, s * 0.3f, 0.92f) else tone(h, s * 0.7f, 0.24f)

    val secondaryHue = h + 12f
    val secondary = if (dark) tone(secondaryHue, s * 0.5f, 0.86f) else tone(secondaryHue, s * 0.55f, 0.6f)
    val secondaryContainer = if (dark) tone(secondaryHue, s * 0.4f, 0.24f) else tone(secondaryHue, s * 0.18f, 0.92f)
    val tertiaryHue = h + 42f
    val tertiary = if (dark) tone(tertiaryHue, s * 0.7f, 0.85f) else tone(tertiaryHue, s * 0.8f, 0.62f)

    val surfaceTint = if (dark) tone(h, 0.05f, 0.05f) else tone(h, 0.03f, 0.965f)
    val surfaceLow = if (dark) tone(h, 0.05f, 0.09f) else Color.White
    val surfaceMid = if (dark) tone(h, 0.045f, 0.12f) else tone(h, 0.02f, 0.975f)
    val surfaceHigh = if (dark) tone(h, 0.04f, 0.16f) else tone(h, 0.025f, 0.94f)
    val surfaceHighest = if (dark) tone(h, 0.035f, 0.2f) else tone(h, 0.03f, 0.9f)
    val onSurface = if (dark) tone(h, 0.02f, 0.92f) else tone(h, 0.12f, 0.12f)
    val onSurfaceVariant = if (dark) tone(h, 0.05f, 0.62f) else tone(h, 0.05f, 0.47f)
    val outline = if (dark) tone(h, 0.04f, 0.26f) else tone(h, 0.04f, 0.82f)

    return if (dark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = tone(secondaryHue, 0.6f, 0.12f),
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = tone(secondaryHue, 0.3f, 0.9f),
            tertiary = tertiary,
            onTertiary = tone(tertiaryHue, 0.8f, 0.15f),
            tertiaryContainer = tone(tertiaryHue, 0.5f, 0.26f),
            onTertiaryContainer = tone(tertiaryHue, 0.4f, 0.92f),
            background = Color(0xFF000000),
            onBackground = onSurface,
            surface = Color(0xFF000000),
            onSurface = onSurface,
            surfaceVariant = surfaceHighest,
            onSurfaceVariant = onSurfaceVariant,
            surfaceContainerLowest = Color(0xFF0A0A0A),
            surfaceContainerLow = surfaceLow,
            surfaceContainer = surfaceMid,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHighest,
            outline = outline,
            error = Color(0xFFFF6B63),
            onError = Color(0xFF3A0000),
            errorContainer = Color(0xFF4A1414),
            onErrorContainer = Color(0xFFFFD9D6),
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = tone(secondaryHue, 0.7f, 0.22f),
            tertiary = tertiary,
            onTertiary = Color.White,
            tertiaryContainer = tone(tertiaryHue, 0.4f, 0.94f),
            onTertiaryContainer = tone(tertiaryHue, 0.6f, 0.24f),
            background = surfaceTint,
            onBackground = onSurface,
            surface = surfaceTint,
            onSurface = onSurface,
            surfaceVariant = surfaceHigh,
            onSurfaceVariant = onSurfaceVariant,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = surfaceLow,
            surfaceContainer = surfaceMid,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = surfaceHighest,
            outline = outline,
            error = Color(0xFFFF3B30),
            onError = Color.White,
            errorContainer = Color(0xFFFFE0DE),
            onErrorContainer = Color(0xFF6B0F0A),
        )
    }
}
