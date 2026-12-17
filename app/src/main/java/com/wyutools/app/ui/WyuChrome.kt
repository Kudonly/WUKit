package com.wyutools.app.ui

import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.dropUnlessResumed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.Text
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.math.roundToInt

import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.trackBackdropPosition

val WyuNavigatorBarHeight: Dp = 58.dp

/**
 * How much of the press swell survives horizontally on the navigator thumb.
 * The drag animation scales both axes to 78/56 while pressed; on a thumb that
 * is already one full cell wide, that growth reads as too long and runs over
 * the neighbouring icons, so the width keeps only this fraction of it while
 * the vertical bloom stays untouched.
 */
private const val ThumbPressWidenTrim = 0.82f

internal val WyuCollapsedBarHeight = 56.dp
internal val WyuLargeTitleHeight = 46.dp
// 首页三个页签的大标题沿用原来的 28dp 页边距（比下方内容多一级缩进），
// 字号仍比折叠态大一号。这三项也供切换动画（CardMorph 的 FlightTitle）取用，
// 两处必须同源。
internal val WyuLargeTitlePadding = 28.dp
// 带返回键的子页面从 16dp 起，给返回箭头留出的位置和内容对齐。
internal val WyuNestedTitlePadding = 16.dp
/**
 * 非卡片文字的左对齐线：跟展开态大标题同一个起点。
 *
 * 卡片仍停在 16dp 页边距上，所以页面里那些直接铺在背景上的说明文字、分区标题
 * 要自己补上两者的差（16dp 的页面补 12dp，20dp 的补 8dp）。
 */
internal val WyuTextInset = WyuLargeTitlePadding

internal val WyuLargeTitleFontSize = 36.sp
internal val WyuLargeTitleLineHeight = 44.sp

/** 关键数值（余额、电量、接下来要上的课）统一用最重字重压住版面。 */
internal val WyuEmphasisWeight = FontWeight.Black

internal val LocalWyuCollapseBoost = staticCompositionLocalOf<() -> Float> { { 0f } }

