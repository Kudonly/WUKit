package com.wyutools.app.ui

import android.os.Build
import android.view.RoundedCorner
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.LocalGlassContentColor
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassSamplingScaleMultiplier
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioTextField

/**
 * 大卡片原生玻璃的采样倍率：在 Glasmio 自适应采样率（1/4~1/2）之上再乘 0.5，
 * 实际 backdrop 纹理降到 1/8~1/4。只降效果纹理，圆角轮廓/文字/高光仍原生分辨率。
 * 仅作用于 WyuGlass.Card 的实时 GlassSurface，不动底栏和顶栏小控件。
 */
private const val WyuLargeCardSamplingScaleMultiplier = 0.5f
private const val CardGlassAlpha = 0.55f
private const val CardSoftGlassAlpha = 0f

/**
 * 玻璃控件（顶栏圆钮、胶囊、分段控件）压在模糊层上的底色。
 *
 * 原来这里写死 `Color.White`，浅色下没问题，深色下就成了一块发白的灰片，
 * 跟旁边同为玻璃材质的卡片完全不像一类东西。现在直接取卡片的容器色
 * （浅色白、深色 #242424）再套卡片同一档不透明度：控件与卡片在任何模式下
 * 都是同一块玻璃。
 */
internal const val SoftGlassWhiteTintAlpha = 0.64f
private const val CardSoftGlassBlurScale = 0.6f// All soft-glass surfaces sample the backdrop at 1/2 resolution. Cards used to
// step down to 1/4, but there the corner rim lighting quantised into visible
// burrs once upscaled, so they stay at 1/2 too. miuix-blur only supports
// 1/2/4/8/16.
private const val CardSoftGlassDownscale = 2
private const val ButtonGlassAlpha = 0.78f

/**
 * sheet 内的按钮一律走纯色玻璃（含自定义壁纸）：sheet 是独立窗口，实时采样
 * 容易采到窗口外的内容；纯色 + 主题色烘色更稳。sheet content 外层置 true。
 */
internal val LocalWyuSolidButtons = staticCompositionLocalOf { false }

/**
 * Miuix renders card and button surfaces with its continuous-corner squircle,
 * so the blur underneath must share that silhouette; a plain rounded rect
 * leaves visible slivers at the four corners.
 */
internal class WyuSquircleShape(private val cornerRadius: Dp) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        if (size.width <= 0f || size.height <= 0f) return Outline.Rectangle(Rect.Zero)
        return ContinuousRoundedRectangle(cornerRadius).createOutline(size, layoutDirection, density)
    }
}

/**
 * 按钮轮廓：普通圆角沿用小圆角 squircle；圆角已经到短边一半（胶囊、圆形钮）时
 * 换成标准圆弧圆角。
 *
 * 连续圆角在大半径（= 短边一半）时四角曲线会在边中点挤出一道接缝，渲染出来就是
 * 圆角过渡处的一圈毛边；玻璃着色器按解析圆角裁剪，标准圆弧也能和着色器完全对齐。
 */
internal class WyuButtonShape(private val cornerRadius: Dp) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        if (size.width <= 0f || size.height <= 0f) return Outline.Rectangle(Rect.Zero)
        val radius = with(density) { cornerRadius.toPx() }
        val maxRadius = minOf(size.width, size.height) * 0.5f
        return if (radius >= maxRadius - 0.01f) {
            Outline.Rounded(
                RoundRect(
                    rect = Rect(0f, 0f, size.width, size.height),
                    cornerRadius = CornerRadius(maxRadius, maxRadius),
                ),
            )
        } else {
            ContinuousRoundedRectangle(cornerRadius).createOutline(size, layoutDirection, density)
        }
    }
}

/**
 * 把任意 [Shape] 的轮廓摊成一条 [Path]。
 *
 * 玻璃着色器按路径裁剪（squircle 走 `Outline.Generic`），三处画玻璃的地方
 * 原来各自抄了一遍这个 `when`。
 */
