package com.wyutools.app.ui

import android.graphics.Shader
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.glass.GlasmioMenuAnchorState
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.createAnimatedBlurComposeRenderEffect
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationPhase
import io.github.neoruaa.glasmio.scaffold.navigation.GlasmioNavHeaderMotion
import kotlinx.coroutines.currentCoroutineContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 顶栏玻璃按钮的共享 header 层，对应 Glasmio demo 的 GlasmioNavigationScaffold：
 *
 * 按钮不再画在页面里（会跟着 AnimatedContent 一起平移，旧页按钮还会被新页盖住、
 * 反向抵消又破坏玻璃采样坐标），而是由根层这个独立 overlay 渲染：固定在自己的
 * 目标位置，只播自己的出现/切换/退出动画。页面里的 WyuActionBar 只留同尺寸的
 * 空占位，保证标题和布局完全不变。
 */

internal val LocalWyuHeaderPortal = staticCompositionLocalOf<WyuHeaderPortal?> { null }

/** 是否由根层 overlay 渲染顶栏按钮；一镜到底（morph）期间为 false，回到页内渲染。 */
internal val LocalWyuHeaderOverlayActive = staticCompositionLocalOf<State<Boolean>> {
    mutableStateOf(false)
}

/** 由 WyuActionBar 在页内向下提供：让 actions 里的每个玻璃按钮把自己的参数登记到 overlay。 */
internal val LocalWyuHeaderActionRegistrar = staticCompositionLocalOf<WyuHeaderActionRegistrar?> { null }

internal class WyuHeaderPortal {
    private val slots = HashMap<String, WyuHeaderPageSlot>()
    fun slot(route: String): WyuHeaderPageSlot = slots.getOrPut(route) { WyuHeaderPageSlot(route) }
}

/** 一个页面的顶栏动作槽位（leading / trailing / floating），页面组合时写入，overlay 读取。 */
internal class WyuHeaderPageSlot(val route: String) {
    var leading: WyuHeaderActionContent? by mutableStateOf(null)
    val trailing: SnapshotStateList<WyuHeaderActionEntry> = mutableStateListOf()
    var floating: WyuHeaderActionContent? by mutableStateOf(null)

    /** 悬浮按钮随滚动收起上移的比例（0 展开 → 1 收进折叠行），由页面在 draw 阶段读取。 */
    var floatingFraction: () -> Float = { 0f }

    /** 页面自己的 chrome 玻璃采样源与外观档位，overlay 静止时直接沿用。 */
    var chromeBackdrop: Backdrop? by mutableStateOf(null)
    var glassAppearance: GlassAppearance? by mutableStateOf(null)

    private var owner: Any? = null

    fun claim(owner: Any) {
        this.owner = owner
    }

    fun clear(owner: Any) {
        if (this.owner !== owner) return
        leading = null
        trailing.clear()
        floating = null
        floatingFraction = { 0f }
    }

    fun attach(token: Any, spec: WyuHeaderActionSpec, onClick: () -> Unit, iconSize: Dp) {
        var entry = trailing.firstOrNull { it.token === token }
        if (entry == null) {
            entry = WyuHeaderActionEntry(token)
            trailing.add(entry)
        }
        entry.onClick = onClick
        entry.iconSize = iconSize
        if (entry.spec != spec) entry.spec = spec
    }

    fun detach(token: Any) {
        trailing.removeAll { it.token === token }
    }
}

internal class WyuHeaderActionRegistrar(private val slot: WyuHeaderPageSlot) {
    fun attach(token: Any, spec: WyuHeaderActionSpec, onClick: () -> Unit, iconSize: Dp) =
        slot.attach(token, spec, onClick, iconSize)

    fun detach(token: Any) = slot.detach(token)
}

/** overlay 里渲染的一个动作：key 决定跨页面连续性，visualKey 变化时旧层淡出新层弹入。 */
internal class WyuHeaderActionContent(
    val key: String,
    val visualKey: String,
    val content: @Composable () -> Unit,
)

internal data class WyuHeaderActionSpec(
    val key: String,
    val visualKey: String,
    val icon: WyuGlyph,
    val contentDescription: String,
    val enabled: Boolean,
    val menuAnchor: GlasmioMenuAnchorState?,
)

