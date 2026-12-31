package com.wyutools.app.ui

import android.graphics.Shader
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
import io.github.neoruaa.glasmio.glass.GlasmioMenuAnchorState
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.glasmioMenuAnchor
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdropBand
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdropBands
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import androidx.compose.ui.graphics.vector.ImageVector as ComposeImageVector
import androidx.compose.ui.text.style.TextAlign
import io.github.neoruaa.glasmio.core.DefaultGlassDiffusion
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.icons.GlasmioIconResolver
import io.github.neoruaa.glasmio.icons.LocalGlasmioIconResolver
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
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
import kotlin.math.ceil
import kotlin.math.roundToInt

import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.createAnimatedBlurComposeRenderEffect
import io.github.neoruaa.glasmio.glass.progressiveBlurBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.LocalGlassSamplingScaleMultiplier
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.rememberSharedGlassBackdrop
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

/**
 * 根窗口录制的壁纸层（LayerBackdrop，已登记跨窗口坐标）。
 *
 * 弹出菜单与 bottom sheet 都在独立窗口里渲染，玻璃采样必须给这段已登记的
 * LayerBackdrop，Glasmio 才能把它包成 CrossWindowBackdrop 正确取样；页面里的
 * combined backdrop 不是 LayerBackdrop，跨窗口会采样不到（玻璃直接消失）。
 */
val LocalWyuWindowLayerBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/**
 * 弹出菜单专用的实时页面源（仅在 [WyuPageScaffold] 内有效）。
 *
 * 菜单浮在页面之上时，玻璃要透出被盖住的页面实时内容，而不是根宿主里那份
 * 只有壁纸的 [LocalWyuWindowLayerBackdrop]。这里把页面已经录好的壁纸层与
 * body 层各交给 Glasmio 的 rememberRasterizedBackdrop：它用 OnPreDraw 跟随
 * 源层变化，并把源图栅格化到 1/4 边长的缓存层，菜单玻璃再采样这份低分辨率
 * 实时快照。两路都是跨窗口坐标映射，所以 Popup 独立窗口也能正确对齐。
 * 只用于弹出菜单；bottom sheet 仍走根窗口层。
 */
val LocalWyuPopupMenuBackdrop = staticCompositionLocalOf<Backdrop?> { null }

