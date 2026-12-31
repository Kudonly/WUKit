package com.wyutools.app.ui

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wyutools.app.academics.AcademicsViewModel
import com.wyutools.app.academics.EvalData
import com.wyutools.app.academics.EvalDetail
import com.wyutools.app.academics.EvalDetailState
import com.wyutools.app.academics.EvalTask
import com.wyutools.app.academics.EvalTerm
import com.wyutools.app.academics.EvalUiState
import com.wyutools.app.academics.termDisplayName
import com.wyutools.app.auth.AuthViewModel
import com.wyutools.app.schedule.ScheduleTerm
import kotlinx.coroutines.launch
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalControlLensBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioHeaderScrollEdge
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioSheetToolbarButton
import io.github.neoruaa.glasmio.ui.GlasmioSheetTopToolbar
import io.github.neoruaa.glasmio.ui.GlasmioSheetValue
import io.github.neoruaa.glasmio.ui.LocalGlasmioSheetContentPadding
import io.github.neoruaa.glasmio.ui.LocalGlasmioSheetOpaqueBackground
import io.github.neoruaa.glasmio.ui.rememberGlasmioSheetState
import androidx.compose.material3.Text

/**
 * 教评：按学期列结课评价，点开看这门课的评价明细。
 *
 * 可选学期从入学（或最早有成绩的学期）开始，教务默认给出的 2003 年那种空
 * 学期不会出现。
 */
@Composable
fun EvalScreen(
    vm: AcademicsViewModel,
    authVm: AuthViewModel,
    onLogin: () -> Unit,
    onBack: () -> Unit,
) {
    val ui by vm.eval.collectAsState()
    val authUi by authVm.ui.collectAsState()
    val detail by vm.evalDetail.collectAsState()
    // 明细弹窗从底部滑入/滑出，收起动画跑完再清 VM 里的数据。
    var detailShow by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.onEvalEnter() }
    LaunchedEffect(authUi.loggedIn, authUi.restoring) {
        if (!authUi.restoring && authUi.loggedIn) vm.onEvalEnter()
    }

    if (detail.key != null) {
        EvalDetailDialog(
            state = detail,
            show = detailShow,
            onDismiss = { detailShow = false },
            onDismissed = { vm.clearEvalDetail() },
        )
    }

    val data = ui.data
    when {
        data != null -> EvalContent(
            ui = ui,
            data = data,
            onRefresh = { vm.refreshEval() },
            onBack = onBack,
            onOpen = { task ->
                detailShow = true
                vm.loadEvalDetail(task)
            },
        )

        authUi.restoring || authUi.autoLoggingIn -> AcademicLoadingPage("教评", onBack)

        !authUi.loggedIn -> AcademicStatePage("教评", onBack) {
            AcademicLoginPrompt(
                icon = Icons.Outlined.RateReview,
                title = "登录后查看教评",
                body = "登录校园统一身份认证后，会从教务系统读取每学期的结课评价任务与已提交的评价明细。",
                error = ui.error,
                onLogin = onLogin,
            )
        }

        ui.loading || ui.error == null -> AcademicLoadingPage("教评", onBack)

        else -> AcademicErrorPage(
            title = "教评",
            heading = "教评加载失败",
            message = ui.error ?: "结课评价加载失败，请稍后重试。",
            onBack = onBack,
            onRefresh = { vm.refreshEval() },
        )
    }
}

private val EvalTabTitles = listOf("本学期", "往期")
private val EvalTabsAreaHeight = 50.dp
// 胶囊是悬浮层，内容需要为它让位；这里在课表/体育馆的标准留白之上再留一段
// 呼吸空间，避免第一张卡片贴着切换按钮。
private val EvalContentTopSpacer = WyuLargeTitleHeight + EvalTabsAreaHeight + 18.dp

