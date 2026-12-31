package com.wyutools.app

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.zIndex
import com.wyutools.app.ui.CardMorphOverlay
import com.wyutools.app.ui.activePageMask
import com.wyutools.app.ui.CardReturnOverlay
import com.wyutools.app.ui.LocalWyuMorphRoute
import com.wyutools.app.ui.LocalWyuHeaderOverlayActive
import com.wyutools.app.ui.LocalWyuHeaderPortal
import com.wyutools.app.ui.LocalWyuNavMotion
import com.wyutools.app.ui.WyuHeaderActionOverlay
import com.wyutools.app.ui.WyuHeaderPortal
import com.wyutools.app.ui.WyuNavMotion
import com.wyutools.app.ui.rememberWyuStatusBarTopInset
import com.wyutools.app.ui.WyuNavSlideState
import androidx.compose.runtime.State
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.conditionalLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import com.wyutools.app.ui.LocalWyuPageBackdropRelay
import com.wyutools.app.ui.WyuPageBackdropRelay
import com.wyutools.app.ui.LocalWyuMorphSurfacePool
import com.wyutools.app.ui.MorphLiveSurfacePool
import com.wyutools.app.ui.LocalWyuPageFrozen
import com.wyutools.app.ui.LocalWyuPageSliding
import com.wyutools.app.ui.LocalWyuPageContentCoordinates
import com.wyutools.app.ui.WyuPageContentCoordinates
import com.wyutools.app.ui.MorphBackdropTrack
import com.wyutools.app.ui.MorphSession
import com.wyutools.app.ui.WyuPerfFlags
import com.wyutools.app.ui.PageMask
import com.wyutools.app.ui.SharedCardSnapshot
import com.wyutools.app.ui.SharedHomeLayers
import com.wyutools.app.ui.WyuMorphPageState
import com.wyutools.app.ui.clearMorphOpened
import com.wyutools.app.ui.isMorphOpened
import com.wyutools.app.ui.markMorphOpened
import com.wyutools.app.ui.WyuWallpaper
import com.wyutools.app.ui.UpdateResultDialog
import com.wyutools.app.ui.appVersionName
import com.wyutools.app.update.UpdateChecker
import com.wyutools.app.update.UpdateResult
import com.wyutools.app.ui.WyuMorphStyle
import com.wyutools.app.ui.WyuTool
import com.wyutools.app.ui.WyuAppearance
import com.wyutools.app.ui.LocalWyuWallpaper
import com.wyutools.app.ui.LocalWyuCustomWallpaper
import com.wyutools.app.ui.WyuColorScheme
import com.wyutools.app.ui.wyuCustomWallpaperDim
import com.wyutools.app.ui.renderWyuWallpaperBitmap
import com.wyutools.app.ui.WyuWindowBackdrop
import io.github.neoruaa.glasmio.glass.render.configureGlassDynamicRange
import io.github.neoruaa.glasmio.scaffold.navigation.iosPopTransitionSpec
import io.github.neoruaa.glasmio.scaffold.navigation.iosPredictivePopTransitionSpec
import io.github.neoruaa.glasmio.scaffold.navigation.iosTransitionSpec
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.navigation3.runtime.NavEntry
import com.wyutools.app.ui.AuthLoginScreen
import com.wyutools.app.ui.CampusAccountsScreen
import com.wyutools.app.ui.CampusScreen
import com.wyutools.app.ui.ElecScreen
import com.wyutools.app.ui.EvalScreen
import com.wyutools.app.ui.ExamScreen
import com.wyutools.app.ui.GpaScreen
import com.wyutools.app.ui.GradesScreen
import com.wyutools.app.ui.GymScreen
import com.wyutools.app.ui.HomeScreen
import com.wyutools.app.ui.JxglWebScreen
import com.wyutools.app.ui.LearningScreen
import com.wyutools.app.ui.LocalWyuDarkTheme
import com.wyutools.app.ui.LxtScreen
import com.wyutools.app.ui.PhysicalScreen
import com.wyutools.app.ui.PlanScreen
import com.wyutools.app.ui.ROUTE_CAMPUS
import com.wyutools.app.ui.ROUTE_CAMPUS_ACCOUNTS
import com.wyutools.app.ui.ROUTE_EVAL
import com.wyutools.app.ui.ROUTE_SETTINGS
import com.wyutools.app.ui.ROUTE_SETTINGS_EXPERIMENTAL
import com.wyutools.app.ui.ROUTE_SETTINGS_PERSONALIZATION
import com.wyutools.app.ui.ROUTE_SCHEDULE
import com.wyutools.app.ui.ROUTE_LXT
import com.wyutools.app.ui.ROUTE_GYM
import com.wyutools.app.ui.ROUTE_ELEC
import com.wyutools.app.ui.featureRouteOrNull
import com.wyutools.app.ui.EXTRA_START_ROUTE
import com.wyutools.app.ui.ROUTE_EXAM
import com.wyutools.app.ui.ROUTE_GPA
import com.wyutools.app.ui.ROUTE_GRADES
import com.wyutools.app.ui.ROUTE_PHYSICAL
import com.wyutools.app.ui.ROUTE_PLAN
import com.wyutools.app.ui.ROUTE_LEARNING
import com.wyutools.app.ui.ROUTE_TODAY
import com.wyutools.app.ui.ScheduleScreen
import com.wyutools.app.ui.SettingsScreen
import com.wyutools.app.ui.PersonalizationScreen
import com.wyutools.app.ui.ExperimentalScreen
import com.wyutools.app.ui.TodayScreen
import com.wyutools.app.ui.WyuCardTheme
import com.wyutools.app.ui.WyuDefaultMotionSpeed
import com.wyutools.app.ui.WyuMotion
import com.wyutools.app.ui.WyuNavEnterMillis
import io.github.neoruaa.glasmio.core.DefaultGlassDiffusion
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.core.swipeBackExcluded
import io.github.neoruaa.glasmio.scaffold.navigation.GlasmioNavDisplay
import io.github.neoruaa.glasmio.scaffold.navigation.GlasmioNavHeaderMotion
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationOperation
import io.github.neoruaa.glasmio.scaffold.GlasmioNavigationPhase

private const val MotionSpeedSettingKey = "wyu_motion_speed"
private const val PerfAction = "com.wyutools.app.PERF"

private const val MorphOpenZ = 100f
private const val MorphReturnZ = 10f

class MainActivity : ComponentActivity() {
    private val motionSpeedObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = applyMotionSpeed()
        override fun onChange(selfChange: Boolean, uri: Uri?) = applyMotionSpeed()
    }

    // 性能排查开关：adb shell am broadcast -a com.wyutools.app.PERF --ei mask N -p com.wyutools.app
    private val perfReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            WyuPerfFlags.set(intent?.getIntExtra("mask", 0) ?: 0)
            recreate()
        }
    }

    private fun registerPerfReceiver() {
        val filter = IntentFilter(PerfAction)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(perfReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(perfReceiver, filter)
        }
    }

    private fun observeMotionSpeed() {
        applyMotionSpeed()
        runCatching {
            contentResolver.registerContentObserver(
                Settings.Global.getUriFor(MotionSpeedSettingKey),
                false,
                motionSpeedObserver,
            )
        }
    }

    private fun applyMotionSpeed() {
        val value = runCatching {
            Settings.Global.getFloat(
                contentResolver,
                MotionSpeedSettingKey,
                WyuDefaultMotionSpeed,
            )
        }.getOrDefault(WyuDefaultMotionSpeed)
        WyuMotion.speed = if (value in 0.1f..8f) value else WyuDefaultMotionSpeed
    }

    override fun onDestroy() {
        runCatching { contentResolver.unregisterContentObserver(motionSpeedObserver) }
        runCatching { unregisterReceiver(perfReceiver) }
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 与 Glasmio demo 一致：先按偏好配置窗口 HDR 输出，再进入 Compose 画面。
        WyuAppearance.ensureLoaded(this)
        configureGlassDynamicRange(window, WyuAppearance.hdrEffects.value)
        enableEdgeToEdge()
        observeMotionSpeed()
        registerPerfReceiver()
        val initialRoute = featureRouteOrNull(intent.getStringExtra(EXTRA_START_ROUTE)) ?: "home"
        setContent {
            WyuTheme {
                Box(Modifier.fillMaxSize()) {
                    val dark = LocalWyuDarkTheme.current
                    LaunchedEffect(dark) {
                        // Android 15+ draws its own 90% white contrast scrim behind
                        // the 3-button nav bar for auto styles. An explicit light
                        // style registers transparent protections instead and turns
                        // the system contrast off; icons are themed manually.
                        enableEdgeToEdge(
                            statusBarStyle = SystemBarStyle.auto(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT,
                            ) { dark },
                            navigationBarStyle = SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT,
                            ),
                        )
                        WindowCompat.getInsetsController(window, window.decorView).apply {
                            isAppearanceLightStatusBars = !dark
                            isAppearanceLightNavigationBars = !dark
                        }
                    }
                    WyuApp(
                        initialRoute = initialRoute,
                        onExit = { finish() },
                    )
                }
            }
        }
    }
}


