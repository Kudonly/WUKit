package com.wyutools.app.ui

import android.os.Build
import android.view.RoundedCorner
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import io.github.neoruaa.glasmio.core.LocalGlassContentColor
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioIconButton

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
 * 卡片投影。只做一点点浮起：浅色下把卡片从壁纸上托起来，边缘落一圈很淡的暗部；
 * 深色下压得更低，只在轮廓外留一点几乎看不见的阴影，不去抢玻璃本身的高光。
 */
private val WyuCardShadowElevation = 8.dp

private fun Modifier.wyuCardShadow(shape: Shape, dark: Boolean): Modifier = shadow(
    elevation = WyuCardShadowElevation,
    shape = shape,
    clip = false,
    ambientColor = Color.Black.copy(alpha = if (dark) 0.26f else 0.07f),
    spotColor = Color.Black.copy(alpha = if (dark) 0.40f else 0.15f),
)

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
    onClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = LocalWyuDarkTheme.current
    val scheme = WyuColorScheme.current
    val baseContainer = if (dark) scheme.surfaceContainer else Color.White
    val customTint = colors.color.takeIf {
        it.alpha > 0.01f && it != baseContainer && it != scheme.surfaceContainer
    }
    val tap: (() -> Unit)? = if (onClick != null) hapticClick(action = onClick) else null
    val shape = remember(cornerRadius) { ContinuousRoundedRectangle(cornerRadius) }
    CompositionLocalProvider(
        LocalContentColor provides colors.contentColor,
        LocalGlassContentColor provides colors.contentColor,
    ) {
        GlassSurface(
            modifier = modifier,
            shape = shape,
            material = NavigationGlassMaterial.RegularMedium,
            navigationSurfaceColor = customTint,
            onClick = tap,
            onLongClick = onLongPress,
            contentAlignment = Alignment.TopStart,
        ) {
            Column(modifier = Modifier.padding(insideMargin), content = content)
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
    GlasmioButton(
        onClick = tap,
        // GlasmioButton fixes its own height; an outer min constraint lets tall
        // two-line chips (date picker) keep their requested minimum.
        modifier = modifier.heightIn(min = minHeight),
        enabled = enabled,
        emphasis = if (prominent) GlassEmphasis.Prominent else GlassEmphasis.Regular,
        destructive = destructive,
        size = size,
        navigationSurfaceColor = when {
            destructive -> scheme.error
            prominent && colors.color != scheme.primary -> colors.color
            else -> null
        },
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
    GlasmioButton(
        onClick = hapticClick(enabled, onClick),
        modifier = modifier,
        enabled = enabled,
        emphasis = GlassEmphasis.Regular,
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
    GlasmioIconButton(
        onClick = hapticClick(enabled, onClick),
        modifier = modifier,
        enabled = enabled,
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

private const val InputBlurRadius = 46f

/** 弹窗、弹出菜单的模糊度固定档： overlays 不跟随设置里的模糊档位。 */
internal const val PopupGlassBlurPercent = 22

/**
 * Glass input field: blurs whatever surface sits behind it (the page backdrop
 * on screens, the dialog-registered page layer inside popups) and falls back
 * to a quiet wash without one. 现在只有这一个重载：文本由 [TextFieldState]
 * 持有，[onValueChange] 把变化转成 String 供 ViewModel 同步。
 *
 * @param secure 显示为圆点（新 foundation API 没有 SecureTextField，
 *   用输出变换混淆；露出明文时由调用方传 false）。
 */
@Composable
fun GlassTextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    insideMargin: DpSize = DpSize(16.dp, 14.dp),
    enabled: Boolean = true,
    secure: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    inputTransformation: InputTransformation? = null,
    onValueChange: ((String) -> Unit)? = null,
) {
    // ViewModel 仍以 String 持有文本：state 一变就转出去（初始值也会发一次）。
    val listener = rememberUpdatedState(onValueChange)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { listener.value?.invoke(it) }
    }
    val scheme = WyuColorScheme.current
    val shape = remember { ContinuousRoundedRectangle(16.dp) }
    BasicTextField(
        state = state,
        modifier = modifier,
        enabled = enabled,
        inputTransformation = inputTransformation,
        outputTransformation = if (secure) WyuPasswordMask else null,
        textStyle = WyuType.body1.copy(color = scheme.onSurface),
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        lineLimits = TextFieldLineLimits.SingleLine,
        decorator = TextFieldDecorator { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(scheme.surfaceContainer.copy(alpha = 0.55f))
                    .border(0.5.dp, scheme.outline.copy(alpha = 0.45f), shape)
                    .padding(horizontal = insideMargin.width, vertical = insideMargin.height),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                    androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
                }
                Box(modifier = Modifier.weight(1f)) {
                    if (state.text.isEmpty()) {
                        Text(
                            text = label,
                            style = WyuType.body1,
                            color = scheme.onSurfaceVariantSummary,
                        )
                    }
                    innerTextField()
                }
                if (trailingIcon != null) trailingIcon()
            }
        },
    )
}

/** 密码混淆：foundation 新 API 没有 SecureTextField，用输出变换画圆点。 */
private val WyuPasswordMask = OutputTransformation {
    if (length > 0) replace(0, length, "\u2022".repeat(length))
}


