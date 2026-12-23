package com.wyutools.app.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.LocalGlasmioSheetOpaqueBackground
import io.github.neoruaa.glasmio.ui.GlasmioSheetValue
import io.github.neoruaa.glasmio.ui.GlasmioSheetToolbarButton
import io.github.neoruaa.glasmio.ui.GlasmioSheetTopToolbar
import io.github.neoruaa.glasmio.ui.LocalGlasmioSheetContentPadding
import io.github.neoruaa.glasmio.ui.rememberGlasmioSheetState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wyutools.app.elec.ELEC_PRICE_PER_KWH
import com.wyutools.app.elec.ElecInfo
import com.wyutools.app.elec.ElecPayChannel
import com.wyutools.app.elec.ElecPayStatus
import com.wyutools.app.elec.ElecPeriod
import com.wyutools.app.elec.ElecRechargeOrder
import com.wyutools.app.elec.ElecRechargeRecord
import com.wyutools.app.elec.ElecSnapshot
import com.wyutools.app.elec.ElecStats
import com.wyutools.app.elec.ElecUiState
import com.wyutools.app.elec.ElecViewModel
import com.wyutools.app.elec.PaymentLauncher
import com.wyutools.app.elec.QrCodes
import com.wyutools.app.elec.normalizeRechargeAmount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.LocalContentColor
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val ElecQueryColorMillis = 500
private const val ElecQueryLabelMillis = 280
private const val ElecValueHoldMillis = 550L
private const val ElecValueFadeMillis = 420
private const val ElecValueBlurDp = 8f