@Composable
fun WyuApp(
    initialRoute: String = "home",
    onExit: () -> Unit = {},
) {
    val context = LocalContext.current
    val app = context.applicationContext as WyuApplication
    val activity = context.findActivity()
    val backStack = remember { mutableStateListOf(initialRoute) }
    val motion = remember { GlasmioNavHeaderMotion(initialRoute) }
    val currentRoute = backStack.lastOrNull() ?: initialRoute
    val authVm = app.authViewModel
    val densityValue = LocalDensity.current.density
    val layoutDirection = LocalLayoutDirection.current
    val subpageOpens = remember { HashMap<String, Long>() }

    // 启动后自动检查更新：设置里关闭开关即不请求；24 小时内只自动检查一次，
    // 同一版本点过「稍后」后不再自动弹窗（逻辑都在 UpdateChecker.autoCheck）。
    val updateUriHandler = LocalUriHandler.current
    val updateVersionName = remember(context) { appVersionName(context) }
    var autoUpdateRelease by remember { mutableStateOf<com.wyutools.app.update.ReleaseInfo?>(null) }
    LaunchedEffect(Unit) {
        // 等首帧和启动动画过去再查，避免和冷启动抢主线程与网络。
        delay(2500)
        autoUpdateRelease = UpdateChecker.autoCheck(context, updateVersionName)?.release
    }
    autoUpdateRelease?.let { release ->
        UpdateResultDialog(
            result = UpdateResult.Available(release),
            versionName = updateVersionName,
            onDismiss = {
                WyuAppearance.setAutoUpdateDismissedVersion(context, release.version)
                autoUpdateRelease = null
            },
            onRetry = {},
            onOpenRelease = { url ->
                WyuAppearance.setAutoUpdateDismissedVersion(context, release.version)
                autoUpdateRelease = null
                runCatching { updateUriHandler.openUri(url) }
            },
        )
    }

    fun navPush(route: String) {
        if (backStack.lastOrNull() != route) backStack.add(route)
    }
    fun navPushFromHome(route: String) {
        while (backStack.size > 1 && backStack.lastOrNull() != "home") {
            clearMorphOpened(backStack.removeLast())
        }
        if (backStack.lastOrNull() != route) backStack.add(route)
    }
    fun navPop(): Boolean {
        if (backStack.size > 1) {
            clearMorphOpened(backStack.removeLast())
            return true
        }
        return false
    }
    fun navPopTo(route: String, inclusive: Boolean) {
        while (backStack.size > 1 && backStack.lastOrNull() != route) {
            clearMorphOpened(backStack.removeLast())
        }
        if (inclusive && backStack.lastOrNull() == route && backStack.size > 1) {
            clearMorphOpened(backStack.removeLast())
        }
    }
    fun navResetToHome() {
        while (backStack.size > 1 && backStack.lastOrNull() != "home") {
            clearMorphOpened(backStack.removeLast())
        }
    }
    fun goBackTo(route: String) {
        while (backStack.size > 1 && backStack.lastOrNull() != route) {
            clearMorphOpened(backStack.removeLast())
        }
    }
    fun openSubpage(route: String, prepare: () -> Unit = {}) {
        if (backStack.lastOrNull() == route) return
        val now = android.os.SystemClock.elapsedRealtime()
        val last = subpageOpens[route]
        if (last != null && now - last < WyuNavEnterMillis.toLong()) return
        subpageOpens[route] = now
        // Whatever the destination reads has to change only when the push really
        // happens, otherwise a dropped tap would leave the open page showing the
        // second tap's term.
        prepare()
        // Ordinary push: this route (even a tool route) is not morph-entered, so
        // it keeps edge-swipe back and uses the iOS left/right transition.
        markMorphOpened(route, false)
        backStack.add(route)
    }

    val morphRoutes = remember {
        WyuTool.entries.map { it.route }.toSet()
    }

    val cardSnapshots = remember { mutableMapOf<String, SharedCardSnapshot>() }
    // Which pipeline each open window belongs to, remembered per route so the
    // return uses exactly the same one. Cards and tiles are separate on purpose:
    // retuning the tile morph must leave the 常用卡片 alone.
    val morphStyles = remember { mutableMapOf<String, WyuMorphStyle>() }
    // Home split into the two layers the morph moves apart: the wallpaper and
    // the content on top of it. Captured once per open and reused by the return.
    val homeLayers = remember { mutableMapOf<String, SharedHomeLayers>() }
    var cardMorph by remember { mutableStateOf<CardMorph?>(null) }
    var returnMorph by remember { mutableStateOf<CardReturn?>(null) }
    // Windows left behind by a rapid switch while the parallel slot was already
    // taken. Each keeps its own Animatable and plays its close to the end; none
    // of them owns navigation, input or the shared backdrop clocks.
    val retiringLayers = remember { mutableStateListOf<CardReturn>() }
    val returnRunning = remember { mutableStateOf(false) }
    val openPending = remember { mutableStateOf(false) }
    val openCancel = remember { mutableStateOf(false) }
    val returnReopen = remember { mutableStateOf(false) }
    // The page capture that starts a return. A press cancels it so the new
    // morph's own capture is the only one writing the shared capture flags.
    var closeCaptureJob by remember { mutableStateOf<Job?>(null) }
    // The snapshot taken when BACK interrupts an opening. It is cancelled as
    // soon as a new card is tapped, so it can never pop the stack afterwards.
    var cancelCaptureJob by remember { mutableStateOf<Job?>(null) }
    // The in-flight open capture. A second tap supersedes it instead of being
    // dropped while these few frames are being recorded.
    var openJob by remember { mutableStateOf<Job?>(null) }
    // Surface acquired by a tap whose home capture has not committed yet.
    // Cancellation/supersession must return it to the pool explicitly.
    var pendingOpenSurface by remember {
        mutableStateOf<Pair<String, SharedCardSnapshot>?>(null)
    }
    // The page snapshot of an opening, taken while the window is still growing.
    //
    // An interrupt used to be the first moment anyone asked for the page's
    // pixels, which meant the hole had nothing to show for its first frames and
    // fell back to the card's own colour — the flash at the start of every
    // reversal. With the snapshot already in hand, the interrupt paints the page
    // from its very first frame and can still pop the stack on that same frame,
    // so rapid open/interrupt chains keep their pace.
    var pagePrimeJob by remember { mutableStateOf<Job?>(null) }
    val openGen = remember { intArrayOf(0) }
    val scope = rememberCoroutineScope()
    val morphSurfacePool = rememberWyuMorphSurfacePool()

    // ---------------------------------------------------------------------
    // Per-session motion ownership (stage 2).
    //
    // A new visual session gets a fresh id and its own pair of backdrop
    // Animatable clocks. It seeds those clocks from the values currently on
    // screen, then never touches the old session again. The old window keeps
    // its own clocks while it finishes/reverses in parallel; callbacks are
    // checked by session id, never by a single mutable slot alone.
    // ---------------------------------------------------------------------
    val morphSessionSeq = remember { longArrayOf(0L) }
    val latestMorphBackdrop = remember { arrayOfNulls<MorphBackdropTrack>(1) }
    // 普通页面转场（设置/二级页面）开始时，旧的一镜到底窗口进入 yield 淡出。
    // 用代数防止上一次 yield 的定时复位把后来新一次的 yield 信号提前清掉。
    val liveNavigationYieldGen = remember { intArrayOf(0) }
    fun newMorphSession(): MorphSession {
        // A newly opened/returning morph owns the live surface again; an older
        // ordinary-navigation yield must not cancel its opening at birth.
        liveNavigationYieldGen[0]++
        WyuMorphPageState.homePagerMoving = false
        val previous = latestMorphBackdrop[0]
        val id = ++morphSessionSeq[0]
        val track = MorphBackdropTrack(
            initialTravel = previous?.travel?.value ?: 0f,
            initialWallpaper = previous?.wallpaper?.value ?: 0f,
            // A new window replaces the visible surface mid-motion. Continue
            // the background's real velocity across that ownership handoff,
            // not only its position, so rapid retargets stay continuous.
            initialTravelVelocity = previous?.travel?.velocityVector?.value ?: 0f,
            initialWallpaperVelocity = previous?.wallpaper?.velocityVector?.value ?: 0f,
            homeOwnerId = id,
        )
        track.launch(scope)
        latestMorphBackdrop[0] = track
        return MorphSession(id, track)
    }
    fun retireMorphSession(session: MorphSession) {
        // The private driver may still be finishing its own tail after the
        // visible overlay has gone (a normal opening leaves the backdrop
        // settling behind the live page). Dispose only that session and only
        // after its own target has arrived; a newer session is independent.
        if (session.backdrop.isDisposed()) return
        scope.launch {
            session.backdrop.awaitIdle()
            session.backdrop.dispose()
        }
    }
    fun settleMorphState() {
        // A retiring window is a parallel visual layer only: it must not claim
        // the source slot or the settled state of the new morph.
        val liveReturn = returnMorph?.takeUnless { it.retiring }
        WyuMorphPageState.morphSettled = cardMorph == null
        // The source slot stays empty for exactly as long as one of its copies
        // is in flight, and is handed back the frame the return lands — the
        // window covers the slot at that instant, so the swap has nothing to
        // show. The background is the live home itself (other cards, shadow,
        // wallpaper), never a captured bitmap that would need erasing.
        WyuMorphPageState.replaceFlying(
            listOfNotNull(
                cardMorph?.let { it.session.id to it.route },
                liveReturn?.let { it.session.id to it.route },
            ),
        )
        // Only the live (non-retiring) return owns NavHost pop transitions.
        // Once it has yielded to an ordinary navigation or a new morph it must
        // not suppress that new page's original push/pop animation.
        returnRunning.value = liveReturn != null
    }
    // The global press hook must outrank opening, cancelling AND returning,
    // not just the exit. Keeping this in sync makes interruptMorph() a no-op
    // when the screen is idle.
    LaunchedEffect(cardMorph, returnMorph, openPending.value, openCancel.value) {
        WyuMorphPageState.morphActive =
            cardMorph != null || returnMorph != null || openPending.value
        // Only a pure opening ignores stray presses. A parallel (retiring)
        // close is irrelevant here — it owns no navigation and no input.
        // As soon as BACK starts the interrupt, the screen must be ready for
        // the very next operation.
        WyuMorphPageState.openingOnly =
            cardMorph != null && !openCancel.value
        // An opening window covers the screen with the captured home layers, so
        // the live home page underneath is invisible until BACK interrupts and
        // the reverse starts showing the real home around the window.
        WyuMorphPageState.homeCoveredByCapture = cardMorph != null && !openCancel.value
    }
    // Exit snapshots are recorded from the NavHost layer while the live page
    // hides its title, so no title pixels have to be painted out afterwards.
    val pageLayer = rememberGraphicsLayer()
    var pageCaptureRequested by remember { mutableStateOf(false) }
    val pageCaptureDone = remember { booleanArrayOf(false) }
    // Which route the requested snapshot is allowed to contain. A capture is
    // raised right after `navigate()`, and the frame the hook answers can still
    // be the one *before* the NavHost swapped its content — recording that
    // frame bakes the previous destination (home) into the "page" snapshot,
    // which then shows up as the level above flashing inside the window. The
    // hook skips such frames and waits for the requested destination instead.
    var pageCaptureRoute by remember { mutableStateOf<String?>(null) }
    // The wallpaper used to be recorded from the window backdrop and read back
    // from the GPU like the page layer. That second full-screen readback landed
    // on the very first transition frame and stalled the RenderThread for
    // ~13ms, which is what made every opening drop frames. It is rendered on
    // the CPU instead (same parameters WyuWindowBackdrop paints with), so only
    // the page layer still goes through the GPU.
    val wallpaperLayer = rememberGraphicsLayer()
    var wallpaperCaptureRequested by remember { mutableStateOf(false) }
    val wallpaperCaptureDone = remember { booleanArrayOf(false) }
    val wallpaperKind = LocalWyuWallpaper.current
    val wallpaperDark = LocalWyuDarkTheme.current
    val wallpaperSurface = WyuColorScheme.current.surface
    val wallpaperCustom = if (wallpaperKind == WyuWallpaper.Custom) {
        LocalWyuCustomWallpaper.current
    } else {
        null
    }
    val wallpaperBrightnessLight by WyuAppearance.customBrightnessLight.collectAsState()
    val wallpaperBrightnessDark by WyuAppearance.customBrightnessDark.collectAsState()
    val wallpaperDim = wyuCustomWallpaperDim(
        if (wallpaperDark) wallpaperBrightnessDark else wallpaperBrightnessLight,
    )
    val windowSize = with(LocalDensity.current) {
        LocalConfiguration.current.let {
            IntSize(it.screenWidthDp.dp.roundToPx(), it.screenHeightDp.dp.roundToPx())
        }
    }
    // Pages first composed during the cold start appear without a slide, so
    // the page-card corners must not play for them. Pages composed underneath
    // a card morph are covered by the overlay and must start square too.
    val coldStart = remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { }
        coldStart.value = false
    }
    val pageStartsSharp = coldStart.value || cardMorph != null || returnMorph != null

    /**
     * [startImmediately] skips the leading frame wait. Used by an interrupt,
     * where the page is about to be popped and every frame counts: the request
     * is raised while the frame is still open, so the draw hook answers on the
     * next one instead of the one after.
     *
     * [expectedRoute] only accepts a frame in which the NavHost is already
     * drawing that destination. Without it a request raised immediately after
     * `navigate()` can be answered a frame early, recording home instead of the
     * page being opened.
     */
    suspend fun recordNavHostPage(
        startImmediately: Boolean = false,
        expectedRoute: String? = null,
    ): PageShot? {
        if (!startImmediately) withFrameNanos { }
        WyuMorphPageState.pageMaskAtCapture = null
        pageCaptureRoute = expectedRoute
        pageCaptureRequested = true
        var frames = 0
        // The draw hook normally answers on the next frame. If the page is not
        // repainting at all, waiting the old 100 frames (~1.6s) left a
        // full-screen touch blocker and a disabled BackHandler on screen, which
        // is what made "open the same tool, then return" feel stuck. Give up
        // quickly and let the caller fall back to a plain pop instead.
        while (!pageCaptureDone[0] && frames < 24) {
            withFrameNanos { }
            frames++
        }
        pageCaptureRequested = false
        pageCaptureRoute = null
        val recorded = pageCaptureDone[0]
        pageCaptureDone[0] = false
        return if (recorded) {
            val bitmap = runCatching { pageLayer.toImageBitmap().asAndroidBitmap() }.getOrNull()
            // The mask is read from the very frame the hook recorded, so the
            // pixels and the transform they were baked with can never come from
            // two different frames.
            if (bitmap != null) PageShot(bitmap, WyuMorphPageState.pageMaskAtCapture) else null
        } else {
            null
        }
    }

    /**
     * Reverses an opening window from the frame it is on — what BACK has always
     * done here, now shared with the page's own 返回 button.
     *
     * The window hands hit-testing over to the live page at 85% of its spring,
     * so a 返回 tap in that tail really reaches the page. It used to be dropped
     * there: [closeTool] bailed out whenever [cardMorph] was on screen, so the
     * button read as dead for the rest of every open. Tapping 返回 on a page
     * that has not finished opening means "abort", which is exactly BACK's
     * reverse: no window is restarted, nothing is waited out.
     */
    fun interruptOpening() {
        val current = cardMorph
        if (current == null) {
            val liveReturn = returnMorph?.takeUnless { it.retiring }
            if (liveReturn != null) {
                // The window is already on its way home and the user tapped the
                // card again, so it is reversing. A second 返回 must not be
                // swallowed for the length of that reversal: the very same
                // window turns around once more from the frame it is on.
                if (returnReopen.value) {
                    returnReopen.value = false
                    WyuMorphPageState.returnSettling = true
                }
            } else if (openPending.value) {
                // No window exists yet: the home layers are still being
                // recorded. Drop the pending open at once instead of leaving
                // the button dead until the capture finishes.
                openGen[0]++
                openJob?.cancel()
                openJob = null
                openPending.value = false
                WyuMorphPageState.homeCapturePending = false
                pendingOpenSurface?.let { (route, snapshot) ->
                    morphSurfacePool.release(route, snapshot.surface)
                }
                pendingOpenSurface = null
                WyuMorphPageState.clearFlying()
                WyuMorphPageState.openingOnly = false
                WyuMorphPageState.morphSettled = true
                settleMorphState()
            }
            return
        }
        if (openCancel.value) return
        openCancel.value = true
        // 反向期间 home 回到 NavHost 里 live 可见，窗口自己还在画卡片副本：
        // 和正常返回一样把源槽留空，否则 live 卡片与窗口内卡片叠成双卡。
        // 落地时 onHandedOff 释放，中断/被接管时 settleMorphState 兜底清掉。
        WyuMorphPageState.holdFlying(current.session.id, current.route)
        returnRunning.value = true
        // The interrupt is now the only thing that has happened, and every
        // later press must be able to open another card.
        WyuMorphPageState.openingOnly = false
        cancelCaptureJob = scope.launch {
            // Capture the destination before it leaves the host: the reverse
            // window is painted from these pixels afterwards.
            if (cardMorph !== current) return@launch
            // The opening primed a snapshot already, so the reverse has pixels
            // from its very first frame and never shows the card's own colour
            // inside the hole. That primed frame, though, was recorded while
            // the page was still shrunk to a sliver: `drawPageInMask` has to
            // scale it back up by `mask.scale / baked.scale`, and a bitmap
            // recorded at a fraction of its size comes back blurred — the whole
            // reverse looked soft.
            //
            // So record one more, this time with the mask the window is wearing
            // *now*: the compensation collapses to ~1 and the window carries the
            // page's own sharp pixels. It costs a single frame, and the primed
            // snapshot covers that frame, so nothing flashes.
            //
            // The priming job shares the capture flags; stop it before asking
            // for this frame.
            pagePrimeJob?.cancel()
            pagePrimeJob = null
            val sharp = recordNavHostPage(
                startImmediately = true,
                expectedRoute = current.route,
            )
            if (cardMorph !== current) return@launch
            // Null means the page never answered the draw hook; keep whatever
            // the opening primed rather than dropping the only pixels we have.
            //
            // Pixels and mask always move as one pair: the mask is what the
            // window needs to know to undo the shrink baked into them. Replacing
            // one without the other is what put a small, off-centre page inside
            // a large window with the level above showing around it.
            if (sharp != null) {
                cardMorph = cardMorph?.copy(page = sharp.bitmap, pageMask = sharp.mask)
            } else if (current.page == null) {
                // Nothing was primed and this frame could not be recorded: fall
                // back to a plain capture so the reverse is not left without
                // page pixels at all.
                val late = recordNavHostPage(expectedRoute = current.route)
                if (cardMorph !== current) return@launch
                if (late != null) {
                    cardMorph = cardMorph?.copy(page = late.bitmap, pageMask = late.mask)
                }
            }
            // Home becomes the live destination while the reverse is still
            // playing, so its cards are real, hit-testable composables from
            // this point on. The overlay paints the whole screen from
            // snapshots, so the swap is invisible.
            //
            // This must stay as early as possible: the whole point of the
            // interrupt is that another card can be opened on the next press.
            // Only the one frame the sharp capture needs sits here, and it is
            // answered while the page is still drawing.
            if (backStack.lastOrNull() == current.route) {
                navPop()
            }
        }
    }

    /**
     * Captures home as the two layers an iOS-style zoom needs, in one frame: the
     * window backdrop records the wallpaper, while the NavHost records the page
     * with its own wallpaper switched off, so the content comes out on a
     * transparent background. The backdrop keeps painting that same wallpaper
     * underneath the suppressed page, so the frame looks unchanged on screen.
     *
     * 源卡片在捕获时保持可见（不再用 flyingRoute 隐藏，也不再用单独的 ghost
     * 图层）；捕获完成后 [cutOutMorphSource] 只从 content 位图擦掉源卡区域。
     */
    suspend fun recordHomeLayers(cutout: SharedCardSnapshot? = null): SharedHomeLayers? {
        withFrameNanos { }
        // 不再在录制时隐藏 live 源卡片，也不再用 Activity 级 ghost 位图遮盖。
        // 页面层会把源卡片一起录进去；录制结束后只在 content 位图里把该矩形
        // 擦成透明（wallpaper 层保留），返回/反转时仍得到原来的无卡背景。
        WyuMorphPageState.suppressPageBackground = true
        var content: Bitmap? = null
        try {
            // 冷启动后的首次打开可能错过第一次捕获请求（布局/帧还没就绪）：
            // 重试几次，而不是直接把整次一镜到底降级成普通推入转场。
            var attempt = 0
            while (content == null && attempt < 3) {
                attempt++
                if (attempt > 1) {
                    // 让绘制钩子看到一次新的请求（先复位再置起，触发重新绘制）。
                    pageCaptureRequested = false
                    withFrameNanos { }
                }
                pageCaptureRequested = true
                pageCaptureDone[0] = false
                var frames = 0
                val limit = if (attempt == 1) 24 else 12
                while (!pageCaptureDone[0] && frames < limit) {
                    withFrameNanos { }
                    frames++
                }
                if (pageCaptureDone[0]) {
                    content = runCatching {
                        val raw = pageLayer.toImageBitmap().asAndroidBitmap()
                        val cut = if (cutout != null) cutOutMorphSource(raw, cutout) else raw
                        // Freeze before handing it to the overlay. A mutable bitmap
                        // cannot be cached as a GPU texture, so every drawImage of
                        // the morph backdrop re-uploads 10MB — that is what kept the
                        // opening's frames at ~20ms of GPU time.
                        cut?.copy(Bitmap.Config.ARGB_8888, false)
                    }.getOrNull()
                }
            }
        } finally {
            // A second tap may cancel this capture mid-frame. Leaving the
            // request flags set would freeze the next capture or strip the
            // wallpaper off the live home page for good.
            WyuMorphPageState.suppressPageBackground = false
            pageCaptureRequested = false
            pageCaptureDone[0] = false
        }
        // The wallpaper layer is painted on the CPU (see renderWyuWallpaperBitmap)
        // instead of being read back from the GPU, so it costs no RenderThread
        // time on the first transition frame.
        var custom = wallpaperCustom
        if (wallpaperKind == WyuWallpaper.Custom && custom == null) {
            // 冷启动时自定义照片在后台解码；还没加载完就点开工具不能丢掉一镜到底。
            runCatching { WyuAppearance.loadCustomWallpaper(context) }
            custom = WyuAppearance.customWallpaper.value
        }
        val widthPx = windowSize.width.takeIf { it > 0 }
            ?: context.resources.displayMetrics.widthPixels
        val heightPx = windowSize.height.takeIf { it > 0 }
            ?: context.resources.displayMetrics.heightPixels
        var wallpaper = runCatching {
            renderWyuWallpaperBitmap(
                wallpaper = wallpaperKind,
                dark = wallpaperDark,
                surface = wallpaperSurface,
                custom = custom,
                dim = wallpaperDim,
                widthPx = widthPx,
                heightPx = heightPx,
            )?.copy(Bitmap.Config.ARGB_8888, false)
        }.getOrNull()
        if (wallpaper == null && widthPx > 0 && heightPx > 0) {
            // 壁纸层不可用时退回纯色底，保证首次打开仍能播一镜到底。
            wallpaper = runCatching {
                val w = (widthPx / 2).coerceAtLeast(1)
                val h = (heightPx / 2).coerceAtLeast(1)
                val fallback = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                Canvas(fallback).drawColor(wallpaperSurface.toArgb())
                fallback
            }.getOrNull()
        }
        if (content == null || wallpaper == null) {
            Log.w("WyuMorph", "home capture incomplete, content=" + (content != null) +
                " wallpaper=" + (wallpaper != null))
            return null
        }
        return SharedHomeLayers(wallpaper = wallpaper, content = content)
    }

    val goBack: () -> Unit = {
        if (!navPop()) onExit()
    }
    val closeTool: (String) -> Unit = close@{ toolRoute ->
        // A parallel (retiring) close owns no navigation; it must not swallow
        // an immediate back on the page the user just switched to.
        val busyReturn = returnMorph?.takeUnless { it.retiring }
        // The window lets presses through to the live page before its spring
        // ends, so 返回 can be tapped while the page is still opening. Abort it
        // the way BACK does instead of dropping the tap: silently returning
        // here left the button dead for the whole tail of every open.
        if (cardMorph != null || openPending.value) {
            interruptOpening()
            return@close
        }
        if (busyReturn != null) {
            // While the page snapshot is still being recorded no window exists
            // yet: there is only a full-screen touch blocker and a disabled
            // BackHandler. A second BACK is unambiguous — drop the pending
            // morph and leave at once instead of waiting for the capture. The
            // first BACK never lands here (it is what created the return), so
            // this can only ever mean "the user pressed again".
            if (busyReturn.page == null) {
                closeCaptureJob?.cancel()
                closeCaptureJob = null
                returnMorph = null
                returnRunning.value = false
                WyuMorphPageState.returnSettling = false
                settleMorphState()
                goBack()
            }
            return@close
        }
        val snapshot = cardSnapshots[toolRoute]
        if (snapshot != null &&
            isMorphOpened(toolRoute) &&
            (backStack.size >= 2 && backStack[backStack.size - 2] == "home") &&
            activity != null
        ) {
            returnReopen.value = false
            // The page keeps its own title through the whole close now: it rides
            // the page mask back into the card, so there is no flight to hand
            // it to and nothing to hide.
            returnRunning.value = true
            WyuMorphPageState.returnSettling = true
            // Same rule on the way home: home is about to compose underneath the
            // overlay with its own copy of this card, and the window shrinks past
            // the card's rect before it settles — so the slot has to stay empty
            // until the window has landed on it.
            val session = newMorphSession()
            returnMorph = CardReturn(
                session,
                toolRoute,
                snapshot,
                null,
                style = morphStyles[toolRoute] ?: WyuMorphStyle.Tile,
            )
            // The return window paints its own copy of the card through the
            // pooled live surface; the live slot underneath must stay empty or
            // the two copies stack into a visible double card.
            WyuMorphPageState.holdFlying(session.id, toolRoute)
            closeCaptureJob = scope.launch {
                val page = recordNavHostPage()
                val live = returnMorph?.takeIf { it.session.id == session.id } ?: return@launch
                if (page != null) {
                    // The overlay paints the window from this snapshot from the
                    // first animation frame on, so the real page can leave the
                    // host right away: home composes and lays out during the
                    // whole return and is interactive the instant the window
                    // lands. Its state is saved so an interrupted return can
                    // re-navigate straight back into the same page.
                    returnMorph = live.copy(page = page.bitmap, pageMask = page.mask)
                    if (backStack.lastOrNull() == toolRoute) {
                        navPopTo(toolRoute, inclusive = true)
                    }
                } else {
                    returnMorph = null
                    returnRunning.value = false
                    WyuMorphPageState.returnSettling = false
                    WyuMorphPageState.releaseFlying(session.id)
                    retireMorphSession(session)
                    if (backStack.lastOrNull() == toolRoute) {
                        navPop()
                    }
                }
            }
        } else {
            goBack()
        }
    }
    /**
     * A press outranks every morph on screen. Nothing is stopped and nothing
     * is waited out: the current window is moved to the parallel-closing slot,
     * where it keeps animating from its exact current value on its own
     * Animatable, while [cardMorph] is freed for the new window that starts in
     * the same frame. Both windows therefore fly at the same time.
     */
    fun preemptForInput(): Boolean {
        // Resets run even when there is no window left to hand over: a
        // superseded capture coroutine may have been cancelled mid-frame.
        closeCaptureJob?.cancel()
        closeCaptureJob = null
        cancelCaptureJob?.cancel()
        cancelCaptureJob = null
        // The primed page belongs to the window being superseded; the new one
        // primes its own. Left running it would write the shared capture flags
        // under the new window.
        pagePrimeJob?.cancel()
        pagePrimeJob = null
        pageCaptureRequested = false
        wallpaperCaptureRequested = false
        pageCaptureDone[0] = false
        wallpaperCaptureDone[0] = false
        WyuMorphPageState.suppressPageBackground = false
        val opening = cardMorph
        val returning = returnMorph
        if (opening == null && returning == null) {
            // 只有挂起的 home-layer 捕获、还没有视觉窗口：普通入口点击也必须
            // 立即取消它，否则之后的 cardMorph 会盖到新页面上/直接丢失响应。
            if (openPending.value) {
                openGen[0]++
                openJob?.cancel()
                openJob = null
                openPending.value = false
                WyuMorphPageState.homeCapturePending = false
                pendingOpenSurface?.let { (route, snapshot) ->
                    morphSurfacePool.release(route, snapshot.surface)
                }
                pendingOpenSurface = null
                WyuMorphPageState.openingOnly = false
                WyuMorphPageState.morphSettled = true
                settleMorphState()
                return true
            }
            return false
        }
        var retiring = returning?.copy(retiring = true)
        // No snapshot means nothing was drawn yet; the overlay's own effect
        // detaches such a parallel close immediately. Its private clocks must
        // be retired here because no overlay will remain to own them.
        if (retiring?.page == null) {
            returning?.let { retireMorphSession(it.session) }
            retiring = null
        }
        if (opening != null) {
            cardMorph = null
            openCancel.value = false
            if (opening.page != null) {
                val abandoned = CardReturn(
                    session = opening.session,
                    route = opening.route,
                    snapshot = opening.snapshot,
                    page = opening.page,
                    pageMask = opening.pageMask,
                    style = opening.style,
                    retiring = true,
                    // The open's 0 -> 1 is the close's 1 -> 0: resume from the
                    // very frame on screen instead of snapping back to full.
                    initialFraction =
                        (1f - WyuMorphPageState.morphWindowProgress).coerceIn(0f, 1f),
                )
                if (retiring == null) {
                    retiring = abandoned
                } else {
                    // The parallel slot is already taken by a window that is
                    // still on its way home. Give this one its own layer
                    // instead of dropping it: no window on screen may freeze
                    // mid-move just because a newer one was tapped.
                    retiringLayers.add(abandoned)
                    Log.d("WyuMorph", "abandoned open " + abandoned.route +
                        " frac=" + abandoned.initialFraction + " layers=" + retiringLayers.size)
                    // The leftovers are only ever a few frames of motion; keep
                    // the stack bounded so a manic tap spree cannot pile up.
                    while (retiringLayers.size > 3) {
                        val evicted = retiringLayers.removeAt(0)
                        evicted.session.backdrop.dispose()
                    }
                }
            } else {
                // The capture never produced page pixels. Removing its overlay
                // cancels the window spring; its private driver still needs a
                // deterministic disposal instead of waiting on an idle channel.
                retireMorphSession(opening.session)
            }
            // Home has to be the current destination so the new morph can
            // freeze its layers. This is a stack change, not an animation wait.
            if (backStack.lastOrNull() == opening.route) {
                navPopTo(opening.route, inclusive = true)
            }
        }
        // A new morph always starts from home. If a return's page capture was
        // cancelled before it popped, the destination would still be on top;
        // fix the stack now so the home layers are captured from the real home.
        if (backStack.lastOrNull() != "home") {
            navResetToHome()
        }
        returnReopen.value = false
        returnMorph = retiring
        // The page mask belongs to the window that is being handed over, and
        // that window is now only a parallel visual layer. Drop the mask here,
        // synchronously: until the new window publishes its own rect and
        // progress, the page that is leaving the stack must not keep wearing
        // the old window's mask — it would sit at the old window's geometry
        // while the parallel close keeps shrinking its own, and the seam
        // between the two shows the home straight through. The new overlay
        // claims the token again on its first frame.
        WyuMorphPageState.invalidateWindows()
        WyuMorphPageState.returnSettling = false
        // Synchronous, so the very next DOWN is not mistaken for a press on a
        // pure opening (which must ignore everything except BACK).
        WyuMorphPageState.openingOnly = false
        settleMorphState()
        return true
    }

    /**
     * 首页进入普通页面（设置 / 无卡片兜底）开始转场时调用。
     *
     * 旧的一镜到底退场不能继续占据顶层把新页面藏在截图下面：先把仍在飞的
     * opening/return 转成 retiring（保留各自 session 的窗口继续收尾），再发
     * homePagerMoving 信号让旧 overlay 走现有 110ms yield 淡出。新页面本身的
     * navPush/iosTransitionSpec 已能在同一帧开始，且 returnRunning 不再是 true。
     */
    fun yieldMorphForLiveNavigation() {
        if (cardMorph == null && returnMorph == null && !openPending.value) return
        val preempted = preemptForInput()
        Log.d("WyuMorph", "ordinary navigation yields one-take session, preempted=" + preempted)
        WyuMorphPageState.homePagerMoving = true
        val gen = ++liveNavigationYieldGen[0]
        scope.launch {
            delay(300)
            if (liveNavigationYieldGen[0] == gen) {
                WyuMorphPageState.homePagerMoving = false
            }
        }
    }

    fun releaseCachedMorphSurface(route: String, snapshot: SharedCardSnapshot) {
        if (cardSnapshots[route] === snapshot) {
            cardSnapshots.remove(route)
            homeLayers.remove(route)
        }
        // Always return this exact old surface. release() checks identity, so
        // it cannot detach a newer opening that already replaced the route map.
        morphSurfacePool.release(route, snapshot.surface)
    }
    fun releasePendingMorphSurface(snapshot: SharedCardSnapshot) {
        val pending = pendingOpenSurface
        if (pending != null && pending.second === snapshot) {
            pendingOpenSurface = null
            morphSurfacePool.release(pending.first, snapshot.surface)
        }
    }

    val openTool: (String, SharedCardSnapshot?, WyuMorphStyle) -> Unit =
        { toolRoute, card, style ->
        // No "cardMorph == null" / "openPending" guard any more: a tap that
        // arrives while a snapshot is being recorded supersedes that job
        // instead of being silently dropped.
        if (card != null && activity != null) {
                val gen = ++openGen[0]
                openJob?.cancel()
                openPending.value = false
                WyuMorphPageState.homeCapturePending = false
                // The UI acquired a fresh live surface for this tap. Any older
                // capture that had not committed can now release its own layer.
                pendingOpenSurface?.let { (oldRoute, oldSnapshot) ->
                    morphSurfacePool.release(oldRoute, oldSnapshot.surface)
                }
                val preempted = preemptForInput()
                pendingOpenSurface = toolRoute to card
                openPending.value = true
                WyuMorphPageState.homeCapturePending = true
                openJob = scope.launch {
                    // Only layout frames when a window was handed over,
                    // never animation frames. The retiring close keeps
                    // playing in parallel while these are captured.
                    if (preempted) {
                        withFrameNanos { }
                        withFrameNanos { }
                    }
                    if (openGen[0] != gen) return@launch
                    // 源卡片在捕获期间保持 live 可见；捕获完成后从 content
                    // 图层擦除它的矩形，壁纸层仍完整。这样无幽灵层也不会出现
                    // 空洞，返回落地回弹时背景层也不会留下重复的源卡片。
                    //
                    val layers = recordHomeLayers(cutout = card)
                    if (openGen[0] != gen) return@launch
                    openPending.value = false
                    WyuMorphPageState.homeCapturePending = false
                    if (pendingOpenSurface?.second === card) pendingOpenSurface = null
                    cardSnapshots[toolRoute] = card
                    morphStyles[toolRoute] = style
                    if (layers != null) {
                        homeLayers[toolRoute] = layers
                        openCancel.value = false
                        cardMorph = CardMorph(
                            session = newMorphSession(),
                            toolRoute,
                            card,
                            layers,
                            style = style,
                        )
                        // From here until BACK, this opening accepts no other
                        // operation. Set synchronously so the first frame is
                        // already guarded, not one LaunchedEffect later.
                        WyuMorphPageState.openingOnly = true
                        // one LaunchedEffect later. The destination is live from
                        // the very first morph frame, so its content is readable
                        // while the window is still growing instead of only
                        // appearing once the animation has finished.
                        val top = backStack.lastOrNull()
                        markMorphOpened(toolRoute, true)
                        if (top != toolRoute) {
                            if (top == "home") {
                                navPush(toolRoute)
                            } else {
                                navPushFromHome(toolRoute)
                            }
                        }
                        // Tool data must load at once. Previously this stayed
                        // false until onFinished, so the whole secondary page
                        // looked empty for the entire animation.
                        WyuMorphPageState.morphSettled = true
                        // Take the page's pixels now, while the destination is
                        // composing, so a BACK in the middle of this opening has
                        // them in hand. Nothing waits on it: the open plays
                        // exactly as before, and the interrupt simply finds the
                        // page already there instead of capturing it first.
                        //
                        // The wait before the request is what keeps home out of
                        // this snapshot: `navigate()` has already updated the
                        // back stack, but the NavHost only swaps its content on
                        // a later composition, so a request raised on the next
                        // frame can still be answered with the destination *it
                        // came from*. Those few frames are the ones this waits
                        // out — they cost nothing, the open does not wait on
                        // this job at all.
                        pagePrimeJob?.cancel()
                        pagePrimeJob = scope.launch {
                            // Priming used to run three frames into the opening,
                            // which put a third full-screen GPU readback right
                            // on top of the two home layers — all three landed
                            // inside the first transition frames and stalled the
                            // RenderThread. Wait until the window has essentially
                            // landed: the reverse still finds pixels in hand for
                            // any BACK that arrives late in the opening, and the
                            // interrupt path takes its own capture for an early
                            // one.
                            var waited = 0
                            while (WyuMorphPageState.morphWindowProgress < 0.95f && waited < 40) {
                                withFrameNanos { }
                                waited++
                            }
                            withFrameNanos { }
                            val page = recordNavHostPage(expectedRoute = toolRoute)
                            // A shot without a mask was taken on a frame the
                            // window did not own the page yet — that is the
                            // level above, not the destination. Drop it rather
                            // than paint home inside the reverse window.
                            if (page == null || page.mask == null) return@launch
                            val current = cardMorph ?: return@launch
                            if (current.snapshot === card && current.page == null) {
                                cardMorph = current.copy(page = page.bitmap, pageMask = page.mask)
                            }
                        }
                    } else {
                        // No capture, no morph: hand the slot back at once and
                        // return the unused live surface to the Activity pool.
                        morphSurfacePool.release(toolRoute, card.surface)
                        WyuMorphPageState.clearFlying()
                        WyuMorphPageState.morphSettled = true
                        markMorphOpened(toolRoute, false)
                        navPush(toolRoute)
                    }
                }
        } else {
            // Settings / common-cards picker (and any capture fallback) keep
            // their original ordinary page transition. If a one-take exit is
            // still on screen, hand the surface to this navigation immediately:
            // the old session fades out as retiring while the new page slides.
            yieldMorphForLiveNavigation()
            markMorphOpened(toolRoute, false)
            navPush(toolRoute)
        }
    }

    fun handleBack() {
        val liveReturn = returnMorph?.takeUnless { it.retiring }
        if (openPending.value || cardMorph != null || liveReturn != null) {
            interruptOpening()
            return
        }
        val top = backStack.lastOrNull()
        if (top != null && top in morphRoutes) {
            closeTool(top)
        } else if (!navPop()) {
            onExit()
        }
    }

    // 当前导航帧是不是一次真正的横向滑动（iOS 推入/返回）。只在切换时发出新值，
    // playTimeNanos 每帧变，这里不能直接读进组合。
    val navSlideState = remember(motion) {
        derivedStateOf {
            val f = motion.frame.value
            val from = f.fromEntryKey as? String
            val to = f.toEntryKey as? String
            val active = f.phase != GlasmioNavigationPhase.Idle && from != null && to != null && from != to
            WyuNavSlideState(
                sliding = active &&
                    f.operation != GlasmioNavigationOperation.Tab &&
                    !isWyuTopLevelToolSwitch(from, to) &&
                    cardMorph == null &&
                    !openPending.value &&
                    !returnRunning.value,
            )
        }
    }
    val navMotion = remember(motion, navSlideState) { WyuNavMotion(motion, navSlideState) }
    // 顶栏玻璃按钮的共享 header overlay（参考 Glasmio demo）：按钮固定在屏幕预定
    // 位置播动画，不跟页面平移；一镜到底期间回退到页内渲染，跟随页面遮罩缩放。
    val headerPortal = remember { WyuHeaderPortal() }
    val headerBackdrop = rememberLayerBackdrop()
    val headerOverlayActive = remember {
        derivedStateOf {
            !WyuMorphPageState.morphActive &&
                cardMorph == null &&
                returnMorph == null &&
                !openPending.value &&
                !returnRunning.value
        }
    }

    CompositionLocalProvider(
        LocalWyuNavMotion provides navMotion,
        LocalWyuHeaderPortal provides headerPortal,
        LocalWyuHeaderOverlayActive provides headerOverlayActive,
    ) {
    Box(
        Modifier
            .fillMaxSize()
            // User input has the highest priority: the first DOWN stops a
            // running return at its current frame.
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    WyuMorphPageState.interruptMorph()
                }
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (wallpaperCaptureRequested && !wallpaperCaptureDone[0]) {
                        wallpaperLayer.record { this@drawWithContent.drawContent() }
                        wallpaperCaptureDone[0] = true
                    }
                    drawContent()
                },
        ) {
            WyuWindowBackdrop()
        }
        WyuHeaderBackdropHost(
            backdrop = headerBackdrop,
            active = headerOverlayActive,
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (pageCaptureRequested && !pageCaptureDone[0]) {
                        val wanted = pageCaptureRoute
                        val showing = backStack.lastOrNull()
                        if (wanted == null || wanted == showing) {
                            WyuMorphPageState.pageMaskAtCapture =
                                activePageMask(size.width, size.height)
                            pageLayer.record { this@drawWithContent.drawContent() }
                            pageCaptureDone[0] = true
                        }
                    }
                    drawContent()
                },
        ) {
            GlasmioNavDisplay(
                backStack = backStack,
                motion = motion,
                modifier = Modifier.fillMaxSize(),
                onBack = { handleBack() },
                transitionSpec = {
                    val from = initialState.entries.last().contentKey as? String
                    val to = targetState.entries.last().contentKey as? String
                    val topLevelToolSwitch = isWyuTopLevelToolSwitch(from, to)
                    if (cardMorph != null || openPending.value || topLevelToolSwitch) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        iosTransitionSpec<String>(layoutDirection, densityValue).invoke(this)
                    }
                },
                popTransitionSpec = {
                    val from = initialState.entries.last().contentKey as? String
                    val to = targetState.entries.last().contentKey as? String
                    val topLevelToolSwitch = isWyuTopLevelToolSwitch(from, to)
                    if (returnRunning.value || topLevelToolSwitch) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        iosPopTransitionSpec<String>(layoutDirection, densityValue).invoke(this)
                    }
                },
                predictivePopTransitionSpec = { progress ->
                    val from = initialState.entries.last().contentKey as? String
                    val to = targetState.entries.last().contentKey as? String
                    val topLevelToolSwitch = isWyuTopLevelToolSwitch(from, to)
                    if (returnRunning.value || topLevelToolSwitch) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        iosPredictivePopTransitionSpec<String>(layoutDirection, densityValue)(
                            this,
                            progress,
                        )
                    }
                },
            ) { route ->
                NavEntry(key = route, contentKey = route) {
                    CompositionLocalProvider(
                        LocalWyuMorphRoute provides route,
                        LocalWyuMorphSurfacePool provides morphSurfacePool,
                    ) {
                when (route) {
                    "home" -> {
                // Stay sharp while a morph is on screen: the return overlay
                // already crossfades to a sharp home, so the live page under it
                // must not be mid-unblur when the overlay comes off.
                WyuRoutePage {
                    HomeScreen(
                        authVm = authVm,
                        scheduleVm = app.scheduleViewModel,
                        // 首页常用卡片恢复一镜到底（Card 样式）；首页 ↔ 工具首页
                        // 不叠加左右推入转场，工具二级页面仍保留 iOS 推拉转场。
                        onOpenCard = { tool, card ->
                            openTool(tool.route, card, WyuMorphStyle.Card)
                        },
                        onOpenIcon = { tool, card -> openTool(tool.route, card, WyuMorphStyle.Tile) },
                        onLogin = { openSubpage("me/login") },
                        onOpenJxgl = { openSubpage("me/jxgl") },
                        onOpenSettings = { openTool(ROUTE_SETTINGS, null, WyuMorphStyle.Tile) },
                    )
                }
            }
                    ROUTE_TODAY -> {
                WyuRoutePage {
                    TodayScreen(
                        vm = app.scheduleViewModel,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onBack = { closeTool(ROUTE_TODAY) },
                    )
                }
            }
                    "schedule" -> {
                WyuRoutePage {
                    ScheduleScreen(
                        vm = app.scheduleViewModel,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onBack = { closeTool(ROUTE_SCHEDULE) },
                    )
                }
            }
                    "settings" -> {
                WyuRoutePage {
                    SettingsScreen(
                        onOpenPersonalization = { openSubpage(ROUTE_SETTINGS_PERSONALIZATION) },
                        onOpenExperimental = { openSubpage(ROUTE_SETTINGS_EXPERIMENTAL) },
                        onBack = { closeTool(ROUTE_SETTINGS) },
                    )
                }
            }
                    ROUTE_SETTINGS_PERSONALIZATION -> {
                WyuRoutePage {
                    PersonalizationScreen(
                        authVm = authVm,
                        onBack = goBack,
                    )
                }
            }
                    ROUTE_SETTINGS_EXPERIMENTAL -> {
                WyuRoutePage {
                    ExperimentalScreen(onBack = goBack)
                }
            }
                    ROUTE_CAMPUS -> {
                WyuRoutePage {
                    CampusScreen(
                        vm = app.campusViewModel,
                        onBack = { closeTool(ROUTE_CAMPUS) },
                        onOpenAccounts = { openSubpage(ROUTE_CAMPUS_ACCOUNTS) },
                    )
                }
            }
                    ROUTE_CAMPUS_ACCOUNTS -> {
                WyuRoutePage {
                    CampusAccountsScreen(
                        vm = app.campusViewModel,
                        onBack = goBack,
                    )
                }
            }
                    ROUTE_EXAM -> {
                WyuRoutePage {
                    ExamScreen(
                        vm = app.examViewModel,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onBack = { closeTool(ROUTE_EXAM) },
                    )
                }
            }
                    ROUTE_GRADES -> {
                WyuRoutePage {
                    GradesScreen(
                        vm = app.academicsViewModel,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onBack = { closeTool(ROUTE_GRADES) },
                    )
                }
            }
                    ROUTE_GPA -> {
                WyuRoutePage {
                    GpaScreen(
                        vm = app.academicsViewModel,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onBack = { goBack() },
                    )
                }
            }
                    ROUTE_PLAN -> {
                WyuRoutePage {
                    PlanScreen(
                        vm = app.studyPlanViewModel,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onBack = { closeTool(ROUTE_PLAN) },
                    )
                }
            }
                    ROUTE_LEARNING -> {
                WyuRoutePage {
                    LearningScreen(
                        vm = app.learningViewModel,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onBack = { closeTool(ROUTE_LEARNING) },
                    )
                }
            }
                    ROUTE_EVAL -> {
                WyuRoutePage {
                    EvalScreen(
                        vm = app.academicsViewModel,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onBack = { closeTool(ROUTE_EVAL) },
                    )
                }
            }
                    ROUTE_PHYSICAL -> {
                WyuRoutePage {
                    PhysicalScreen(
                        vm = app.academicsViewModel,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onBack = { closeTool(ROUTE_PHYSICAL) },
                    )
                }
            }
                    "me/login" -> {
                WyuRoutePage {
                    AuthLoginScreen(
                        vm = authVm,
                        onBack = goBack,
                    )
                }
            }
                    "me/jxgl" -> {
                WyuRoutePage {
                    JxglWebScreen(
                        vm = authVm,
                        onBack = goBack,
                        onLogin = { openSubpage("me/login") },
                    )
                }
            }
                    "lxt" -> {
                val lxtVm = remember { app.lxtViewModel }
                WyuRoutePage {
                    LxtScreen(
                        vm = lxtVm,
                        onBack = { closeTool(ROUTE_LXT) },
                    )
                }
            }
                    "elec" -> {
                val elecVm = remember { app.elecViewModel }
                WyuRoutePage {
                    ElecScreen(
                        vm = elecVm,
                        onBack = { closeTool(ROUTE_ELEC) },
                    )
                }
            }
                    "gym" -> {
                val gymVm = remember { app.gymViewModel }
                WyuRoutePage {
                    GymScreen(
                        vm = gymVm,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onBack = { closeTool(ROUTE_GYM) },
                    )
                }
            }
                    else -> Unit
                }
                    }
                }
            }
        }
        WyuHeaderActionOverlay(
            motion = motion,
            portal = headerPortal,
            active = headerOverlayActive,
            rootBackdrop = headerBackdrop,
        )
        // A retiring close is only a parallel visual layer; for navigation and
        // input purposes the screen belongs to the new morph or the live page.
        val liveReturn = returnMorph?.takeUnless { it.retiring }
        BackHandler(
            enabled = currentRoute in morphRoutes &&
                cardMorph == null &&
                // A return that has not painted a window yet (its page snapshot
                // is still being recorded) must not swallow BACK: that window
                // is invisible, so there is nothing to interrupt.
                (liveReturn == null || liveReturn.page == null),
        ) {
            closeTool(currentRoute)
        }
        BackHandler(
            enabled = openPending.value || cardMorph != null || liveReturn != null,
        ) {
            // Back is the *only* operation accepted while a window is opening,
            // and it reverses the morph — putting the live home back in the
            // NavHost from the first frames of the interrupt, so its cards are
            // tappable while the reverse plays. The page's own 返回 button
            // reaches the same path (see [interruptOpening]).
            interruptOpening()
        }
        // With per-session clocks several retiring windows can be on screen at
        // once. Only the newest active session paints the full-screen backdrop;
        // older sessions keep animating their own card/window underneath and
        // must not paint a second, differently-timed wallpaper over the top.
        // Session ids are monotonic, so the maximum is the current top visual.
        val backdropOwnerId = (
            listOfNotNull(cardMorph?.session, returnMorph?.takeIf { it.page != null }?.session) +
                retiringLayers.map { it.session }
            ).maxOfOrNull { it.id }
        cardMorph?.let { morph ->
            key(morph.session.id) {
                CardMorphOverlay(
                    snapshot = morph.snapshot,
                    session = morph.session,
                    home = morph.home,
                    page = morph.page,
                    pageMask = morph.pageMask,
                    cancelRequested = openCancel.value,
                    // Keep the captured home cover for the whole cancel reverse.
                    // Immediately after navPop the outgoing destination scene can
                    // still be composed for a frame; switching to liveBackground
                    // there exposed its unexpanded lower part outside the window.
                    liveBackground = false,
                    style = morph.style,
                    route = morph.route,
                    modifier = Modifier.zIndex(MorphOpenZ),
                    onCovered = {
                        // Fallback only: openTool already navigates in the same
                        // frame the window is created, so the destination page is
                        // live before this overlay draws its first frame.
                        if (cardMorph?.session?.id == morph.session.id) {
                            val top = backStack.lastOrNull()
                            if (top != morph.route) {
                                if (top == "home") {
                                    navPush(morph.route)
                                } else {
                                    // A returning page is still on the stack; end the
                                    // stack at home -> new route.
                                    navPushFromHome(morph.route)
                                }
                            }
                            WyuMorphPageState.morphSettled = true
                        }
                    },
                    onFinished = {
                        // An old overlay can never clear a newer session's slot.
                        if (cardMorph?.session?.id == morph.session.id) {
                            openCancel.value = false
                            cardMorph = null
                            WyuMorphPageState.openingOnly = false
                            WyuMorphPageState.morphSettled = true
                            settleMorphState()
                            retireMorphSession(morph.session)
                        }
                    },
                    onCancelled = {
                        if (cardMorph?.session?.id == morph.session.id) {
                            // BACK already popped when the interrupt began; this is a
                            // fallback for the rare case its snapshot capture failed.
                            val popped = if (backStack.lastOrNull() == morph.route) {
                                returnRunning.value = true
                                navPop()
                            } else {
                                false
                            }
                            // Keep the overlay up until the page has actually left the
                            // NavHost. Dropping it on a fixed frame count lifts it a
                            // frame before home is composed, so the tool page shows up
                            // once after the cancel animation has finished.
                            scope.launch {
                                if (popped) {
                                    val settled = withTimeoutOrNull(400) {
                                        snapshotFlow { backStack.toList() }.first { routes ->
                                            routes.none { it == morph.route }
                                        }
                                    }
                                    if (settled == null) Log.w("WyuMorph", "cancel settle timed out")
                                }
                                withFrameNanos { }
                                withFrameNanos { }
                                // Compare the session id, not a single slot or an input
                                // epoch: a newer morph is never cleared by this coroutine,
                                // while this cancelled session always gets to clean up.
                                if (cardMorph?.session?.id != morph.session.id ||
                                    openPending.value
                                ) return@launch
                                cardMorph = null
                                openCancel.value = false
                                WyuMorphPageState.openingOnly = false
                                WyuMorphPageState.morphSettled = true
                                settleMorphState()
                                releaseCachedMorphSurface(morph.route, morph.snapshot)
                                retireMorphSession(morph.session)
                            }
                        }
                    },
                    onHandedOff = {
                        // The reverse has landed back on the source slot and the
                        // overlay is dissolving: let the live element show through
                        // underneath, with the shadow it draws itself.
                        if (cardMorph?.session?.id == morph.session.id) {
                            WyuMorphPageState.releaseFlying(morph.session.id)
                        }
                    },
                )
            }
        }
        returnMorph?.let { morph ->
            key(morph.session.id) {
                CardReturnOverlay(
                    snapshot = morph.snapshot,
                    session = morph.session,
                    page = morph.page,
                    pageMask = morph.pageMask,
                    reopenRequested = returnReopen.value,
                    style = morph.style,
                    // A leftover window keeps playing its exit, but it is
                    // background: it sits *under* the new container's blurred
                    // backdrop instead of floating sharp on top of it. It owns no
                    // input at that layer (see CardReturnOverlay); only its moving
                    // window is painted, and only where the new window is not.
                    modifier = Modifier.zIndex(MorphReturnZ),
                    retiring = morph.retiring,
                    // While the next window is being captured there is no other
                    // layer painting the backdrop. Let this retiring close keep
                    // doing it until the new morph exists, so the wallpaper never
                    // flashes back to its default zoom between two cards.
                    drawBackdrop = { backdropOwnerId == morph.session.id },
                    initialFraction = morph.initialFraction,
                    onTap = {
                        if (returnMorph?.session?.id == morph.session.id) {
                            returnReopen.value = true
                        }
                    },
                    onHandedOff = {
                        // The window has landed pixel-for-pixel on the live home and
                        // is about to dissolve: hand the source slot back so the
                        // card (and the shadow it draws itself) eases in under it.
                        val live = returnMorph
                        if (cardMorph == null && live?.retiring != true &&
                            live?.session?.id == morph.session.id
                        ) {
                            WyuMorphPageState.releaseFlying(morph.session.id)
                        }
                    },
                    onSwap = {
                        // Read the live state, not captured `retiring`: this
                        // overlay's session may have been marked retiring afterwards.
                        val live = returnMorph?.takeIf { it.session.id == morph.session.id }
                        if (live == null) {
                            // A newer session owns returnMorph. This one is already
                            // detached; only release its private motion resources.
                            retireMorphSession(morph.session)
                        } else if (live.retiring) {
                            // Parallel close finished. Detach only this overlay:
                            // the new morph owns the navigation, the title and the
                            // source slot, so none of them may be touched here.
                            returnMorph = null
                            returnReopen.value = false
                            WyuMorphPageState.releaseFlying(morph.session.id)
                            if (cardMorph == null) settleMorphState()
                            releaseCachedMorphSurface(morph.route, morph.snapshot)
                            retireMorphSession(morph.session)
                        } else {
                            // Normally already popped when the return started; this is
                            // only a fallback. Home has had the full animation to
                            // compose, so the overlay can come off immediately.
                            if (backStack.lastOrNull() == morph.route) {
                                navPop()
                            }
                            // The return finished without being reopened; its saved
                            // page state would otherwise pile up, so drop it.
                            returnMorph = null
                            returnReopen.value = false
                            settleMorphState()
                            releaseCachedMorphSurface(morph.route, morph.snapshot)
                            retireMorphSession(morph.session)
                            // Keep card taps waiting for a 50ms margin after the window
                            // lands, so the next snapshot comes from the settled home.
                            // Only the newest live state may clear the shared grace bit.
                            scope.launch {
                                delay(50)
                                if (returnMorph == null && openJob == null) {
                                    WyuMorphPageState.returnSettling = false
                                }
                            }
                        }
                    },
                    onReopened = {
                        val live = returnMorph?.takeIf { it.session.id == morph.session.id }
                        if (live?.retiring == true) {
                            returnMorph = null
                            returnReopen.value = false
                            WyuMorphPageState.releaseFlying(morph.session.id)
                            if (cardMorph == null) settleMorphState()
                            releaseCachedMorphSurface(morph.route, morph.snapshot)
                            retireMorphSession(morph.session)
                        } else if (live != null) {
                            // The page was popped when the return started; bring it
                            // back with its saved state and only then lift the overlay.
                            scope.launch {
                                if (backStack.lastOrNull() != morph.route) {
                                    navPush(morph.route)
                                    val restored = withTimeoutOrNull(300) {
                                        snapshotFlow { backStack.toList() }.first { routes ->
                                            routes.any { it == morph.route }
                                        }
                                    }
                                    if (restored == null) Log.w("WyuMorph", "reopen settle timed out")
                                }
                                // A second BACK may have turned this very window
                                // around while the page was being restored: it
                                // belongs to the close again. Dropping it here would
                                // put the page back on screen with no animation,
                                // which is exactly the "my back press did nothing"
                                // the reopen interrupt is meant to avoid.
                                if (!returnReopen.value ||
                                    returnMorph?.session?.id != morph.session.id
                                ) return@launch
                                withFrameNanos { }
                                withFrameNanos { }
                                if (!returnReopen.value ||
                                    returnMorph?.session?.id != morph.session.id
                                ) return@launch
                                returnMorph = null
                                returnReopen.value = false
                                settleMorphState()
                                retireMorphSession(morph.session)
                                delay(50)
                                if (returnMorph == null && openJob == null) {
                                    WyuMorphPageState.returnSettling = false
                                }
                            }
                        }
                    },
                )
            }
        }
        // Leftover windows from a rapid switch. They sit above the new morph so
        // their move stays visible until it ends, but they own nothing: no
        // navigation, no input, no shared clocks, no backdrop.
        retiringLayers.forEach { layer ->
            key(layer.session.id) {
                CardReturnOverlay(
                    snapshot = layer.snapshot,
                    session = layer.session,
                    page = layer.page,
                    pageMask = layer.pageMask,
                    reopenRequested = false,
                    style = layer.style,
                    modifier = Modifier.zIndex(MorphReturnZ),
                    retiring = true,
                    initialFraction = layer.initialFraction,
                    onTap = {},
                    onSwap = {
                        if (retiringLayers.remove(layer)) {
                            layer.session.backdrop.dispose()
                            releaseCachedMorphSurface(layer.route, layer.snapshot)
                            Log.d("WyuMorph", "leftover closed " + layer.route)
                        }
                    },
                    onReopened = {
                        if (retiringLayers.remove(layer)) {
                            layer.session.backdrop.dispose()
                            releaseCachedMorphSurface(layer.route, layer.snapshot)
                        }
                    },
                    // Painted only while this is the newest active session
                    // (the frames before the new window exists). Other retiring
                    // layers keep their own geometry but paint no backdrop.
                    drawBackdrop = { backdropOwnerId == layer.session.id },
                )
            }
        }
    }
    }
}

