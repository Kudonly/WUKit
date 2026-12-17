package com.wyutools.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import io.github.neoruaa.glasmio.ui.GlasmioMenuSeparator

/** Anchor identity for top-bar "more" menus; bounds are measured by the button. */
class GlassPopupAnchor

@Composable
fun rememberGlassPopupAnchor(): GlassPopupAnchor = remember { GlassPopupAnchor() }

/** Top-bar menu entries. */
data class DropdownItem(
    val text: String,
    val summary: String? = null,
    val selected: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit = {},
)

data class DropdownEntry(val items: List<DropdownItem>, val enabled: Boolean = true)

fun wyuMenuGroup(vararg items: DropdownItem): DropdownEntry = DropdownEntry(items.toList())

/** Menu row data shared by dropdowns and top-bar menus. */
data class WyuMenuItem(
    val text: String,
    val summary: String? = null,
    val selected: Boolean = false,
    val enabled: Boolean = true,
    val dividerBefore: Boolean = false,
    val onClick: () -> Unit,
)

enum class WyuMenuStyle { Dropdown, Glass }

/** Trigger for [WyuDropdownMenu]: current value plus chevrons. */
@Composable
fun WyuDropdownTrigger(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val open = hapticClick(enabled = enabled, action = onClick)
    Row(
        modifier = modifier
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = open)
            .padding(start = 6.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = WyuType.footnote1,
            color = if (enabled) {
                WyuColorScheme.current.onSurface
            } else {
                WyuColorScheme.current.onSurfaceVariantSummary
            },
        )
        Icon(
            imageVector = Icons.Filled.UnfoldMore,
            contentDescription = null,
            tint = WyuColorScheme.current.onSurfaceVariantSummary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
fun WyuDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    anchor: Rect,
    modifier: Modifier = Modifier,
    minWidth: Dp = 140.dp,
    maxWidth: Dp = 320.dp,
    items: List<WyuMenuItem>,
) {
    WyuAnchoredMenuPopup(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        anchor = anchor,
        items = items,
        modifier = modifier,
        minWidth = minWidth,
        maxWidth = maxWidth,
    )
}

@Composable
internal fun WyuAnchoredMenuPopup(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    anchor: Rect,
    items: List<WyuMenuItem>,
    modifier: Modifier = Modifier,
    minWidth: Dp = 140.dp,
    maxWidth: Dp = 320.dp,
    style: WyuMenuStyle = WyuMenuStyle.Dropdown,
    @Suppress("UNUSED_PARAMETER") backdrop: Any? = null,
) {
    // CJK glyphs are about 1.75x a Latin digit at the menu title size; add the
    // row inset and the checkmark gutter so labels never ellipsize.
    val units = remember(items) {
        items.maxOfOrNull { item ->
            listOfNotNull(item.text, item.summary).sumOf { value ->
                value.sumOf { ch -> if (ch.code >= 0x2E80) 1.0 else 0.55 }
            }.toFloat()
        } ?: 4f
    }
    val width = (units * 22f + 72f).coerceIn(minWidth.value, maxWidth.value).dp
    val separatorCount = items.count { it.dividerBefore }
    GlasmioMenu(
        expanded = expanded,
        onExpandedChange = { if (!it) onDismissRequest() },
        itemCount = items.size,
        modifier = modifier,
        separatorCount = separatorCount,
        externalAnchorBounds = anchor.takeIf { !it.isEmpty },
        menuWidth = width,
        anchor = {},
    ) { menuBackdrop, close ->
        items.forEach { item ->
            if (item.dividerBefore) GlasmioMenuSeparator()
            GlasmioMenuItem(
                title = item.text,
                subtitle = item.summary,
                checked = if (item.selected) true else null,
                onClick = {
                    close()
                    item.onClick()
                },
                enabled = item.enabled,
                backdrop = menuBackdrop,
            )
        }
    }
}
