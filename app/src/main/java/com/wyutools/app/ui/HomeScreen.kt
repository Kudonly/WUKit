package com.wyutools.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.wyutools.app.auth.AuthViewModel
import com.wyutools.app.schedule.ScheduleViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val HomeTabs = listOf("常用", "更多", "我")

@Composable
fun HomeScreen(
    authVm: AuthViewModel,
    scheduleVm: ScheduleViewModel,
    onOpenCard: (WyuTool, SharedCardSnapshot?) -> Unit,
    onOpenIcon: (WyuTool, SharedCardSnapshot?) -> Unit,
    onLogin: () -> Unit,
    onOpenJxgl: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    // Tabs switch by tap only: the home page no longer scrolls horizontally.
    // The transition matches the Glasmio demo root-tab crossfade.
    var page by rememberSaveable { mutableIntStateOf(0) }
    val toolsScroll = rememberScrollState()
    val moreGrid = rememberLazyGridState()
    val meScroll = rememberScrollState()
    val toolsFraction = rememberWyuCollapseFraction(toolsScroll)
    val moreFraction = rememberWyuCollapseFraction(moreGrid)
    val meFraction = rememberWyuCollapseFraction(meScroll)
    val bottomMargin = rememberWyuNavigatorBottomMargin()
    val activeFraction = when (page) {
        0 -> toolsFraction
        1 -> moreFraction
        else -> meFraction
    }
    val contentBottom = bottomMargin + WyuNavigatorBarHeight + 24.dp
    val dark = LocalWyuDarkTheme.current
    val surface = WyuColorScheme.current.surface
    val primary = WyuColorScheme.current.primary
    val wallpaper = LocalWyuWallpaper.current
    val scheduleUi by scheduleVm.ui.collectAsState()
    val authUi by authVm.ui.collectAsState()
    val layout by WyuToolLayoutStore.state.collectAsState()
    var moreEditing by remember { mutableStateOf(false) }
    var showCommonSheet by remember { mutableStateOf(false) }
    BackHandler(enabled = showCommonSheet || moreEditing) {
        if (showCommonSheet) showCommonSheet = false else moreEditing = false
    }
    val now = rememberCurrentMinute()
    val today = now.toLocalDate()
    val context = LocalContext.current
    val todayTodos by WyuTodos.items.collectAsState()
    LaunchedEffect(today) { WyuTodos.ensureLoaded(context, today) }
    val scheduleData = scheduleUi.data
    val scheduleFocus = scheduleData?.focusCourse(scheduleUi.weekAnchor, now)
    val scheduleWeek = scheduleData
        ?.currentWeek(scheduleUi.weekAnchor, now.toLocalDate())
        ?: 1
    val todayCourseCount = scheduleData?.let {
        it.coursesOn(today.dayOfWeek.value, scheduleWeek).size
    }
    LaunchedEffect(authUi.restoring, authUi.loggedIn) {
        if (!authUi.restoring && authUi.loggedIn) scheduleVm.onAuthReady()
    }
    LaunchedEffect(page) {
        if (page != 1) moreEditing = false
    }
    val backgroundBrush = remember(wallpaper, dark, surface, primary) {
        if (wallpaper == WyuWallpaper.Custom) {
            null
        } else {
            wallpaper.background(dark, surface) ?: wyuHomeBackground(dark, surface, primary)
        }
    }
    val selectTab: (Int) -> Unit = { index ->
        if (index in HomeTabs.indices && index != page) {
            // A return morph paints home from a still capture; it yields as
            // soon as the user switches tabs underneath it.
            WyuMorphPageState.homePagerMoving = true
            page = index
        }
    }
    LaunchedEffect(page) {
        if (WyuMorphPageState.homePagerMoving) {
            kotlinx.coroutines.delay(240)
            WyuMorphPageState.homePagerMoving = false
        }
    }
    Box(Modifier.fillMaxSize()) {
        WyuPageScaffold(
            progress = { activeFraction.value },
            maskCollapseHeight = WyuLargeTitleHeight,
            backgroundBrush = backgroundBrush,
            overlay = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    WyuNavigatorBar(
                        selectedIndex = page,
                        selectionFraction = { page.toFloat() },
                        onSelect = selectTab,
                    )
                }
            },
            topBar = {
                WyuActionBar(
                    title = HomeTabs[page],
                    collapsedFraction = { activeFraction.value },
                    floatingAction = {
                        // 参考 Glasmio demo 顶栏动作切换：旧按钮淡出缩回、新按钮
                        // 从 0.2 弹入；三个 tab 的右上玻璃按钮不再硬切。
                        val actionKey = page to (page == 1 && moreEditing)
                        AnimatedContent(
                            targetState = actionKey,
                            transitionSpec = {
                                val spec = spring<Float>(dampingRatio = 0.5f, stiffness = 463f)
                                (fadeIn(tween(160)) + scaleIn(initialScale = 0.2f, animationSpec = spec))
                                    .togetherWith(
                                        fadeOut(tween(110)) + scaleOut(targetScale = 0.2f, animationSpec = spec),
                                    )
                                    .using(SizeTransform(clip = false))
                            },
                            label = "homeTopBarAction",
                        ) { state ->
                            when (state.first) {
                                0 -> WyuTopBarIconButton(
                                    icon = Icons.Outlined.DashboardCustomize,
                                    contentDescription = "常用卡片显示",
                                    onClick = { showCommonSheet = true },
                                )

                                1 -> WyuTopBarIconButton(
                                    icon = if (moreEditing) {
                                        Icons.Outlined.Check
                                    } else {
                                        Icons.Outlined.Edit
                                    },
                                    contentDescription = if (moreEditing) "完成" else "编辑",
                                    onClick = { moreEditing = !moreEditing },
                                )

                                else -> SettingsEntry(onOpen = onOpenSettings)
                            }
                        }
                    },
                )
            },
        ) { padding ->
            AnimatedContent(
                targetState = page,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "homeTabTransition",
            ) { index ->
                when (index) {
                    0 -> ToolsContent(
                        scrollState = toolsScroll,
                        topInset = padding.calculateTopPadding(),
                        bottomInset = contentBottom,
                        tools = layout.commonTools,
                        scheduleFocus = scheduleFocus,
                        scheduleWeek = scheduleWeek,
                        todayTodoCount = todayTodos.size,
                        todayCourseCount = todayCourseCount,
                        onOpen = onOpenCard,
                        // 常用卡片改普通左右推入转场，点击不再申请 morph surface。
                        morphOnOpen = false,
                    )

                    1 -> MoreContent(
                        gridState = moreGrid,
                        topInset = padding.calculateTopPadding(),
                        bottomInset = contentBottom,
                        editing = moreEditing,
                        tools = layout.moreTools,
                        onMove = WyuToolLayoutStore::moveInMore,
                        onOpen = onOpenIcon,
                        onEnterEdit = { moreEditing = true },
                    )

                    else -> MeContent(
                        vm = authVm,
                        onLogin = onLogin,
                        onOpenJxgl = onOpenJxgl,
                        scrollState = meScroll,
                        topInset = padding.calculateTopPadding(),
                        bottomInset = contentBottom,
                    )
                }
            }
        }
        CommonCardsSheet(
            visible = showCommonSheet,
            onDismiss = { showCommonSheet = false },
        )
    }
}

@Composable
private fun SettingsEntry(onOpen: () -> Unit) {
    WyuTopBarIconButton(
        icon = Icons.Outlined.Settings,
        contentDescription = "设置",
        onClick = onOpen,
    )
}