/** 悬浮在顶栏下方的长条切换按钮，样式与课表 / 体育馆的 tab 完全一致。 */
@Composable
private fun EvalTabsOverlay(
    pagerState: PagerState,
    collapsedFraction: State<Float>,
    onSelect: (Int) -> Unit,
) {
    // 滑块跟分页器的连续位置走，左右滑动时与页面同步，而不是等翻页才跳过去。
    val selectionFraction = remember(pagerState) {
        { pagerState.currentPage + pagerState.currentPageOffsetFraction }
    }
    val boost = LocalWyuCollapseBoost.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = rememberWyuStatusBarTopInset())
            .padding(top = 62.dp, start = 16.dp, end = 16.dp),
    ) {
        WyuFloatingTabs(
            options = EvalTabTitles,
            selectedIndex = pagerState.currentPage,
            onSelect = onSelect,
            selectionFraction = selectionFraction,
            lightThumb = true,
            modifier = Modifier.graphicsLayer {
                val collapsed = (collapsedFraction.value + boost()).coerceIn(0f, 1f)
                translationY = WyuLargeTitleHeight.toPx() * (1f - collapsed)
            },
        )
    }
}

@Composable
private fun EvalContent(
    ui: EvalUiState,
    data: EvalData,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onOpen: (EvalTask) -> Unit,
) {
    // 与课表一致：两页各自持有滚动状态，折叠进度按分页器的连续位置混合。
    val pagerState = rememberPagerState(pageCount = { 2 })
    val pagerSwipeModifier = rememberWyuPagerSwipeModifier(pagerState)
    val currentListState = rememberLazyListState()
    val pastListState = rememberLazyListState()
    val currentFraction = rememberWyuCollapseFraction(currentListState)
    val pastFraction = rememberWyuCollapseFraction(pastListState)
    val collapseFraction = rememberWyuPagerCollapseFraction(
        pagerState = pagerState,
        firstFraction = currentFraction,
        secondFraction = pastFraction,
    )
    val scope = rememberCoroutineScope()
    // 未评价的课程教务没有开放提交入口，点开只做说明，不去请求明细。
    var blocked by remember { mutableStateOf<EvalTask?>(null) }
    var blockedShow by remember { mutableStateOf(false) }
    var openTermCode by rememberSaveable { mutableStateOf<String?>(null) }
    var termSheetVisible by remember { mutableStateOf(false) }
    val openTerm = openTermCode?.let { code -> data.terms.firstOrNull { it.code == code } }

    blocked?.let { task ->
        EvalSubmitBlockedDialog(
            task = task,
            show = blockedShow,
            onDismiss = { blockedShow = false },
            onDismissed = { blocked = null },
        )
    }

    val openTask: (EvalTask) -> Unit = { task ->
        if (task.pjdm != null) {
            onOpen(task)
        } else {
            blocked = task
            blockedShow = true
        }
    }

    WyuPageScaffold(
        progress = { collapseFraction.value },
        maskCollapseHeight = WyuLargeTitleHeight,
        maskExtension = 34.dp,
        overlay = {
            EvalTabsOverlay(
                pagerState = pagerState,
                collapsedFraction = collapseFraction,
                onSelect = { index ->
                    if (index != pagerState.currentPage) {
                        scope.launch {
                            pagerState.animateScrollToPage(
                                page = index,
                                animationSpec = tween(380, easing = WyuTabEasing),
                            )
                        }
                    }
                },
            )
        },
        topBar = {
            WyuActionBar(
                title = "教评",
                collapsedFraction = { collapseFraction.value },
                navigationIcon = {
                    WyuTopBarIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        onClick = onBack,
                    )
                },
                actions = {
                    WyuTopBarIconButton(
                        icon = Icons.Filled.Refresh,
                        contentDescription = "刷新",
                        onClick = onRefresh,
                        enabled = !ui.refreshing,
                    )
                },
            )
        },
    ) { padding ->
        val listTopInset = padding.calculateTopPadding() - WyuLargeTitleHeight
        val listBottomInset = padding.calculateBottomPadding() + 28.dp
        Box(Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize().then(pagerSwipeModifier),
                beyondViewportPageCount = 1,
                userScrollEnabled = false,
            ) { page ->
                EvalPage(
                    page = page,
                    data = data,
                    listState = if (page == 0) currentListState else pastListState,
                    topInset = listTopInset,
                    bottomInset = listBottomInset,
                    onOpen = openTask,
                    onOpenTerm = { term ->
                        openTermCode = term.code
                        termSheetVisible = true
                    },
                )
            }
        }
    }

    openTerm?.let { term ->
        EvalTermSheet(
            term = term,
            visible = termSheetVisible,
            onDismiss = { termSheetVisible = false },
            onOpenTask = openTask,
        )
    }
}

