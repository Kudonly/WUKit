package com.wyutools.app.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wyutools.app.auth.AuthViewModel
import com.wyutools.app.auth.JxglStatus
import com.wyutools.app.auth.MeUiState
import com.wyutools.app.auth.SsoStudentCard
import com.wyutools.app.auth.stripStudentCardLabel
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import kotlinx.coroutines.launch

@Composable
fun MeContent(
    vm: AuthViewModel,
    onLogin: () -> Unit,
    onOpenJxgl: () -> Unit,
    scrollState: ScrollState,
    topInset: Dp,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val ui by vm.ui.collectAsState()
    val demoMode by vm.demoMode.collectAsState()
    val studentCard by vm.studentCard.collectAsState()
    var showLogout by remember { mutableStateOf(false) }

    WyuNoticeToast(ui.notice) { vm.consumeNotice() }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            ui.loggedIn -> {
                LoggedInContent(
                    ui = ui,
                    demoMode = demoMode,
                    studentCard = studentCard,
                    onOpenJxgl = onOpenJxgl,
                    onRetryJxgl = vm::retryJxgl,
                    onLogout = { showLogout = true },
                    scrollState = scrollState,
                    topPadding = topInset,
                    bottomInset = bottomInset,
                )
            }

            else -> {
                LoggedOutContent(
                    loginError = ui.loginError,
                    // Session restore is the same "working on it" state as an
                    // auto-login retry. Keep the cards on screen and put the
                    // spinner inside the login card instead of blanking the page.
                    autoLoggingIn = ui.restoring || ui.autoLoggingIn,
                    restoring = ui.restoring,
                    onLogin = onLogin,
                    scrollState = scrollState,
                    topPadding = topInset,
                    bottomInset = bottomInset,
                )
            }
        }
    }

    WyuConfirmDialog(
        show = showLogout,
        title = "退出登录",
        message = "退出后将清除本机保存的登录会话，已记住的密码会保留。",
        confirmText = "退出",
        destructive = true,
        onDismiss = { showLogout = false },
        onConfirm = {
            showLogout = false
            vm.logout()
        },
    )
}

@Composable
private fun LoggedOutContent(
    loginError: String?,
    autoLoggingIn: Boolean,
    restoring: Boolean,
    onLogin: () -> Unit,
    scrollState: ScrollState,
    topPadding: Dp,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(topPadding))
        Card(insideMargin = PaddingValues(8.dp),glassChildren = true, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(WyuColorScheme.current.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                        tint = WyuColorScheme.current.onSurfaceVariantSummary,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = when {
                        restoring -> "正在恢复登录"
                        autoLoggingIn -> "正在自动登录"
                        else -> "尚未登录"
                    },
                    style = WyuType.title4,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        restoring -> "正在读取本机登录状态，请稍候…"
                        autoLoggingIn -> "登录状态已失效，正在使用本机保存的密码重新登录…"
                        else -> "登录统一身份认证后，可连接并打开教务系统"
                    },
                    style = WyuType.body2,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
                if (loginError != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = loginError,
                        style = WyuType.footnote1,
                        color = WyuColorScheme.current.error,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(20.dp))
                if (autoLoggingIn) {
                    CircularProgressIndicator(
                        size = 26.dp,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Button(
                        onClick = onLogin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        minHeight = 48.dp,
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text("登录")
                    }
                }
            }
        }

        Card(insideMargin = PaddingValues(8.dp),modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                InfoRow(
                    icon = Icons.Outlined.School,
                    title = "教务系统",
                    description = "登录后自动建立教务系统会话，可一键打开教务系统。",
                )
            }
        }
        Card(insideMargin = PaddingValues(8.dp),modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                InfoRow(
                    icon = Icons.Outlined.Lock,
                    title = "隐私说明",
                    description = "勾选记住密码后，密码使用系统密钥库加密保存在本机；不勾选则仅用于本次登录。",
                )
            }
        }
        Card(insideMargin = PaddingValues(8.dp),modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                InfoRow(
                    icon = Icons.Outlined.VerifiedUser,
                    title = "统一身份认证",
                    description = "使用学校统一认证账号，与学校门户、教务系统密码一致。",
                )
            }
        }

        Text(
            text = "登录状态过期且已记住密码时，会自动重新登录。",
            style = WyuType.footnote1,
            color = WyuColorScheme.current.onSurfaceVariantSummary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(bottomInset + 24.dp))
    }
}

