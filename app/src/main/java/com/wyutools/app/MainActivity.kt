package com.wyutools.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.navigation3.runtime.NavEntry
import com.wyutools.app.lxt.LxtViewModel
import com.wyutools.app.ui.AuthLoginScreen
import com.wyutools.app.ui.CampusAccountsScreen
import com.wyutools.app.ui.CampusScreen
import com.wyutools.app.ui.CommonCardsScreen
import com.wyutools.app.ui.ElecScreen
import com.wyutools.app.ui.EvalScreen
import com.wyutools.app.ui.ExamScreen
import com.wyutools.app.ui.GpaScreen
import com.wyutools.app.ui.GradesScreen
import com.wyutools.app.ui.GymScreen
import com.wyutools.app.ui.HomeScreen
import com.wyutools.app.ui.JxglWebScreen
import com.wyutools.app.ui.LocalWyuDarkTheme
import com.wyutools.app.ui.LxtBindScreen
import com.wyutools.app.ui.LxtScreen
import com.wyutools.app.ui.PhysicalDetailScreen
import com.wyutools.app.ui.PhysicalScreen
import com.wyutools.app.ui.ROUTE_CAMPUS
import com.wyutools.app.ui.ROUTE_CAMPUS_ACCOUNTS
import com.wyutools.app.ui.ROUTE_COMMON
import com.wyutools.app.ui.ROUTE_EVAL
import com.wyutools.app.ui.ROUTE_SETTINGS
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
import com.wyutools.app.ui.ROUTE_PHYSICAL_DETAIL
import com.wyutools.app.ui.ROUTE_TODAY
import com.wyutools.app.ui.ScheduleScreen
import com.wyutools.app.ui.SettingsScreen
import com.wyutools.app.ui.TodayScreen
import com.wyutools.app.ui.WyuLaunchSplash
import com.wyutools.app.ui.WyuMotion
import com.wyutools.app.ui.WyuNavEnterMillis
import io.github.neoruaa.glasmio.scaffold.navigation.GlasmioNavDisplay
import io.github.neoruaa.glasmio.scaffold.navigation.GlasmioNavHeaderMotion

private const val MotionSpeedSettingKey = "wyu_motion_speed"

