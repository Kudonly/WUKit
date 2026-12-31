package com.wyutools.app.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wyutools.app.auth.AuthViewModel
import com.wyutools.app.plan.PlanCourse
import com.wyutools.app.plan.PlanTerm
import com.wyutools.app.plan.StudyPlanData
import com.wyutools.app.plan.StudyPlanUiState
import com.wyutools.app.plan.StudyPlanViewModel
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
import java.util.Locale

/**
 * 培养方案：按教务「学习计划」的适用对象匹配当前专业，再按学期列出课程。
 */
@Composable
fun PlanScreen(
    vm: StudyPlanViewModel,
    authVm: AuthViewModel,
    onLogin: () -> Unit,
    onBack: () -> Unit,
) {
    val ui by vm.ui.collectAsState()
    val authUi by authVm.ui.collectAsState()

    LaunchedEffect(Unit) {
        vm.onEnter()
    }
    LaunchedEffect(authUi.loggedIn, authUi.restoring) {
        if (!authUi.restoring && authUi.loggedIn) vm.onEnter()
    }

    val data = ui.data
    when {
        !authUi.loggedIn &&
            !authUi.restoring &&
            !authUi.autoLoggingIn &&
            !authUi.loggingOut -> AcademicStatePage("培养方案", onBack) {
            AcademicLoginPrompt(
                icon = Icons.Outlined.MenuBook,
                title = "登录后查看培养方案",
                body = "登录校园统一身份认证后，会按你的专业匹配教务学习计划，并按学期列出需要学习的课程。",
                error = ui.error,
                onLogin = onLogin,
            )
        }

        data != null -> PlanContent(
            ui = ui,
            data = data,
            onRefresh = { vm.refresh() },
            onBack = onBack,
        )

        authUi.restoring || authUi.autoLoggingIn || authUi.loggingOut ->
            AcademicLoadingPage("培养方案", onBack)

        ui.loading || ui.error == null -> AcademicLoadingPage("培养方案", onBack)

        else -> AcademicErrorPage(
            title = "培养方案",
            heading = "培养方案加载失败",
            message = ui.error ?: "培养方案加载失败，请稍后重试。",
            onBack = onBack,
            onRefresh = { vm.refresh() },
            onRetry = { vm.refresh() },
        )
    }
}