internal class WyuHeaderActionEntry(val token: Any) {
    var spec by mutableStateOf<WyuHeaderActionSpec?>(null)
    var onClick: () -> Unit = {}
    var iconSize: Dp = 24.dp
}

private data class WyuActionKey(val key: String, val visual: String)

// ---------------------------------------------------------------------------
// Glasmio demo 的 HeaderTrack / HeaderPulse / HeaderSprings（库内为 internal，这里
// 原样搬过来，参数保持逐字一致，动画手感才和 demo 相同）。
// ---------------------------------------------------------------------------

private data class WyuHeaderSpring(val duration: Float, val bounce: Float) {
    val omega = (2.0 * PI / duration).toFloat()
    val damping = if (bounce >= 0f) 1f - bounce else 1f / (1f + bounce)
}

private object WyuHeaderSprings {
    val geometry = WyuHeaderSpring(.416f, .25f)
    val interactive = WyuHeaderSpring(.2f, 0f)
    val up = WyuHeaderSpring(.292f, .5f)
    val downHeight = WyuHeaderSpring(.416f, .416f)
    val downWidth = WyuHeaderSpring(.416f, .5f)
    val kick = WyuHeaderSpring(.25f, 0f)
    val returning = WyuHeaderSpring(.5f, .166f)

    /**
     * 整组消失（目标页这一侧没有按钮，presence 归零）专用：比 geometry 慢得多。
     * 组透明度与图层透明度相乘（alpha = presence × visibility），两者都走同一个
     * 0.416s 的 geometry 时实际可见淡出只有 ~0.12s，看起来像“瞬间消失”；
     * 放慢到 1.0s 后，两者乘积的可见淡出约 0.35s，和页面 pop 的 0.3s 退场相当。
     * 页面之间按钮切换（组不消失，只换图标）仍用 geometry，保持 demo 的利落感。
     */
    val exit = WyuHeaderSpring(1f, .2f)
}

private class WyuHeaderTrack(
    initial: Float,
    private val positionTolerance: Float = .001f,
    private val velocityTolerance: Float = .015f,
) {
    var value by mutableFloatStateOf(initial)
        private set
    var velocity = 0f
        private set
    var target = initial
    var spring = WyuHeaderSprings.geometry
    var delay = 0f
    val settled get() = abs(value - target) < positionTolerance && abs(velocity) < velocityTolerance && delay <= 0f

    fun snap(value: Float, velocity: Float = 0f) {
        this.value = value
        this.velocity = velocity
        target = value
        delay = 0f
    }

    fun advance(seconds: Float, reduceMotion: Boolean = false) {
        val dt = (seconds - delay.coerceAtLeast(0f)).coerceAtLeast(0f)
        delay = (delay - seconds).coerceAtLeast(0f)
        if (dt == 0f) return
        val w = spring.omega
        val z = if (reduceMotion) 1f else spring.damping
        val x = value - target
        val v = velocity
        val decay = exp(-z * w * dt)
        if (z < 1f) {
            val wd = w * sqrt(1f - z * z)
            val c = cos(wd * dt)
            val s = sin(wd * dt)
            value = target + decay * (x * c + (v + z * w * x) / wd * s)
            velocity = decay * (v * c - (z * w * v + w * w * x) / wd * s)
        } else {
            val b = v + w * x
            value = target + decay * (x + b * dt)
            velocity = decay * (v - w * b * dt)
        }
        if (settled) {
            value = target
            velocity = 0f
        }
    }
}

private class WyuHeaderPulse {
    private val x = arrayOf(WyuHeaderTrack(0f), WyuHeaderTrack(1f))
    private val y = arrayOf(WyuHeaderTrack(0f), WyuHeaderTrack(1f))
    private var rising = 0

    fun trigger() {
        val up = rising
        val down = 1 - up
        for (channels in listOf(x, y)) {
            channels[up].target = 1f
            channels[up].spring = WyuHeaderSprings.up
            channels[up].delay = 0f
            channels[down].target = 0f
        }
        x[down].spring = WyuHeaderSprings.downWidth
        x[down].delay = .142f
        y[down].spring = WyuHeaderSprings.downHeight
        y[down].delay = .113f
        rising = down
    }

