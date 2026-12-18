package com.wyutools.app.ui

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.neoruaa.glasmio.core.DefaultGlassDiffusion
import io.github.neoruaa.glasmio.core.normalizeGlassDiffusion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

enum class WyuWallpaper(val label: String) {
    // 晨雾 is the stock look: the app ships with it, so there is no "no
    // wallpaper" entry any more — every non-custom choice is a gradient.
    Mist("晨雾"),
    Jade("青岚"),
    Dusk("晚霞"),
    Aurora("极光"),
    Custom("自定义");

    fun backgroundStops(dark: Boolean, surface: Color): List<Pair<Float, Color>>? {
        val stops = when (this) {
            Custom -> return null
            Mist -> if (dark) {
                listOf(Color(0xFF24324A), Color(0xFF1D2737), Color(0xFF181E2A))
            } else {
                listOf(Color(0xFFC9DDF4), Color(0xFFE2EDF9), Color(0xFFF4F7FC))
            }

            Jade -> if (dark) {
                listOf(Color(0xFF1E352C), Color(0xFF192822), Color(0xFF16201C))
            } else {
                listOf(Color(0xFFCBE8DB), Color(0xFFE0F1E9), Color(0xFFF0F7F3))
            }

            Dusk -> if (dark) {
                listOf(Color(0xFF3B2732), Color(0xFF2B2029), Color(0xFF221C22))
            } else {
                listOf(Color(0xFFF6D2C2), Color(0xFFF7E4DA), Color(0xFFFBF1F3))
            }

            Aurora -> if (dark) {
                listOf(Color(0xFF2F2650), Color(0xFF23203A), Color(0xFF1C1A2C))
            } else {
                listOf(Color(0xFFDCD2F6), Color(0xFFE4E8FA), Color(0xFFF2EEFB))
            }
        }
        return listOf(
            0f to stops[0],
            0.38f to stops[1],
            0.72f to stops[2],
            1f to surface,
        )
    }

    fun background(dark: Boolean, surface: Color): Brush? {
        val stops = backgroundStops(dark, surface) ?: return null
        return Brush.verticalGradient(*stops.toTypedArray())
    }

    /**
     * 预设壁纸下卡片不再逐帧采样壁纸，纯色和 Monet 取色都改用这个「玻璃态代表色」。
     * 颜色固定，不随通透度档位变化——调用方不需要订阅 [LocalGlassAppearance]，
     * 通透度滑动时不会触发全页面重算。自定义照片没有固定色标，仍由
     * [WyuAppearance.monetSeed] 决定。
     */
    fun glassStateColor(dark: Boolean, tint: Color? = null): Color? {
        val stops = backgroundStops(dark, Color.Black) ?: return null
        // 浅色壁纸的辨识色在渐变首段（最饱和）；深色沿用中段更贴合实时玻璃观感。
        val source = (if (dark) stops.getOrNull(1)?.second else stops.firstOrNull()?.second)
            ?: return null
        return if (dark) {
            source.wyuGlassFaceColor(dark, DefaultGlassDiffusion, tint)
        } else {
            source.wyuLightGlassFaceColor(tint)
        }
    }

    /**
     * One representative colour for Monet key-colour extraction. 深色卡片本身走
     * 玻璃态变换，主题色跟着卡片走；浅色玻璃经过提亮会冲淡壁纸色相，所以 Monet
     * 直接从壁纸首段取原色，主题色才贴着壁纸本身。
     */
    fun seedColor(dark: Boolean): Color? = if (dark) {
        glassStateColor(dark)
    } else {
        backgroundStops(false, Color.Black)?.firstOrNull()?.second
    }
}

/**
 * 浅色下卡片玻璃的代表色：以壁纸首段色为底，大幅向白提亮成淡色玻璃，只留一点
 * 色相。颜色固定、不随通透度档位变化。不做实时玻璃那套黑白端点拉伸——那会把
 * 四套壁纸冲成没有区别的近白。
 */
