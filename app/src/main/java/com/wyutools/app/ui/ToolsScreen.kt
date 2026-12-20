package com.wyutools.app.ui

import android.graphics.Rect
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wyutools.app.schedule.ScheduleFocus
import kotlinx.coroutines.launch
import androidx.compose.material3.Text
import kotlin.math.roundToInt

@Composable
fun ToolsContent(
    scrollState: ScrollState,
    topInset: Dp,
    bottomInset: Dp,
    tools: List<WyuTool>,
    scheduleFocus: ScheduleFocus?,
    scheduleWeek: Int,
    todayTodoCount: Int,
    /** 今日的课有几节；null 表示还没有课表（未登录或未加载）。 */
    todayCourseCount: Int?,
    onOpen: (WyuTool, SharedCardSnapshot?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp),
    ) {
        // MeContent starts its first card at topInset + 8dp column padding
        // + 14dp spacedBy, so match that exact offset here.
        Spacer(Modifier.height(topInset + 22.dp))
        tools.forEachIndexed { index, tool ->
            // Keep only the first two primary cards live while a transition is
            // running; the rest fall back to solid glass until it lands.
            val primaryGlass = index < 2
            when (tool) {
                WyuTool.Schedule -> ScheduleToolEntry(
                    route = tool.route,
                    focus = scheduleFocus,
                    week = scheduleWeek,
                    keepLiveGlassInTransition = primaryGlass,
                    onClick = { snap -> onOpen(tool, snap) },
                )

                WyuTool.Today -> TodayToolEntry(
                    route = tool.route,
                    todoCount = todayTodoCount,
                    courseCount = todayCourseCount,
                    keepLiveGlassInTransition = primaryGlass,
                    onClick = { snap -> onOpen(tool, snap) },
                )

                else -> ToolEntry(
                    route = tool.route,
                    icon = tool.icon,
                    title = tool.title,
                    summary = tool.summary,
                    keepLiveGlassInTransition = primaryGlass,
                    onClick = { snap -> onOpen(tool, snap) },
                )
            }
            Spacer(Modifier.height(12.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = if (tools.isEmpty()) {
                "常用还没有卡片，用右上角的卡片按钮从「更多」里挑几个"
            } else {
                "更多工具可在「更多」页查看与管理"
            },
            style = WyuType.footnote1,
            color = WyuColorScheme.current.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(bottomInset + 24.dp))
    }
}

@Composable
private fun ToolCard(
    onClick: (SharedCardSnapshot?) -> Unit,
    route: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = WyuCardCornerRadius,
    color: Color? = null,
    contentColor: Color? = null,
    keepLiveGlassInTransition: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cardColors = if (color != null && contentColor != null) {
        CardDefaults.defaultColors(color = color, contentColor = contentColor)
    } else {
        CardDefaults.defaultColors()
    }
    val graphicsLayer = rememberGraphicsLayer()
    val surfacePool = LocalWyuMorphSurfacePool.current
    // 仅这张共享元素卡：pool中的live layer只在进入共享角色时录制一帧，
    // 动画期间像预载玻璃图一样静态回放；其它容器页玻璃卡完全不受影响。
    val liveFrameSealed = remember { booleanArrayOf(false) }
    val liveHiddenSeen = remember { booleanArrayOf(false) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val radiusPx = with(density) { cornerRadius.toPx() }
    val cardBounds = remember { Rect() }
    var launching by remember { mutableStateOf(false) }
    val openCard: () -> Unit = {
        WyuMorphPageState.interruptMorph()
        if (cardBounds.isEmpty || launching) {
            if (!launching) onClick(null)
        } else {
            launching = true
            // 只为两套原有填充算法取纹理（底行 footStrip / 表面列 artwork）。
            // 卡片表面本身仍是 live RenderNode，绝不再作为遮罩绘制。
            scope.launch {
                val bitmap = runCatching {
                    graphicsLayer.toImageBitmap().asAndroidBitmap()
                }.getOrNull()
                val surface = surfacePool?.acquireNew(route)
                if (bitmap != null && surface != null) {
                    runCatching { buildMorphFillTexture(bitmap) }
                        .getOrNull()
                        ?.let(surface::updateFillTexture)
                }
                launching = false
                onClick(
                    surface?.let { live ->
                        SharedCardSnapshot(
                            bounds = Rect(cardBounds),
                            radiusPx = radiusPx,
                            surface = live,
                            fillColors = listOf(cardColors.color),
                        )
                    },
                )
            }
        }
    }
    Card(
        onClick = openCard,
        keepLiveGlassInTransition = keepLiveGlassInTransition,
        modifier = modifier
            // The card in flight leaves its slot empty; layout stays put so the
            // morph target never shifts.
            .graphicsLayer {
                // Live shared element: never blank the source while flying —
                // the overlay covers it, and the real node must stay drawable
                // so its persistent RenderNode keeps the current card pixels.
                alpha = 1f
            }
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInWindow()
                cardBounds.set(
                    bounds.left.roundToInt(),
                    bounds.top.roundToInt(),
                    bounds.right.roundToInt(),
                    bounds.bottom.roundToInt(),
                )
            }
            .drawWithContent {
                val live = surfacePool?.surfaceFor(route)
                if (live != null) {
                    val hiddenNow = WyuMorphPageState.flyingRoute == route
                    if (hiddenNow != liveHiddenSeen[0]) {
                        // Opening→return handoff or handed back to live home:
                        // allow exactly one fresh preload frame from the real node.
                        liveHiddenSeen[0] = hiddenNow
                        liveFrameSealed[0] = false
                    }
                    // Opening: seal the source-only preload frame so the shared
                    // element shows static glass at its original position.
                    // Return (hiddenNow): keep recording every draw from the real
                    // home node — sealing there was the probabilistic stale
                    // background that snapped back to normal only at the end.
                    if (!hiddenNow && !liveFrameSealed[0]) {
                        live.layer.record { this@drawWithContent.drawContent() }
                        live.markRecorded()
                        liveFrameSealed[0] = true
                    } else if (hiddenNow) {
                        live.layer.record { this@drawWithContent.drawContent() }
                        live.markRecorded()
                        liveFrameSealed[0] = false
                    }
                    if (!hiddenNow) drawLayer(live.layer)
                } else {
                    liveFrameSealed[0] = false
                    liveHiddenSeen[0] = false
                    graphicsLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(graphicsLayer)
                }
            },
        insideMargin = PaddingValues(0.dp),
        cornerRadius = cornerRadius,
        colors = cardColors,
    ) {
        content()
    }
}

@Composable
private fun ToolEntry(
    route: String,
    icon: ImageVector,
    title: String,
    summary: String,
    keepLiveGlassInTransition: Boolean,
    onClick: (SharedCardSnapshot?) -> Unit,
) {
    ToolCard(
        onClick = onClick,
        route = route,
        keepLiveGlassInTransition = keepLiveGlassInTransition,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
                tint = WyuColorScheme.current.primary,
            )
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    style = WyuType.headline2,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    style = WyuType.footnote1,
                    color = WyuColorScheme.current.onSurfaceVariantSummary,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = WyuColorScheme.current.onSurfaceVariantActions,
            )
        }
    }
}