internal fun Shape.wyuOutlinePath(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
): Path = when (val outline = createOutline(size, layoutDirection, density)) {
    is Outline.Generic -> Path().apply { addPath(outline.path) }
    is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
    is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
}

internal const val CardBlurRadius = 38f
private const val ButtonBlurRadius = 30f
// Same live blur radius as the top-bar glass buttons, so a pill sitting next
// to them reads as the same material instead of a softer, card-like surface.
private const val TopBarGlassBlurRadius = 24f

/**
 * iOS ships an icon corner of 22.37% of the side, but that figure is the
 * *visual* radius of the quintic squircle. A continuous-corner path reads
 * rounder than an arc at the same nominal radius, so the nominal value is the
 * visual one scaled by 0.8 — verified against an arc of the same side length.
 */
internal const val WyuIconCornerRatio = 0.2237f * 0.8f

/**
 * The shared silhouette for a square tinted tile (a tool icon, an app icon).
 * Use it together with [rememberWyuIconShape] so the path is built once.
 */
internal fun wyuIconShape(side: Dp): Shape = WyuSquircleShape(side * WyuIconCornerRatio)

@Composable
internal fun rememberWyuIconShape(side: Dp): Shape = remember(side) { wyuIconShape(side) }

/** Same silhouette, but with the radius given directly — for tiles that are
 *  deliberately rounder than the shared ratio. */
@Composable
internal fun rememberWyuSquircle(radius: Dp): Shape = remember(radius) { WyuSquircleShape(radius) }

/** Corner every full-bleed surface has to land on: the sheets pushed by the
 *  navigator and the window a card opens into. Read from the panel itself on
 *  API 31+, so a phone with tighter or rounder body corners is followed instead
 *  of guessed; devices that cannot report one share the sheets' fallback. */
internal val WyuNavPageCornerFallback = 48.dp

@Composable
internal fun rememberDisplayCornerPx(): Float {
    val view = LocalView.current
    val density = LocalDensity.current
    return remember(view, density) {
        val reported = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            0
        } else {
            runCatching {
                val display = view.display ?: return@runCatching 0
                intArrayOf(
                    RoundedCorner.POSITION_TOP_LEFT,
                    RoundedCorner.POSITION_TOP_RIGHT,
                    RoundedCorner.POSITION_BOTTOM_LEFT,
                    RoundedCorner.POSITION_BOTTOM_RIGHT,
                ).maxOfOrNull { display.getRoundedCorner(it)?.radius ?: 0 } ?: 0
            }.getOrDefault(0)
        }
        if (reported > 0) reported.toFloat() else with(density) { WyuNavPageCornerFallback.toPx() }
    }
}

/** One corner radius for every card in the app, one step below the dialogs' 32dp. */
internal val WyuCardCornerRadius = 28.dp

// Rim values tuned for cards are larger than a short pill is tall: a 40dp band
// would spend its whole height inside the rim, and the top edge then samples
// outside the captured layer and stays unfilled. These are the numbers the 38dp
// segmented pill uses, which is the same height class as the week capsule.
private const val CompactGlassEdgePx = 40f
private const val CompactGlassEdgePow = 2.2f
private const val CompactGlassRefractionPx = 56f
private const val CompactGlassReflectionPx = 800f
private const val CompactGlassBlurRadius = 30f

