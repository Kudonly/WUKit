package com.wyutools.app.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
 * 原因：HorizontalPager 的横向拖拽在手势判定成功后无条件 consume，即使停在
 * 第一页往右拖也照样消费，Glasmio 的 iOS 右滑返回仲裁（看到子级消费就判
 * childOwned）因此永远拿不到第一页的右滑。这里自己分流：
 *
 * - 往下一页方向（或已在第二页往右）拖动：消费事件并驱动 Pager，正常翻页。
 * - 第一页往右拖：始终不消费、不触发返回，留给外层 Glasmio iosSwipeBack。
 *   一镜到底进入的页面外层用 swipeBackExcluded 完全屏蔽了右滑返回，所以
 *   在这里第一页往右拖也必须是 no-op，不能再用松手回调补一个返回。
 */
@Composable
internal fun rememberWyuPagerSwipeModifier(
    state: PagerState,
): Modifier {
    val scope = rememberCoroutineScope()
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
                var dragging = false
                while (!dragging) {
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
                    if (!forward && state.currentPage == 0) {
                        // 第一页右滑：不消费也不返回，交回外层（morph 进入的页面外层已屏蔽）
                        return@awaitEachGesture
                    }
                    if (forward && state.currentPage >= state.pageCount - 1) return@awaitEachGesture
                    change.consume()
                    val overSlop = (abs(totalX) - touchSlop) * if (forward) -1f else 1f
                    if (overSlop != 0f) state.dispatchRawDelta(-overSlop)
                    dragging = true
                }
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
            }
        }
    }
}