@Composable
fun WyuPageScaffold(
    progress: () -> Float,
    snackbarHost: @Composable () -> Unit = {},
    maskCollapseHeight: Dp = 0.dp,
    maskExtension: Dp = 0.dp,
    maskBaseAlpha: Float = 0f,
    topBarBlur: Boolean = true,
    backgroundBrush: Brush? = null,
    overlay: @Composable () -> Unit = {},
    popupLayer: @Composable () -> Unit = {},
    topBar: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val surface = WyuColorScheme.current.surface
    val wallpaper = LocalWyuWallpaper.current
    val dark = LocalWyuDarkTheme.current
    val wallpaperBrush = remember(wallpaper, dark, surface) {
        wallpaper.background(dark, surface)
    }
    val pageBrush = backgroundBrush ?: wallpaperBrush
    val customWallpaper = if (wallpaper == WyuWallpaper.Custom) {
        LocalWyuCustomWallpaper.current
    } else {
        null
    }
    val brightnessLight by WyuAppearance.customBrightnessLight.collectAsState()
    val brightnessDark by WyuAppearance.customBrightnessDark.collectAsState()
    val customDim = wyuCustomWallpaperDim(if (dark) brightnessDark else brightnessLight)
    val currentProgress = rememberUpdatedState(progress)
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val scope = rememberCoroutineScope()
    val stretchRangePx = with(density) { configuration.screenHeightDp.dp.toPx() }
    val collapseRangePx = with(density) { 64.dp.toPx() }
    val pull = remember(stretchRangePx, collapseRangePx, scope) {
        WyuPagePullState(
            stretchRangePx = stretchRangePx,
            collapseRangePx = collapseRangePx,
            progress = { currentProgress.value() },
            scope = scope,
        )
    }
    // Two recorded layers: the page background (wallpaper/brush) and the scrolling
    // content. Page chrome glass (top bar buttons, floating tabs) samples their
    // combination so it frosts both wallpaper and scrolled content, while cards in
    // the content keep the window wallpaper backdrop and never sample themselves.
    val backgroundBackdrop = rememberLayerBackdrop()
    val bodyBackdrop = rememberLayerBackdrop()
    val pageBackdrop = rememberCombinedBackdrop(backgroundBackdrop, bodyBackdrop)
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .matchParentSize()
                .layerBackdrop(backgroundBackdrop)
                .trackBackdropPosition(backgroundBackdrop)
                .drawBehind {
                    when {
                        pageBrush != null -> drawRect(brush = pageBrush)
                        customWallpaper != null -> drawWyuImageCover(customWallpaper, customDim)
                        else -> drawRect(surface)
                    }
                },
        )
        CompositionLocalProvider(
            LocalOverscrollFactory provides WyuNoOpOverscrollFactory,
            LocalWyuCollapseBoost provides { pull.collapseBoost },
        ) {
            SubcomposeLayout(Modifier.fillMaxSize()) { constraints ->
                val topPlaceables = subcompose("wyu-top-bar") {
                    PageGlassBackdrop(pageBackdrop) {
                        Box(Modifier.fillMaxWidth()) { topBar() }
                    }
                }.map { it.measure(constraints.copy(minHeight = 0)) }
                val topHeight = (topPlaceables.maxOfOrNull { it.height } ?: 0)
                    .coerceIn(0, constraints.maxHeight)

                val contentPlaceables = subcompose("wyu-content") {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .layerBackdrop(bodyBackdrop, reuseContent = true)
                            .trackBackdropPosition(bodyBackdrop)
                            .nestedScroll(pull.connection)
                            .graphicsLayer {
                                translationY = pull.contentOffset
                            },
                    ) {
                        content(PaddingValues(top = topHeight.toDp()))
                    }
                }.map { it.measure(constraints) }

                val fadePx = 10.dp.roundToPx()
                val fraction = maxOf(currentProgress.value(), pull.collapseBoost)
                    .coerceIn(0f, 1f)
                val maxMaskHeight = (topHeight + fadePx + maskExtension.roundToPx())
                    .coerceAtMost(constraints.maxHeight)
                val collapsePx = maskCollapseHeight.roundToPx()
                    .coerceAtMost(topHeight)
                val maskHeight = (maxMaskHeight - (collapsePx * fraction).roundToInt())
                    .coerceIn(1, maxMaskHeight)
                val maskPlaceables = subcompose("wyu-top-mask") {
                    WyuTopBarMask(
                        backdrop = pageBackdrop,
                        alpha = {
                            val p = maxOf(currentProgress.value(), pull.collapseBoost)
                                .coerceIn(0f, 1f)
                            (maskBaseAlpha + (1f - maskBaseAlpha) * p).coerceIn(0f, 1f)
                        },
                        blur = topBarBlur,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }.map { it.measure(Constraints.fixed(constraints.maxWidth, maskHeight)) }

                val overlayPlaceables = subcompose("wyu-overlay") {
                    PageGlassBackdrop(pageBackdrop) {
                        Box(Modifier.fillMaxSize()) { overlay() }
                    }
                }.map { it.measure(constraints) }

                val popupPlaceables = subcompose("wyu-popup-layer") {
                    PageGlassBackdrop(pageBackdrop) {
                        Box(Modifier.fillMaxSize()) { popupLayer() }
                    }
                }.map { it.measure(constraints) }

                layout(constraints.maxWidth, constraints.maxHeight) {
                    contentPlaceables.forEach { it.placeRelative(0, 0) }
                    maskPlaceables.forEach { it.placeRelative(0, 0) }
                    overlayPlaceables.forEach { it.placeRelative(0, 0) }
                    topPlaceables.forEach { it.placeRelative(0, 0) }
                    popupPlaceables.forEach { it.placeRelative(0, 0) }
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 8.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            PageGlassBackdrop(pageBackdrop) { snackbarHost() }
        }
    }
}

/**
 * Lets chrome slots outside the content recording (top bar, overlay, popups)
 * sample the page behind them instead of only the window wallpaper.
 */
@Composable
private fun PageGlassBackdrop(
    backdrop: Backdrop,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalGlassBackdrop provides backdrop,
        LocalBlurBackdrop provides backdrop,
        content = content,
    )
}

@Composable
private fun WyuTopBarMask(
    backdrop: Backdrop,
    alpha: () -> Float,
    blur: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!blur) return
    Box(
        modifier.progressiveBlurBackdrop(
            backdrop = backdrop,
            active = true,
            alpha = alpha,
            maxRadius = 24.dp,
        ),
    )
}

private object WyuNoOpOverscrollEffect : OverscrollEffect {
    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset = performScroll(delta)

    override suspend fun applyToFling(
        velocity: Velocity,
        performFling: suspend (Velocity) -> Velocity,
    ) {
        performFling(velocity)
    }