@Composable
private fun EvalPage(
    page: Int,
    data: EvalData,
    listState: LazyListState,
    topInset: Dp,
    bottomInset: Dp,
    onOpen: (EvalTask) -> Unit,
    onOpenTerm: (EvalTerm) -> Unit,
) {
    // 第一页只看当前学期；其余学期归到「往期」，每个学期以卡片入口进入详情 sheet。
    val currentCode = remember { ScheduleTerm.currentCode() }
    val currentTerm = remember(data, currentCode) {
        data.terms.firstOrNull { it.code == currentCode }
    }
    val pastTerms = remember(data, currentCode) {
        data.terms.filter { it.code != currentCode }.sortedByDescending { it.code }
    }
    // 往期不再用学期 chip + 内联列表：每个学期本身是一张可点的卡片，点击在
    // BottomSheet 中查看该学期的课程评价子项；滚动状态由往期页自己持有。

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = topInset,
            bottom = bottomInset,
        ),
    ) {
        // 给悬浮在顶栏下方的切换按钮让出位置，并留出与内容的呼吸空间。
        item(key = "tabs-spacer") {
            Spacer(Modifier.height(EvalContentTopSpacer))
        }

        if (page == 0) {
            val tasks = currentTerm?.tasks.orEmpty()
            if (tasks.isEmpty()) {
                item(key = "current-empty") {
                    EvalEmptyCard(
                        title = "暂无教评",
                        body = "当前学期（${termDisplayName(currentCode)}）教务还没有发布结课评价任务，" +
                            "发布后会显示在这里。可切到「往期」查看历史评价。",
                    )
                }
            } else {
                item(key = "current-head") {
                    EvalTermHeader(
                        title = "本学期 · ${termDisplayName(currentCode)}",
                        tasks = tasks,
                    )
                }
                items(tasks, key = { "current-${it.key}" }) { task ->
                    EvalTaskCard(task = task, onClick = { onOpen(task) })
                    Spacer(Modifier.height(10.dp))
                }
            }
        } else {
            if (pastTerms.isEmpty()) {
                item(key = "past-empty") {
                    EvalEmptyCard(
                        title = "暂无往期教评",
                        body = "没有查询到往期学期的结课评价记录。",
                    )
                }
            } else {
                item(key = "past-terms-title") {
                    SectionTitle(text = "往期学期", trailing = "${pastTerms.size} 个")
                    Spacer(Modifier.height(10.dp))
                }
                items(pastTerms, key = { "past-term-${it.code}" }) { term ->
                    EvalTermCard(term = term, onClick = { onOpenTerm(term) })
                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        item(key = "note") {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "结课评价由教务系统发布，评价内容与得分以教务为准。教务当前未开放学生端提交评价的入口，" +
                    "因此这里只能查看已提交的评价明细。",
                style = WyuType.footnote2,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}

/** 往期的一个学期就是一张入口卡片；课程与评价明细在点击后的 sheet 里。 */
@Composable
private fun EvalTermCard(term: EvalTerm, onClick: () -> Unit) {
    val total = term.tasks.size
    val done = term.tasks.count { it.pjdm != null }
    val primary = WyuColorScheme.current.primary
    val complete = total > 0 && done == total
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = WyuCardCornerRadius,
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = term.name,
                    style = WyuType.headline2,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (total == 0) "暂无评价任务" else "共 $total 门课程 · 已评价 $done 门",
                    style = WyuType.footnote1,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.width(10.dp))
            if (total > 0) {
                Box(
                    modifier = Modifier
                        .clip(rememberWyuSquircle(10.dp))
                        .background(
                            if (complete) primary.copy(alpha = 0.12f)
                            else WyuColorScheme.current.onSurfaceVariantSummary.copy(alpha = 0.12f),
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (complete) "全部已评价" else "$done/$total 已评价",
                        style = WyuType.footnote2.copy(fontSize = 11.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = if (complete) primary else WyuColorScheme.current.onSurfaceVariantSummary,
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = WyuColorScheme.current.onSurfaceVariantSummary,
            )
        }
    }
}

/**
 * 往期学期详情 BottomSheet：顶部是学期统计，下面逐门课展示评价子项。
 * 课程仍然复用 [EvalTaskCard]；已评价的点开继续加载逐题得分/意见，未开放的
 * 保留原有说明。sheet 外壳遵循项目当前的不透明纯色内容 + 原玻璃工具栏约定。
 */
@Composable
private fun EvalTermSheet(
    term: EvalTerm,
    visible: Boolean,
    onDismiss: () -> Unit,
    onOpenTask: (EvalTask) -> Unit,
) {
    val listState = rememberLazyListState()
    val edgeProgress = rememberGlasmioHeaderScrollEdge(listState)
    val sheetState = rememberGlasmioSheetState(
        skipPartiallyExpanded = false,
        initialValue = GlasmioSheetValue.Medium,
    )
    val originalGlassAppearance = LocalGlassAppearance.current
    // 顶栏与外部一致使用原玻璃 appearance（透明玻璃、随主题），
    // 内容区按钮由 LocalWyuSolidButtons 固定为纯色玻璃。
    val sheetGlassAppearance = originalGlassAppearance
    val done = term.tasks.count { it.pjdm != null }
    CompositionLocalProvider(
        LocalGlasmioSheetOpaqueBackground provides true,
        LocalGlassAppearance provides sheetGlassAppearance,
    ) {
        GlasmioBottomSheet(
            visible = visible,
            skipPartiallyExpanded = false,
            sheetState = sheetState,
            onDismissRequest = onDismiss,
            backdrop = LocalWyuWindowLayerBackdrop.current ?: LocalBlurBackdrop.current,
            topBarBlurProgress = edgeProgress,
            topBar = {
                CompositionLocalProvider(LocalGlassAppearance provides sheetGlassAppearance) {
                    GlasmioSheetTopToolbar(
                        title = term.name,
                        actions = {
                            GlasmioSheetToolbarButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "关闭",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                    )
                }
            },
        ) {
            val wyuSheetBackdrop = LocalControlLensBackdrop.current ?: LocalGlassBackdrop.current
            CompositionLocalProvider(
                LocalWyuSheetPureCards provides true,
                LocalGlassBackdrop provides wyuSheetBackdrop,
                LocalBlurBackdrop provides wyuSheetBackdrop,
                LocalWyuCardGlassBackdrop provides null,
                                LocalGlassAppearance provides originalGlassAppearance,
            ) {
                val sheetPadding = LocalGlasmioSheetContentPadding.current
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = sheetPadding.calculateTopPadding() + 8.dp,
                        bottom = sheetPadding.calculateBottomPadding() + 28.dp,
                    ),
                ) {
                    item(key = "sheet-term-summary") {
                        Text(
                            text = if (term.tasks.isEmpty()) "暂无评价任务"
                            else "共 ${term.tasks.size} 门课程 · 已评价 $done 门 · 点击课程查看评价明细",
                            style = WyuType.footnote1,
                            color = WyuColorScheme.current.onSurfaceVariantSummary,
                            modifier = Modifier.padding(start = 12.dp, bottom = 10.dp),
                        )
                    }
                    if (term.tasks.isEmpty()) {
                        item(key = "sheet-term-empty") {
                            EvalEmptyCard(
                                title = "暂无教评",
                                body = "这个学期没有查询到结课评价任务记录。",
                            )
                        }
                    } else {
                        items(term.tasks, key = { "sheet-${term.code}-${it.key}" }) { task ->
                            EvalTaskCard(task = task, onClick = { onOpenTask(task) })
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EvalTermHeader(title: String, tasks: List<EvalTask>) {
    val done = tasks.count { it.pjdm != null }
    // 列表 16dp 页边距 + 12dp，和顶栏大标题对齐。
    Column(modifier = Modifier.padding(start = 12.dp, bottom = 10.dp)) {
        Text(
            text = title,
            style = WyuType.footnote1,
            fontWeight = FontWeight.SemiBold,
            color = WyuColorScheme.current.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (done == tasks.size) {
                "共 ${tasks.size} 门课程 · 全部已评价 · 点开可看明细"
            } else {
                "共 ${tasks.size} 门课程 · 已评价 $done 门 · 点开可看明细"
            },
            style = WyuType.footnote2,
            color = WyuColorScheme.current.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun EvalEmptyCard(title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = WyuCardCornerRadius,
        insideMargin = PaddingValues(24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = WyuType.headline2,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            AcademicBody(body)
        }
    }
}

@Composable
private fun EvalTaskCard(task: EvalTask, onClick: () -> Unit) {
    val primary = WyuColorScheme.current.primary
    val evaluated = task.pjdm != null
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = WyuCardCornerRadius,
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.courseName,
                    style = WyuType.headline2,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = listOfNotNull(task.teacher, task.session).joinToString(" · "),
                    style = WyuType.footnote1,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                task.closeDate?.let { date ->
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "结课 $date",
                        style = WyuType.footnote2,
                        color = WyuColorScheme.current.onSurfaceVariantSummary,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .clip(rememberWyuSquircle(10.dp))
                    .background(
                        if (evaluated) {
                            primary.copy(alpha = 0.12f)
                        } else {
                            WyuColorScheme.current.onSurfaceVariantSummary.copy(alpha = 0.12f)
                        },
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (evaluated) "已评价" else "未开放",
                    style = WyuType.footnote2.copy(fontSize = 11.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = if (evaluated) primary else WyuColorScheme.current.onSurfaceVariantSummary,
                )
            }
        }
    }
}

/**
 * 未评价的课程教务没有给提交入口（结课评价页的按钮生成逻辑只输出「已评价」或
 * 「不能评价」），这里把原因说清楚，避免用户以为点不动是 App 的问题。
 */
@Composable
private fun EvalSubmitBlockedDialog(
    task: EvalTask,
    show: Boolean,
    onDismiss: () -> Unit,
    onDismissed: () -> Unit,
) {
    AcademicDetailDialog(
        show = show,
        title = task.courseName,
        subtitle = listOfNotNull(task.teacher, task.session, task.termName).joinToString(" · "),
        onDismiss = onDismiss,
        onDismissed = onDismissed,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "状态",
                style = WyuType.footnote1,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "教务未开放提交入口",
                style = WyuType.footnote1,
                fontWeight = FontWeight.SemiBold,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.height(12.dp))
        AcademicBody(
            "这门课在教务系统里没有生成评价问卷，结课评价页面显示「未安排评价时间」，" +
                "列表里也只会给已提交的评价提供查看入口。所以这里看不到、也无法代交评价。",
        )
        Spacer(Modifier.height(8.dp))
        AcademicBody(
            "需要评价时请到教务系统网页端确认本学期是否已发布评价任务。",
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun EvalDetailDialog(
    state: EvalDetailState,
    show: Boolean,
    onDismiss: () -> Unit,
    onDismissed: () -> Unit,
) {
    val detail = state.detail
    AcademicDetailDialog(
        show = show,
        title = detail?.task?.courseName ?: "评价明细",
        subtitle = detail?.let { parsed ->
            listOfNotNull(
                parsed.task.teacher,
                parsed.task.session,
                parsed.task.termName,
            ).joinToString(" · ")
        },
        onDismiss = onDismiss,
        onDismissed = onDismissed,
    ) {
        when {
            state.loading || (detail == null && state.error == null) -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            }

            detail == null -> AcademicBody(state.error ?: "没有拿到评价明细。", error = true)

            else -> EvalDetailBody(detail)
        }
    }
}

@Composable
private fun EvalDetailBody(detail: EvalDetail) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "评价得分",
                style = WyuType.footnote1,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = detail.total ?: "—",
                style = WyuType.title2,
                fontWeight = FontWeight.SemiBold,
                color = WyuColorScheme.current.primary,
            )
        }
        if (detail.answers.isEmpty()) {
            Spacer(Modifier.height(12.dp))
            AcademicBody("这门课没有评价题目记录。")
            return@Column
        }
        Spacer(Modifier.height(6.dp))
        detail.answers.forEachIndexed { index, answer ->
            Spacer(Modifier.height(10.dp))
            Row {
                Text(
                    text = "${index + 1}.",
                    style = WyuType.footnote2,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                    modifier = Modifier.width(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = answer.question,
                        style = WyuType.footnote1,
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = answer.answer?.let { "答案 $it" } ?: "—",
                            style = WyuType.footnote2,
                            color = WyuColorScheme.current.primary,
                        )
                        answer.score?.let { weight ->
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "分值 $weight",
                                style = WyuType.footnote2,
                                color = WyuColorScheme.current.onSurfaceVariantSummary,
                            )
                        }
                    }
                    answer.feedback?.takeIf { it.isNotBlank() }?.let { feedback ->
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "意见：$feedback",
                            style = WyuType.footnote2,
                            color = WyuColorScheme.current.onSurfaceVariantSummary,
                            textAlign = TextAlign.Start,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
