package com.wyutools.app.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import com.kyant.capsule.ContinuousRoundedRectangle
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Which window a morph paints. Both share the backdrop, the springs, the
 * geometry and the iOS 11 fill model: the window is filled from the window's
 * own surface column and the content is never stretched — the card is just a
 * bigger tile.
 *
 * [Card] is the home screen's 常用卡片.
 *
 * [Tile] is everything that is not a card — the 更多 icons and the round top bar
 * buttons.
 */
enum class WyuMorphStyle {
    Card,
    Tile,
}

/** Matches the depth of iOS: the home screen recedes behind the window. */
private const val MorphBackdropDim = 0.30f

/** How far the wallpaper travels towards the viewer. It is the one layer that
 *  grows: the frame is filled by it, so any amount only reads as depth. */
private const val MorphWallpaperZoom = 0.20f

/** Everything drawn on top of the wallpaper pulls back instead — the icons,
 *  cards and bars shrink towards the centre the way the iOS home screen does. */
private const val MorphContentShrink = 0.14f

/** The capture is handed over by geometry alone: at 1 the window is the screen
 *  and the rim is already zero wide. Nothing about it is released early — its
 *  scrim stays at full strength right up to the last frame, so the home behind
 *  the window never thins out into a bright border. */
private const val MorphContentFadeStart = 0.55f
private const val MorphContentFadeEnd = 1f

// ---------------------------------------------------------------------------
// Tiles (更多 icons / top bar buttons) — iOS 11 fill model
// 卡片与 Tile 共用这一套一镜到底管线：起点图骑窗口头部 + 底行像素向下延伸。
// ---------------------------------------------------------------------------

/**
 * When the artwork leaves — and, mirrored, when it comes back.
 *
 * The fade starts on the very first frame: the glyph is whole at progress 0 (so
 * the first frame is still the tile itself, pixel for pixel) and begins
 * dissolving immediately, so the window has left the icon before the icon can
 * look like it is being carried along. [MorphCardContentFadeEnd] is the only
 * number worth touching — it is when the artwork is gone.
 *
 * 退回方向不另立一套曲线：`progress` 本身就是窗口的几何进度（打开 0→1，
 * 退回 1→0），同一位置取值相同，所以退回到 0.24 以下图形才重新浮出来。
 * 这既是镜像，也是打断能接住的前提——按时间(fraction)取的第二套曲线会在
 * 打断那一帧和打开方向的 alpha 对不上，窗口里就会闪一下。
 */
private const val MorphCardContentFadeStart = 0f
private const val MorphCardContentFadeEnd = 0.24f

/**
 * The artwork's opacity, read on the window's own geometry.
 *
 * One curve, no direction: 1 while the window is still the icon, 0 once it has
 * grown past [MorphCardContentFadeEnd]. Opening, interrupting and returning all
 * read it, so the value on screen never jumps when a move reverses.
 */
private fun morphArtworkAlpha(progress: Float): Float =
    1f - smoothstep(MorphCardContentFadeStart, MorphCardContentFadeEnd, progress)

/**
 * Tile 的「表面」时钟 —— 恢复成合流以前那套：图标不跟着窗口变形，而是把
 * 它自己的一列颜色铺满窗口，图形骑在窗口头部按自己的比例画。
 *
 * 表面比图形晚走一步：图形在 0.24 就消失，表面留到 0.60，让窗口在图形离开
 * 之后仍然带着图标自己的颜色，再渐隐成页面。同样只读 progress，不读方向。
 */
private const val MorphCardFillFadeStart = 0.25f
private const val MorphCardFillFadeEnd = 0.60f

private fun morphSurfaceAlpha(progress: Float): Float =
    1f - smoothstep(MorphCardFillFadeStart, MorphCardFillFadeEnd, progress)

/**
 * 卡片底部那层填充的时钟 —— 和 Tile 的表面分开走。
 *
 * 卡片的窗口里同一时刻只留一份主体：卡片图形淡出之后立刻就是页面，中间不再
 * 经过一层铺满窗口的色块。填充只负责卡片底边以下、窗口向下伸展出来的那一条，
 * 颜色取自卡片自己最下面一行像素，所以它连"色块"都不算——它是卡片底边被拉
 * 长的影子，横向还保留着卡片自己的颜色分布。
 *
 * 它的时钟**与卡片图形同步**：卡片还在的时候它是卡片的下半截（底边被拉长），
 * 卡片淡出的同时它一起淡出，所以任何一帧里窗口只有"卡片被拉长"和"页面"两种
 * 状态，中间不存在一段只剩色带的空窗。
 */
private const val MorphCardFootFadeStart = 0.02f
private const val MorphCardFootFadeEnd = 0.28f

private fun morphCardFootAlpha(progress: Float): Float =
    1f - smoothstep(MorphCardFootFadeStart, MorphCardFootFadeEnd, progress)

// 退回方向不再单独给底行一条时钟：退出的图形层整块按不透明画，页面的淡出
// 时钟负责把它露出来——见 [CardReturnOverlay]。落地那一段由页面快照盖着，
// 不会再出现"卡片底边下多一条横带"的过冲残影。

/**
 * Tile 的表面填充：取图标自己靠左的一列颜色，纵向铺满整个窗口。
 *
 * 这是合流以前 Tile 一直用的方案，恢复回来：图标是方块、窗口是竖长条，直接
 * 把图标画进窗口会把上面的字形一起拉变形。iOS 的做法是让背景色成为窗口、
 * 字形维持自己的比例浮在上面——这里同样只拉伸一列颜色（渐变拉多少倍都看
 * 不出来），图形由 [tileContentRect] 按自己的宽高比画在窗口头部。
 *
 * 采样列取左侧 12%（字形与标签都不落在那儿），纵向从 22% 处开始：圆图标的
 * 上下圆角是透明的，取进去会把透明拉成一条横带。
 */
private fun DrawScope.drawCardSurface(image: ImageBitmap, rect: Rect, alpha: Float) {
    if (alpha <= 0f || rect.width <= 0f || rect.height <= 0f || image.width <= 0) return
    val column = (image.width * 0.12f).roundToInt().coerceIn(0, image.width - 1)
    val inset = (image.height * 0.22f).roundToInt().coerceIn(0, image.height / 3)
    val srcHeight = (image.height - inset * 2).coerceAtLeast(1)
    drawImage(
        image = image,
        srcOffset = IntOffset(column, inset),
        srcSize = IntSize(1, srcHeight),
        dstOffset = IntOffset(rect.left.roundToInt(), rect.top.roundToInt()),
        dstSize = IntSize(rect.width.roundToInt(), rect.height.roundToInt()),
        alpha = alpha,
        filterQuality = FilterQuality.Low,
    )
}

/**
 * 窗口头部以下那段：把起点图**最底部一行**像素铺成整块。卡片专用。
 *
 * 把卡片每一行压成一个像素（行平均）铺满窗口，出来是一张竖直渐变的模糊色
 * 卡——那正是"填充色"。现在只取一行：横向是卡片底边本身，纵向 1px 撑满，
 * 等于把下沿往下重复铺开，看起来是卡片被拽长了，而不是另画了一块颜色垫在
 * 它下面。底行整行保留（已由 [cornerFilled] 补成实色），两端圆角也拿到卡片
 * 自己的边缘色。
 */
/**
 * 卡片底部拉伸填充的范围：从卡片底边圆角的起点一直盖到窗口底边。
 *
 * 只从 content.bottom 开始铺时，卡片自己那两个底角的圆角弧线外侧、窗口
 * 圆角内侧那一小块（月牙/三角）不属于卡片层，填充又没伸上来，就露出后面
 * 的 live 首页/页面，看起来像缺了一角。把填充向上扩一个「缩放后的卡片
 * 圆角」垫在卡片底下：卡片自己的圆角仍画在填充上面，弧线外的缺口被同色
 * 底行填满。
 */
private fun morphCardCornerRadius(cardRadiusPx: Float, content: Rect, sourceWidth: Float): Float =
    if (sourceWidth > 0f) cardRadiusPx * (content.width / sourceWidth) else cardRadiusPx

private fun morphCardFootRect(
    hole: MorphHole,
    content: Rect,
    cardRadiusPx: Float,
    sourceWidth: Float,
): Rect {
    val corner = morphCardCornerRadius(cardRadiusPx, content, sourceWidth)
        .coerceAtMost(content.height * 0.5f)
    val top = (content.bottom - corner - 1f).coerceAtLeast(hole.rect.top)
    return Rect(hole.rect.left, top, hole.rect.right, hole.rect.bottom)
}

private fun DrawScope.drawFoot(strip: ImageBitmap, rect: Rect, alpha: Float) {
    if (alpha <= 0f || strip.width <= 0 || rect.width <= 0f || rect.height <= 0.5f) return
    // 采样行是整行、已把圆角外补成实色（[cornerFilled]），所以横向拉满窗口
    // 宽时两端带的是卡片自己的圆角边缘色，不会是透明。
    drawImage(
        image = strip,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(strip.width.coerceAtLeast(1), 1),
        dstOffset = IntOffset(rect.left.roundToInt(), rect.top.roundToInt()),
        dstSize = IntSize(rect.width.roundToInt(), rect.height.roundToInt()),
        alpha = alpha,
        filterQuality = FilterQuality.Low,
    )
}

/**
 * 把起点图四个圆角外侧的透明像素，用它自己那一行最靠边的实心像素铺平。
 *
 * 快照是卡片/图标自己那一层录制下来的，圆角以外是透明的。窗口放大时圆角会
 * 一路长到机身圆角（比起点图的大），那一圈多出来的地方就没有像素——二级
 * 页面从角里透出来，看起来正是"圆角没填充到取色"。iOS 的图标拉伸是同一个
 * 思路的反面：`resizableImage(withCapInsets:)` 让圆角保持原样、中间拉伸，
 * 图标的圆角区始终有它自己的颜色。这里不去变形内容，只把透明的地方补成
 * 该行边缘色——窗口的 squircle 决定了外形，补进去的颜色只会在圆角多出来
 * 的那一圈里露出来。
 *
 * 阈值取该行最大 alpha 的 94%：玻璃卡片整层可能是半透明的，写死 255 会
 * 一行都找不到边界。
 */
