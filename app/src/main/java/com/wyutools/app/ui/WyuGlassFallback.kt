package com.wyutools.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.LocalGlassContentColor
import io.github.neoruaa.glasmio.core.normalizeGlassDiffusion
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** 静态预模糊壁纸在 Compose 根坐标里的比例：默认 1/8，着色档降到 1/16。 */
@Immutable
internal class WyuBlurCardBackdrop(
    val image: ImageBitmap,
    val scaleX: Float,
    val scaleY: Float,
)

/** 二级页面与首页“普通转场冻结”帧提供的静态预模糊壁纸；首页常态仍用实时玻璃卡。 */
internal val LocalWyuBlurCardBackdrop = staticCompositionLocalOf<WyuBlurCardBackdrop?> { null }

private const val BlurDownsampleDefault = 8
private const val BlurDownsampleTinted = 16
private const val BlurPasses = 3
private const val BlurMinDp = 8f
private const val BlurMaxDp = 32f
private const val BlurRegenerateDelayMillis = 70L

/** 着色档的判定阈值；两档实际有效值是 0、0.5（通透档二级页）、1（着色）。 */
internal fun wyuIsTintedDiffusion(diffusion: Float): Boolean =
    normalizeGlassDiffusion(diffusion) >= 0.85f

/** 着色档允许更粗的采样：静态预模糊位图边长降为 1/16，其它档保持 1/8。 */
internal fun wyuDiffusionBlurDownsample(diffusion: Float): Int =
    if (wyuIsTintedDiffusion(diffusion)) BlurDownsampleTinted else BlurDownsampleDefault

/**
 * 高斯模糊强度跟随设置里的「通透度」（0=通透，1=磨砂着色）：8dp → 32dp，
 * 默认 0.5 正好是 20dp。静态壁纸预模糊等高斯回退统一用这一个映射。
 */
internal fun wyuDiffusionBlurDp(diffusion: Float): Dp {
    val d = normalizeGlassDiffusion(diffusion)
    return (BlurMinDp + (BlurMaxDp - BlurMinDp) * d).dp
}

/** 供高斯回退卡片读取本页实际通透度；切换两档或路由变化时按值重组，不需要重启 Activity。 */
@Composable
internal fun rememberWyuDiffusionBlurDp(): Dp {
    // 读页面自己的 LocalGlassAppearance，而不是全局偏好：通透档二级页被路由
    // 覆盖成默认 0.5，因此模糊固定为 20dp；着色档为 1，模糊 32dp。
    val diffusion = LocalGlassAppearance.current.glassDiffusion
    return remember(diffusion) { wyuDiffusionBlurDp(diffusion) }
}

private data class BlurKey(
    val source: ImageBitmap,
    val dark: Boolean,
    val dim: Float,
    val width: Int,
    val height: Int,
    val blurRadius: Int,
    val downsample: Int,
)

/** 导航栈转场期间相邻两页可能同时在，复用同一份低分辨率预模糊图。 */
private object BlurCache {
    private var key: BlurKey? = null
    private var value: WyuBlurCardBackdrop? = null

    @Synchronized
    fun peek(candidate: BlurKey): WyuBlurCardBackdrop? =
        value?.takeIf { key == candidate }

    @Synchronized
    fun store(candidate: BlurKey, backdrop: WyuBlurCardBackdrop) {
        key = candidate
        value = backdrop
    }
}

/**
 * 一次性把自定义壁纸按 cover 方式缩到 1/8（着色档 1/16），叠上当前主题的压暗量，
 * 再做三次盒式模糊（近似高斯），得到卡片背景用的静态位图。失效键覆盖壁纸对象、
 * 深浅色、亮度 dim、视图像素尺寸、采样倍率和模糊半径。生成在 Default 线程，
 * 期间保留旧快照避免闪白。
 *
 * 调用方只在非首页的 WyuPageScaffold 提供它；卡片本体见 [WyuBlurGlassCard]。
 */