/**
 * Frosted-glass variants of Miuix's card and button. They stay identical to the
 * originals unless a wallpaper-only backdrop is published, which only happens
 * while a custom wallpaper is active.
 *
 * Both kinds of card share this entry point: the glass-only knobs
 * ([samplePageContent], [compactGlass]) and the press parameters are optional,
 * and a plain container still takes Miuix's non-interactive path.
 *
 * [samplePageContent] and a click are mutually exclusive. A surface that reads
 * the live page cannot also be recorded as part of that page — the glass would
 * end up sampling a layer that contains its own copy.
 *
 * [glassChildren] opts a preset-wallpaper card into exporting its surface for
 * descendants that explicitly sample `LocalGlassBackdrop` / `LocalBlurBackdrop`.
 * Preset cards and their wrapped buttons are solid glass now, so the exported
 * surface layer is on demand there. Custom-wallpaper photos keep the live path
 * and still export it, because their buttons and capsules sample the card face.
 *
 * [liveBackdrop] forces the live glass material even on preset wallpapers and
 * supplies the sampled source explicitly. A bottom sheet uses it for cards
 * that should sit as Gaussian-blurred glass over the sheet surface instead of
 * being flat colour fills. Leaving it null preserves every existing card path.
 * [forceSolidGlass] returns a card to the solid-colour glass recipe even on a
 * custom wallpaper; the physical-test sheet keeps it on because its sheet
 * surface is opaque at every detent.
 *
 * [WyuCardTheme] controls card surfaces while its named global tiers also
 * colour other glass via MainActivity. On the single Default wallpaper, the
 * Default theme draws a plain demo-style solid card (no GlassSurface at all).
 * On custom wallpaper Default keeps the static frosted bitmap fallback; Clear/
 * 通透 and SoftGlass/着色 keep RegularMedium native glass, never the fully
 * transparent Clear material. Sheet-forced solids still win.
 */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = WyuCardCornerRadius,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    colors: CardColors = CardDefaults.defaultColors(),
    @Suppress("UNUSED_PARAMETER") samplePageContent: Boolean = false,
    @Suppress("UNUSED_PARAMETER") compactGlass: Boolean = false,
    @Suppress("UNUSED_PARAMETER") pressFeedbackType: PressFeedbackType = PressFeedbackType.None,
    @Suppress("UNUSED_PARAMETER") showIndication: Boolean = false,
    @Suppress("UNUSED_PARAMETER") holdDownState: Boolean = false,
    glassChildren: Boolean = false,
    liveBackdrop: Backdrop? = null,
    forceSolidGlass: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = LocalWyuDarkTheme.current
    val scheme = WyuColorScheme.current
    // 深色下展开后的体测 sheet 背景是不透明深灰，默认 surfaceContainer 会和背景糊在一起；
    // 强制纯色的卡片抬高一级到 surfaceContainerHigh，保持同色系但能清楚分辨卡片轮廓。
    val baseContainer = if (dark) {
        if (forceSolidGlass) scheme.surfaceContainerHigh else scheme.surfaceContainer
    } else {
        Color.White
    }
    val customTint = colors.color.takeIf {
        it.alpha > 0.01f && it != baseContainer && it != scheme.surfaceContainer
    }
    // 默认=main 的静态高斯磨砂壁纸卡（只改卡片）；通透/着色由 WyuRoutePage
    // 对整页所有玻璃控件统一应用。默认壁纸固定默认主题，忽略此前保存的卡片主题。
    val storedCardTheme by WyuAppearance.cardTheme.collectAsState()
    val wallpaper = LocalWyuWallpaper.current
    val cardTheme = if (wallpaper != WyuWallpaper.Custom) WyuCardTheme.Default else storedCardTheme
    // 预设壁纸的 Default 卡仍走静态纯色（main 的低开销默认）；Clear/SoftGlass
    // 是用户明确选择的玻璃卡主题，即使预设壁纸也走实时玻璃。
    val themedLiveGlass = liveBackdrop == null && !forceSolidGlass &&
        (cardTheme == WyuCardTheme.Clear || cardTheme == WyuCardTheme.SoftGlass)
    val solidGlass = liveBackdrop == null && (
        forceSolidGlass || (wallpaper != WyuWallpaper.Custom && !themedLiveGlass)
    )
    // 取色固定、只跟壁纸/深浅/customTint 走，remember 缓存避免每次重组重算。
    // 不再读通透度 LocalGlassAppearance：调通透度不会触发每张卡片重算颜色。
    val solidColor = remember(dark, wallpaper, customTint, solidGlass) {
        if (solidGlass) wallpaper.glassStateColor(dark, customTint) else null
    }
    val tap: (() -> Unit)? = if (onClick != null) hapticClick(action = onClick) else null
    val shape = remember(cornerRadius) { ContinuousRoundedRectangle(cornerRadius) }
    val defaultCardFallback = LocalWyuBlurCardBackdrop.current
    if (cardTheme == WyuCardTheme.Default && defaultCardFallback != null &&
        liveBackdrop == null && !forceSolidGlass && !glassChildren &&
        onLongPress == null && !LocalWyuSolidButtons.current
    ) {
        WyuBlurGlassCard(
            modifier = modifier,
            shape = shape,
            backdrop = defaultCardFallback,
            dark = dark,
            tint = customTint,
            contentColor = colors.contentColor,
            insideMargin = insideMargin,
            onClick = tap,
            content = content,
        )
        return
    }
    // 只有 demo 风格「默认」壁纸的普通卡片直接画纯色、完全不创建 GlassSurface。
    // 「晨雾」虽然同样固定默认主题，但保留原来的纯色玻璃：继续走下面 solidGlass 的
    // GlassSurface(RegularMedium, sampleBackdrop=false, 晨雾玻璃代表色)。
    if (cardTheme == WyuCardTheme.Default && wallpaper == WyuWallpaper.Default &&
        liveBackdrop == null && onLongPress == null && !forceSolidGlass
    ) {
        WyuSolidDefaultCard(
            modifier = modifier,
            shape = shape,
            color = customTint ?: wyuDefaultSolidCardColor(dark),
            contentColor = colors.contentColor,
            insideMargin = insideMargin,
            onClick = tap,
            content = content,
        )
        return
    }
    // 卡片内的玻璃控件（按钮/胶囊等）采样卡片自己的表面，而不是直接采壁纸。
    // exportedBackdrop 录的是卡片表面本身（onDrawBehind + backdrop + surface/front），
    // 不含 content，所以按钮采它不会自引用。GlassSurface 内部还会把它作为
    // LocalControlLensBackdrop 提供给 content，透镜采样同样落在卡片表面上。
    //
    // 预设壁纸下卡片和包装过的按钮都已纯色化，绝大多数卡片没有子控件再读这份
    // 表面层；以前无条件导出会让库在每次绘制卡片时都 recordLayer 一整张卡片。
    // 预设卡片改为显式声明 glassChildren 才建层；自定义照片保留原来的实时路径。
    // Custom 的实时卡需要给卡内控件导出表面；强制纯色（展开后的体测 sheet）不再建层。
    val exportCardLens = glassChildren || (wallpaper == WyuWallpaper.Custom && !solidGlass)
    val cardLensBackdrop = if (exportCardLens) rememberLayerBackdrop() else null
    // 通透档遵循旧液态玻璃通透档：保持 RegularMedium 的底色/折射，
    // 不切到完全透明的 NavigationGlassMaterial.Clear。
    val cardMaterial = NavigationGlassMaterial.RegularMedium
    // ---------------------------------------------------------------------
    // 动画期间的玻璃采样预载 / 静止显示。
    //
    // 一镜到底（以及它的捕获/退场）在进行时，动态玻璃卡不再逐帧向正在
    // 缩放/变形的页面/壁纸 backdrop 重新采样。本卡在动画开始后的第一次绘制
    // 把“预定位置上的实际玻璃效果”录进自己的持久 GraphicsLayer，此后动画
    // 全程只回放这一帧；外层页面/共享元素的变换照常作用于该冻结层，所以它
    // 像转场时的底栏一样是预先算好的静态玻璃纹理，不会闪烁或跟着窗口变形
    // 重新滤波。动画结束(morphActive=false)立即丢回放、重新走真实 GlassSurface
    // 动态采样与高光。读 state 放在 draw lambda 中，动画起止只触发重绘，不重组
    // 卡片树。
    // ---------------------------------------------------------------------
    val frozenGlassLayer = rememberGraphicsLayer()
    val frozenGlassValid = remember { booleanArrayOf(false) }
    val morphFrozenModifier = Modifier.drawWithContent {
        if (WyuMorphPageState.morphActive) {
            if (!frozenGlassValid[0]) {
                frozenGlassLayer.record { this@drawWithContent.drawContent() }
                frozenGlassValid[0] = true
            }
            drawLayer(frozenGlassLayer)
        } else {
            frozenGlassValid[0] = false
            this@drawWithContent.drawContent()
        }
    }
    CompositionLocalProvider(
        LocalContentColor provides colors.contentColor,
        LocalGlassContentColor provides colors.contentColor,
    ) {
        CompositionLocalProvider(
            LocalGlassSamplingScaleMultiplier provides WyuLargeCardSamplingScaleMultiplier,
        ) {
        GlassSurface(
            modifier = modifier.then(morphFrozenModifier),
            shape = shape,
            material = cardMaterial,
            backdrop = liveBackdrop ?: LocalGlassBackdrop.current,
            navigationSurfaceColor = if (solidGlass) {
                solidColor ?: customTint ?: baseContainer
            } else {
                customTint
            },
            sampleBackdrop = !solidGlass,
            onClick = tap,
            onLongClick = onLongPress,
            contentAlignment = Alignment.TopStart,
            exportedBackdrop = cardLensBackdrop,
        ) {
            if (cardLensBackdrop != null) {
                CompositionLocalProvider(
                    LocalGlassBackdrop provides cardLensBackdrop,
                    LocalBlurBackdrop provides cardLensBackdrop,
                ) {
                    Column(modifier = Modifier.padding(insideMargin), content = content)
                }
            } else {
                Column(modifier = Modifier.padding(insideMargin), content = content)
            }
        }
        }
    }
}

