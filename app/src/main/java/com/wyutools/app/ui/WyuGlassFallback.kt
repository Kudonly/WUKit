package com.wyutools.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.background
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.LocalGlassContentColor
import io.github.neoruaa.glasmio.core.normalizeGlassDiffusion
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop
import io.github.neoruaa.glasmio.ui.LocalGlasmioSheetOpaqueBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** 静态预模糊壁纸在 Compose 根坐标里的比例（默认档 1/16、着色档 1/32，取最低采样分辨率）。 */
@Immutable
internal class WyuBlurCardBackdrop(
    val image: ImageBitmap,
    val scaleX: Float,
    val scaleY: Float,
)

/** main「默认」卡片主题的静态预模糊壁纸；只供 WyuGlass.Card 使用，不改变其它玻璃控件。 */
internal val LocalWyuBlurCardBackdrop = staticCompositionLocalOf<WyuBlurCardBackdrop?> { null }

private const val BlurDownsampleDefault = 16
private const val BlurDownsampleTinted = 32
private const val BlurPasses = 3
private const val BlurMinDp = 8f
private const val BlurMaxDp = 28f
private const val BlurRegenerateDelayMillis = 70L

/** 着色档的判定阈值；两档实际有效值是 0、0.5（通透档二级页）、1（着色）。 */
internal fun wyuIsTintedDiffusion(diffusion: Float): Boolean =
    normalizeGlassDiffusion(diffusion) >= 0.85f

/** 静态预模糊位图取最低采样分辨率：着色档 1/32，其它档 1/16。 */
internal fun wyuDiffusionBlurDownsample(diffusion: Float): Int =
    if (wyuIsTintedDiffusion(diffusion)) BlurDownsampleTinted else BlurDownsampleDefault

/**
 * 高斯模糊强度跟随设置里的「通透度」（0=通透，1=磨砂着色）：8dp → 28dp，
 * 默认 0.5 是 18dp（比原先 20dp 略低，着色档 32dp 略降到 28dp）。
 * 静态壁纸预模糊等高斯回退统一用这一个映射。
 */
internal fun wyuDiffusionBlurDp(diffusion: Float): Dp {
    val d = normalizeGlassDiffusion(diffusion)
    return (BlurMinDp + (BlurMaxDp - BlurMinDp) * d).dp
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
 * main「默认」卡片主题：把自定义壁纸按 cover 方式缩到 1/16（着色档 1/32），叠当前主题的压暗量，
 * 再做三次盒式模糊（近似高斯），得到卡片背景用的静态位图。失效键覆盖壁纸对象、
 * 深浅色、亮度 dim、视图像素尺寸、采样倍率和模糊半径。生成在 Default 线程，
 * 期间保留旧快照避免闪白；只由卡片的 Default 主题请求，不影响其它玻璃表面。
 *
 * 调用方在 WyuPageScaffold 为 Default 卡片主题提供它；卡片本体见 [WyuBlurGlassCard]。
 */
@Composable
internal fun rememberWyuBlurCardBackdrop(
    enabled: Boolean,
    source: ImageBitmap?,
    dark: Boolean,
    dim: Float,
    diffusion: Float,
): WyuBlurCardBackdrop? {
    if (!enabled || source == null) return null
    val view = LocalView.current
    val width = view.width
    val height = view.height
    if (width <= 0 || height <= 0) return null
    val blurDp = remember(diffusion) { wyuDiffusionBlurDp(diffusion) }
    val downsample = wyuDiffusionBlurDownsample(diffusion)
    val density = LocalDensity.current
    val boxRadius = (blurDp.value * density.density / downsample)
        .roundToInt()
        .coerceIn(1, 32)
    val key = BlurKey(source, dark, dim.coerceIn(0f, 1f), width, height, boxRadius, downsample)
    // 同步取一次缓存命中值作为初始值：新页面第一次组合（转场第一帧）就必须把
    // 预烘焙的模糊背景层画出来，否则卡片会先以没有模糊的纯色面出现在转场里
    // （随后还会被冻结），落定后模糊才突然出现。命中是 O(1) 的 key 比较。
    val initial = remember(key) { BlurCache.peek(key) }
    // 始终走同一个 produceState：通透度变化时暂时保留上一张模糊图，后台重算
    // 完再替换，不会有一帧掉回昂贵的实时玻璃；初始值已命中时直接沿用。
    val state = produceState<WyuBlurCardBackdrop?>(initialValue = initial, key) {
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
 * main「默认」卡片主题：自定义壁纸时，从一次性生成的 1/16（着色档 1/32）高斯模糊壁纸里，
 * 按卡片在根窗口的位置裁出对应区域，再叠主题玻璃色与顶部柔光（无边缘描边高光）。
 * 返回按钮/点击语义、圆角、内边距、文字颜色与原 Card 一致；该主题只作用于卡片。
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


/**
 * 自定义照片壁纸 + 默认主题的模糊玻璃卡片：直接绘制预模糊壁纸 + 纯色玻璃面层
 * （含顶部柔光），不创建 GlassSurface 材质，也不使用 graphicsLayer 圆角裁剪。
 * 圆角在 drawWithCache 里用预生成路径裁剪，滚动时只重绘图片位置与面层，成本
 * 从全卡片材质着色器降为一次纹理绘制 + 一次纯色覆盖。
 */
@Composable
internal fun WyuBlurredDefaultCard(
    modifier: Modifier,
    shape: Shape,
    backdrop: WyuBlurCardBackdrop,
    tintColor: Color,
    sheen: Brush,
    contentColor: Color,
    insideMargin: PaddingValues,
    onClick: (() -> Unit)?,
    pageContentCoordinates: WyuPageContentCoordinates?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tapModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = null,
            indication = null,
            onClick = onClick,
        )
    } else {
        Modifier
    }
    val blurCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var blurOrigin by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                blurCoordinates[0] = coords
                val page = pageContentCoordinates?.value?.takeIf { it.isAttached }
                val origin = if (page != null && coords.isAttached) {
                    page.localPositionOf(coords, Offset.Zero)
                } else if (coords.isAttached) {
                    coords.positionInRoot()
                } else {
                    blurOrigin
                }
                if (origin != blurOrigin) blurOrigin = origin
            }
            .then(tapModifier)
            .drawWithCache {
                val path = shape.createOutlinePath(size, layoutDirection, this)
                val image = backdrop.image
                val scaleX = backdrop.scaleX
                val scaleY = backdrop.scaleY
                onDrawBehind {
                    if (image.width <= 0 || image.height <= 0 ||
                        size.width <= 0f || size.height <= 0f ||
                        scaleX <= 0f || scaleY <= 0f
                    ) {
                        return@onDrawBehind
                    }
                    // 始终读取 blurOrigin 状态：离屏项首次布局/滚动进入时坐标更新会
                    // 触发这里重绘，避免模糊层停留在无效坐标导致模糊消失。
                    val saved = blurOrigin
                    val coords = blurCoordinates[0]
                    val page = pageContentCoordinates?.value
                    val point = if (coords != null && coords.isAttached &&
                        page != null && page.isAttached
                    ) {
                        page.localPositionOf(coords, Offset.Zero)
                    } else {
                        saved
                    }
                    clipPath(path) {
                        withTransform({
                            translate(-point.x, -point.y)
                            scale(1f / scaleX, 1f / scaleY, pivot = Offset.Zero)
                        }) {
                            drawImage(
                                image = image,
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(image.width, image.height),
                                filterQuality = FilterQuality.Medium,
                            )
                        }
                        drawRect(color = tintColor)
                        drawRect(brush = sheen)
                    }
                }
            },
        contentAlignment = Alignment.TopStart,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            LocalGlassContentColor provides contentColor,
        ) {
            Column(modifier = Modifier.padding(insideMargin), content = content)
        }
    }
}

