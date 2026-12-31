package com.wyutools.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 当前页面内容根（WyuRoutePage 的 pageContent Box）的布局坐标，供模糊卡片把
 * 背景采样点从根坐标换算成页内坐标。左右转场滑动时页面根和卡片一起平移，
 * 相减后的页内坐标静止不动，卡片背景（以及冻结位图）固定在预定位置，跟页面
 * 内实际壁纸背景随页面移动的运动逻辑一致。
 */
internal class WyuPageContentCoordinates {
    var value: LayoutCoordinates? = null
}

internal val LocalWyuPageContentCoordinates =
    staticCompositionLocalOf<WyuPageContentCoordinates?> { null }

private data class PresetWallpaperSourceKey(
    val wallpaper: WyuWallpaper,
    val dark: Boolean,
    val surface: Color,
    val width: Int,
    val height: Int,
)

/** 预设壁纸的栅格源全页共用一份，避免每张卡片各建一张位图、也保证模糊缓存命中。 */
private object PresetWallpaperSourceCache {
    private var key: PresetWallpaperSourceKey? = null
    private var value: ImageBitmap? = null

    @Synchronized
    fun getOrCreate(key: PresetWallpaperSourceKey, create: () -> ImageBitmap?): ImageBitmap? {
        if (key == this.key) return value
        val created = create()
        this.key = key
        this.value = created
        return created
    }
}

/**
 * 默认卡片主题（纯色玻璃）卡片专用的预烘焙高斯模糊壁纸。
 *
 * 自定义照片直接取整窗照片；预设渐变壁纸（晨雾）先在 1/4 分辨率把同一套渐变
 * 栅格化，再走同一条模糊管线。复用 [rememberWyuBlurCardBackdrop]：整窗壁纸按
 * cover 缩到 1/16 或 1/32 分辨率，叠压暗量后做三次盒式模糊（近似高斯），在后台
 * 线程生成并缓存；通透度、壁纸、深浅或窗口尺寸变化时才重算，期间保留上一张。
 * 每张卡片不采样实时 backdrop，只把这张低分辨率位图按自己在根窗口的位置裁一块
 * 垫在纯色玻璃面下面，与玻璃卡片的静态预烘焙优化同量级。
 */
@Composable
internal fun rememberWyuDefaultCardBlurBackdrop(enabled: Boolean): WyuBlurCardBackdrop? {
    if (!enabled) return null
    val wallpaper = LocalWyuWallpaper.current
    val dark = LocalWyuDarkTheme.current
    val diffusion = LocalGlassAppearance.current.glassDiffusion
    val view = LocalView.current
    val width = view.width
    val height = view.height
    if (width <= 0 || height <= 0) return null
    val source = when (wallpaper) {
        WyuWallpaper.Custom -> LocalWyuCustomWallpaper.current
        else -> {
            val surface = WyuColorScheme.current.surface
            val key = PresetWallpaperSourceKey(wallpaper, dark, surface, width, height)
            PresetWallpaperSourceCache.getOrCreate(key) {
                wyuPresetWallpaperImage(wallpaper, dark, surface, width, height)
            }
        }
    } ?: return null
    val dim = if (wallpaper == WyuWallpaper.Custom) {
        val brightnessLight by WyuAppearance.customBrightnessLight.collectAsState()
        val brightnessDark by WyuAppearance.customBrightnessDark.collectAsState()
        wyuCustomWallpaperDim(if (dark) brightnessDark else brightnessLight)
    } else {
        0f
    }
    return rememberWyuBlurCardBackdrop(
        enabled = true,
        source = source,
        dark = dark,
        dim = dim,
        diffusion = diffusion,
    )
}

/**
 * 在卡片背景里画预模糊壁纸中对应卡片当前位置的一块。调用方已按圆角轮廓裁剪；
 * [origin] 为卡片在页内布局坐标里的位置，必须在绘制阶段读取，位置变化只重绘不重组。
 *
 * 绘制时把整张低分辨率位图按 1/scale 放大、再按 -origin 做亚像素平移，由
 * drawImage 的双线性采样完成裁块：不再先把 origin 取整到 1/16、1/32 的源像素
 * 索引再裁 srcOffset。源像素 16~32px 一格，位置连续变化（转场、滚动）时整数
 * 裁块会一跳一跳，视觉上就是卡片模糊背景的抖动；亚像素平移后完全平滑。
 */
internal fun Modifier.wyuCardBlurLayer(
    backdrop: WyuBlurCardBackdrop?,
    origin: () -> Offset,
): Modifier {
    if (backdrop == null) return this
    return drawBehind {
        val image = backdrop.image
        if (image.width <= 0 || image.height <= 0 || size.width <= 0f || size.height <= 0f) {
            return@drawBehind
        }
        val scaleX = backdrop.scaleX
        val scaleY = backdrop.scaleY
        if (scaleX <= 0f || scaleY <= 0f) return@drawBehind
        val point = origin()
        withTransform({
            translate(-point.x, -point.y)
            scale(1f / scaleX, 1f / scaleY, pivot = Offset.Zero)
        }) {
            drawImage(
                image = image,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(image.width, image.height),
                filterQuality = FilterQuality.Medium,
            )
        }
    }
}