/**
 * 按钮的纯色玻璃底色。预设壁纸用与卡片同源的玻璃态代表色叠当前 fill；
 * 自定义壁纸默认返回 null 走实时玻璃（照片要透出来），但 sheet 内经
 * [LocalWyuSolidButtons] 强制走纯色：用当前 fill 与主题容器色混一份稳定颜色，
 * 不采样独立 sheet 窗口之外的像素。
 */
@Composable
internal fun wyuSolidButtonColor(tint: Color, strength: Float): Color? {
    val wallpaper = LocalWyuWallpaper.current
    val dark = LocalWyuDarkTheme.current
    val forceSolid = LocalWyuSolidButtons.current
    val scheme = WyuColorScheme.current
    if (wallpaper == WyuWallpaper.Custom && !forceSolid) return null
    return remember(wallpaper, dark, tint, strength, forceSolid, scheme) {
        if (wallpaper == WyuWallpaper.Custom) {
            // 自定义壁纸没有固定色标：以主题容器色为玻璃底，叠按钮强调色。
            val base = scheme.surfaceContainer
            val overlay = (strength * 0.9f).coerceIn(0f, 1f)
            Color(
                base.red + (tint.red - base.red) * overlay,
                base.green + (tint.green - base.green) * overlay,
                base.blue + (tint.blue - base.blue) * overlay,
                1f,
            )
        } else {
            wallpaper.glassStateColor(dark, tint.copy(alpha = strength))
        }
    }
}

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER") cornerRadius: Dp = ButtonDefaults.CornerRadius,
    @Suppress("UNUSED_PARAMETER") minWidth: Dp = ButtonDefaults.MinWidth,
    minHeight: Dp = ButtonDefaults.MinHeight,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    @Suppress("UNUSED_PARAMETER") insideMargin: PaddingValues = ButtonDefaults.InsideMargin,
    @Suppress("UNUSED_PARAMETER") dragDeform: Boolean = true,
    @Suppress("UNUSED_PARAMETER") consumeDrag: Boolean = true,
    size: GlasmioButtonSize? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = WyuColorScheme.current
    val tap = hapticClick(enabled, onClick)
    val isNeutral = colors.color == scheme.surfaceContainer || colors.color == scheme.surface
    val destructive = colors.color == scheme.error
    val prominent = !isNeutral
    val contentTint = if (enabled) colors.contentColor else colors.disabledContentColor
    val solidTint = wyuSolidButtonColor(
        tint = colors.color,
        strength = if (prominent) 0.78f else 0.55f,
    )
    val solidGlass = solidTint != null
    GlasmioButton(
        onClick = tap,
        // GlasmioButton fixes its own height; an outer min constraint lets tall
        // two-line chips (date picker) keep their requested minimum.
        modifier = modifier.heightIn(min = minHeight),
        enabled = enabled,
        // 纯色模式把强调色烘进 navigationSurfaceColor，不能再走 Prominent 的二次 tint。
        emphasis = if (solidGlass) {
            GlassEmphasis.Regular
        } else if (prominent) {
            GlassEmphasis.Prominent
        } else {
            GlassEmphasis.Regular
        },
        destructive = !solidGlass && destructive,
        size = size,
        navigationSurfaceColor = if (solidGlass) {
            solidTint
        } else {
            when {
                destructive -> scheme.error
                prominent && colors.color != scheme.primary -> colors.color
                else -> null
            }
        },
        sampleBackdrop = !solidGlass,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides contentTint,
            LocalGlassContentColor provides contentTint,
        ) {
            content()
        }
    }
}

