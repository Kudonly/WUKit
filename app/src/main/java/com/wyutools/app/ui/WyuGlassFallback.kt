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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import io.github.neoruaa.glasmio.core.LocalGlassContentColor
import io.github.neoruaa.glasmio.core.normalizeGlassDiffusion

/**
 * 性能模式开启且处在自定义壁纸的非首页：Card 不走实时玻璃/预模糊，而是画一层
 * 轻量的半透明主题底色，直接让原始壁纸透出来。预设壁纸和首页不使用它。
 */
internal val LocalWyuTranslucentCards = staticCompositionLocalOf { false }

/** 着色档的判定阈值；两档实际有效值是 0、0.5（通透档二级页）、1（着色）。 */
internal fun wyuIsTintedDiffusion(diffusion: Float): Boolean =
    normalizeGlassDiffusion(diffusion) >= 0.85f

/**
 * 性能模式的半透明卡片：只用两次廉价 drawRect（半透明底色 + 顶部柔光），不再采样
 * backdrop，也不读取/生成高斯模糊位图。圆角、点击、内边距、文字色与原 Card 一致；
 * 边缘不加描边高光。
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
    val tapModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = null,
            indication = null,
            onClick = onClick,
        )
    } else {
        Modifier
    }
    // 没有高斯底之后仍要给正文足够的对比度：浅色用接近白雾的玻璃色 70%，
    // 深色用主题容器色 60%；显式 tint 的彩色卡沿用淡色玻璃比例。
    val tintColor = tint ?: if (dark) scheme.surfaceContainer else Color(0xFFFFFBF8)
    val tintAlpha = when {
        tint != null -> if (dark) 0.62f else 0.60f
        dark -> 0.60f
        else -> 0.70f
    }
    val sheen = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (dark) 0.075f else 0.20f),
            Color.Transparent,
        ),
    )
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