@Composable
internal fun rememberWyuBlurCardBackdrop(
    enabled: Boolean,
    source: ImageBitmap?,
    dark: Boolean,
    dim: Float,
    forceFallback: Boolean = false,
): WyuBlurCardBackdrop? {
    val performanceMode by WyuAppearance.performanceMode.collectAsState()
    // 普通转场冻结首页时不看性能模式开关：冻结本身要求停止动态渲染。
    if (!enabled || (!performanceMode && !forceFallback) || source == null) return null
    val view = LocalView.current
    val width = view.width
    val height = view.height
    if (width <= 0 || height <= 0) return null
    val blurDp = rememberWyuDiffusionBlurDp()
    val downsample = wyuDiffusionBlurDownsample(LocalGlassAppearance.current.glassDiffusion)
    val density = LocalDensity.current
    val boxRadius = (blurDp.value * density.density / downsample)
        .roundToInt()
        .coerceIn(1, 32)
    val key = BlurKey(source, dark, dim.coerceIn(0f, 1f), width, height, boxRadius, downsample)
    // 始终走同一个 produceState：通透度变化时暂时保留上一张模糊图，后台重算
    // 完再替换，不会有一帧掉回昂贵的实时玻璃；命中缓存时在首个挂起前切过去。
    val state = produceState<WyuBlurCardBackdrop?>(initialValue = null, key) {
        val hit = BlurCache.peek(key)
        if (hit != null) {
            value = hit
            return@produceState
        }
        // 通透度滑条拖动时会连续改值；等手指停顿再重算，避免每个中间值都启动一轮模糊。
        delay(BlurRegenerateDelayMillis)
        val generated = withContext(Dispatchers.Default) {
            runCatching {
                createWyuBlurBackdrop(source, dark, dim, width, height, boxRadius, downsample)
            }.getOrNull()
        }
        if (generated != null) {
            BlurCache.store(key, generated)
            value = generated
        }
    }
    return state.value
}

private fun createWyuBlurBackdrop(
    source: ImageBitmap,
    dark: Boolean,
    dim: Float,
    viewWidth: Int,
    viewHeight: Int,
    boxRadius: Int,
    downsample: Int,
): WyuBlurCardBackdrop {
    val src = source.asAndroidBitmap()
    require(src.width > 0 && src.height > 0)
    val outW = max(1, ceil(viewWidth.toFloat() / downsample).toInt())
    val outH = max(1, ceil(viewHeight.toFloat() / downsample).toInt())
    val small = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    try {
        val canvas = Canvas(small)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        val cover = max(outW.toFloat() / src.width, outH.toFloat() / src.height)
        val drawW = src.width * cover
        val drawH = src.height * cover
        val left = (outW - drawW) / 2f
        val top = (outH - drawH) / 2f
        canvas.drawBitmap(src, null, RectF(left, top, left + drawW, top + drawH), paint)
        val dimAlpha = (dim.coerceIn(0f, 1f) * 255f).roundToInt()
        if (dimAlpha > 0) {
            canvas.drawColor(android.graphics.Color.argb(dimAlpha, 0, 0, 0))
        }
        val pixels = IntArray(outW * outH)
        val scratch = IntArray(outW * outH)
        small.getPixels(pixels, 0, outW, 0, 0, outW, outH)
        repeat(BlurPasses) {
            boxBlurHorizontal(pixels, scratch, outW, outH, boxRadius)
            boxBlurVertical(scratch, pixels, outW, outH, boxRadius)
        }
        small.setPixels(pixels, 0, outW, 0, 0, outW, outH)
        return WyuBlurCardBackdrop(
            image = small.asImageBitmap(),
            scaleX = outW.toFloat() / viewWidth,
            scaleY = outH.toFloat() / viewHeight,
        )
    } catch (t: Throwable) {
        small.recycle()
        throw t
    }
}

private fun boxBlurHorizontal(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int) {
    val div = radius * 2 + 1
    for (y in 0 until height) {
        val row = y * width
        var alpha = 0
        var red = 0
        var green = 0
        var blue = 0
        for (i in -radius..radius) {
            val p = src[row + i.coerceIn(0, width - 1)]
            alpha += (p ushr 24) and 0xFF
            red += (p ushr 16) and 0xFF
            green += (p ushr 8) and 0xFF
            blue += p and 0xFF
        }
        for (x in 0 until width) {
            dst[row + x] = ((alpha / div) shl 24) or
                ((red / div) shl 16) or
                ((green / div) shl 8) or
                (blue / div)
            val removed = src[row + (x - radius).coerceAtLeast(0)]
            val added = src[row + (x + radius + 1).coerceAtMost(width - 1)]
            alpha += ((added ushr 24) and 0xFF) - ((removed ushr 24) and 0xFF)
            red += ((added ushr 16) and 0xFF) - ((removed ushr 16) and 0xFF)
            green += ((added ushr 8) and 0xFF) - ((removed ushr 8) and 0xFF)
            blue += (added and 0xFF) - (removed and 0xFF)
        }
    }
}