    override val isInProgress: Boolean get() = false
}

private object WyuNoOpOverscrollFactory : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = WyuNoOpOverscrollEffect

    override fun hashCode(): Int = System.identityHashCode(this)

    override fun equals(other: Any?): Boolean = other === this
}

private fun wyuTitleCollapseFraction(raw: Float): Float {
    val t = raw.coerceIn(0f, 1f)
    val delayed = ((t - WyuTitleCollapseDelay) / (1f - WyuTitleCollapseDelay)).coerceIn(0f, 1f)
    // 2.5 次幂把加速峰推到约 65% 处；v * (2 - v) 等价于 1 - (1 - v)^2，收尾速度平滑归零。
    val rise = delayed * delayed * sqrt(delayed)
    return rise * (2f - rise)
}

private const val WyuTitleCollapseDelay = 0.06f

@Composable
fun WyuActionBar(
    title: String,
    collapsedFraction: () -> Float,
    modifier: Modifier = Modifier,
    largeTitle: Boolean = true,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingAction: (@Composable () -> Unit)? = null,
    altTitle: String? = null,
    altFraction: () -> Float = { 0f },
) {
    val onSurface = WyuColorScheme.current.onSurface
    val statusTop = rememberWyuStatusBarTopInset()
    val largeStyle = remember(onSurface) {
        TextStyle(
            fontSize = WyuLargeTitleFontSize,
            lineHeight = WyuLargeTitleLineHeight,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp,
            color = onSurface,
        )
    }
    val collapsedStyle = remember(onSurface) {
        TextStyle(
            fontSize = 18.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.1).sp,
            color = onSurface,
        )
    }
    val density = LocalDensity.current
    val boost = LocalWyuCollapseBoost.current
    val effectiveFraction: () -> Float = {
        (collapsedFraction() + boost()).coerceIn(0f, 1f)
    }
    // 大标题收进顶栏的缩放形变：量出两处标题的真实位置，按滚动比例把大标题
    // 从头到尾等比缩到折叠标题的大小并移到折叠标题的位置；折叠标题只作为
    // 布局占位量尺寸，本身不再显示，避免出现「缩放一半再换成小标题」的割裂。
    var collapsedTitleBounds by remember { mutableStateOf(Rect.Zero) }
    var largeTitleBounds by remember { mutableStateOf(Rect.Zero) }
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(statusTop))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(WyuCollapsedBarHeight)
                    // 和展开态取同一个左边距，两个标题交叉淡入淡出时才不会横向错位。
                    .padding(
                        start = if (navigationIcon != null) {
                            WyuNestedTitlePadding
                        } else {
                            WyuLargeTitlePadding
                        },
                        end = 10.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (navigationIcon != null) {
                    navigationIcon()
                    Spacer(Modifier.width(2.dp))
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    WyuSwitchingTitle(
                        primary = title,
                        secondary = altTitle,
                        fraction = altFraction,
                        style = collapsedStyle,
                        baseAlpha = {
                            // 大标题模式下由放大标题缩放过来，原折叠标题只测量不显示。
                            if (largeTitle) 0f else 1f
                        },
                        onBounds = {
                            if (collapsedTitleBounds != it) collapsedTitleBounds = it
                        },
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
            if (largeTitle) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(WyuLargeTitleHeight)
                        .padding(start = WyuLargeTitlePadding, end = 24.dp),
                ) {
                    // 量尺寸的节点必须放在缩放层外面：若把 onGloballyPositioned 挂在
                    // graphicsLayer 里面，量到的是已经被缩放过的窗口坐标，比例越算越偏，
                    // 标题缩到一半就停住。外层 Box 保持自然尺寸，只让内层文字做形变。
                    Box(
                        modifier = Modifier.onGloballyPositioned {
                            val bounds = it.boundsInWindow()
                            if (largeTitleBounds != bounds) largeTitleBounds = bounds
                        },
                    ) {
                        WyuSwitchingTitle(
                            primary = title,
                            secondary = altTitle,
                            fraction = altFraction,
                            style = largeStyle,
                            baseAlpha = { 1f },
                            modifier = Modifier.graphicsLayer {
                                // 延迟起步 + 先小后大 + 末段阻尼收尾。
                                val f = wyuTitleCollapseFraction(effectiveFraction())
                                val lb = largeTitleBounds
                                val cb = collapsedTitleBounds
                                if (lb.height > 1f && cb.height > 1f) {
                                    val targetScale = (cb.height / lb.height).coerceIn(0.05f, 1f)
                                    val s = 1f + (targetScale - 1f) * f
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                    scaleX = s
                                    scaleY = s
                                    translationX = (cb.left - lb.left) * f
                                    translationY = ((cb.top + cb.height / 2f) -
                                        (lb.top + lb.height / 2f)) * f
                                }
                            },
                        )
                    }
                }
            }
        }
        if (largeTitle && floatingAction != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        top = statusTop + WyuCollapsedBarHeight - 1.dp,
                        end = 10.dp,
                    )
                    .graphicsLayer {
                        // 51.dp carries the action from the large-title centre up
                        // into the collapsed row as the page scrolls.
                        translationY = -effectiveFraction() * 51.dp.toPx()
                    },
            ) {
                floatingAction()
            }
        }
    }
}

