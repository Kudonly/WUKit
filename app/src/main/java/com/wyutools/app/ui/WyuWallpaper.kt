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
import android.graphics.RectF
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
import androidx.compose.ui.graphics.asAndroidBitmap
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

/** 默认壁纸使用 Glasmio demo 的 grouped background；想用照片的人仍可选相册自定义。 */
internal fun wyuDefaultWallpaperColor(dark: Boolean): Color =
    if (dark) Color.Black else Color(0xFFF2F2F6)

/** demo 的普通 GlasmioCard 底色（elevatedBackground），不透明、不采样玻璃。 */
internal fun wyuDefaultSolidCardColor(dark: Boolean): Color =
    if (dark) Color(0xFF1C1C1E) else Color.White

enum class WyuWallpaper(val label: String) {
    // 中性纯色是默认外观；晨雾保留原预设蓝色渐变，自定义可换照片。
    Mist("晨雾"),
    Default("默认"),
    Custom("自定义");

    fun backgroundStops(dark: Boolean, surface: Color): List<Pair<Float, Color>>? = when (this) {
        Custom -> null
        // 默认：demo 的中性纯色背景。
        Default -> wyuDefaultWallpaperColor(dark).let { listOf(0f to it, 1f to it) }

        // 晨雾：恢复原来预设的四段蓝色渐变。
        Mist -> {
            val stops = if (dark) {
                listOf(Color(0xFF24324A), Color(0xFF1D2737), Color(0xFF181E2A))
            } else {
                listOf(Color(0xFFC9DDF4), Color(0xFFE2EDF9), Color(0xFFF4F7FC))
            }
            listOf(
                0f to stops[0],
                0.38f to stops[1],
                0.72f to stops[2],
                1f to surface,
            )
        }
    }

    fun background(dark: Boolean, surface: Color): Brush? {
        val stops = backgroundStops(dark, surface) ?: return null
        return Brush.verticalGradient(*stops.toTypedArray())
    }

    /**
     * 预设壁纸下只给仍走纯色路径的控件取色，沿用原晨雾主题的淡玻璃代表色以保持
     * 主色/按钮/文字层级稳定；「默认」壁纸的卡片本身会直接使用 demo 纯色，不经过这里。
     */
    fun glassStateColor(dark: Boolean, tint: Color? = null): Color? = when (this) {
        Custom -> null
        Default, Mist -> {
            val source = if (dark) Color(0xFF1D2737) else Color(0xFFC9DDF4)
            if (dark) source.wyuGlassFaceColor(dark, DefaultGlassDiffusion, tint)
            else source.wyuLightGlassFaceColor(tint)
        }
    }

    /** 预设壁纸沿用原默认主题的蓝色系 seed，不随 demo 的中性背景变灰。 */
    fun seedColor(dark: Boolean): Color? = when (this) {
        Custom -> null
        Default, Mist -> if (dark) {
            Color(0xFF1D2737).wyuGlassFaceColor(true, DefaultGlassDiffusion, null)
        } else {
            Color(0xFFC9DDF4)
        }
    }
}

/**
 * 自定义照片没有预设渐变标，但 [WyuAppearance.monetSeed] 已从照片量化出
 * 主题种子。仅浅色默认主题的纯色玻璃卡用同一个种子计算静态代表色：向白
 * 提亮成壁纸同源的淡色玻璃。深色模式还原原来的中性主题容器取色，不走壁纸
 * 染色。纯计算、不采样；种子尚未就绪时返回 null，由调用方回退到容器色。
 */
