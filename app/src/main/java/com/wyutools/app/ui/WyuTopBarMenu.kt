package com.wyutools.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.glass.GlasmioMenuAnchorState
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.rememberGlasmioMenuAnchorState
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import io.github.neoruaa.glasmio.ui.GlasmioMenuSeparator

/** 顶栏「更多」按钮：玻璃钮本身就是菜单锚点，点开时液体形变成菜单。 */
@Composable
internal fun rememberWyuTopBarMenuAnchor(): GlasmioMenuAnchorState =
    rememberGlasmioMenuAnchorState()

@Composable
internal fun WyuTopBarMoreButton(
    menuAnchor: GlasmioMenuAnchorState,
    onClick: () -> Unit,
) {
    WyuTopBarIconButton(
        icon = Icons.Filled.MoreVert,
        contentDescription = "更多",
        onClick = onClick,
        menuAnchor = menuAnchor,
    )
}

@Composable
internal fun WyuTopBarMoreMenu(
    show: Boolean,
    onDismiss: () -> Unit,
    menuAnchor: GlasmioMenuAnchorState,
    entries: List<DropdownEntry>,
) {
    WyuPopupCaptureRetention(show)
    val menuItems = remember(entries) {
        buildList {
            var first = true
            entries.forEach { entry ->
                entry.items.forEachIndexed { index, item ->
                    add(
                        WyuMenuRow(
                            text = item.text,
                            summary = item.summary,
                            selected = item.selected,
                            enabled = entry.enabled && item.enabled,
                            dividerBefore = !first && index == 0,
                            onClick = item.onClick,
                        ),
                    )
                    first = false
                }
            }
        }
    }
    // CJK glyphs are about 1.75x a Latin digit at the menu title size; add the
    // row inset and the checkmark gutter so labels never ellipsize.
    val units = remember(menuItems) {
        menuItems.maxOfOrNull { item ->
            listOfNotNull(item.text, item.summary).sumOf { value ->
                value.sumOf { ch -> if (ch.code >= 0x2E80) 1.0 else 0.55 }
            }.toFloat()
        } ?: 4f
    }
    val width = (units * 22f + 72f).coerceIn(120f, 280f).dp
    val separatorCount = menuItems.count { it.dividerBefore }
    // 菜单在独立 Popup 窗口里渲染；必须给根宿主登记的 LayerBackdrop，
    // 页面 combined backdrop 跨窗口采样不到，玻璃会整块消失。
    val backdrop = LocalWyuPopupMenuBackdrop.current
        ?: LocalWyuWindowLayerBackdrop.current
        ?: LocalBlurBackdrop.current
    GlasmioMenu(
        expanded = show,
        onExpandedChange = { if (!it) onDismiss() },
        itemCount = menuItems.size,
        backdrop = backdrop,
        expandFromAnchor = Alignment.End,
        menuAnchorState = menuAnchor,
        menuWidth = width,
        separatorCount = separatorCount,
        anchor = {},
    ) { menuBackdrop, close ->
        menuItems.forEach { item ->
            if (item.dividerBefore) GlasmioMenuSeparator()
            GlasmioMenuItem(
                title = item.text,
                subtitle = item.summary,
                checked = if (item.selected) true else null,
                onClick = {
                    close()
                    item.onClick()
                    onDismiss()
                },
                enabled = item.enabled,
                backdrop = menuBackdrop,
            )
        }
    }
}

private data class WyuMenuRow(
    val text: String,
    val summary: String?,
    val selected: Boolean,
    val enabled: Boolean,
    val dividerBefore: Boolean,
    val onClick: () -> Unit,
)
