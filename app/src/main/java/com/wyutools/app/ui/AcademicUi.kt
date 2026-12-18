package com.wyutools.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
// Uses the shared Button from WyuGlass.kt so the haptic tick and glass
// surface style apply here too.
import androidx.compose.material3.Text
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableAction
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableConfiguration
import io.github.neoruaa.glasmio.scaffold.GlasmioContentUnavailableView

/**
 * 成绩 / 绩点 / 体测 / 教评四个页面共用的外壳与小控件。
 *
 * 它们都挂在同一个「教务数据」体系下面，所以加载中、未登录、加载失败这三种
 * 状态长得一模一样，做成公共件比复制四份更省事，也保证以后只改一处。
 */
@Composable
internal fun AcademicStatePage(
    title: String,
    onBack: () -> Unit,
    showRefresh: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    WyuPageScaffold(
        progress = { 0f },
        maskCollapseHeight = WyuLargeTitleHeight,
        topBar = {
            WyuActionBar(
                title = title,
                collapsedFraction = { 0f },
                navigationIcon = {
                    WyuTopBarIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        onClick = onBack,
                    )
                },
                actions = {
                    if (showRefresh && onRefresh != null) {
                        WyuTopBarIconButton(
                            icon = Icons.Filled.Refresh,
                            contentDescription = "刷新",
                            onClick = onRefresh,
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

@Composable
internal fun AcademicBody(text: String, error: Boolean = false) {
    Text(
        text = text,
        style = WyuType.body2,
        color = if (error) {
            WyuColorScheme.current.error
        } else {
            WyuColorScheme.current.onSurfaceVariantSummary
        },
        textAlign = TextAlign.Center,
    )
}

/**
 * 统一的不可用状态（错误 / 空态）：图形、标题、说明全部交给
 * [GlasmioContentUnavailableView]，可选的行动按钮走它的 `button` 槽。
 */
@Composable
internal fun AcademicUnavailable(
    title: String,
    message: String,
    systemName: String = "icloud.slash",
    modifier: Modifier = Modifier,
    action: Pair<String, () -> Unit>? = null,
) {
    val config = GlasmioContentUnavailableConfiguration(
        title,
        message,
        systemName,
        null,
        action?.let { GlasmioContentUnavailableAction(it.first, it.second) },
        null,
        false,
    )
    GlasmioContentUnavailableView(
        configuration = config,
        modifier = modifier,
    )
}

/** 加载中：四页同一个「顶栏 + 返回 + 转圈」页。 */
@Composable
internal fun AcademicLoadingPage(title: String, onBack: () -> Unit) {
    AcademicStatePage(title, onBack) {
        GlasmioContentUnavailableView(GlasmioContentUnavailableConfiguration.loading())
    }
}

/**
 * 加载失败：图标 + 标题 + 错误文案，可选顶栏刷新与「重试」。
 *
 * 四个页面原来各写一遍这段（连 20dp/8dp 的间距都一样），现在只有文案是各自
 * 的。[onRefresh] 出现在顶栏，[onRetry] 出现在正文。
 */
@Composable
internal fun AcademicErrorPage(
    title: String,
    heading: String,
    message: String,
    onBack: () -> Unit,
    onRefresh: (() -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
) {
    AcademicStatePage(
        title = title,
        onBack = onBack,
        showRefresh = onRefresh != null,
        onRefresh = onRefresh,
    ) {
        AcademicUnavailable(
            title = heading,
            message = message,
            modifier = Modifier.fillMaxWidth(),
            action = onRetry?.let { "重试" to it },
        )
    }
}

/** 未登录时四页通用的引导块。 */
@Composable
internal fun AcademicLoginPrompt(
    icon: ImageVector,
    title: String,
    body: String,
    error: String?,
    onLogin: () -> Unit,
) {
    AcademicUnavailable(
        title = title,
        message = body,
        systemName = icon.systemName,
        modifier = Modifier.fillMaxWidth(),
    )
    if (error != null) {
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(rememberWyuSquircle(16.dp))
                .background(WyuColorScheme.current.errorContainer.copy(alpha = 0.55f))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                text = error,
                style = WyuType.footnote1,
                color = WyuColorScheme.current.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    Spacer(Modifier.height(28.dp))
    Button(
        onClick = onLogin,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColorsPrimary(),
    ) {
        Text(text = "登录统一身份认证", fontWeight = FontWeight.SemiBold)
    }
}

/** 学期选择：横向滚动的胶囊，最新的排在前面由调用方决定顺序。 */
@Composable
internal fun TermChips(
    terms: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(end = 4.dp),
    ) {
        items(terms, key = { it.first }) { (code, label) ->
            ActionChip(
                text = label,
                onClick = { onSelect(code) },
                primary = code == selected,
                consumeDrag = false,
            )
        }
    }
}

/**
 * 二级详情弹窗：分析单、体测子项、评价明细都住在这里。
 *
 * 和电费、作息、健身房那些工具共用 [WyuOverlayDialog]，从底部弹上来，
 * 玻璃卡片、圆角、进出动画完全一致。
 */
@Composable
internal fun AcademicDetailDialog(
    show: Boolean,
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    onDismissed: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    WyuOverlayDialog(
        show = show,
        title = title,
        summary = subtitle,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissed,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp),
            content = content,
        )
    }
}