@Composable
private fun LoggedInContent(
    ui: MeUiState,
    demoMode: Boolean,
    studentCard: SsoStudentCard?,
    onOpenJxgl: () -> Unit,
    onRetryJxgl: () -> Unit,
    onLogout: () -> Unit,
    scrollState: ScrollState,
    topPadding: Dp,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val profile = ui.profile
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val avatar by WyuAvatar.avatar.collectAsState()
    var importingAvatar by remember { mutableStateOf(false) }
    var avatarCropSource by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(Unit) { WyuAvatar.ensureLoaded(context) }
    val pickAvatar = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                importingAvatar = true
                val bitmap = WyuAppearance.decodeWallpaperForCrop(context, uri)
                importingAvatar = false
                if (bitmap == null) {
                    Toast.makeText(context, "无法读取所选图片", Toast.LENGTH_SHORT).show()
                } else {
                    // 和壁纸同一套裁切编辑器，只是视口换成正方形。
                    avatarCropSource = bitmap
                }
            }
        }
    }
    val openAvatarPicker = {
        if (!importingAvatar) {
            pickAvatar.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        }
    }
    avatarCropSource?.let { source ->
        WyuWallpaperCropDialog(
            bitmap = source,
            square = true,
            title = "裁切头像",
            onCancel = { avatarCropSource = null },
            onConfirm = { crop ->
                avatarCropSource = null
                scope.launch {
                    importingAvatar = true
                    val ok = WyuAvatar.setAvatar(context, source, crop)
                    importingAvatar = false
                    if (!ok) {
                        Toast.makeText(context, "无法保存所选图片", Toast.LENGTH_SHORT).show()
                    }
                }
            },
        )
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(topPadding))
        if (profile != null) {
            // 教务「信息查询 → 学籍卡片」是主来源；统一认证资料只在卡片还没
            // 拉到时兜底，避免刚登录/网络异常时信息卡片空着。
            val fallback = collegeAndMajor(if (demoMode) DemoDept else profile.dept)
            val name = if (demoMode) {
                DemoName
            } else {
                stripStudentCardLabel(studentCard?.name) ?: stripStudentCardLabel(profile.name) ?: "同学"
            }
            val account = if (demoMode) {
                DemoAccount
            } else {
                stripStudentCardLabel(studentCard?.account)
                    ?: stripStudentCardLabel(profile.account)
                    ?: "—"
            }
            val college = if (demoMode) {
                DemoCollege
            } else {
                stripStudentCardLabel(studentCard?.college) ?: fallback.first
            }
            val major = if (demoMode) {
                DemoMajor
            } else {
                stripStudentCardLabel(studentCard?.major) ?: fallback.second
            }
            val className = if (demoMode) {
                DemoClass
            } else {
                stripStudentCardLabel(studentCard?.className) ?: "—"
            }
            Card(insideMargin = PaddingValues(8.dp),modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(WyuColorScheme.current.primaryContainer)
                            .clickable(onClick = openAvatarPicker),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (avatar != null) {
                            Image(
                                bitmap = avatar!!,
                                contentDescription = "头像",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Text(
                                text = name.take(1),
                                style = WyuType.title2,
                                color = WyuColorScheme.current.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (importingAvatar) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.35f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    size = 22.dp,
                                    strokeWidth = 2.dp,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = name,
                        style = WyuType.title3,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProfileDatumCard("学号", account)
                ProfileDatumCard("学院", college)
                ProfileDatumCard("专业", major)
                ProfileDatumCard("班级", className)
            }
        }

        Card(insideMargin = PaddingValues(8.dp),modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(WyuColorScheme.current.tertiaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.School,
                            contentDescription = null,
                            tint = WyuColorScheme.current.onTertiaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.size(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "教务系统",
                            style = WyuType.headline2,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = jxglStatusText(ui.jxglStatus),
                            style = WyuType.footnote1,
                            color = jxglStatusColor(ui.jxglStatus),
                        )
                    }
                    when (ui.jxglStatus) {
                        JxglStatus.Connecting -> {
                            CircularProgressIndicator(
                                size = 22.dp,
                                strokeWidth = 2.dp,
                            )
                        }

                        JxglStatus.Ready -> {
                            // 会话已经在，再点就是重建一次（旧的 JSESSIONID 可能已被踢掉）。
                            ActionChip(text = "重新连接", onClick = onRetryJxgl)
                        }

                        else -> {
                            ActionChip(text = "连接", onClick = onRetryJxgl)
                        }
                    }
                }
                when (ui.jxglStatus) {
                    JxglStatus.Failed -> {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = ui.jxglError ?: "教务系统连接失败。",
                            style = WyuType.footnote1,
                            color = WyuColorScheme.current.error,
                        )
                    }

                    else -> Unit
                }
            }
        }

        Button(
            onClick = onLogout,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            minHeight = 48.dp,
            colors = ButtonDefaults.buttonColors(
                color = WyuColorScheme.current.errorContainer,
                contentColor = WyuColorScheme.current.error,
            ),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Logout,
                contentDescription = null,
                tint = WyuColorScheme.current.error,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(8.dp))
            Text("退出登录", color = WyuColorScheme.current.error)
        }
        Spacer(Modifier.height(bottomInset + 24.dp))
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    title: String,
    description: String,
) {
    Row {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = WyuColorScheme.current.primary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.size(12.dp))
        Column {
            Text(
                text = title,
                style = WyuType.headline2,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = description,
                style = WyuType.footnote1,
                color = WyuColorScheme.current.onSurfaceVariantSummary,
            )
        }
    }
}