// Cross-fades the two page titles as the pager moves, blurring each side as
// it leaves the centre so the swap reads as a soft gradient instead of a cut.
@Composable
private fun WyuSwitchingTitle(
    primary: String,
    secondary: String?,
    fraction: () -> Float,
    style: TextStyle,
    baseAlpha: () -> Float,
    modifier: Modifier = Modifier,
    onBounds: ((Rect) -> Unit)? = null,
) {
    val blurPx = with(LocalDensity.current) { 10.dp.toPx() }
    Box(
        modifier.then(
            if (onBounds != null) {
                Modifier.onGloballyPositioned { onBounds(it.boundsInWindow()) }
            } else {
                Modifier
            },
        ),
    ) {
        Text(
            text = primary,
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.graphicsLayer {
                val f = if (secondary == null) 0f else fraction().coerceIn(0f, 1f)
                alpha = baseAlpha() * (1f - f)
                renderEffect = if (f > 0.01f && f < 0.99f) {
                    BlurEffect(f * blurPx, f * blurPx)
                } else {
                    null
                }
            },
        )
        if (secondary != null) {
            Text(
                text = secondary,
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.graphicsLayer {
                    val f = fraction().coerceIn(0f, 1f)
                    alpha = baseAlpha() * f
                    renderEffect = if (f > 0.01f && f < 0.99f) {
                        BlurEffect((1f - f) * blurPx, (1f - f) * blurPx)
                    } else {
                        null
                    }
                },
            )
        }
    }
}

/**
 * Icon-only top bar button backed by Glasmio's navigation glass material.
 */
@Composable
private fun WyuTopBarGlassButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    popupAnchor: GlassPopupAnchor? = null,
    iconSize: Dp = 24.dp,
) {
    val onSurface = WyuColorScheme.current.onSurface
    val view = LocalView.current
    Box(
        modifier = modifier
            .size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlasmioIconButton(
            onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onClick()
            },
            modifier = Modifier.semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
                role = Role.Button
            },
            enabled = enabled,
            size = 44.dp,
            content = {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = onSurface.copy(alpha = 0.9f),
                    modifier = Modifier.size(iconSize),
                )
            },
        )
    }
}

private val WyuGlassPillHeight = 30.dp

// Half the pill's height, so both ends are semicircles like the discs above.
private val WyuGlassPillCorner = 15.dp

/**
 * Word-labelled sibling of the glass disc, for chrome that needs a label rather
 * than an icon (返回本周 under the timetable). Same Glasmio glass material,
 * capsule instead of a circle; [enabled] = false keeps it in place as a "you
 * are here" tag.
 */
@Composable
fun WyuGlassPillButton(
    text: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    width: Dp? = null,
) {
    val dark = LocalWyuDarkTheme.current
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = rememberWyuButtonMotion(enabled)
    val shape = remember { RoundedCornerShape(WyuGlassPillCorner) }
    val alpha by animateFloatAsState(
        targetValue = when {
            !enabled -> if (dark) 0.55f else 0.62f
            pressed -> if (dark) 0.53f else 0.6f
            else -> 1f
        },
        animationSpec = tween(100),
        label = "glassPillAlpha",
    )
    Box(
        modifier = modifier
            .wyuButtonMotion(motion, enabled)
            .graphicsLayer {
                scaleX = motion.scaleX
                scaleY = motion.scaleY
                translationX = motion.translationX
                translationY = motion.translationY
            }
            .height(WyuGlassPillHeight)
            .then(if (width != null) Modifier.width(width) else Modifier)
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onClick()
            }
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = if (width != null) Modifier.fillMaxSize() else Modifier.fillMaxHeight(),
            shape = shape,
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = TextStyle(fontSize = 11.sp, lineHeight = 13.sp),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                color = WyuColorScheme.current.onSurface.copy(alpha = 0.9f * alpha),
                modifier = Modifier.padding(horizontal = 11.dp),
            )
        }
    }
}