private fun formatKwh(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString()
    else String.format(Locale.CHINA, "%.2f", value)

private fun formatYuan(value: Double): String = String.format(Locale.CHINA, "¥%.2f", value)

private fun formatDays(days: Double): String = when {
    days >= 100 -> "99+ 天"
    days >= 10 -> "${days.toInt()} 天"
    else -> String.format(Locale.CHINA, "%.1f 天", days)
}

private fun formatRecordTime(timestamp: Long): String = formatClockStamp(timestamp)

private fun formatAmountInput(raw: String): String {
    val value = raw.toDoubleOrNull() ?: return "¥$raw"
    return String.format(Locale.CHINA, "¥%.2f", value)
}

private fun formatCountdown(seconds: Long): String =
    String.format(Locale.CHINA, "%02d:%02d", seconds / 60, seconds % 60)

/**
 * 卡片上的宿舍标签，只用用户自己填的楼栋 + 房间号。
 *
 * 接口返回的 `apartName` 本身就叫「43栋」，再和我们补的「栋」拼在一起就成了
 * 「43栋 栋 305 室」；老版本存下来的楼栋也可能带后缀，所以先削掉再加，
 * 保证「栋 / 室」各出现一次。
 */
private fun dormLabel(ui: ElecUiState): String {
    // 只削后缀字符，不动中间的数字部分：43栋 → 43，305室 → 305。
    val building = ui.building.trim().trimEnd('栋', '幢', '号')
    val room = ui.room.trim().trimEnd('室', '号')
    return when {
        building.isNotEmpty() && room.isNotEmpty() -> "$building 栋 $room 室"
        building.isNotEmpty() -> "$building 栋"
        room.isNotEmpty() -> "$room 室"
        else -> "宿舍电费"
    }
}

@Composable
fun ElecScreen(vm: ElecViewModel, onBack: () -> Unit) {
    val ui by vm.ui.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val collapseFraction = rememberWyuCollapseFraction(scrollState)
    // 有缓存就不再占一块「输入宿舍信息」：楼栋与房间已经落盘，日常只需要看余额，
    // 想改的时候从顶栏的编辑按钮进弹窗。
    // 输入卡只在「宿舍已确认」时隐藏：实时输入内容不再影响显隐，
    // 两个框都填了也不会中途消失，必须手动点查询且成功落地才收起。
    val hasDorm = ui.dormConfirmed
    var dormEditorOpen by remember { mutableStateOf(false) }
    var rechargeHistoryOpen by remember { mutableStateOf(false) }
    // 顶栏原本是「修改宿舍」「刷新」并排两颗玻璃钮，收成一颗「更多」，点开是玻璃菜单。
    var showActions by remember { mutableStateOf(false) }
    val actionsAnchor = rememberWyuTopBarMenuAnchor()
    val refreshEnabled = !ui.loading
    val actionsEntries = remember(hasDorm, ui.result, refreshEnabled) {
        buildList {
            if (ui.result != null) {
                add(
                    wyuMenuGroup(
                        DropdownItem(
                            text = if (refreshEnabled) "刷新" else "正在刷新…",
                            enabled = refreshEnabled,
                            onClick = { vm.query() },
                        ),
                    ),
                )
            }
            if (hasDorm) {
                add(
                    wyuMenuGroup(
                        DropdownItem(
                            text = "充值记录",
                            onClick = { rechargeHistoryOpen = true },
                        ),
                    ),
                )
                add(
                    wyuMenuGroup(
                        DropdownItem(
                            text = "修改宿舍",
                            onClick = { dormEditorOpen = true },
                        ),
                    ),
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        vm.onEntered()
    }

    WyuPageScaffold(
        progress = { collapseFraction.value },
        maskCollapseHeight = WyuLargeTitleHeight,
        topBar = {
            WyuActionBar(
                title = "电费",
                collapsedFraction = { collapseFraction.value },
                navigationIcon = {
                    WyuTopBarIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        onClick = onBack,
                    )
                },
                actions = {
                    if (actionsEntries.isNotEmpty()) {
                        WyuTopBarMoreButton(
                            menuAnchor = actionsAnchor,
                            onClick = { showActions = true },
                        )
                    }
                },
            )
        },
        popupLayer = {
            WyuTopBarMoreMenu(
                show = showActions,
                onDismiss = { showActions = false },
                menuAnchor = actionsAnchor,
                entries = actionsEntries,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(padding.calculateTopPadding() + 8.dp))
            Text(
                text = "仅支持校园网访问",
                style = WyuType.footnote1,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
                // 和顶栏大标题同一条左边线：卡片仍在 16dp 页边距上，纯文字补 12dp。
                modifier = Modifier.padding(start = WyuTextInset - 16.dp),
            )
            Spacer(Modifier.height(16.dp))
            if (!hasDorm) {
                QueryCard(ui = ui, vm = vm)
                Spacer(Modifier.height(16.dp))
            } else {
                // 输入卡藏起来之后，错误总得有个落点：缓存好宿舍的场景下
                // 查询失败（断网、内网不通）只会在顶栏亮一下，用户看不到原因。
                ui.error?.let { message ->
                    ElecErrorBanner(message = message, onRetry = vm::query)
                    Spacer(Modifier.height(16.dp))
                }
            }
            // The cards are laid out before any data exists, so the page is
            // whole from the first frame; the query result simply fills in.
            ResultCard(
                info = ui.result,
                stats = ui.stats,
                dorm = dormLabel(ui),
                stale = ui.stale,
                staleAt = ui.staleAt,
                refreshing = ui.loading,
                onRecharge = vm::openRecharge,
            )
            Spacer(Modifier.height(16.dp))
            HistoryCard(history = ui.history, stats = ui.stats)
            Spacer(Modifier.height(24.dp))
            Text(
                text = "数据来自五邑大学电费充值系统",
                style = WyuType.footnote2,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "充值二维码由学校电费系统生成，支付在微信 / 支付宝完成",
                style = WyuType.footnote2,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    DormEditorDialog(
        show = dormEditorOpen,
        building = ui.building,
        room = ui.room,
        onDismiss = { dormEditorOpen = false },
        onConfirm = { building, room ->
            dormEditorOpen = false
            vm.setBuilding(building)
            vm.setRoom(room)
            vm.query()
        },
    )

    RechargeRecordSheet(
        show = rechargeHistoryOpen,
        ui = ui,
        onSelectPeriod = vm::setPeriod,
        onRetry = vm::retryRecharge,
        onDismiss = { rechargeHistoryOpen = false },
    )

    RechargeDialog(
        visible = ui.rechargeOpen,
        ui = ui,
        vm = vm,
        onDismiss = vm::dismissRecharge,
        onSaveQr = { bitmap, onResult ->
            scope.launch {
                val outcome = withContext(Dispatchers.IO) {
                    runCatching { QrCodes.saveToGallery(context, bitmap) }
                        .fold(
                            onSuccess = { true to it },
                            onFailure = { false to "保存失败：${it.message ?: "请重试"}" },
                        )
                }
                onResult(outcome.first, outcome.second)
            }
        },
    )
}

@Composable
private fun QueryCard(ui: ElecUiState, vm: ElecViewModel) {
    Card(
        glassChildren = true,
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(20.dp),
    ) {
        Text(
            text = "输入宿舍信息",
            style = WyuType.title3,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextField(
                value = ui.building,
                onValueChange = vm::setBuilding,
                placeholder = "楼栋",
                enabled = !ui.loading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.weight(1f),
            )
            TextField(
                value = ui.room,
                onValueChange = vm::setRoom,
                placeholder = "房间号",
                enabled = !ui.loading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                modifier = Modifier.weight(1.4f),
            )
        }
        val error = ui.error
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = error,
                style = WyuType.footnote1,
                color = WyuColorScheme.current.error,
            )
        }
        Spacer(Modifier.height(16.dp))
        val idleQueryColor = WyuColorScheme.current.primary
        val busyQueryColor = lerp(idleQueryColor, Color.Black, 0.16f)
        val queryColor by animateColorAsState(
            targetValue = if (ui.loading) busyQueryColor else idleQueryColor,
            animationSpec = tween(ElecQueryColorMillis),
            label = "elecQueryColor",
        )
        Button(
            onClick = vm::query,
            modifier = Modifier.fillMaxWidth(),
            minHeight = 48.dp,
            colors = ButtonDefaults.buttonColorsPrimary(color = queryColor),
        ) {
            Crossfade(
                targetState = ui.loading,
                animationSpec = tween(ElecQueryLabelMillis),
                label = "elecQueryLabel",
            ) { loading ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (loading) {
                        CircularProgressIndicator(
                            size = 18.dp,
                            strokeWidth = 2.dp,
                            colors = ProgressIndicatorDefaults.progressIndicatorColors(
                                foregroundColor = WyuColorScheme.current.onPrimary,
                            ),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("查询中…")
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("查询电费")
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "查询成功后可随时在页面右上角修改宿舍信息",
            style = WyuType.footnote2,
            color = WyuColorScheme.current.onSurfaceVariantSummary,
        )
    }
}

/** 已有宿舍缓存时的查询失败提示：一行文字加重试，不占一整张卡。 */
@Composable
private fun ElecErrorBanner(message: String, onRetry: () -> Unit) {
    Card(
        glassChildren = true,
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors = CardDefaults.defaultColors(
            color = WyuColorScheme.current.errorContainer,
            contentColor = WyuColorScheme.current.onErrorContainer,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = message,
                style = WyuType.footnote1,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            TextButton(text = "重试", onClick = onRetry)
        }
    }
}

@Composable
private fun ResultCard(
    info: ElecInfo?,
    stats: ElecStats,
    dorm: String,
    stale: Boolean = false,
    staleAt: Long = 0L,
    refreshing: Boolean = false,
    onRecharge: () -> Unit,
) {
    val secondary = WyuColorScheme.current.onSurfaceVariantSummary

    Card(
        glassChildren = true,
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(WyuColorScheme.current.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Bolt,
                    contentDescription = null,
                    tint = WyuColorScheme.current.primary,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "剩余电量",
                    style = WyuType.footnote1,
                    color = secondary,
                )
                if (dorm.isNotBlank()) {
                    BlurredValue(value = dorm) { text ->
                        Text(
                            text = text,
                            style = WyuType.footnote1,
                            color = secondary,
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onRecharge,
                enabled = info != null,
                size = GlasmioButtonSize.Small,
                minWidth = 68.dp,
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text("充值")
            }
        }
        Spacer(Modifier.height(16.dp))
        BlurredValue(value = info?.let { formatKwh(it.remainingKwh) } ?: "—") { kwh ->
            Row {
                Text(
                    text = kwh,
                    style = WyuType.headline1.copy(fontSize = 44.sp),
                    fontWeight = WyuEmphasisWeight,
                    modifier = Modifier.alignByBaseline(),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "度 (kWh)",
                    style = WyuType.body2,
                    color = secondary,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        if (stale && staleAt > 0L) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.History,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = secondary,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = buildString {
                        append("上次查询 · ")
                        append(formatClockStamp(staleAt))
                        append(if (refreshing) "，正在刷新" else "，本次未刷新")
                    },
                    style = WyuType.footnote1,
                    color = secondary,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(Modifier.height(10.dp))
        val daily = stats.dailyUsageKwh
        val daysLeft = stats.daysLeft
        InfoRow("抄表时间", info?.updatedAt ?: "—", animateValue = true)
        InfoRow(
            "折合电费",
            info?.let { "≈ ${formatYuan(it.remainingKwh * ELEC_PRICE_PER_KWH)}" } ?: "—",
            animateValue = true,
        )
        InfoRow("近期日均", daily?.let { "${formatKwh(it)} 度" } ?: "—", animateValue = true)
        InfoRow("预计可用", daysLeft?.let { formatDays(it) } ?: "—", animateValue = true)
        Spacer(Modifier.height(10.dp))
        Text(
            text = "折合电费按 0.63 元/度估算",
            style = WyuType.footnote2,
            color = secondary.copy(alpha = 0.8f),
        )
    }
}

/** 宿舍信息弹窗：只在这里改楼栋与房间，保存后立即查询。 */
@Composable
private fun DormEditorDialog(
    show: Boolean,
    building: String,
    room: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var draftBuilding by remember(show) { mutableStateOf(building) }
    var draftRoom by remember(show) { mutableStateOf(room) }
    val canSave = draftBuilding.isNotBlank() && draftRoom.isNotBlank()
    WyuOverlayDialog(
        show = show,
        title = "宿舍信息",
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                text = "电费按「楼栋 + 房间号」查询，填数字即可。",
                style = WyuType.footnote1,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextField(
                    value = draftBuilding,
                    onValueChange = { raw ->
                        draftBuilding = raw.filter(Char::isDigit)
                    },
                    placeholder = "楼栋",
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.weight(1f),
                )
                TextField(
                    value = draftRoom,
                    onValueChange = { raw ->
                        draftRoom = raw.filter(Char::isDigit)
                    },
                    placeholder = "房间号",
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (canSave) onConfirm(draftBuilding, draftRoom)
                        },
                    ),
                    modifier = Modifier.weight(1.4f),
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    minHeight = 48.dp,
                    colors = ButtonDefaults.buttonColors(),
                ) {
                    Text("取消")
                }
                Button(
                    onClick = { onConfirm(draftBuilding, draftRoom) },
                    enabled = canSave,
                    modifier = Modifier.weight(1f),
                    minHeight = 48.dp,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text("保存并查询")
                }
            }
        }
    }
}

/**
 * 范围切换。只显示当前范围，候选收进卡片行尾的 pop-up button 菜单里
 * （外观与 GlasmioPopUpButton 一致，WyuPopUpButton 会登记按需菜单采样）。
 */
@Composable
private fun RechargePeriodMenu(
    current: ElecPeriod,
    enabled: Boolean,
    onSelect: (ElecPeriod) -> Unit,
) {
    WyuPopUpButton(
        selected = current,
        items = ElecPeriod.entries,
        onSelected = onSelect,
        label = { it.label },
        enabled = enabled,
        // 充值记录卡片已收进独立 sheet 窗口，菜单跟着 sheet 采样根窗口壁纸层。
        backdrop = LocalWyuWindowLayerBackdrop.current ?: LocalBlurBackdrop.current,
    )
}

/**
 * 充值记录底部 sheet：从顶栏「更多 → 充值记录」进入。
 * 外壳与其它 sheet 同一套规则：全档不透明纯色外壳、恢复原玻璃 appearance
 * 让顶栏渐进模糊和玻璃按钮正常工作，sheet 内按钮固定纯色玻璃、卡片 forceSolidGlass。
 */
@Composable
private fun RechargeRecordSheet(
    show: Boolean,
    ui: ElecUiState,
    onSelectPeriod: (ElecPeriod) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scroll = rememberScrollState()
    val edgeProgress = remember(scroll) {
        derivedStateOf { (scroll.value / 80f).coerceIn(0f, 1f) }
    }
    val sheetState = rememberGlasmioSheetState(
        skipPartiallyExpanded = false,
        initialValue = GlasmioSheetValue.Medium,
    )
    val originalGlassAppearance = LocalGlassAppearance.current
    // toolbar chrome is opaque flat/solid; the sheet content restores the
    // original appearance and uses LocalWyuSolidButtons for true solid glass.
    val sheetGlassAppearance = originalGlassAppearance.copy(
        reduceTransparency = true,
    )
    CompositionLocalProvider(
        LocalGlasmioSheetOpaqueBackground provides true,
        LocalGlassAppearance provides sheetGlassAppearance,
    ) {
        GlasmioBottomSheet(
            visible = show,
            skipPartiallyExpanded = false,
            sheetState = sheetState,
            onDismissRequest = onDismiss,
            backdrop = LocalWyuWindowLayerBackdrop.current ?: LocalBlurBackdrop.current,
            topBarBlurProgress = edgeProgress.value,
            topBar = {
                CompositionLocalProvider(LocalGlassAppearance provides sheetGlassAppearance) {
                    GlasmioSheetTopToolbar(
                        title = "充值记录",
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
            CompositionLocalProvider(
                LocalWyuSolidButtons provides true,
                LocalGlassAppearance provides originalGlassAppearance,
            ) {
                val sheetPadding = LocalGlasmioSheetContentPadding.current
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scroll)
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = sheetPadding.calculateTopPadding() + 8.dp,
                            bottom = sheetPadding.calculateBottomPadding() + 28.dp,
                        ),
                ) {
                    RechargeRecordCard(
                        ui = ui,
                        onSelectPeriod = onSelectPeriod,
                        onRetry = onRetry,
                    )
                }
            }
        }
    }
}

@Composable
private fun RechargeRecordCard(
    ui: ElecUiState,
    onSelectPeriod: (ElecPeriod) -> Unit,
    onRetry: () -> Unit,
) {
    Card(
        glassChildren = true,
        modifier = Modifier.fillMaxWidth(),
        forceSolidGlass = true,
        insideMargin = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "充值记录",
                style = WyuType.title3,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            RechargePeriodMenu(
                current = ui.period,
                enabled = ui.result != null && !ui.rechargeLoading,
                onSelect = onSelectPeriod,
            )
        }
        val error = ui.rechargeError
        when {
            ui.rechargeLoading -> {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        size = 18.dp,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "正在读取充值记录…",
                        style = WyuType.footnote1,
                        color = WyuColorScheme.current.onSurfaceVariantSummary,
                    )
                }
            }

            error != null -> {
                Spacer(Modifier.height(12.dp))
                Column {
                    Text(
                        text = error,
                        style = WyuType.footnote1,
                        color = WyuColorScheme.current.error,
                    )
                    TextButton(text = "重试", onClick = onRetry)
                }
            }

            else -> {
                val page = ui.recharge
                when {
                    ui.result == null -> {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "查询电费后自动读取充值记录",
                            style = WyuType.footnote1,
                            color = WyuColorScheme.current.onSurfaceVariantSummary,
                        )
                    }

                    page == null || page.records.isEmpty() -> {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (page == null) "暂无充值记录" else "${ui.period.label}内没有充值记录",
                            style = WyuType.footnote1,
                            color = WyuColorScheme.current.onSurfaceVariantSummary,
                        )
                    }

                    else -> {
                        Spacer(Modifier.height(14.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            RechargeStatColumn(
                                label = "合计",
                                value = formatAmountNumber(page.totalAmountYuan),
                                unit = "元",
                                modifier = Modifier.weight(1f),
                            )
                            RechargeStatColumn(
                                label = "笔数",
                                value = "${page.total}",
                                unit = "笔",
                                modifier = Modifier.weight(1f),
                            )
                            RechargeStatColumn(
                                label = "笔均",
                                value = "${Math.round(page.averageAmountYuan)}",
                                unit = "元",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (page.records.count { it.paidAt != null } >= 2) {
                            Spacer(Modifier.height(16.dp))
                            RechargeMonthlyBars(records = page.records)
                        }
                        Spacer(Modifier.height(16.dp))
                        HorizontalDivider(
                            color = WyuColorScheme.current.dividerLine,
                        )
                        Spacer(Modifier.height(4.dp))
                        page.records.forEach { RechargeRow(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RechargeStatColumn(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = WyuType.footnote1,
            color = WyuColorScheme.current.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = WyuType.headline1.copy(fontSize = 28.sp, lineHeight = 32.sp),
                fontWeight = FontWeight.Bold,
                color = WyuColorScheme.current.onSurface,
            )
            Spacer(Modifier.width(2.dp))
            Text(
                text = unit,
                style = WyuType.footnote1,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
    }
}

@Composable
private fun RechargeDialog(
    visible: Boolean,
    ui: ElecUiState,
    vm: ElecViewModel,
    onDismiss: () -> Unit,
    onSaveQr: (Bitmap, (Boolean, String) -> Unit) -> Unit,
) {
    // 关闭时 vm 会立刻清空订单；保留最后一次可见状态，退场动画里不会先闪回金额输入页。
    var lastVisibleUi by remember { mutableStateOf(ui) }
    if (visible) lastVisibleUi = ui
    val shown = if (visible) ui else lastVisibleUi
    val order = shown.order
    val qrBitmap = shown.qrBitmap
    val sheetTitle = when {
        shown.payStatus == ElecPayStatus.SUCCESS && order != null -> "充值成功"
        order != null && qrBitmap != null -> "${shown.rechargeChannel.label}充值"
        else -> "充值电费"
    }
    val scroll = rememberScrollState()
    val edgeProgress = remember(scroll) {
        derivedStateOf { (scroll.value / 80f).coerceIn(0f, 1f) }
    }
    // 开 sheet 先停在半展开（约 50%）档，用户上滑再展开到全屏；键盘收起不回缩。
    val sheetState = rememberGlasmioSheetState(
        skipPartiallyExpanded = false,
        initialValue = GlasmioSheetValue.Medium,
    )
    // 与体测/Gym sheet 一致：外壳用专用 opaque 开关保持不透明纯色，appearance
    // 本身不降级，所以顶部渐进模糊与玻璃工具栏按钮仍正常；内容按钮由
    // LocalWyuSolidButtons 固定为纯色玻璃。
    val originalGlassAppearance = LocalGlassAppearance.current
    // toolbar chrome is opaque flat/solid; the sheet content restores the
    // original appearance and uses LocalWyuSolidButtons for true solid glass.
    val sheetGlassAppearance = originalGlassAppearance.copy(
        reduceTransparency = true,
    )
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
            topBarBlurProgress = edgeProgress.value,
            topBar = {
                CompositionLocalProvider(LocalGlassAppearance provides sheetGlassAppearance) {
                    GlasmioSheetTopToolbar(
                        title = sheetTitle,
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
        // sheet 是独立窗口，里面的按钮一律走纯色玻璃（含自定义壁纸），
        // 避免跨窗口实时采样出诡异颜色。
        CompositionLocalProvider(
            LocalWyuSolidButtons provides true,
            LocalGlassAppearance provides originalGlassAppearance,
        ) {
            val sheetPadding = LocalGlasmioSheetContentPadding.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scroll)
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        top = sheetPadding.calculateTopPadding() + 8.dp,
                        bottom = sheetPadding.calculateBottomPadding() + 24.dp,
                    ),
            ) {
            Text(
                text = dormLabel(shown),
                style = WyuType.footnote1,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(12.dp))
            when {
                shown.payStatus == ElecPayStatus.SUCCESS && order != null -> {
                    RechargeSuccessContent(ui = shown, order = order, onDismiss = onDismiss)
                }

                order != null && qrBitmap != null -> {
                    QrRechargeContent(
                        ui = shown,
                        order = order,
                        bitmap = qrBitmap,
                        vm = vm,
                        onDismiss = onDismiss,
                        onSaveQr = onSaveQr,
                    )
                }

                else -> {
                    RechargeAmountContent(ui = shown, vm = vm, onDismiss = onDismiss)
                }
            }
            }
        }
        }
    }
}

@Composable
private fun RechargeAmountContent(
    ui: ElecUiState,
    vm: ElecViewModel,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = WyuColorScheme.current.surfaceVariant.copy(alpha = 0.5f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "当前剩余电量",
                    style = WyuType.footnote2,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = ui.result?.let { "${formatKwh(it.remainingKwh)} 度" } ?: "—",
                    style = WyuType.title3,
                    fontWeight = WyuEmphasisWeight,
                )
            }
            Text(
                text = "学校电费系统",
                style = WyuType.footnote2,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )
        }
    }
    Spacer(Modifier.height(20.dp))
    TextField(
        value = ui.rechargeAmount,
        onValueChange = { raw ->
            normalizeRechargeAmount(raw)?.let(vm::setRechargeAmount)
        },
        placeholder = "充值金额（元）",
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(
            onDone = {
                if (ui.rechargeAmount.isNotBlank()) vm.createRechargeOrder()
            },
        ),
    )
    Spacer(Modifier.height(6.dp))
    Text(
        text = "单次充值 1 - 1000 元，支持两位小数",
        style = WyuType.footnote2,
        color = WyuColorScheme.current.onSurfaceVariantSummary,
    )
    Spacer(Modifier.height(12.dp))
    Text("支付方式", style = WyuType.title4)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ElecPayChannel.values().forEach { channel ->
            ActionChip(
                text = channel.label,
                onClick = { vm.setRechargeChannel(channel) },
                primary = ui.rechargeChannel == channel,
            )
        }
    }
    val error = ui.orderError
    if (error != null) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = error,
            style = WyuType.footnote1,
            color = WyuColorScheme.current.error,
        )
    }
    Spacer(Modifier.height(20.dp))
    Button(
        onClick = vm::createRechargeOrder,
        enabled = !ui.orderLoading && ui.rechargeAmount.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
        minHeight = 50.dp,
        colors = ButtonDefaults.buttonColorsPrimary(),
    ) {
        if (ui.orderLoading) {
            CircularProgressIndicator(
                size = 20.dp,
                strokeWidth = 2.dp,
                colors = ProgressIndicatorDefaults.progressIndicatorColors(
                    foregroundColor = WyuColorScheme.current.onPrimary,
                ),
            )
            Spacer(Modifier.width(8.dp))
            Text("正在生成二维码…")
        } else {
            Icon(
                imageVector = Icons.Filled.QrCode2,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("生成充值二维码")
        }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        text = "输入金额后生成学校电费系统二维码，扫码完成支付，未支付不会扣款。",
        style = WyuType.footnote1,
        color = WyuColorScheme.current.onSurfaceVariantSummary,
    )
    TextButton(
        text = "取消",
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun QrRechargeContent(
    ui: ElecUiState,
    order: ElecRechargeOrder,
    bitmap: Bitmap,
    vm: ElecViewModel,
    onDismiss: () -> Unit,
    onSaveQr: (Bitmap, (Boolean, String) -> Unit) -> Unit,
) {
    var now by remember(order.orderCode) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(order.orderCode) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val remainingSeconds = ((ui.orderExpireAt - now) / 1_000L).coerceAtLeast(0L)
    val expired = ui.orderExpireAt <= 0L || remainingSeconds <= 0L

    val context = LocalContext.current
    var autoLaunched by rememberSaveable(order.orderCode) { mutableStateOf(false) }
    LaunchedEffect(order.orderCode) {
        if (autoLaunched || ui.rechargeChannel == ElecPayChannel.WECHAT) return@LaunchedEffect
        autoLaunched = true
        delay(600L)
        if (ui.orderExpireAt <= System.currentTimeMillis()) return@LaunchedEffect
        val result = PaymentLauncher.launch(context, ui.rechargeChannel, order.qrContent)
        if (result is PaymentLauncher.LaunchResult.Failed) {
            Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = WyuColorScheme.current.primaryContainer.copy(alpha = 0.5f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "充值金额",
                    style = WyuType.footnote2,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                )
                Text(
                    text = formatAmountInput(ui.rechargeAmount),
                    style = WyuType.headline2,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${ui.rechargeChannel.label}扫码支付",
                    style = WyuType.footnote1,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "订单 ${shortOrderCode(order.orderCode)}",
                    style = WyuType.footnote2,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                )
            }
        }
    }
    Spacer(Modifier.height(20.dp))
    Box(
        modifier = Modifier
            .size(252.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "充值二维码",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (expired) 0.15f else 1f),
        )
        if (expired) {
            Text(
                text = "二维码已过期",
                style = WyuType.title4,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    Text(
        text = if (expired) {
            "二维码已过期，请重新生成后再支付"
        } else {
            "二维码有效期 ${formatCountdown(remainingSeconds)}"
        },
        style = WyuType.footnote1,
        color = if (expired) {
            WyuColorScheme.current.error
        } else {
            WyuColorScheme.current.onSurfaceVariantSummary
        },
    )
    if (expired) {
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = vm::createRechargeOrder,
            enabled = !ui.orderLoading,
            modifier = Modifier.fillMaxWidth(),
            minHeight = 48.dp,
            colors = ButtonDefaults.buttonColorsPrimary(),
        ) {
            if (ui.orderLoading) {
                CircularProgressIndicator(
                    size = 18.dp,
                    strokeWidth = 2.dp,
                    colors = ProgressIndicatorDefaults.progressIndicatorColors(
                        foregroundColor = WyuColorScheme.current.onPrimary,
                    ),
                )
                Spacer(Modifier.width(8.dp))
                Text("正在生成…")
            } else {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("重新生成二维码")
            }
        }
    }
    if (!expired) {
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                when (val result = PaymentLauncher.launch(context, ui.rechargeChannel, order.qrContent)) {
                    is PaymentLauncher.LaunchResult.Launched ->
                        Toast.makeText(context, "正在打开${result.appLabel}…", Toast.LENGTH_SHORT).show()

                    is PaymentLauncher.LaunchResult.Failed ->
                        Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                }
            },
            modifier = Modifier.fillMaxWidth(),
            minHeight = 48.dp,
            colors = ButtonDefaults.buttonColors(),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("打开${ui.rechargeChannel.label}支付")
        }
    }
    Spacer(Modifier.height(10.dp))
    Button(
        onClick = {
            onSaveQr(bitmap) { _, message ->
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        },
        enabled = !expired && !ui.orderLoading && ui.payStatus != ElecPayStatus.FAILED,
        modifier = Modifier.fillMaxWidth(),
        minHeight = 48.dp,
        colors = ButtonDefaults.buttonColors(),
    ) {
        Icon(
            imageVector = Icons.Filled.Save,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text("保存二维码")
    }
    Spacer(Modifier.height(10.dp))
    Button(
        onClick = vm::confirmPaid,
        enabled = !ui.payChecking && !ui.orderLoading,
        modifier = Modifier.fillMaxWidth(),
        minHeight = 52.dp,
        colors = ButtonDefaults.buttonColorsPrimary(),
    ) {
        if (ui.payChecking) {
            CircularProgressIndicator(
                size = 18.dp,
                strokeWidth = 2.dp,
                colors = ProgressIndicatorDefaults.progressIndicatorColors(
                    foregroundColor = WyuColorScheme.current.onPrimary,
                ),
            )
            Spacer(Modifier.width(8.dp))
            Text("正在查询…")
        } else {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(if (ui.payStatus == ElecPayStatus.TIMEOUT) "再次查询支付结果" else "已完成支付")
        }
    }
    Spacer(Modifier.height(10.dp))
    TextButton(
        text = "暂不支付",
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(16.dp))
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = WyuColorScheme.current.surfaceVariant.copy(alpha = 0.45f),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (ui.rechargeChannel == ElecPayChannel.WECHAT) {
                    "1. 点击上方按钮会尝试识别二维码链接并打开微信；如未跳转，可保存二维码后在微信扫一扫中从相册选择。"
                } else {
                    "1. 已自动尝试打开支付宝；如未跳转，可点击上方按钮或使用「扫一扫」扫描二维码。"
                },
                style = WyuType.footnote1,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )
            Text(
                text = "2. 支付完成后点击「已完成支付」查询到账结果。",
                style = WyuType.footnote1,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )
            Text(
                text = "3. 如未点击，系统会自动处理，最迟 1 小时内到账。",
                style = WyuType.footnote1,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )
        }
    }
    if (ui.payChecking) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                size = 16.dp,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = ui.payStatusText ?: "正在查询支付结果…",
                style = WyuType.footnote1,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )
        }
    } else if (ui.payStatus == ElecPayStatus.TIMEOUT || ui.payStatus == ElecPayStatus.FAILED) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = ui.payStatusText ?: "暂未查询到支付结果",
            style = WyuType.footnote1,
            color = WyuColorScheme.current.error,
        )
        if (ui.payStatus == ElecPayStatus.FAILED) {
            TextButton(
                text = "重新生成二维码",
                onClick = vm::createRechargeOrder,
                enabled = !ui.orderLoading,
            )
        }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        text = "暂不支付不会取消订单；如已扫码付款，请点击「已完成支付」确认到账。",
        style = WyuType.footnote2,
        color = WyuColorScheme.current.onSurfaceVariantSummary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun RechargeSuccessContent(
    ui: ElecUiState,
    order: ElecRechargeOrder,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
    Box(
        modifier = Modifier
            .size(76.dp)
            .clip(CircleShape)
            .background(WyuColorScheme.current.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(44.dp),
            tint = WyuColorScheme.current.onPrimaryContainer,
        )
    }
    Spacer(Modifier.height(16.dp))
    Text(
        text = formatAmountInput(ui.rechargeAmount),
        style = WyuType.headline1,
        fontWeight = FontWeight.Bold,
    )
    Spacer(Modifier.height(6.dp))
    Text(
        text = "支付已确认，电费将稍后到账",
        style = WyuType.body2,
        color = WyuColorScheme.current.onSurfaceVariantSummary,
    )
    Spacer(Modifier.height(20.dp))
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = WyuColorScheme.current.surfaceVariant.copy(alpha = 0.45f),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            InfoRow("宿舍", dormLabel(ui))
            InfoRow("支付方式", ui.rechargeChannel.label)
            InfoRow("订单号", shortOrderCode(order.orderCode))
        }
    }
    Spacer(Modifier.height(12.dp))
    Text(
        text = "已自动刷新电费数据；若余额暂未更新，请稍后点击页面刷新。",
        style = WyuType.footnote2,
        color = WyuColorScheme.current.onSurfaceVariantSummary,
    )
    Spacer(Modifier.height(20.dp))
    Button(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth(),
        minHeight = 48.dp,
        colors = ButtonDefaults.buttonColorsPrimary(),
    ) {
        Text("完成")
    }
    }
}

