package com.wyutools.app.ui

/**
 * Card surface theme restored from main, now scoped to cards only.
 *
 * Default is main's soft wallpaper-blur card. Clear is the former Liquid
 * choice, renamed and rendered as clear native glass. SoftGlass is the tinted
 * real-time native glass card. None of these values change chrome controls,
 * menus, sheets or the bottom bar; those keep their own appearance.
 */
enum class WyuCardTheme(val label: String, val summary: String) {
    Default("默认", "磨砂壁纸底，柔和耐看"),
    Clear("通透玻璃", "清透的原生玻璃卡片"),
    SoftGlass("柔光玻璃", "实时的着色玻璃卡片"),
}