/** Icon-only top bar action; [contentDescription] is the accessibility label. */
@Composable
fun WyuTopBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    popupAnchor: GlassPopupAnchor? = null,
) {
    WyuTopBarGlassButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        popupAnchor = popupAnchor,
    )
}


/**
 * Floating glass segmented control: a frosted capsule that samples the page
 * behind it, with a lighter translucent thumb that springs between segments
 * (or follows the pager's continuous scroll fraction while swiping).
 */
@Composable
fun WyuFloatingTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectionFraction: (() -> Float)? = null,
    lightThumb: Boolean = false,
) {
    if (options.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, options.lastIndex)
    val dark = LocalWyuDarkTheme.current
    val scheme = WyuColorScheme.current
    val speed = WyuMotionSpeed
    val shape = RoundedCornerShape(percent = 50)
    val tabsHeight = 40.dp
    val inset = 3.dp
    val animated = remember { Animatable(safeIndex.toFloat()) }
    LaunchedEffect(safeIndex, speed, selectionFraction != null) {
        if (selectionFraction == null) {
            animated.animateTo(
                safeIndex.toFloat(),
                spring(dampingRatio = 0.84f, stiffness = 420f * speed * speed),
            )
        } else {
            animated.snapTo(safeIndex.toFloat())
        }
    }
    val fraction = remember(selectionFraction, animated) {
        derivedStateOf { selectionFraction?.invoke() ?: animated.value }
    }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(tabsHeight)
            .selectableGroup(),
    ) {
        val cellPx = with(LocalDensity.current) { (maxWidth - inset * 2).toPx() } / options.size
        val cellWidth = (maxWidth - inset * 2) / options.size
        GlassSurface(
            modifier = Modifier.fillMaxSize(),
            shape = shape,
        ) {}
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(inset),
        ) {
            val fill = if (dark) {
                val lift = if (lightThumb) 1f else 0.82f
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.40f * lift),
                        Color.White.copy(alpha = 0.18f * lift),
                    ),
                )
            } else {
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.90f),
                        Color.White.copy(alpha = 0.58f),
                    ),
                )
            }
            val rim = if (dark) {
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.68f), Color.White.copy(alpha = 0.08f)),
                )
            } else {
                Brush.verticalGradient(
                    listOf(Color.White, Color.White.copy(alpha = 0.35f)),
                )
            }
            Box(
                modifier = Modifier
                    .graphicsLayer { translationX = fraction.value * cellPx }
                    .width(cellWidth)
                    .fillMaxHeight()
                    .shadow(
                        elevation = if (dark) 6.dp else 4.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.30f),
                        spotColor = Color.Black.copy(alpha = 0.30f),
                    )
                    .clip(shape)
                    .background(fill)
                    .border(0.8.dp, rim, shape),
            )
            Row(modifier = Modifier.fillMaxSize()) {
                options.forEachIndexed { index, label ->
                    val selected = index == safeIndex
                    val labelColor by animateColorAsState(
                        targetValue = if (selected) {
                            scheme.onSurface
                        } else {
                            scheme.onSurface.copy(alpha = 0.62f)
                        },
                        animationSpec = tween(160),
                        label = "segmentLabel",
                    )
                    val click = hapticClick(enabled = index != safeIndex) { onSelect(index) }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(shape)
                            .clickable(
                                interactionSource = null,
                                indication = null,
                                role = Role.Tab,
                                enabled = index != safeIndex,
                                onClick = click,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = TextStyle(fontSize = 14.sp, lineHeight = 18.sp),
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = labelColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** 滑块形变后的姿态（在滑块自身像素尺寸下计算）。 */

object WyuMotion {
    /**
     * Live motion speed. Read inside composition, so a change re-runs whatever
     * computed a duration or a spring from it. Tune it from the shell with
     * "settings put global wyu_motion_speed 0.3" (1 = normal, smaller
     * = slower); [com.wyutools.app.MainActivity] mirrors the setting here live.
     */
    var speed by androidx.compose.runtime.mutableStateOf(1f)
}

val WyuMotionSpeed: Float get() = WyuMotion.speed

/**
 * Page transition timings: the pushed page is a full-width sheet that slides
 * in from the right over 400ms while the page underneath travels left by
 * [WyuNavParentShiftFraction] — sideways only, it keeps its size; a pop slides
 * the sheet back out, pushing the revealed page back right.
 */
val WyuNavEnterMillis: Int get() = (400 / WyuMotionSpeed).toInt()
val WyuNavExitMillis: Int get() = (400 / WyuMotionSpeed).toInt()

/**
 * Accelerate-then-decelerate ease-in-out with a slightly longer deceleration
 * tail: cubic-bezier(0.4, 0, 0.1, 1). Zero velocity at both ends; the peak
 * arrives at ~27% of the duration, so the slowdown half is longer and both
 * velocity ramps are steeper than the Material standard curve.
 */
val WyuNavEasing = CubicBezierEasing(0.4f, 0f, 0.1f, 1f)

/**
 * Tab pager slide easing: same accelerate-then-decelerate shape as
 * [WyuNavEasing] but with a steeper ramp-in and a tighter stop,
 * cubic-bezier(0.25, 0, 0.02, 1) — peak speed arrives at ~15% of the
 * duration and the long tail is pure deceleration.
 */
val WyuTabEasing = CubicBezierEasing(0.25f, 0f, 0.02f, 1f)

/**
 * How far the covered page travels under a push. It is a pure sideways shift:
 * the parent keeps its own size (a scale would read as the page being pressed
 * down), so this is the only knob for how much travel the background shows.
 */
const val WyuNavParentShiftFraction = 0.06f

/**
 * Corner radius the moving sheet wears while it travels.
 *
 * Taken from the display itself, so the travelling page has the same curve as
 * the phone's own glass: on a body with tighter or rounder corners the sheet
 * lands flush instead of guessing a fixed 48dp (which showed a wedge of
 * wallpaper in the corners on devices with a smaller radius).
 */
@Composable

fun WyuWindowBackdrop(modifier: Modifier = Modifier) {
    val surface = WyuColorScheme.current.surface
    val wallpaper = LocalWyuWallpaper.current
    val dark = LocalWyuDarkTheme.current
    val wallpaperBrush = remember(wallpaper, dark, surface) {
        wallpaper.background(dark, surface)
    }
    val customWallpaper = if (wallpaper == WyuWallpaper.Custom) {
        LocalWyuCustomWallpaper.current
    } else {
        null
    }
    val brightnessLight by WyuAppearance.customBrightnessLight.collectAsState()
    val brightnessDark by WyuAppearance.customBrightnessDark.collectAsState()
    val customDim = wyuCustomWallpaperDim(if (dark) brightnessDark else brightnessLight)
    Box(
        modifier
            .fillMaxSize()
            .then(
                when {
                    customWallpaper != null -> Modifier.drawBehind {
                        drawWyuImageCover(customWallpaper, customDim)
                    }

                    wallpaperBrush != null -> Modifier.background(wallpaperBrush)
                    else -> Modifier.background(surface)
                },
            ),
    )
}

@Composable
fun rememberWyuCollapseFraction(scrollState: ScrollState): State<Float> {
    val rangePx = with(LocalDensity.current) { 64.dp.toPx() }
    return remember(scrollState, rangePx) {
        derivedStateOf { (scrollState.value / rangePx).coerceIn(0f, 1f) }
    }
}

@Composable
fun rememberWyuCollapseFraction(listState: LazyListState): State<Float> {
    val rangePx = with(LocalDensity.current) { 64.dp.toPx() }
    return remember(listState, rangePx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (listState.firstVisibleItemScrollOffset / rangePx).coerceIn(0f, 1f)
            }
        }
    }
}

@Composable
fun rememberWyuCollapseFraction(gridState: LazyGridState): State<Float> {
    val rangePx = with(LocalDensity.current) { 64.dp.toPx() }
    return remember(gridState, rangePx) {
        derivedStateOf {
            if (gridState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (gridState.firstVisibleItemScrollOffset / rangePx).coerceIn(0f, 1f)
            }
        }
    }
}

/**
 * Collapse fraction for a pager with more than two pages: blends the two
 * neighbouring pages' fractions by the continuous page position, so the top bar
 * keeps moving smoothly across every swipe.
 */
@Composable
fun rememberWyuMultiPageCollapseFraction(
    pagerState: PagerState,
    fractions: List<State<Float>>,
): State<Float> = remember(pagerState, fractions) {
    derivedStateOf {
        if (fractions.isEmpty()) {
            0f
        } else {
            val last = fractions.lastIndex.toFloat()
            val position = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                .coerceIn(0f, last)
            val index = position.toInt().coerceIn(0, fractions.lastIndex)
            val next = (index + 1).coerceAtMost(fractions.lastIndex)
            val t = (position - index).coerceIn(0f, 1f)
            val a = fractions[index].value
            val b = fractions[next].value
            a + (b - a) * t
        }
    }
}

/**
 * Collapse fraction for a two-page pager whose pages each drive their own
 * fraction: blends the two fractions by the pager's continuous position, so
 * the top bar slides between the collapsed and expanded poses together with
 * the pages instead of snapping when the current page flips mid-swipe.
 */
@Composable
fun rememberWyuPagerCollapseFraction(
    pagerState: PagerState,
    firstFraction: State<Float>,
    secondFraction: State<Float>,
): State<Float> = remember(pagerState, firstFraction, secondFraction) {
    derivedStateOf {
        val position = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
            .coerceIn(0f, 1f)
        val first = firstFraction.value
        val second = secondFraction.value
        first + (second - first) * position
    }
}

/**
 * Parent-side overscroll: rubber-bands filled pages, collapses the top bar when
 * a short page has nothing left to scroll, and folds leftover fling velocity
 * into the spring so edges rebound instead of stopping dead.
 */
@Stable
private class WyuPagePullState(
    private val stretchRangePx: Float,
    private val collapseRangePx: Float,
    private val progress: () -> Float,
    private val scope: CoroutineScope,
) {
    var contentOffset by mutableFloatStateOf(0f)
        private set
    var collapseBoost by mutableFloatStateOf(0f)
        private set

    private var stretchRaw = 0f
    private var collapseRaw = 0f
    private var settleJob: Job? = null

    val connection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput) return Offset.Zero
            val y = available.y
            if (y == 0f) return Offset.Zero
            cancelSettle()
            var consumed = 0f
            if (stretchRaw > 0f && y < 0f) {
                val take = minOf(-y, stretchRaw)
                stretchRaw -= take
                contentOffset = damped(stretchRaw)
                consumed = -take
            } else if (stretchRaw < 0f && y > 0f) {
                val take = minOf(y, -stretchRaw)
                stretchRaw += take
                contentOffset = damped(stretchRaw)
                consumed = take
            }
            if (collapseRaw > 0f && y > 0f) {
                val take = minOf(y, collapseRaw)
                collapseRaw -= take
                collapseBoost = (collapseRaw / collapseRangePx).coerceIn(0f, 1f)
                if (take > abs(consumed)) consumed = take
            }
            return Offset(0f, consumed)
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (source != NestedScrollSource.UserInput) return Offset.Zero
            val y = available.y
            if (y == 0f) return Offset.Zero
            cancelSettle()
            if (y < 0f && progress() < 1f) {
                collapseRaw = (collapseRaw - y).coerceIn(0f, collapseRangePx)
                collapseBoost = (collapseRaw / collapseRangePx).coerceIn(0f, 1f)
            }
            stretchRaw = (stretchRaw + y).coerceIn(-stretchRangePx, stretchRangePx)
            contentOffset = damped(stretchRaw)
            return Offset(0f, y)
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            settle(available.y)
            return available
        }
    }

    fun cancelSettle() {
        settleJob?.cancel()
        settleJob = null
    }

    private fun settle(velocityY: Float) {
        val collapsePulse = velocityY < 0f && progress() < 1f
        // A fling that stops at a list edge leaves its remaining velocity here; replay it
        // as an outward stretch so the edge rebounds instead of stopping dead.
        val stretchPulse = !collapsePulse && abs(velocityY) > 250f
        if (stretchRaw == 0f && collapseRaw == 0f && !collapsePulse && !stretchPulse) return
        cancelSettle()
        settleJob = scope.launch {
            coroutineScope {
                launch {
                    if (stretchRaw != 0f || stretchPulse) {
                        val velocity = when {
                            collapsePulse -> 0f
                            stretchPulse -> (velocityY * 1.2f).coerceIn(-7000f, 7000f)
                            else -> (velocityY * 0.75f).coerceIn(-6000f, 6000f)
                        }
                        animate(
                            initialValue = stretchRaw,
                            targetValue = 0f,
                            initialVelocity = velocity,
                            animationSpec = if (stretchPulse) {
                                spring(dampingRatio = 0.58f, stiffness = 200f)
                            } else {
                                spring(dampingRatio = 0.76f, stiffness = 340f)
                            },
                        ) { value, _ ->
                            stretchRaw = value.coerceIn(-stretchRangePx, stretchRangePx)
                            contentOffset = damped(stretchRaw)
                        }
                    }
                }
                launch {
                    if (collapseRaw != 0f || collapsePulse) {
                        val velocity = if (collapsePulse) {
                            (-velocityY * 0.8f).coerceAtMost(4000f)
                        } else {
                            0f
                        }
                        animate(
                            initialValue = collapseRaw,
                            targetValue = 0f,
                            initialVelocity = velocity,
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 520f),
                        ) { value, _ ->
                            collapseRaw = value.coerceIn(0f, collapseRangePx)
                            collapseBoost = (collapseRaw / collapseRangePx).coerceIn(0f, 1f)
                        }
                    }
                }
            }
            stretchRaw = 0f
            contentOffset = 0f
            collapseRaw = 0f
            collapseBoost = 0f
        }
    }

    private fun damped(distance: Float): Float {
        if (stretchRangePx <= 0f || distance == 0f) return 0f
        val t = (abs(distance) / stretchRangePx).coerceIn(0f, 1f)
        val factor = t * t * t / 3f - t * t + t
        return if (distance > 0f) factor * stretchRangePx else -factor * stretchRangePx
    }
}

