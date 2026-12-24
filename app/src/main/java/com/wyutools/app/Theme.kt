package com.wyutools.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.hct.Hct
import com.wyutools.app.ui.LocalWyuCustomWallpaper
import com.wyutools.app.ui.LocalWyuDarkTheme
import com.wyutools.app.ui.LocalWyuColorScheme
import com.wyutools.app.ui.LocalWyuWallpaper
import com.wyutools.app.ui.LocalWyuWindowLayerBackdrop
import com.wyutools.app.ui.WyuAppearance
import com.wyutools.app.ui.WyuColorScheme
import com.wyutools.app.ui.WyuPaletteScheme
import com.wyutools.app.ui.WyuThemeMode
import com.wyutools.app.ui.WyuWallpaper
import com.wyutools.app.ui.WyuWindowBackdrop
import com.wyutools.app.ui.WyuColorSpec
import com.wyutools.app.ui.wyuDynamicScheme
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.glasmioTypography
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.core.glasmioColorScheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.ui.LocalGlasmioSheetBackdropBlur
import io.github.neoruaa.glasmio.ui.LocalGlasmioSheetDarkBackground
import io.github.neoruaa.glasmio.ui.LocalGlasmioSheetDarkCell

@Composable
fun WyuTheme(
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    remember(context) { WyuAppearance.ensureLoaded(appContext) }
    val textScale by WyuAppearance.textScale.collectAsState()
    val themeMode by WyuAppearance.themeMode.collectAsState()
    val darkTheme = when (themeMode) {
        WyuThemeMode.System -> isSystemInDarkTheme()
        WyuThemeMode.Light -> false
        WyuThemeMode.Dark -> true
    }
    val wallpaper by WyuAppearance.wallpaper.collectAsState()
    val customWallpaper by WyuAppearance.customWallpaper.collectAsState()
    val hasCustomWallpaper by WyuAppearance.hasCustomWallpaper.collectAsState()
    val monetSeed by WyuAppearance.monetSeed.collectAsState()
    val paletteScheme by WyuAppearance.paletteScheme.collectAsState()
    val systemDensity = LocalDensity.current
    val density = if (textScale <= 0f) {
        systemDensity
    } else {
        Density(density = systemDensity.density, fontScale = textScale)
    }
    LaunchedEffect(hasCustomWallpaper) {
        if (hasCustomWallpaper) WyuAppearance.loadCustomWallpaper(appContext)
    }
    // 取色固定，不订阅通透度：预设壁纸下 seed 只跟壁纸/深浅走，调通透度不重算配色。
    val seed = remember(wallpaper, darkTheme, monetSeed) {
        if (wallpaper == WyuWallpaper.Custom) {
            monetSeed
        } else {
            // 浅色取壁纸原色、深色取卡片玻璃态代表色，主题色与卡片同源。
            wallpaper.seedColor(darkTheme)?.toArgb()
        }
    }
    val scheme = remember(seed, darkTheme, paletteScheme) {
        wyuScheme(seed, darkTheme, paletteScheme)
    }
    // 深色 sheet 外壳不用中性近黑：在主题背景上掺一点主题主色，得到很深的主题色；
    // 单元格填充沿用同一色相再提亮一档，保证 sheet 内卡片/列表仍有层级。
    val sheetDarkBackground = remember(darkTheme, scheme) {
        if (darkTheme) lerp(scheme.background, scheme.primary, 0.12f) else null
    }
    val sheetDarkCell = remember(darkTheme, scheme) {
        if (darkTheme) lerp(scheme.surfaceContainer, scheme.primary, 0.12f) else null
    }
    CompositionLocalProvider(
        LocalDensity provides density,
        LocalWyuDarkTheme provides darkTheme,
        LocalWyuWallpaper provides wallpaper,
        LocalWyuCustomWallpaper provides customWallpaper,
    ) {
        val glassColors = defaultGlassColors(darkTheme, scheme.primary).copy(
            content = scheme.onSurface,
            secondaryContent = scheme.onSurfaceVariantSummary,
            container = scheme.surfaceContainer,
            prominentContainer = scheme.primary,
            subtleStroke = scheme.outline.copy(alpha = 0.35f),
            groupedBackground = scheme.background,
            elevatedBackground = scheme.surface,
            separator = scheme.dividerLine,
            tertiaryContent = scheme.onSurfaceVariantSummary.copy(alpha = 0.6f),
            destructive = scheme.error,
        )
        CompositionLocalProvider(
            LocalWyuColorScheme provides scheme,
            LocalGlasmioSheetDarkBackground provides sheetDarkBackground,
            LocalGlasmioSheetDarkCell provides sheetDarkCell,
            // 所有 sheet 的纯色外壳下叠一层真实 backdrop 高斯模糊，色层保持原来的主题色。
            LocalGlasmioSheetBackdropBlur provides 1f,
        ) {
            GlasmioTheme(
                isDark = darkTheme,
                colorScheme = glasmioColorScheme(darkTheme, scheme.primary),
                colors = glassColors,
                appearance = GlassAppearance(
                    // 默认主题所有玻璃统一着色档；通透主题在 WyuRoutePage 按路由
                    // 覆盖成库默认档（0.5），底栏在 WyuNavigatorBar 单独设 0f。
                    glassDiffusion = 1f,
                ),
                typography = glasmioTypography(FontFamily.Default),
            ) {
                GlasmioBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = { WyuWindowBackdrop() },
                    overlayContent = {
                        // 这里还没被 WyuPageScaffold 改写成 combined backdrop，
                        // 拿到的就是根宿主登记的 LayerBackdrop（跨窗口菜单/sheet 可用）。
                        val rootLayer = LocalGlassBackdrop.current as? LayerBackdrop
                        CompositionLocalProvider(
                            LocalWyuWindowLayerBackdrop provides rootLayer,
                        ) {
                            content()
                        }
                    },
                )
            }
        }
    }
}