@Composable
fun WyuPageScaffold(
    progress: () -> Float,
    snackbarHost: @Composable () -> Unit = {},
    maskCollapseHeight: Dp = 0.dp,
    // 渐进模糊带 = 折叠后的栏高 + 24dp 渐隐尾巴；2K 下把尾巴从 34dp 收紧，减少模糊带面积。
    maskExtension: Dp = 24.dp,
    maskBaseAlpha: Float = 0f,
    topBarBlur: Boolean = true,
    backgroundBrush: Brush? = null,
    overlay: @Composable () -> Unit = {},
    popupLayer: @Composable () -> Unit = {},
    topBar: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val morphRoute = LocalWyuMorphRoute.current
    val isHomeRoute = morphRoute == "home"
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
    val statusBarTop = rememberWyuStatusBarTopInset()
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val scope = rememberCoroutineScope()
    // 上下越界滑动的最大行程：以屏高为基准收一点（0.8×），页面被拉出
    // 屏幕边缘的范围随之缩小（阻尼曲线最大偏移约为行程的 1/3）。
    val stretchRangePx = with(density) {
        configuration.screenHeightDp.dp.toPx() * WyuOverscrollRangeScale
    }
    val collapseRangePx = with(density) { 64.dp.toPx() }
    val pull = remember(stretchRangePx, collapseRangePx, scope) {
        WyuPagePullState(
            stretchRangePx = stretchRangePx,
            collapseRangePx = collapseRangePx,
            progress = { currentProgress.value() },
            scope = scope,
        )
    }
    // 顶栏渐变遮罩的 alpha 只在零与非零之间切换 active；具体渐变值仍在
    // progressiveBlurBackdrop 的 graphicsLayer 里读取，滚动时只更新 alpha，
    // 不会因为连续数值触发重组或重装滤镜。active=false 时库会把采样源换成
    // emptyBackdrop，真正卸掉全宽渐进模糊的输入，而不只是把结果画成透明。
    val topMaskAlpha = remember(currentProgress, pull, maskBaseAlpha) {
        {
            val p = maxOf(currentProgress.value(), pull.collapseBoost).coerceIn(0f, 1f)
            (maskBaseAlpha + (1f - maskBaseAlpha) * p).coerceIn(0f, 1f)
        }
    }
    val topMaskActive by remember(topMaskAlpha) {
        derivedStateOf { topMaskAlpha() > 0f }
    }
    // Two recorded layers: the page background (wallpaper/brush) and the scrolling
    // content. Page chrome glass (top bar buttons, floating tabs) samples their
    // combination so it frosts both wallpaper and scrolled content, while cards in
    // the content keep the window wallpaper backdrop and never sample themselves.
    val backgroundBackdrop = rememberLayerBackdrop()
    // 整页内容按槽拆成顶带 / 底带 / 弹窗整页三份裁剪源，共用一次完整 display list 录制：
    // 常驻 chrome 玻璃只采顶带 + 底带，不再每帧把整页内容重放进一张 2K 离屏纹理；
    // 只有菜单/对话框展开（popupCaptureActive）才额外录整页供弹窗玻璃采样。
    val topBodyBackdrop = rememberLayerBackdrop()
    val bottomBodyBackdrop = rememberLayerBackdrop()
    val fullBodyBackdrop = rememberLayerBackdrop()
    // 菜单玻璃的实时页面源：复用已录好的两层，不重新遍历页面内容；1/4 栅格
    // 缓存只在有弹出菜单展开时挂 OnPreDraw 监听并逐帧刷新。没有菜单时 enabled=false，
    // rememberRasterizedBackdrop 摘掉两条查看器，页面滚动不再为空闲菜单计数。
    val popupCapture = remember { WyuPopupCapture() }
    val popupCaptureActive = popupCapture.activeMenus > 0
    // 着色档的模糊更重，可以承受更低的实时快照采样：1/4 → 1/8 边长（像素量为1/4）。
    // 通透/默认仍用 1/4；监听本身仍只在菜单展开期间挂载。
    val popupRenderScale = if (wyuIsTintedDiffusion(LocalGlassAppearance.current.glassDiffusion)) 0.125f else 0.25f
    val popupBackgroundBackdrop = rememberWyuPopupRasterBackdrop(
        backgroundBackdrop,
        enabled = popupCaptureActive,
        renderScale = popupRenderScale,
    )
    val popupBodyBackdrop = rememberWyuPopupRasterBackdrop(
        fullBodyBackdrop,
        enabled = popupCaptureActive,
        renderScale = popupRenderScale,
    )
    val popupMenuBackdrop = rememberCombinedBackdrop(popupBackgroundBackdrop, popupBodyBackdrop)
    // Publish this page's live background+body raster source for alert dialogs as
    // well as popup menus. Dialogs may be composed above the scaffold and need
    // the relay to reach it. Only rasterization listeners are retained on demand.
    val pageBackdropRelay = LocalWyuPageBackdropRelay.current
    DisposableEffect(pageBackdropRelay, popupCapture, popupMenuBackdrop) {
        pageBackdropRelay?.publish(popupCapture, popupMenuBackdrop)
        onDispose { pageBackdropRelay?.clear(popupCapture) }
    }
    // Root host backdrop = the window wallpaper. During a morph capture the
    // page background layer is deliberately left empty (so the captured page
    // bitmap comes out transparent); chrome glass inside that capture must
    // still sample wallpaper + scrolling content, otherwise it samples an
    // empty layer and renders black for the whole animation.
    val windowBackdrop = LocalGlassBackdrop.current
    val windowBlurBackdrop = LocalBlurBackdrop.current
    val pageSliding = LocalWyuPageSliding.current
    // One capture frame: the home-layer capture suppresses this page's own
    // wallpaper recording, so backgroundBackdrop comes out empty. Both flags
    // cover the window (homeCapturePending from the tap, suppressPageBackground
    // while recordHomeLayers runs) — neither may ever feed content glass the
    // empty page layer, and both must stay on the root wallpaper.
    val captureFrame = WyuMorphPageState.homeCapturePending ||
        WyuMorphPageState.suppressPageBackground
    // Morph opening/return also transforms this whole page (mask scale/offset);
    // its dynamic glass must sample the page-local wallpaper recording that
    // transforms with it, not the stationary root wallpaper. The capture frame
    // is the one exception (see captureFrame): fall back to root there.
    val sampledPageMoving = !captureFrame &&
        (pageSliding || WyuMorphPageState.morphActive)
    val bandChromeBackdrop = rememberCombinedBackdrop(
        backgroundBackdrop,
        topBodyBackdrop,
        bottomBodyBackdrop,
    )
    val fullChromeBackdrop = rememberCombinedBackdrop(backgroundBackdrop, fullBodyBackdrop)
    // 顶栏带 = 状态栏 + 折叠栏 + 大标题 + 34dp 尾巴；底栏带 180dp 覆盖导航栏/底部滑条。
    val topBandHeight = statusBarTop + WyuCollapsedBarHeight + WyuLargeTitleHeight + 34.dp
    val bandCaptureBands = listOf(
        LayerBackdropBand(topBodyBackdrop, height = topBandHeight),
        LayerBackdropBand(bottomBodyBackdrop, height = 180.dp, fromBottom = true),
        LayerBackdropBand(fullBodyBackdrop, enabled = popupCaptureActive),
    )
    // Plan C (cards only): flatten the card sampling source once per page and
    // let every dynamic card consume the same low-resolution raster. At rest
    // cards use the root wallpaper layer; during a slide/morph they use this
    // page's moving wallpaper layer. The library flattens these to reusable
    // half-resolution sampled textures, so cards no longer each replay the
    // display list/nested blur behind them. This local is provided only to
    // WyuGlass.Card; other glass components keep their original backdrops.
    val cardGlassSource: LayerBackdrop = if (sampledPageMoving) {
        backgroundBackdrop
    } else {
        (windowBackdrop as? LayerBackdrop) ?: backgroundBackdrop
    }
    val sharedCardGlassBackdrop = rememberSharedGlassBackdrop(cardGlassSource, cardGlassSource)
    // Plan D (cards only, resting): replace the live shared glass backdrop with
    // a static pre-baked 1/4-viewport wallpaper bitmap, mirroring main's baked
    // underlay approach. The card's GlassSurface material still does its own
    // blur/refraction, so the source texture can stay sharp and static.
    // During slide/morph the wallpaper moves with the page, so keep Plan C.
    val staticCardBackdrop = rememberWyuStaticCardBackdrop(
        enabled = !sampledPageMoving &&
            !WyuPerfFlags.on(WyuPerfFlags.CardsStaticBackdrop),
    )
    val restingCardGlassBackdrop: Backdrop =
        staticCardBackdrop ?: sharedCardGlassBackdrop
    // Backdrop for everything composed inside the content recording. Wallpaper
    // only: the page's own moving wallpaper layer during a slide/morph (same
    // parent transform, stable relative position, reused recording), the root
    // window layer at rest. Never the content-inclusive pageBackdrop — content
    // glass sampling a layer that contains itself is the self-reference bug.
    val contentBackdrop = if (sampledPageMoving) backgroundBackdrop else windowBackdrop
    val contentBlurBackdrop = if (sampledPageMoving) backgroundBackdrop else windowBlurBackdrop
    val captureBackdrop = rememberCombinedBackdrop(windowBackdrop, fullBodyBackdrop)
    // 内容层按顶带/底带常驻裁剪录制；BodyBackdrop 开关留作「永不录」的 A/B 对照。
    val recordBody = !WyuPerfFlags.on(WyuPerfFlags.BodyBackdrop)
    // 非冻结的滑动/morph 期间 chrome 只采本页壁纸层，和内容槽玻璃同一口径。
    // 整页冻结生效时（WyuFrozenPageHost 已定格成静态位图，之后只 drawImage 不再
    // drawContent），冻结起始帧用含内容的 bandChromeBackdrop，顶栏渐进模糊与静止态
    // 保持一致，不会在转场一瞬间退化成「只模糊壁纸」。ChromeBodyBackdrop 位仅用于
    // A/B 对照非冻结滑动。
    val pageFrozen = LocalWyuPageFrozen.current
    val chromeBackdrop = when {
        WyuMorphPageState.suppressPageBackground -> captureBackdrop
        sampledPageMoving && !pageFrozen && !WyuPerfFlags.on(WyuPerfFlags.ChromeBodyBackdrop) -> backgroundBackdrop
        else -> bandChromeBackdrop
    }
    // 顶栏玻璃按钮由根层 header overlay 渲染时，静止状态下沿用本页的 chrome 采样源
    // 与外观档位，保证按钮从页内搬到 overlay 后观感完全一致。
    val headerPortal = LocalWyuHeaderPortal.current
    if (headerPortal != null && morphRoute != null) {
        val headerSlot = headerPortal.slot(morphRoute)
        headerSlot.chromeBackdrop = chromeBackdrop
        headerSlot.glassAppearance = LocalGlassAppearance.current
    }
    Box(
        Modifier
            .fillMaxSize()
            // Opening mask: only the page whose route is being revealed by the
            // card/icon morph is scaled to the growing window; every other page
            // and home keeps 1:1 geometry.
            .graphicsLayer {
                val mask = if (morphRoute != null && morphRoute == WyuMorphPageState.morphRoute) {
                    activePageMask(size.width, size.height)
                } else {
                    null
                }
                if (mask != null) {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = mask.scale
                    scaleY = mask.scale
                    translationX = mask.x
                    translationY = mask.y
                }
            },
    ) {
        Box(
            Modifier
                .matchParentSize()
                // 与 bodyBackdrop 一样复用同一次录制：壁纸只在录 display list 时
                // 执行一次，再直接回放，不再每轮先 drawContent 直绘一遍、又录一遍。
                // 这一层只画壁纸（gradient / 自定义照片），不读取任何子级玻璃层。
                .layerBackdrop(backgroundBackdrop, reuseContent = true)
                .trackBackdropPosition(backgroundBackdrop)
                .drawBehind {
                    // One morph capture frame records home with its wallpaper
                    // suppressed so the layers can be split apart.
                    if (WyuMorphPageState.suppressPageBackground) return@drawBehind
                    // 退出时 live 首页的壁纸跟随后台 wallpaper 时钟缩放：从
                    // 打开后的 1.2 倍回落到 1 倍（只放大不缩，不会露边）。
                    val pull = if (isHomeRoute) {
                        WyuMorphPageState.homeWallpaper.coerceAtLeast(0f)
                    } else {
                        0f
                    }
                    val zoom = 1f + WyuMorphPageState.HomeWallpaperZoom * pull
                    scale(zoom, zoom, pivot = center) {
                        when {
                            pageBrush != null -> drawRect(brush = pageBrush)
                            customWallpaper != null -> drawWyuImageCover(customWallpaper, customDim)
                            else -> drawRect(surface)
                        }
                    }
                },
        )
        // Backdrops are provided per slot below, never from here:
        //   content -> wallpaper-only (contentBackdrop + shared card raster)
        //   chrome  -> content-inclusive (PageGlassBackdrop(chromeBackdrop))
        // Keeping them out of a shared outer provider means a chrome slot can
        // never silently inherit the content-layer (wallpaper-only) backdrop,
        // and the content slot can never inherit the content-inclusive one.
        // 「默认」卡片主题不再提供磨砂壁纸 backdrop；卡片直接走纯色 GlassSurface。
        CompositionLocalProvider(
            LocalOverscrollFactory provides WyuNoOpOverscrollFactory,
            LocalWyuCollapseBoost provides { pull.collapseBoost },
            LocalWyuPopupMenuBackdrop provides popupMenuBackdrop,
            LocalWyuPopupCapture provides popupCapture,
        ) {
            SubcomposeLayout(
                Modifier
                    .fillMaxSize()
                    // 退出（正常返回 / 打断打开）时 live 首页作为一个整体收拢：
                    // 内容/顶栏/底栏按 travel 缩到 0.86 并淡入，欠阻尼的 travel
                    // 弹过 0 时略微放大回弹——原来画在捕获位图上的背景缩放。
                    .graphicsLayer {
                        if (isHomeRoute) {
                            val backdropPull = WyuMorphPageState.homeTravel
                            val scale = 1f - WyuMorphPageState.HomeContentShrink * backdropPull
                            scaleX = scale
                            scaleY = scale
                            alpha = WyuMorphPageState.homeContentAlpha(backdropPull)
                        }
                    },
            ) { constraints ->
                val topPlaceables = subcompose("wyu-top-bar") {
                    PageGlassBackdrop(chromeBackdrop) {
                        Box(Modifier.fillMaxWidth()) { topBar() }
                    }
                }.map { it.measure(constraints.copy(minHeight = 0)) }
                val topHeight = (topPlaceables.maxOfOrNull { it.height } ?: 0)
                    .coerceIn(0, constraints.maxHeight)
                val collapsePx = maskCollapseHeight.roundToPx()
                    .coerceAtMost(topHeight)
                // 折叠后的栏底：大标题收起后顶栏只剩折叠行，渐进模糊带和内容渐隐都
                // 以这条线为基准（对应 GlasmioPageBody 的 headerHeight = headerTop + 栏高）。
                val collapsedHeaderHeight = (topHeight - collapsePx).coerceAtLeast(0).toDp()

                val contentPlaceables = subcompose("wyu-content") {
                    // 页内内容基准坐标：挂在内容槽 Box 自己身上。一镜到底的页面
                    // mask 缩放/平移、首页收拢缩放都在它外层，卡片取相对它的布局
                    // 位置时不会被这些临时 graphicsLayer 变换带着逐帧漂移；滚动
                    // 走的是布局偏移，坐标仍会随滚动更新。
                    val contentLayoutCoordinates = remember { WyuPageContentCoordinates() }
                    CompositionLocalProvider(
                        // 普通横滑转场：实际壁纸随本页一起左右移动，页内内容玻璃改采本页的
                        // 壁纸层 backgroundBackdrop（和玻璃同一父变换，相对位置恒定）。不再
                        // 采屏幕固定的根窗口壁纸，否则玻璃纹理相对壁纸错位，且每移动一帧
                        // 都要重录滤波源；静止回根窗口壁纸。这里绝不给 chromeBackdrop：
                        // 内容层本身在 bodyBackdrop 录制范围内，采它就会采到含自己的层。
                        LocalGlassBackdrop provides contentBackdrop,
                        LocalBlurBackdrop provides contentBlurBackdrop,
                        LocalWyuCardGlassBackdrop provides restingCardGlassBackdrop,
                        LocalWyuPageContentCoordinates provides contentLayoutCoordinates,
                    ) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .then(
                                    if (recordBody) {
                                        Modifier.layerBackdropBands(
                                            bandCaptureBands,
                                            captureEnabled = true,
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .nestedScroll(pull.connection)
                                .graphicsLayer {
                                    translationY = pull.contentOffset
                                }
                                .onGloballyPositioned {
                                    contentLayoutCoordinates.value = it
                                },
                        ) {
                            // 内容渐隐不再挂在这一层：scrollEdgeContentFade 在壁纸背景上
                            // 会给整页开全屏 saveLayer + DstIn，转场两页同时跑直接掉帧。
                            // 渐隐改由顶栏模糊带那层（wyu-top-mask）一起做，见 WyuTopBarMask。
                            content(PaddingValues(top = topHeight.toDp()))
                        }
                    }
                }.map { it.measure(constraints) }

                val fraction = maxOf(currentProgress.value(), pull.collapseBoost)
                    .coerceIn(0f, 1f)
                val maxMaskHeight = (topHeight + maskExtension.roundToPx())
                    .coerceAtMost(constraints.maxHeight)
                val maskHeight = (maxMaskHeight - (collapsePx * fraction).roundToInt())
                    .coerceIn(1, maxMaskHeight)
                val maskPlaceables = subcompose("wyu-top-mask") {
                    PageGlassBackdrop(chromeBackdrop) {
                        WyuTopBarMask(
                            active = topMaskActive,
                            alpha = topMaskAlpha,
                            blur = topBarBlur && !WyuPerfFlags.on(WyuPerfFlags.TopBarMask),
                            wallpaper = backgroundBackdrop,
                            headerTop = statusBarTop,
                            headerHeight = collapsedHeaderHeight,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }.map { it.measure(Constraints.fixed(constraints.maxWidth, maskHeight)) }

                val overlayPlaceables = subcompose("wyu-overlay") {
                    PageGlassBackdrop(chromeBackdrop) {
                        Box(Modifier.fillMaxSize()) { overlay() }
                    }
                }.map { it.measure(constraints) }

                val popupPlaceables = subcompose("wyu-popup-layer") {
                    PageGlassBackdrop(fullChromeBackdrop) {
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
            PageGlassBackdrop(chromeBackdrop) { snackbarHost() }
        }
    }
}

/**
 * Lets chrome slots outside the content recording (top bar, overlay, popups)
 * sample the page behind them instead of only the window wallpaper.
 *
 * Clears [LocalWyuCardGlassBackdrop]: that shared raster is recorded from the
 * wallpaper alone and is only meant for cards inside the content recording.
 * A card placed in these slots sits outside `bodyBackdrop`, so it may safely
 * sample the content-inclusive [backdrop] instead — and must, otherwise it
 * would ignore the page body behind it.
 */
@Composable
private fun PageGlassBackdrop(
    backdrop: Backdrop,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalGlassBackdrop provides backdrop,
        LocalBlurBackdrop provides backdrop,
        LocalWyuCardGlassBackdrop provides null,
        content = content,
    )
}

@Composable
private fun WyuTopBarMask(
    active: Boolean,
    alpha: () -> Float,
    blur: Boolean,
    wallpaper: Backdrop,
    headerTop: Dp,
    headerHeight: Dp,
    modifier: Modifier = Modifier,
) {
    if (!blur) return
    // 只经 PageGlassBackdrop(chromeBackdrop) 取源，和顶栏/底栏/overlay 同一口径。
    // 半径取 GlasmioPageBody / progressiveBlurBackdrop 的默认 10dp。
    // 内容渐隐也并进这一层：在模糊带之上按壁纸层补回顶部渐变，等价于 demo 的
    // scrollEdgeContentFade（顶部内容等效淡出到 25%），但只在顶栏带高度内离屏。
    Box(
        modifier
            .progressiveBlurBackdrop(
                backdrop = LocalGlassBackdrop.current,
                active = active,
                alpha = alpha,
                maxRadius = 8.dp,
                samplingScale = { _, _ -> 0.25f },
            )
            .wyuTopBarContentFade(
                wallpaper = wallpaper,
                alpha = alpha,
                headerTop = headerTop,
                headerHeight = headerHeight,
            ),
    )
}

/**
 * 顶栏带内的内容渐隐：模糊带画完后，用 [wallpaper] 在 [headerTop]..[headerHeight]
 * 区间按 [alpha] 线性叠回壁纸（顶部保留 75%，底部 0）。模糊带本身在顶部不透明，
 * 叠上 75% 壁纸后顶部 ≈ 75% 壁纸 + 25% 模糊带，与 demo 的「内容淡出 75% 再模糊」
 * 观感一致。离屏范围只有本节点高度（顶栏带），不会像内容层那样覆盖整页。
 */
private fun Modifier.wyuTopBarContentFade(
    wallpaper: Backdrop,
    alpha: () -> Float,
    headerTop: Dp,
    headerHeight: Dp,
): Modifier = this then WyuTopBarContentFadeElement(wallpaper, alpha, headerTop, headerHeight)

private class WyuTopBarContentFadeElement(
    val wallpaper: Backdrop,
    val alpha: () -> Float,
    val headerTop: Dp,
    val headerHeight: Dp,
) : ModifierNodeElement<WyuTopBarContentFadeNode>() {
    override fun create(): WyuTopBarContentFadeNode =
        WyuTopBarContentFadeNode(wallpaper, alpha, headerTop, headerHeight)

    override fun update(node: WyuTopBarContentFadeNode) {
        node.wallpaper = wallpaper
        node.alpha = alpha
        node.headerTop = headerTop
        node.headerHeight = headerHeight
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "wyuTopBarContentFade"
        properties["headerTop"] = headerTop
        properties["headerHeight"] = headerHeight
    }

    override fun equals(other: Any?): Boolean = this === other || (
        other is WyuTopBarContentFadeElement &&
            wallpaper == other.wallpaper &&
            alpha == other.alpha &&
            headerTop == other.headerTop &&
            headerHeight == other.headerHeight
        )

    override fun hashCode(): Int {
        var result = wallpaper.hashCode()
        result = 31 * result + alpha.hashCode()
        result = 31 * result + headerTop.hashCode()
        result = 31 * result + headerHeight.hashCode()
        return result
    }
}

private class WyuTopBarContentFadeNode(
    var wallpaper: Backdrop,
    var alpha: () -> Float,
    var headerTop: Dp,
    var headerHeight: Dp,
) : DrawModifierNode, GlobalPositionAwareModifierNode, Modifier.Node() {
    private var layoutCoordinates: LayoutCoordinates? = null

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (coordinates.isAttached) layoutCoordinates = coordinates
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val reveal = alpha().coerceIn(0f, 1f)
        if (reveal <= 0f) return
        val coordinates = layoutCoordinates?.takeIf { it.isAttached } ?: return
        val top = headerTop.toPx().coerceIn(0f, (size.height - 1f).coerceAtLeast(0f))
        val bottom = headerHeight.toPx().coerceAtLeast(top + 1f)
        val fadeHeight = ceil(minOf(size.height, bottom)).coerceAtLeast(1f)
        val canvas = drawContext.canvas.nativeCanvas
        val save = canvas.saveLayer(0f, 0f, size.width, fadeHeight, null)
        try {
            with(wallpaper) {
                drawBackdrop(density = this@draw, coordinates = coordinates)
            }
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = reveal * 0.75f),
                        Color.White.copy(alpha = 0f),
                    ),
                    startY = top,
                    endY = bottom,
                ),
                size = Size(size.width, fadeHeight),
                blendMode = BlendMode.DstIn,
            )
        } finally {
            canvas.restoreToCount(save)
        }
    }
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

/**
 * 顶栏标题折叠断点，换算自 Glasmio demo 的 GlasmioHeaderCollapseDefaults：
 * 滚动越过 56dp 收起、回到 24dp 以内才展开。rememberWyuCollapseFraction 的
 * 折叠区间是 64dp，所以断点落在连续进度的 56/64 与 24/64。
 */
private const val WyuHeaderCollapseEnterFraction = 56f / 64f
private const val WyuHeaderCollapseExitFraction = 24f / 64f

/** GlasmioHeaderCollapseDefaults.Spring：SwiftUI Spring(duration: 0.416, bounce: 0.25)。 */
private val WyuHeaderCollapseSpring = spring<Float>(dampingRatio = 0.75f, stiffness = 228.125f)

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
    val boost = LocalWyuCollapseBoost.current
    // Glasmio demo 的标题收起是断点状态机而不是逐帧跟手：越过进入断点播一次
    // spring 收起到 1，回退到退出断点以内才展开；滚动停在阈值附近不会反复触发。
    // 输入仍是页面已有的连续折叠进度，所以分页混合与下拉脉冲都能直接接上。
    // 折叠值只经 snapshotFlow 读、只存进 Animatable（graphicsLayer 里按 draw 读取），
    // 不在 composition 里订阅滚动状态，滚动不会重组顶栏。
    val currentCollapsedFraction = rememberUpdatedState(collapsedFraction)
    val collapse = remember { Animatable(0f) }
    val collapseTarget = remember { mutableStateOf(false) }
    val collapseInitialized = remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        snapshotFlow { currentCollapsedFraction.value() }.collect { fraction ->
            val next = when {
                fraction >= WyuHeaderCollapseEnterFraction -> true
                collapseTarget.value -> fraction > WyuHeaderCollapseExitFraction
                else -> false
            }
            if (!collapseInitialized.value) {
                collapseInitialized.value = true
                // 首帧直接落到真实状态（已经滚过去的页面进入时不播收起动画）。
                collapse.snapTo(if (next) 1f else 0f)
            }
            if (collapseTarget.value != next) collapseTarget.value = next
        }
    }
    LaunchedEffect(collapseTarget.value) {
        if (!collapseInitialized.value) return@LaunchedEffect
        collapse.animateTo(
            targetValue = if (collapseTarget.value) 1f else 0f,
            animationSpec = WyuHeaderCollapseSpring,
        )
    }
    // 短页无滚动余量时的下拉脉冲（collapseBoost）仍按连续值叠加在 spring 进度上。
    val effectiveFraction: () -> Float = {
        (collapse.value + boost()).coerceIn(0f, 1f)
    }
    // 顶栏玻璃按钮交给根层 header overlay（参考 Glasmio demo 的 HeaderGroup）：页内只
    // 留同尺寸占位，按钮固定在屏幕预定位置播出现/切换/退出动画，不再跟着页面平移。
    // 一镜到底（morph）期间回到页内渲染，让按钮跟着页面遮罩一起缩放。
    val headerPortal = LocalWyuHeaderPortal.current
    val headerRoute = LocalWyuMorphRoute.current
    // 顶栏玻璃按钮的转场动画永久关闭（2026-12-21 用户要求）：不再交给根层
    // header overlay 播放固定位置/脉冲缩放/交叉淡入淡出动画，改为页内直接渲染、
    // 随页面一起平移，即引入该 overlay 之前的行为。需恢复时把下面这行改回原来的
    // useHeaderOverlay 计算即可。
    val useHeaderOverlay = false
    val headerSlot = if (useHeaderOverlay) headerPortal!!.slot(headerRoute!!) else null
    val headerOwner = remember(headerRoute) { Any() }
    if (headerSlot != null) {
        headerSlot.claim(headerOwner)
        headerSlot.leading = navigationIcon?.let {
            WyuHeaderActionContent("navigation", "navigation", it)
        }
        headerSlot.floating = floatingAction?.let {
            WyuHeaderActionContent("floating", "floating", it)
        }
        headerSlot.floatingFraction = if (floatingAction != null) effectiveFraction else { { 0f } }
        DisposableEffect(headerSlot, headerOwner) {
            onDispose { headerSlot.clear(headerOwner) }
        }
    }
    val actionRegistrar = remember(headerSlot) { headerSlot?.let { WyuHeaderActionRegistrar(it) } }
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(statusTop))
            // 折叠栏三层布局：左导航、居中标题、右操作。标题始终以整行中心对齐，
            // 不再按「剩余空间」居中（有返回键的页面会被导航按钮整体挤偏）。
            // 标题最大宽度按两侧较宽者对称预留，避免长标题与按钮重叠，同时保持真正居中。
            Layout(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(WyuCollapsedBarHeight),
                content = {
                    Box(
                        modifier = Modifier
                            .padding(
                                start = if (navigationIcon != null) WyuNestedTitlePadding else 0.dp,
                                end = 2.dp,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (navigationIcon != null) {
                            if (useHeaderOverlay) {
                                Spacer(Modifier.size(48.dp))
                            } else {
                                navigationIcon()
                            }
                        }
                    }
                    Box {
                        WyuSwitchingTitle(
                            primary = title,
                            secondary = altTitle,
                            fraction = altFraction,
                            style = collapsedStyle,
                            baseAlpha = { 1f },
                            modifier = Modifier.graphicsLayer {
                                // GlasmioTopBar 折叠标题：随收起淡入 + 0.92→1 放大 + 8dp→0 模糊。
                                // 非大标题页面没有展开态，始终按 1 显示。
                                val p = if (largeTitle) effectiveFraction() else 1f
                                alpha = p
                                val s = 0.92f + 0.08f * p
                                scaleX = s
                                scaleY = s
                                transformOrigin = TransformOrigin(0.5f, 0.5f)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                    !WyuPerfFlags.on(WyuPerfFlags.TitleBlur)
                                ) {
                                    val blurPx = 8.dp.toPx() * (1f - p)
                                    clip = blurPx >= 0.5f
                                    renderEffect = if (blurPx >= 0.5f) {
                                        createAnimatedBlurComposeRenderEffect(
                                            blurPx,
                                            Shader.TileMode.CLAMP,
                                            size,
                                        )
                                    } else {
                                        null
                                    }
                                }
                            },
                        )
                    }
                    Row(
                        modifier = Modifier.padding(end = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (useHeaderOverlay) {
                            CompositionLocalProvider(LocalWyuHeaderActionRegistrar provides actionRegistrar) {
                                actions()
                            }
                        } else {
                            actions()
                        }
                    }
                },
            ) { measurables, constraints ->
                val loose = constraints.copy(minWidth = 0, minHeight = 0)
                val leadingPlaceable = measurables[0].measure(loose)
                val titleMeasurable = measurables[1]
                val trailingPlaceable = measurables[2].measure(loose)
                val titleGap = 8.dp.roundToPx()
                val reserved = maxOf(leadingPlaceable.width, trailingPlaceable.width) + titleGap
                val titleMaxWidth = (constraints.maxWidth - reserved * 2).coerceAtLeast(0)
                val titlePlaceable = titleMeasurable.measure(
                    loose.copy(maxWidth = titleMaxWidth),
                )
                layout(constraints.maxWidth, constraints.maxHeight) {
                    leadingPlaceable.placeRelative(
                        0,
                        (constraints.maxHeight - leadingPlaceable.height) / 2,
                    )
                    trailingPlaceable.placeRelative(
                        constraints.maxWidth - trailingPlaceable.width,
                        (constraints.maxHeight - trailingPlaceable.height) / 2,
                    )
                    titlePlaceable.placeRelative(
                        (constraints.maxWidth - titlePlaceable.width) / 2,
                        (constraints.maxHeight - titlePlaceable.height) / 2,
                    )
                }
            }
            if (largeTitle) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(WyuLargeTitleHeight)
                        .padding(start = WyuLargeTitlePadding, end = 24.dp),
                ) {
                    WyuSwitchingTitle(
                        primary = title,
                        secondary = altTitle,
                        fraction = altFraction,
                        style = largeStyle,
                        baseAlpha = { 1f },
                        modifier = Modifier.graphicsLayer {
                            // demo SampleLargeTitle：大标题留在原地淡出 + 0.96 缩放 + 6dp 模糊，
                            // 不再做跨顶栏的缩放位移，和折叠标题的淡入互补。
                            val c = effectiveFraction()
                            alpha = 1f - c
                            val s = 1f - 0.04f * c
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            scaleX = s
                            scaleY = s
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                !WyuPerfFlags.on(WyuPerfFlags.TitleBlur)
                            ) {
                                val blurPx = 6.dp.toPx() * c
                                clip = blurPx >= 0.5f
                                renderEffect = if (blurPx >= 0.5f) {
                                    createAnimatedBlurComposeRenderEffect(
                                        blurPx,
                                        Shader.TileMode.CLAMP,
                                        size,
                                    )
                                } else {
                                    null
                                }
                            }
                        },
                    )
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
                if (useHeaderOverlay) {
                    Spacer(Modifier.size(48.dp))
                } else {
                    floatingAction()
                }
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
) {
    val blurPx = with(LocalDensity.current) { 10.dp.toPx() }
    Box(modifier) {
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
internal fun WyuTopBarGlassButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    menuAnchor: GlasmioMenuAnchorState? = null,
    iconSize: Dp = 24.dp,
) {
    val registrar = LocalWyuHeaderActionRegistrar.current
    if (registrar != null) {
        // 由根层 header overlay 渲染：页内只登记参数并留 48dp 空占位，标题与布局不变。
        val token = remember { Any() }
        val spec = remember(icon, contentDescription, enabled, menuAnchor) {
            WyuHeaderActionSpec(
                key = contentDescription,
                visualKey = contentDescription + "|" + icon.systemName + if (icon.mirrored) ":m" else "",
                icon = icon,
                contentDescription = contentDescription,
                enabled = enabled,
                menuAnchor = menuAnchor,
            )
        }
        registrar.attach(token, spec, onClick, iconSize)
        DisposableEffect(registrar, token) {
            onDispose { registrar.detach(token) }
        }
        Box(modifier.size(48.dp))
        return
    }
    val onSurface = WyuColorScheme.current.onSurface
    val view = LocalView.current
    val trigger = {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        onClick()
    }
    Box(
        modifier = modifier
            .size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlasmioIconButton(
            onClick = trigger,
            modifier = Modifier
                .then(
                    if (menuAnchor != null) {
                        Modifier.glasmioMenuAnchor(menuAnchor, onOpenMenu = trigger)
                    } else {
                        Modifier
                    },
                )
                .semantics(mergeDescendants = true) {
                    this.contentDescription = contentDescription
                    role = Role.Button
                },
            enabled = enabled,
            sampleBackdrop = !WyuPerfFlags.on(WyuPerfFlags.TopBarGlass),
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
 *
 * 页面上的胶囊按钮默认走实时玻璃（实时采样页面内容/壁纸）；只有 sheet 内容
 * 经 [LocalWyuSolidButtons] 才回退纯色。禁用/按压的整钮 alpha 与形变逻辑不变。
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
    val solidGlassTint = wyuSolidButtonColor(
        tint = WyuColorScheme.current.surfaceContainer,
        strength = 0.55f,
    )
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
            // 预设壁纸 sampleBackdrop=false + 同源纯色；自定义壁纸 tint=null 保持实时采样。
            navigationSurfaceColor = solidGlassTint,
            sampleBackdrop = solidGlassTint == null,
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
    menuAnchor: GlasmioMenuAnchorState? = null,
) {
    WyuTopBarGlassButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        menuAnchor = menuAnchor,
    )
}


/**
 * 顶栏继续复用底栏的 GlasmioNavigationBar 玻璃、选中胶囊、透镜弹性与拖拽手势，
 * 但底栏组件写死了「图标 + 文字」。顶栏不要图标：把库内内容的 content 色调成透明，
 * 并把它的 SfIcon 解析成空矢量（仍保留布局，供库计算选中几何），再在同一个 Box
 * 上层用等分 Row 画纯文字标签。下层的点击、语义与选中透镜完全保留。
 */
private val WyuEmptyComposeGlyph: ComposeImageVector =
    ComposeImageVector.Builder(
        name = "WyuEmptyGlyph",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).build()

private val WyuInvisibleIconResolver = GlasmioIconResolver { WyuEmptyComposeGlyph }

/** 58dp 的底栏纵向压到约 36dp（0.62×），选中胶囊随库的 dp 几何一起变细。 */
private const val WyuTopTabsDensityScale = 0.62f

/** 与库内部 4dp 的 NavigationBarContentInset 等比例，标签中心对正选中胶囊。 */
private val WyuTopTabsLabelInset = 4.dp * WyuTopTabsDensityScale

/** 胶囊切换条拖动时的状态：松手切换时不要再补一次点击震动。 */
private class WyuTabDragState {
    var dragging: Boolean = false
}

/**
 * 原生 GlasmioNavigationBar 自带拖动预览和松手切换，这里只在外层旁路监听手指位置：
 * 拖动过程中每滑到一个新项目触发一次 CLOCK_TICK，不消费事件、不干扰原生手势。
 * [state] 记住本次手势是否处于拖动，让松手回调不再重复震动。
 */
@Composable
private fun wyuTabDragHaptic(
    itemCount: Int,
    state: WyuTabDragState,
): Modifier {
    if (itemCount <= 1) return Modifier
    val view = LocalView.current
    return Modifier.pointerInput(itemCount) {
        val lastIndex = itemCount - 1
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial,
            )
            state.dragging = false
            val cellPx = size.width / itemCount.toFloat()
            if (cellPx <= 0f) return@awaitEachGesture
            val downIndex = (down.position.x / cellPx).toInt().coerceIn(0, lastIndex)
            var lastTick = downIndex
            var dragActive = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.changedToUpIgnoreConsumed() || !change.pressed) break
                val dx = change.position.x - down.position.x
                val dy = change.position.y - down.position.y
                if (!dragActive) {
                    if (abs(dx) > viewConfiguration.touchSlop && abs(dx) > abs(dy)) {
                        dragActive = true
                        state.dragging = true
                    } else if (abs(dy) > viewConfiguration.touchSlop) {
                        break
                    }
                }
                if (dragActive) {
                    val tick = (change.position.x / cellPx).toInt().coerceIn(0, lastIndex)
                    if (tick != lastTick) {
                        lastTick = tick
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                }
            }
        }
    }
}