@Composable
private fun RechargeRow(record: ElecRechargeRecord) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = formatRechargeTime(record),
                style = WyuType.body2,
                fontWeight = FontWeight.SemiBold,
                color = WyuColorScheme.current.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = record.method,
                style = WyuType.footnote2,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = formatSignedAmount(record.amountYuan),
            style = WyuType.body1,
            fontWeight = FontWeight.Bold,
            color = WyuColorScheme.current.onSurface,
        )
    }
}

/** 统计大数字：整数不留小数，非整数最多两位。 */
private fun formatAmountNumber(value: Double): String =
    if (value == value.toLong().toDouble()) "${value.toLong()}"
    else String.format(Locale.CHINA, "%.2f", value).trimEnd('0').trimEnd('.')

/** 列表金额带正号，固定两位小数，如 +80.00。 */
private fun formatSignedAmount(value: Double): String =
    String.format(Locale.CHINA, "+%.2f", value)

private data class RechargeMonthBar(val label: String, val amountYuan: Double)

@Composable
private fun RechargeMonthlyBars(records: List<ElecRechargeRecord>) {
    val bars = remember(records) { buildRechargeMonthBars(records) }
    if (bars.isEmpty()) return
    val maxAmount = bars.maxOf { it.amountYuan }.coerceAtLeast(1.0)
    Column {
        Text(
            text = "按月充值",
            style = WyuType.title4,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            bars.forEach { bar ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        text = formatAmountNumber(bar.amountYuan),
                        style = WyuType.footnote2,
                        color = WyuColorScheme.current.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height((14 + 86 * (bar.amountYuan / maxAmount)).dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(WyuColorScheme.current.primary),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = bar.label,
                        style = WyuType.footnote2,
                        color = WyuColorScheme.current.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

private fun buildRechargeMonthBars(records: List<ElecRechargeRecord>): List<RechargeMonthBar> {
    val grouped = records
        .mapNotNull { record -> record.paidAt?.let { YearMonth.from(it) to record.amountYuan } }
        .groupBy({ it.first }, { it.second })
    return grouped.entries
        .sortedBy { it.key }
        .takeLast(6)
        .map { (month, amounts) -> RechargeMonthBar("${month.monthValue}月", amounts.sum()) }
}

private fun formatRechargeTime(record: ElecRechargeRecord): String {
    val time = record.paidAt ?: return record.paidAtRaw.ifBlank { "时间未知" }
    val pattern = if (time.year == LocalDate.now().year) "MM-dd HH:mm" else "yyyy-MM-dd HH:mm"
    return time.format(DateTimeFormatter.ofPattern(pattern))
}

private fun shortOrderCode(code: String): String {
    if (code.isBlank()) return "—"
    return if (code.length > 12) "…${code.takeLast(12)}" else code
}

@Composable
private fun HistoryCard(history: List<ElecSnapshot>, stats: ElecStats) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "用电趋势",
                style = WyuType.title3,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "本机记录",
                style = WyuType.footnote2,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.height(12.dp))
        val recent = history.takeLast(30)
        if (recent.size >= 2) {
            RemainingSparkline(
                values = recent.map { it.remainingKwh.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp),
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatRecordTime(recent.first().recordedAt),
                    style = WyuType.footnote2,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                )
                Text(
                    text = "近 ${recent.size} 次查询",
                    style = WyuType.footnote2,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                )
                Text(
                    text = formatRecordTime(recent.last().recordedAt),
                    style = WyuType.footnote2,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                )
            }
        } else {
            Text(
                text = "每次查询会自动记录读数，积累 2 条以上后显示趋势。",
                style = WyuType.footnote1,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCell(
                label = "近 7 日日均",
                value = stats.dailyUsageKwh?.let { "${formatKwh(it)} 度" } ?: "—",
                modifier = Modifier.weight(1f),
            )
            StatCell(
                label = "本月用电",
                value = stats.monthUsageKwh?.let { "${formatKwh(it)} 度" } ?: "—",
                modifier = Modifier.weight(1f),
            )
            StatCell(
                label = "本月电费",
                value = stats.monthCostYuan?.let { formatYuan(it) } ?: "—",
                modifier = Modifier.weight(1f),
            )
        }
        if (stats.daysLeft != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "按近期用电速度，当前剩余电量约可用 ${formatDays(stats.daysLeft)}",
                style = WyuType.footnote1,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = WyuColorScheme.current.surfaceVariant.copy(alpha = 0.45f),
        contentColor = WyuColorScheme.current.onSurfaceVariantSummary,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = value,
                style = WyuType.footnote1,
                fontWeight = FontWeight.Medium,
                color = WyuColorScheme.current.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = WyuType.footnote2,
            )
        }
    }
}

@Composable
private fun RemainingSparkline(values: List<Float>, modifier: Modifier = Modifier) {
    val lineColor = WyuColorScheme.current.primary
    val fillColor = lineColor.copy(alpha = 0.12f)
    val gridColor = WyuColorScheme.current.dividerLine.copy(alpha = 0.6f)
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minValue = values.minOrNull() ?: return@Canvas
        val maxValue = values.maxOrNull() ?: return@Canvas
        val span = (maxValue - minValue).coerceAtLeast(0.5f)
        val padding = 6.dp.toPx()
        val chartHeight = size.height - padding * 2
        val stepX = size.width / (values.size - 1)

        fun point(index: Int): Offset {
            val x = stepX * index
            val y = padding + (1f - (values[index] - minValue) / span) * chartHeight
            return Offset(x, y)
        }

        for (i in 0..2) {
            val y = padding + chartHeight * i / 2f
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f,
            )
        }

        val linePath = Path()
        values.indices.forEach { index ->
            val p = point(index)
            if (index == 0) linePath.moveTo(p.x, p.y) else linePath.lineTo(p.x, p.y)
        }
        val areaPath = Path().apply {
            addPath(linePath)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(path = areaPath, color = fillColor)
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        drawCircle(
            color = lineColor,
            radius = 3.dp.toPx(),
            center = point(values.lastIndex),
        )
    }
}