private fun Shape.createOutlinePath(size: Size, layoutDirection: LayoutDirection, density: Density): Path {
    val outline = createOutline(size, layoutDirection, density)
    return when (outline) {
        is Outline.Generic -> outline.path
        is Outline.Rounded -> Path().also { it.addRoundRect(outline.roundRect) }
        is Outline.Rectangle -> Path().also { it.addRect(outline.rect) }
    }
}

/**
 * 默认壁纸 + 默认主题的卡片：参考 demo 的 GlasmioCard，只画不透明 elevatedBackground
 * 纯色（浅色白 / 深色 #1C1C1E）和圆角。没有 GlassSurface、背景采样、柔光或描边。
 */
@Composable
internal fun WyuSolidDefaultCard(
    modifier: Modifier,
    shape: Shape,
    color: Color,
    contentColor: Color,
    insideMargin: PaddingValues,
    onClick: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tapModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = null,
            indication = null,
            onClick = onClick,
        )
    } else {
        Modifier
    }
    // Sheet 内的纯色卡片没有 GlassSurface 导出表面，卡片里的玻璃按钮默认会采样
    // sheet 窗口的壁纸 backdrop；这里把卡片纯色面作为本地 backdrop 传给子控件，
    // 让按钮采样卡片本身而不是壁纸。
    val inSheet = LocalGlasmioSheetOpaqueBackground.current
    val cardBackdrop = if (inSheet) rememberCanvasBackdrop(color) else null
    Box(
        modifier = modifier
            .clip(shape)
            .background(color)
            .then(tapModifier),
        contentAlignment = Alignment.TopStart,
    ) {
        if (cardBackdrop != null) {
            CompositionLocalProvider(
                LocalContentColor provides contentColor,
                LocalGlassContentColor provides contentColor,
                LocalGlassBackdrop provides cardBackdrop,
                LocalBlurBackdrop provides cardBackdrop,
            ) {
                Column(modifier = Modifier.padding(insideMargin), content = content)
            }
        } else {
            CompositionLocalProvider(
                LocalContentColor provides contentColor,
                LocalGlassContentColor provides contentColor,
            ) {
                Column(modifier = Modifier.padding(insideMargin), content = content)
            }
        }
    }
}

private const val StaticCardBackdropDownsample = 4
private const val StaticCardBackdropDelayMillis = 70L