private const val DemoName = "演示同学"
private const val DemoAccount = "20230001"
private const val DemoCollege = "示例学院"
private const val DemoMajor = "示例专业"
private const val DemoClass = "示例班级"
private const val DemoDept = "示例学院/示例专业"

/** 我的信息独立小卡：左侧类别、右侧内容，内容过长时右对齐换行完整显示。 */
@Composable
private fun ProfileDatumCard(label: String, value: String) {
    Card(insideMargin = PaddingValues(8.dp),modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.Top,
        ) {
        Text(
            text = label,
            style = WyuType.footnote1,
            color = WyuColorScheme.current.onSurfaceVariantSummary,
            modifier = Modifier.width(56.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value.ifBlank { "—" },
            style = WyuType.body2,
            fontWeight = FontWeight.Medium,
            color = WyuColorScheme.current.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
        }
    }
}

/** 学历、年份这类不指向具体学院或专业的字段。 */
private val DeptNoise = setOf(
    "本科", "本科生", "研究生", "硕士", "硕士生", "博士", "博士生", "专科", "专科生", "预科", "预科生",
)
private val YearOnly = Regex("""\d{4}级?""")
private val ClassPrefix = Regex("""^20\d{2}级\s*""")
private val ClassSuffix = Regex("""\s*\d+班$""")

private fun isDeptNoise(part: String): Boolean =
    part in DeptNoise || part.matches(YearOnly)

/**
 * 从 ehall 的 deptName 拼串里分离学院与专业。示例串：
 * 「本科生/示例学院/2025/示例专业/2025级示例专业1班」。
 * 学院取带「学院/学部」的段，专业取剥掉「20xx级…N班」后的专业段；
 * 学历、年份、班级这类噪声不进任何一栏。
 */
private fun collegeAndMajor(raw: String?): Pair<String, String> {
    val parts = deptParts(raw)
    if (parts.isEmpty()) return "—" to "—"
    val college = parts.firstOrNull { it.contains("学院") || it.contains("学部") }
        ?: parts.firstOrNull { it.endsWith("系") }
    val major = parts.asSequence()
        .filter { it != college && !isDeptNoise(it) }
        .mapNotNull(::majorName)
        .firstOrNull()
    return (college ?: "—") to (major ?: "—")
}

/** 归成纯专业名：去掉年级前缀、班级后缀与「专业」二字，空值或噪声返回 null。 */
private fun majorName(part: String): String? {
    val cleaned = part
        .replace(ClassPrefix, "")
        .replace(ClassSuffix, "")
        .trim()
        .removeSuffix("专业")
        .trim()
    return cleaned.takeIf { it.isNotEmpty() && !isDeptNoise(it) }
}

/** 把「学院/专业」拆成去重后的简洁片段，过滤已被更长片段覆盖的重复项。 */
private fun deptParts(raw: String?): List<String> {
    val parts = raw?.split('/', '·', '、', ',', '，', '|', '｜')
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?.distinct()
        ?: return emptyList()
    if (parts.isEmpty()) return emptyList()
    return parts
        .filter { part ->
            parts.none { other -> other.length > part.length && other.contains(part) }
        }
}

private fun jxglStatusText(status: JxglStatus): String = when (status) {
    JxglStatus.Idle -> "尚未连接"
    JxglStatus.Connecting -> "正在建立会话…"
    JxglStatus.Ready -> "会话已建立"
    JxglStatus.Failed -> "连接失败"
}

@Composable
private fun jxglStatusColor(status: JxglStatus) = when (status) {
    JxglStatus.Ready -> WyuColorScheme.current.primary
    JxglStatus.Failed -> WyuColorScheme.current.error
    else -> WyuColorScheme.current.onSurfaceVariantSummary
}
