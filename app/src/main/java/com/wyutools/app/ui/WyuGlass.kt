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
/** Live dynamic cards keep sampling during motion, at half their rest resolution. */
private const val WyuTransitionCardSamplingScaleMultiplier = 0.25f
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
 * Sheet 作用域：此作用域内所有 WyuGlass 玻璃一律走纯色/实色玻璃（含自定义
 * 壁纸与通透/着色主题）。sheet 是独立窗口，实时采样容易采到窗口外的内容；
 * 统一用 opaque navigationSurfaceColor + sampleBackdrop=false 更稳。
 * 现在 Card 和 Button/TextButton/IconButton/胶囊都读取这个 local；sheet content
 * 外层置 true。名字保留为兼容旧调用点。
 */
internal val LocalWyuSolidButtons = staticCompositionLocalOf { false }

/**
 * Plan C, card glass only: one shared low-resolution raster of the page
 * background per page. Dynamic [Card]s sample this instead of each replaying
 * the wallpaper/page display list. Buttons, bars, popup and sheet glass keep
 * using [LocalGlassBackdrop] unchanged.
 *
 * Only valid inside the content recording, where the raster (wallpaper only)
 * excludes the card itself. Chrome slots (top bar / overlay / popup / snackbar)
 * clear it in `PageGlassBackdrop` so cards there sample the content-inclusive
 * page backdrop instead of this wallpaper-only raster.
 */
internal val LocalWyuCardGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }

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

