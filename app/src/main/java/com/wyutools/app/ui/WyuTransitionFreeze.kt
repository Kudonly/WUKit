package com.wyutools.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize

/**
 * 转场期间把一块玻璃内容冻结成静态位图。
 *
 * 转场起始帧用实时玻璃录一次，之后整场转场都只贴这张位图：不再每帧重跑玻璃
 * 着色器，也不再每帧为它重录 backdrop 采样源。卡片/底栏在转场中的变化只有
 * 位移、缩放、透明度——这些都算在冻结层之外，照旧实时。
 *
 * 位图只活到转场结束，[freezing] 一变 false 就释放，避免长持大块像素。
 * 录到位图之前的那一两帧仍走实时路径，所以转场起手不会跳变。
 */
@Composable
internal fun WyuTransitionFreeze(
    freezing: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val layer = rememberGraphicsLayer()
    val frozen = remember { mutableStateOf<ImageBitmap?>(null) }
    val recorded = remember { booleanArrayOf(false) }
    LaunchedEffect(freezing) {
        frozen.value = null
        recorded[0] = false
        if (!freezing) return@LaunchedEffect
        repeat(24) {
            withFrameNanos { }
            if (recorded[0] && frozen.value == null) {
                frozen.value = runCatching { layer.toImageBitmap() }.getOrNull()
            }
            if (frozen.value != null) return@LaunchedEffect
        }
    }
    Box(
        modifier.drawWithContent {
            val bitmap = frozen.value
            if (freezing && bitmap != null) {
                drawImage(
                    bitmap,
                    dstSize = IntSize(
                        size.width.toInt().coerceAtLeast(1),
                        size.height.toInt().coerceAtLeast(1),
                    ),
                )
            } else {
                layer.record { this@drawWithContent.drawContent() }
                recorded[0] = true
                drawLayer(layer)
            }
        },
    ) {
        content()
    }
}
