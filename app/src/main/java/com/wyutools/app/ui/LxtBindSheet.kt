package com.wyutools.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wyutools.app.lxt.LxtApi
import com.wyutools.app.lxt.LxtViewModel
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

private const val BindLevelCampus = 0
private const val BindLevelBuilding = 1
private const val BindLevelFloor = 2
private const val BindLevelRoom = 3

/**
 * 修改宿舍 / 热水设备的绑定流程，改用一组底部 sheet 承载。
 *
 * 四级选择（校区 → 楼栋 → 楼层 → 宿舍）共用一个 sheet：退回上一级只切
 * 内容不关窗；楼栋、楼层、宿舍用两列卡片，宿舍页底部固定确认卡。
 */
@Composable
internal fun LxtBindSheet(
    vm: LxtViewModel,
    visible: Boolean,
    forValve: Boolean,
    level: Int,
    onLevelChange: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val ui by vm.ui.collectAsState()
    // 每一级各自保留滚动位置；切级时重建网格状态。
    val gridState = key(level) { rememberLazyGridState() }
    val edgeProgress = rememberGlasmioHeaderScrollEdge(gridState)
    val sheetState = rememberGlasmioSheetState(
        skipPartiallyExpanded = false,
        initialValue = GlasmioSheetValue.Medium,
    )
    val originalGlassAppearance = LocalGlassAppearance.current
    // 顶栏与外部一致使用原玻璃 appearance（透明玻璃、随主题），
    // 内容区按钮由 LocalWyuSolidButtons 固定为纯色玻璃。
    val sheetGlassAppearance = originalGlassAppearance

    LaunchedEffect(visible, level, forValve) {
        if (visible) vm.ensureBindLevel(level, forValve)
    }

    val title = when (level) {
        BindLevelCampus -> "选择校区"
        BindLevelBuilding -> ui.bindPath.getOrNull(0)?.name ?: "选择楼栋"
        BindLevelFloor -> ui.bindPath.getOrNull(1)?.name ?: "选择楼层"
        else -> ui.bindPath.getOrNull(2)?.name ?: "选择宿舍"
    }
    val caption = when (level) {
        BindLevelBuilding -> "选择楼栋"
        BindLevelFloor -> "选择楼层"
        BindLevelRoom -> if (forValve) {
            "选择宿舍后将自动查询房间热水机"
        } else {
            "选择宿舍后将自动查询房间冷水表"
        }
        else -> null
    }
    val selectedId = when (level) {
        BindLevelCampus -> ui.bindPath.getOrNull(0)?.id
        BindLevelBuilding -> ui.bindPath.getOrNull(1)?.id
        BindLevelFloor -> ui.bindPath.getOrNull(2)?.id
        else -> ui.bindRoom?.id
    }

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
                        title = title,
                        navigation = if (level > BindLevelCampus) {
                            {
                                GlasmioSheetToolbarButton(
                                    onClick = {
                                        val prev = level - 1
                                        vm.goBindLevel(prev)
                                        onLevelChange(prev)
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "上一级",
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        } else {
                            null
                        },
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
                                LocalGlassAppearance provides originalGlassAppearance,
                                LocalGlassBackdrop provides wyuSheetBackdrop,
                                LocalBlurBackdrop provides wyuSheetBackdrop,
                                LocalWyuCardGlassBackdrop provides null,
            ) {
                val sheetPadding = LocalGlasmioSheetContentPadding.current
                val stateReady = ui.bindLevel == level && ui.bindPath.size == level
                when {
                    !stateReady || ui.bindLoading -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }

                    ui.bindItems.isEmpty() -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = ui.bindError ?: "该层级暂无可选内容",
                            style = WyuType.body2,
                            color = if (ui.bindError != null) {
                                WyuColorScheme.current.error
                            } else {
                                WyuColorScheme.current.onSurfaceVariantSummary
                            },
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(
                            text = "重新加载",
                            onClick = { vm.goBindLevel(level) },
                        )
                    }

                    else -> Column(modifier = Modifier.fillMaxSize()) {
                        val roomSelected = level == BindLevelRoom && ui.bindRoom != null
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (level == BindLevelCampus) 1 else 2),
                            state = gridState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = sheetPadding.calculateTopPadding() + 8.dp,
                                bottom = if (roomSelected) {
                                    20.dp
                                } else {
                                    sheetPadding.calculateBottomPadding() + 28.dp
                                },
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (caption != null) {
                                item(
                                    key = "caption",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    Text(
                                        text = caption,
                                        style = WyuType.footnote1,
                                        color = WyuColorScheme.current.onSurfaceVariantSummary,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            items(ui.bindItems, key = { it.id }) { node ->
                                val onClick = {
                                    if (vm.chooseBindItem(node) && level < BindLevelRoom) {
                                        onLevelChange(level + 1)
                                    }
                                }
                                if (level == BindLevelCampus) {
                                    BindCampusCard(
                                        name = node.name,
                                        selected = node.id == selectedId,
                                        onClick = onClick,
                                    )
                                } else {
                                    BindOptionCard(
                                        name = node.name,
                                        selected = node.id == selectedId,
                                        onClick = onClick,
                                    )
                                }
                            }
                        }

                        if (level == BindLevelRoom) {
                            val machine = ui.bindMachine
                            ui.bindRoom?.let { room ->
                                SelectedRoomCard(
                                    roomName = room.name,
                                    machineId = machine?.machineId,
                                    machineMac = machine?.deviceMac,
                                    forValve = forValve,
                                    machineChecked = ui.bindMachineChecked,
                                    bindError = ui.bindError,
                                    valveUnsupported = forValve && machine != null &&
                                        LxtApi.channelWay(machine.deviceVer) == 0,
                                    valveIncomplete = forValve && machine != null &&
                                        machine.deviceVer.isBlank(),
                                    onConfirm = { vm.confirmBind(onDone = onDismiss) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = 16.dp,
                                            end = 16.dp,
                                            bottom = sheetPadding.calculateBottomPadding() + 12.dp,
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 校区选择项：整行圆角卡片，右侧带进入下一级的箭头。 */
@Composable
private fun BindCampusCard(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        insideMargin = PaddingValues(0.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        forceSolidGlass = true,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = name,
                style = WyuType.title4,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = WyuColorScheme.current.primary,
                )
                Spacer(Modifier.width(6.dp))
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = WyuColorScheme.current.onSurfaceVariantSummary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** 楼栋 / 楼层 / 宿舍的两列选项卡片。 */
@Composable
private fun BindOptionCard(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        insideMargin = PaddingValues(0.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        forceSolidGlass = true,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = name,
                style = WyuType.body1,
                fontWeight = FontWeight.Medium,
                color = WyuColorScheme.current.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = WyuColorScheme.current.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/** 宿舍页底部固定的「已选宿舍 + 水表/热水机查询结果 + 确认绑定」。 */
@Composable
private fun SelectedRoomCard(
    roomName: String,
    machineId: String?,
    machineMac: String?,
    forValve: Boolean,
    machineChecked: Boolean,
    bindError: String?,
    valveUnsupported: Boolean,
    valveIncomplete: Boolean,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        glassChildren = true,
        modifier = modifier,
        forceSolidGlass = true,
        insideMargin = PaddingValues(16.dp),
    ) {
        Text(
            text = "已选宿舍：$roomName",
            style = WyuType.title4,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(4.dp))
        when {
            !machineChecked -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    size = 16.dp,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (forValve) "正在查询房间热水机…" else "正在查询房间水表…",
                    style = WyuType.footnote1,
                )
            }

            machineId != null -> Text(
                text = buildString {
                    append(if (forValve) "热水机：" else "冷水表：").append(machineId)
                    if (!machineMac.isNullOrEmpty()) {
                        append("  ·  ").append(machineMac)
                    }
                },
                style = WyuType.footnote1,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )

            else -> Text(
                text = bindError ?: if (forValve) {
                    "该房间未查询到热水机，无法绑定"
                } else {
                    "该房间未查询到冷水表，无法绑定"
                },
                style = WyuType.footnote1,
                color = WyuColorScheme.current.error,
            )
        }
        if (bindError != null && machineId != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = bindError,
                style = WyuType.footnote1,
                color = WyuColorScheme.current.error,
            )
        }
        if (valveUnsupported || valveIncomplete) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (valveIncomplete) {
                    "设备信息不完整，无法绑定"
                } else {
                    "该设备不支持远程开阀，请现场操作"
                },
                style = WyuType.footnote1,
                color = WyuColorScheme.current.error,
            )
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onConfirm,
            enabled = machineChecked && machineId != null && !valveUnsupported && !valveIncomplete,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColorsPrimary(),
        ) {
            Text("确认绑定")
        }
    }
}