private fun boxBlurVertical(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int) {
    val div = radius * 2 + 1
    for (x in 0 until width) {
        var alpha = 0
        var red = 0
        var green = 0
        var blue = 0
        for (i in -radius..radius) {
            val p = src[i.coerceIn(0, height - 1) * width + x]
            alpha += (p ushr 24) and 0xFF
            red += (p ushr 16) and 0xFF
            green += (p ushr 8) and 0xFF
            blue += p and 0xFF
        }
        for (y in 0 until height) {
            dst[y * width + x] = ((alpha / div) shl 24) or
                ((red / div) shl 16) or
                ((green / div) shl 8) or
                (blue / div)
            val removed = src[(y - radius).coerceAtLeast(0) * width + x]
            val added = src[(y + radius + 1).coerceAtMost(height - 1) * width + x]
            alpha += ((added ushr 24) and 0xFF) - ((removed ushr 24) and 0xFF)
            red += ((added ushr 16) and 0xFF) - ((removed ushr 16) and 0xFF)
            green += ((added ushr 8) and 0xFF) - ((removed ushr 8) and 0xFF)
            blue += (added and 0xFF) - (removed and 0xFF)
        }
    }
}

/**
 * 非首页 · 自定义壁纸的卡片回退：不再让每张卡跑实时玻璃采样，而是直接从一次性
 * 生成的 1/8 高斯模糊壁纸里，按卡片在根窗口的位置裁出对应区域，再叠主题玻璃色、
 * 顶部柔光与细描边。返回按钮/点击语义、圆角、内边距、文字颜色与原 Card 一致。
 */
@Composable
internal fun WyuBlurGlassCard(
    modifier: Modifier,
    shape: Shape,
    backdrop: WyuBlurCardBackdrop,
    dark: Boolean,
    tint: Color?,
    contentColor: Color,
    insideMargin: PaddingValues,
    onClick: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = WyuColorScheme.current
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val tapModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = null,
            indication = null,
            onClick = onClick,
        )
    } else {
        Modifier
    }
    // 淡色底：浅色下不用主题容器色（偏灰紫会把照片压成灰粉），而用接近白雾的
    // 玻璃脸色，并在照片上覆足够比例，得到和原生玻璃卡同类的浅淡粉/奶白玻璃。
    val tintColor = tint ?: if (dark) scheme.surfaceContainer else Color(0xFFFFFBF8)
    val tintAlpha = when {
        tint != null -> if (dark) 0.66f else 0.58f
        dark -> 0.46f
        else -> 0.54f
    }
    val rimColor = if (dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.62f)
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
            .onGloballyPositioned { rootOrigin = it.positionInRoot() }
            .drawWithCache {
                val outline = shape.wyuOutlinePath(size, layoutDirection, this)
                val rimWidth = 0.9.dp.toPx()
                val destW = max(1, size.width.roundToInt())
                val destH = max(1, size.height.roundToInt())
                onDrawBehind {
                    val origin = rootOrigin
                    val image = backdrop.image
                    val srcLeft = (origin.x * backdrop.scaleX).roundToInt().coerceIn(0, image.width - 1)
                    val srcTop = (origin.y * backdrop.scaleY).roundToInt().coerceIn(0, image.height - 1)
                    val srcW = max(1, (destW * backdrop.scaleX).roundToInt()).coerceAtMost(image.width - srcLeft)
                    val srcH = max(1, (destH * backdrop.scaleY).roundToInt()).coerceAtMost(image.height - srcTop)
                    drawImage(
                        image = image,
                        srcOffset = IntOffset(srcLeft, srcTop),
                        srcSize = IntSize(srcW, srcH),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(destW, destH),
                        filterQuality = FilterQuality.Medium,
                    )
                    drawRect(tintColor.copy(alpha = tintAlpha))
                    drawRect(brush = sheen)
                    drawPath(outline, color = rimColor, style = Stroke(width = rimWidth))
                }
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