private data class PageShot(val bitmap: Bitmap, val mask: PageMask?)

private data class CardMorph(
    val session: MorphSession,
    val route: String,
    val snapshot: SharedCardSnapshot,
    val home: SharedHomeLayers,
    val page: Bitmap? = null,
    val pageMask: PageMask? = null,
    val style: WyuMorphStyle = WyuMorphStyle.Tile,
)

private data class CardReturn(
    val session: MorphSession,
    val route: String,
    val snapshot: SharedCardSnapshot,
    val page: Bitmap?,
    val pageMask: PageMask? = null,
    val style: WyuMorphStyle = WyuMorphStyle.Tile,
    val retiring: Boolean = false,
    val initialFraction: Float = 0f,
)

/**
 * 第一阶段去幽灵层：捕获的首页 content 位图里仍带着源卡片。把它在根窗口
 * 坐标下的矩形擦成透明（壁纸层另行保留，稍后画在 content 下面），返回/反转
 * 时就能复用与原“捕获时隐藏源卡”相同的无卡背景。矩形外扩 3px 覆盖抗锯齿边；
 * 普通卡片间的 12dp 间距足够，不会伤到相邻内容。
 */
/** Eight persistent live shared-element layers: enough for the active opening,
 *  primary return and up to the bounded retiring list at the same time. They
 *  belong to the Activity composition, not to a ToolCard that leaves the
 *  nav host, so the in-flight card RenderNode stays valid throughout. */
