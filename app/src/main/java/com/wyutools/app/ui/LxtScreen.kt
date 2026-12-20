package com.wyutools.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wyutools.app.lxt.LxtApi
import com.wyutools.app.lxt.LxtUiState
import com.wyutools.app.lxt.LxtViewModel
import com.wyutools.app.lxt.ValveUsing
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import kotlinx.coroutines.delay
import java.util.Locale

private fun formatCents(cents: Long): String =
    String.format(Locale.CHINA, "%.2f", cents / 100.0)

@Composable
fun LxtScreen(
    vm: LxtViewModel,
    onBack: () -> Unit,
) {
    val ui by vm.ui.collectAsState()
    val scrollState = rememberScrollState()
    val collapseFraction = rememberWyuCollapseFraction(scrollState)
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showValveDialog by remember { mutableStateOf(false) }
    var showBindSheet by remember { mutableStateOf(false) }
    var bindForValve by remember { mutableStateOf(false) }
    var bindLevel by remember { mutableIntStateOf(0) }
    // 顶栏原本是「刷新」「退出」并排两颗玻璃钮，收成一颗「更多」，点开是玻璃菜单。
    var showActions by remember { mutableStateOf(false) }
    val actionsAnchor = rememberWyuTopBarMenuAnchor()
    val actionsEnabled = !ui.balanceBusy && !ui.valveChecking && !ui.valveBusy
    val actionsEntries = remember(ui.token, actionsEnabled) {
        if (ui.token == null) {
            emptyList()
        } else {
            listOf(
                wyuMenuGroup(
                    DropdownItem(
                        text = if (actionsEnabled) "刷新" else "正在刷新…",
                        enabled = actionsEnabled,
                        onClick = { vm.refreshAll() },
                    ),
                ),
                wyuMenuGroup(
                    (DropdownItem(text = "退出登录", onClick = { showLogoutDialog = true })),
                ),
            )
        }
    }

    LaunchedEffect(Unit) { vm.onLxtEntered() }
    WyuNoticeToast(ui.message) { vm.consumeMessage() }
    OnResumeEffect { vm.onLxtResumed() }

    WyuPageScaffold(
        progress = { collapseFraction.value },
        maskCollapseHeight = WyuLargeTitleHeight,
        topBar = {
            WyuActionBar(
                title = "洗澡",
                collapsedFraction = { collapseFraction.value },
                navigationIcon = {
                    WyuTopBarIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        onClick = onBack,
                    )
                },
                actions = {
                    if (ui.token != null) {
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
            Spacer(Modifier.height(padding.calculateTopPadding()))
            Spacer(Modifier.height(12.dp))
            if (ui.token == null) {
                LoginCard(ui = ui, vm = vm)
            } else {
                // 冷水余额在上、热水余额在下：冷水是日常大头，热水附带开阀操作。
                MergedBalanceCard(
                    ui = ui,
                    onEditCold = {
                        bindForValve = false
                        bindLevel = 0
                        vm.startBind(false)
                        showBindSheet = true
                    },
                    onEditHot = {
                        bindForValve = true
                        bindLevel = 0
                        vm.startBind(true)
                        showBindSheet = true
                    },
                    onOpenValve = { showValveDialog = true },
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "账号使用乐校园通，充值请到支付宝",
                    style = WyuType.footnote1,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                    // 与顶栏大标题对齐：页面 16dp 页边距 + 12dp。
                    modifier = Modifier.padding(start = WyuTextInset - 16.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    LxtBindSheet(
        vm = vm,
        visible = showBindSheet,
        forValve = bindForValve,
        level = bindLevel,
        onLevelChange = { bindLevel = it },
        onDismiss = { showBindSheet = false },
    )

    WyuConfirmDialog(
        show = showLogoutDialog,
        title = "退出登录",
        message = "退出后需要重新登录，确定吗？",
        confirmText = "退出",
        destructive = true,
        onDismiss = { showLogoutDialog = false },
        onConfirm = {
            showLogoutDialog = false
            vm.logout()
        },
    )

    val valveTarget = ui.valveDevice?.let { device ->
        (device.buildingName + device.roomName).ifBlank { device.machineId }
    }.orEmpty()
    WyuConfirmDialog(
        show = showValveDialog,
        title = "开启热水阀",
        message = "将为「$valveTarget」开启热水阀，开阀后开始计费，请在洗澡机上结束用水。",
        confirmText = "开阀",
        onDismiss = { showValveDialog = false },
        onConfirm = {
            showValveDialog = false
            vm.openValve()
        },
    )

    WyuConfirmDialog(
        show = ui.valveResumePrompt && ui.token != null && ui.valveDevice != null,
        title = "继续开启热水阀",
        message = "登录已恢复。是否为「$valveTarget」开启热水阀？开阀后开始计费，请在洗澡机上结束用水。",
        confirmText = "继续开阀",
        onDismiss = vm::dismissValveResume,
        onConfirm = {
            vm.dismissValveResume()
            vm.openValve()
        },
    )

}

@Composable
private fun LoginCard(ui: LxtUiState, vm: LxtViewModel) {
    var passwordVisible by remember { mutableStateOf(false) }
    val rememberToggle = hapticClick(enabled = !ui.loginBusy) {
        vm.setRememberPassword(!ui.rememberPassword)
    }
    val reloadCaptcha = hapticClick { vm.loadCaptcha() }
    Card(
        glassChildren = true,
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(WyuColorScheme.current.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.WaterDrop,
                    contentDescription = null,
                    tint = WyuColorScheme.current.onPrimaryContainer,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("登录洗澡", style = WyuType.title2)
                Text(
                    "使用乐校通账号登录",
                    style = WyuType.footnote1,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        TextField(
            value = ui.account,
            onValueChange = vm::setAccount,
            modifier = Modifier.fillMaxWidth(),
            placeholder = "学号 / 手机号",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        )
        Spacer(Modifier.height(12.dp))
        TextField(
            value = ui.password,
            onValueChange = vm::setPassword,
            modifier = Modifier.fillMaxWidth(),
            placeholder = "密码",
            visualTransformation = if (passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailing = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) {
                            Icons.Outlined.VisibilityOff
                        } else {
                            Icons.Outlined.Visibility
                        },
                        contentDescription = "切换密码可见性",
                    )
                }
            },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !ui.loginBusy,
                ) {
                    rememberToggle()
                }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                state = if (ui.rememberPassword) ToggleableState.On else ToggleableState.Off,
                onClick = null,
            )
            Spacer(Modifier.width(4.dp))
            Text("记住密码", style = WyuType.body2)
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextField(
                value = ui.captchaCode,
                onValueChange = vm::setCaptchaCode,
                modifier = Modifier.weight(1f),
                placeholder = "验证码",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Spacer(Modifier.width(12.dp))
            val captchaBitmap = ui.captchaBitmap
            Box(
                modifier = Modifier
                    .size(width = 128.dp, height = 56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(WyuColorScheme.current.surfaceVariant)
                    .border(
                        width = 1.dp,
                        color = WyuColorScheme.current.outline.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(10.dp),
                    )
                    .clickable(onClick = reloadCaptcha),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    ui.captchaLoading -> CircularProgressIndicator(
                        size = 20.dp,
                        strokeWidth = 2.dp,
                    )

                    captchaBitmap != null -> Image(
                        bitmap = captchaBitmap.asImageBitmap(),
                        contentDescription = "验证码",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                        contentScale = ContentScale.Fit,
                    )

                    else -> Text(
                        text = "获取验证码",
                        style = WyuType.footnote2,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "看不清？点击图片换一张",
            style = WyuType.footnote1,
            color = WyuColorScheme.current.onSurfaceVariantSummary,
        )
        ui.loginError?.let { error ->
            Spacer(Modifier.height(12.dp))
            Text(
                text = error,
                color = WyuColorScheme.current.error,
                style = WyuType.footnote1,
            )
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = vm::login,
            enabled = !ui.loginBusy,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColorsPrimary(),
        ) {
            if (ui.loginBusy) {
                CircularProgressIndicator(
                    size = 20.dp,
                    strokeWidth = 2.dp,
                    colors = ProgressIndicatorDefaults.progressIndicatorColors(
                        foregroundColor = WyuColorScheme.current.onPrimary,
                    ),
                )
            } else {
                Text("登录")
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "密码仅用于向热水平台换取登录凭证；勾选记住密码后使用系统密钥库加密保存在本机。",
            style = WyuType.footnote1,
            color = WyuColorScheme.current.onSurfaceVariantSummary,
        )
    }
}

/** 宿舍号小标签：标题旁边一枚浅底胶囊，没绑定时显示「未绑定宿舍」。 */
@Composable
private fun DormTag(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(WyuColorScheme.current.surfaceVariant.copy(alpha = 0.7f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = WyuType.body2,
            color = WyuColorScheme.current.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 余额卡的标题行：放大后的标题 + 宿舍号 + 宿舍号旁的「修改」按钮。 */
@Composable
private fun BalanceTitle(
    title: String,
    room: String?,
    onEdit: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = WyuType.title3,
            fontWeight = FontWeight.SemiBold,
            color = WyuColorScheme.current.onSurface,
        )
        Spacer(Modifier.width(8.dp))
        // 房间名过长时只压缩标签本身，保证右边的「修改」按钮不被挤出屏幕。
        DormTag(
            text = room ?: "未绑定宿舍",
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(8.dp))
        val editClick = hapticClick(action = onEdit)
        Text(
            text = "修改",
            style = WyuType.footnote1,
            fontWeight = FontWeight.Medium,
            color = WyuColorScheme.current.primary,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(WyuColorScheme.current.primary.copy(alpha = 0.12f))
                .clickable(onClick = editClick)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

/**
 * 余额数字：48sp + 最重字重，「元」退成 footnote 并跟数字基线对齐。
 * 热水、冷水共用这一套排版，合并成一张卡后余额是整页最醒目的信息。
 */
@Composable
private fun BalanceAmount(cents: Long?) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = cents?.let { formatCents(it) } ?: "—",
            style = WyuType.headline1.copy(fontSize = 48.sp, lineHeight = 54.sp),
            fontWeight = WyuEmphasisWeight,
            color = WyuColorScheme.current.onSurface,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "元",
            style = WyuType.footnote1,
            fontWeight = FontWeight.Medium,
            color = WyuColorScheme.current.onSurfaceVariantSummary,
            modifier = Modifier.padding(bottom = 10.dp),
        )
    }
}

/**
 * 冷水 + 热水合并成一张大卡片：冷热余额中间用横线隔开，各自的标题行
 * 旁边直接放宿舍号和「修改」按钮，不再单独占一张「修改宿舍」卡。
 */
@Composable
private fun MergedBalanceCard(
    ui: LxtUiState,
    onEditCold: () -> Unit,
    onEditHot: () -> Unit,
    onOpenValve: () -> Unit,
) {
    val coldRoom = ui.bind
        ?.let { "${it.buildingName}${it.roomName}".trim().ifBlank { null } }
    val hotRoom = ui.valveDevice
        ?.let { (it.buildingName + it.roomName).trim().ifBlank { null } }
    Card(
        glassChildren = true,
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
    ) {
        // 冷水在上、热水在下。
        BalanceTitle(title = "冷水余额", room = coldRoom, onEdit = onEditCold)
        Spacer(Modifier.height(6.dp))
        val coldError = ui.coldError
        when {
            ui.bind == null -> BalanceAmount(null)
            coldError != null -> Text(
                text = coldError,
                color = WyuColorScheme.current.error,
                style = WyuType.body2,
            )

            else -> BalanceAmount(ui.coldCent)
        }
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = WyuColorScheme.current.dividerLine)
        Spacer(Modifier.height(16.dp))

        BalanceTitle(title = "热水余额", room = hotRoom, onEdit = onEditHot)
        Spacer(Modifier.height(6.dp))
        val hotError = ui.hotError
        if (hotError != null) {
            Text(
                text = hotError,
                color = WyuColorScheme.current.error,
                style = WyuType.body2,
            )
        } else {
            BalanceAmount(ui.hotCent)
        }
        ui.valveUsing?.takeIf { ui.valveUsingActive }?.let { using ->
            Spacer(Modifier.height(10.dp))
            ValveUsingCapsule(using = using)
        }
        Spacer(Modifier.height(14.dp))
        val device = ui.valveDevice
        val remoteSupported = device != null &&
            device.deviceVer.isNotBlank() &&
            LxtApi.channelWay(device.deviceVer) != 0
        Text(
            text = when {
                device == null -> "先绑定浴室设备，才能远程开阀。"
                !remoteSupported -> "该设备不支持远程开阀，请现场操作。"
                else -> "结束用水请长按热水表按钮"
            },
            style = WyuType.footnote1,
            color = WyuColorScheme.current.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onOpenValve,
            enabled = remoteSupported && !ui.valveBusy && !ui.valveChecking,
            modifier = Modifier.fillMaxWidth(),
            minHeight = 48.dp,
            colors = ButtonDefaults.buttonColorsPrimary(),
        ) {
            if (ui.valveBusy) {
                CircularProgressIndicator(
                    size = 18.dp,
                    strokeWidth = 2.dp,
                    colors = ProgressIndicatorDefaults.progressIndicatorColors(
                        foregroundColor = WyuColorScheme.current.onPrimary,
                    ),
                )
                Spacer(Modifier.width(8.dp))
                Text("正在开阀…")
            } else {
                Icon(
                    Icons.Outlined.WaterDrop,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("热水开阀")
            }
        }
        if (ui.valveChecking) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(size = 14.dp, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "正在确认热水阀状态…",
                    style = WyuType.footnote1,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                )
            }
        }
    }
}

/** 「使用中」玻璃胶囊：放在热水余额下方，只显示状态与已用时长；
 *  已用时长本地每秒刷新，阀状态仍由进入/恢复页面和顶栏刷新校准。 */
@Composable
private fun ValveUsingCapsule(using: ValveUsing) {
    var now by remember(using.openTime) { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(using.openTime) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val minutes = ((now - using.openTime) / 60000L).coerceAtLeast(0)
    Card(
        cornerRadius = 12.dp,
        insideMargin = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
        compactGlass = true,
        colors = CardDefaults.defaultColors(
            color = WyuColorScheme.current.tertiaryContainer.copy(alpha = 0.6f),
            contentColor = WyuColorScheme.current.onTertiaryContainer,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(WyuColorScheme.current.onTertiaryContainer.copy(alpha = 0.8f)),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "使用中 · 已约 $minutes 分钟",
                style = WyuType.footnote2,
                color = WyuColorScheme.current.onTertiaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