/**
 * Frosted-glass variants of Miuix's card and button. They stay identical to the
 * originals unless a wallpaper-only backdrop is published, which only happens
 * while a custom wallpaper is active.
 *
 * The press parameters are optional, and a plain container still takes
 * Miuix's non-interactive path.
 *
 * Content-layer cards never sample the page they are recorded into: the old
 * `samplePageContent` / `compactGlass` knobs were removed because a surface
 * that reads the live page sits inside that page's recorded layer and would
 * sample its own copy (ghosting, per-frame re-record, render-thread stack
 * overflow). A card only samples the wallpaper, the shared low-res page
 * raster ([LocalWyuCardGlassBackdrop]) or its own exported card face
 * ([glassChildren]). Glass that needs the page body belongs in the scaffold's
 * topBar / overlay / popup / snackbar slots, where `PageGlassBackdrop`
 * supplies the content-inclusive backdrop.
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
 * custom wallpaper. Inside any sheet [LocalWyuSolidButtons] is true, which now
 * automatically forces every WyuGlass Card (and button) to this solid recipe;
 * explicit call-site force flags remain supported.
 *
 * [WyuCardTheme] controls card surfaces while its named global tiers also
 * colour other glass via MainActivity. On the single Default wallpaper, the
 * Default theme draws a plain demo-style solid card (no GlassSurface at all).
 * On every other wallpaper Default uses the pure-colour glass recipe
 * (RegularMedium, sampleBackdrop=false, opaque representative colour), with no
 * wallpaper blur/frosting. Clear/通透 and SoftGlass/着色 keep RegularMedium
 * native glass, never the fully transparent Clear material. Sheet-forced
 * solids still win.
 */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = WyuCardCornerRadius,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    colors: CardColors = CardDefaults.defaultColors(),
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
    // Any bottom-sheet content sets LocalWyuSolidButtons=true. Treat that as an
    // explicit forceSolidGlass for every WyuGlass surface in the sheet, so no
    // Clear/SoftGlass themed card can leak live/dynamic backdrop sampling into
    // an opaque sheet. Explicit forceSolidGlass on a call site still works.
    val forceSolid = forceSolidGlass || LocalWyuSolidButtons.current ||
        WyuPerfFlags.on(WyuPerfFlags.CardsSolid)
    // 深色下展开后的体测 sheet 背景是不透明深灰，默认 surfaceContainer 会和背景糊在一起；
    // 强制纯色的卡片抬高一级到 surfaceContainerHigh，保持同色系但能清楚分辨卡片轮廓。
    val baseContainer = if (dark) {
        if (forceSolid) scheme.surfaceContainerHigh else scheme.surfaceContainer
    } else {
        Color.White
    }
    val customTint = colors.color.takeIf {
        it.alpha > 0.01f && it != baseContainer && it != scheme.surfaceContainer
    }
    // 「默认」主题不再使用静态高斯磨砂壁纸，也不再走 WyuBlurGlassCard：它和
    // 通透/着色一样用 GlassSurface，但走纯色玻璃配方（sampleBackdrop=false、
    // 固定代表色）。Default 壁纸下面仍单独走 demo 的无 GlassSurface 纯色卡。
    val storedCardTheme by WyuAppearance.cardTheme.collectAsState()
    val wallpaper = LocalWyuWallpaper.current
    val cardTheme = if (wallpaper != WyuWallpaper.Custom) WyuCardTheme.Default else storedCardTheme
    // Custom photos have no preset palette: reuse the already computed Monet
    // wallpaper seed for a wallpaper-derived solid tint (no extra sampling).
    val customWallpaperSeed by WyuAppearance.monetSeed.collectAsState()
    // Clear/SoftGlass 是用户明确选择的实时玻璃卡主题；Default 无论哪种壁纸
    // 都不做背景磨砂采样，只用预定的纯色玻璃色。
    val themedLiveGlass = liveBackdrop == null && !forceSolid &&
        (cardTheme == WyuCardTheme.Clear || cardTheme == WyuCardTheme.SoftGlass)
    val solidGlass = liveBackdrop == null && (
        forceSolid || cardTheme == WyuCardTheme.Default ||
            (wallpaper != WyuWallpaper.Custom && !themedLiveGlass)
    )
    // 取色固定、只跟壁纸/深浅/customTint 走，remember 缓存避免每次重组重算。
    // 预设壁纸用其玻璃代表色。浅色自定义照片的 Default 主题（非 sheet 强实色）
    // 用已提取的壁纸 Monet 种子算壁纸同源淡色玻璃；深色模式保持还原后的
    // 中性主题容器取色（浅色白/深色 surfaceContainer），不染壁纸色。
    val solidColor = remember(dark, wallpaper, customTint, solidGlass, customWallpaperSeed) {
        if (!solidGlass) {
            null
        } else {
            wallpaper.glassStateColor(dark, customTint) ?: if (
                !dark &&
                wallpaper == WyuWallpaper.Custom &&
                cardTheme == WyuCardTheme.Default &&
                !forceSolid
            ) {
                wyuCustomWallpaperLightGlassColor(customWallpaperSeed, customTint)
            } else {
                null
            }
        }
    }
    val tap: (() -> Unit)? = if (onClick != null) hapticClick(action = onClick) else null
    val shape = remember(cornerRadius) { ContinuousRoundedRectangle(cornerRadius) }
    // 只有 demo 风格「默认」壁纸的普通卡片直接画纯色、完全不创建 GlassSurface。
    // 「晨雾」以及自定义照片下的「默认」主题保留纯色玻璃：继续走下面
    // solidGlass 的 GlassSurface(RegularMedium, sampleBackdrop=false)。
    // 但 sheet 作用域(forceSolid=true)的卡片不跳这一步，统一走实色玻璃配方。
    if (cardTheme == WyuCardTheme.Default && wallpaper == WyuWallpaper.Default &&
        liveBackdrop == null && onLongPress == null && !forceSolid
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
    // Plan A-1: exporting the whole card surface is strictly opt-in via
    // glassChildren (cards with nested glass controls), and only while the card
    // is actually live. A plain dynamic card no longer records a lens layer.
    val exportCardLens = glassChildren && !solidGlass
    val cardLensBackdrop = if (exportCardLens) rememberLayerBackdrop() else null
    // 通透档遵循旧液态玻璃通透档：保持 RegularMedium 的底色/折射，
    // 不切到完全透明的 NavigationGlassMaterial.Clear。
    val cardMaterial = NavigationGlassMaterial.RegularMedium
    CompositionLocalProvider(
        LocalContentColor provides colors.contentColor,
        LocalGlassContentColor provides colors.contentColor,
    ) {
        // Plan A-2: keep every dynamic card live (A-3 demotion was removed),
        // but halve the sampling resolution while a page/morph transition runs.
        // The home-layer capture frame is excluded: that frame is baked into a
        // static bitmap that morphs replay for the whole animation, so it must
        // keep the normal resolution instead of freezing a quarter-res sample.
        val captureFrame = WyuMorphPageState.homeCapturePending ||
            WyuMorphPageState.suppressPageBackground
        val transitionActive = !captureFrame &&
            (LocalWyuPageSliding.current || WyuMorphPageState.morphActive)
        CompositionLocalProvider(
            LocalGlassSamplingScaleMultiplier provides if (transitionActive) {
                WyuTransitionCardSamplingScaleMultiplier
            } else {
                WyuLargeCardSamplingScaleMultiplier
            },
        ) {
        // 转场期间整块卡片冻结成起始帧的渲染结果：不再每帧重跑玻璃着色器，也不再
        // 每帧为它重录 backdrop 采样源。卡片在转场里只有位移/缩放/透明度变化，这些
        // 照旧实时算在冻结层外。只有真正采 backdrop 的卡片值得冻——纯色玻璃卡本来
        // 就不采样，冻它只是白花一次 readback。
        val freezing = transitionActive && !solidGlass &&
            !WyuPerfFlags.on(WyuPerfFlags.CardsFreeze)
        WyuTransitionFreeze(freezing = freezing) {
        GlassSurface(
            modifier = modifier,
            shape = shape,
            material = cardMaterial,
            // Shared page raster is only for ordinary card glass. Explicit
            // liveBackdrop cards keep their dedicated source; glass controls
            // inside the card still use their own existing locals.
            backdrop = liveBackdrop ?: LocalWyuCardGlassBackdrop.current ?: LocalGlassBackdrop.current,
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



