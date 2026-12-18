package com.wyutools.app.ui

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
