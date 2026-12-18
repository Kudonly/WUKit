package com.wyutools.app.ui

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first

/**
 * Stage-3 live shared element handle.
 *
 * [layer] is a persistent RenderNode owned by the Activity-level surface pool,
 * not a release-time screenshot. The real card composable records its current
 * display list into it every draw; both the home copy and the one-take overlay
 * replay that same live layer. [revision] lets the overlay redraw when the
 * source has recorded a newer frame.
 */
/**
 * The original foot-fill textures, captured once by the same algorithm as
 * before: corner-filled card pixels (cornerFilledFor) and their bottom row
 * (footRow). They are only a color source for stretching below/behind the live
 * RenderNode — never the card surface drawn at the landing.
 */
class MorphFillTexture(
    val artwork: ImageBitmap,
    val footStrip: ImageBitmap?,
)

class MorphLiveSurface(val layer: GraphicsLayer) {
    var revision by mutableIntStateOf(0)
        private set

    /** Filled lazily on tap; the overlay observes it so the original bottom
     *  row/fill-column texture appears as soon as capture completes. */
    var fillTexture by mutableStateOf<MorphFillTexture?>(null)
        private set

    fun markRecorded() {
        revision++
    }

    fun updateFillTexture(texture: MorphFillTexture) {
        fillTexture = texture
    }
}

/**
 * A small fixed set of persistent GraphicsLayers shared by the home cards that
 * can be in flight. Keeping the layers at Activity scope means the source card
 * may leave composition without releasing the pixels the morph still needs;
 * a returning home card records its real current content into the same
 * surface, so the landing is live rather than the old release-time sample.
 */
class MorphLiveSurfacePool(layers: List<GraphicsLayer>) {
    private val surfaces = layers.map(::MorphLiveSurface)
    private val inUse = mutableMapOf<MorphLiveSurface, String>()
    private val activeByRoute = mutableStateMapOf<String, MorphLiveSurface>()

    /** New opening gets a fresh surface, even if an older returning copy of the
     *  same route is still retiring in parallel. */
    fun acquireNew(route: String): MorphLiveSurface? {
        val free = surfaces.firstOrNull { it !in inUse } ?: return null
        inUse[free] = route
        activeByRoute[route] = free
        return free
    }

    /** The home card renders into whichever live surface is currently active
     *  for its route; callers read this from draw scope so acquiring a surface
     *  invalidates the source and starts its live recording immediately. */
    fun surfaceFor(route: String): MorphLiveSurface? = activeByRoute[route]

    /** Releases only this exact ownership. A newer opening of the same route
     *  may already have replaced [activeByRoute], and must not be detached by
     *  the old session's cleanup. */
    fun release(route: String, surface: MorphLiveSurface) {
        if (inUse[surface] == route) inUse.remove(surface)
        if (activeByRoute[route] === surface) activeByRoute.remove(route)
    }
}

/** Provided around every route so ToolCard/MoreToolCell and their returning
 *  copies bind to the same persistent live surface pool. */
val LocalWyuMorphSurfacePool = androidx.compose.runtime.staticCompositionLocalOf<MorphLiveSurfacePool?> { null }

/**
 * Anchor geometry for a live shared element, in window coordinates. There is
 * deliberately no card bitmap here anymore: the surface carries the real
 * card's RenderNode. [fillColors] only seeds the solid/gradient foot that
 * extends the growing window beyond the live card's own aspect rectangle.
 */
data class SharedCardSnapshot(
    val bounds: android.graphics.Rect,
    val radiusPx: Float,
    val surface: MorphLiveSurface,
    /** Only a fallback if the original texture capture failed; the normal
     *  path uses surface.fillTexture's corner-filled artwork and bottom row. */
    val fillColors: List<Color> = emptyList(),
)

/** Home split into the two layers the one-take zoom moves apart. */
data class SharedHomeLayers(
    val wallpaper: Bitmap,
    val content: Bitmap,
)

/** Route of the page currently composed inside the navigation host. */
internal val LocalWyuMorphRoute = androidx.compose.runtime.compositionLocalOf<String?> { null }

/**
 * True while this route is one of the two live scenes in an ordinary navigation
 * transition (push/pop/predictive slide). Content glass must then sample the
 * page-local wallpaper layer moving with it, not the screen-fixed window layer.
 */