@Composable
private fun rememberWyuMorphSurfacePool(): MorphLiveSurfacePool {
    val l0 = rememberGraphicsLayer()
    val l1 = rememberGraphicsLayer()
    val l2 = rememberGraphicsLayer()
    val l3 = rememberGraphicsLayer()
    val l4 = rememberGraphicsLayer()
    val l5 = rememberGraphicsLayer()
    val l6 = rememberGraphicsLayer()
    val l7 = rememberGraphicsLayer()
    return remember { MorphLiveSurfacePool(listOf(l0, l1, l2, l3, l4, l5, l6, l7)) }
}

private fun cutOutMorphSource(capture: Bitmap, snapshot: SharedCardSnapshot): Bitmap? {
    val bounds = snapshot.bounds
    if (bounds.isEmpty) return capture
    val editable = try {
        if (capture.isMutable) capture else capture.copy(Bitmap.Config.ARGB_8888, true)
    } catch (t: Throwable) {
        Log.w("WyuMorph", "cannot copy page capture for cutout", t)
        null
    } ?: return null
    val pad = 3f
    val paint = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        isAntiAlias = false
    }
    Canvas(editable).drawRect(
        RectF(
            bounds.left - pad,
            bounds.top - pad,
            bounds.right + pad,
            bounds.bottom + pad,
        ),
        paint,
    )
    return editable
}