private fun Color.wyuLightGlassFaceColor(tint: Color?): Color {
    var r = red
    var g = green
    var b = blue

    // 向白提亮到接近白的淡玻璃档，壁纸色相只留一丝；不做端点拉伸。
    val lift = 0.68f
    r += (1f - r) * lift
    g += (1f - g) * lift
    b += (1f - b) * lift

    // 固定白雾，进一步压淡色相；不读通透度，避免订阅它的页面重算。
    val faceFillAlpha = 0.16f
    r += (1f - r) * faceFillAlpha
    g += (1f - g) * faceFillAlpha
    b += (1f - b) * faceFillAlpha

    if (tint != null && tint.alpha > 0f) {
        val overlay = (tint.alpha * 1.25f).coerceIn(0f, 1f)
        r += (tint.red - r) * overlay
        g += (tint.green - g) * overlay
        b += (tint.blue - b) * overlay
    }
    return Color(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), 1f)
}

/**
 * 复刻 Glasmio RegularMedium 的 face 颜色响应：亮度 roll-off、饱和度与黑白端点，
 * 再叠 glass diffusion 的 faceFill 和可选 tint。只用于算静态代表色，不参与绘制。
 */
private fun Color.wyuGlassFaceColor(
    dark: Boolean,
    glassDiffusion: Float,
    tint: Color?,
): Color {
    val d = normalizeGlassDiffusion(glassDiffusion)
    var r = red
    var g = green
    var b = blue
    var luminance = 0.2126f * r + 0.7152f * g + 0.0722f * b
    // RegularMedium is the "wide" material: its dark roll-off is 0.65.
    val rollOff = if (!dark) 0f else {
        val base = 0.65f
        if (d >= 0.5f) base else {
            val clear = 0.55f
            clear + (base - clear) * (2f * d).coerceIn(0f, 1f)
        }
    }
    if (rollOff > 0f) {
        val gain = (1f - luminance * rollOff).coerceIn(0f, 1f)
        val mix = 1f + 0.3f * (1f - gain)
        val lumGain = luminance * gain
        r = lumGain + (r * gain - lumGain) * mix
        g = lumGain + (g * gain - lumGain) * mix
        b = lumGain + (b * gain - lumGain) * mix
        luminance = 0.2126f * r + 0.7152f * g + 0.0722f * b
    }
    val saturation = if (dark) 1.3f else 1.2f
    val black = if (dark) 0.125f else 0.4f
    val white = if (dark) 1.125f else 1.03f
    val base = luminance * (white - black) + black
    r = (base + (r - luminance) * saturation).coerceIn(0f, 1f)
    g = (base + (g - luminance) * saturation).coerceIn(0f, 1f)
    b = (base + (b - luminance) * saturation).coerceIn(0f, 1f)
    val faceFill = if (dark) {
        if (d <= 0.5f) Color.Transparent else {
            Color(0.125f, 0.125f, 0.125f, 0.5f * ((d - 0.5f) * 2f).coerceIn(0f, 1f))
        }
    } else if (d < 0.5f) {
        Color.White.copy(alpha = 0.2f * (2f * d).coerceIn(0f, 1f))
    } else {
        Color.White.copy(alpha = (0.2f + 0.3f * ((d - 0.5f) * 2f).coerceIn(0f, 1f)))
    }
    if (faceFill.alpha > 0f) {
        r += (faceFill.red - r) * faceFill.alpha
        g += (faceFill.green - g) * faceFill.alpha
        b += (faceFill.blue - b) * faceFill.alpha
    }
    if (tint != null && tint.alpha > 0f) {
        val overlay = (tint.alpha * 1.25f).coerceIn(0f, 1f)
        r += (tint.red - r) * overlay
        g += (tint.green - g) * overlay
        b += (tint.blue - b) * overlay
    }
    return Color(r, g, b, 1f)
}

enum class WyuThemeMode(val label: String) {
    Dark("深色"),
    Light("浅色"),
    System("跟随系统"),
}

/**
 * 应用内字号。
 *
 * [TextScaleFollowSystem]（0）表示跟随系统，其余是**绝对**的字体缩放（1.0 = 标准）。
 * 不做「系统值 × 倍数」——用户既然把滑条调回 100%，就应当回到 1.0，
 * 而不是在系统已经放大过的字号上再乘一次。
 */