private fun cornerFilled(src: Bitmap): Bitmap? = runCatching {
    val w = src.width
    val h = src.height
    if (w <= 2 || h <= 2) return@runCatching null
    // HARDWARE 位图（GraphcisLayer 直接导出的那种）不能 copy 成可写位图，
    // 退回软画布再录一遍，颜色与像素位置都不变。
    val out = src.copy(Bitmap.Config.ARGB_8888, true) ?: runCatching {
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
            android.graphics.Canvas(it).drawBitmap(src, 0f, 0f, null)
        }
    }.getOrNull() ?: return@runCatching null
    // Same corner-fill decision per pixel as before, but one bulk getPixels /
    // setPixels instead of 2*h JNI round-trips (the old per-row path was very
    // costly for tall cards even after moving it off the UI thread).
    val pixels = IntArray(w * h)
    out.getPixels(pixels, 0, w, 0, 0, w, h)
    var changed = false
    for (y in 0 until h) {
        val base = y * w
        var maxA = 0
        for (x in 0 until w) {
            val a = pixels[base + x] ushr 24
            if (a > maxA) maxA = a
        }
        if (maxA <= 0) continue
        val threshold = maxA - (maxA shr 4)
        var l = 0
        while (l < w && (pixels[base + l] ushr 24) < threshold) l++
        if (l >= w) continue
        var r = w - 1
        while (r > l && (pixels[base + r] ushr 24) < threshold) r--
        if (l == 0 && r == w - 1) continue
        val leftColor = pixels[base + l] or (0xFF shl 24)
        val rightColor = pixels[base + r] or (0xFF shl 24)
        for (x in 0 until l) pixels[base + x] = leftColor
        for (x in r + 1 until w) pixels[base + x] = rightColor
        changed = true
    }
    if (!changed) {
        // 一个透明像素都没有（或不全是圆角）：原图就是最合适的。
        out.recycle()
        return@runCatching null
    }
    out.setPixels(pixels, 0, w, 0, 0, w, h)
    out
}.getOrNull()

/**
 * [cornerFilled] 的结果缓存。打开时录的那张快照，关闭时还是同一张对象：一次
 * 打开只该算一次。只留最近三张，够覆盖"退回后被下一次点击打断"的情形。
 */
private val CornerFillCache = object : java.util.LinkedHashMap<Bitmap, Bitmap?>(4, 0.75f, true) {
    override fun removeEldestEntry(
        eldest: MutableMap.MutableEntry<Bitmap, Bitmap?>,
    ): Boolean = size > 3
}

private fun filledCardFor(src: Bitmap): Bitmap? = synchronized(CornerFillCache) {
    if (CornerFillCache.containsKey(src)) {
        CornerFillCache[src]
    } else {
        cornerFilled(src).also { CornerFillCache[src] = it }
    }
}

/**
 * 保留原来两套填充纹理算法，只把它们降为颜色/底行来源：
 * 1. [cornerFilled] 把圆角外透明像素补成该行边缘实色 → artwork；
 * 2. [footRow] 取补完图的底边上那一条 → footStrip（Card 的拉伸底边）。
 * 真正的卡片/图标表面早已是 live RenderNode；这两个纹理绝不会作为落地卡面。
 * 在点击的同一帧按原路径从实际 graphicsLayer 截取，完成后通过
 * [MorphLiveSurface.setFillTexture] 交给 overlay。
 */
internal fun buildMorphFillTexture(src: Bitmap): MorphFillTexture {
    val filled = filledCardFor(src)
    val artwork = filled ?: src
    return MorphFillTexture(
        artwork = artwork.asImageBitmap(),
        footStrip = footRow(artwork),
    )
}

/**
 * 填充的采样源：起点图**底边那一行**颜色，整行保留。
 *
 * 只取一行：把卡片每一行压成一个像素（行平均）铺满窗口，出来就是一张竖直
 * 渐变的模糊色卡——那是用户一眼就看出来的"填充色"。一行则不然：横向还是
 * 起点图自己的颜色分布，纵向只有 1px 被撑开，读起来是它被往下扯长。
 *
 * 整行而不是中间那一段：两端的圆角处也有它自己的颜色（圆角边缘的高光/暗边，
 * 已由 [cornerFilled] 补成实色），裁掉再拉伸的话，窗口底部那两个角就只能
 * 拿到中间色，跟卡片的边缘对不上——也就是"圆角没取到色"。保留整行的代价
 * 只有 4·w 字节，横向拉满时纹理会被抽稀，抹平字迹的效果一样有。
 */
private fun footRow(bitmap: Bitmap): ImageBitmap? = runCatching {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 1 || h <= 1) return@runCatching null

    // 底边往上 7%：再往上会取到起点图里的文字行（拉伸后浮起一排被扯宽的字），
    // 而最底下那一两个像素又落在抗锯齿的收边上。
    val y = (h * 0.93f).roundToInt().coerceIn(0, h - 1)
    Bitmap.createBitmap(bitmap, 0, y, w, 1).asImageBitmap()
}.getOrNull()

/**
 * Exponent of the foot's travel, the reason a tile ends up *stretched*.
 *
 * The bottom edge covers far more ground than the head does — the tile's bottom
 * sits a quarter of the way down the screen, so its share of the move is more
 * than three times the head's — and running it a little behind the head is what
 * turns a rectangle that happens to get taller into a surface that is *pulled*
 * downwards. Just above 1 rather than 2: any larger and the first frames are a
 * widening strip rather than a stretch, because the head has already travelled
 * while the foot has barely left the tile.
 */
private const val MorphTileFootPower = 1.3f

/**
 * iOS home-screen feel: a critically damped spring, so the window travels fast,
 * decelerates hard into the corner and stops without a bounce. No overshoot is
 * deliberate — Apple's default zoom is overdamped, not springy.
 *
 * Opening gets its own, slightly softer rate: the window is being lifted rather
 * than thrown open, so it takes ~20% longer to settle while the close keeps its
 * original snap.
 *
 * The close was then asked to slow down as a whole, so its three clocks are
 * scaled together by the same factor (√stiffness ≈ 0.83, i.e. every one of them
 * runs ~20% longer). Scaling rather than retuning one of them is what keeps the
 * close's internal rhythm intact: the window is still fastest, the backdrop
 * still trails it, and the wallpaper is still the last thing to come to rest.
 */
private const val MorphOpenStiffness = 250f
private const val MorphCloseStiffness = 170f

/**
 * 全局速率换算成弹簧刚度。弹簧的固有频率是 √stiffness，想缩短到 1/speed 的
 * 时长就得把刚度乘 speed²；只乘一次会让曲线变硬而不是整体变快。
 */
private fun speedUpStiffness(base: Float): Float =
    base * WyuMotionSpeed * WyuMotionSpeed

private fun morphSpring(stiffness: Float, damping: Float = 1f) = spring<Float>(
    dampingRatio = damping,
    stiffness = stiffness,
    visibilityThreshold = 0.0005f,
)

/** The only two specs in the app: every icon, card and window shares them, so
 *  nothing can drift into its own curve. */
/**
 * The close is deliberately the one underdamped window spring: a window that
 * has travelled this far should carry its momentum into the landing instead of
 * stopping where it is aimed. The damping is tuned so the ride past the card
 * reads as a small proportional shrink past the target and a pull back through
 * it — one continuous motion, no separate bounce. Lower it for a bigger
 * rebound, raise it for a calmer landing.
 */
private const val MorphCloseDamping = 0.82f

// 三个弹簧都必须是 getter，不能是初始化时算好的常量。WyuMotion.speed 是
// 运行时可变的（adb settings 实时生效），刚度要在**取用那一刻**换算，改速率
// 才会立刻改变动画长度。写成顶层 val 的话，类初始化时 speed 还是 1，之后
// 无论怎么改都按 1 的刚度跑。
private val MorphOpenSpring: SpringSpec<Float>
    get() = morphSpring(speedUpStiffness(MorphOpenStiffness))
private val MorphCloseSpring: SpringSpec<Float>
    get() = morphSpring(
        speedUpStiffness(MorphCloseStiffness),
        damping = MorphCloseDamping,
    )

/**
 * The close is a two-stage ride: the brisk main spring above covers the travel
 * down to the last [MorphCloseTailHandoff] of the distance unchanged, then the
 * window is handed — value and velocity intact, no seam — to a much softer
 * underdamped spring that plays the landing ring: the shrink past the card and
 * the pull back. Splitting the stages is what lets the ring be slowed on its
 * own ([MorphTailStiffness]) without touching the shrink's curve.
 *
 * The hand-off fires *before* the crossing on purpose. At the crossing itself
 * the crisp main spring has almost no speed left ([MorphCloseDamping] is high),
 * and a tail spring handed that near-zero momentum cannot dip — the ring dies
 * at a couple of percent, invisible. Starting the hand-off while the window
 * still carries real speed gives the soft spring something to ring with; the
 * arriving speed is passed through [MorphTailVelocityKeep] (1.0 = exactly
 * continuous; anything else is a velocity step at the seam) to
 * land the dip at the wanted depth (amplitude ~ velocity ÷ ring frequency).
 */
private const val MorphCloseTailHandoff = 0.16f
private const val MorphTailStiffness = 90f
private const val MorphTailDamping = 0.68f
private const val MorphTailVelocityKeep = 1.0f

private val MorphCloseTailSpring: SpringSpec<Float>
    get() = morphSpring(
        speedUpStiffness(MorphTailStiffness),
        damping = MorphTailDamping,
    )

/**
 * The backdrop closes on its own, softer spring.
 *
 * The window and the card travel on [MorphCloseSpring] with a hand-off velocity,
 * so they are home quickly. The wallpaper and the icons on top of it keep
 * shrinking for a beat longer, and because they start from rest on a lower
 * stiffness they ease out instead of snapping — the close reads as the home
 * screen slowly settling back into place behind the window. The overlay is
 * swapped only after both springs have finished, so the final frame still
 * matches the live home exactly and nothing jumps when it comes off.
 *
 * The backdrop is underdamped, so on its way home it is carried very slightly
 * past its resting size and pulled back; the pop the eye reads comes from the
 * exiting window itself ([animateExit]'s tail ring), not from this layer.
 */
private const val MorphBackdropExitStiffness = 110f
private const val MorphBackdropExitDamping = 0.55f
private val MorphBackdropExitSpring = morphSpring(
    stiffness = speedUpStiffness(MorphBackdropExitStiffness),
    damping = MorphBackdropExitDamping,
)

/**
 * The wallpaper closes on a third clock, softer again than the backdrop's.
 *
 * Its own [Animatable] runs this spring, so the zoom is not bounded by the
 * window or by the icons: the card lands, the icons settle, and the wallpaper
 * is still easing out after both. That trailing shrink is the whole point — it
 * is what makes the home read as drifting back into place instead of snapping.
 * The wallpaper is the largest thing on screen, so the same rate reads as much
 * faster on it than on the icons; hence the extra softness.
 *
 * It is critically damped like everything else: the wallpaper is the frame the
 * whole screen sits in, and a frame that rings is a frame whose edges can be
 * seen moving. The elasticity of the close lives on the exiting window itself
 * ([animateExit]'s tail ring), not on any home layer.
 */
private const val MorphWallpaperExitStiffness = 70f
private val MorphWallpaperExitSpring = morphSpring(speedUpStiffness(MorphWallpaperExitStiffness))

/**
 * Hand-off speed every close starts with, in progress units per second.
 *
 * The normal close used to start from a standstill while a close that
 * interrupted an open inherited that open's velocity, so the two exits felt
 * different: the interrupted one kicked off fast and swooped, the deliberate
 * one crawled away from zero. This constant is applied to *both*, so the close
 * always leaves at the same speed — the interrupted close's speed — no matter
 * how it was started. It is the only knob for close pacing.
 *
 * Scaled with the close's stiffness (√stiffness ratio = 0.83): the hand-off is
 * what the spring is given *on top of* its own start, so leaving it at the old
 * value while softening the springs would have made the window lurch away and
 * then crawl. Keeping it proportional is what makes the whole close read as the
 * same gesture, just played slower.
 */