/** 所有工具一级首页：首页与工具首页之间的顶层切换不做横向转场，也不响应右滑退出。 */
private val wyuToolHomeRoutes: Set<String> =
    WyuTool.entries.map { it.route }.toSet()

/**
 * 「首页 ↔ 工具首页」的顶层切换完全屏蔽横向转场（一镜到底自己的窗口完成
 * 进入/返回；没有 morph 的兜底路径也不叠加推拉动画）。
 * 工具首页进入二级子页（绑定宿舍、登录、个性化等）以及从子页返回仍走
 * 普通 iOS 推入/返回转场，否则这些页面的进入/退出动画会被一并吃掉。
 */
private fun isWyuTopLevelToolSwitch(from: String?, to: String?): Boolean =
    (from == "home" && to != null && to in wyuToolHomeRoutes) ||
        (to == "home" && from != null && from in wyuToolHomeRoutes)

/**
 * 只有一镜到底进入的页面屏蔽边缘右滑（morph 由自己的手势/返回接管，不能再叠
 * 预测返回）。无 morph 普通推入的工具页恢复 iOS 侧滑返回；设置与二级子页
 * 本来就不在屏蔽范围里。
 */

/**
 * Destination wrapper kept as the single place pages are composed into the
 * nav display. Transitions are owned by GlasmioNavDisplay; pages are live at
 * full size the moment they enter the stack.
 */
