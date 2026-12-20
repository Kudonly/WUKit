package com.wyutools.app.ui

import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import io.github.neoruaa.glasmio.scaffold.navigation.GlasmioNavHeaderMotion

/**
 * 当前导航转场是否是一次横向滑动（iOS 推入/返回）。
 *
 * [sliding] 只在两侧都是普通路由的真实左右转场里为 true：一镜到底（卡片/图标
 * morph）、顶层工具切换、顶层 tab 切换都不算，对应页面保持原来的转场表现。
 */
internal data class WyuNavSlideState(
    val sliding: Boolean,
)

internal class WyuNavMotion(
    val motion: GlasmioNavHeaderMotion,
    val slide: State<WyuNavSlideState>,
)

internal val LocalWyuNavMotion = staticCompositionLocalOf<WyuNavMotion?> { null }