private data class StaticCardBackdropKey(
    val source: ImageBitmap,
    val dim: Float,
    val width: Int,
    val height: Int,
)

private object StaticCardBackdropCache {
    private val entries = ArrayDeque<Pair<StaticCardBackdropKey, WyuStaticCardBackdrop>>()

    @Synchronized
    fun peek(key: StaticCardBackdropKey): WyuStaticCardBackdrop? =
        entries.firstOrNull { it.first == key }?.second

    @Synchronized
    fun store(key: StaticCardBackdropKey, value: WyuStaticCardBackdrop) {
        if (entries.any { it.first == key }) return
        entries.addFirst(key to value)
        while (entries.size > 2) entries.removeLast()
    }
}

/**
 * 卡片静止态的静态预烘焙壁纸 backdrop（对齐 main 的 WyuGlassUnderlay 思路）。
 *
 * 把整窗壁纸按 cover 缩到 1/4 视口分辨率并叠好压暗，作为卡片玻璃的 backdrop 源：
 * 卡片不再实时采样窗口/页面录制层（[rememberSharedGlassBackdrop] 那条链路），
 * 每次只需把这一张静态纹理画进自己的采样层。Glasmio 的 GlassSurface 仍负责
 * 模糊/折射/高光材质，所以位图保持清晰、不预模糊，避免二次模糊改变观感。
 * 整窗壁纸按根坐标映射，采样 padding 区（折射/模糊取边缘外像素）也有正确内容。
 */
@Immutable
internal class WyuStaticCardBackdrop(
    val image: ImageBitmap,
    val windowWidthPx: Int,
    val windowHeightPx: Int,
) : Backdrop {
    override val isCoordinatesDependent: Boolean = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        if (image.width <= 0 || image.height <= 0) return
        val root = coordinates?.takeIf { it.isAttached }?.positionInRoot()
        drawImage(
            image = image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(image.width, image.height),
            dstOffset = IntOffset(
                (-(root?.x ?: 0f)).roundToInt(),
                (-(root?.y ?: 0f)).roundToInt(),
            ),
            dstSize = IntSize(windowWidthPx, windowHeightPx),
            filterQuality = FilterQuality.Low,
        )
    }
}

/**
 * 只给卡片用的静态预烘焙壁纸，静止态取代 [rememberSharedGlassBackdrop] 的实时源。
 * 动态玻璃卡只在自定义壁纸下出现；预设渐变壁纸固定走 Default 纯色卡主题。
 * 烘焙在后台线程，期间保留上一张快照；滑动/一镜到底时调用方传 enabled=false
 * 退回 Plan C 的页面实时源（壁纸随页面一起移动）。
 */
@Composable
internal fun rememberWyuStaticCardBackdrop(enabled: Boolean): WyuStaticCardBackdrop? {
    val wallpaper = LocalWyuWallpaper.current
    val custom = if (wallpaper == WyuWallpaper.Custom) LocalWyuCustomWallpaper.current else null
    val dark = LocalWyuDarkTheme.current
    val cardTheme by WyuAppearance.cardTheme.collectAsState()
    val brightnessLight by WyuAppearance.customBrightnessLight.collectAsState()
    val brightnessDark by WyuAppearance.customBrightnessDark.collectAsState()
    val dim = wyuCustomWallpaperDim(if (dark) brightnessDark else brightnessLight)
    val view = LocalView.current
    val width = view.width
    val height = view.height
    if (!enabled || cardTheme == WyuCardTheme.Default || custom == null ||
        width <= 0 || height <= 0
    ) {
        return null
    }
    val key = StaticCardBackdropKey(custom, dim, width, height)
    val state = produceState<WyuStaticCardBackdrop?>(
        initialValue = StaticCardBackdropCache.peek(key),
        key,
    ) {
        val hit = StaticCardBackdropCache.peek(key)
        if (hit != null) {
            value = hit
            return@produceState
        }
        // 背景亮度滑条拖动时会连续改 dim，等手指停顿再重烘，避免每个中间值都启动一轮。
        delay(StaticCardBackdropDelayMillis)
        val generated = withContext(Dispatchers.Default) {
            runCatching { createWyuStaticCardBackdrop(custom, dim, width, height) }.getOrNull()
        }
        if (generated != null) {
            StaticCardBackdropCache.store(key, generated)
            value = generated
        }
    }
    return state.value
}

private fun createWyuStaticCardBackdrop(
    source: ImageBitmap,
    dim: Float,
    windowWidth: Int,
    windowHeight: Int,
): WyuStaticCardBackdrop? {
    val src = source.asAndroidBitmap()
    if (src.width <= 0 || src.height <= 0) return null
    val outW = max(1, ceil(windowWidth.toFloat() / StaticCardBackdropDownsample).toInt())
    val outH = max(1, ceil(windowHeight.toFloat() / StaticCardBackdropDownsample).toInt())
    val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    try {
        val canvas = Canvas(bitmap)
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
        return WyuStaticCardBackdrop(bitmap.asImageBitmap(), windowWidth, windowHeight)
    } catch (t: Throwable) {
        bitmap.recycle()
        throw t
    }
}