@Composable
private fun WyuRoutePage(content: @Composable () -> Unit) {
    // 只有从一镜到底进入的页面屏蔽 GlasmioNavDisplay 的边缘右滑返回：morph
    // 由自己的返回/手势接管，不能再叠预测返回。无 morph 普通推入的工具页、
    // 设置以及二级子页都保留右滑退出。
    val route = LocalWyuMorphRoute.current
    // 默认/晨雾壁纸固定默认卡片主题（卡片用静态模糊壁纸玻璃）；整页其它玻璃
    // 统一走着色档（1f），与自定义照片下的默认主题同档：按钮/胶囊/顶栏按钮/标签/
    // 弹窗/菜单都实时采样它们背后的页面内容，不再只染壁纸或走纯色。通透主题仍用
    // 库默认档（0.5）。自定义照片由主题决定。底栏自己在 WyuNavigatorBar 里设 0f。
    // 每个 NavEntry 各自覆盖 LocalGlassAppearance，推拉转场里两页不会互相串色。
    val storedCardTheme by WyuAppearance.cardTheme.collectAsState()
    val wallpaper by WyuAppearance.wallpaper.collectAsState()
    val cardTheme = if (wallpaper != WyuWallpaper.Custom) WyuCardTheme.Default else storedCardTheme
    val isHome = route == "home"
    val pageGlassDiffusion = when {
        cardTheme == WyuCardTheme.Clear -> DefaultGlassDiffusion
        else -> 1f
    }
    // GlasmioNavDisplay 在普通推/拉/预测返回期间把离场/入场 scene 的 lifecycle 设为 STARTED，
    // 落定才是 RESUMED；特殊卡片 morph 已被 morphActive 排除。普通推拉转场期间不改变
    // appearance/不通明化：WyuFrozenPageHost 把正在滑动的页面当前实时玻璃原样录成静态
    // 位图并只重放该位图，既保留完整玻璃观感，又停止玻璃的逐帧采样/折射。落定后恢复 live。
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val pageSliding = lifecycleState != Lifecycle.State.RESUMED &&
        !WyuMorphPageState.morphActive
    // 普通左右转场里 pageSliding 只对非首页可靠（首页在转场中保持 RESUMED/live），
    // 所以冻结信号再加上真实的滑动状态：只要正在左右滑动就定格。
    val navSliding = LocalWyuNavMotion.current?.slide?.value?.sliding == true
    // 2026-12-21 整页冻结从首页推广到所有页面（照一镜到底的做法）：转场中离场页
    // 和入场页都各自定格成静态位图只重放位图——页内所有玻璃（卡片、chrome、其它
    // glass surface）与逐帧 backdrop 采样/折射全部退出绘制，两页只剩位移/缩放/透明度。
    // 设置→个性化这类「两页都非首页」的转场此前是两个全 live 玻璃页同屏。
    // PageFreeze 位是调试对照（关掉整页冻结）。morph 走自己的 capture 管线，保持排除。
    val glassFrozen = !WyuMorphPageState.morphActive &&
        (pageSliding || navSliding) &&
        !WyuPerfFlags.on(WyuPerfFlags.PageFreeze)
    val baseGlassAppearance = LocalGlassAppearance.current
    // 调试开关：转场期强制整页玻璃降级成纯色，用来量化玻璃 backdrop 采样的总占比。
    val slideReduce = pageSliding && WyuPerfFlags.on(WyuPerfFlags.SlideReduceTransparency)
    val pageGlassAppearance = remember(baseGlassAppearance, pageGlassDiffusion, slideReduce) {
        GlassAppearance(
            liquidGlassEnabled = baseGlassAppearance.liquidGlassEnabled,
            reduceTransparency = baseGlassAppearance.reduceTransparency || slideReduce,
            adaptiveColorScheme = baseGlassAppearance.adaptiveColorScheme,
            glassDiffusion = pageGlassDiffusion,
        )
    }
    val pageBackdropRelay = remember { WyuPageBackdropRelay() }
    val pageContentCoordinates = remember { WyuPageContentCoordinates() }
    CompositionLocalProvider(
        LocalGlassAppearance provides pageGlassAppearance,
        LocalWyuPageSliding provides pageSliding,
        LocalWyuPageFrozen provides glassFrozen,
        LocalWyuPageBackdropRelay provides pageBackdropRelay,
        LocalWyuPageContentCoordinates provides pageContentCoordinates,
    ) {
        val pageContent: @Composable () -> Unit = {
            Box(
                Modifier
                    .fillMaxSize()
                    // 页面内容根的实时布局坐标：玻璃卡片把背景采样点从根坐标换算成
                    // 页内坐标，左右转场随页面一起平移时背景固定在卡片预定位置。
                    .onGloballyPositioned { pageContentCoordinates.value = it }
                    // 只有一镜到底进入的页面屏蔽右滑返回；同一工具路由从常用
                    // 卡片左右推入时保留 iOS 侧滑返回（按进入方式区分的状态）。
                    .swipeBackExcluded(route != null && isMorphOpened(route)),
            ) {
                content()
            }
        }
        if (pageSliding && WyuPerfFlags.on(WyuPerfFlags.SlideSkipIncoming)) {
            // 调试：转场期入场页完全不组合/绘制。
            Spacer(Modifier.fillMaxSize())
        } else {
            WyuFrozenPageHost(active = glassFrozen, modifier = Modifier.fillMaxSize()) {
                pageContent()
            }
        }
    }
}

