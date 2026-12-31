package com.wyutools.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wyutools.app.gym.GymVenue
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalControlLensBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioHeaderScrollEdge
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.LocalGlasmioSheetOpaqueBackground
import io.github.neoruaa.glasmio.ui.GlasmioSheetToolbarButton
import io.github.neoruaa.glasmio.ui.GlasmioSheetTopToolbar
import io.github.neoruaa.glasmio.ui.GlasmioSheetValue
import io.github.neoruaa.glasmio.ui.LocalGlasmioSheetContentPadding
import io.github.neoruaa.glasmio.ui.rememberGlasmioSheetState
import java.time.LocalDate

/** 约场馆页面按「体育项目」聚合，点项目卡打开对应场馆 sheet。 */
internal data class GymSportGroup(
    val title: String,
    val venues: List<GymVenue>,
) {
    val slotCount: Int get() = venues.sumOf { it.slots.size }
}

internal fun groupGymVenuesBySport(venues: List<GymVenue>): List<GymSportGroup> =
    venues.asSequence()
        .filter { it.slots.isNotEmpty() }
        .groupBy { venue ->
            venue.sportName?.trim()?.takeIf { it.isNotEmpty() }
                ?: venue.venueType?.trim()?.takeIf { it.isNotEmpty() }
                ?: venue.name
        }
        .map { (title, items) -> GymSportGroup(title = title, venues = items) }
        .sortedBy { it.title }

/** 体育项目组：全部项目合并成一张大卡片，行间用分隔线隔开。 */
@Composable
internal fun GymSportProjectGroup(
    projects: List<GymSportGroup>,
    onOpen: (GymSportGroup) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
    ) {
        projects.forEachIndexed { index, project ->
            if (index > 0) {
                HorizontalDivider(
                    color = WyuColorScheme.current.dividerLine,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
            GymSportProjectRow(project = project, onClick = { onOpen(project) })
        }
    }
}

/** 体育项目行：只显示项目级摘要，场馆明细进 sheet。 */
@Composable
private fun GymSportProjectRow(
    project: GymSportGroup,
    onClick: () -> Unit,
) {
    val scheme = WyuColorScheme.current
    val click = hapticClick(action = onClick)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = click)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(scheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.SportsBasketball,
                contentDescription = null,
                tint = scheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = project.title,
                style = WyuType.title4,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${project.venues.size} 个场馆 · ${project.slotCount} 个可约时段",
                style = WyuType.footnote1,
                color = scheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "查看场馆",
            tint = scheme.onSurfaceVariantSummary,
            modifier = Modifier.size(22.dp),
        )
    }
}

/**
 * 某个体育项目的具体场馆 sheet。外壳沿用其它 sheet：所有档位都是不透明
 * 纯色外壳；里面恢复原玻璃 appearance、按钮纯色，卡片统一 forceSolidGlass，
 * 使用与其他页面相同的 WyuGlass.Card 与内容内边距规则。
 */
@Composable
internal fun GymVenueSheet(
    project: GymSportGroup?,
    date: LocalDate,
    booking: Boolean,
    visible: Boolean,
    onDismiss: () -> Unit,
    onSelectSlots: (GymVenue) -> Unit,
) {
    val listState = rememberLazyListState()
    val edgeProgress = rememberGlasmioHeaderScrollEdge(listState)
    val sheetState = rememberGlasmioSheetState(
        skipPartiallyExpanded = false,
        initialValue = GlasmioSheetValue.Medium,
    )
    val originalGlassAppearance = LocalGlassAppearance.current
    // 顶栏与外部一致使用原玻璃 appearance（透明玻璃、随主题），
    // 内容区按钮由 LocalWyuSolidButtons 固定为纯色玻璃，卡片由 LocalWyuSheetPureCards 直接画纯色卡片。
    val sheetGlassAppearance = originalGlassAppearance
    LaunchedEffect(visible, project == null) {
        if (visible && project == null) onDismiss()
    }
    LaunchedEffect(project?.title) {
        if (project != null) listState.scrollToItem(0)
    }
    // 只让 sheet 外壳走不透明纯色；appearance 保持原样，顶部渐进模糊和玻璃按钮恢复。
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
                        title = project?.title ?: "场馆",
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
            if (project == null) return@GlasmioBottomSheet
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "summary") {
                        Text(
                            text = "${date.monthValue}月${date.dayOfMonth}日 · " +
                                "${project.venues.size} 个场馆 · ${project.slotCount} 个可约时段",
                            style = WyuType.footnote1,
                            color = WyuColorScheme.current.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                    items(project.venues, key = { "${it.wid}|${it.name}" }) { venue ->
                        VenueCard(
                            venue = venue,
                            enabled = !booking,
                            onSelectSlots = { onSelectSlots(venue) },
                        )
                    }
                }
            }
        }
    }
}

/** 「我的预约」某个学期的详细预约 sheet。 */
@Composable
internal fun GymRecordDetailsSheet(
    group: SemesterGroup?,
    cancellingWid: String?,
    visible: Boolean,
    onDismiss: () -> Unit,
    onCancel: (com.wyutools.app.gym.GymRecord) -> Unit,
) {
    val listState = rememberLazyListState()
    val edgeProgress = rememberGlasmioHeaderScrollEdge(listState)
    val sheetState = rememberGlasmioSheetState(
        skipPartiallyExpanded = false,
        initialValue = GlasmioSheetValue.Medium,
    )
    val originalGlassAppearance = LocalGlassAppearance.current
    // 顶栏与外部一致使用原玻璃 appearance（透明玻璃、随主题），
    // 内容区按钮由 LocalWyuSolidButtons 固定为纯色玻璃，卡片由 LocalWyuSheetPureCards 直接画纯色卡片。
    val sheetGlassAppearance = originalGlassAppearance
    LaunchedEffect(visible, group == null) {
        if (visible && group == null) onDismiss()
    }
    LaunchedEffect(group?.label) {
        if (group != null) listState.scrollToItem(0)
    }
    // 只让 sheet 外壳走不透明纯色；appearance 保持原样，顶部渐进模糊和玻璃按钮恢复。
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
                        title = "预约详情",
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
            if (group == null) return@GlasmioBottomSheet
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "semester-summary") {
                        Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                            Text(
                                text = group.label,
                                style = WyuType.title4,
                                fontWeight = FontWeight.SemiBold,
                                color = WyuColorScheme.current.primary,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "已使用时长 ${group.totalMinutes} 分钟 · 抵消 " +
                                    "${offsetKm(group.totalMinutes)} 公里 · ${group.records.size} 场",
                                style = WyuType.footnote1,
                                color = WyuColorScheme.current.onSurfaceVariantSummary,
                            )
                        }
                    }
                    items(group.records, key = { it.wid }) { record ->
                        RecordCard(
                            record = record,
                            cancelling = cancellingWid == record.wid,
                            onCancel = { onCancel(record) },
                        )
                    }
                }
            }
        }
    }
}
