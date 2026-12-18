package com.wyutools.app.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wyutools.app.academics.PhysicalGroup
import com.wyutools.app.academics.PhysicalItem
import com.wyutools.app.academics.PhysicalTest
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalControlLensBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.rememberSheetBackdropRenderer
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioHeaderScrollEdge
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioSheetValue
import io.github.neoruaa.glasmio.ui.GlasmioSheetToolbarButton
import io.github.neoruaa.glasmio.ui.GlasmioSheetTopToolbar
import io.github.neoruaa.glasmio.ui.LocalGlasmioSheetContentPadding
import io.github.neoruaa.glasmio.ui.rememberGlasmioSheetState

/**
 * 体测子项 sheet：某一学年的总分、等级与各项成绩，以底部面板展示。
 *
 * 布局参照 iOS 版：顶部一张「总分 / 等级」双栏卡，下面按体测表的分组
 * （形态 / 肺活量 / 速度 / 耐力 / 柔韧 / 爆发力 / 力量 / 加分 / 视力）各一张卡，
 * 每行是「项目名 —— 成绩 + 得分 + 等级」。
 */
@Composable
internal fun PhysicalDetailSheet(
    test: PhysicalTest?,
    visible: Boolean,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val listState = rememberLazyListState()
    val edgeProgress = rememberGlasmioHeaderScrollEdge(listState)
    // 开 sheet 先停在半展开（约 50%）档，上滑再展开到全屏；键盘收起不回缩。
    val sheetState = rememberGlasmioSheetState(
        skipPartiallyExpanded = false,
        initialValue = GlasmioSheetValue.Medium,
    )
    // 与库内 largeBackground 同一阈值：展开进度过半后 sheet 背景转为不透明纯色，
    // 里面的体测卡片也同步回退为纯色玻璃；收回半展开档再恢复高斯玻璃。
    val sheetExpanded by remember(sheetState) {
        derivedStateOf { sheetState.expansionProgress > 0.5f }
    }
    GlasmioBottomSheet(
        visible = visible,
        skipPartiallyExpanded = false,
        sheetState = sheetState,
        onDismissRequest = onDismiss,
        backdrop = LocalWyuWindowLayerBackdrop.current ?: LocalBlurBackdrop.current,
        topBarBlurProgress = edgeProgress,
        topBar = {
            GlasmioSheetTopToolbar(
                title = "体测",
                actions = {
                    GlasmioSheetToolbarButton(
                        onClick = onRefresh,
                        enabled = !refreshing,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "刷新",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    GlasmioSheetToolbarButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "关闭",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
        },
    ) {
        if (test == null) return@GlasmioBottomSheet
        // sheet 是独立窗口，里面的按钮一律走纯色玻璃（含自定义壁纸）。
        CompositionLocalProvider(LocalWyuSolidButtons provides true) {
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
            item(key = "summary") {
                Text(
                    text = test.termName,
                    style = WyuType.footnote1,
                    fontWeight = FontWeight.Medium,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                    modifier = Modifier.padding(start = 12.dp, bottom = 10.dp),
                )
                PhysicalSummaryCard(test, forceSolidGlass = sheetExpanded)
                Spacer(Modifier.height(10.dp))
            }
            items(test.groups, key = { it.title }) { group ->
                PhysicalGroupCard(group, forceSolidGlass = sheetExpanded)
                Spacer(Modifier.height(10.dp))
            }
            test.remark?.takeIf { it.isNotBlank() }?.let { remark ->
                item(key = "remark") {
                    Text(
                        text = remark,
                        style = WyuType.footnote2,
                        color = WyuColorScheme.current.onSurfaceVariantSummary,
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
            item(key = "note") {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "数据来自教务系统，缓考、免测等特殊标记以教务处记录为准。",
                    style = WyuType.footnote2,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            }
        }
    }
}

/** 顶部双栏：总分（强调色）/ 等级。 */
@Composable
private fun PhysicalSummaryCard(test: PhysicalTest, forceSolidGlass: Boolean) {
    val primary = WyuColorScheme.current.primary
    val failing = test.total?.toDoubleOrNull()?.let { it < 60 } == true
    val totalTint = if (failing) WyuColorScheme.current.error else primary
    // 性能模式开启：背景取 sheet 自己导出的表面层，经高斯模糊低分辨率缓存
    // 再交给玻璃材质；关闭时 liveBackdrop=null，恢复原来的实时玻璃路径。
    val performanceMode by WyuAppearance.performanceMode.collectAsState()
    val cardBackdrop = if (performanceMode && !forceSolidGlass) {
        val sheetBackdrop = LocalControlLensBackdrop.current ?: LocalGlassBackdrop.current
        val cardBlur = rememberWyuDiffusionBlurDp()
        rememberSheetBackdropRenderer(sheetBackdrop, cardBlur)
    } else {
        null
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = WyuCardCornerRadius,
        samplePageContent = false,
        liveBackdrop = cardBackdrop,
        forceSolidGlass = forceSolidGlass,
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "总分",
                    style = WyuType.footnote2,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = test.total ?: "—",
                    style = WyuType.headline1.copy(fontSize = 32.sp),
                    fontWeight = WyuEmphasisWeight,
                    color = totalTint,
                    maxLines = 1,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "等级",
                    style = WyuType.footnote2,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = test.level?.takeIf { it.isNotBlank() } ?: "—",
                    style = WyuType.headline1.copy(fontSize = 32.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = if (failing) {
                        WyuColorScheme.current.error
                    } else {
                        WyuColorScheme.current.onSurface
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

/** 一个分组一张卡：蓝色组名 + 组内各项。 */
@Composable
private fun PhysicalGroupCard(group: PhysicalGroup, forceSolidGlass: Boolean) {
    val performanceMode by WyuAppearance.performanceMode.collectAsState()
    val cardBackdrop = if (performanceMode && !forceSolidGlass) {
        val sheetBackdrop = LocalControlLensBackdrop.current ?: LocalGlassBackdrop.current
        val cardBlur = rememberWyuDiffusionBlurDp()
        rememberSheetBackdropRenderer(sheetBackdrop, cardBlur)
    } else {
        null
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = WyuCardCornerRadius,
        samplePageContent = false,
        liveBackdrop = cardBackdrop,
        forceSolidGlass = forceSolidGlass,
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 15.dp),
    ) {
        Text(
            text = group.title,
            style = WyuType.footnote1,
            fontWeight = FontWeight.SemiBold,
            color = WyuColorScheme.current.primary,
        )
        Spacer(Modifier.height(9.dp))
        group.items.forEachIndexed { index, item ->
            if (index > 0) Spacer(Modifier.height(9.dp))
            PhysicalDetailRow(item)
        }
    }
}

/**
 * 一行：项目名（可换行）/ 成绩 / 得分 / 等级。
 *
 * 后三项靠右成一列，同一张卡里数字会排成一条竖线；得分用强调色，等级套一个
 * 浅灰胶囊，跟截图里的层级一致。
 */
@Composable
private fun PhysicalDetailRow(item: PhysicalItem) {
    val primary = WyuColorScheme.current.primary
    val summary = WyuColorScheme.current.onSurfaceVariantSummary
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = item.name,
            style = WyuType.footnote1,
            color = summary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = item.value?.takeIf { it.isNotBlank() } ?: "—",
            style = WyuType.footnote1,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
        item.score?.takeIf { it.isNotBlank() }?.let { score ->
            Spacer(Modifier.width(8.dp))
            Text(
                text = score,
                style = WyuType.footnote1,
                fontWeight = FontWeight.SemiBold,
                color = primary,
                maxLines = 1,
            )
        }
        item.level?.takeIf { it.isNotBlank() }?.let { level ->
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(rememberWyuSquircle(7.dp))
                    .background(summary.copy(alpha = 0.12f))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = level,
                    style = WyuType.footnote2,
                    color = summary,
                    maxLines = 1,
                )
            }
        }
    }
}