const val TextScaleFollowSystem = 0f

/** 滑条的下限与上限，按 1.0 = 标准换算成 85% ~ 140%。 */
const val TextScaleMin = 0.85f
const val TextScaleMax = 1.40f

/** 把任意浮点缩放收敛到 1% 的整数网格上（滑条拖动时用）。 */
fun quantizeTextScale(scale: Float): Float =
    if (scale <= TextScaleFollowSystem) {
        TextScaleFollowSystem
    } else {
        ((scale * 100f).roundToInt() / 100f).coerceIn(TextScaleMin, TextScaleMax)
    }

fun wyuHomeBackgroundStops(
    dark: Boolean,
    surface: Color,
    primary: Color,
): List<Pair<Float, Color>> {
    val tint = lerp(surface, primary, if (dark) 0.12f else 0.16f)
    return listOf(
        0f to tint,
        0.34f to surface,
        1f to surface,
    )
}

fun wyuHomeBackground(dark: Boolean, surface: Color, primary: Color): Brush {
    return Brush.verticalGradient(*wyuHomeBackgroundStops(dark, surface, primary).toTypedArray())
}

fun DrawScope.drawWyuImageCover(image: ImageBitmap, dim: Float = 0f) {
    if (image.width <= 0 || image.height <= 0 || size.width <= 0f || size.height <= 0f) return
    val scale = max(size.width / image.width, size.height / image.height)
    val width = image.width * scale
    val height = image.height * scale
    drawImage(
        image = image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset(
            ((size.width - width) / 2f).roundToInt(),
            ((size.height - height) / 2f).roundToInt(),
        ),
        dstSize = IntSize(width.roundToInt(), height.roundToInt()),
        filterQuality = FilterQuality.Medium,
    )
    if (dim > 0f) {
        drawRect(Color.Black.copy(alpha = dim.coerceAtMost(0.92f)))
    }
}

/** Rasterise a preset gradient so the default-theme menu can blur the same
 *  wallpaper bitmap as the custom-wallpaper path. */
internal fun wyuPresetWallpaperImage(
    wallpaper: WyuWallpaper,
    dark: Boolean,
    surface: Color,
    widthPx: Int,
    heightPx: Int,
): ImageBitmap? {
    val stops = wallpaper.backgroundStops(dark, surface) ?: return null
    val w = (widthPx / 4f).roundToInt().coerceAtLeast(1)
    val h = (heightPx / 4f).roundToInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val shader = LinearGradient(
        0f, 0f, 0f, h.toFloat(),
        IntArray(stops.size) { stops[it].second.toArgb() },
        FloatArray(stops.size) { stops[it].first },
        Shader.TileMode.CLAMP,
    )
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply { this.shader = shader }
    Canvas(bitmap).drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    return bitmap.asImageBitmap()
}

/** Slider percentage is the wallpaper's actual brightness; each mode stores its own. */
fun wyuCustomWallpaperDim(brightness: Float): Float =
    (1f - brightness.coerceIn(0.5f, 1f)).coerceIn(0f, 0.92f)

internal const val WyuSoftGlassBlurMin = 0

object WyuAppearance {
    private const val PrefsName = "appearance"
    private const val KeyWallpaper = "wallpaper"
    private const val KeyThemeMode = "theme_mode"
    // 旧版按档位存字符串，保留用于一次性迁移。
    private const val KeyTextSize = "text_size"
    private const val KeyTextScale = "text_scale"
    // Retired single-value key; still read as the fallback for the light value.
    private const val KeyCustomBrightness = "custom_brightness"
    private const val KeyCustomBrightnessLight = "custom_brightness_light"
    private const val KeyCustomBrightnessDark = "custom_brightness_dark"
    private const val BrightnessDarkDefault = 0.6f
    private const val KeyGlassDiffusion = "glass_diffusion"
    private const val KeyHdrEffects = "hdr_effects"
    private const val KeyPerformanceMode = "performance_mode"
    private const val DefaultPerformanceMode = true
    private const val KeyTranslucentCardTransparency = "translucent_card_transparency"
    private const val DefaultTranslucentCardTransparency = 0.32f
    private const val KeyMonetSeed = "monet_seed"
    private const val KeyPaletteScheme = "monet_palette_scheme"
    private const val CustomFileName = "custom_wallpaper.jpg"
    private const val MaxWallpaperSide = 2560