/**
 * 任意页面（含首页）普通导航转场时把实时玻璃原样定格：不更改 LocalGlassAppearance / 卡片回退 / 性能模式。
 *
 * 冻结后第一帧把整页录进 GraphicsLayer 并转成静态 ImageBitmap，之后只 drawImage 这张
 * 位图：不占常驻全屏 GPU render target，2K 下每帧只做纹理合成。首帧有一次整屏 CPU
 * readback；OffscreenFreeze 位可切到 CompositingStrategy.Offscreen（免 readback，但
 * 常驻两张全屏 render target）做 A/B。定格期间子级玻璃与 backdrop 采样全部退出绘制，
 * 玻璃颜色就是定格前一刻的真实玻璃。转场落定 active=false 立即恢复实时内容。
 */
/**
 * 顶栏 overlay 的整屏采样源：只有横向滑动转场期间才把 NavDisplay 录进 [backdrop]，
 * 让 overlay 玻璃按屏幕坐标采到两页合成后的真实内容（同 demo 的 navigationBackdrop）。
 * 静止时不录制，overlay 直接用页面自己的 chrome 采样源，不增加常驻开销。
 */
@Composable
private fun WyuHeaderBackdropHost(
    backdrop: LayerBackdrop,
    active: State<Boolean>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val sliding = LocalWyuNavMotion.current?.slide?.value?.sliding == true
    val enabled = active.value && sliding
    val statusTop = rememberWyuStatusBarTopInset()
    // 顶栏按钮最远到 statusTop + 55 + 48 = 103dp，留 37dp 给折射/模糊取样余量。
    // 只录顶部带，滑动期不再每帧录整个 NavDisplay 的全屏离屏纹理。
    val headerCaptureHeight = statusTop + 140.dp
    Box(
        modifier.conditionalLayerBackdrop(
            backdrop,
            captureEnabled = enabled,
            maxCaptureHeight = headerCaptureHeight,
        )
    ) {
        content()
    }
}

