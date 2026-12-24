package com.wyutools.app.ui

/**
 * Card theme tiers. Default changes the card material and keeps every other
 * glass surface live; the other two choices also set the route-wide glass tier.
 *
 * Default: cards use a pure-colour glass face over a static pre-baked Gaussian
 * blurred wallpaper bitmap (custom photo or preset gradient), sampleBackdrop=false,
 * so cards never sample live content. Every other glass surface on a default-theme
 * route (buttons, capsules, top-bar buttons, floating tabs, dialogs, menus, sheets'
 * live chrome) still samples its real backdrop in real time at tinted diffusion 1;
 * the bottom navigator bar keeps its own transparent diffusion 0 tier and is excluded.
 * Clear / 通透 restores the old Liquid clear tier for cards and other glass alike
 * (home diffusion 0, other routes the library default .5) with RegularMedium, never
 * the fully transparent Clear material. SoftGlass / 着色 applies tinted diffusion 1
 * to cards and other glass alike.
 */
enum class WyuCardTheme(val label: String, val summary: String) {
    Default("默认", "卡片用壁纸模糊玻璃，其余玻璃实时采样"),
    Clear("通透", "卡片与其它玻璃都回到旧液态玻璃的通透档"),
    SoftGlass("着色", "卡片与其它玻璃都使用着色玻璃"),
}