class MainActivity : ComponentActivity() {
    private val motionSpeedObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = applyMotionSpeed()
        override fun onChange(selfChange: Boolean, uri: Uri?) = applyMotionSpeed()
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
            Settings.Global.getFloat(contentResolver, MotionSpeedSettingKey, 1f)
        }.getOrDefault(1f)
        WyuMotion.speed = if (value in 0.1f..8f) value else 1f
    }

    override fun onDestroy() {
        runCatching { contentResolver.unregisterContentObserver(motionSpeedObserver) }
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        observeMotionSpeed()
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
                    // The page composes and the wallpaper decodes in parallel;
                    // this mask covers the wait and fades out per AOSP.
                    WyuLaunchSplash()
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
    val backStack = remember { mutableStateListOf(initialRoute) }
    val currentRoute = backStack.lastOrNull()
    val motion = remember { GlasmioNavHeaderMotion(initialRoute) }
    val authVm = app.authViewModel
    // A double tap must not push the same destination twice while the first
    // push is still travelling.
    val subpageOpens = remember { HashMap<String, Long>() }
    val goBack: () -> Unit = {
        if (backStack.size > 1) backStack.removeLast() else onExit()
    }
    val closeTool: (String) -> Unit = { goBack() }
    fun goBackTo(route: String) {
        while (backStack.size > 1 && backStack.lastOrNull() != route) backStack.removeLast()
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
        backStack.add(route)
    }
    val openTool: (String) -> Unit = { route -> openSubpage(route) }
    val stackRoutes: List<String> = backStack
    val pageStartsSharp = false
    val pageRevealSharp = false
    Box(Modifier.fillMaxSize()) {
        GlasmioNavDisplay(
            backStack = backStack,
            motion = motion,
            modifier = Modifier.fillMaxSize(),
            onBack = { goBack() },
        ) { route ->
            NavEntry(key = route, contentKey = route) {
                when (route) {
                    "home" -> {
                // Stay sharp while a morph is on screen: the return overlay
                // already crossfades to a sharp home, so the live page under it
                // must not be mid-unblur when the overlay comes off.
                WyuRoutePage(
                    route = "home",
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    startSharp = pageStartsSharp,
                    reveal = pageRevealSharp,
                ) {
                    HomeScreen(
                        authVm = authVm,
                        scheduleVm = app.scheduleViewModel,
                        onOpenCard = { tool -> openTool(tool.route) },
                        onOpenIcon = { tool -> openTool(tool.route) },
                        onLogin = { openSubpage("me/login") },
                        onOpenJxgl = { openSubpage("me/jxgl") },
                        onOpenSettings = { openTool(ROUTE_SETTINGS) },
                        onOpenCommon = { openTool(ROUTE_COMMON) },
                    )
                }
            }
                    ROUTE_TODAY -> {
                WyuRoutePage(
                    route = ROUTE_TODAY,
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    startSharp = pageStartsSharp,
                    reveal = pageRevealSharp,
                ) {
                    TodayScreen(
                        vm = app.scheduleViewModel,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onBack = { closeTool(ROUTE_TODAY) },
                    )
                }
            }
                    "schedule" -> {
                WyuRoutePage(
                    route = "schedule",
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    startSharp = pageStartsSharp,
                    reveal = pageRevealSharp,
                ) {
                    ScheduleScreen(
                        vm = app.scheduleViewModel,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onBack = { closeTool(ROUTE_SCHEDULE) },
                    )
                }
            }
                    "settings" -> {
                WyuRoutePage(
                    route = "settings",
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    startSharp = pageStartsSharp,
                    reveal = pageRevealSharp,
                ) {
                    SettingsScreen(
                        authVm = authVm,
                        onBack = { closeTool(ROUTE_SETTINGS) },
                    )
                }
            }
                    ROUTE_COMMON -> {
                WyuRoutePage(
                    route = ROUTE_COMMON,
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    startSharp = pageStartsSharp,
                    reveal = pageRevealSharp,
                ) {
                    CommonCardsScreen(onBack = { closeTool(ROUTE_COMMON) })
                }
            }
                    ROUTE_CAMPUS -> {
                WyuRoutePage(
                    route = ROUTE_CAMPUS,
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    startSharp = pageStartsSharp,
                    reveal = pageRevealSharp,
                ) {
                    CampusScreen(
                        vm = app.campusViewModel,
                        onBack = { closeTool(ROUTE_CAMPUS) },
                        onOpenAccounts = { openSubpage(ROUTE_CAMPUS_ACCOUNTS) },
                    )
                }
            }
                    ROUTE_CAMPUS_ACCOUNTS -> {
                WyuRoutePage(
                    route = ROUTE_CAMPUS_ACCOUNTS,
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    reveal = pageRevealSharp,
                ) {
                    CampusAccountsScreen(
                        vm = app.campusViewModel,
                        onBack = goBack,
                    )
                }
            }
                    ROUTE_EXAM -> {
                WyuRoutePage(
                    route = ROUTE_EXAM,
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    startSharp = pageStartsSharp,
                    reveal = pageRevealSharp,
                ) {
                    ExamScreen(
                        vm = app.examViewModel,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onBack = { closeTool(ROUTE_EXAM) },
                    )
                }
            }
                    ROUTE_GRADES -> {
                WyuRoutePage(
                    route = ROUTE_GRADES,
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    startSharp = pageStartsSharp,
                    reveal = pageRevealSharp,
                ) {
                    GradesScreen(
                        vm = app.academicsViewModel,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onBack = { closeTool(ROUTE_GRADES) },
                    )
                }
            }
                    ROUTE_GPA -> {
                WyuRoutePage(
                    route = ROUTE_GPA,
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    startSharp = pageStartsSharp,
                    reveal = pageRevealSharp,
                ) {
                    GpaScreen(
                        vm = app.academicsViewModel,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onBack = { goBack() },
                    )
                }
            }
                    ROUTE_EVAL -> {
                WyuRoutePage(
                    route = ROUTE_EVAL,
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    startSharp = pageStartsSharp,
                    reveal = pageRevealSharp,
                ) {
                    EvalScreen(
                        vm = app.academicsViewModel,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onBack = { closeTool(ROUTE_EVAL) },
                    )
                }
            }
                    ROUTE_PHYSICAL -> {
                WyuRoutePage(
                    route = ROUTE_PHYSICAL,
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    startSharp = pageStartsSharp,
                    reveal = pageRevealSharp,
                ) {
                    PhysicalScreen(
                        vm = app.academicsViewModel,
                        authVm = authVm,
                        onLogin = { openSubpage("me/login") },
                        onOpenDetail = { term ->
                            openSubpage(ROUTE_PHYSICAL_DETAIL) {
                                app.academicsViewModel.openPhysicalDetail(term)
                            }
                        },
                        onBack = { closeTool(ROUTE_PHYSICAL) },
                    )
                }
            }
                    ROUTE_PHYSICAL_DETAIL -> {
                WyuRoutePage(
                    route = ROUTE_PHYSICAL_DETAIL,
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    reveal = pageRevealSharp,
                ) {
                    PhysicalDetailScreen(
                        vm = app.academicsViewModel,
                        onBack = goBack,
                    )
                }
            }
                    "me/login" -> {
                WyuRoutePage(
                    route = "me/login",
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    reveal = pageRevealSharp,
                ) {
                    AuthLoginScreen(
                        vm = authVm,
                        onBack = goBack,
                    )
                }
            }
                    "me/jxgl" -> {
                WyuRoutePage(
                    route = "me/jxgl",
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    reveal = pageRevealSharp,
                ) {
                    JxglWebScreen(
                        vm = authVm,
                        onBack = goBack,
                        onLogin = { openSubpage("me/login") },
                    )
                }
            }
                    "lxt" -> {
                val lxtVm = remember { app.lxtViewModel }
                WyuRoutePage(
                    route = "lxt",
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    startSharp = pageStartsSharp,
                    reveal = pageRevealSharp,
                ) {
                    LxtScreen(
                        vm = lxtVm,
                        onBack = { closeTool(ROUTE_LXT) },
                        onBind = { openSubpage("lxt/bind") },
                        onBindValve = { openSubpage("lxt/valve") },
                    )
                }
            }
                    "lxt/bind" -> {
                val lxtVm = remember { app.lxtViewModel }
                LxtBindDestination(
                    route = "lxt/bind",
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    reveal = pageRevealSharp,
                    vm = lxtVm,
                    level = 0,
                    forValve = false,
                    onBack = goBack,
                    onNext = { openSubpage("lxt/bind/$it") },
                    onDone = { goBackTo("lxt") },
                )
            }
                    "lxt/bind/1" -> {
                val lxtVm = remember { app.lxtViewModel }
                LxtBindDestination(
                    route = "lxt/bind/1",
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    reveal = pageRevealSharp,
                    vm = lxtVm,
                    level = 1,
                    forValve = false,
                    onBack = {
                        lxtVm.goBindLevel(0)
                        goBack()
                    },
                    onNext = { openSubpage("lxt/bind/$it") },
                    onDone = { goBackTo("lxt") },
                )
            }
                    "lxt/bind/2" -> {
                val lxtVm = remember { app.lxtViewModel }
                LxtBindDestination(
                    route = "lxt/bind/2",
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    reveal = pageRevealSharp,
                    vm = lxtVm,
                    level = 2,
                    forValve = false,
                    onBack = {
                        lxtVm.goBindLevel(1)
                        goBack()
                    },
                    onNext = { openSubpage("lxt/bind/$it") },
                    onDone = { goBackTo("lxt") },
                )
            }
                    "lxt/bind/3" -> {
                val lxtVm = remember { app.lxtViewModel }
                LxtBindDestination(
                    route = "lxt/bind/3",
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    reveal = pageRevealSharp,
                    vm = lxtVm,
                    level = 3,
                    forValve = false,
                    onBack = {
                        lxtVm.goBindLevel(2)
                        goBack()
                    },
                    onNext = { openSubpage("lxt/bind/$it") },
                    onDone = { goBackTo("lxt") },
                )
            }
                    "lxt/valve" -> {
                val lxtVm = remember { app.lxtViewModel }
                LxtBindDestination(
                    route = "lxt/valve",
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    reveal = pageRevealSharp,
                    vm = lxtVm,
                    level = 0,
                    forValve = true,
                    onBack = goBack,
                    onNext = { openSubpage("lxt/valve/$it") },
                    onDone = { goBackTo("lxt") },
                )
            }
                    "lxt/valve/1" -> {
                val lxtVm = remember { app.lxtViewModel }
                LxtBindDestination(
                    route = "lxt/valve/1",
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    reveal = pageRevealSharp,
                    vm = lxtVm,
                    level = 1,
                    forValve = true,
                    onBack = {
                        lxtVm.goBindLevel(0)
                        goBack()
                    },
                    onNext = { openSubpage("lxt/valve/$it") },
                    onDone = { goBackTo("lxt") },
                )
            }
                    "lxt/valve/2" -> {
                val lxtVm = remember { app.lxtViewModel }
                LxtBindDestination(
                    route = "lxt/valve/2",
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    reveal = pageRevealSharp,
                    vm = lxtVm,
                    level = 2,
                    forValve = true,
                    onBack = {
                        lxtVm.goBindLevel(1)
                        goBack()
                    },
                    onNext = { openSubpage("lxt/valve/$it") },
                    onDone = { goBackTo("lxt") },
                )
            }
                    "lxt/valve/3" -> {
                val lxtVm = remember { app.lxtViewModel }
                LxtBindDestination(
                    route = "lxt/valve/3",
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    reveal = pageRevealSharp,
                    vm = lxtVm,
                    level = 3,
                    forValve = true,
                    onBack = {
                        lxtVm.goBindLevel(2)
                        goBack()
                    },
                    onNext = { openSubpage("lxt/valve/$it") },
                    onDone = { goBackTo("lxt") },
                )
            }
                    "elec" -> {
                val elecVm = remember { app.elecViewModel }
                WyuRoutePage(
                    route = "elec",
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    startSharp = pageStartsSharp,
                    reveal = pageRevealSharp,
                ) {
                    ElecScreen(
                        vm = elecVm,
                        onBack = { closeTool(ROUTE_ELEC) },
                    )
                }
            }
                    "gym" -> {
                val gymVm = remember { app.gymViewModel }
                WyuRoutePage(
                    route = "gym",
                    currentRoute = currentRoute,
                    stackRoutes = stackRoutes,
                    startSharp = pageStartsSharp,
                    reveal = pageRevealSharp,
                ) {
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

/**
 * 绑定宿舍 / 热水设备的一级路由壳。每一级选择是独立 destination，选中后
 * 由 NavHost 的 push 转场推入下一级，返回时再逐级退回。
 */
@Composable
private fun LxtBindDestination(
    route: String,
    currentRoute: String?,
    stackRoutes: List<String>,
    reveal: Boolean,
    vm: LxtViewModel,
    level: Int,
    forValve: Boolean,
    onBack: () -> Unit,
    onNext: (Int) -> Unit,
    onDone: () -> Unit,
) {
    WyuRoutePage(
        route = route,
        currentRoute = currentRoute,
        stackRoutes = stackRoutes,
        reveal = reveal,
    ) {
        LxtBindScreen(
            vm = vm,
            onBack = onBack,
            forValve = forValve,
            level = level,
            onNext = onNext,
            onDone = onDone,
        )
    }
}

/**
 * Destination wrapper kept as the single place pages are composed into the
 * nav display. Transitions are owned by GlasmioNavDisplay; pages are live at
 * full size the moment they enter the stack.
 */
@Composable
private fun WyuRoutePage(
    route: String,
    currentRoute: String?,
    stackRoutes: List<String>,
    startSharp: Boolean = false,
    reveal: Boolean = false,
    activeOverride: Boolean = false,
    content: @Composable () -> Unit,
) {
    content()
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