internal fun wyuCustomWallpaperLightGlassColor(
    seedArgb: Int?,
    tint: Color? = null,
): Color? {
    if (seedArgb == null) return null
    return Color(seedArgb).wyuLightGlassFaceColor(tint)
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
    private const val KeyHdrEffects = "hdr_effects"
    private const val KeyCardTheme = "card_theme"
    private const val KeyMonetSeed = "monet_seed"
    private const val KeyPaletteScheme = "monet_palette_scheme"
    private const val KeyAutoUpdateCheck = "auto_update_check"
    private const val KeyAutoUpdateCheckedAt = "auto_update_checked_at"
    private const val KeyAutoUpdateDismissedVersion = "auto_update_dismissed_version"
    private const val CustomFileName = "custom_wallpaper.jpg"
    private const val MaxWallpaperSide = 2560

    private val _wallpaper = MutableStateFlow(WyuWallpaper.Default)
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

    private val _hdrEffects = MutableStateFlow(false)
    val hdrEffects: StateFlow<Boolean> = _hdrEffects.asStateFlow()

    /** 卡片主题（由 main 的 card_theme 恢复）；只控制 WyuGlass.Card 表面。 */
    private val _cardTheme = MutableStateFlow(WyuCardTheme.Default)
    val cardTheme: StateFlow<WyuCardTheme> = _cardTheme.asStateFlow()

    private val _monetSeed = MutableStateFlow<Int?>(null)
    val monetSeed: StateFlow<Int?> = _monetSeed.asStateFlow()

    private val _paletteScheme = MutableStateFlow(WyuPaletteScheme.Default)
    val paletteScheme: StateFlow<WyuPaletteScheme> = _paletteScheme.asStateFlow()

    /** 启动时自动检查 GitHub Releases 新版本；默认开启，可在设置里关闭。 */
    private val _autoUpdateCheck = MutableStateFlow(true)
    val autoUpdateCheck: StateFlow<Boolean> = _autoUpdateCheck.asStateFlow()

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
        _hdrEffects.value = loaded.getBoolean(KeyHdrEffects, false)
        // main used the name Liquid; the option is now called Clear/通透玻璃.
        _cardTheme.value = when (loaded.getString(KeyCardTheme, null)) {
            "Liquid", "Clear" -> WyuCardTheme.Clear
            "SoftGlass" -> WyuCardTheme.SoftGlass
            else -> WyuCardTheme.Default
        }
        _monetSeed.value = loaded.getInt(KeyMonetSeed, 0).takeIf { it != 0 }
        _paletteScheme.value = WyuPaletteScheme.fromStored(loaded.getString(KeyPaletteScheme, null))
        _autoUpdateCheck.value = loaded.getBoolean(KeyAutoUpdateCheck, true)
        val saved = WyuWallpaper.entries
            .firstOrNull { it.name == loaded.getString(KeyWallpaper, null) }
        // 默认外观是中性纯色；旧的青岚/晚霞/极光已归入预设，无图自定义回默认。
        _wallpaper.value = when {
            saved == WyuWallpaper.Custom && !_hasCustomWallpaper.value -> WyuWallpaper.Default
            saved != null -> saved
            else -> WyuWallpaper.Default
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

    /** HDR 输出开关；同步落盘，重建 Activity 后 onCreate 才能立刻读到正确值。 */
    fun setHdrEffects(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        if (_hdrEffects.value == enabled) return
        _hdrEffects.value = enabled
        prefs?.edit()?.putBoolean(KeyHdrEffects, enabled)?.commit()
    }

    /** 切换卡片主题；只影响卡片表面，不重建 Activity、不改变其它玻璃控件。 */
    fun setCardTheme(context: Context, theme: WyuCardTheme) {
        ensureLoaded(context)
        if (_cardTheme.value == theme) return
        _cardTheme.value = theme
        prefs?.edit()?.putString(KeyCardTheme, theme.name)?.apply()
    }

    /** 取色方案；独立于卡片表面主题，切换主题后仍然保留。 */
    fun setPaletteScheme(context: Context, scheme: WyuPaletteScheme) {
        ensureLoaded(context)
        if (_paletteScheme.value == scheme) return
        _paletteScheme.value = scheme
        prefs?.edit()?.putString(KeyPaletteScheme, scheme.name)?.apply()
    }

    /** 自动检查更新开关；关闭后启动时不再请求 GitHub Releases，手动检查不受影响。 */
    fun setAutoUpdateCheck(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        if (_autoUpdateCheck.value == enabled) return
        _autoUpdateCheck.value = enabled
        prefs?.edit()?.putBoolean(KeyAutoUpdateCheck, enabled)?.apply()
    }

    /** 上次自动检查更新的时间（毫秒时间戳），用于限制自动检查的频率。 */
    internal fun autoUpdateCheckedAt(context: Context): Long {
        ensureLoaded(context)
        return prefs?.getLong(KeyAutoUpdateCheckedAt, 0L) ?: 0L
    }

    internal fun setAutoUpdateCheckedAt(context: Context, at: Long) {
        ensureLoaded(context)
        prefs?.edit()?.putLong(KeyAutoUpdateCheckedAt, at)?.apply()
    }

    /** 用户在新版本提示里点「稍后」时记下的版本；同一版本不再自动弹窗。 */
    internal fun autoUpdateDismissedVersion(context: Context): String {
        ensureLoaded(context)
        return prefs?.getString(KeyAutoUpdateDismissedVersion, null).orEmpty()
    }

    internal fun setAutoUpdateDismissedVersion(context: Context, version: String?) {
        ensureLoaded(context)
        prefs?.edit()?.apply {
            if (version.isNullOrBlank()) remove(KeyAutoUpdateDismissedVersion)
            else putString(KeyAutoUpdateDismissedVersion, version)
        }?.apply()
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
                    prefs?.edit()?.putString(KeyWallpaper, WyuWallpaper.Default.name)?.apply()
                    _wallpaper.value = WyuWallpaper.Default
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

/**
 * 一镜到底打开时首页壁纸层的 CPU 渲染。
 *
 * 与 [WyuWindowBackdrop] 画的是同一套参数（预设渐变，或自定义照片 + 压暗），但直接
 * 用软件 Canvas 画进位图，不再对整屏 GraphicsLayer 做 GPU→CPU readback。那次
 * readback 会把 RenderThread 压住十几毫秒，正好压在转场首帧上，是打开时掉帧的最大
 * 单项（实测首帧 SyncQueued→SyncStart 排队 13ms）。壁纸层在 morph 里只做缩放合成，
 * 不会放大回原尺寸，半分辨率足够。
 */
internal fun renderWyuWallpaperBitmap(
    wallpaper: WyuWallpaper,
    dark: Boolean,
    surface: Color,
    custom: ImageBitmap?,
    dim: Float,
    widthPx: Int,
    heightPx: Int,
): Bitmap? {
    if (widthPx <= 0 || heightPx <= 0) return null
    val w = (widthPx / 2).coerceAtLeast(1)
    val h = (heightPx / 2).coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    if (wallpaper == WyuWallpaper.Custom && custom != null && custom.width > 0 && custom.height > 0) {
        val scale = max(w / custom.width.toFloat(), h / custom.height.toFloat())
        val dw = custom.width * scale
        val dh = custom.height * scale
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(
            custom.asAndroidBitmap(),
            Rect(0, 0, custom.width, custom.height),
            RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f),
            paint,
        )
        if (dim > 0f) {
            canvas.drawColor(Color.Black.copy(alpha = dim.coerceAtMost(0.92f)).toArgb())
        }
        return bitmap
    }
    val stops = wallpaper.backgroundStops(dark, surface) ?: return null
    val shader = LinearGradient(
        0f, 0f, 0f, h.toFloat(),
        IntArray(stops.size) { stops[it].second.toArgb() },
        FloatArray(stops.size) { stops[it].first },
        Shader.TileMode.CLAMP,
    )
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply { this.shader = shader }
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    return bitmap
}

val LocalWyuWallpaper = staticCompositionLocalOf { WyuWallpaper.Default }
val LocalWyuCustomWallpaper = staticCompositionLocalOf<ImageBitmap?> { null }
val LocalWyuDarkTheme = staticCompositionLocalOf { false }
