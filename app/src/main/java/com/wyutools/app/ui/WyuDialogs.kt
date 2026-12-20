package com.wyutools.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalControlLensBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import kotlinx.coroutines.delay

/**
 * App-wide dialog wrapper. The presentation, dimming, glass surface and spring
 * motion come from [GlasmioAlertDialog]; this wrapper adds one consistent
 * layout for every dialog in the app:
 *
 * - header (title + optional summary + optional trailing icons) at the shared
 *   22dp inset, so forms and buttons line up with the title;
 * - body wrapped in the same horizontal inset with breathing room at the
 *   bottom, instead of sitting 8dp left of the title;
 * - no blank title line when a dialog has no header.
 */
@Composable
fun WyuOverlayDialog(
    show: Boolean,
    modifier: Modifier = Modifier,
    title: String? = null,
    summary: String? = null,
    enableWindowDim: Boolean = true,
    dismissOnOutsideTap: Boolean = true,
    titleTrailing: (@Composable () -> Unit)? = null,
    onDismissRequest: (() -> Unit)? = null,
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val currentDismiss by rememberUpdatedState(onDismissRequest)
    val currentFinished by rememberUpdatedState(onDismissFinished)
    var everShown by remember { mutableStateOf(false) }
    // Keep the live page raster capture alive not just while shown, but through
    // the alert's 260ms exit presentation too, so its glass never falls back to
    // wallpaper-only sampling during dismissal.
    var retainingBackdrop by remember { mutableStateOf(false) }
    LaunchedEffect(show) {
        if (show) {
            everShown = true
            retainingBackdrop = true
        } else if (everShown) {
            delay(260)
            currentFinished?.invoke()
            retainingBackdrop = false
        }
    }
    // Dialogs declared at screen top-level sit ABOVE WyuPageScaffold and cannot
    // see its CompositionLocals. The route relay publishes both the real
    // combined page backdrop (wallpaper + body) and its capture lease. Dialogs
    // composed inside the scaffold can still read the direct locals.
    val pageRelay = LocalWyuPageBackdropRelay.current
    val popupCapture = LocalWyuPopupCapture.current ?: pageRelay?.capture
    DisposableEffect(popupCapture, retainingBackdrop) {
        if (popupCapture != null && (show || retainingBackdrop)) {
            popupCapture.retain()
            onDispose { popupCapture.release() }
        } else {
            onDispose { }
        }
    }
    // This is what the alert's own glass samples. It is the actual page content
    // currently under the dialog (the same live raster source menus use), not
    // the root window backdrop which only contains the wallpaper.
    val dialogSurfaceBackdrop = LocalWyuPopupMenuBackdrop.current
        ?: pageRelay?.backdrop
        ?: LocalWyuWindowLayerBackdrop.current
        ?: LocalBlurBackdrop.current
    val hasHeader = !title.isNullOrBlank() || !summary.isNullOrBlank() || titleTrailing != null
    GlasmioAlertDialog(
        onDismissRequest = { currentDismiss?.invoke() },
        title = title.orEmpty(),
        message = null,
        modifier = modifier,
        backdrop = dialogSurfaceBackdrop,
        visible = show,
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress(onDismissRequest),
            dismissOnClickOutside = dismissOnOutsideTap,
            usePlatformDefaultWidth = false,
        ),
        titleContent = if (hasHeader) {
            {
                WyuDialogHeader(title = title, summary = summary, trailing = titleTrailing)
            }
        } else {
            null
        },
    ) {
        // 弹窗内控件（玻璃按钮、chips、输入框等）的采样源要盖在弹窗自身背景上，
        // 而不是继承外层页面的壁纸 backdrop。GlasmioAlertDialog 已经把弹窗表面
        // （不含子内容）导出到 LocalControlLensBackdrop，这里直接复用它。
        val dialogBackdrop = LocalControlLensBackdrop.current ?: LocalGlassBackdrop.current
        CompositionLocalProvider(
            LocalGlassBackdrop provides dialogBackdrop,
            LocalBlurBackdrop provides dialogBackdrop,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .padding(bottom = 8.dp),
            ) {
                GlasmioDialogBodyContent(content)
            }
        }
    }
}

@Composable
private fun WyuDialogHeader(
    title: String?,
    summary: String?,
    trailing: (@Composable () -> Unit)?,
) {
    val scheme = WyuColorScheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = WyuType.title3,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!summary.isNullOrBlank()) {
                Text(
                    text = summary,
                    style = WyuType.footnote1,
                    color = scheme.onSurfaceVariantSummary,
                )
            }
        }
        if (trailing != null) trailing()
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
    val scheme = WyuColorScheme.current
    val colors = when (style) {
        WyuDialogButtonStyle.Primary -> ButtonDefaults.buttonColorsPrimary()
        WyuDialogButtonStyle.Destructive -> ButtonDefaults.buttonColors(
            color = scheme.error,
            disabledColor = scheme.error.copy(alpha = 0.35f),
            contentColor = scheme.onError,
            disabledContentColor = scheme.onError.copy(alpha = 0.7f),
        )
        // 取消是中性动作：surfaceContainer 让 WyuGlass.Button 走 Regular 玻璃胶囊，
        // 文字用主色，不再误用错误红或实心强调填充。
        WyuDialogButtonStyle.Cancel -> ButtonDefaults.buttonColors(
            color = scheme.surfaceContainer,
            disabledColor = scheme.surfaceContainer.copy(alpha = 0.45f),
            contentColor = scheme.primary,
            disabledContentColor = scheme.primary.copy(alpha = 0.4f),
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
        minHeight = 50.dp,
        cornerRadius = 20.dp,
        colors = ButtonDefaults.buttonColors(
            contentColor = WyuColorScheme.current.onBackground,
            disabledContentColor = WyuColorScheme.current.onSurfaceVariantSummary
                .copy(alpha = 0.5f),
        ),
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = text,
            style = WyuType.body1,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun WyuConfirmDialog(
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
