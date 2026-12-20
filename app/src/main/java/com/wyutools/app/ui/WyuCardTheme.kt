package com.wyutools.app.ui

/**
 * Card theme restored from main. Default changes cards only; the other two
 * choices also set the route-wide glass tier as documented below.
 *
 * Default is the pure-colour glass card theme: fixed opaque GlassSurface colour,
 * sampleBackdrop=false (no wallpaper blur/frosting). It only changes cards;
 * other glass stays tinted diffusion 1. Clear is the former Liquid choice,
 * renamed 通透: it restores the old Liquid clear-tier appearance (home diffusion
 * 0, other routes the library default .5) with RegularMedium, never the fully
 * transparent Clear material — and applies that appearance to every glass
 * control on the route, not only cards. SoftGlass is labelled 着色 and applies
 * tinted diffusion 1 to cards and other glass alike.
 */
enum class WyuCardTheme(val label: String, val summary: String) {
    Default("默认", "卡片用纯色玻璃，其余玻璃不受影响"),
    Clear("通透", "卡片与其它玻璃都回到旧液态玻璃的通透档"),
    SoftGlass("着色", "卡片与其它玻璃都使用着色玻璃"),
}
