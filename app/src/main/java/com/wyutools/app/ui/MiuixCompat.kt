package com.wyutools.app.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import kotlinx.coroutines.delay

/**
 * App-wide dialog wrapper. The presentation, dimming, glass surface and spring
 * motion now come from [GlasmioAlertDialog]; callers keep their existing
 * `show` / `content` contract.
 */
@Composable
fun WyuOverlayDialog(
    show: Boolean,
    modifier: Modifier = Modifier,
    title: String? = null,
    summary: String? = null,
    enableWindowDim: Boolean = true,
    dismissOnOutsideTap: Boolean = true,
    onDismissRequest: (() -> Unit)? = null,
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val currentDismiss by rememberUpdatedState(onDismissRequest)
    val currentFinished by rememberUpdatedState(onDismissFinished)
    var everShown by remember { mutableStateOf(false) }
    LaunchedEffect(show) {
        if (show) {
            everShown = true
        } else if (everShown) {
            delay(260)
            currentFinished?.invoke()
        }
    }
    GlasmioAlertDialog(
        onDismissRequest = { currentDismiss?.invoke() },
        title = title ?: "",
        message = if (title != null) summary else null,
        modifier = modifier,
        visible = show,
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress(onDismissRequest),
            dismissOnClickOutside = dismissOnOutsideTap,
            usePlatformDefaultWidth = false,
        ),
    ) {
        GlasmioDialogBodyContent(content)
    }
}

private fun dismissOnBackPress(onDismissRequest: (() -> Unit)?): Boolean = onDismissRequest != null

@Composable
private fun GlasmioDialogBodyContent(content: @Composable () -> Unit) {
    content()
}

enum class WyuDialogButtonStyle {
    Primary,
    Destructive,
    Cancel,
}

@Composable
fun WyuDialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true,
    style: WyuDialogButtonStyle = WyuDialogButtonStyle.Primary,
    loading: Boolean = false,
    loadingText: String? = null,
) {
    val dark = LocalWyuDarkTheme.current
    val neutralFill = if (dark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color.White.copy(alpha = 0.55f)
    }
    val colors = when (style) {
        WyuDialogButtonStyle.Primary -> ButtonDefaults.buttonColorsPrimary()
        WyuDialogButtonStyle.Destructive -> ButtonDefaults.buttonColors(
            color = WyuColorScheme.current.error,
            disabledColor = WyuColorScheme.current.error.copy(alpha = 0.35f),
            contentColor = WyuColorScheme.current.onError,
            disabledContentColor = WyuColorScheme.current.onError.copy(alpha = 0.7f),
        )
        WyuDialogButtonStyle.Cancel -> ButtonDefaults.buttonColors(
            color = neutralFill,
            disabledColor = neutralFill.copy(alpha = neutralFill.alpha * 0.5f),
            contentColor = WyuColorScheme.current.error,
            disabledContentColor = WyuColorScheme.current.error.copy(alpha = 0.4f),
        )
    }
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled && !loading,
        minWidth = 0.dp,
        minHeight = 52.dp,
        cornerRadius = 26.dp,
        colors = colors,
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                size = 18.dp,
                strokeWidth = 2.dp,
                colors = ProgressIndicatorDefaults.progressIndicatorColors(
                    foregroundColor = LocalContentColor.current,
                ),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = if (loading && loadingText != null) loadingText else text,
            style = WyuType.button,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun WyuDialogCancelButton(
    text: String = "取消",
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true,
) {
    WyuDialogButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = WyuDialogButtonStyle.Cancel,
    )
}

@Composable
fun WyuDialogOption(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        minWidth = 0.dp,
        minHeight = 54.dp,
        cornerRadius = 20.dp,
        colors = ButtonDefaults.buttonColors(
            color = Color.Transparent,
            disabledColor = Color.Transparent,
            contentColor = WyuColorScheme.current.onBackground,
            disabledContentColor = WyuColorScheme.current.onSurfaceVariantSummary
                .copy(alpha = 0.5f),
        ),
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = text,
            style = WyuType.title3,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun MiuixConfirmDialog(
    show: Boolean,
    title: String,
    message: String,
    confirmText: String = "确定",
    dismissText: String = "取消",
    destructive: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    WyuOverlayDialog(
        show = show,
        title = title,
        summary = message,
        onDismissRequest = onDismiss,
    ) {
        Spacer(Modifier.height(16.dp))
        WyuDialogButton(
            text = confirmText,
            onClick = onConfirm,
            style = if (destructive) {
                WyuDialogButtonStyle.Destructive
            } else {
                WyuDialogButtonStyle.Primary
            },
        )
        Spacer(Modifier.height(8.dp))
        WyuDialogCancelButton(
            text = dismissText,
            onClick = onDismiss,
        )
    }
}

@Composable
fun ActionChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    icon: ImageVector? = null,
    consumeDrag: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        minHeight = 32.dp,
        cornerRadius = 12.dp,
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        colors = if (primary) {
            ButtonDefaults.buttonColorsPrimary()
        } else {
            ButtonDefaults.buttonColors()
        },
        consumeDrag = consumeDrag,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LocalContentColor.current,
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = WyuType.footnote1,
        )
    }
}
