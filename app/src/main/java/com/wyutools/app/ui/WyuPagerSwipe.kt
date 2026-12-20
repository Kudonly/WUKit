package com.wyutools.app.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 双页工具的左/右翻页手势改由这里驱动（Pager 自身 userScrollEnabled = false）。
 *
 * 原因：HorizontalPager 的横向拖拽在手勢判定成功后无条件 consume，即使停在
 * 第一页往右拖也照样消费，Glasmio 的 iOS 右滑返回仲裁（看到子级消费就判
 * childOwned）因此永远拿不到第一页的右滑。这里自己分流：
 *
 * - 往下一页方向（或已在第二页往右）拖动：消费事件并驱动 Pager，正常翻页。
 * - 第一页往右拖：不消费，留给外层 Glasmio iosSwipeBack 做跟手右滑返回。
 * - 第一页往右拖但该页是一镜到底进入（外层屏蔽了 iosSwipeBack）：
 *   消费拖动避免 Pager 抢走，松手时按距离/速度调用 [manualBack] 触发返回。
 */
@Composable
internal fun rememberWyuPagerSwipeModifier(
    state: PagerState,
    manualBack: (() -> Unit)?,
): Modifier {
    val scope = rememberCoroutineScope()
    val currentManualBack = rememberUpdatedState(manualBack)
    return remember(state) {
        Modifier.pointerInput(state) {
            val touchSlop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                val pointerId = down.id
                val velocity = VelocityTracker()
                velocity.addPosition(down.uptimeMillis, down.position)
                var totalX = 0f
                var totalY = 0f
                var claim = 0 // 0 = none, 1 = pager drag, 2 = manual back
                while (claim == 0) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: return@awaitEachGesture
                    if (!change.pressed || change.isConsumed) return@awaitEachGesture
                    val dx = change.positionChange().x
                    val dy = change.positionChange().y
                    totalX += dx
                    totalY += dy
                    velocity.addPosition(change.uptimeMillis, change.position)
                    if (abs(totalY) > touchSlop && abs(totalY) > abs(totalX)) {
                        // 竖向列表滚动，交给子级
                        return@awaitEachGesture
                    }
                    if (abs(totalX) < touchSlop) continue
                    val forward = totalX < 0f
                    if (forward) {
                        if (state.currentPage >= state.pageCount - 1) return@awaitEachGesture
                    } else if (state.currentPage == 0) {
                        if (currentManualBack.value == null) {
                            // 留在页面上不消费：外层右滑返回接管
                            return@awaitEachGesture
                        }
                        change.consume()
                        claim = 2
                        break
                    }
                    change.consume()
                    val overSlop = (abs(totalX) - touchSlop) * if (forward) -1f else 1f
                    if (overSlop != 0f) state.dispatchRawDelta(-overSlop)
                    claim = 1
                }
                if (claim == 1) {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        velocity.addPosition(change.uptimeMillis, change.position)
                        if (!change.pressed) break
                        val dx = change.positionChange().x
                        change.consume()
                        if (dx != 0f) state.dispatchRawDelta(-dx)
                    }
                    val width = size.width.coerceAtLeast(1)
                    val vx = velocity.calculateVelocity().x
                    val continuous = state.currentPage + state.currentPageOffsetFraction
                    val target = when {
                        vx < -width * 0.75f -> (state.currentPage + 1).coerceAtMost(state.pageCount - 1)
                        vx > width * 0.75f -> (state.currentPage - 1).coerceAtLeast(0)
                        else -> continuous.toInt().let { if (continuous - it >= 0.5f) it + 1 else it }
                            .coerceIn(0, state.pageCount - 1)
                    }
                    scope.launch {
                        state.animateScrollToPage(target)
                    }
                } else if (claim == 2) {
                    var travel = totalX
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        velocity.addPosition(change.uptimeMillis, change.position)
                        if (!change.pressed) break
                        travel += change.positionChange().x
                        change.consume()
                    }
                    val width = size.width.coerceAtLeast(1)
                    val vx = velocity.calculateVelocity().x
                    if (travel > width * 0.22f || vx > width * 1.3f) {
                        currentManualBack.value?.invoke()
                    }
                }
            }
        }
    }
}

/** 一镜到底进入的双页页面在外层屏蔽了 iosSwipeBack，第一页右滑改用松手触发返回。 */
@Composable
internal fun wyuPagerManualBack(onBack: () -> Unit): (() -> Unit)? {
    val route = LocalWyuMorphRoute.current
    val morphOpened = route != null && isMorphOpened(route)
    return remember(morphOpened, onBack) { if (morphOpened) onBack else null }
}