private val MorphExitVelocity: Float get() = 3.0f * WyuMotionSpeed

/**
 * How long a return takes to stand down when a home tab switch begins under it.
 * Long enough to read as a fade rather than a cut, short enough that the window
 * is gone while the pager is still travelling — nothing of the leaving page may
 * be left over the page that is arriving.
 */
private const val YieldFadeMillis = 110

/**
 * 落地那一刻不再给 overlay 留一段"淡出"。
 *
 * 原来这里会让 landed 的窗口再花几十毫秒淡出，本意是让卡片的投影（快照里
 * 没有，它画在卡片外面）渐显。但源槽在落地帧就已经交回 live 元素了，淡出
 * 的每一帧里同一块位置上都同时有"快照"和"live"两份内容：快照是打开那一瞬
 * 录的（可能还是按下态），底色、边缘、抗锯齿都和 live 差一点点，两层半透明
 * 叠起来就是一眼可见的重影。宁可让投影跟着硬切的那一帧一起出现，也不要这
 * 段双影：交回源槽后窗口立刻停画（[CardReturnOverlay] 的 handingOff），
 * 窗口里露出的就是 live 元素本身，overlay 下一帧直接卸掉。
 */

/**
 * The one way a window opens.
 *
 * Opening and closing are deliberately separate entry points — see
 * [animateExit]. Never start a close through this function.
 */
private suspend fun Animatable<Float, AnimationVector1D>.animateOpen(
    target: Float,
    onProgress: (Float) -> Unit = {},
) {
    animateMorphBySpring(
        target = target,
        spec = MorphOpenSpring,
        onProgress = onProgress,
    )
}

/**
 * The one way a window closes — the back gesture, the tap on the backdrop and
 * the reversal of an interrupted open all come through here.
 *
 * The close is a two-stage ride on one continuous line of motion: the main
 * spring ([MorphCloseSpring]) covers the travel and hands off — value and
 * velocity intact, no seam — to the soft tail spring ([MorphCloseTailSpring])
 * that plays the landing ring. Both stages start with the same hand-off
 * velocity floor, so the exits cannot drift apart again as the constants are
 * retuned. Anything that needs to close the window must call this, not
 * [animateOpen].
 */
private suspend fun Animatable<Float, AnimationVector1D>.animateExit(
    target: Float,
    onProgress: (Float) -> Unit = {},
) {
    onProgress(value)
    if (abs(target - value) <= 0.001f) {
        snapTo(target)
        onProgress(target)
        return
    }
    // Point the hand-off the way the window has to travel; the extra velocity
    // also feeds the landing overshoot, so it is sized for a brisk launch, not
    // for the ring on its own.
    val direction = if (target >= value) 1f else -1f
    val span = abs(target - value)
    // Short travel gets quadratically less launch: an interrupted open is
    // already partway home, and the user is braking, not launching — throwing
    // the full 3.0 at it turns the reversal into a jolt that reads as the
    // page mask "suddenly shrinking and sliding right". A full-span close
    // (span = 1) keeps exactly [MorphExitVelocity], so the deliberate back
    // gesture is untouched.
    val launch = MorphExitVelocity * span * span
    // Stage one: the brisk approach, cut the moment the ring's share of the
    // distance is all that is left. The live velocity must be captured inside
    // the frame callback, *before* the job is cancelled: ending an animation
    // wipes the Animatable's velocity to zero (Animatable.endAnimation resets
    // the internal state's velocity vector even on cancellation), so reading
    // it after join() always returns 0 and the tail spring would launch from
    // a standstill — the visible stall at the seam.
    var handoffVelocity = 0f
    coroutineScope {
        var job: kotlinx.coroutines.Job? = null
        job = launch {
            animateTo(target, MorphCloseSpring, initialVelocity = launch * direction) {
                handoffVelocity = velocity
                onProgress(this.value)
                if ((target - this.value) * direction <= span * MorphCloseTailHandoff) {
                    job?.cancel()
                }
            }
        }
        job.join()
    }
    // Belt and braces: if the hand-off somehow fired on a frame whose velocity
    // had not been reported yet, still give the tail spring a launch that
    // reads as carried momentum rather than a stop.
    if (abs(handoffVelocity) < 0.05f) {
        handoffVelocity = launch * direction * 0.6f
    }
    // Stage two: the landing. The soft underdamped spring carries the handed-off
    // speed (scaled so the softer ride rings at the wanted depth)
    // past the card and back — one slow, continuous ring.
    animateTo(target, MorphCloseTailSpring, initialVelocity = handoffVelocity * MorphTailVelocityKeep) {
        onProgress(this.value)
    }
    snapTo(target)
    onProgress(target)
}

/**
 * Compose keeps the velocity of a running spring, so a reversal still turns
 * smoothly; [entryVelocity] additionally guarantees a floor for the speed the
 * animation leaves with, which is what makes a deliberate close start as briskly
 * as one that interrupted an open.
 */
private suspend fun Animatable<Float, AnimationVector1D>.animateMorphBySpring(
    target: Float,
    spec: SpringSpec<Float>,
    onProgress: (Float) -> Unit,
    entryVelocity: Float = 0f,
) {
    onProgress(value)
    if (abs(target - value) <= 0.001f) {
        snapTo(target)
        onProgress(target)
        return
    }
    // Point the hand-off the way the window has to travel. On the underdamped
    // close spring the extra velocity also feeds the landing overshoot, so it
    // is sized for a brisk launch, not for the bounce on its own.
    val direction = if (target >= value) 1f else -1f
    animateTo(target, spec, initialVelocity = entryVelocity * direction) {
        onProgress(this.value)
    }
    snapTo(target)
    onProgress(target)
}