    fun snap() {
        (x + y).forEach { it.snap(it.target) }
    }

    fun advance(dt: Float, reduced: Boolean) {
        (x + y).forEach { it.advance(dt, reduced) }
    }

    fun scale(size: Float, pointLimit: Float, horizontal: Boolean): Float {
        val r = min(sqrt(1.2f), sqrt(1f + pointLimit / size.coerceAtLeast(1f)))
        val channels = if (horizontal) x else y
        fun l(p: Float) = 1f / r + (r - 1f / r) * p
        return l(channels[0].value) * l(channels[1].value)
    }

    val settled get() = (x + y).all { it.settled }
}

// ---------------------------------------------------------------------------
// 组状态与图层
// ---------------------------------------------------------------------------

private class WyuHeaderLayer(var content: WyuHeaderActionContent, visible: Float) {
    val visibility = WyuHeaderTrack(visible)
    val x = WyuHeaderTrack(0f, positionTolerance = .1f, velocityTolerance = 1f)
    var positioned = false
}

private class WyuHeaderGroupState {
    var motionRevision by mutableIntStateOf(0)
    var structureRevision by mutableIntStateOf(0)
    val width = WyuHeaderTrack(0f, positionTolerance = .1f, velocityTolerance = 1f)
    val presence = WyuHeaderTrack(0f)
    val pulse = WyuHeaderPulse()
    val kick = WyuHeaderTrack(0f, positionTolerance = .1f, velocityTolerance = 1f)
    var kickRequested = false
    var returnIn = 0f
    val layers = linkedMapOf<WyuActionKey, WyuHeaderLayer>()
    val known = mutableSetOf<WyuActionKey>()
    var initialized = false
    var signature: List<WyuActionKey>? = null
    var lastTick = 0L
    var durationScale = 1f

    fun tick(now: Long, reduced: Boolean): Boolean {
        val dt = (if (lastTick == 0L) 0f else (now - lastTick) / 1e9f / durationScale.coerceAtLeast(.01f))
            .coerceIn(0f, 1f)
        lastTick = now
        if (durationScale == 0f) {
            (listOf(width, presence, kick) + layers.values.flatMap { listOf(it.visibility, it.x) })
                .forEach { it.snap(it.target) }
            pulse.snap()
            returnIn = 0f
            return layers.entries.removeAll { it.value.visibility.target == 0f && it.value.visibility.settled }
        }
        width.advance(dt, reduced)
        presence.advance(dt, reduced)
        pulse.advance(dt, reduced)
        kick.advance(dt, reduced)
        if (returnIn > 0f) {
            returnIn -= dt
            if (returnIn <= 0f) {
                kick.target = 0f
                kick.spring = WyuHeaderSprings.returning
                kick.delay = 0f
            }
        }
        layers.values.forEach {
            it.visibility.advance(dt, reduced)
            it.x.advance(dt, reduced)
        }
        return layers.entries.removeAll { it.value.visibility.target == 0f && it.value.visibility.settled }
    }

    val settled get() = width.settled && presence.settled && pulse.settled && kick.settled &&
        returnIn <= 0f && layers.values.all { it.visibility.settled && it.x.settled }
}

/**
 * 根层顶栏动作 overlay。由导航帧驱动：源页/目标页的动作在同一个固定位置交叉过渡，
 * 不随页面平移；静止时直接沿用页面的 chrome 玻璃采样源，滑动中采样整屏合成后的
 * 根 backdrop（与 demo 的 navigationBackdrop 同一做法），避免玻璃采到页面外的空区域。
 */
