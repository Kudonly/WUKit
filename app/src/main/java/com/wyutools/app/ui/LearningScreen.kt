package com.wyutools.app.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wyutools.app.auth.AuthViewModel
import com.wyutools.app.learning.LearningBlock
import com.wyutools.app.learning.LearningData
import com.wyutools.app.learning.LearningUiState
import com.wyutools.app.learning.LearningViewModel

/**
 * 学习情况：移植教务移动端「学习情况」页面，展示各培养计划的学分要求、
 * 已获得进度与圆环百分比，并支持「重新计算」。
 */
@Composable
fun LearningScreen(
    vm: LearningViewModel,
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
            !authUi.loggingOut -> AcademicStatePage("学习情况", onBack) {
            AcademicLoginPrompt(
                icon = Icons.AutoMirrored.Outlined.ShowChart,
                title = "登录后查看学习情况",
                body = "登录校园统一身份认证后，可查看各培养计划的学分要求与已获得进度，并重新计算。",
                error = ui.error,
                onLogin = onLogin,
            )
        }

        data != null -> LearningContent(
            ui = ui,
            data = data,
            onRefresh = { vm.refresh() },
            onRecalculate = { vm.recalculate() },
            onBack = onBack,
        )

        authUi.restoring || authUi.autoLoggingIn || authUi.loggingOut ->
            AcademicLoadingPage("学习情况", onBack)

        ui.loading || ui.error == null -> AcademicLoadingPage("学习情况", onBack)

        else -> AcademicErrorPage(
            title = "学习情况",
            heading = "学习情况加载失败",
            message = ui.error ?: "学习情况加载失败，请稍后重试。",
            onBack = onBack,
            onRefresh = { vm.refresh() },
            onRetry = { vm.refresh() },
        )
    }
}

@Composable
private fun LearningContent(
    ui: LearningUiState,
    data: LearningData,
    onRefresh: () -> Unit,
    onRecalculate: () -> Unit,
    onBack: () -> Unit,
) {
    val listState = rememberLazyListState()
    val fraction = rememberWyuCollapseFraction(listState)
    val statTime = data.statTime

    WyuPageScaffold(
        progress = { fraction.value },
        maskCollapseHeight = WyuLargeTitleHeight,
        topBar = {
            WyuActionBar(
                title = "学习情况",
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
                        enabled = !ui.refreshing && !ui.loading && !ui.recalculating,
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
            if (!data.isEmpty) {
                if (statTime != null) {
                    item(key = "learning-header") {
                        Text(
                            text = "统计时间：$statTime",
                            style = WyuType.footnote1,
                            color = WyuColorScheme.current.onSurfaceVariantSummary,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                }
                data.blocks.forEachIndexed { blockIndex, block ->
                    item(key = "learning-block-header-$blockIndex-${block.major}") {
                        LearningBlockHeader(block, topPadding = if (blockIndex == 0) 0.dp else 6.dp)
                    }
                    if (block.requirements.isEmpty()) {
                        item(key = "learning-block-empty-$blockIndex-${block.major}") {
                            LearningEmptyRequirementCard()
                            Spacer(Modifier.height(10.dp))
                        }
                    } else {
                        itemsIndexed(
                            items = block.requirements,
                            key = { reqIndex, req ->
                                "learning-req-$blockIndex-$reqIndex-${req.name}"
                            },
                        ) { _, requirement ->
                            LearningRequirementCard(requirement)
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            } else {
                item(key = "learning-empty") {
                    LearningEmptyCard()
                    Spacer(Modifier.height(10.dp))
                }
            }

            if (ui.error != null) {
                item(key = "learning-error") {
                    Text(
                        text = ui.error,
                        style = WyuType.footnote1,
                        color = WyuColorScheme.current.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }

            item(key = "learning-recalc") {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onRecalculate,
                    enabled = !ui.recalculating,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (ui.recalculating) "正在计算…" else "重新计算",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun LearningEmptyCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = WyuCardCornerRadius,
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 26.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ShowChart,
                contentDescription = null,
                modifier = Modifier.size(38.dp),
                tint = WyuColorScheme.current.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "请重新计算",
                style = WyuType.body1,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun LearningBlockHeader(block: LearningBlock, topPadding: Dp = 0.dp) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = topPadding, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.School,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = WyuColorScheme.current.primary,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = block.major.ifBlank { "当前专业" },
            style = WyuType.headline2,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        block.planType?.let { planType ->
            Spacer(Modifier.width(8.dp))
            Text(
                text = planType,
                style = WyuType.footnote2,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LearningEmptyRequirementCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = WyuCardCornerRadius,
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text(
            text = "暂无学分要求",
            style = WyuType.footnote1,
            color = WyuColorScheme.current.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun LearningRequirementCard(requirement: com.wyutools.app.learning.LearningRequirement) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = WyuCardCornerRadius,
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = requirement.name,
                    style = WyuType.body1,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "已获得：",
                        style = WyuType.footnote1,
                        color = WyuColorScheme.current.onSurfaceVariantSummary,
                    )
                    Text(
                        text = requirement.earned.ifBlank { "—" },
                        style = WyuType.footnote1,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            LearningRing(
                percent = requirement.percent,
                label = requirement.percentLabel,
            )
        }
    }
}

@Composable
private fun LearningRing(percent: Float, label: String) {
    val scheme = WyuColorScheme.current
    val completed = percent >= 100f
    val active = if (completed) Color(0xFF07A660) else scheme.primary
    val track = scheme.surfaceContainerHigh
    Box(modifier = Modifier.size(58.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 5.dp.toPx()
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            if (percent > 0f) {
                drawArc(
                    color = active,
                    startAngle = -90f,
                    sweepAngle = 360f * (percent / 100f).coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        Text(
            text = label,
            style = WyuType.footnote2,
            fontWeight = FontWeight.SemiBold,
            color = if (completed) Color(0xFF07A660) else scheme.onSurface,
            maxLines = 1,
        )
    }
}
