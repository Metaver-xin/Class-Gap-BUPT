package com.classgap.bupt.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.classgap.bupt.AppUiState
import com.classgap.bupt.RoomCoursesUiState
import com.classgap.bupt.RoomTimetableUiState
import com.classgap.bupt.TimetableUiState
import com.classgap.bupt.data.BeijingTime
import com.classgap.bupt.data.Campus
import com.classgap.bupt.data.CampusDayData
import com.classgap.bupt.data.Course
import com.classgap.bupt.data.CourseDates
import com.classgap.bupt.data.Curriculum
import com.classgap.bupt.data.Room
import com.classgap.bupt.data.RoomCourseOccurrence
import com.classgap.bupt.data.RoomNames
import com.classgap.bupt.data.RoomRules
import com.classgap.bupt.data.RoomTimetableCatalog
import com.classgap.bupt.data.SlotTimes
import com.classgap.bupt.data.WeekdayDate
import com.classgap.bupt.data.courseMatching

private val COURSE_TOTAL_PERIODS = SlotTimes.all.size

@Composable
fun RoomCoursesScreen(
    state: AppUiState,
    courseState: RoomCoursesUiState,
    timetableState: TimetableUiState,
    roomTimetableState: RoomTimetableUiState,
    onCampusChange: (Campus) -> Unit,
    onDateChange: (String) -> Unit,
    onShiftWeek: (Int) -> Unit,
    onToday: () -> Unit,
    onBuilding: (String?) -> Unit,
    onQuery: (String) -> Unit,
    onRefresh: () -> Unit,
    onSelectRoom: (Room) -> Unit,
    onCloseRoom: () -> Unit,
    onToggleFavorite: (Room) -> Unit,
    onOpenTimetable: () -> Unit,
    onEnsureRoomTimetable: (String, String) -> Unit,
    onReloadRoomTimetable: (String, String) -> Unit,
) {
    val now = state.nowMillis
    val today = remember(now) { BeijingTime.dateString(now) }
    val campus = courseState.campus
    val date = courseState.date.ifBlank { today }
    val targetKey = "${campus.id}|$date"
    val isLoading = courseState.loadingKey == targetKey
    val data = courseState.dataFor(campus.id, date)
    val allRooms = data?.rooms.orEmpty()

    val weekDates = courseState.weekDates
        .takeIf { it.any { day -> day.date == date } }
        ?: remember(date, now) { CourseDates.weekDatesFor(date, now) }
    val dayOfWeek = weekDates.firstOrNull { it.date == date }?.dayOfWeek ?: 1
    val rangeLabel = remember(weekDates) {
        val first = weekDates.firstOrNull()?.date
        val last = weekDates.lastOrNull()?.date
        if (first != null && last != null) {
            "${CourseDates.shortDate(first)} – ${CourseDates.shortDate(last)}"
        } else {
            ""
        }
    }
    val dateLabel = buildString {
        append(CourseDates.prettyDate(date))
        append(' ')
        append(CourseDates.weekdayLabel(dayOfWeek))
        if (date == today) append(" · 今天")
    }

    val filteredRooms = remember(
        data,
        campus,
        courseState.building,
        courseState.query,
        state.favorites,
    ) {
        if (data == null) {
            emptyList()
        } else {
            RoomRules.filterRooms(
                rooms = data.rooms,
                campus = campus,
                selectedSlots = emptySet(),
                building = courseState.building,
                minCapacity = null,
                query = courseState.query,
                favoritesOnly = false,
                favoriteKeys = state.favorites,
            )
        }
    }
    val roomRows = remember(filteredRooms) { filteredRooms.chunked(2) }
    val allBuildings = remember(data, campus) {
        if (data == null) emptyList() else RoomRules.buildingsInOrder(data.rooms, campus)
    }
    val buildingCounts = remember(data, campus, courseState.query, state.favorites) {
        if (data == null) {
            emptyMap()
        } else {
            RoomRules.buildingCounts(
                rooms = data.rooms,
                campus = campus,
                selectedSlots = emptySet(),
                minCapacity = null,
                query = courseState.query,
                favoritesOnly = false,
                favoriteKeys = state.favorites,
            )
        }
    }
    val curriculumForDate = remember(timetableState.curricula, date) {
        timetableState.curricula.values.firstOrNull { it.coversDate(date) }
    }
    // 教室完整课表来自整栋楼学期课表，需要按所选日期所在教学周过滤。
    val selectedWeek = remember(timetableState.curricula, timetableState.currentWeek, date) {
        val base = timetableState.currentWeek?.let { timetableState.curricula[it] }
            ?: timetableState.curricula.values.firstOrNull()
        base?.weekForDate(date)
    }
    val detailRoom = remember(data, courseState.selectedRoomId, courseState.pendingRoomKey) {
        val rooms = data?.rooms.orEmpty()
        courseState.selectedRoomId?.let { id -> rooms.firstOrNull { it.id == id } }
            ?: courseState.pendingRoomKey?.let { key ->
                rooms.firstOrNull { RoomNames.roomKey(it.building, it.roomNo) == key }
            }
    }
    val pendingMissing = courseState.pendingRoomKey != null && data != null && !isLoading && detailRoom == null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper),
    ) {
        RoomCoursesHeader(
            campus = campus,
            dateLabel = dateLabel,
            totalRooms = data?.rooms?.size,
            isLoading = isLoading,
            onCampusChange = onCampusChange,
            onRefresh = onRefresh,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "week") {
                CourseDateCard(
                    weekDates = weekDates,
                    selectedDate = date,
                    today = today,
                    rangeLabel = rangeLabel,
                    onDateChange = onDateChange,
                    onShiftWeek = onShiftWeek,
                    onToday = onToday,
                )
            }

            if (pendingMissing) {
                item(key = "pending_missing") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = SunSoft,
                        border = BorderStroke(1.dp, Sun.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "该教室未出现在当天的空闲名单中，可能当天全天有课或不在统计楼栋内。",
                                color = SunDeep,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onCloseRoom) {
                                Text("知道了", color = SunDeep, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item(key = "search") {
                CoursesSearchAndBuildings(
                    query = courseState.query,
                    onQuery = onQuery,
                    allCount = allRooms.size,
                    selectedBuilding = courseState.building,
                    buildings = allBuildings,
                    counts = buildingCounts,
                    onBuilding = onBuilding,
                )
            }

            if (data != null && courseState.error != null) {
                item(key = "inline_error") {
                    InlineCourseMessage(
                        text = courseState.error,
                        onRetry = onRefresh,
                        container = CoralSoft,
                        content = CoralDeep,
                    )
                }
            }

            when {
                data == null && courseState.error != null && !isLoading -> {
                    item(key = "error") {
                        CourseErrorCard(message = courseState.error, onRetry = onRefresh)
                    }
                }

                data == null -> {
                    item(key = "loading") {
                        CourseLoadingCard()
                    }
                }

                else -> {
                    item(key = "summary") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${campus.displayName} · ${filteredRooms.size} 间教室",
                                    color = Ink,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = if (isLoading) {
                                        "正在更新占用情况…"
                                    } else {
                                        "逐节占用 · ${BeijingTime.updatedLabel(data.fetchedAt, now)}"
                                    },
                                    color = InkSoft,
                                    fontSize = 11.sp,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                LegendItem(Cobalt, "空闲")
                                LegendItem(Sun, "本人课程")
                                LegendItem(Coral, "有课")
                            }
                        }
                    }

                    if (isLoading) {
                        item(key = "inline_loading") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(White)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    color = Cobalt,
                                    strokeWidth = 1.8.dp,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "正在更新其他日期的教室占用…",
                                    color = InkSoft,
                                    fontSize = 11.5.sp,
                                )
                            }
                        }
                    }

                    if (filteredRooms.isEmpty()) {
                        item(key = "empty") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(22.dp),
                                color = White,
                                border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = "没有符合条件的教室",
                                        color = Ink,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        text = "换一个楼栋或教室号关键词试试",
                                        color = InkMuted,
                                        fontSize = 12.sp,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    TextButton(
                                        onClick = {
                                            onBuilding(null)
                                            onQuery("")
                                        },
                                    ) {
                                        Text("清空筛选", color = Cobalt, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else {
                        items(
                            count = roomRows.size,
                            key = { index -> roomRows[index].joinToString("|") { it.id } },
                        ) { index ->
                            val row = roomRows[index]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                for (room in row) {
                                    CourseRoomCard(
                                        modifier = Modifier.weight(1f),
                                        room = room,
                                        isFavorite = RoomRules.favoriteKey(campus.id, room.id) in state.favorites,
                                        onClick = { onSelectRoom(room) },
                                        onToggleFavorite = { onToggleFavorite(room) },
                                    )
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }

                        item(key = "footnote") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = White,
                                border = BorderStroke(1.dp, Line.copy(alpha = 0.7f)),
                            ) {
                                Text(
                                    text = "占用由 14 节空闲教室名单推算，课程详情来自教务整栋楼课表并按所选日期所在教学周筛选；临时调课、教室借用或未开放数据的楼栋，请以现场为准。",
                                    color = InkMuted,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val sheetRoom = detailRoom
    if (sheetRoom != null) {
        RoomCourseDetailSheet(
            room = sheetRoom,
            campus = campus,
            date = date,
            nowMillis = now,
            curriculum = curriculumForDate,
            timetableLoaded = timetableState.currentWeek != null || curriculumForDate != null,
            selectedWeek = selectedWeek,
            roomTimetableState = roomTimetableState,
            isFavorite = RoomRules.favoriteKey(campus.id, sheetRoom.id) in state.favorites,
            onDismiss = onCloseRoom,
            onToggleFavorite = { onToggleFavorite(sheetRoom) },
            onEnsureRoomTimetable = { onEnsureRoomTimetable(campus.id, sheetRoom.building) },
            onReloadRoomTimetable = { onReloadRoomTimetable(campus.id, sheetRoom.building) },
            onOpenTimetable = {
                onCloseRoom()
                onOpenTimetable()
            },
        )
    }
}

@Composable
private fun RoomCoursesHeader(
    campus: Campus,
    dateLabel: String,
    totalRooms: Int?,
    isLoading: Boolean,
    onCampusChange: (Campus) -> Unit,
    onRefresh: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(CobaltDeep, Cobalt))),
    ) {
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
                    text = "教室课程",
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
                        if (isLoading) {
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
                            text = if (isLoading) "更新中" else "刷新",
                            color = White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = dateLabel,
                color = White.copy(alpha = 0.78f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = totalRooms?.toString() ?: "—",
                        color = White,
                        fontSize = 42.sp,
                        lineHeight = 42.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "间教室 · 逐节看占用",
                        color = White.copy(alpha = 0.86f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(bottom = 6.dp),
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(8.dp))
                CampusSegmentedSwitch(
                    selectedCampus = campus,
                    onCampusChange = onCampusChange,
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
                        text = "点击教室查看当天 14 节安排与课程",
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

@Composable
private fun CourseDateCard(
    weekDates: List<WeekdayDate>,
    selectedDate: String,
    today: String,
    rangeLabel: String,
    onDateChange: (String) -> Unit,
    onShiftWeek: (Int) -> Unit,
    onToday: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
        shadowElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "选择日期",
                    color = Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                WeekArrowButton(label = "‹", description = "上一周") { onShiftWeek(-1) }
                Text(
                    text = rangeLabel,
                    color = InkSoft,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                WeekArrowButton(label = "›", description = "下一周") { onShiftWeek(1) }
                if (selectedDate != today) {
                    Spacer(Modifier.width(4.dp))
                    Surface(
                        onClick = onToday,
                        shape = RoundedCornerShape(50),
                        color = CobaltSoft,
                    ) {
                        Text(
                            text = "今天",
                            color = CobaltInk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                for (day in weekDates) {
                    val selected = day.date == selectedDate
                    val isToday = day.date == today || day.isToday
                    Surface(
                        onClick = { onDateChange(day.date) },
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) Cobalt else if (isToday) CobaltSoft else Paper,
                        border = if (!selected && isToday) {
                            BorderStroke(1.dp, Cobalt.copy(alpha = 0.24f))
                        } else {
                            null
                        },
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = day.shortLabel,
                                color = if (selected) White.copy(alpha = 0.86f) else if (isToday) CobaltInk else InkSoft,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = day.dayOfMonth.toString(),
                                color = if (selected) White else Ink,
                                fontSize = 17.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Spacer(Modifier.height(3.dp))
                            Dot(
                                color = when {
                                    isToday && selected -> Sun
                                    isToday -> Cobalt
                                    else -> Color.Transparent
                                },
                                size = 4.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekArrowButton(
    label: String,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Paper)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = CobaltInk,
            fontSize = 18.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun CoursesSearchAndBuildings(
    query: String,
    onQuery: (String) -> Unit,
    allCount: Int,
    selectedBuilding: String?,
    buildings: List<String>,
    counts: Map<String, Int>,
    onBuilding: (String?) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = {
                Text(
                    text = "搜索教室，如 N403、328",
                    color = InkMuted,
                    fontSize = 13.5.sp,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = InkSoft,
                    modifier = Modifier.size(20.dp),
                )
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQuery("") }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "清空搜索",
                            tint = InkSoft,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                null
            },
            textStyle = TextStyle(
                color = Ink,
                fontSize = 14.5.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
            ),
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Cobalt,
                unfocusedBorderColor = Line,
                focusedContainerColor = White,
                unfocusedContainerColor = White,
                cursorColor = Cobalt,
                focusedTextColor = Ink,
                unfocusedTextColor = Ink,
                focusedPlaceholderColor = InkMuted,
                unfocusedPlaceholderColor = InkMuted,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BuildingFilterPill(
                text = "全部 $allCount",
                selected = selectedBuilding == null,
                onClick = { onBuilding(null) },
            )
            for (building in buildings) {
                val count = counts[building] ?: 0
                if (count > 0 || selectedBuilding == building) {
                    BuildingFilterPill(
                        text = "$building $count",
                        selected = selectedBuilding == building,
                        onClick = { onBuilding(building) },
                    )
                }
            }
        }
    }
}

@Composable
private fun BuildingFilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) Cobalt else White,
        border = if (selected) null else BorderStroke(1.dp, Line.copy(alpha = 0.9f)),
    ) {
        Text(
            text = text,
            color = if (selected) White else InkSoft,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun CourseRoomCard(
    modifier: Modifier = Modifier,
    room: Room,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val (badgeBg, badgeFg) = buildingColors(room.building)
    val occupied = COURSE_TOTAL_PERIODS - room.availableSlots.size
    Surface(
        onClick = onClick,
        modifier = modifier.height(160.dp),
        shape = RoundedCornerShape(24.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    color = badgeBg,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = room.building,
                        color = badgeFg,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (isFavorite) CoralSoft else Color.Transparent)
                        .clickable(onClick = onToggleFavorite),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (isFavorite) "取消收藏 ${room.displayName}" else "收藏 ${room.displayName}",
                        tint = if (isFavorite) Coral else InkMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = room.roomNo,
                color = Ink,
                fontSize = 24.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = Paper,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = room.capacity?.let { "$it 座" } ?: "座位未知",
                        color = InkSoft,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 13.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (occupied > 0) "有课 $occupied 节" else "全天空闲",
                    color = if (occupied > 0) CoralDeep else CobaltInk,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 4.dp)
                    .height(5.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                for (index in SlotTimes.all.indices) {
                    val available = index in room.availableSlots
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (available) Cobalt else Line),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "空闲 ${room.availableSlots.size} 节",
                    color = CobaltInk,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "查看课程 ›",
                    color = Cobalt,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun InlineCourseMessage(
    text: String,
    onRetry: () -> Unit,
    container: Color,
    content: Color,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = container,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                color = content,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) {
                Text("重试", color = content, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun CourseErrorCard(message: String, onRetry: () -> Unit) {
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
                text = "教室占用加载失败",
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
private fun CourseLoadingCard() {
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
                text = "正在读取当天 14 节教室占用…",
                color = InkSoft,
                fontSize = 12.5.sp,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoomCourseDetailSheet(
    room: Room,
    campus: Campus,
    date: String,
    nowMillis: Long,
    curriculum: Curriculum?,
    timetableLoaded: Boolean,
    selectedWeek: Int?,
    roomTimetableState: RoomTimetableUiState,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEnsureRoomTimetable: () -> Unit,
    onReloadRoomTimetable: () -> Unit,
    onOpenTimetable: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val (badgeBg, badgeFg) = buildingColors(room.building)
    val roomKey = remember(room.building, room.roomNo) { RoomNames.roomKey(room.building, room.roomNo) }
    val availableCount = room.availableSlots.size
    val occupiedCount = COURSE_TOTAL_PERIODS - availableCount
    val matchingByPeriod = remember(curriculum, roomKey, date) {
        SlotTimes.all.associate { slot ->
            slot.number to if (slot.index in room.availableSlots) {
                null
            } else {
                courseMatching(curriculum, roomKey, date, slot.number)
            }
        }
    }
    val ownPeriods = matchingByPeriod.values.count { it != null }
    val dayOfWeek = remember(date) {
        runCatching { java.time.LocalDate.parse(date).dayOfWeek.value }.getOrDefault(1)
    }
    val dateLabel = "${CourseDates.prettyDate(date)} ${CourseDates.weekdayLabel(dayOfWeek)}" +
        (selectedWeek?.let { " · 第 $it 周" } ?: "")

    val targetSupported = remember(campus.id, room.building) {
        RoomTimetableCatalog.resolve(campus.id, room.building) != null
    }
    val buildingTable = roomTimetableState.tableFor(campus.id, room.building)
    val tableLoading = roomTimetableState.isLoading(campus.id, room.building)
    val tableError = roomTimetableState.errorFor(campus.id, room.building)
    val tableFetchedAt = roomTimetableState.fetchedAtFor(campus.id, room.building)

    LaunchedEffect(campus.id, room.building) {
        if (targetSupported) onEnsureRoomTimetable()
    }

    // 按教室所在行（roomKey）与上课星期、节次取本楼栋课表；这里用空闲名单推算的 roomKey 对齐。
    val otherByPeriod = remember(buildingTable, roomKey, dayOfWeek, selectedWeek) {
        SlotTimes.all.associate { slot ->
            slot.number to if (slot.index in room.availableSlots) {
                emptyList()
            } else {
                buildingTable?.coursesInWeek(roomKey, dayOfWeek, slot.number, selectedWeek).orEmpty()
            }
        }
    }
    val namedOtherPeriods = otherByPeriod.values.count { it.isNotEmpty() }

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
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = badgeBg,
                    ) {
                        Text(
                            text = room.building,
                            color = badgeFg,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = room.roomNo,
                        color = Ink,
                        fontSize = 30.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${campus.displayName} · 容量 ${room.capacity?.let { "$it 座" } ?: "未知"}",
                        color = InkSoft,
                        fontSize = 12.5.sp,
                    )
                }
                Surface(
                    onClick = onToggleFavorite,
                    shape = RoundedCornerShape(50),
                    color = if (isFavorite) SunSoft else White,
                    border = BorderStroke(1.dp, if (isFavorite) Sun.copy(alpha = 0.5f) else Line),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = if (isFavorite) SunDeep else InkSoft,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isFavorite) "已收藏" else "收藏",
                            color = if (isFavorite) SunDeep else InkSoft,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Surface(shape = RoundedCornerShape(50), color = CobaltSoft) {
                    Text(
                        text = "空闲 $availableCount 节",
                        color = CobaltInk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                Surface(shape = RoundedCornerShape(50), color = CoralSoft) {
                    Text(
                        text = "有课 $occupiedCount 节",
                        color = CoralDeep,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                if (ownPeriods > 0) {
                    Surface(shape = RoundedCornerShape(50), color = SunSoft) {
                        Text(
                            text = "本人课程 $ownPeriods 节",
                            color = SunDeep,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
            if (buildingTable != null && namedOtherPeriods > 0) {
                Spacer(Modifier.height(7.dp))
                Text(
                    text = "此外识别到 $namedOtherPeriods 节非本人课程详情",
                    color = CoralDeep,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "$dateLabel · ${BeijingTime.updatedLabel(System.currentTimeMillis(), nowMillis)}",
                color = InkSoft,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "当日 14 节安排",
                    color = Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendItem(Cobalt, "空闲")
                    LegendItem(Sun, "本人课程")
                    LegendItem(Coral, "有课")
                }
            }
            Spacer(Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                for (slot in SlotTimes.all) {
                    val available = slot.index in room.availableSlots
                    val matched = matchingByPeriod[slot.number]
                    val others = otherByPeriod[slot.number].orEmpty()
                    CourseSlotRow(
                        slotLabel = slot.label,
                        slotRange = slot.range,
                        available = available,
                        matchedCourse = matched,
                        otherCourses = others,
                        tableLoading = tableLoading,
                        tableError = tableError,
                        targetSupported = targetSupported,
                        weekKnown = selectedWeek != null,
                        tableLoaded = buildingTable != null,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = White,
                border = BorderStroke(1.dp, Line.copy(alpha = 0.75f)),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text(
                        text = when {
                            !targetSupported -> "该楼栋暂未开放全校详细课表；有课节次仍显示占用情况与本人课程。"
                            tableLoading && buildingTable == null -> "正在读取本楼栋全校课表，加载完成前有课节次先显示「有课 · 占用」…"
                            tableError != null && buildingTable == null -> "全校课表加载失败：$tableError"
                            buildingTable != null && selectedWeek == null -> "已读取本楼栋整学期课表；暂未定位所选日期所在教学周，下面展示整学期课程，可能包含非本周课程。"
                            buildingTable != null -> "已按第 $selectedWeek 周筛选全校课表（本楼栋 ${buildingTable.rooms.size} 间教室），非本人课程也会显示课程名、教师、周次与班级。"
                            !timetableLoaded -> "正在读取你的课表；加载完成前，有课节次先显示为「有课 · 占用」。"
                            ownPeriods > 0 -> "重叠节次已匹配到你的个人课表，并显示课程名与教师。"
                            else -> "这间教室当天没有你的课程；有课节次先显示为「有课 · 占用」。"
                        },
                        color = if (tableError != null && buildingTable == null) CoralDeep else InkSoft,
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                    )
                    if (targetSupported && buildingTable != null && tableFetchedAt != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "全校课表获取于 ${BeijingTime.updatedLabel(tableFetchedAt, nowMillis)}" +
                                if (selectedWeek == null) "" else " · 筛选第 $selectedWeek 周",
                            color = InkMuted,
                            fontSize = 10.5.sp,
                        )
                    }
                    if (targetSupported && (tableError != null || buildingTable != null || tableLoading)) {
                        Spacer(Modifier.height(2.dp))
                        TextButton(
                            onClick = onReloadRoomTimetable,
                            enabled = !tableLoading,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = when {
                                    tableLoading -> "正在同步全校课表…"
                                    tableError != null -> "重试获取全校课表"
                                    else -> "刷新全校课表"
                                },
                                color = if (tableLoading) InkMuted else Cobalt,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "空闲由 14 节空闲教室名单推算；非本人课程来自网页教务的整栋楼课表，临时调课或教室借用请以现场为准。",
                        color = InkMuted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "按周查看本人课程",
                            color = InkMuted,
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onOpenTimetable,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "查看个人课表 ›",
                                color = Cobalt,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseSlotRow(
    slotLabel: String,
    slotRange: String,
    available: Boolean,
    matchedCourse: Course?,
    otherCourses: List<RoomCourseOccurrence>,
    tableLoading: Boolean,
    tableError: String?,
    targetSupported: Boolean,
    weekKnown: Boolean,
    tableLoaded: Boolean,
) {
    val hasOthers = otherCourses.isNotEmpty()
    val background = when {
        available -> CobaltSoft.copy(alpha = 0.62f)
        matchedCourse != null -> SunSoft
        hasOthers -> Color(0xFFFFF7F3)
        else -> White
    }
    val borderColor = when {
        available -> Cobalt.copy(alpha = 0.14f)
        matchedCourse != null -> Sun.copy(alpha = 0.45f)
        hasOthers -> Coral.copy(alpha = 0.30f)
        else -> Line.copy(alpha = 0.72f)
    }
    val timeColor = when {
        available -> CobaltInk
        matchedCourse != null -> SunDeep
        hasOthers -> CoralDeep
        else -> Ink
    }
    val rangeColor = when {
        available -> CobaltInk.copy(alpha = 0.68f)
        matchedCourse != null -> SunDeep.copy(alpha = 0.72f)
        else -> InkMuted
    }
    val verticalAlign = if (matchedCourse == null && otherCourses.size > 1) {
        Alignment.Top
    } else {
        Alignment.CenterVertically
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = background,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = verticalAlign,
        ) {
            Column(
                modifier = Modifier
                    .width(80.dp)
                    .padding(top = if (verticalAlign == Alignment.Top) 2.dp else 0.dp),
            ) {
                Text(
                    text = slotLabel,
                    color = timeColor,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = slotRange,
                    color = rangeColor,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                available -> {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "空闲",
                            color = CobaltInk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.weight(1f))
                        Dot(Cobalt, 6.dp)
                    }
                }

                matchedCourse != null -> {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = matchedCourse.name,
                            color = Ink,
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val meta = listOf(
                            if (matchedCourse.teacher.isNotBlank()) matchedCourse.teacher else "",
                            matchedCourse.weeksText,
                        ).filter { it.isNotBlank() }.joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = meta,
                                color = InkSoft,
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Surface(shape = RoundedCornerShape(50), color = Sun) {
                        Text(
                            text = "本人",
                            color = Ink,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                hasOthers -> {
                    Column(modifier = Modifier.weight(1f)) {
                        otherCourses.forEachIndexed { index, course ->
                            if (index > 0) {
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(Coral.copy(alpha = 0.16f)),
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            Row(verticalAlignment = Alignment.Top) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = course.courseName.ifBlank { "未知课程" },
                                        color = Ink,
                                        fontSize = 13.sp,
                                        lineHeight = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val meta = listOf(
                                        course.teacher,
                                        course.weeksText,
                                        course.className,
                                    ).filter { it.isNotBlank() }.joinToString(" · ")
                                    if (meta.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = meta,
                                            color = InkSoft,
                                            fontSize = 10.5.sp,
                                            lineHeight = 14.sp,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (course.flag.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "标记：${course.flag}",
                                            color = CoralDeep,
                                            fontSize = 10.sp,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(6.dp))
                                Surface(shape = RoundedCornerShape(50), color = CoralSoft) {
                                    Text(
                                        text = "全校课表",
                                        color = CoralDeep,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    val hint = when {
                        !targetSupported -> "该楼栋暂未开放完整课表"
                        tableLoading && !tableLoaded -> "正在读取全校课表…"
                        tableError != null && !tableLoaded -> "全校课表加载失败"
                        tableLoaded && !weekKnown -> "非本人课程（未按周筛选）"
                        tableLoaded -> "本周课表未列出，可能为临时借用"
                        else -> "非本人课程"
                    }
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(shape = RoundedCornerShape(50), color = CoralSoft) {
                            Text(
                                text = "有课 · 占用",
                                color = CoralDeep,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = hint,
                            color = InkMuted,
                            fontSize = 10.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}