@Composable
internal fun WyuHeaderActionOverlay(
    motion: GlasmioNavHeaderMotion,
    portal: WyuHeaderPortal,
    active: State<Boolean>,
    rootBackdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
) {
    if (!active.value) return
    val rawFrame = motion.frame
    val frameSource = remember { mutableStateOf(rawFrame, referentialEqualityPolicy()) }
    frameSource.value = rawFrame
    val frame by remember {
        derivedStateOf(structuralEqualityPolicy()) {
            frameSource.value.value.copy(playTimeNanos = 0L, gestureVelocity = 0f)
        }
    }
    val fromRoute = frame.fromEntryKey as? String ?: return
    val toRoute = frame.toEntryKey as? String ?: return
    val phase = frame.phase
    val tracking = phase == GlasmioNavigationPhase.Tracking
    val progress = when (phase) {
        GlasmioNavigationPhase.Tracking -> frame.gestureProgress.coerceIn(0f, 1f)
        GlasmioNavigationPhase.Canceling -> 0f
        else -> 1f
    }
    val sameRoute = fromRoute == toRoute
    val fromSlot = portal.slot(fromRoute)
    val toSlot = if (sameRoute) fromSlot else portal.slot(toRoute)
    val sliding = LocalWyuNavMotion.current?.slide?.value?.sliding == true
    val underSlot = if (tracking) fromSlot else toSlot
    val pageBackdrop = underSlot.chromeBackdrop ?: fromSlot.chromeBackdrop ?: toSlot.chromeBackdrop
    val backdrop: Backdrop = if (sliding) rootBackdrop else (pageBackdrop ?: LocalGlassBackdrop.current)
    val appearance = underSlot.glassAppearance
        ?: fromSlot.glassAppearance
        ?: toSlot.glassAppearance
        ?: LocalGlassAppearance.current

    val leadingFrom = listOfNotNull(fromSlot.leading)
    val leadingTo = if (sameRoute) leadingFrom else listOfNotNull(toSlot.leading)
    val trailingFrom = trailingOf(fromSlot)
    val trailingTo = if (sameRoute) trailingFrom else trailingOf(toSlot)
    val floatingFrom = listOfNotNull(fromSlot.floating)
    val floatingTo = if (sameRoute) floatingFrom else listOfNotNull(toSlot.floating)
    val floatingSlot = if (fromSlot.floating != null) fromSlot else toSlot
    val statusTop = rememberWyuStatusBarTopInset()

    CompositionLocalProvider(
        LocalGlassBackdrop provides backdrop,
        LocalBlurBackdrop provides backdrop,
        LocalWyuCardGlassBackdrop provides null,
        LocalGlassAppearance provides appearance,
    ) {
        Box(modifier.fillMaxSize()) {
            WyuHeaderActionGroup(
                from = leadingFrom,
                to = leadingTo,
                same = sameRoute,
                progress = progress,
                tracking = tracking,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 16.dp, top = statusTop + 4.dp),
            )
            WyuHeaderActionGroup(
                from = trailingFrom,
                to = trailingTo,
                same = sameRoute,
                progress = progress,
                tracking = tracking,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 10.dp, top = statusTop + 4.dp),
            )
            WyuHeaderActionGroup(
                from = floatingFrom,
                to = floatingTo,
                same = sameRoute,
                progress = progress,
                tracking = tracking,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 10.dp, top = statusTop + 55.dp),
                floatingFraction = { floatingSlot.floatingFraction() },
            )
        }
    }
}

@Composable
private fun trailingOf(slot: WyuHeaderPageSlot): List<WyuHeaderActionContent> =
    slot.trailing.mapNotNull { entry ->
        val spec = entry.spec ?: return@mapNotNull null
        WyuHeaderActionContent(
            key = spec.key,
            visualKey = spec.visualKey,
            content = {
                WyuTopBarGlassButton(
                    icon = spec.icon,
                    contentDescription = spec.contentDescription,
                    onClick = { entry.onClick() },
                    enabled = spec.enabled,
                    menuAnchor = spec.menuAnchor,
                    iconSize = entry.iconSize,
                )
            },
        )
    }