    private val _wallpaper = MutableStateFlow(WyuWallpaper.Mist)
    val wallpaper: StateFlow<WyuWallpaper> = _wallpaper.asStateFlow()

    private val _themeMode = MutableStateFlow(WyuThemeMode.System)
    val themeMode: StateFlow<WyuThemeMode> = _themeMode.asStateFlow()

    private val _textScale = MutableStateFlow(TextScaleFollowSystem)
    val textScale: StateFlow<Float> = _textScale.asStateFlow()

    private val _customWallpaper = MutableStateFlow<ImageBitmap?>(null)
    val customWallpaper: StateFlow<ImageBitmap?> = _customWallpaper.asStateFlow()

    private val _hasCustomWallpaper = MutableStateFlow(false)
    val hasCustomWallpaper: StateFlow<Boolean> = _hasCustomWallpaper.asStateFlow()

    private val _customBrightnessLight = MutableStateFlow(1f)
    val customBrightnessLight: StateFlow<Float> = _customBrightnessLight.asStateFlow()

    // Dark mode no longer forces a dim, so its slider starts at 80%.
    private val _customBrightnessDark = MutableStateFlow(BrightnessDarkDefault)
    val customBrightnessDark: StateFlow<Float> = _customBrightnessDark.asStateFlow()

    private val _glassDiffusion = MutableStateFlow(GlassDiffusionTinted)
    val glassDiffusion: StateFlow<Float> = _glassDiffusion.asStateFlow()

    /** 通透度现在只有两档：通透=0，着色=1。0.5 只作为“通透”档下二级页的内部默认值。 */
    const val GlassDiffusionClear = 0f
    const val GlassDiffusionTinted = 1f

    private fun snapGlassDiffusion(value: Float): Float =
        if (normalizeGlassDiffusion(value) < DefaultGlassDiffusion) {
            GlassDiffusionClear
        } else {
            GlassDiffusionTinted
        }

    fun isGlassTinted(value: Float): Boolean =
        normalizeGlassDiffusion(value) >= DefaultGlassDiffusion

    /**
     * 某一路由实际使用的玻璃通透度。
     * - home（常用/更多/我 三页）：不管设置选哪档都强制 0（通透），大玻璃卡与
     *   顶栏钮、底栏、小控件一致，不随「着色」档变浑；
     * - 其余二级页：着色档 1（着色），通透档 0.5（库的默认通透度）。
     */
    fun effectiveGlassDiffusion(selected: Float, isHome: Boolean): Float = when {
        isHome -> GlassDiffusionClear
        isGlassTinted(selected) -> GlassDiffusionTinted
        else -> DefaultGlassDiffusion
    }

    private val _hdrEffects = MutableStateFlow(false)
    val hdrEffects: StateFlow<Boolean> = _hdrEffects.asStateFlow()

    // 二级页卡片的半透明卡回退开关；默认开启以保持当前性能优化。
    private val _performanceMode = MutableStateFlow(DefaultPerformanceMode)
    val performanceMode: StateFlow<Boolean> = _performanceMode.asStateFlow()

    /** 半透明卡片的透明度（0=不透明，1=完全透明）；默认 32%，即底色不透明度 68%。 */
    const val TranslucentCardTransparencyMin = 0.15f
    const val TranslucentCardTransparencyMax = 0.70f
    private val _translucentCardTransparency = MutableStateFlow(DefaultTranslucentCardTransparency)
    val translucentCardTransparency: StateFlow<Float> = _translucentCardTransparency.asStateFlow()

    private val _monetSeed = MutableStateFlow<Int?>(null)
    val monetSeed: StateFlow<Int?> = _monetSeed.asStateFlow()

    private val _paletteScheme = MutableStateFlow(WyuPaletteScheme.Default)
    val paletteScheme: StateFlow<WyuPaletteScheme> = _paletteScheme.asStateFlow()

