package com.classgap.bupt.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.classgap.bupt.AppUiState
import com.classgap.bupt.TimetableUiState
import com.classgap.bupt.data.BeijingTime
import com.classgap.bupt.data.Course
import com.classgap.bupt.data.CourseDates
import com.classgap.bupt.data.Curriculum
import com.classgap.bupt.data.DayInfo
import com.classgap.bupt.data.RoomNames
import com.classgap.bupt.data.RoomRules

private const val GRID_CELL_HEIGHT = 46
private const val GRID_PERIODS = 14

private data class CoursePalette(
    val bg: Color,
    val bar: Color,
    val fg: Color,
)

private fun coursePalette(colorIndex: Int): CoursePalette = when (colorIndex.mod(4)) {
    0 -> CoursePalette(bg = CobaltSoft, bar = Cobalt, fg = CobaltInk)
    1 -> CoursePalette(bg = SunSoft, bar = Color(0xFFF0A800), fg = SunDeep)
    2 -> CoursePalette(bg = CoralSoft, bar = Coral, fg = CoralDeep)
    else -> CoursePalette(bg = MintSoft, bar = Mint, fg = Color(0xFF0E6A46))
}

@Composable
fun TimetableScreen(
    state: AppUiState,
    timetableState: TimetableUiState,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onSelectWeek: (Int) -> Unit,
    onBackToCurrentWeek: () -> Unit,
    onRefresh: () -> Unit,
    onOpenRoom: (Course, String) -> Unit,
    embedded: Boolean = false,
) {
    val todayIso = remember(state.nowMillis) { BeijingTime.dateString(state.nowMillis) }
    var selectedCourse by remember { mutableStateOf<Course?>(null) }
    val curriculum = timetableState.curriculum
    val displayWeek = timetableState.selectedWeek ?: timetableState.currentWeek
    val selectedCur = curriculum
    val sortedCourses = remember(curriculum) {
        curriculum?.courses
            ?.sortedWith(compareBy<Course> { it.dayOfWeek }.thenBy { it.firstPeriod })
            .orEmpty()
    }

    LaunchedEffect(selectedCur?.week) {
        selectedCourse = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper),
    ) {
        if (!embedded) {
            TimetableHeader(
                state = timetableState,
                displayWeek = displayWeek,
                curriculum = curriculum,
                onRefresh = onRefresh,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = if (embedded) 10.dp else 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                timetableState.loading && timetableState.currentWeek == null -> {
                    item(key = "loading") {
                        TimetableLoadingCard("正在获取本学期课表…")
                    }
                }

                timetableState.error != null && timetableState.currentWeek == null -> {
                    item(key = "error") {
                        TimetableErrorCard(
                            message = timetableState.error,
                            onRetry = onRefresh,
                        )
                    }
                }

                timetableState.currentWeek != null -> {
                    item(key = "week_nav") {
                        WeekNavigator(
                            state = timetableState,
                            displayWeek = displayWeek ?: 1,
                            curriculum = curriculum,
                            onPrevWeek = onPrevWeek,
                            onNextWeek = onNextWeek,
                            onSelectWeek = onSelectWeek,
                            onBackToCurrentWeek = onBackToCurrentWeek,
                        )
                    }

                    val weekError = timetableState.weekError
                    if (!weekError.isNullOrBlank()) {
                        item(key = "week_error") {
                            TimetableMessageBanner(
                                message = weekError,
                                onRetry = onRefresh,
                            )
                        }
                    }
                    val refreshError = timetableState.error
                    if (!refreshError.isNullOrBlank()) {
                        item(key = "refresh_error") {
                            TimetableMessageBanner(
                                message = refreshError,
                                onRetry = onRefresh,
                            )
                        }
                    }

                    if (curriculum == null) {
                        item(key = "week_loading") {
                            val switchingWeek = timetableState.loadingWeek ?: displayWeek ?: 1
                            TimetableLoadingCard("正在读取第 $switchingWeek 周课表…")
                        }
                    } else {
                        item(key = "content") {
                            val switching = timetableState.loadingWeek != null
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .alpha(if (switching) 0.5f else 1f),
                            ) {
                                TimetableSummaryCard(
                                    curriculum = curriculum,
                                    onBackToCurrent = onBackToCurrentWeek,
                                )
                            }
                        }

                        item(key = "day_header") {
                            DayHeaderRow(cur = curriculum, todayIso = todayIso)
                        }

                        item(key = "grid") {
                            WeekGrid(
                                cur = curriculum,
                                todayIso = todayIso,
                                onCourseClick = { course -> selectedCourse = course },
                            )
                        }

                        if (curriculum.courses.isEmpty()) {
                            item(key = "empty") {
                                TimetableEmptyCard(
                                    title = if (curriculum.week == curriculum.currentWeek) {
                                        "本周没有课程安排"
                                    } else {
                                        "第 ${curriculum.week} 周没有课程"
                                    },
                                    body = if (curriculum.week == curriculum.currentWeek) {
                                        "可能是开学前或假期，享受一段没有课的空白时间。"
                                    } else {
                                        "试试切换其他教学周，或回到本周看看。"
                                    },
                                    actionLabel = if (curriculum.week != curriculum.currentWeek) "回到本周" else null,
                                    onAction = onBackToCurrentWeek,
                                )
                            }
                        } else {
                            item(key = "section_title") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "本周课程",
                                        color = Ink,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${curriculum.courses.size} 门",
                                        color = InkSoft,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                            items(
                                items = sortedCourses,
                                key = { course -> "${course.id}-${course.dayOfWeek}-${course.firstPeriod}" },
                            ) { course ->
                                CourseListRow(
                                    course = course,
                                    onClick = { selectedCourse = course },
                                )
                            }
                        }

                        item(key = "footnote") {
                            Text(
                                text = "课表来自北邮教务系统，仅显示本人课程。点击课块或课程可查看详情，并跳到该教室当天的 14 节安排。",
                                color = InkMuted,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    val course = selectedCourse
    if (course != null && selectedCur != null) {
        val openDate = selectedCur.dateForDay(course.dayOfWeek).ifBlank { null }
        CourseDetailSheet(
            course = course,
            dateIso = openDate,
            onDismiss = { selectedCourse = null },
            onOpenRoom = { date ->
                selectedCourse = null
                onOpenRoom(course, date)
            },
        )
    }
}

@Composable
private fun TimetableHeader(
    state: TimetableUiState,
    displayWeek: Int?,
    curriculum: Curriculum?,
    onRefresh: () -> Unit,
) {
    val busy = state.loading || state.loadingWeek != null
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(CobaltDeep, Cobalt))),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            HeaderRadar(modifier = Modifier.matchParentSize())
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrandMark(boxSize = 30.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "课隙",
                        color = White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 24.sp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(13.dp)
                            .background(White.copy(alpha = 0.3f)),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "个人课表",
                        color = White.copy(alpha = 0.74f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp,
                    )
                    Spacer(Modifier.weight(1f))
                    Surface(
                        onClick = onRefresh,
                        shape = RoundedCornerShape(50),
                        color = White.copy(alpha = 0.14f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    color = Sun,
                                    strokeWidth = 1.8.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    tint = White,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (busy) "读取中" else "刷新",
                                color = White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = curriculum?.let { CourseDates.semesterLabel(it.semesterId) }
                        ?: "按周查看个人课程安排",
                    color = White.copy(alpha = 0.78f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = displayWeek?.let { "第 $it 周" } ?: "我的课表",
                        color = White,
                        fontSize = 42.sp,
                        lineHeight = 42.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = curriculum?.let { "${it.courses.size} 门课 · ${it.totalPeriods} 节" }
                            ?: "按教学周查看课程",
                        color = White.copy(alpha = 0.86f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(bottom = 6.dp),
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = White.copy(alpha = 0.14f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Dot(Sun, 6.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when {
                                state.loadingWeek != null -> "正在切换到第 ${state.loadingWeek} 周…"
                                state.loading -> "正在获取本学期课表…"
                                else -> "左右切换教学周 · 点击课程看详情与教室安排"
                            },
                            color = White.copy(alpha = 0.94f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekNavigator(
    state: TimetableUiState,
    displayWeek: Int,
    curriculum: Curriculum?,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onSelectWeek: (Int) -> Unit,
    onBackToCurrentWeek: () -> Unit,
) {
    val minWeek = state.weeks.minOrNull() ?: 1
    val maxWeek = state.weeks.maxOrNull() ?: (curriculum?.maxWeek ?: 22)
    val weeks = state.weeks.ifEmpty { (minWeek..maxWeek).toList() }
    val switching = state.loadingWeek != null
    val range = curriculum?.days?.let { CourseDates.rangeForDays(it) }.orEmpty()
    val listState = rememberLazyListState()
    val selectedWeek = state.selectedWeek ?: displayWeek

    LaunchedEffect(selectedWeek, weeks) {
        val index = weeks.indexOf(selectedWeek)
        if (index >= 0) {
            listState.animateScrollToItem(index.coerceAtLeast(0))
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
        shadowElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WeekNavArrow(
                    glyph = "‹",
                    enabled = !switching && displayWeek > minWeek,
                    onClick = onPrevWeek,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "第 $displayWeek 周",
                            color = Ink,
                            fontSize = 22.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        if (displayWeek == state.currentWeek) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = SunSoft,
                            ) {
                                Text(
                                    text = "本周",
                                    color = SunDeep,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    if (range.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = range,
                            color = InkSoft,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                WeekNavArrow(
                    glyph = "›",
                    enabled = !switching && displayWeek < maxWeek,
                    onClick = onNextWeek,
                )
            }

            if (state.currentWeek != null && displayWeek != state.currentWeek) {
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        onClick = onBackToCurrentWeek,
                        enabled = !switching,
                        shape = RoundedCornerShape(50),
                        color = CobaltSoft,
                    ) {
                        Text(
                            text = "回到本周 · 第 ${state.currentWeek} 周",
                            color = CobaltInk,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            LazyRow(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(items = weeks, key = { week -> week }) { week ->
                    val selected = week == selectedWeek
                    val isCurrent = week == state.currentWeek
                    Surface(
                        onClick = { onSelectWeek(week) },
                        enabled = !switching || selected,
                        modifier = Modifier.height(38.dp),
                        shape = RoundedCornerShape(13.dp),
                        color = if (selected) Cobalt else if (isCurrent) CobaltSoft else Paper,
                        border = if (!selected && isCurrent) {
                            BorderStroke(1.dp, Cobalt.copy(alpha = 0.24f))
                        } else {
                            null
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "第 $week 周",
                                color = if (selected) White else if (isCurrent) CobaltInk else InkSoft,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected || isCurrent) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                            if (isCurrent && !selected) {
                                Spacer(Modifier.width(4.dp))
                                Dot(Cobalt, 5.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekNavArrow(
    glyph: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(if (enabled) Paper else Paper.copy(alpha = 0.5f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = glyph,
            color = if (enabled) CobaltInk else InkMuted.copy(alpha = 0.5f),
            fontSize = 22.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun TimetableSummaryCard(
    curriculum: Curriculum,
    onBackToCurrent: () -> Unit,
) {
    val isCurrent = curriculum.week == curriculum.currentWeek
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${curriculum.courses.size} 门课 · ${curriculum.totalPeriods} 节",
                    color = Ink,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${CourseDates.semesterLabel(curriculum.semesterId)} · 第 ${curriculum.week} 周",
                    color = InkSoft,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isCurrent) CobaltSoft else SunSoft,
            ) {
                Text(
                    text = if (isCurrent) "本周课表" else "第 ${curriculum.week} 周",
                    color = if (isCurrent) CobaltInk else SunDeep,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun DayHeaderRow(cur: Curriculum, todayIso: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
    ) {
        Spacer(Modifier.width(30.dp))
        for (index in 0..6) {
            val day = cur.days.getOrNull(index)
            val date = day?.date.orEmpty()
            val isToday = cur.week == cur.currentWeek && date == todayIso
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = CourseDates.weekdayLabel(index + 1),
                    color = if (isToday) CobaltInk else Ink,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Bold,
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .height(20.dp)
                        .width(36.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (isToday) Cobalt else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (date.isNotBlank()) CourseDates.shortDate(date) else "—",
                        color = if (isToday) White else InkSoft,
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekGrid(
    cur: Curriculum,
    todayIso: String,
    onCourseClick: (Course) -> Unit,
) {
    val highlightDay = if (cur.week == cur.currentWeek) {
        cur.days.firstOrNull { it.date == todayIso }?.let { day ->
            cur.days.indexOf(day) + 1
        }
    } else {
        null
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height((GRID_PERIODS * GRID_CELL_HEIGHT).dp),
        ) {
            Column(
                modifier = Modifier
                    .width(30.dp)
                    .fillMaxHeight()
                    .background(Paper.copy(alpha = 0.65f)),
            ) {
                for (period in 1..GRID_PERIODS) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(GRID_CELL_HEIGHT.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = period.toString(),
                            color = InkSoft,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val rowPx = size.height / GRID_PERIODS.toFloat()
                    for (i in 0..GRID_PERIODS) {
                        drawLine(
                            color = Line.copy(alpha = 0.62f),
                            start = Offset(0f, i * rowPx),
                            end = Offset(size.width, i * rowPx),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                    val columnPx = size.width / 7f
                    for (i in 0..7) {
                        drawLine(
                            color = Line.copy(alpha = 0.46f),
                            start = Offset(i * columnPx, 0f),
                            end = Offset(i * columnPx, size.height),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                    if (highlightDay != null) {
                        drawRect(
                            color = Cobalt.copy(alpha = 0.05f),
                            topLeft = Offset((highlightDay - 1) * columnPx, 0f),
                            size = Size(columnPx, size.height),
                        )
                    }
                }
                Row(modifier = Modifier.matchParentSize()) {
                    for (day in 1..7) {
                        val dayCourses = cur.coursesOn(day)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            dayCourses.forEach { course ->
                                course.contiguousRanges().forEach { range ->
                                    val span = range.last - range.first + 1
                                    CourseBlock(
                                        course = course,
                                        span = span,
                                        modifier = Modifier
                                            .padding(horizontal = 1.dp)
                                            .offset(y = ((range.first - 1) * GRID_CELL_HEIGHT + 1).dp)
                                            .height((span * GRID_CELL_HEIGHT - 2).dp)
                                            .fillMaxWidth(),
                                        onClick = { onCourseClick(course) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseBlock(
    course: Course,
    span: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = coursePalette(course.colorIndex)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(palette.bg)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(palette.bar),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 4.dp, end = 2.dp, top = 3.dp, bottom = 2.dp),
        ) {
            Text(
                text = course.name,
                style = TextStyle(
                    fontSize = if (span >= 2) 10.sp else 9.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.fg,
                ),
                maxLines = if (span >= 2) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (span >= 2) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = course.roomName.takeIf { it.isNotBlank() }?.let { RoomNames.shortRoomName(it) }
                        ?: course.teacher,
                    style = TextStyle(
                        fontSize = 8.sp,
                        lineHeight = 10.sp,
                        color = palette.fg.copy(alpha = 0.82f),
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CourseListRow(
    course: Course,
    onClick: () -> Unit,
) {
    val palette = coursePalette(course.colorIndex)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.width(48.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                Text(
                    text = CourseDates.weekdayLabel(course.dayOfWeek),
                    color = InkSoft,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "第${RoomRules.compactSlotNumbers(course.periods.map { it - 1 }.toSet())}节",
                    color = palette.fg,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.bar),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = course.name,
                    color = Ink,
                    fontSize = 14.5.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                val firstLine = listOf(
                    course.teacher,
                    course.roomName,
                ).filter { it.isNotBlank() }.joinToString(" · ")
                if (firstLine.isNotBlank()) {
                    Text(
                        text = firstLine,
                        color = InkSoft,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(2.dp))
                val secondLine = buildList {
                    if (course.weeksText.isNotBlank()) add(course.weeksText)
                    val timeRange = when {
                        course.startTime.isNotBlank() && course.endTime.isNotBlank() ->
                            "${course.startTime}–${course.endTime}"
                        course.startTime.isNotBlank() -> course.startTime
                        else -> ""
                    }
                    if (timeRange.isNotBlank()) add(timeRange)
                }.joinToString(" · ")
                if (secondLine.isNotBlank()) {
                    Text(
                        text = secondLine,
                        color = InkMuted,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = "›",
                color = Cobalt,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun TimetableMessageBanner(
    message: String,
    onRetry: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CoralSoft,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                color = CoralDeep,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) {
                Text("重试", color = CoralDeep, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TimetableLoadingCard(message: String) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp),
        shape = RoundedCornerShape(24.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator(color = Cobalt, strokeWidth = 2.4.dp)
            Spacer(Modifier.height(12.dp))
            Text(
                text = message,
                color = InkSoft,
                fontSize = 12.5.sp,
            )
        }
    }
}

@Composable
private fun TimetableErrorCard(
    message: String,
    onRetry: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "课表加载失败",
                color = Ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                color = InkSoft,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(12.dp))
            Surface(
                onClick = onRetry,
                shape = RoundedCornerShape(50),
                color = Cobalt,
            ) {
                Text(
                    text = "重新加载",
                    color = White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun TimetableEmptyCard(
    title: String,
    body: String,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                color = Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = body,
                color = InkSoft,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            if (actionLabel != null) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    onClick = onAction,
                    shape = RoundedCornerShape(50),
                    color = CobaltSoft,
                ) {
                    Text(
                        text = actionLabel,
                        color = CobaltInk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseDetailSheet(
    course: Course,
    dateIso: String?,
    onDismiss: () -> Unit,
    onOpenRoom: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = coursePalette(course.colorIndex)
    val periodText = "第 ${RoomRules.compactSlotNumbers(course.periods.map { it - 1 }.toSet())} 节"
    val timeText = when {
        course.startTime.isNotBlank() && course.endTime.isNotBlank() ->
            "${course.startTime}–${course.endTime}"
        course.startTime.isNotBlank() -> course.startTime
        else -> ""
    }
    val dateText = dateIso?.takeIf { it.isNotBlank() }?.let { iso ->
        val day = runCatching { java.time.LocalDate.parse(iso).dayOfWeek.value }.getOrDefault(1)
        "${CourseDates.prettyDate(iso)} ${CourseDates.weekdayLabel(day)}"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Paper,
        contentColor = Ink,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 5.dp, height = 34.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(palette.bar),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "${CourseDates.weekdayLabel(course.dayOfWeek)} · $periodText",
                    color = palette.fg,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = course.name,
                color = Ink,
                fontSize = 22.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            if (course.teacher.isNotBlank() || course.className.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = listOf(course.teacher, course.className)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    color = InkSoft,
                    fontSize = 12.5.sp,
                )
            }

            Spacer(Modifier.height(14.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = White,
                border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    CourseInfoRow(
                        label = "时间",
                        value = buildList {
                            add("${CourseDates.weekdayLabel(course.dayOfWeek)} $periodText")
                            if (timeText.isNotBlank()) add(timeText)
                        }.joinToString(" · "),
                    )
                    CourseInfoRow(
                        label = "教室",
                        value = course.roomName.ifBlank { "未注明教室" },
                    )
                    if (course.weeksText.isNotBlank()) {
                        CourseInfoRow(label = "周次", value = course.weeksText)
                    }
                    if (course.noteText.isNotBlank()) {
                        CourseInfoRow(label = "备注", value = course.noteText)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            if (dateIso != null && course.roomKey != null) {
                Surface(
                    onClick = { onOpenRoom(dateIso) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = Cobalt,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "查看该教室当天安排",
                            color = White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = listOfNotNull(course.roomName, dateText)
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            color = White.copy(alpha = 0.82f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Text(
                    text = "这门课未提供可定位的教室（或该教学周没有具体日期），暂时无法跳到教室当天安排。",
                    color = InkSoft,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "在教室课程页中，只有与你本人课表匹配的节次会显示课程名，其他课程统一显示为「有课 · 占用」。",
                color = InkMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
private fun CourseInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            color = InkMuted,
            fontSize = 11.5.sp,
            modifier = Modifier.width(40.dp),
        )
        Text(
            text = value,
            color = Ink,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
    }
}