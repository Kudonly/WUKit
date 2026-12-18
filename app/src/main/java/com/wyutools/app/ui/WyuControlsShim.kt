package com.wyutools.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import io.github.neoruaa.glasmio.scaffold.GlasmioProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.ui.GlasmioSlider
import io.github.neoruaa.glasmio.ui.GlasmioSliderTrackConfiguration
import io.github.neoruaa.glasmio.ui.GlasmioSwitch

/** Local replacements for the remaining Miuix control vocabulary, backed by Glasmio. */

data class ButtonColors(
    val color: Color,
    val disabledColor: Color = color.copy(alpha = 0.4f),
    val contentColor: Color = Color.Unspecified,
    val disabledContentColor: Color = contentColor.copy(alpha = 0.4f),
)

object ButtonDefaults {
    val CornerRadius: Dp = 20.dp
    val MinWidth: Dp = 64.dp
    val MinHeight: Dp = 40.dp
    val InsideMargin: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp)

    @Composable
    fun buttonColors(
        color: Color = Color.Unspecified,
        disabledColor: Color = Color.Unspecified,
        contentColor: Color = Color.Unspecified,
        disabledContentColor: Color = Color.Unspecified,
    ): ButtonColors {
        val scheme = WyuColorScheme.current
        val fill = if (color == Color.Unspecified) scheme.surfaceContainer else color
        val content = if (contentColor == Color.Unspecified) scheme.onSurface else contentColor
        return ButtonColors(
            color = fill,
            disabledColor = if (disabledColor == Color.Unspecified) fill.copy(alpha = 0.4f) else disabledColor,
            contentColor = content,
            disabledContentColor = if (disabledContentColor == Color.Unspecified) {
                content.copy(alpha = 0.4f)
            } else {
                disabledContentColor
            },
        )
    }

    @Composable
    fun buttonColorsPrimary(color: Color = Color.Unspecified): ButtonColors {
        val scheme = WyuColorScheme.current
        val fill = if (color == Color.Unspecified) scheme.primary else color
        return ButtonColors(
            color = fill,
            disabledColor = fill.copy(alpha = 0.4f),
            contentColor = scheme.onPrimary,
            disabledContentColor = scheme.onPrimary.copy(alpha = 0.7f),
        )
    }
}

data class CardColors(val color: Color, val contentColor: Color)

object CardDefaults {
    val InsideMargin: PaddingValues = PaddingValues(20.dp)

    @Composable
    fun defaultColors(
        color: Color = Color.Unspecified,
        contentColor: Color = Color.Unspecified,
    ): CardColors {
        val scheme = WyuColorScheme.current
        val dark = LocalWyuDarkTheme.current
        return CardColors(
            color = if (color == Color.Unspecified) {
                if (dark) scheme.surfaceContainer else Color.White
            } else {
                color
            },
            contentColor = if (contentColor == Color.Unspecified) scheme.onSurface else contentColor,
        )
    }
}

enum class PressFeedbackType { None, Sink }

data class ProgressIndicatorColors(val foregroundColor: Color = Color.Unspecified)

object ProgressIndicatorDefaults {
    @Composable
    fun progressIndicatorColors(foregroundColor: Color = Color.Unspecified): ProgressIndicatorColors =
        ProgressIndicatorColors(foregroundColor)
}

@Composable
fun CircularProgressIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    strokeWidth: Dp = 2.dp,
    colors: ProgressIndicatorColors = ProgressIndicatorDefaults.progressIndicatorColors(),
) {
    val color = if (colors.foregroundColor == Color.Unspecified) {
        LocalContentColor.current
    } else {
        colors.foregroundColor
    }
    // iOS-style ticking ring from Glasmio; strokeWidth is kept for call-site
    // compatibility and has no effect on the font-backed indicator.
    GlasmioProgressIndicator(modifier = modifier, color = color, size = size)
}

@Composable
fun Switch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val view = LocalView.current
    GlasmioSwitch(
        checked = checked,
        onCheckedChange = { next ->
            WyuHaptics.tap(view)
            onCheckedChange(next)
        },
        modifier = modifier,
        enabled = enabled,
        // The library defaults to system green; follow the active Monet palette instead.
        onTintColor = WyuColorScheme.current.primary,
    )
}

@Composable
fun Checkbox(
    state: ToggleableState,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(22.dp)
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        SfIcon(
            systemName = if (state == ToggleableState.On) "checkmark.square.fill" else "square",
            contentDescription = null,
            size = 20.dp,
            tint = if (state == ToggleableState.On) {
                WyuColorScheme.current.primary
            } else {
                WyuColorScheme.current.onSurfaceVariantSummary
            },
        )
    }
}

@Composable
fun SmallTitle(
    text: String,
    modifier: Modifier = Modifier,
    insideMargin: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
) {
    Text(
        text = text,
        modifier = modifier.padding(insideMargin),
        style = WyuType.headline2,
        fontWeight = FontWeight.SemiBold,
        color = WyuColorScheme.current.onSurface,
    )
}

object SliderDefaults {
    enum class SliderHapticEffect { Step, None }
    val DefaultHapticEffect: SliderHapticEffect = SliderHapticEffect.Step
}

@Composable
fun Slider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    height: Dp = 28.dp,
    onValueChangeFinished: (() -> Unit)? = null,
    hapticEffect: SliderDefaults.SliderHapticEffect = SliderDefaults.DefaultHapticEffect,
) {
    val ticks = if (steps > 0) {
        remember(steps) {
            GlasmioSliderTrackConfiguration(numberOfTicks = steps + 2, allowsTickValuesOnly = true)
        }
    } else {
        null
    }
    GlasmioSlider(
        value = value.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = onValueChange,
        modifier = modifier.heightIn(min = height),
        valueRange = valueRange,
        enabled = enabled,
        trackConfiguration = ticks,
        onValueChangeFinished = onValueChangeFinished,
    )
}