    private val _customWallpaperResolved = MutableStateFlow(false)

    /** True once the custom wallpaper bitmap is available (or known absent). */
    val customWallpaperResolved: StateFlow<Boolean> = _customWallpaperResolved.asStateFlow()

    private var prefs: SharedPreferences? = null
    @Volatile
    private var loadingCustom = false

    fun ensureLoaded(context: Context) {
        if (prefs != null) return
        val appContext = context.applicationContext
        val loaded = appContext.getSharedPreferences(PrefsName, Context.MODE_PRIVATE)
        prefs = loaded
        _hasCustomWallpaper.value = customFile(appContext).let { it.isFile && it.length() > 0L }
        if (!_hasCustomWallpaper.value) _customWallpaperResolved.value = true
        _customBrightnessLight.value = loaded
            .getFloat(KeyCustomBrightnessLight, loaded.getFloat(KeyCustomBrightness, 1f))
            .coerceIn(0.5f, 1f)
        _customBrightnessDark.value = loaded
            .getFloat(KeyCustomBrightnessDark, BrightnessDarkDefault)
            .coerceIn(0.5f, 1f)
        // 旧版连续值/“默认”0.5 迁成两档：低于默认的归通透，其余归着色。
        _glassDiffusion.value = snapGlassDiffusion(
            loaded.getFloat(KeyGlassDiffusion, DefaultGlassDiffusion),
        )
        _hdrEffects.value = loaded.getBoolean(KeyHdrEffects, false)
        _performanceMode.value = loaded.getBoolean(KeyPerformanceMode, DefaultPerformanceMode)
        _translucentCardTransparency.value = loaded
            .getFloat(KeyTranslucentCardTransparency, DefaultTranslucentCardTransparency)
            .coerceIn(TranslucentCardTransparencyMin, TranslucentCardTransparencyMax)
        _monetSeed.value = loaded.getInt(KeyMonetSeed, 0).takeIf { it != 0 }
        _paletteScheme.value = WyuPaletteScheme.fromStored(loaded.getString(KeyPaletteScheme, null))
        val saved = WyuWallpaper.entries
            .firstOrNull { it.name == loaded.getString(KeyWallpaper, null) }
        // A stored custom choice that no longer has a file falls back to the
        // stock 晨雾; the retired "Default" entry resolves to the same thing.
        _wallpaper.value = when {
            saved == WyuWallpaper.Custom && !_hasCustomWallpaper.value -> WyuWallpaper.Mist
            saved != null -> saved
            else -> WyuWallpaper.Mist
        }
        _themeMode.value = WyuThemeMode.entries
            .firstOrNull { it.name == loaded.getString(KeyThemeMode, null) }
            ?: WyuThemeMode.System
        _textScale.value = if (loaded.contains(KeyTextScale)) {
            quantizeTextScale(loaded.getFloat(KeyTextScale, TextScaleFollowSystem))
        } else {
            // 旧版本存的是档位名，换算成等价的绝对缩放。
            when (loaded.getString(KeyTextSize, null)) {
                "Small" -> 0.9f
                "Standard" -> 1f
                "Large" -> 1.15f
                "ExtraLarge" -> 1.30f
                else -> TextScaleFollowSystem
            }
        }
    }

    /** [scale] 传 [TextScaleFollowSystem] 表示跟随系统，其余按 1% 收敛后保存。 */
    fun setTextScale(context: Context, scale: Float) {
        ensureLoaded(context)
        val target = quantizeTextScale(scale)
        if (_textScale.value == target) return
        _textScale.value = target
        prefs?.edit()?.putFloat(KeyTextScale, target)?.apply()
    }

    fun setThemeMode(context: Context, mode: WyuThemeMode) {
        ensureLoaded(context)
        if (_themeMode.value == mode) return
        _themeMode.value = mode
        prefs?.edit()?.putString(KeyThemeMode, mode.name)?.apply()
    }