@Composable
fun rememberWyuNavigatorBottomMargin(): Dp {
    val inset = rememberStickyInset(
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
    )
    return if (inset < 24.dp) 24.dp else inset + 8.dp
}

/**
 * Insets of a window that is still on screen but no longer visible collapse to
 * zero (the app parked behind Recents, or a task switch in flight). Every
 * edge-to-edge element that pads itself by such an inset then slides out of
 * place while the user can still see the app in the task switcher, and snaps
 * back on return.
 *
 * Keeping the last non-zero measurement pins the chrome instead: the bar never
 * moves, and the real value takes over again as soon as the window reports one.
 */
@Composable
private fun rememberStickyInset(inset: Dp): Dp {
    val last = remember { StickyInset() }
    if (inset > 0.dp) last.value = inset
    return if (inset > 0.dp) inset else last.value
}

private class StickyInset {
    var value: Dp = 0.dp
}

/** Status-bar height that survives the window being hidden. See [rememberStickyInset]. */
@Composable
internal fun rememberWyuStatusBarTopInset(): Dp =
    rememberStickyInset(WindowInsets.statusBars.asPaddingValues().calculateTopPadding())

private val WyuNavTabLabels = listOf("常用", "更多", "我")

@Composable
fun WyuNavigatorBar(
    selectedIndex: Int,
    @Suppress("UNUSED_PARAMETER") selectionFraction: () -> Float,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bottomMargin = rememberWyuNavigatorBottomMargin()
    // Glasmio shrinks the bar into a compact capsule when compactProgress = 1;
    // the floating tab bar always rests in its expanded form.
    val compactProgress = remember { mutableFloatStateOf(0f) }
    val items = remember(selectedIndex) {
        listOf(
            GlasmioTabItem(
                key = 0,
                label = WyuNavTabLabels[0],
                symbol = if (selectedIndex == 0) SfSymbol.SquareStackFilled else SfSymbol.SquareStack,
            ),
            GlasmioTabItem(key = 1, label = WyuNavTabLabels[1], symbol = SfSymbol.Layers),
            GlasmioTabItem(key = 2, label = WyuNavTabLabels[2], symbol = SfSymbol.PersonFilled),
        )
    }
    Box(
        modifier = modifier.fillMaxWidth().padding(bottom = bottomMargin),
        contentAlignment = Alignment.BottomCenter,
    ) {
        GlasmioNavigationBar(
            items = items,
            selectedKey = selectedIndex,
            onSelected = onSelect,
            onReselect = onSelect,
            onExpand = {},
            compactProgress = compactProgress,
            compactSize = 48.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            backdrop = LocalGlassBackdrop.current,
        )
    }
}