/**
 * Thin, text-only liquid-glass tabs for the top of a page.
 *
 * The outer material, selected-item lens and draggable indicator are the same
 * [GlasmioNavigationBar] used by [WyuNavigatorBar]. [WyuTopTabsDensityScale]
 * only shrinks the library's dp geometry (58dp -> about 36dp) and fonts inside
 * are hidden; the visible labels are drawn at their own 13sp on top, so they
 * stay readable in a thinner capsule. The backdrop is the same live page
 * backdrop as the bottom bar.
 */
@Composable
fun WyuFloatingTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") selectionFraction: (() -> Float)? = null,
    @Suppress("UNUSED_PARAMETER") lightThumb: Boolean = false,
) {
    if (options.isEmpty()) return
    val items = remember(options) {
        options.mapIndexed { index, label ->
            GlasmioTabItem(key = index, label = label, symbol = SfSymbol.Star)
        }
    }
    val safeIndex = selectedIndex.coerceIn(0, options.lastIndex)
    // The bar always rests expanded; the compact endpoint is only an API input.
    val compactProgress = remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val tabDensity = remember(density) {
        Density(
            density = density.density * WyuTopTabsDensityScale,
            fontScale = density.fontScale / WyuTopTabsDensityScale,
        )
    }
    val glassColors = LocalGlassColors.current
    val scheme = WyuColorScheme.current
    val view = LocalView.current
    val dragState = remember { WyuTabDragState() }
    val selectWithHaptic: (Int) -> Unit = { index ->
        if (!dragState.dragging) WyuHaptics.tap(view)
        onSelect(index)
    }
    val dragHaptic = wyuTabDragHaptic(items.size, dragState)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(dragHaptic),
    ) {
        CompositionLocalProvider(
            LocalDensity provides tabDensity,
            LocalGlasmioIconResolver provides WyuInvisibleIconResolver,
            LocalGlassColors provides glassColors.copy(content = Color.Transparent),
        ) {
            GlasmioNavigationBar(
                items = items,
                selectedKey = safeIndex,
                onSelected = selectWithHaptic,
                onReselect = null,
                onExpand = {},
                compactProgress = compactProgress,
                compactSize = 48.dp,
                modifier = Modifier.fillMaxWidth(),
                backdrop = if (WyuPerfFlags.on(WyuPerfFlags.NavBarGlass)) {
                    emptyBackdrop()
                } else {
                    LocalGlassBackdrop.current
                },
            )
        }
        Row(
            modifier = Modifier
                .matchParentSize()
                .padding(horizontal = WyuTopTabsLabelInset)
                .clearAndSetSemantics {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == safeIndex
                val labelColor by animateColorAsState(
                    targetValue = if (selected) scheme.primary else scheme.onSurface.copy(alpha = 0.86f),
                    animationSpec = tween(180),
                    label = "topTabLabelColor",
                )
                Text(
                    text = label,
                    color = labelColor,
                    style = TextStyle(fontSize = 13.sp, lineHeight = 16.sp),
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** 滑块形变后的姿态（在滑块自身像素尺寸下计算）。 */

/** 全局动画默认速率：0.9 = 比原先 1.0 慢约 11%，时长按 1/speed 计算；
 *  adb settings 的 wyu_motion_speed 仍可显式覆盖。 */
const val WyuDefaultMotionSpeed = 0.9f

object WyuMotion {
    /**
     * Live motion speed. Read inside composition, so a change re-runs whatever
     * computed a duration or a spring from it. Tune it from the shell with
     * "settings put global wyu_motion_speed 0.3" (smaller = slower);
     * [com.wyutools.app.MainActivity] mirrors the setting here live. When the
     * setting is absent the app now uses [WyuDefaultMotionSpeed] (a little slower).
     */
    var speed by androidx.compose.runtime.mutableStateOf(WyuDefaultMotionSpeed)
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
    val sliding = LocalWyuPageSliding.current
    val skipWallpaper = sliding && WyuPerfFlags.on(WyuPerfFlags.SkipWallpaperOnSlide)
    Box(
        modifier
            .fillMaxSize()
            .then(
                when {
                    customWallpaper != null && !skipWallpaper -> Modifier.drawBehind {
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
/** 上下越界滑动最大行程相对屏高的比例（1.0 = 原值）。 */
private const val WyuOverscrollRangeScale = 0.8f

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
                            stretchPulse -> (velocityY * 1.0f).coerceIn(-7000f, 7000f)
                            else -> (velocityY * 0.65f).coerceIn(-6000f, 6000f)
                        }
                        animate(
                            initialValue = stretchRaw,
                            targetValue = 0f,
                            initialVelocity = velocity,
                            animationSpec = if (stretchPulse) {
                                spring(dampingRatio = 0.72f, stiffness = 210f)
                            } else {
                                spring(dampingRatio = 0.86f, stiffness = 350f)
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
            // 默认卡片主题（预设壁纸固定、自定义由设置选择）下底栏独立保持旧液态
            // 玻璃的通透档(diffusion0)，不跟随页面其它玻璃的实时/磨砂档位。
            // 预设壁纸的生效主题同 WyuGlass.Card / WyuRoutePage 一样按壁纸校正。
            val wallpaper by WyuAppearance.wallpaper.collectAsState()
            val storedCardTheme by WyuAppearance.cardTheme.collectAsState()
            val cardTheme = if (wallpaper != WyuWallpaper.Custom) {
                WyuCardTheme.Default
            } else {
                storedCardTheme
            }
            val baseAppearance = LocalGlassAppearance.current
            val barAppearance = remember(baseAppearance, cardTheme) {
                if (cardTheme == WyuCardTheme.Default) {
                    baseAppearance.copy(glassDiffusion = 0f)
                } else {
                    baseAppearance
                }
            }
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
    val view = LocalView.current
    val dragState = remember { WyuTabDragState() }
    val selectWithHaptic: (Int) -> Unit = { index ->
        if (!dragState.dragging) WyuHaptics.tap(view)
        onSelect(index)
    }
    val dragHaptic = wyuTabDragHaptic(items.size, dragState)
    Box(
        modifier = modifier.fillMaxWidth().padding(bottom = bottomMargin),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // 转场期间底栏玻璃冻结成起始帧的渲染结果，不再每帧重跑着色器和它的整屏采样源。
        // 默认关：实测冻结底栏要多花一次 readback，首帧 GPU 反而更抖；卡片侧同理但
        // 只在真正采 backdrop 时才触发，Custom 壁纸 / 通透 / 着色主题下才有收益。
        val navFreezing = WyuPerfFlags.on(WyuPerfFlags.NavBarFreeze) &&
            (LocalWyuPageSliding.current || WyuMorphPageState.morphActive)
        CompositionLocalProvider(
            LocalGlassAppearance provides barAppearance,
            // 底栏玻璃的 backdrop 采样降为 1/2（几何/文字/高光保持原生分辨率）。
            // 2K 下底栏是常驻实时采样的大面积玻璃，这一项直接省掉约 3/4 的采样像素。
            LocalGlassSamplingScaleMultiplier provides 0.5f,
        ) {
            WyuTransitionFreeze(freezing = navFreezing) {
                GlasmioNavigationBar(
                    items = items,
                    selectedKey = selectedIndex,
                    onSelected = selectWithHaptic,
                    onReselect = selectWithHaptic,
                    onExpand = {},
                    compactProgress = compactProgress,
                    compactSize = 48.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .then(dragHaptic),
                    backdrop = if (WyuPerfFlags.on(WyuPerfFlags.NavBarGlass)) {
                        emptyBackdrop()
                    } else {
                        LocalGlassBackdrop.current
                    },
                )
            }
        }
    }
}
