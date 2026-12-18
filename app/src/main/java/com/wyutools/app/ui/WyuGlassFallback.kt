package com.wyutools.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import io.github.neoruaa.glasmio.core.LocalGlassContentColor
import io.github.neoruaa.glasmio.core.normalizeGlassDiffusion
import kotlin.math.max

/**
 * 性能模式开启且处在自定义壁纸的非首页：Card 不走实时玻璃/预模糊，而是画一层
 * 轻量的半透明底色，直接让原始壁纸透出来。预设壁纸和首页不使用它。
 */
internal val LocalWyuTranslucentCards = staticCompositionLocalOf { false }

/** 着色档的判定阈值；两档实际有效值是 0、0.5（通透档二级页）、1（着色）。 */
internal fun wyuIsTintedDiffusion(diffusion: Float): Boolean =
    normalizeGlassDiffusion(diffusion) >= 0.85f

/** 采样整张壁纸的平均色（最多约 48×48 个点），作为通透玻璃的平均取色参考。 */
private fun wyuAverageWallpaperColor(image: ImageBitmap?): Color? {
    if (image == null) return null
    val bitmap = runCatching { image.asAndroidBitmap() }.getOrNull() ?: return null
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return null
    val step = max(1, max(width, height) / 48)
    var r = 0L
    var g = 0L
    var b = 0L
    var count = 0
    runCatching {
        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val pixel = bitmap.getPixel(x, y)
                r += (pixel ushr 16) and 0xFF
                g += (pixel ushr 8) and 0xFF
                b += pixel and 0xFF
                count++
                x += step
            }
            y += step
        }
    }.onFailure { return null }
    if (count == 0) return null
    return Color(r.toFloat() / (count * 255f), g.toFloat() / (count * 255f), b.toFloat() / (count * 255f))
}

/** 在平均色的基础上向白提亮，保留壁纸色相，但整体比通透玻璃的平均取色更浅。 */
private fun wyuLightenedGlassTint(color: Color, dark: Boolean): Color {
    val lift = if (dark) 0.40f else 0.55f
    return Color(
        red = color.red + (1f - color.red) * lift,
        green = color.green + (1f - color.green) * lift,
        blue = color.blue + (1f - color.blue) * lift,
    )
}

/**
 * 性能模式的半透明卡片：只用两次廉价 drawRect（可调透明度的提亮底色 + 顶部柔光），
 * 不再采样 backdrop，也不读取/生成高斯模糊位图。默认底色参考壁纸平均色（接近通透
 * 玻璃看到的综合颜色）并向白提亮；圆角、点击、内边距、文字色与原 Card 一致，无描边。
 */
@Composable
internal fun WyuTranslucentGlassCard(
    modifier: Modifier,
    shape: Shape,
    dark: Boolean,
    tint: Color?,
    contentColor: Color,
    insideMargin: PaddingValues,
    onClick: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = WyuColorScheme.current
    val customWallpaper = LocalWyuCustomWallpaper.current
    val brightnessLight by WyuAppearance.customBrightnessLight.collectAsState()
    val brightnessDark by WyuAppearance.customBrightnessDark.collectAsState()
    val transparency by WyuAppearance.translucentCardTransparency.collectAsState()
    val computedTint = remember(customWallpaper, dark, brightnessLight, brightnessDark) {
        val average = wyuAverageWallpaperColor(customWallpaper)
        if (average == null) {
            if (dark) scheme.surfaceContainer else Color(0xFFFFFBF8)
        } else {
            // 与该页壁纸相同的压暗量先乘到平均值上，再参考通透玻璃的平均取色向白提亮。
            val dim = wyuCustomWallpaperDim(if (dark) brightnessDark else brightnessLight)
            wyuLightenedGlassTint(
                Color(average.red * (1f - dim), average.green * (1f - dim), average.blue * (1f - dim)),
                dark,
            )
        }
    }
    val tintColor = tint ?: computedTint
    val tintAlpha = (1f - transparency).coerceIn(0.10f, 0.95f)
    val sheen = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (dark) 0.075f else 0.20f),
            Color.Transparent,
        ),
    )
    val tapModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = null,
            indication = null,
            onClick = onClick,
        )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .clip(shape)
            .then(tapModifier)
            .drawBehind {
                drawRect(tintColor.copy(alpha = tintAlpha))
                drawRect(brush = sheen)
            },
        contentAlignment = Alignment.TopStart,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            LocalGlassContentColor provides contentColor,
            // 卡内按钮等控件也统一走纯色，不再在回退卡上开实时玻璃。
            LocalWyuSolidButtons provides true,
        ) {
            Column(modifier = Modifier.padding(insideMargin), content = content)
        }
    }
}