@Composable
private fun PlanContent(
    ui: StudyPlanUiState,
    data: StudyPlanData,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    val listState = rememberLazyListState()
    val fraction = rememberWyuCollapseFraction(listState)
    var openTermCode by rememberSaveable { mutableStateOf("") }
    var termSheetVisible by remember { mutableStateOf(false) }
    val openTerm = data.terms.firstOrNull { it.code == openTermCode }

    WyuPageScaffold(
        progress = { fraction.value },
        maskCollapseHeight = WyuLargeTitleHeight,
        topBar = {
            WyuActionBar(
                title = "培养方案",
                collapsedFraction = { fraction.value },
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
                        enabled = !ui.refreshing && !ui.loading,
                    )
                },
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 28.dp,
            ),
        ) {
            item(key = "plan-header") {
                PlanHeaderCard(data)
                Spacer(Modifier.height(14.dp))
            }
            item(key = "plan-terms-title") {
                SectionTitle(
                    text = "学期课程",
                    trailing = "${data.terms.size} 个学期 · ${data.allCourses.size} 门",
                )
                Spacer(Modifier.height(10.dp))
            }
            items(data.terms, key = { "plan-term-${it.code}" }) { term ->
                PlanTermCard(
                    term = term,
                    onClick = {
                        openTermCode = term.code
                        termSheetVisible = true
                    },
                )
                Spacer(Modifier.height(10.dp))
            }
            item(key = "plan-footer") {
                Text(
                    text = buildString {
                        if (data.fetchedAt > 0) append(updatedStampLabel(data.fetchedAt))
                        append(
                            "按教务学习计划「适用对象」匹配 · 共 " +
                                "${data.allCourses.size} 门课程",
                        )
                    },
                    style = WyuType.footnote2,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
    }

    openTerm?.let { term ->
        PlanTermSheet(
            term = term,
            visible = termSheetVisible,
            onDismiss = { termSheetVisible = false },
        )
    }
}

/** 培养方案的一个学期入口卡片：课程数与学分概览，点开查看该学期详细课程。 */
@Composable
private fun PlanTermCard(term: PlanTerm, onClick: () -> Unit) {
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
                    text = "共 ${term.courses.size} 门课程 · ${formatCredit(term.totalCredit)} 学分",
                    style = WyuType.footnote1,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.width(10.dp))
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
 * 学期课程详情 BottomSheet：一门课一张独立卡片，遵循项目当前的不透明
 * 纯色内容 + 原玻璃工具栏约定。
 */
@Composable
private fun PlanTermSheet(
    term: PlanTerm,
    visible: Boolean,
    onDismiss: () -> Unit,
) {
    val listState = rememberLazyListState()
    val edgeProgress = rememberGlasmioHeaderScrollEdge(listState)
    val sheetState = rememberGlasmioSheetState(
        skipPartiallyExpanded = false,
        initialValue = GlasmioSheetValue.Medium,
    )
    val originalGlassAppearance = LocalGlassAppearance.current
    val sheetGlassAppearance = originalGlassAppearance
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
                            text = "${term.courses.size} 门课程 · ${formatCredit(term.totalCredit)} 学分",
                            style = WyuType.footnote1,
                            color = WyuColorScheme.current.onSurfaceVariantSummary,
                            modifier = Modifier.padding(start = 12.dp, bottom = 10.dp),
                        )
                    }
                    itemsIndexed(
                        items = term.courses,
                        key = { index, course -> "sheet-plan-${term.code}-$index-${course.code ?: course.name}" },
                    ) { _, course ->
                        PlanCourseCard(course)
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanHeaderCard(data: StudyPlanData) {
    val plan = data.plan
    val primary = WyuColorScheme.current.primary
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = WyuCardCornerRadius,
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text(
            text = listOfNotNull(
                plan.grade?.let { "${it}级" },
                plan.typeName ?: "培养方案",
            ).joinToString(" "),
            style = WyuType.headline2,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!plan.target.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "适用对象：${plan.target}",
                style = WyuType.footnote1,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )
        }
        if (!plan.direction.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "计划方向：${plan.direction}",
                style = WyuType.footnote1,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            PlanStat(
                value = formatCredit(data.totalCredit),
                label = "计划学分",
                color = primary,
                modifier = Modifier.weight(1f),
            )
            PlanStat(
                value = data.allCourses.size.toString(),
                label = "课程",
                modifier = Modifier.weight(1f),
            )
            PlanStat(
                value = data.terms.size.toString(),
                label = "学期",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PlanStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    color: Color = WyuColorScheme.current.onSurface,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = WyuType.title2.copy(fontSize = 20.sp),
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = WyuType.footnote2,
            color = WyuColorScheme.current.onSurfaceVariantSummary,
            maxLines = 1,
        )
    }
}

@Composable
private fun PlanCourseCard(course: PlanCourse) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = WyuCardCornerRadius,
        insideMargin = PaddingValues(0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = course.name,
                    style = WyuType.body1,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = buildList {
                    course.code?.let { add(it) }
                    course.category?.let { add(it) }
                    course.assessment?.let { add(it) }
                }.joinToString(" · ")
                if (subtitle.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = WyuType.footnote2,
                        color = WyuColorScheme.current.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = course.credit?.let { "${formatCredit(it)} 学分" } ?: "—",
                    style = WyuType.title2.copy(fontSize = 18.sp),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                course.studyMode?.let { mode ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = mode,
                        style = WyuType.footnote2,
                        color = if (mode.contains("必修")) {
                            WyuColorScheme.current.primary
                        } else {
                            WyuColorScheme.current.onSurfaceVariantSummary
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun formatCredit(value: Double): String =
    if (value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