internal val LocalWyuPageSliding = androidx.compose.runtime.staticCompositionLocalOf { false }


internal object WyuMorphPageState {
    /** False while the open morph runs; tool data refreshes wait until it lands. */
    var morphSettled by mutableStateOf(true)

    /** 0 = page content slightly smaller and lower, 1 = settled. Both morph
     *  directions drive it; read it only inside layer/draw scopes. */
    var contentProgress by mutableFloatStateOf(1f)

    const val ContentShrink = 0.04f
    val ContentLift = 16.dp

    /** While true the page scaffold skips its own wallpaper. A morph capture
     *  sets it for exactly one frame so the NavHost records the page content on
     *  a transparent background; the window backdrop keeps painting the very
     *  same wallpaper underneath, so nothing changes on screen. Read in the
     *  draw phase only, so toggling it never recomposes. */
    var suppressPageBackground by mutableStateOf(false)

    /** The mask the page wore in the frame a snapshot of it was recorded.
     *  The snapshot comes out of the NavHost, i.e. already shrunk and moved by
     *  that mask; whoever draws it later compensates for it instead of scaling
     *  a second time. `null` for a capture taken with no mask on. */
    var pageMaskAtCapture: PageMask? by mutableStateOf(null)

    /** True from the start of a return until 50ms after it lands. A card tap
     *  waits on it so its snapshot is never taken from the pulled-back home,
     *  which would otherwise open the next morph from a shrunk, shifted card. */
    var returnSettling by mutableStateOf(false)

    /** True while *any* morph is on screen — opening, cancelling or returning.
     *  Maintained by MainActivity, so user input outranks all three phases. */
    var morphActive by mutableStateOf(false)

    /** True from the tap that starts the home-layer capture until the overlay
     *  exists (or the capture is cancelled). The page scaffold must keep the
     *  stable root wallpaper as glass source during that one captured frame:
     *  its own backgroundBackdrop is deliberately suppressed while recording. */
    var homeCapturePending by mutableStateOf(false)

    /** True while the live home surface is being changed underneath a morph:
     *  either the home pager switches tabs, or an ordinary transition (设置 /
     *  常用·更多卡片选择器) starts and immediately takes the screen. The morph
     *  paints home from a still capture, so anything changing beneath it would
     *  play invisibly. Opening-return and return overlays watch this signal,
     *  fade their whole layer out, and hand navigation back to the live page
     *  instead of staying on top of the new transition. */
    var homePagerMoving by mutableStateOf(false)

    /** A pure opening morph answers only to BACK. Every other press is
     *  deliberately ignored by [interruptMorph]: the destination page is still
     *  settling, and bumping the generation / snapping [contentProgress] would
     *  make it jump for a frame. Hit-testing is separate: CardMorphOverlay
     *  passes presses inside the container through once the window is the live
     *  page, so those taps must stay neutral here. Once BACK starts the
     *  interrupt, this flips false and the very next press may open another
     *  card. */
    var openingOnly by mutableStateOf(false)

    /** Generation of the gesture that currently owns the screen. A press does
     *  not cancel a running animation: it only advances this generation. The
     *  old morph keeps playing its own Animatable in parallel, while the new
     *  one starts immediately on a fresh one. */
    var inputEpoch by mutableIntStateOf(0)
        private set

    /** The active window's own progress. State, not a plain field: the page's
     *  mask ([pageMask]) is computed from it inside a graphics layer, and that
     *  layer must be able to redraw without a recomposition for every frame. */
    var morphWindowProgress by mutableFloatStateOf(0f)

    /** The tile the active window grew out of, in window coordinates, plus the
     *  two radii the mask needs. `null` means the page simply fills the screen.
     *
     *  The page keeps its own geometry for the whole morph; this is what lets it
     *  work out where its own visible square sits without knowing anything
     *  about the overlay. Written on the first frame of an opening, cleared once
     *  it lands. */
    var morphStartRect: Rect? by mutableStateOf(null)
    var morphStartRadius = 0f
    var morphScreenRadius = 0f
    var morphStyle = WyuMorphStyle.Tile