@Composable
fun TextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val solidTint = wyuSolidButtonColor(WyuColorScheme.current.surfaceContainer, 0.55f)
    GlasmioButton(
        onClick = hapticClick(enabled, onClick),
        modifier = modifier,
        enabled = enabled,
        emphasis = GlassEmphasis.Regular,
        navigationSurfaceColor = solidTint,
        sampleBackdrop = solidTint == null,
    ) {
        Text(text)
    }
}

@Composable
fun IconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val solidTint = wyuSolidButtonColor(WyuColorScheme.current.surfaceContainer, 0.55f)
    GlasmioIconButton(
        onClick = hapticClick(enabled, onClick),
        modifier = modifier,
        enabled = enabled,
        navigationSurfaceColor = solidTint,
        sampleBackdrop = solidTint == null,
        content = { content() },
    )
}

private fun CardColors.frosted(alpha: Float): CardColors =
    if (color.alpha >= 0.99f) copy(color = color.copy(alpha = alpha)) else this

private fun ButtonColors.frosted(alpha: Float): ButtonColors = copy(
    color = color.glassTint(alpha),
    disabledColor = disabledColor.glassTint(alpha * 0.75f),
)

private fun Color.glassTint(alpha: Float): Color =
    if (this.alpha >= 0.99f) copy(alpha = alpha) else this

