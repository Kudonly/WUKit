package com.wyutools.app.ui

import androidx.compose.ui.graphics.Color
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.hct.Hct
import com.materialkolor.dynamiccolor.DynamicScheme
import com.materialkolor.scheme.SchemeExpressive
import com.materialkolor.scheme.SchemeMonochrome
import com.materialkolor.scheme.SchemeNeutral
import com.materialkolor.scheme.SchemeTonalSpot
import com.materialkolor.scheme.SchemeVibrant

/** Palette styles exposed by the app, mapped to Material Color Utilities schemes. */
enum class WyuPaletteStyle { Expressive, TonalSpot, Vibrant, Neutral, Monochrome }

/** Material Color Utilities spec versions. */
enum class WyuColorSpec { Spec2025, Spec2021 }

/**
 * How the palette scheme turns the wallpaper seed into a palette. This is the
 * Material 3 Expressive knob (`paletteStyle`); it changes hues and chroma only,
 * never the shape language, so every option keeps the same surfaces.
 */
enum class WyuPaletteScheme(
    val label: String,
    val summary: String,
    val light: WyuPaletteStyle,
    val dark: WyuPaletteStyle,
    val spec: WyuColorSpec,
) {
    Expressive(
        "表达",
        "主色会偏离壁纸色，色相跳跃、更有设计感",
        WyuPaletteStyle.Expressive,
        WyuPaletteStyle.Expressive,
        WyuColorSpec.Spec2025,
    ),
    Balanced(
        "均衡",
        "Material You 经典配色，色调平衡、耐看",
        WyuPaletteStyle.TonalSpot,
        WyuPaletteStyle.TonalSpot,
        WyuColorSpec.Spec2025,
    ),
    Vivid(
        "鲜艳",
        "彩度最高，主色和按钮最醒目",
        WyuPaletteStyle.Vibrant,
        WyuPaletteStyle.Vibrant,
        WyuColorSpec.Spec2025,
    ),
    Soft(
        "柔和",
        "低彩度、接近灰调，界面安静克制",
        WyuPaletteStyle.Neutral,
        WyuPaletteStyle.Neutral,
        WyuColorSpec.Spec2025,
    ),
    Mono(
        "单色",
        "完全去色，只保留明暗层次",
        WyuPaletteStyle.Monochrome,
        WyuPaletteStyle.Monochrome,
        WyuColorSpec.Spec2021,
    ),
    ;

    fun style(isDark: Boolean): WyuPaletteStyle = if (isDark) dark else light

    companion object {
        val Default: WyuPaletteScheme = Expressive

        fun fromStored(name: String?): WyuPaletteScheme =
            entries.firstOrNull { it.name == name } ?: Default
    }
}

internal fun palettePreview(seedArgb: Int, scheme: WyuPaletteScheme, dark: Boolean): List<Color> {
    val hct = Hct.fromInt(seedArgb)
    val spec = when (scheme.spec) {
        WyuColorSpec.Spec2025 -> ColorSpec.SpecVersion.SPEC_2025
        WyuColorSpec.Spec2021 -> ColorSpec.SpecVersion.SPEC_2021
    }
    val dynamic = wyuDynamicScheme(scheme.style(dark), hct, dark, spec)
    return listOf(
        Color(dynamic.primary),
        Color(dynamic.secondaryContainer),
        Color(dynamic.tertiary),
    )
}

internal fun wyuDynamicScheme(
    style: WyuPaletteStyle,
    hct: Hct,
    dark: Boolean,
    spec: ColorSpec.SpecVersion,
): DynamicScheme {
    val platform = DynamicScheme.Platform.PHONE
    return when (style) {
        WyuPaletteStyle.Neutral -> SchemeNeutral(hct, dark, 0.0, spec, platform)
        WyuPaletteStyle.Vibrant -> SchemeVibrant(hct, dark, 0.0, spec, platform)
        WyuPaletteStyle.Expressive -> SchemeExpressive(hct, dark, 0.0, spec, platform)
        WyuPaletteStyle.Monochrome -> SchemeMonochrome(hct, dark, 0.0, spec, platform)
        WyuPaletteStyle.TonalSpot -> SchemeTonalSpot(hct, dark, 0.0, spec, platform)
    }
}
