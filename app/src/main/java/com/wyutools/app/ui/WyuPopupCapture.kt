package com.wyutools.app.ui

import android.view.ViewTreeObserver
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.CrossWindowBackdrop
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.icons.LocalOptionTrailingIconInset
import io.github.neoruaa.glasmio.icons.LocalSfToolbarSymbols
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem

/**
 * 页面级的弹出菜单采样租约。WyuPageScaffold 默认不挂 OnPreDraw 栅格监听；
 * 顶栏「更多」菜单和下拉按钮真正展开时 retain，收起或页面销毁时 release，
 * 归零后 rememberRasterizedBackdrop(enabled=false) 会摘掉监听，不再每帧计数。
 */
@Stable
internal class WyuPopupCapture {
    var activeMenus by mutableIntStateOf(0)
        private set

    fun retain() {
        activeMenus++
    }

    fun release() {
        activeMenus = (activeMenus - 1).coerceAtLeast(0)
    }
}

internal val LocalWyuPopupCapture = staticCompositionLocalOf<WyuPopupCapture?> { null }

/**
 * Route-scoped bridge from a [WyuPageScaffold] to dialogs that a screen
 * composes above the scaffold (a common pattern: the dialog state lives at the
 * top of EvalScreen/GradesScreen while the page scaffold is returned below it).
 * Those dialogs cannot see CompositionLocals provided INSIDE the scaffold. The
 * scaffold publishes its live page backdrop + capture lease here, and
 * [WyuOverlayDialog] consumes them, so alert glass samples the actual page
 * content underneath instead of only the root wallpaper.
 */
@Stable
internal class WyuPageBackdropRelay {
    var backdrop: Backdrop? by mutableStateOf(null)
        private set
    var capture: WyuPopupCapture? by mutableStateOf(null)
        private set

    fun publish(capture: WyuPopupCapture, backdrop: Backdrop) {
        this.capture = capture
        this.backdrop = backdrop
    }

    /** Only clears if this scaffold still owns the relay (nested/outgoing page safe). */
    fun clear(capture: WyuPopupCapture) {
        if (this.capture !== capture) return
        this.capture = null
        this.backdrop = null
    }
}

/** Provided per NavEntry by WyuRoutePage; read by WyuPageScaffold and dialogs. */
internal val LocalWyuPageBackdropRelay =
    staticCompositionLocalOf<WyuPageBackdropRelay?> { null }

/**
 * 与 Glasmio 的 rememberRasterizedBackdrop 同一套实现（OnPreDraw 帧号 + 跨窗口
 * GraphicsLayer 栅格缓存），但把 renderScale 变成调用方可选的参数：默认/通透 0.25，
 * 着色档 0.125。只在 enabled=true 时挂监听，仍由 WyuPopupCapture 的展开租约驱动。
 */
@Composable
internal fun rememberWyuPopupRasterBackdrop(
    source: LayerBackdrop,
    enabled: Boolean,
    renderScale: Float,
): Backdrop {
    val rasterized = rememberGraphicsLayer()
    val view = LocalView.current
    val sourceFrame = remember(view) { mutableIntStateOf(0) }
    DisposableEffect(view, sourceFrame, enabled) {
        if (!enabled) return@DisposableEffect onDispose { }
        var frame = sourceFrame.intValue
        val listener = ViewTreeObserver.OnPreDrawListener {
            sourceFrame.intValue = ++frame
            true
        }
        view.viewTreeObserver.addOnPreDrawListener(listener)
        onDispose {
            val observer = view.viewTreeObserver
            if (observer.isAlive) observer.removeOnPreDrawListener(listener)
        }
    }
    return remember(source, rasterized, sourceFrame, renderScale) {
        CrossWindowBackdrop(
            source,
            rasterized,
            renderScale = renderScale,
            sourceFrame = sourceFrame,
        )
    }
}

/** 只在 [active] 为真的组合周期内持有采样租约；离场自动归还。 */
@Composable
internal fun WyuPopupCaptureRetention(active: Boolean) {
    val capture = LocalWyuPopupCapture.current
    DisposableEffect(capture, active) {
        if (capture != null && active) {
            capture.retain()
            onDispose { capture.release() }
        } else {
            onDispose { }
        }
    }
}

/**
 * GlasmioPopUpButton 0.1.7 的同款交互（强调色文字 + chevron + 玻璃菜单），
 * 区别仅在这里把 expanded 状态显式暴露给 [WyuPopupCaptureRetention]，使
 * 设置/电费页的弹出菜单也能按需开启实时页面快照。菜单打开期间仍用页面
 * 实时低采样源；关闭后立刻释放监听。
 */
@Composable
internal fun <T> WyuPopUpButton(
    selected: T,
    items: List<T>,
    onSelected: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backdrop: Backdrop = LocalBlurBackdrop.current,
) {
    var expanded by remember { mutableStateOf(false) }
    WyuPopupCaptureRetention(expanded)
    val trailingIconInset = LocalOptionTrailingIconInset.current
    GlasmioMenu(
        expanded = expanded,
        onExpandedChange = { if (enabled || !it) expanded = it },
        itemCount = items.size,
        modifier = Modifier.offset(x = -trailingIconInset).then(modifier),
        backdrop = backdrop,
        anchorEnabled = enabled,
        exportChildBackdrop = false,
        anchor = { openMenu ->
            Row(
                Modifier
                    .height(44.dp)
                    .clickable(
                        enabled = enabled,
                        interactionSource = null,
                        indication = null,
                        role = Role.Button,
                        onClick = openMenu,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = label(selected),
                    style = IosTypography.body,
                    color = if (enabled) LocalGlassColors.current.accent
                    else LocalGlassColors.current.secondaryContent,
                )
                CompositionLocalProvider(
                    LocalSfToolbarSymbols provides true,
                    LocalOptionTrailingIconInset provides 0.dp,
                ) {
                    SfIcon(
                        "chevron.up.chevron.down",
                        contentDescription = null,
                        size = 18.dp,
                        fontSize = 18.sp,
                        tint = if (enabled) LocalGlassColors.current.accent
                        else LocalGlassColors.current.secondaryContent,
                        modifier = Modifier.size(width = 14.dp, height = 18.dp),
                        weight = FontWeight.Normal,
                        fontFeatureSettings = "'ss15' 1",
                    )
                }
            }
        },
    ) { childBackdrop, close ->
        val scroll = rememberScrollState()
        Column(Modifier.verticalScroll(scroll, enabled = scroll.maxValue > 0)) {
            items.forEach { item ->
                GlasmioMenuItem(
                    title = label(item),
                    onClick = {
                        onSelected(item)
                        close()
                    },
                    checked = item == selected,
                    reserveIconSpace = false,
                    backdrop = childBackdrop,
                )
            }
        }
    }
}