@Composable
private fun WyuFrozenPageHost(
    active: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val layer = rememberGraphicsLayer()
    val snapshot = remember { mutableStateOf<ImageBitmap?>(null) }
    val recorded = remember { booleanArrayOf(false) }
    val useOffscreen = WyuPerfFlags.on(WyuPerfFlags.OffscreenFreeze)
    LaunchedEffect(active, useOffscreen) {
        if (!active || useOffscreen) {
            snapshot.value = null
            recorded[0] = false
            return@LaunchedEffect
        }
        snapshot.value = null
        recorded[0] = false
        // 等冻结后的第一帧 drawWithContent 把原实时内容录进 layer，然后立刻转成静态位图。
        // 上限 40 帧（转场本身 20~30 帧）。
        repeat(40) {
            withFrameNanos { }
            if (recorded[0] && snapshot.value == null) {
                snapshot.value = runCatching { layer.toImageBitmap() }.getOrNull()
            }
            if (snapshot.value != null) return@LaunchedEffect
        }
    }
    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                // 离屏合成层：整页渲染进一张 GPU 纹理后由合成器缓存，转场期间每帧只做
                // 一次带变换的合成，不再重放整页 display list，也不需要 CPU readback。
                compositingStrategy = if (active && useOffscreen) {
                    CompositingStrategy.Offscreen
                } else {
                    CompositingStrategy.Auto
                }
            }
            .drawWithContent {
                if (WyuPerfFlags.on(WyuPerfFlags.SlideSkipHome)) {
                    return@drawWithContent
                }
                if (WyuPerfFlags.on(WyuPerfFlags.MorphSkipHome) &&
                    WyuMorphPageState.homeCoveredByCapture
                ) {
                    // Opening window paints the whole screen from the captured
                    // home layers; this page cannot be seen.
                    return@drawWithContent
                }
                if (active && !useOffscreen) {
                    val frozen = snapshot.value
                    if (frozen != null) {
                        drawImage(frozen)
                    } else {
                        if (!recorded[0]) {
                            layer.record { this@drawWithContent.drawContent() }
                            recorded[0] = true
                        }
                        drawLayer(layer)
                    }
                } else {
                    recorded[0] = false
                    this@drawWithContent.drawContent()
                }
            },
    ) {
        content()
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