    fun setWallpaper(context: Context, wallpaper: WyuWallpaper) {
        ensureLoaded(context)
        if (wallpaper == WyuWallpaper.Custom && !_hasCustomWallpaper.value) return
        if (_wallpaper.value == wallpaper) return
        prefs?.edit()?.putString(KeyWallpaper, wallpaper.name)?.apply()
        _wallpaper.value = wallpaper
    }

    fun setCustomBrightness(context: Context, brightness: Float, dark: Boolean) {
        ensureLoaded(context)
        val clamped = brightness.coerceIn(0.5f, 1f)
        val target = if (dark) _customBrightnessDark else _customBrightnessLight
        if (target.value == clamped) return
        target.value = clamped
        prefs?.edit()
            ?.putFloat(if (dark) KeyCustomBrightnessDark else KeyCustomBrightnessLight, clamped)
            ?.apply()
    }

    fun setGlassDiffusion(context: Context, value: Float) {
        ensureLoaded(context)
        val snapped = snapGlassDiffusion(normalizeGlassDiffusion(value))
        if (_glassDiffusion.value == snapped) return
        _glassDiffusion.value = snapped
        prefs?.edit()?.putFloat(KeyGlassDiffusion, snapped)?.apply()
    }

    /** HDR 输出开关；同步落盘，重建 Activity 后 onCreate 才能立刻读到正确值。 */
    fun setHdrEffects(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        if (_hdrEffects.value == enabled) return
        _hdrEffects.value = enabled
        prefs?.edit()?.putBoolean(KeyHdrEffects, enabled)?.commit()
    }

    /**
     * 性能模式：开启时非首页二级页卡片用直接的半透明主题底色；
     * 关闭后恢复组件原来的实时液态玻璃。只改 StateFlow，不重建 Activity。
     */
    fun setPerformanceMode(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        if (_performanceMode.value == enabled) return
        _performanceMode.value = enabled
        prefs?.edit()?.putBoolean(KeyPerformanceMode, enabled)?.apply()
    }

    /** 调整性能模式半透明卡片的透明度；立即生效，无需重建 Activity。 */
    fun setTranslucentCardTransparency(context: Context, value: Float) {
        ensureLoaded(context)
        val clamped = value.coerceIn(TranslucentCardTransparencyMin, TranslucentCardTransparencyMax)
        if (_translucentCardTransparency.value == clamped) return
        _translucentCardTransparency.value = clamped
        prefs?.edit()?.putFloat(KeyTranslucentCardTransparency, clamped)?.apply()
    }

    /** 取色方案；独立于卡片表面主题，切换主题后仍然保留。 */
    fun setPaletteScheme(context: Context, scheme: WyuPaletteScheme) {
        ensureLoaded(context)
        if (_paletteScheme.value == scheme) return
        _paletteScheme.value = scheme
        prefs?.edit()?.putString(KeyPaletteScheme, scheme.name)?.apply()
    }