@Composable
private fun WyuHeaderActionGroup(
    from: List<WyuHeaderActionContent>,
    to: List<WyuHeaderActionContent>,
    same: Boolean,
    progress: Float,
    tracking: Boolean,
    modifier: Modifier = Modifier,
    floatingFraction: (() -> Float)? = null,
) {
    val state = remember { WyuHeaderGroupState() }
    val fromKeys = from.map { WyuActionKey(it.key, it.visualKey) }
    val toKeys = if (same) fromKeys else to.map { WyuActionKey(it.key, it.visualKey) }
    val signature = if (progress == 0f && !tracking) fromKeys else toKeys
    if (state.signature != signature) {
        if (state.signature != null) {
            state.pulse.trigger()
            state.kickRequested = true
        }
        state.signature = signature
    }
    (from + to).forEach { content ->
        val identity = WyuActionKey(content.key, content.visualKey)
        val desiredVisibility = (if (identity in fromKeys) 1f - progress else 0f) +
            (if (identity in toKeys) progress else 0f)
        val existing = state.layers[identity]
        if (existing != null) {
            existing.content = content
        } else if (desiredVisibility > 0f || identity !in state.known) {
            state.known.add(identity)
            state.layers[identity] = WyuHeaderLayer(
                content = content,
                visible = if (!state.initialized && identity in fromKeys) 1f else 0f,
            )
        }
    }
    state.known.retainAll((fromKeys + toKeys + state.layers.keys).toSet())
    val presenceTarget =
        (if (from.isNotEmpty()) 1f else 0f) * (1f - progress) +
        (if (to.isNotEmpty()) 1f else 0f) * progress
    // 只有整组要消失（目标页该位置没有按钮）才放慢；页面间按钮切换保持 geometry。
    val leaving = !tracking && presenceTarget <= 0f
    state.layers.forEach { (identity, layer) ->
        val start = if (identity in fromKeys) 1f else 0f
        val end = if (identity in toKeys) 1f else 0f
        val target = start + (end - start) * progress
        layer.visibility.target = target
        layer.visibility.spring = when {
            tracking -> WyuHeaderSprings.interactive
            leaving -> WyuHeaderSprings.exit
            else -> WyuHeaderSprings.geometry
        }
    }
    state.presence.target = presenceTarget
    state.presence.spring = when {
        tracking -> WyuHeaderSprings.interactive
        presenceTarget <= 0f -> WyuHeaderSprings.exit
        else -> WyuHeaderSprings.geometry
    }

    LaunchedEffect(state, signature, progress, tracking) {
        val scale = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
        state.durationScale = scale
        val reduced = scale == 0f
        do {
            withFrameNanos { now ->
                val removed = state.tick(now, reduced)
                state.motionRevision++
                if (removed) state.structureRevision++
            }
        } while (!state.settled)
        state.lastTick = 0L
    }
    state.structureRevision

    val layerEntries = state.layers.toList()
    val density = LocalDensity.current
    val actionPx = with(density) { 48.dp.toPx() }
    val gapPx = with(density) { 2.dp.toPx() }
    val pointLimit = with(density) { 16.dp.toPx() }
    val heightPx = with(density) { 48.dp.toPx() }
    Layout(
        modifier = modifier.graphicsLayer {
            state.motionRevision
            val presence = state.presence.value.coerceIn(0f, 1f)
            val sx = state.pulse.scale(state.width.value.coerceAtLeast(1f), pointLimit, true)
            val sy = state.pulse.scale(heightPx, pointLimit, false)
            val appearScale = 1.2f - 0.2f * presence
            val xScale = sx * appearScale
            val yScale = sy * appearScale
            scaleX = xScale
            scaleY = yScale
            translationX = state.kick.value
            if (floatingFraction != null) {
                translationY = -floatingFraction().coerceIn(0f, 1f) * 51.dp.toPx()
            }
            alpha = presence
            outsets = LayerOutsets(64.dp, 64.dp, 64.dp, 64.dp)
        },
        content = {
            layerEntries.forEach { (identity, layer) ->
                key(identity) {
                    WyuHeaderActionLayer(layer)
                }
            }
        },
    ) { measurables, constraints ->
        state.motionRevision
        val placeables = measurables.map { it.measure(Constraints()) }
        fun endpoint(keys: List<WyuActionKey>): Pair<Float, Map<WyuActionKey, Float>> {
            var x = 0f
            val positions = linkedMapOf<WyuActionKey, Float>()
            keys.forEachIndexed { index, identity ->
                positions[identity] = x
                x += actionPx
                if (index < keys.lastIndex) x += gapPx
            }
            return x to positions
        }
        val (oldWidth, oldX) = endpoint(fromKeys)
        val (newWidth, newX) = if (same) oldWidth to oldX else endpoint(toKeys)
        if (state.kickRequested) {
            val offsets = oldX.keys.intersect(newX.keys).map { newX.getValue(it) - oldX.getValue(it) }
            state.kick.target = if (offsets.isEmpty()) 0f else offsets.average().toFloat() / 6f
            state.kick.spring = WyuHeaderSprings.kick
            state.kick.delay = .05f
            state.returnIn = .15f
            state.kickRequested = false
        }
        val width = when {
            from.isEmpty() && to.isEmpty() -> state.width.target
            from.isEmpty() -> newWidth
            to.isEmpty() -> oldWidth
            else -> oldWidth + (newWidth - oldWidth) * progress
        }
        state.width.target = width
        state.width.spring = if (tracking) WyuHeaderSprings.interactive else WyuHeaderSprings.geometry
        layerEntries.forEach { (identity, layer) ->
            val start = oldX[identity] ?: newX[identity] ?: layer.x.target
            val end = newX[identity] ?: oldX[identity] ?: layer.x.target
            layer.x.target = start + (end - start) * progress
            if (!layer.positioned) {
                layer.x.snap(layer.x.target)
                layer.positioned = true
            }
        }
        if (!state.initialized) {
            state.width.snap(width)
            val targetPresence = state.presence.target
            state.presence.snap(if (from.isEmpty()) 0f else 1f)
            state.presence.target = targetPresence
            state.initialized = true
        }
        layout(state.width.value.roundToInt().coerceIn(0, constraints.maxWidth), 48.dp.roundToPx()) {
            state.motionRevision
            placeables.forEachIndexed { index, placeable ->
                placeable.placeRelative(layerEntries[index].second.x.value.roundToInt(), 0)
            }
        }
    }
}