/**
 * 今日在常用页的卡片。它比其它工具多一行「数字」：今天还有几项待办、几节课，
 * 不进页面就能看出来——这正是把它放上常用页的意义。
 */
@Composable
private fun TodayToolEntry(
    route: String,
    todoCount: Int,
    courseCount: Int?,
    keepLiveGlassInTransition: Boolean,
    onClick: (SharedCardSnapshot?) -> Unit,
) {
    val primary = WyuColorScheme.current.primary
    val secondary = WyuColorScheme.current.onSurfaceVariantSummary
    val onSurface = WyuColorScheme.current.onSurface
    val number = SpanStyle(fontWeight = FontWeight.SemiBold, color = onSurface)
    val summary = buildAnnotatedString {
        withStyle(number) { append(todoCount.toString()) }
        append(" 项待办 · ")
        if (courseCount == null) {
            // 没有课表就说「未导入」，比显示 0 节诚实。
            append("课表未导入")
        } else {
            withStyle(number) { append(courseCount.toString()) }
            append(" 节课")
        }
    }
    ToolCard(
        onClick = onClick,
        route = route,
        keepLiveGlassInTransition = keepLiveGlassInTransition,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Today,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
                tint = primary,
            )
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "今日",
                    style = WyuType.headline2,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    style = WyuType.footnote1,
                    color = secondary,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = WyuColorScheme.current.onSurfaceVariantActions,
            )
        }
    }
}

@Composable
private fun ScheduleToolEntry(
    route: String,
    focus: ScheduleFocus?,
    week: Int,
    keepLiveGlassInTransition: Boolean,
    onClick: (SharedCardSnapshot?) -> Unit,
) {
    val primary = WyuColorScheme.current.primary
    val onSurface = WyuColorScheme.current.onSurface
    val secondary = WyuColorScheme.current.onSurfaceVariantSummary
    val course = focus?.course
    val ongoing = focus?.ongoing == true
    val status = when {
        focus == null -> "今天没有课了"
        ongoing -> "正在上课"
        else -> "接下来"
    }
    val detail = course?.let {
        buildList {
            add(it.compactTimeText())
            val room = it.roomForWeek(week)
            if (room.isNotBlank()) add(room)
        }.filter { it.isNotBlank() }.joinToString(" · ")
    }.orEmpty().ifBlank { "好好休息吧！( ˘ω˘ )" }

    ToolCard(
        onClick = onClick,
        route = route,
        keepLiveGlassInTransition = keepLiveGlassInTransition,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    tint = primary,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "课表",
                    style = WyuType.headline2,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.weight(1f))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = WyuColorScheme.current.onSurfaceVariantActions,
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = status,
                style = WyuType.footnote1,
                fontWeight = FontWeight.SemiBold,
                color = if (ongoing) primary else secondary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = course?.name ?: "没有课哦",
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold,
                color = onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = detail,
                style = WyuType.footnote1,
                color = secondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