/**
 * Holds the outgoing value briefly, then crossfades it with a Gaussian blur so
 * refreshed readings do not snap. Only the value itself is blurred; the card
 * surface and the static labels stay untouched.
 *
 * The outgoing value is the only one with a blur effect: it keeps the original
 * `0 -> ElecValueBlurDp` defocus curve while fading out. The incoming value
 * simply fades in sharp, so the transition owns at most one RenderEffect
 * instead of blurring both texts in parallel.
 */
@Composable
private fun <T> BlurredValue(
    value: T,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    var current by remember { mutableStateOf(value) }
    var previous by remember { mutableStateOf<T?>(null) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(value) {
        if (value == current) {
            if (previous != null) {
                progress.animateTo(1f, tween(ElecValueFadeMillis))
                previous = null
            }
            return@LaunchedEffect
        }
        delay(ElecValueHoldMillis)
        previous = current
        current = value
        progress.snapTo(0f)
        progress.animateTo(1f, tween(ElecValueFadeMillis))
        previous = null
    }
    Box(modifier = modifier.animateContentSize(tween(ElecValueFadeMillis))) {
        Box(modifier = Modifier.alpha(progress.value)) {
            content(current)
        }
        previous?.let { old ->
            // progress=0 时 blur(0.dp) 不创建效果层；之后旧值一边模糊一边淡出。
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .alpha(1f - progress.value)
                    .blur(
                        radius = (ElecValueBlurDp * progress.value).dp,
                        edgeTreatment = BlurredEdgeTreatment.Unbounded,
                    ),
            ) {
                content(old)
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String?,
    animateValue: Boolean = false,
) {
    if (value.isNullOrBlank()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = WyuType.body2,
            color = LocalContentColor.current.copy(alpha = 0.7f),
        )
        Spacer(Modifier.width(16.dp))
        if (animateValue) {
            BlurredValue(value = value) { text ->
                Text(
                    text = text,
                    style = WyuType.body2,
                    fontWeight = FontWeight.Bold,
                )
            }
        } else {
            Text(
                text = value,
                style = WyuType.body2,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