@Composable
private fun WyuHeaderActionLayer(layer: WyuHeaderLayer) {
    val density = LocalDensity.current
    val foreground = rememberGraphicsLayer()
    val recorded = remember { booleanArrayOf(false) }
    val blurPadPx = with(density) { 32.dp.roundToPx() }
    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                val p = layer.visibility.value.coerceIn(0f, 1f)
                val s = 0.2f + 0.8f * p
                scaleX = s
                scaleY = s
            }
            .drawWithContent {
                val p = layer.visibility.value
                val alpha = p.coerceIn(0f, 1f)
                val blur = 10.dp.toPx() * (1f - p).coerceIn(0f, 1f)
                val pad = if (blur > .01f) blurPadPx else 0
                val targetSize = IntSize(
                    size.width.roundToInt().coerceAtLeast(1) + pad * 2,
                    size.height.roundToInt().coerceAtLeast(1) + pad * 2,
                )
                if (!recorded[0] || layer.visibility.target > 0f || foreground.size != targetSize) {
                    // 记录到带 32dp 留白的独立图层：模糊只在按钮周围的小范围内展开，
                    // 不会按整屏尺寸分配；留白足够让模糊自然散开。
                    foreground.clip = pad > 0
                    foreground.record(size = targetSize) {
                        if (pad > 0) {
                            drawContext.transform.translate(pad.toFloat(), pad.toFloat())
                            try {
                                this@drawWithContent.drawContent()
                            } finally {
                                drawContext.transform.translate(-pad.toFloat(), -pad.toFloat())
                            }
                        } else {
                            this@drawWithContent.drawContent()
                        }
                    }
                    recorded[0] = true
                }
                foreground.alpha = alpha
                foreground.renderEffect = if (blur > .01f) {
                    createAnimatedBlurComposeRenderEffect(blur, Shader.TileMode.DECAL)
                } else {
                    null
                }
                if (pad > 0) {
                    drawContext.transform.translate(-pad.toFloat(), -pad.toFloat())
                    try {
                        drawLayer(foreground)
                    } finally {
                        drawContext.transform.translate(pad.toFloat(), pad.toFloat())
                    }
                } else {
                    drawLayer(foreground)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        layer.content.content()
    }
}
