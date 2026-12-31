package com.wyutools.app.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import io.github.neoruaa.glasmio.core.IosTypography

/**
 * Semantic roles the screens paint with. Values are bridged from the active
 * appearance in [com.wyutools.app.WyuTheme]; when Monet returns these map from
 * the wallpaper seed instead of the legacy palette.
 */
@Immutable
data class WyuColorScheme(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
    val onSurfaceVariantSummary: Color,
    val onSurfaceVariantActions: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val outline: Color,
    val dividerLine: Color,
    val windowDimming: Color,
) {
    companion object {
        val current: WyuColorScheme
            @Composable @ReadOnlyComposable
            get() = LocalWyuColorScheme.current
    }
}

val LocalWyuColorScheme = staticCompositionLocalOf {
    WyuColorScheme(
        primary = Color(0xFF0088FF),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD6E8FF),
        onPrimaryContainer = Color(0xFF004B87),
        secondaryContainer = Color(0xFFE8E8ED),
        onSecondaryContainer = Color(0xFF1C1C1E),
        tertiaryContainer = Color(0xFFE8E8ED),
        onTertiaryContainer = Color(0xFF1C1C1E),
        error = Color(0xFFFF383C),
        onError = Color.White,
        errorContainer = Color(0xFFFFE0DE),
        onErrorContainer = Color(0xFF8A1A17),
        background = Color(0xFFF2F2F6),
        onBackground = Color.Black,
        surface = Color.White,
        onSurface = Color.Black,
        surfaceVariant = Color(0xFFE9E9EE),
        onSurfaceVariantSummary = Color.Black.copy(alpha = 0.58f),
        onSurfaceVariantActions = Color.Black.copy(alpha = 0.72f),
        surfaceContainer = Color(0xFFF8F8FA),
        surfaceContainerHigh = Color(0xFFEDEDF2),
        outline = Color(0xFFD1D1D6),
        dividerLine = Color(0xFFE6E6E6),
        windowDimming = Color.Black.copy(alpha = 0.4f),
    )
}

/**
 * 深色主题下文字常直接落在亮色壁纸上（自定义壁纸、分区标题、说明文字），
 * 浅色字没有底衬会糊掉。给整套排版加一层很轻的暗影，玻璃卡片上也不显脏，
 * 落在壁纸上时轮廓清楚得多。
 */
private val WyuDarkTextShadow = Shadow(
    color = Color.Black.copy(alpha = 0.5f),
    offset = Offset(0f, 1.4f),
    blurRadius = 4f,
)

/** 透明玻璃按钮文字复用深色主题的文字阴影，浅色玻璃上也能保持轮廓清楚。 */
internal val WyuGlassButtonTextShadow: Shadow = WyuDarkTextShadow

/** 透明玻璃按钮作用域：浅色模式下也通过文字阴影提高可读性。 */
internal val LocalWyuGlassButton = staticCompositionLocalOf { false }

@Composable
@ReadOnlyComposable
private fun wyuTypeStyle(style: TextStyle): TextStyle =
    when {
        LocalWyuDarkTheme.current -> style.copy(shadow = WyuDarkTextShadow)
        LocalWyuGlassButton.current -> style.copy(shadow = WyuGlassButtonTextShadow)
        else -> style
    }

object WyuType {
    val headline1: TextStyle @Composable @ReadOnlyComposable get() = wyuTypeStyle(IosTypography.title1)
    val headline2: TextStyle @Composable @ReadOnlyComposable get() = wyuTypeStyle(IosTypography.title3)
    val title2: TextStyle @Composable @ReadOnlyComposable get() = wyuTypeStyle(IosTypography.title2)
    val title3: TextStyle @Composable @ReadOnlyComposable get() = wyuTypeStyle(IosTypography.title3)
    val title4: TextStyle @Composable @ReadOnlyComposable get() = wyuTypeStyle(IosTypography.headline)
    val body1: TextStyle @Composable @ReadOnlyComposable get() = wyuTypeStyle(IosTypography.body)
    val body2: TextStyle @Composable @ReadOnlyComposable get() = wyuTypeStyle(IosTypography.subheadline)
    val footnote1: TextStyle @Composable @ReadOnlyComposable get() = wyuTypeStyle(IosTypography.footnote)
    val footnote2: TextStyle @Composable @ReadOnlyComposable get() = wyuTypeStyle(IosTypography.caption1)
    val button: TextStyle @Composable @ReadOnlyComposable get() = wyuTypeStyle(IosTypography.subheadline)
}