private fun smoothstep(edge0: Float, edge1: Float, value: Float): Float {
    val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

@Composable
private fun rememberViewLocation(): IntArray {
    val view = LocalView.current
    return remember(view) { IntArray(2).also(view::getLocationOnScreen) }
}

/**
 * The physical display corner radius, so full-screen containers match the device
 * body. The sheets and this morph share one reader, so a card lands on exactly
 * the corner the page behind it wears.
 */
@Composable
private fun rememberScreenCornerRadiusPx(): Float = rememberDisplayCornerPx()

@Composable
private fun rememberStartBounds(snapshot: SharedCardSnapshot): Rect = remember(snapshot) {
    Rect(
        snapshot.bounds.left.toFloat(),
        snapshot.bounds.top.toFloat(),
        snapshot.bounds.right.toFloat(),
        snapshot.bounds.bottom.toFloat(),
    )
}

/**
 * The window silhouette, on Miuix's continuous-corner squircle rather than a
 * plain arc: the same shape the glass cards use, so a card opening into its
 * page and an icon opening into its page share one corner language. The radius
 * is a plain float so the morph can interpolate it every frame.
 */
private fun DrawScope.squirclePath(rect: Rect, radius: Float): Path {
    if (rect.width <= 0f || rect.height <= 0f) return Path()
    val limit = min(rect.width, rect.height) / 2f
    val clamped = radius.coerceIn(0f, limit)
    // A zero radius has no corners to smooth.
    if (clamped < 0.5f) {
        return Path().apply { addRect(rect) }
    }
    // A radius that reaches half the short side is a circle (a round top bar
    // button); a squircle there would read as a rounded square instead.
    if (clamped >= limit - 0.5f) {
        return Path().apply {
            addRoundRect(RoundRect(rect, CornerRadius(clamped, clamped)))
        }
    }
    val outline = ContinuousRoundedRectangle(clamped.toDp())
        .createOutline(Size(rect.width, rect.height), layoutDirection, this)
    val path = when (outline) {
        is Outline.Generic -> Path().apply { addPath(outline.path) }
        is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
        is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
    }
    path.translate(Offset(rect.left, rect.top))
    return path
}

/** Maps the whole image onto the whole screen, so the sharp and blurred copies align exactly. */
private fun DrawScope.drawImageStretched(image: ImageBitmap, alpha: Float = 1f) {
    drawImage(
        image = image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        alpha = alpha,
        filterQuality = FilterQuality.Medium,
    )
}

private fun DrawScope.drawImageIntoRect(image: ImageBitmap, rect: Rect, alpha: Float) {
    if (alpha <= 0f || rect.width <= 0f || rect.height <= 0f) return
    drawImage(
        image = image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset(rect.left.roundToInt(), rect.top.roundToInt()),
        dstSize = IntSize(rect.width.roundToInt(), rect.height.roundToInt()),
        alpha = alpha,
        filterQuality = FilterQuality.Medium,
    )
}

/**
 * The tile's artwork, hung from the middle of the window's top edge and drawn to
 * exactly its width.
 *
 * The window is already taller than the tile from the first frame — it is a
 * stretch, not a zoom — so the artwork cannot cover it and is not asked to: it
 * fills the *head*, at its own aspect, while [drawFoot] carries the tile's own
 * bottom row down into the rest of the window. Filling the width is why the scale
 * needs no constant: it is whatever makes the bitmap meet the hole's sides, so
 * the very first frame is the tile pixel for pixel and nothing is ever squeezed.
 */
private fun tileContentRect(window: Rect, contentWidth: Float, contentHeight: Float): Rect {
    if (contentWidth <= 0f || window.width <= 0f) return window
    val grow = window.width / contentWidth
    val halfWidth = contentWidth * grow / 2f
    val centerX = window.center.x
    return Rect(
        centerX - halfWidth,
        window.top,
        centerX + halfWidth,
        window.top + contentHeight * grow,
    )
}

/**
 * Draw the real card/icon RenderNode into [rect]. This is the live shared
 * element: the source composable records its current display list into the
 * same Activity-owned GraphicsLayer on every draw; the morph only replays it
 * scaled, never a `toImageBitmap` sample taken on finger-up.
 */
private fun DrawScope.drawLiveSurface(surface: MorphLiveSurface, rect: Rect) {
    val layer = surface.layer
    // Observe source recordings from inside this draw scope.
    @Suppress("UNUSED_VARIABLE") val revision = surface.revision
    if (layer.isReleased || rect.width <= 0f || rect.height <= 0f) return
    val sw = layer.size.width.toFloat()
    val sh = layer.size.height.toFloat()
    if (sw <= 0f || sh <= 0f) return
    withTransform({
        translate(rect.left, rect.top)
        scale(rect.width / sw, rect.height / sh, pivot = Offset.Zero)
    }) {
        drawLayer(layer)
    }
}

/** Draw the live RenderNode with a real layer alpha. Used only while the opening
 *  source fades into the live destination page: drawing the opaque layer over a
 *  scaled page screenshot made More/tool pages look soft until they snapped
 *  sharp on finish. Keeping the destination live underneath avoids that. */
private fun DrawScope.drawLiveSurfaceAlpha(surface: MorphLiveSurface, rect: Rect, alpha: Float) {
    if (alpha <= 0.001f || rect.width <= 0f || rect.height <= 0f) return
    if (alpha >= 0.999f) {
        drawLiveSurface(surface, rect)
        return
    }
    val bounds = Rect(rect.left, rect.top, rect.right, rect.bottom)
    drawContext.canvas.saveLayer(bounds, Paint().apply { this.alpha = alpha })
    try {
        drawLiveSurface(surface, rect)
    } finally {
        drawContext.canvas.restore()
    }
}

/**
 * The short-lived stretch behind/outside the live card: a solid for Card or
 * the icon's own top-to-bottom gradient for Tile. These are the real surface
 * colours passed by the source composable, not pixels sampled from its bitmap.
 */
private fun DrawScope.drawMorphSurfaceFill(rect: Rect, colors: List<Color>, alpha: Float = 1f) {
    if (alpha <= 0f || rect.width <= 0f || rect.height <= 0f || colors.isEmpty()) return
    val topLeft = Offset(rect.left, rect.top)
    val size = Size(rect.width, rect.height)
    if (colors.size >= 2) {
        drawRect(
            brush = Brush.linearGradient(
                colors = colors,
                start = topLeft,
                end = Offset(rect.right, rect.bottom),
            ),
            topLeft = topLeft,
            size = size,
            alpha = alpha,
        )
    } else {
        drawRect(color = colors[0], topLeft = topLeft, size = size, alpha = alpha)
    }
}

internal data class MorphHole(val rect: Rect, val radius: Float)

/**
 * 圆角从「起点图自己的」过渡到「机身圆角」的区间。
 *
 * 起步留一段空档（窗口还是卡片/图标本身时，圆角必须原样），后半程一路顶到
 * 机身值，p = 1 时正好相等。曲线用 smoothstep，两端导数为 0，所以圆角的生长
 * 不会有起停的顿挫，也不会在最后一帧"啪"地跳到最后的值。
 */
private const val MorphCornerGrowStart = 0.22f
private const val MorphCornerGrowEnd = 1f

private fun morphHole(
    progress: Float,
    start: Rect,
    width: Float,
    height: Float,
    startRadius: Float,
    screenRadius: Float,
    style: WyuMorphStyle,
    /** The close spring is underdamped, so the exit fraction rides past 1: the
     *  hole must extrapolate below the card's rect instead of clamping to it,
     *  or the rebound would be swallowed into a held last frame. */
    allowOvershoot: Boolean = false,
): MorphHole {
    val p = if (allowOvershoot) progress else progress.coerceIn(0f, 1f)

    // The close's overshoot: the spring rides the window past the card, so
    // past p = 0 the hole shrinks *proportionally* about the card's own centre
    // — every edge and the radius by the same factor — instead of being
    // squeezed edge-by-edge toward the screen edges, which would squash the
    // shape and read as a wobble rather than a rebound.
    if (p < 0f) {
        val scale = (1f + p).coerceAtLeast(0.05f)
        val halfWidth = start.width * scale / 2f
        val halfHeight = start.height * scale / 2f
        return MorphHole(
            Rect(
                start.center.x - halfWidth,
                start.center.y - halfHeight,
                start.center.x + halfWidth,
                start.center.y + halfHeight,
            ),
            startRadius * scale,
        )
    }

    // 卡片与 Tile 走同一套一镜到底几何：顶边先行上扫、底边拖后
    // （[MorphTileFootPower]），窗口从卡片出发向上扩展，表面列填充铺满。
    // 两者共用一个分支——卡片只比 Tile 大，动法完全一致。
    //
    // Every edge leaves on the spring's own progress — the head and both sides
    // together, the foot a touch behind ([MorphTileFootPower]) — so the window is
    // never a square being zoomed: it is the tile's own rect opening, taller than
    // it is wide from the first frame onwards. No square stage, no growth spurt
    // halfway in, just the shape deforming for the whole move.
    val left = lerp(start.left, 0f, p)
    val right = lerp(start.right, width, p)
    val top = lerp(start.top, 0f, p)
    val bottom = lerp(start.bottom, height, p.pow(MorphTileFootPower))
    val run = right - left
    val scale = if (start.width > 0f) run / start.width else 1f

    // 圆角：起点是卡片/图标自己的圆角（第一帧必须与它像素对得上），随窗口
    // 张开一路长到机身圆角——铺满屏幕的那一帧要**正好**等于机身值，否则二级
    // 页面四角比系统窗口更方，交接那一下会看见角跳一下。
    //
    // 只按宽度等比缩放是不够的：卡片本来就接近满宽，scale 从 1 只长到 1.08，
    // 圆角永远到不了机身值（本机 84px → 105px）。所以在等比值后面接一条
    // 向 cap 逼近的曲线，p = 1 时精确落在 cap；Tile 的缩放比大得多，等比值
    // 早就顶到 cap，这条曲线对它几乎不出力，只是让卡片也长到机身值。
    val cap = if (screenRadius > 0f) screenRadius else startRadius * scale
    val artRadius = min(startRadius * scale, cap)
    val radius = artRadius +
        (cap - artRadius) * smoothstep(MorphCornerGrowStart, MorphCornerGrowEnd, p)

    return MorphHole(Rect(left, top, right, bottom), radius)
}

/**
 * 页面自己的遮罩：窗口里那块「起点的形状」。
 *
 * 窗口只负责它自己的四条边；页面不跟着窗口一起被拉伸。页面按窗口宽度等比
 * 缩小（cover，取宽高比较大者）、顶边钉在窗口顶边上，所以窗口刚出现时里面
 * 就是页面顶部与起点同比例的那一块——图标是个正方形，卡片是它自己的宽扁
 * 矩形，比例由起点自动决定。之后窗口变大，缩放系数跟着涨，那一块等比放大，
 * 页面越来越多地被露出来；窗口铺满屏幕时缩放回到 1，页面就是它本来的样子。
 *
 * 取两个比例的较大值（cover）：窗口越瘦高，等比缩小的页面在宽度上会超出
 * 窗口，超出的部分由窗口自己裁掉——宁可裁掉两侧，也不能让窗口底部露白。
 */
internal data class PageMask(val scale: Float, val x: Float, val y: Float)

internal fun pageMask(
    width: Float,
    height: Float,
    progress: Float,
    start: Rect,
    startRadius: Float,
    screenRadius: Float,
    style: WyuMorphStyle,
): PageMask? {
    if (width <= 0f || height <= 0f) return null
    // Landed: the page is simply itself. Returning a scale here would leave a
    // one-frame seam the moment the overlay hands the screen over.
    if (progress >= 0.9995f) return null
    val hole = morphHole(
        progress = progress,
        start = start,
        width = width,
        height = height,
        startRadius = startRadius,
        screenRadius = screenRadius,
        style = WyuMorphStyle.Tile,
    )
    return maskFor(hole, width, height)
}

private fun maskFor(hole: MorphHole, width: Float, height: Float): PageMask {
    val scale = kotlin.math.max(hole.rect.width / width, hole.rect.height / height)
        .coerceIn(0.0001f, 1f)
    return PageMask(
        scale = scale,
        x = hole.rect.center.x - width * scale / 2f,
        y = hole.rect.top,
    )
}

/** [pageMask] for the opening that is on screen right now. Read only where a
 *  state read is allowed to schedule a redraw (a graphics layer). */
internal fun activePageMask(width: Float, height: Float): PageMask? {
    val start = WyuMorphPageState.morphStartRect ?: return null
    val progress = WyuMorphPageState.morphWindowProgress
    val mask = pageMask(
        width = width,
        height = height,
        progress = progress,
        start = start,
        startRadius = WyuMorphPageState.morphStartRadius,
        screenRadius = WyuMorphPageState.morphScreenRadius,
        style = WyuMorphPageState.morphStyle,
    )
    return mask
}

/** The page snapshot, drawn as the page itself would be under [mask].
 *
 *  [alpha] exists for the hand-over at the end of a close: the window holds one
 *  copy of the page and, once it is down to the card, hands it to the card's own
 *  filling. Both at full strength at once is two different pictures inside one
 *  window — the "mask jumped and slid" the eye reads as a misaligned overlay. */
private fun DrawScope.drawPageInMask(
    image: ImageBitmap,
    mask: PageMask?,
    alpha: Float = 1f,
    /** The mask the page was wearing in the frame this snapshot was recorded.
     *
     *  The snapshot is recorded through the NavHost, which draws the page
     *  *inside* its own mask — so the shrink and the offset are already baked
     *  into the pixels. Applying the current mask on top scales it a second
     *  time: the window holds a doubly shrunk page that covers only part of
     *  itself, and the earlier the opening is interrupted (the smaller the
     *  window, the smaller that first shrink) the more violent the jump looks.
     *  That is exactly the "mask suddenly shrinks and slides" on a reverse.
     *
     *  Only the difference between the two masks is applied here, so the
     *  snapshot leaves the page's geometry alone and simply rides the window.
     *  A capture taken with no mask (a normal close) passes `null` and gets the
     *  plain mask back. */
    capture: PageMask? = null,
) {
    if (alpha <= 0.001f) return
    if (mask == null) {
        drawImageStretched(image, alpha)
        return
    }
    // capture = A·p + a, target = B·p + b  =>  q -> (B/A)(q - a) + b
    val baked = capture ?: PageMask(1f, 0f, 0f)
    val k = if (baked.scale > 0.0001f) mask.scale / baked.scale else mask.scale
    withTransform({
        translate(mask.x - k * baked.x, mask.y - k * baked.y)
        scale(k, k, pivot = Offset.Zero)
    }) {
        drawImageStretched(image, alpha)
    }
}

/**
 * Stage 2: each [MorphSession] owns one of these backdrop tracks. The travel
 * clock shrinks the home icons/cards, the wallpaper clock zooms the wallpaper
 * behind them; both are private `Animatable`s driven by a private channel job
 * in the Activity scope. A newer session is seeded from the values currently on
 * screen and then evolves independently. An older/retiring session keeps its
 * own values and animations to completion, so no finish, interrupt or preempt
 * can retarget or cancel somebody else's motion.
 *
 * The clocks stay separate so the wallpaper remains the slowest layer, and only
 * the icons are allowed to overshoot on the way home.
 */
internal class MorphBackdropTrack(
    initialTravel: Float = 0f,
    initialWallpaper: Float = 0f,
) {
    /** 0 = home at rest, 1 = fully pulled in. 每个 session 自己持有这两个值；
     *  新窗口从交接时屏幕上的值开始，旧窗口继续用自己的值，互不改写。 */
    val travel = Animatable(initialTravel)
    val wallpaper = Animatable(initialWallpaper)
    private var driverJob: Job? = null

    private enum class Command(val target: Float) { OPEN(1f), CLOSE(0f) }

    // CONFLATED is what makes a quick container switch a single turn instead
    // of two animations: BACK posts CLOSE and the very next tap posts OPEN
    // before the clock has gone anywhere, so CLOSE is dropped entirely and the
    // three values simply reverse from the pull that is on screen. Even when
    // CLOSE has already been running for a while, OPEN takes over at the exact
    // current value — no trip back to the resting zoom, no fresh 0 -> 1 replay.
    private val commands = Channel<Command>(Channel.CONFLATED)
    private var lastCommand: Command? = null

    fun open() = send(Command.OPEN)
    fun close() = send(Command.CLOSE)

    private fun send(command: Command) {
        if (lastCommand == command) return
        lastCommand = command
        commands.trySend(command)
    }

    /** Starts this session's private animation driver. The driver is parented
     *  to the Activity scope, never to the window composable: a preempt removes
     *  that composable while this window's close must keep moving. */
    fun launch(scope: CoroutineScope) {
        if (driverJob?.isActive == true) return
        driverJob = scope.launch { runIn(this) }
    }

    fun dispose() {
        driverJob?.cancel()
        driverJob = null
    }

    fun isDisposed(): Boolean = driverJob?.isActive != true

    /**
     * A session's private driver runs in the Activity scope, not in its
     * overlay. Animatable needs a MonotonicFrameClock from a composition scope;
     * parenting it to the Activity also means removing/converting an overlay on
     * finish, interrupt or preempt never cancels this clock halfway.
     */
    suspend fun runIn(scope: CoroutineScope) {
        while (true) {
            val command = commands.receive()
            // A fresh animateTo takes each Animatable over at its current
            // value. Nothing is stopped and nothing is snapped.
            scope.launch { retarget(command) }
        }
    }

    private suspend fun retarget(command: Command) {
        val travelSpec: SpringSpec<Float>
        val wallpaperSpec: SpringSpec<Float>
        if (command == Command.OPEN) {
            travelSpec = morphSpring(speedUpStiffness(MorphBackdropOpenStiffness))
            wallpaperSpec = morphSpring(speedUpStiffness(MorphWallpaperOpenStiffness))
        } else {
            travelSpec = MorphBackdropExitSpring
            wallpaperSpec = MorphWallpaperExitSpring
        }
        val target = command.target
        coroutineScope {
            launch { travel.animateTo(target, travelSpec, initialVelocity = turnedVelocity(travel, target)) }
            launch { wallpaper.animateTo(target, wallpaperSpec, initialVelocity = turnedVelocity(wallpaper, target)) }
        }
    }

    /**
     * Keep the speed the spring was running at, but point it at the new target
     * in the very first frame. A plain spring hand-off would coast a little in
     * the old direction before turning, which reads as a stall; starting from
     * rest reads as a restart. This gives an immediate, continuous reversal.
     */
    private fun turnedVelocity(
        animatable: Animatable<Float, AnimationVector1D>,
        target: Float,
    ): Float {
        val direction = if (target >= animatable.value) 1f else -1f
        return direction * min(abs(animatable.velocityVector.value), MorphRetargetMaxSpeed)
    }

    /**
     * Hold a closing window up until the shared clocks are truly home, so the
     * overlay never comes off one frame before the live home matches it.
     *
     * The wallpaper is the slowest clock ([MorphWallpaperExitStiffness]) and a
     * critically damped spring only crawls through its tail: it needs about a
     * second to reach the 0.002 threshold, not the few hundred milliseconds
     * this used to allow. Timing out first cut the last few percent of the
     * zoom and part of the icon rebound off with a visible jump.
     *
     * Still bounded so a slow frame clock can never keep the overlay / its
     * BackHandler alive forever. This is this session's own clock: a newer
     * session cannot retarget it.
     */
    suspend fun awaitAtRest(timeoutMillis: Long = MorphSettleTimeoutMillis) {
        withTimeoutOrNull(timeoutMillis) {
            snapshotFlow {
                maxOf(abs(travel.value), abs(wallpaper.value))
            }.first { it <= 0.002f }
        }
    }

    /** Waits for this session's own last target (OPEN or CLOSE), not for any
     *  other window's clocks. Used only to release its private driver safely. */
    suspend fun awaitIdle(timeoutMillis: Long = MorphSettleTimeoutMillis) {
        withTimeoutOrNull(timeoutMillis) {
            snapshotFlow {
                val command = lastCommand
                val atHome = maxOf(abs(travel.value), abs(wallpaper.value)) <= 0.002f
                val atOpen = maxOf(abs(1f - travel.value), abs(1f - wallpaper.value)) <= 0.002f
                command == null || (command == Command.OPEN && atOpen) ||
                    (command == Command.CLOSE && atHome)
            }.first { it }
        }
    }
}

/** One independently animated morph. The window owns its own spring
 *  Animatable; this handle adds the stable identity and the private backdrop
 *  clocks that survive when the opening overlay is converted into a return. */
internal class MorphSession(
    val id: Long,
    val backdrop: MorphBackdropTrack,
)

private val MorphRetargetMaxSpeed: Float get() = 3f * WyuMotionSpeed

/** Upper bound on [MorphBackdropTrack.awaitAtRest]/[MorphBackdropTrack.awaitIdle].
 *  The slower default (0.9x) needs a little longer, and the margin covers a
 *  slow frame clock. Every timeout is per-session, never a handoff to another. */
private const val MorphSettleTimeoutMillis = 1800L

/** 调试用的慢速（wyu_motion_speed < 1）要把等待时限同比放大，否则时钟还没
 *  到静止就超时收尾，live 首页会从半途直接跳回静止。 */
private fun homeBackdropSettleTimeout(): Long =
    (MorphSettleTimeoutMillis / WyuMotionSpeed.coerceAtLeast(0.05f)).toLong()

/** Opening rates of the two independent clocks. Both are softer than the
 *  window (250) so the depth still trails the card; the wallpaper is the
 *  slowest, keeping the rhythm of the close. */
private const val MorphBackdropOpenStiffness = 110f
private const val MorphWallpaperOpenStiffness = 70f

/**
 * The middle layer of the morph, split the way iOS splits it: the wallpaper
 * moves towards the viewer while everything drawn on top of it — icons, cards,
 * bars — pulls back towards the centre and shrinks. Both captures come from the
 * same frame, so the two layers stay registered pixel for pixel.
 *
 * Everything is read in the draw phase: frames redraw without recomposing
 * and no bitmap is ever rebuilt.
 */
@Composable
private fun MorphBackdrop(
    wallpaper: ImageBitmap?,
    content: ImageBitmap?,
    strength: () -> Float,
    modifier: Modifier = Modifier,
    motionStrength: () -> Float = strength,
    wallpaperStrength: (() -> Float)? = null,
) {
    val surface = WyuColorScheme.current.surface
    Canvas(
        modifier.fillMaxSize(),
    ) {
        if (wallpaper == null && content == null) {
            drawRect(surface)
            return@Canvas
        }
        // [motionStrength] carries the travel and may run on a different clock
        // than the window. The wallpaper may take its own curve on top of that — the close uses
        // one whose speed decays exponentially, so it pulls away fastest at the
        // very start and then keeps easing for the rest of the move.
        val travel = motionStrength()
        drawMorphBackdropContent(
            wallpaper = wallpaper,
            content = content,
            surface = surface,
            pull = travel,
            wallpaperPull = wallpaperStrength?.invoke() ?: travel,
        )
    }
}

private fun DrawScope.drawMorphBackdropContent(
    wallpaper: ImageBitmap?,
    content: ImageBitmap?,
    surface: Color,
    pull: Float,
    wallpaperPull: Float = pull,
) {
    // Wallpaper: it is the frame, so zooming it never exposes an edge. The
    // window edge is the only hand-over — no alpha crossfade, because a fading
    // capture would show the page *outside* the window and leave a soft border
    // around it. The rim simply shrinks to nothing as the window reaches the
    // screen.
    if (wallpaper != null) {
        val zoom = 1f + MorphWallpaperZoom * wallpaperPull
        val halfWidth = size.width * zoom / 2f
        val halfHeight = size.height * zoom / 2f
        drawImageIntoRect(
            image = wallpaper,
            rect = Rect(
                left = size.width / 2f - halfWidth,
                top = size.height / 2f - halfHeight,
                right = size.width / 2f + halfWidth,
                bottom = size.height / 2f + halfHeight,
            ),
            alpha = 1f,
        )
    } else {
        drawRect(surface)
    }
    // Content: everything that sits on the wallpaper. It recedes instead — a
    // slight pull towards the centre plus a fade, so home reads as one surface
    // sinking behind the window rather than a stack of moving pieces.
    if (content != null) {
        val contentAlpha = 1f - smoothstep(MorphContentFadeStart, MorphContentFadeEnd, pull)
        if (contentAlpha > 0.001f) {
            val scale = 1f - MorphContentShrink * pull
            withTransform({ scale(scale, scale, pivot = center) }) {
                drawImageIntoRect(content, Rect(Offset.Zero, size), contentAlpha)
            }
        }
    }
}

/**
 * From here on the window is visually the live page: the artwork and the foot
 * band ([MorphCardContentFadeEnd] / [MorphCardFootFadeEnd]) are gone, and the
 * hole already covers most of the screen.
 *
 * A critically damped spring crawls through its last ~15% for a few hundred
 * milliseconds before it reaches the visibility threshold, and keeping the
 * full-screen press blocker until [CardMorphOverlay] detaches made every tap
 * inside the container feel dead for that whole tail. Handing hit-testing over
 * lets buttons, drags and scrolls answer while the spring is still finishing;
 * the animation itself is untouched.
 *
 * It has to wait until the page's mask ([pageMask]) is all but home, though.
 * The mask scales the page about its own top-left for the whole opening, while
 * hit-testing keeps using the unscaled layout — a press at 0.85 would land
 * roughly a tenth of the screen away from what the user is pointing at. By
 * 0.985 the scale differs from 1 by about a percent, which is under a finger.
 */
private const val MorphInteractiveFrom = 0.985f

/** Maximum wait at the current opening frame for the on-demand exit snapshot.
 *  Normally one drawn frame; keeps a failed capture from wedging the reverse. */
private const val ExitSnapshotWaitMillis = 180L


/**
 * Opens the card into the page: the card preview stretches with the growing
 * rounded window and dissolves into the destination underneath it, while the
 * home backdrop recedes, blurs and finally hands over to the page.
 */
@Composable
internal fun CardMorphOverlay(
    snapshot: SharedCardSnapshot,
    session: MorphSession,
    home: SharedHomeLayers,
    page: Bitmap?,
    /** The mask baked into [page]'s pixels, recorded on the same frame as it.
     *  Compensating with anything else puts the page in the wrong place. */
    pageMask: PageMask?,
    cancelRequested: Boolean,
    style: WyuMorphStyle,
    /** Where the window is heading; the page mask only wears the page whose
     *  route matches, so the rest of the stack keeps its own geometry. */
    route: String,
    modifier: Modifier = Modifier,
    /** BACK interrupted this opening and the page has already left the host:
     *  the live home is on screen underneath again, so the captured home
     *  backdrop is dropped for the reverse move and the real home shows
     *  around the shrinking window instead. */
    liveBackground: Boolean = false,
    onCovered: () -> Unit,
    onFinished: () -> Unit,
    onCancelled: () -> Unit,
    /** The reverse has landed on the source slot and the overlay is about to
     *  dissolve: the slot (and its title) may go back to the live element. */
    onHandedOff: () -> Unit = {},
) {
    val backdrop = session.backdrop
    val expand = remember(snapshot, home) { Animatable(0f) }
    // A preempt removes this overlay outright, so it never needs a generation
    // guard.
    // 反向（BACK 打断打开）时，home 已经回到 NavHost 里 live 可见：把本
    // session 的 backdrop 时钟发布给首页，让壁纸缩放、内容收拢/淡入与回弹
    // 由真实首页自己画（与正常返回同一套视觉，不再需要捕获位图）。
    LaunchedEffect(session.id, cancelRequested) {
        if (!cancelRequested) return@LaunchedEffect
        WyuMorphPageState.claimHomeBackdrop(session.id)
        try {
            snapshotFlow { backdrop.travel.value to backdrop.wallpaper.value }
                .collect { (travel, wallpaper) ->
                    WyuMorphPageState.publishHomeBackdrop(session.id, travel, wallpaper)
                }
        } finally {
            WyuMorphPageState.releaseHomeBackdrop(session.id)
        }
    }
    // Survives effect restarts, so a reversal never re-runs the navigation step.
    val started = remember(snapshot, home) { booleanArrayOf(false) }
    // Live shared element: the real card records its RenderNode into this
    // persistent surface every draw. Nothing is sampled from a release frame.
    val wallpaperImage = remember(home.wallpaper) { home.wallpaper.asImageBitmap() }
    val contentImage = remember(home.content) { home.content.asImageBitmap() }
    val pageImage = remember(page) { page?.asImageBitmap() }
    val start = rememberStartBounds(snapshot)
    val screenRadius = rememberScreenCornerRadiusPx()
    // The cancelled morph stays up until the page has left the host; once the
    // reverse animation has landed it must no longer swallow touches, so the
    // home is usable on the very next frame even while the overlay is fading out.
    var landed by remember(snapshot) { mutableStateOf(false) }
    // 交回源槽之后窗口不再绘制：live 元素已经在同一块位置上了，再画一份快照
    // 就是重影（原因见 [MorphArtworkReturnAlpha] 上方的说明）。
    var handingOff by remember(snapshot) { mutableStateOf(false) }
    // Latched once the open window has become the live page. Written from the
    // spring's progress callback, so it costs exactly one recomposition (not
    // one per frame) and never flips back if the spring settles unevenly.
    var interactive by remember(snapshot, home) { mutableStateOf(false) }
    // Detaching twice would run the cancel clean-up twice, so the two places
    // that can end this window share one guard.
    val ended = remember(snapshot) { booleanArrayOf(false) }
    fun endOnce() {
        if (ended[0]) return
        ended[0] = true
        onCancelled()
    }
    // The page has to know where the window is growing from *before* the first
    // frame it is drawn in, otherwise it would sit at full size for one frame
    // and visibly snap into its mask. Side effects run after composition and
    // before draw, which is exactly the window needed. Clearing on dispose puts
    // the page back to 1:1 the moment this overlay leaves, even on a preempt.
    // Ownership is a window token, not a touch: a stray touch during
    // this window's reverse must not silently take the mask away from it (that
    // froze the mask on the leaving page and stacked it on the parallel close).
    // A newer window claims the token on creation, and a preempt releases it
    // outright, so an interrupted window can neither keep steering the mask nor
    // clear the one its successor just published.
    val windowToken = remember(snapshot) { WyuMorphPageState.claimWindow() }
    SideEffect {
        if (!WyuMorphPageState.ownsWindow(windowToken)) return@SideEffect
        WyuMorphPageState.morphStartRect = start
        WyuMorphPageState.morphStartRadius = snapshot.radiusPx
        WyuMorphPageState.morphScreenRadius = screenRadius
        WyuMorphPageState.morphStyle = style
        WyuMorphPageState.morphRoute = route
        // The window's own progress, published with the same breath as the
        // rect it belongs to: a new window must never be drawn over the old
        // one's leftover progress for even a frame.
        WyuMorphPageState.morphWindowProgress = expand.value
    }
    DisposableEffect(snapshot) {
        onDispose { WyuMorphPageState.dropWindow(windowToken) }
    }
    // The reverse animation is not modal: home is live under it and its bottom
    // bar can be used from the frame BACK lands. A tab switch started there
    // would play behind this window — it covers the whole screen with the home
    // capture and the page snapshot — and only its end state would be seen once
    // the overlay came off. So the window stands down as soon as the pager
    // moves, and detaches with it: an invisible overlay would still hold the
    // page's state and the source card's slot.
    val yielded = remember(snapshot) { mutableStateOf(false) }
    LaunchedEffect(snapshot, cancelRequested) {
        if (!cancelRequested) return@LaunchedEffect
        snapshotFlow { WyuMorphPageState.homePagerMoving }.first { it }
        yielded.value = true
        delay(YieldFadeMillis.toLong() + 24L)
        if (cancelRequested) {
            Log.d("WyuMorph", "cancelled open hands the screen back to the page switch")
            endOnce()
        }
    }
    val yieldAlpha by animateFloatAsState(
        targetValue = if (yielded.value) 0f else 1f,
        animationSpec = tween(durationMillis = YieldFadeMillis),
        label = "cancelYield",
    )
    // 本 session 独占 backdrop 的两个时钟；新 session 从交接时的屏幕值
    // 初始化自己的时钟，旧 session 继续用自己的，不互相 retarget。
    // 这个窗口只向自己的时钟发命令，所以打断/并行动画都能从当前值继续。
    // `page` is an interrupt dependency: the reverse must not run until the
    // on-demand exit frame exists. Before that frame arrives the opening keeps
    // its exact current progress (the live masked destination is still in the
    // NavHost). Starting the reverse without the opaque page underneath lets
    // the opening artwork/foot fill the shrinking window and shows the card
    // stretched to the bottom for a frame. Waiting here moves no progress back:
    // once the same current frame is captured, reversal starts from that value.
    LaunchedEffect(snapshot, home, cancelRequested, page) {
        if (!started[0]) {
            started[0] = true
            withFrameNanos { }
            onCovered()
        }
        // The page itself does not settle on the way in any more. Its mask
        // pins the top edge to the window's top edge ([pageMask]), and a page
        // that also rode a few dp low would show a strip of nothing along the
        // top of an otherwise full-bleed window. The whole move belongs to the
        // window and to the square inside it; the page underneath it is still.
        // Owned by this window's token only: an interrupted window's reverse
        // (whose tail ring rides progress below 0, which pageMask pins to the
        // start rect) must never drive the mask a newer window re-pointed.
        if (WyuMorphPageState.ownsWindow(windowToken)) {
            WyuMorphPageState.morphWindowProgress = expand.value
        }
        if (cancelRequested) {
            // Hold at the current opening frame until the lazy exit snapshot is
            // ready. The old prime job made page non-null before any interrupt;
            // without it the reverse used to start over a transparent hole,
            // exposing the stretch artwork/foot for those capture frames.
            // `page` is an effect key: arrival cancels this delay and restarts
            // the effect at the very same progress, now with an opaque underlay.
            // The bounded fallback only covers a failed capture; in that path
            // the artwork/foot are suppressed below so it can never flash the
            // stretched card while the live page shrinks out.
            if (page == null) delay(ExitSnapshotWaitMillis)
            // BACK has started the interrupt. From this exact frame the opening
            // is no longer modal: home is live in the NavHost and its cards
            // must be hit-testable while this reverse animation is still
            // playing, so a tap can start the next morph immediately.
            landed = true
            // 只把本 session 的 backdrop 时钟从当前值反向到 0；旧窗口不触碰
            // 任何更新 session 的状态/时钟。
            backdrop.close()
            coroutineScope {
                launch {
                    expand.animateExit(0f) {
                        if (WyuMorphPageState.ownsWindow(windowToken)) {
                            WyuMorphPageState.morphWindowProgress = it
                        }
                    }
                }
                // Keep the window up until the backdrop is home: otherwise the
                // last pulled-in frame would be replaced by the sharp live home
                // the moment the overlay detaches. This awaits only this
                // session's own clock; a newer window has a separate track.
                launch { backdrop.awaitAtRest(homeBackdropSettleTimeout()) }
            }
            landed = true
            // 反向已经落回源元素：源槽当场交回 live，窗口从这一帧起停画，
            // 所以不存在"快照与 live 各画一次"的重叠帧。
            onHandedOff()
            handingOff = true
            endOnce()
        } else {
            backdrop.open()
                expand.animateOpen(1f) { settled ->
                    if (WyuMorphPageState.ownsWindow(windowToken)) {
                        WyuMorphPageState.morphWindowProgress = settled
                    }
                // The window is the live page now: stop swallowing presses
                // inside the container while the spring finishes its tail.
                if (!interactive && settled >= MorphInteractiveFrom) interactive = true
            }
            onFinished()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(modifier)
            // A window standing down for a tab switch fades out as one piece:
            // the home capture, the scrim and the page still shrinking back into
            // the card. Nothing of the page being left may remain over the page
            // that is sliding in.
            .then(
                if (yieldAlpha < 1f) {
                    Modifier.graphicsLayer { alpha = yieldAlpha }
                } else {
                    Modifier
                },
            )
            .then(
                // Early in a pure opening this consumes every press: the
                // window is still a snapshot, so only BACK may interrupt. It
                // comes off in three cases — BACK fired (cancelRequested), the
                // reverse landed, or the window has become the live page
                // (interactive). In the last case the spring is still moving,
                // but taps and drags inside the container reach the real page
                // underneath instead of waiting for onFinished().
                if (landed || cancelRequested || interactive) {
                    Modifier
                } else {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                },
            ),
    ) {
        // The live page shows through the growing hole, so the backdrop is
        // clipped outside it after its real-time blur has been rendered.
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    // The close spring is underdamped, so the reversal rides
                    // past the card and is pulled back through it: allow the
                    // hole to extrapolate below the card instead of clamping.
                    val hole = morphHole(
                        progress = expand.value,
                        start = start,
                        width = size.width,
                        height = size.height,
                        startRadius = snapshot.radiusPx,
                        screenRadius = screenRadius,
                        style = style,
                        allowOvershoot = true,
                    )
                    clipPath(squirclePath(hole.rect, hole.radius), ClipOp.Difference) {
                        this@drawWithContent.drawContent()
                    }
                },
        ) {
            if (!liveBackground) {
                MorphBackdrop(
                    wallpaper = wallpaperImage,
                    content = contentImage,
                    // Both come from the window-independent clocks. Whether
                    // this window is opening, being cancelled or replacing another
                    // one, these are the values already on screen and they keep
                    // moving from there — no reset to the resting scale.
                    strength = { backdrop.travel.value },
                    wallpaperStrength = { backdrop.wallpaper.value },
                )
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            // 落地那帧源槽已经交回 live 元素（图标/卡片）。窗口里若再画一遍
            // 快照，两份内容就叠在同一块位置上：快照没有卡片自己的投影，边缘
            // 也差着抗锯齿的像素，淡出过程中就是一眼可见的重影。所以交回之后
            // 窗口整段停画，让 live 元素自己从窗口里露出来；外面那层 home
            // 捕获照常淡出，阴影就跟着它一起渐显。
            if (handingOff) return@Canvas
            val progress = expand.value
            val hole = morphHole(
                progress = progress,
                start = start,
                width = size.width,
                height = size.height,
                startRadius = snapshot.radiusPx,
                screenRadius = screenRadius,
                style = style,
                allowOvershoot = true,
            )
            val holePath = squirclePath(hole.rect, hole.radius)

            // The scrim belongs to the middle layer and deepens with it; it is
            // never lifted early, so the strip of home around the window stays a
            // settled, dimmed surface instead of brightening into a halo.
            val dim = MorphBackdropDim * progress
            if (dim > 0f) {
                clipPath(holePath, ClipOp.Difference) {
                    drawRect(Color.Black.copy(alpha = dim))
                }
            }

            // Reversing the open morph hands the window back to the page: the
            // snapshot is laid in at full sharpness and simply fades out as the
            // window shrinks, never defocused. Nothing inside the container is
            // ever blurred on the way out — an exit is the page being pulled back
            // into the icon, not a sheet of frosted glass lifting off the home.
            //
            // 所有淡入淡出只读**窗口的几何进度**，不读方向：打开、被打断、
            // 退回三种情形共用同一组按 progress 取的曲线——窗口长到哪儿，那
            // 几层就是那个透明度。
            //
            // 以前反转方向读的是"退出"那套按 fraction（时间）取的曲线：同一个
            // 窗口位置，两个方向上对应两个完全不同的 alpha。一次打断，图形/
            // 表面就从 0 直接跳到接近满值（窗口还很大时整块变成图标色）——
            // 屏幕上就是"打断初期闪一下图标和卡片遮罩"。读 progress 之后，
            // 打断那一帧 alpha 天然连续，窗口里没有任何一层会跳变。
            val artworkAlpha = morphArtworkAlpha(progress)
            val surfaceAlpha = morphSurfaceAlpha(progress)
            // 窗口里永远只有**页面**是不透明的主体，起点图按自己的时钟叠在它
            // 上面淡出/淡入。这一条对打开、被打断、退回三种情形是同一个式子：
            //
            //     合成 = art * a + page * (1 - a)
            //
            // page 恒为 1，所以合成里没有 `bg * a * (1-a)` 那一项 —— 底下是
            // live 卡片还是壁纸都透不出来，也就不会"提前显形"。
            //
            // 不能反过来（起点图不透明垫底、页面按 (1-a) 淡出）：窗口在大尺寸
            // 时图形时钟本来就接近 0，强制不透明等于把整块图标色铺满大窗口，
            // 打断的第一帧就是"闪一下卡片/图标遮罩"。
            //
            // 反转方向（BACK 打断打开）里 live page 很快会被 pop，页面由快照补上，
            // 它同样是不透明垫底。
            //
            // 快照还没到手时**不要**改画起点图来填窗口：窗口那时的几何进度往往
            // 还很小，图形时钟接近 0，强制不透明等于把整块图标/卡片色铺满大窗
            // 口，第一帧就是"闪一下遮罩"。此处保持与打开完全一致的画法——窗口
            // 几乎空心，透出的是还在原位的 live page（那时还没有 pop），所以屏
            // 幕上没有任何变化；快照一到就接手。
            // During a reverse whose live exit snapshot has not arrived yet,
            // the still-live destination page underneath is the only opaque
            // surface. Do not paint the opening artwork/foot over it: without
            // the captured page beneath, that read as the card stretching all
            // the way to the bottom for a frame before snapping back. (Normal
            // path waits for page in the effect, so these values are unchanged
            // whenever page is present; this is the failed-capture guard too.)
            val waitingWithoutExitPage = cancelRequested && pageImage == null
            val layerArtwork = if (waitingWithoutExitPage) 0f else artworkAlpha
            val layerFoot = if (waitingWithoutExitPage) 0f else morphCardFootAlpha(progress)
            val layerSurface = if (waitingWithoutExitPage) 0f else surfaceAlpha
            val live = snapshot.surface
            val lw = live.layer.size.width.toFloat()
            val lh = live.layer.size.height.toFloat()
            val texture = live.fillTexture
            // 取消打开时页面已离栈，这张紧的快照仍垫在窗口底部；正常打开
            // 绝不把页面快照盖回正在运行的 live destination（那样会把缩放中
            // 的截图放大，结束时才从模糊跳成清晰）。正常路径透出的是下面
            // 真实、清晰的live页面。
            if (cancelRequested && pageImage != null) {
                clipPath(holePath) {
                    drawPageInMask(
                        pageImage,
                        maskFor(hole, size.width, size.height),
                        1f,
                        pageMask,
                    )
                }
            }
            if (hole.rect.width > 0f && hole.rect.height > 0f && lw > 0f && lh > 0f) {
                val content = tileContentRect(hole.rect, lw, lh)
                when (style) {
                    WyuMorphStyle.Card -> {
                        // 填充先画、卡片后画：填充向上盖到卡片底角圆角的起点，
                        // 圆角弧线外那小块缺口由底行颜色补上，卡片圆角压在它上面。
                        val footRect = morphCardFootRect(hole, content, snapshot.radiusPx, lw)
                        if (layerFoot > 0.001f && footRect.height > 0.5f) {
                            clipPath(holePath) {
                                if (texture?.footStrip != null) {
                                    // 原算法：cornerFilled 后的底边整行1px拉伸。
                                    drawFoot(texture.footStrip, footRect, layerFoot)
                                } else {
                                    drawMorphSurfaceFill(footRect, snapshot.fillColors, layerFoot)
                                }
                            }
                        }
                        if (layerArtwork > 0.001f) {
                            val liveRadius = morphCardCornerRadius(snapshot.radiusPx, content, lw)
                            clipPath(holePath) {
                                // 卡片自己的圆角形状裁掉 live 层角外那圈自带阴影，
                                // 否则它会盖在底下的填充上，圆角外仍是一块灰。
                                clipPath(squirclePath(content, liveRadius)) {
                                    drawLiveSurfaceAlpha(live, content, layerArtwork)
                                }
                            }
                        }
                    }
                    WyuMorphStyle.Tile -> {
                        if (layerSurface > 0.001f) {
                            clipPath(holePath) {
                                // 原表面列算法：cornerFilled 图左12%列、上下22%
                                // 内缩、低滤波拉伸。真实图标节点按 artworkAlpha
                                // 以 live layer alpha 叠在上面，不再用快照卡面。
                                if (texture != null) {
                                    drawCardSurface(texture.artwork, hole.rect, layerSurface)
                                } else {
                                    drawMorphSurfaceFill(hole.rect, snapshot.fillColors, layerSurface)
                                }
                                if (layerArtwork > 0.001f) {
                                    drawLiveSurfaceAlpha(live, content, layerArtwork)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Returns to the card: the window condenses the page snapshot back into the
 * originating card while the **live home** stays underneath and becomes the
 * background again — no captured home bitmap is painted on the way back.
 *
 * 返回全程背景就是真实的 live 首页：卡片、圆角、阴影、壁纸都由 home 自己
 * 绘制。所以不存在「捕获位图把源卡片擦成矩形洞」那层东西，圆角下方不会
 * 再露出直角填充块，长按放大过的卡片也不会有超出 bounds 的残影。
 *
 * The page itself has already left the host when the return starts: drawing
 * the window from the page snapshot lets home compose (and lay out) during the
 * whole animation, so it is interactive the instant the window lands instead
 * of only after the swap. The live page below is never needed, so the snapshot
 * has to be opaque from the first frame on.
 */
@Composable
internal fun CardReturnOverlay(
    snapshot: SharedCardSnapshot,
    session: MorphSession,
    page: Bitmap?,
    /** The mask baked into [page]'s pixels; see [CardMorphOverlay]. */
    pageMask: PageMask?,
    reopenRequested: Boolean,
    style: WyuMorphStyle,
    onTap: () -> Unit,
    onSwap: () -> Unit,
    onReopened: () -> Unit,
    /** The landed window is pixel-for-pixel the live home and is about to
     *  dissolve: the source slot (and its title) may go back to the live card. */
    onHandedOff: () -> Unit = {},
    /** A press handed this window over to a new morph. It keeps animating in
     *  parallel from exactly where it was, but owns no global state. */
    retiring: Boolean = false,
    /** Window progress to resume from when taking over an interrupted open. */
    initialFraction: Float = 0f,
    modifier: Modifier = Modifier,
    /** A parallel (retiring) close normally paints no backdrop, because the
     *  new window owns the screen. During the two layout frames between the
     *  preempt and the new window's creation, though, nothing else would paint
     *  one at all. Keeping this layer's own backdrop until the new window
     *  exists closes that gap; the next session was seeded from this track's
     *  current values, so the hand-over is one continuous frame without shared
     *  mutable clocks. */
    drawBackdrop: () -> Boolean = { true },
) {
    val backdrop = session.backdrop
    // Resume exactly where the interrupted open left off — no snap, no stop.
    val raw = remember(session.id, page) { Animatable(initialFraction.coerceIn(0f, 1f)) }
    // A tab switch started underneath this window takes the screen: the live
    // page is what the user is driving from then on. Painted capture and page
    // pull-back both belong to a home that is standing still, so they are given
    // up — sticky for the rest of this window, since a capture that came back
    // as the switch ended would jump to the zoom it was frozen at.
    val yielded = remember(snapshot) { mutableStateOf(false) }
    // 返回期间把本 session 的 backdrop 时钟（travel/wallpaper）发布给 live
    // 首页：壁纸按 wallpaper 缩放、内容按 travel 收拢并淡入，欠阻尼的 travel
    // 带回弹。以前这套位移/回弹画在捕获的 home 位图上，现在直接作用在真实
    // 首页，不再需要位图与擦除。并行收尾的旧窗口不发布。
    LaunchedEffect(session.id, retiring) {
        if (retiring) return@LaunchedEffect
        WyuMorphPageState.claimHomeBackdrop(session.id)
        try {
            snapshotFlow { backdrop.travel.value to backdrop.wallpaper.value }
                .collect { (travel, wallpaper) ->
                    WyuMorphPageState.publishHomeBackdrop(session.id, travel, wallpaper)
                }
        } finally {
            WyuMorphPageState.releaseHomeBackdrop(session.id)
        }
    }
    // The live home itself is the background for the whole return: the real
    // wallpaper and neighbouring cards are the live composables underneath,
    // never a captured bitmap that would have to be erased back out. Only the
    // source slot is held empty (flyingRoute) while this window paints its own
    // copy of the card — otherwise the card would appear twice.
    val pageImage = remember(page) { page?.asImageBitmap() }
    val target = rememberStartBounds(snapshot)
    val screenRadius = rememberScreenCornerRadiusPx()
    val density = LocalDensity.current
    // Once the window has landed the overlay only waits for the page swap.
    // It must stop intercepting touches right then: the home behind it is the
    // real page and has to respond immediately, not after the overlay is gone.
    var landed by remember(snapshot) { mutableStateOf(false) }
    // 交回源槽之后窗口不再绘制，避免快照与 live 卡片叠成重影。
    var handingOff by remember(snapshot) { mutableStateOf(false) }
    // Once a new container has taken the screen this window is background for
    // good. Its move may still be playing when the new opening lands, and it
    // must not pop back into view at that moment: it stays out of the way and
    // finishes behind the container that replaced it. Latched during
    // composition, so the paint pass never writes state.
    val newMorphOnScreen = !drawBackdrop()
    var everCovered by remember(snapshot) { mutableStateOf(false) }
    if (retiring && newMorphOnScreen) {
        SideEffect { everCovered = true }
    }
    // 本窗口的关闭只驱动自己 session 的 backdrop/raw Animatable。被标记
    // retiring 的窗口保持自己的轨迹收尾，不触碰新窗口的时钟。reopen 只重定向
    // 本窗口，不重启别的动画；key 不含会话编号，所以新 tap 不会取消旧窗口。
    LaunchedEffect(snapshot, page, reopenRequested) {
        if (page == null) {
            // A parallel close whose snapshot never arrived has drawn nothing.
            // Detach it at once so it cannot leave a stuck overlay behind.
            if (retiring) onSwap()
            return@LaunchedEffect
        }
        if (reopenRequested && !retiring) {
            // Re-opening after a partial close is an open, not a close. This
            // session's own backdrop turns around from its current pull.
            backdrop.open()
            raw.animateOpen(0f)
            // The page stayed composed underneath, so it can simply be handed back.
            onReopened()
        } else {
            // backdrop.close() 让本 session 的壁纸/内容时钟回到静止：live 首页
            // 跟着这两个时钟缩放并带回弹（见下面 home backdrop 发布协程）。
            if (!retiring) backdrop.close()
            // Underdamped: the window carries its momentum a little past the
            // card and the spring pulls it back through it.
            raw.animateExit(1f)
            landed = true
            if (!retiring) {
                // 落地：同一帧窗口停画，屏幕上留下的是 home 自己的真实卡片。
                onHandedOff()
                handingOff = true
                // 窗口停画后 live 首页仍由 backdrop 时钟收尾（壁纸/内容的
                // 缩放回弹比窗口慢一拍），等它真正静止再摘层，避免归零跳一下。
                backdrop.awaitAtRest(homeBackdropSettleTimeout())
            }
            // 非 retiring：窗口落地且本时钟归位，在像素不变时 swap。retiring：
            // host 只摘掉这一层及其私有资源，新 session 的状态完全不受影响。
            onSwap()
        }
    }

    // The live home is the background for the whole return (no captured
    // backdrop to fall back to). When a tab switch begins underneath, the
    // whole window stands down — scrim and the card still flying home —
    // because a page that is already switching must not have a page-shaped
    // window sweeping across it. What is left of the move is invisible, so the
    // overlay detaches as soon as the fade is done instead of holding
    // `returnSettling` for a move nobody can see.
    LaunchedEffect(snapshot) {
        snapshotFlow { WyuMorphPageState.homePagerMoving }.first { it }
        yielded.value = true
        Log.d("WyuMorph", "return hands the screen back to the page switch")
        delay(YieldFadeMillis.toLong() + 24L)
        onSwap()
    }
    // Short enough that the pager's first frames are already on the live page,
    // long enough that the window does not cut away in a single frame.
    val yieldAlpha by animateFloatAsState(
        targetValue = if (yielded.value) 0f else 1f,
        animationSpec = tween(durationMillis = YieldFadeMillis),
        label = "returnCapture",
    )

    Box(
        Modifier
            .fillMaxSize()
            .then(modifier)
            // Faded as one piece, so nothing of the leaving page is left over the
            // one that is sliding in.
            .then(
                if (yieldAlpha < 1f) {
                    Modifier.graphicsLayer { alpha = yieldAlpha }
                } else {
                    Modifier
                },
            ),
    ) {
        if (page == null && !retiring) {
            // The snapshot is not ready yet, so the return has not visibly
            // begun and the page that is about to leave would still be
            // operated: hold touches until the window appears.
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false).consume()
                        }
                    },
            )
        }
        // 返回背景直接是 live 首页（真实卡片/阴影/壁纸），不再画捕获的
        // home 位图。这样源槽无需擦除矩形，圆角外也永远不会出现直角填充块。
        Canvas(
            Modifier
                .fillMaxSize(),
        ) {
            // A handed-over window is background only. While a new morph owns
            // the screen it paints nothing at all: it is still playing, but the
            // container that replaced it is completely on top, so not one icon
            // or corner may show through the hole the new window grows out of.
            // Only in the frames between the press and the new window's
            // creation — when no other layer would cover the home — does this
            // window keep painting, and then it keeps painting the backdrop too.
            // Sticky: once it has been covered it never comes back, even if its
            // own move outlives the new container's opening.
            if (retiring && (everCovered || newMorphOnScreen)) return@Canvas
            // 落地后源槽交回 live 卡片，窗口这一帧起停画：否则快照卡片会和
            // 同一位置的 live 卡片重合，淡出（手递手的那 100ms）期间就是重影。
            if (handingOff) return@Canvas
            val pageBitmap = pageImage ?: return@Canvas
            val fraction = raw.value
            // 窗口的几何进度 —— 与打开方向同一个量，所有图层都只读它。
            val progress = 1f - fraction
            // The window stays sharp and fully opaque for the whole move: a
            // leftover layer is an animation that is still being played, not a
            // sheet dissolving into the background. It is removed the frame it
            // has landed on the card, which is the frame it matches the home
            // card pixel for pixel, so the hand-over has nothing to show.
            // Same single curve as opening, so close mirrors open exactly —
            // with the difference that the close spring is underdamped, so the
            // window rides past the card and is pulled back through it.
            val hole = morphHole(
                progress = progress,
                start = target,
                width = size.width,
                height = size.height,
                startRadius = snapshot.radiusPx,
                screenRadius = screenRadius,
                style = style,
                allowOvershoot = true,
            )
            val holePath = squirclePath(hole.rect, hole.radius)

            // Mirrors the open: the scrim belongs to the home capture and lifts
            // only as the capture itself leaves, never before.
            val dim = MorphBackdropDim * progress
            if (!retiring && dim > 0f) {
                clipPath(holePath, ClipOp.Difference) {
                    drawRect(Color.Black.copy(alpha = dim))
                }
            }

            // The window stays sharp and fully opaque for the whole move: it is
            // the page being pulled back into the icon, not a sheet dissolving
            // into the home, so nothing behind it may ever show through.
            // The page condenses back the way it came: under the same mask it
            // wore while opening, so the window really is the same shape
            // shrinking rather than a stretched copy of the page.
            //
            // 退出时透明度只允许出现在**页面**这一层上，而且它是最上面一层：
            // 起点图（卡片图形 / 图标表面）先整块不透明地画满窗口，页面盖在
            // 它上面淡出。这样任何一帧的合成都是「不透明的起点图 + 一层正在
            // 变淡的页面」，透不出窗口底下的东西。
            //
            // 反过来的画法（页面先淡出、图形再淡入，两块各占一半 alpha）会在
            // 窗口缩到卡片原位置那几帧里同时露出"半透明的页面"和"半透明的
            // 卡片"——卡片在原位置提前显形，和还没散完的页面叠在同一块地方，
            // 读起来就是重影。所以图形这一层不能带 alpha 骑在页面上。
            // 与打开/打断反转共用同一组按窗口几何进度取得的时钟。返回时不再
            // 画 release-time 的卡片位图：页面快照淡出后露出的是同一个真实
            // card/icon RenderNode（persistent live layer），落地时与 home 上
            // 的 live元素本来就是同一份内容，不再有快照→实际卡片的跳变。
            val artworkAlpha = morphArtworkAlpha(progress)
            val surfaceAlpha = morphSurfaceAlpha(progress)
            val pageAlpha = when (style) {
                WyuMorphStyle.Tile -> (1f - surfaceAlpha).coerceIn(0f, 1f)
                WyuMorphStyle.Card -> (1f - artworkAlpha).coerceIn(0f, 1f)
            }
            val live = snapshot.surface
            val lw = live.layer.size.width.toFloat()
            val lh = live.layer.size.height.toFloat()
            if (pageAlpha < 0.999f && lw > 0f && lh > 0f &&
                hole.rect.width > 0f && hole.rect.height > 0f
            ) {
                clipPath(holePath) {
                    val content = tileContentRect(hole.rect, lw, lh)
                    val texture = live.fillTexture
                    when (style) {
                        WyuMorphStyle.Card -> {
                            // 与打开方向同规则：填充先铺到卡片底角圆角起点，卡片
                            // 的 live 圆角压在上面，圆角弧线外的缺口不再是空的。
                            val footRect = morphCardFootRect(hole, content, snapshot.radiusPx, lw)
                            if (footRect.height > 0.5f) {
                                if (texture?.footStrip != null) {
                                    drawFoot(texture.footStrip, footRect, 1f)
                                } else {
                                    drawMorphSurfaceFill(footRect, snapshot.fillColors, 1f)
                                }
                            }
                            // 裁到卡片圆角内再画 live 层：层里圆角外那圈卡片阴影
                            // 不能盖到填充上，不然填充铺好了角里还是灰的。
                            val liveRadius = morphCardCornerRadius(snapshot.radiusPx, content, lw)
                            clipPath(squirclePath(content, liveRadius)) {
                                drawLiveSurface(live, content)
                            }
                        }
                        WyuMorphStyle.Tile -> {
                            if (texture != null) {
                                drawCardSurface(texture.artwork, hole.rect, 1f)
                            } else {
                                drawMorphSurfaceFill(hole.rect, snapshot.fillColors)
                            }
                            drawLiveSurface(live, content)
                            if (artworkAlpha < 0.999f) {
                                // 同旧实现：表面列/底下图形保持，页面在其上淡出；
                                // 以列颜色回盖 live glyph 得到对应字形淡出。
                                if (texture != null) {
                                    drawCardSurface(texture.artwork, hole.rect, 1f - artworkAlpha)
                                } else {
                                    drawMorphSurfaceFill(hole.rect, snapshot.fillColors, 1f - artworkAlpha)
                                }
                            }
                        }
                    }
                }
            }
            // 页面最后画：整段退出里唯一会变透明的一层。页面背后是实际 live
            // shared element，不是手指松开那一瞬间录下的旧像素。
            clipPath(holePath) {
                drawPageInMask(
                    pageBitmap,
                    maskFor(hole, size.width, size.height),
                    pageAlpha,
                    pageMask,
                )
            }
        }
        if (page != null && !landed && !retiring) {
            // Only the returning card's landing spot is intercepted: a tap
            // there reopens the page. Every other touch must reach the live
            // home underneath immediately, even while the window is still
            // closing; a full-screen interceptor (consuming or not) blocked
            // hit-testing for the whole return and made taps feel dead.
            val targetWidth = with(density) { target.width.toDp() }
            val targetHeight = with(density) { target.height.toDp() }
            Box(
                Modifier
                    .offset { IntOffset(target.left.roundToInt(), target.top.roundToInt()) }
                    .size(targetWidth, targetHeight)
                    .pointerInput(target, retiring) {
                        // A retiring window owns nothing: it must not take the
                        // press that is meant for the page that just opened on
                        // top of it, nor reopen itself.
                        if (retiring) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val up = waitForUpOrCancellation()
                            if (up != null && raw.value < 0.999f) onTap()
                        }
                    },
            )
        }
    }
}