/**
 * 输入框提示线画在底部而不是顶部。GlasmioTextField 的 separator 固定画在
 * Row 顶部，这里把局部 GlassColors.separator 置透明去掉那条线，再在底部补一条。
 */
@Composable
fun TextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation =
        androidx.compose.ui.text.input.VisualTransformation.None,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions =
        androidx.compose.foundation.text.KeyboardOptions.Default,
    keyboardActions: androidx.compose.foundation.text.KeyboardActions =
        androidx.compose.foundation.text.KeyboardActions.Default,
) {
    val glassColors = LocalGlassColors.current
    val lineColor = glassColors.separator
    // 库的 separator 画在 padding(horizontal = 20.dp) 之后的坐标系里，
    // 底线保持同样的 20dp 内缩与 0.5dp 线宽，观感与原线一致。
    val lineInset = 20.dp
    val lineModifier = modifier.drawBehind {
        val y = size.height - 0.5.dp.toPx()
        drawLine(
            lineColor,
            Offset(lineInset.toPx(), y),
            Offset(size.width - lineInset.toPx(), y),
            1.dp.toPx(),
        )
    }
    CompositionLocalProvider(
        LocalGlassColors provides glassColors.copy(separator = Color.Transparent),
    ) {
        GlasmioTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = lineModifier,
            placeholder = placeholder,
            enabled = enabled,
            trailing = trailing,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
        )
    }
}

/** 弹窗、弹出菜单的模糊度固定档： overlays 不跟随设置里的模糊档位。 */
internal const val PopupGlassBlurPercent = 22