    /** The route the active window opens onto. Every page shares the same
     *  page shell, so the mask has to know which one it belongs to — the rest
     *  of the stack (home included) must keep drawing at 1:1 underneath. */
    var morphRoute: String? by mutableStateOf(null)

    /** Non-consuming DOWN hook. The press wins instantly: it ends every wait,
     *  puts the page content back at rest and starts a new generation. It never
     *  touches any Animatable, so no animation is stopped or waited out. */
    fun interruptMorph() {
        // flyingRoute is set synchronously at the very start of open/close,
        // so it covers the frame before morphActive has been published.
        if (!morphActive && flyingRoute == null) return
        // During the opening animation only BACK may interrupt. A stray touch
        // here must not bump the generation or reset contentProgress, or the
        // page would visibly jump out of its settle for one frame.
        if (openingOnly) return
        inputEpoch++
        // This is the fix for the "element drops and shrinks" bug: a morph
        // that is being left behind must not keep driving the page's scale and
        // translation, and the next morph must inherit a fully settled page.
        contentProgress = 1f
        returnSettling = false
    }

    /** Only the newest generation may write [contentProgress]. Old morphs
     *  still animate their windows in parallel, but leave the page alone. */
    fun ownsContent(epoch: Int): Boolean = inputEpoch == epoch

    /** 页面遮罩（[pageMask]）的所有权令牌。
     *
     *  刻意与输入代数 [inputEpoch] 分开：任何一次 DOWN 都会推进代数（包括
     *  退出动画进行中的那一下触摸），但遮罩只属于「当前那一个窗口」。用代数
     *  当门禁时，退出中的旧窗口会在被摸一下之后**停止写进度、又不再清理**，
     *  遮罩就冻结在旧值上——正在离场的页面戴着它，与并行收拢的旧窗口叠成
     *  两层，露出的缝里直接透出一级页面。
     *
     *  窗口创建时 [claimWindow] 领走令牌（上一个持有者从此只能看不能写）；
     *  销毁时 [dropWindow] 归还并清空；一次打断在 [invalidateWindows] 里立刻
     *  放掉遮罩，直到新窗口在自己的 SideEffect 里把矩形与进度一起重新发布。 */
    private var windowToken = 0

    fun claimWindow(): Int {
        windowToken++
        return windowToken
    }

    fun ownsWindow(token: Int): Boolean = windowToken == token

    /** 仍持有令牌的窗口离场：遮罩随它一起消失。 */
    fun dropWindow(token: Int) {
        if (windowToken != token) return
        windowToken++
        clearWindow()
    }

    /** 没有任何窗口在飞的那一刻调用（打断/接管）：立刻放掉遮罩，栈里正在
     *  离场的页面不再戴着上一任窗口留下的遮罩。 */
    fun invalidateWindows() {
        windowToken++
        clearWindow()
    }

    private fun clearWindow() {
        morphStartRect = null
        morphRoute = null
        morphWindowProgress = 0f
    }

    /** One or more routes whose own live card copy must stay hidden because a
     *  returning window is landing on that slot. With several parallel sessions
     *  the newest reservation is reported for compatibility with existing draw
     *  sites; each session owns its reservation by id in [flyingSessions].
     *  Read it in draw scopes only (a `graphicsLayer` block). */
    val flyingRoute: String?
        get() = flyingSessions.values.lastOrNull()

    /** Session-owned reservations instead of one global String. A retiring
     *  session releasing its route can never reveal the source card of a newer
     *  session that is still using the same slot. */
    private val flyingSessions = mutableStateMapOf<Long, String>()

    fun holdFlying(owner: Long, route: String) {
        flyingSessions[owner] = route
    }

    fun releaseFlying(owner: Long) {
        flyingSessions.remove(owner)
    }

    fun replaceFlying(owners: List<Pair<Long, String>>) {
        val next = owners.toMap()
        val stale = flyingSessions.keys.filter { it !in next.keys }
        stale.forEach(flyingSessions::remove)
        next.forEach { (owner, route) -> flyingSessions[owner] = route }
    }

    fun clearFlying() {
        flyingSessions.clear()
    }

    /** Returns once no open morph is running, so refreshes never land mid-animation. */
    suspend fun awaitSettled() {
        if (!morphSettled) snapshotFlow { morphSettled }.first { it }
    }
}
