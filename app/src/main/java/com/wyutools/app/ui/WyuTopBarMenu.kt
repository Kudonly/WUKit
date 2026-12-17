package com.wyutools.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp


/** Window rect of every top-bar "more" button; used as the menu anchor. */
private val WyuTopBarAnchorBounds = mutableStateMapOf<GlassPopupAnchor, Rect>()

@Composable
internal fun WyuTopBarMoreButton(
    popupAnchor: GlassPopupAnchor,
    onClick: () -> Unit,
) {
    Box(
        Modifier.onGloballyPositioned { WyuTopBarAnchorBounds[popupAnchor] = it.boundsInWindow() },
    ) {
        WyuTopBarIconButton(
            icon = Icons.Filled.MoreVert,
            contentDescription = "更多",
            onClick = onClick,
            popupAnchor = popupAnchor,
        )
    }
}

@Composable
internal fun WyuTopBarMoreMenu(
    show: Boolean,
    onDismiss: () -> Unit,
    anchor: GlassPopupAnchor,
    entries: List<DropdownEntry>,
) {
    val anchorRect = WyuTopBarAnchorBounds[anchor] ?: Rect.Zero
    val menuItems = remember(entries) {
        buildList {
            var first = true
            entries.forEach { entry ->
                entry.items.forEachIndexed { index, item ->
                    add(
                        WyuMenuItem(
                            text = item.text,
                            summary = item.summary,
                            selected = item.selected,
                            enabled = entry.enabled && item.enabled,
                            dividerBefore = !first && index == 0,
                            onClick = {
                                item.onClick()
                                onDismiss()
                            },
                        ),
                    )
                    first = false
                }
            }
        }
    }
    if (anchorRect.isEmpty) return
    WyuAnchoredMenuPopup(
        expanded = show,
        onDismissRequest = onDismiss,
        anchor = anchorRect,
        items = menuItems,
        style = WyuMenuStyle.Glass,
        minWidth = 120.dp,
        maxWidth = 280.dp,
    )
}