private fun wyuScheme(seed: Int?, dark: Boolean, palette: WyuPaletteScheme): WyuColorScheme {
    if (seed == null) return wyuFallbackScheme(dark)
    val spec = when (palette.spec) {
        WyuColorSpec.Spec2025 -> ColorSpec.SpecVersion.SPEC_2025
        WyuColorSpec.Spec2021 -> ColorSpec.SpecVersion.SPEC_2021
    }
    val d = wyuDynamicScheme(palette.style(dark), Hct.fromInt(seed), dark, spec)
    return WyuColorScheme(
        primary = Color(d.primary),
        onPrimary = Color(d.onPrimary),
        primaryContainer = Color(d.primaryContainer),
        onPrimaryContainer = Color(d.onPrimaryContainer),
        secondaryContainer = Color(d.secondaryContainer),
        onSecondaryContainer = Color(d.onSecondaryContainer),
        tertiaryContainer = Color(d.tertiaryContainer),
        onTertiaryContainer = Color(d.onTertiaryContainer),
        error = Color(d.error),
        onError = Color(d.onError),
        errorContainer = Color(d.errorContainer),
        onErrorContainer = Color(d.onErrorContainer),
        background = Color(d.background),
        onBackground = Color(d.onBackground),
        surface = Color(d.surface),
        onSurface = Color(d.onSurface),
        surfaceVariant = Color(d.surfaceVariant),
        // 深色下说明文字直接落在壁纸上（自定义壁纸可以很亮），用更亮的次级色 + 排版阴影保可读性。
        onSurfaceVariantSummary = if (dark) {
            Color(d.onSurface).copy(alpha = 0.82f)
        } else {
            Color(d.onSurfaceVariant)
        },
        onSurfaceVariantActions = Color(d.onSurfaceVariant),
        surfaceContainer = Color(d.surfaceContainer),
        surfaceContainerHigh = Color(d.surfaceContainerHigh),
        outline = Color(d.outline),
        dividerLine = Color(d.outlineVariant),
        windowDimming = Color.Black.copy(alpha = 0.32f),
    )
}

private fun wyuFallbackScheme(dark: Boolean): WyuColorScheme {
    val glass = defaultGlassColors(dark)
    return WyuColorScheme(
        primary = if (dark) Color(0xFF0A84FF) else Color(0xFF0088FF),
        onPrimary = Color.White,
        primaryContainer = if (dark) Color(0xFF004A8F) else Color(0xFFD6E8FF),
        onPrimaryContainer = if (dark) Color(0xFFCFE5FF) else Color(0xFF004B87),
        secondaryContainer = if (dark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED),
        onSecondaryContainer = if (dark) Color.White else Color(0xFF1C1C1E),
        tertiaryContainer = if (dark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED),
        onTertiaryContainer = if (dark) Color.White else Color(0xFF1C1C1E),
        error = glass.destructive,
        onError = Color.White,
        errorContainer = if (dark) Color(0xFF5A1A17) else Color(0xFFFFE0DE),
        onErrorContainer = if (dark) Color(0xFFFFDAD6) else Color(0xFF8A1A17),
        background = glass.groupedBackground,
        onBackground = glass.content,
        surface = glass.elevatedBackground,
        onSurface = glass.content,
        surfaceVariant = if (dark) Color(0xFF2C2C2E) else Color(0xFFE9E9EE),
        onSurfaceVariantSummary = if (dark) glass.content.copy(alpha = 0.82f) else glass.secondaryContent,
        onSurfaceVariantActions = glass.content.copy(alpha = 0.72f),
        surfaceContainer = glass.container,
        surfaceContainerHigh = if (dark) Color(0xFF2C2C2E) else Color(0xFFEDEDF2),
        outline = if (dark) Color(0xFF48484A) else Color(0xFFD1D1D6),
        dividerLine = glass.separator,
        windowDimming = Color.Black.copy(alpha = 0.32f),
    )
}