    suspend fun loadCustomWallpaper(context: Context) {
        if (_customWallpaper.value != null) {
            _customWallpaperResolved.value = true
            return
        }
        if (loadingCustom) return
        val appContext = context.applicationContext
        val file = customFile(appContext)
        if (!file.isFile) {
            _hasCustomWallpaper.value = false
            _customWallpaperResolved.value = true
            return
        }
        loadingCustom = true
        try {
            val bitmap = withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
            }
            if (bitmap == null) {
                _hasCustomWallpaper.value = false
                if (_wallpaper.value == WyuWallpaper.Custom) {
                    prefs?.edit()?.putString(KeyWallpaper, WyuWallpaper.Mist.name)?.apply()
                    _wallpaper.value = WyuWallpaper.Mist
                }
                return
            }
            // Publish the decoded frame before quantizing: the seed is normally
            // already restored from prefs and only tints the theme, so it must
            // not hold the wallpaper back during startup.
            _customWallpaper.value = bitmap.asImageBitmap()
            _customWallpaperResolved.value = true
            if (_monetSeed.value == null) {
                val seed = withContext(Dispatchers.IO) {
                    runCatching { WyuMonet.seedFromBitmap(bitmap) }.getOrNull()
                }
                if (seed != null) applyMonetSeed(seed)
            }
        } finally {
            loadingCustom = false
            _customWallpaperResolved.value = true
        }
    }

    suspend fun decodeWallpaperForCrop(context: Context, uri: Uri): Bitmap? {
        val appContext = context.applicationContext
        return withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    decodeModern(appContext, uri)
                } else {
                    decodeLegacy(appContext, uri)
                }
            }.getOrNull()
        }
    }

    suspend fun applyCustomWallpaper(context: Context, source: Bitmap, crop: Rect): Boolean {
        ensureLoaded(context)
        val appContext = context.applicationContext
        val metrics = appContext.resources.displayMetrics
        val bitmap = withContext(Dispatchers.IO) {
            runCatching {
                cropToScreen(source, crop, metrics.widthPixels, metrics.heightPixels)
            }.getOrNull()
        } ?: return false
        return publishCustomWallpaper(appContext, bitmap)
    }

    private suspend fun publishCustomWallpaper(context: Context, bitmap: Bitmap): Boolean {
        val saved = withContext(Dispatchers.IO) {
            runCatching {
                val seed = WyuMonet.seedFromBitmap(bitmap)
                saveCustomWallpaper(context, bitmap) to seed
            }.getOrNull()
        }
        if (saved == null || !saved.first) return false

        _customWallpaper.value = bitmap.asImageBitmap()
        _customWallpaperResolved.value = true
        _hasCustomWallpaper.value = true
        prefs?.edit()?.putString(KeyWallpaper, WyuWallpaper.Custom.name)?.apply()
        _wallpaper.value = WyuWallpaper.Custom
        applyMonetSeed(saved.second)
        return true
    }

    private fun applyMonetSeed(seed: Int?) {
        if (_monetSeed.value == seed) return
        _monetSeed.value = seed
        prefs?.edit()?.putInt(KeyMonetSeed, seed ?: 0)?.apply()
    }

    private fun customFile(context: Context): File =
        File(context.applicationContext.filesDir, CustomFileName)

    private fun saveCustomWallpaper(context: Context, bitmap: Bitmap): Boolean {
        val target = customFile(context)
        val temp = File(target.parentFile, "${target.name}.tmp")
        FileOutputStream(temp).use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)) return false
            out.fd.sync()
        }
        if (temp.renameTo(target)) return true
        return runCatching {
            temp.copyTo(target, overwrite = true)
            temp.delete()
            true
        }.getOrDefault(false)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeModern(context: Context, uri: Uri): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val width = info.size.width
            val height = info.size.height
            val longSide = max(width, height)
            if (longSide > MaxWallpaperSide) {
                val scale = MaxWallpaperSide.toFloat() / longSide
                decoder.setTargetSize(
                    (width * scale).roundToInt().coerceAtLeast(1),
                    (height * scale).roundToInt().coerceAtLeast(1),
                )
            }
        }
    }

    private fun decodeLegacy(context: Context, uri: Uri): Bitmap {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val width = bounds.outWidth
        val height = bounds.outHeight
        require(width > 0 && height > 0)

        var sample = 1
        while (max(width / sample, height / sample) > MaxWallpaperSide) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: error("Unable to decode wallpaper")

        val orientation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        return rotateByExif(bitmap, orientation)
    }

    private fun rotateByExif(source: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }

            else -> return source
        }
        return runCatching {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
                .also { if (it !== source) source.recycle() }
        }.getOrDefault(source)
    }

    private fun cropToScreen(source: Bitmap, crop: Rect, targetWidth: Int, targetHeight: Int): Bitmap {
        if (targetWidth <= 0 || targetHeight <= 0) return source
        val src = Rect(crop)
        src.intersect(0, 0, source.width, source.height)
        require(!src.isEmpty)
        val result = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        canvas.drawBitmap(
            source,
            src,
            Rect(0, 0, targetWidth, targetHeight),
            paint,
        )
        if (result !== source) source.recycle()
        return result
    }
}

val LocalWyuWallpaper = staticCompositionLocalOf { WyuWallpaper.Mist }
val LocalWyuCustomWallpaper = staticCompositionLocalOf<ImageBitmap?> { null }
val LocalWyuDarkTheme = staticCompositionLocalOf { false }
