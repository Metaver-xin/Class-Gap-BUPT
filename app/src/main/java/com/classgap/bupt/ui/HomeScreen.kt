package com.classgap.bupt.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.classgap.bupt.AppUiState
import com.classgap.bupt.data.BeijingTime
import com.classgap.bupt.data.Campus
import com.classgap.bupt.data.CampusDayData
import com.classgap.bupt.data.Room
import com.classgap.bupt.data.RoomRules
import com.classgap.bupt.data.SlotTimes
import com.classgap.bupt.data.TimeSlot

@Composable
fun ClassroomScreen(
    state: AppUiState,
    data: CampusDayData?,
    onCampusChange: (Campus) -> Unit,
    onProfile: () -> Unit,
    onRefresh: () -> Unit,
    onToggleSlot: (Int) -> Unit,
    onCurrentSlot: () -> Unit,
    onAllSlots: () -> Unit,
    onClearSlots: () -> Unit,
    onBuilding: (String?) -> Unit,
    onCapacity: (Int?) -> Unit,
    onQuery: (String) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onResetFilters: () -> Unit,
    onToggleFavorite: (Room) -> Unit,
    onOpenRoomCourses: (Room) -> Unit,
) {
    val now = state.nowMillis
    val minuteOfDay = BeijingTime.minutesOfDay(now)
    val currentSlotIndex = SlotTimes.currentIndex(minuteOfDay)
    val nextSlotIndex = SlotTimes.nextIndex(minuteOfDay)
    val focusSlotIndex = currentSlotIndex ?: nextSlotIndex
    val isLoading = state.loadingCampusId == state.campus.id

    val headerCount: Int? = when {
        data == null -> null
        focusSlotIndex != null -> RoomRules.countAvailableInSlot(data.rooms, focusSlotIndex)
        else -> data.rooms.size
    }
    val headerCaption = when {
        data == null -> "间空教室"
        currentSlotIndex != null -> "间空教室"
        nextSlotIndex != null -> "间空教室"
        else -> "间今日有空教室"
    }
    val slotStatus = when {
        currentSlotIndex != null -> {
            val slot = SlotTimes.slot(currentSlotIndex)
            "正在上课 · ${slot?.label} ${slot?.range}"
        }
        nextSlotIndex != null -> {
            val slot = SlotTimes.slot(nextSlotIndex)
            "下一节 · ${slot?.label} ${slot?.range}"
        }
        else -> "今日节次已结束"
    }

    val filteredRooms = remember(
        data,
        state.campus,
        state.selectedSlots,
        state.building,
        state.minCapacity,
        state.query,
        state.favoritesOnly,
        state.favorites,
    ) {
        if (data == null) {
            emptyList()
        } else {
            RoomRules.filterRooms(
                rooms = data.rooms,
                campus = state.campus,
                selectedSlots = state.selectedSlots,
                building = state.building,
                minCapacity = state.minCapacity,
                query = state.query,
                favoritesOnly = state.favoritesOnly,
                favoriteKeys = state.favorites,
            )
        }
    }
    val roomRows = remember(filteredRooms) { filteredRooms.chunked(2) }
    val buildingCounts = remember(
        data,
        state.campus,
        state.selectedSlots,
        state.minCapacity,
        state.query,
        state.favoritesOnly,
        state.favorites,
    ) {
        if (data == null) {
            emptyMap()
        } else {
            RoomRules.buildingCounts(
                rooms = data.rooms,
                campus = state.campus,
                selectedSlots = state.selectedSlots,
                minCapacity = state.minCapacity,
                query = state.query,
                favoritesOnly = state.favoritesOnly,
                favoriteKeys = state.favorites,
            )
        }
    }
    val allBuildings = remember(data, state.campus) {
        if (data == null) emptyList() else RoomRules.buildingsInOrder(data.rooms, state.campus)
    }
    val campusFavoriteCount = remember(state.favorites, state.campus.id) {
        state.favorites.count { it.startsWith("${state.campus.id}|") }
    }
    val defaultSelection = SlotTimes.defaultSelection(minuteOfDay)
    val isFilterActive = state.selectedSlots != defaultSelection ||
        state.building != null ||
        state.minCapacity != null ||
        state.query.isNotBlank() ||
        state.favoritesOnly

    var selectedRoomId by rememberSaveable { mutableStateOf<String?>(null) }
    val detailRoom = selectedRoomId?.let { id -> data?.rooms?.firstOrNull { it.id == id } }

    LaunchedEffect(state.campus.id) {
        selectedRoomId = null
    }
    LaunchedEffect(detailRoom?.id) {
        if (selectedRoomId != null && detailRoom == null) selectedRoomId = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper),
    ) {
        HomeHeader(
            state = state,
            headerCount = headerCount,
            headerCaption = headerCaption,
            slotStatus = slotStatus,
            isLoading = isLoading,
            onCampusChange = onCampusChange,
            onProfile = onProfile,
            onRefresh = onRefresh,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "meta") {
                DataMetaRow(
                    state = state,
                    data = data,
                    isLoading = isLoading,
                )
            }

            if (data != null && state.loadError != null) {
                item(key = "inline_error") {
                    InlineErrorBanner(message = state.loadError)
                }
            }

            when {
                data == null && state.loadError != null && !isLoading -> {
                    item(key = "error") {
                        ErrorStateCard(message = state.loadError, onRetry = onRefresh)
                    }
                }

                data == null -> {
                    item(key = "loading") {
                        LoadingStateCard()
                    }
                }

                else -> {
                    item(key = "slots") {
                        SlotPickerCard(
                            selectedSlots = state.selectedSlots,
                            currentSlotIndex = currentSlotIndex,
                            onToggleSlot = onToggleSlot,
                            onCurrentSlot = onCurrentSlot,
                            onAllSlots = onAllSlots,
                            onClearSlots = onClearSlots,
                        )
                    }
                    item(key = "buildings") {
                        BuildingFilterRow(
                            buildings = allBuildings,
                            counts = buildingCounts,
                            totalCount = buildingCounts.values.sum(),
                            selectedBuilding = state.building,
                            onBuilding = onBuilding,
                        )
                    }
                    item(key = "search") {
                        SearchAndFilterRow(
                            query = state.query,
                            minCapacity = state.minCapacity,
                            favoritesOnly = state.favoritesOnly,
                            favoriteCount = campusFavoriteCount,
                            onQuery = onQuery,
                            onCapacity = onCapacity,
                            onToggleFavoritesOnly = onToggleFavoritesOnly,
                        )
                    }
                    item(key = "results_header") {
                        ResultHeader(
                            count = filteredRooms.size,
                            summary = buildFilterSummary(
                                selectedSlots = state.selectedSlots,
                                building = state.building,
                                minCapacity = state.minCapacity,
                                favoritesOnly = state.favoritesOnly,
                                query = state.query,
                            ),
                            isFilterActive = isFilterActive,
                            onReset = onResetFilters,
                        )
                    }

                    if (filteredRooms.isEmpty()) {
                        item(key = "empty") {
                            EmptyStateCard(onReset = onResetFilters)
                        }
                    } else {
                        items(
                            items = roomRows,
                            key = { pair -> pair.joinToString("|") { it.id } },
                        ) { pair ->
                            RoomPairRow(
                                pair = pair,
                                campusId = state.campus.id,
                                favorites = state.favorites,
                                selectedSlots = state.selectedSlots,
                                onClickRoom = { room -> selectedRoomId = room.id },
                                onToggleFavorite = onToggleFavorite,
                            )
                        }
                    }
                }
            }
        }
    }

    if (detailRoom != null) {
        RoomDetailSheet(
            room = detailRoom,
            selectedSlots = state.selectedSlots,
            isFavorite = RoomRules.favoriteKey(state.campus.id, detailRoom.id) in state.favorites,
            onDismiss = { selectedRoomId = null },
            onToggleFavorite = { onToggleFavorite(detailRoom) },
            onOpenRoomCourses = {
                selectedRoomId = null
                onOpenRoomCourses(detailRoom)
            },
        )
    }
}

@Composable
private fun HomeHeader(
    state: AppUiState,
    headerCount: Int?,
    headerCaption: String,
    slotStatus: String,
    isLoading: Boolean,
    onCampusChange: (Campus) -> Unit,
    onProfile: () -> Unit,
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
                    text = "北邮空教室",
                    color = White.copy(alpha = 0.74f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp,
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = onProfile,
                    shape = RoundedCornerShape(50),
                    color = White.copy(alpha = 0.14f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = White,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "我的",
                            color = White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = BeijingTime.dateHeadline(state.nowMillis),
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
                        text = headerCount?.toString() ?: "—",
                        color = White,
                        fontSize = 44.sp,
                        lineHeight = 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                                            )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = headerCaption,
                        color = White.copy(alpha = 0.86f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(bottom = 6.dp),
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(8.dp))
                CampusSegmentedSwitch(
                    selectedCampus = state.campus,
                    onCampusChange = onCampusChange,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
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
                                text = if (isLoading) "正在更新空教室…" else slotStatus,
                                color = White.copy(alpha = 0.94f),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(enabled = !isLoading, onClick = onRefresh)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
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
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isLoading) "更新中" else "刷新",
                        color = White.copy(alpha = 0.92f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
fun CampusSegmentedSwitch(
    selectedCampus: Campus,
    onCampusChange: (Campus) -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(White.copy(alpha = 0.16f))
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Campus.entries.forEach { campus ->
            val selected = campus == selectedCampus
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) White else Color.Transparent)
                    .clickable { onCampusChange(campus) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = campus.shortName,
                    color = if (selected) Cobalt else White,
                    fontSize = 12.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

@Composable
private fun DataMetaRow(
    state: AppUiState,
    data: CampusDayData?,
    isLoading: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Dot(if (state.loadError != null) Coral else Mint, 6.dp)
        Spacer(Modifier.width(6.dp))
        Text(
            text = buildString {
                append(state.campus.displayName)
                if (data != null) {
                    append(" · ")
                    append(BeijingTime.updatedLabel(data.fetchedAt, state.nowMillis))
                } else if (isLoading) {
                    append(" · 正在连接教务")
                }
            },
            color = InkSoft,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (isLoading && data != null) {
            CircularProgressIndicator(
                modifier = Modifier.size(12.dp),
                color = Cobalt,
                strokeWidth = 1.8.dp,
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "更新中",
                color = Cobalt,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
        } else if (data != null) {
            val isCached = state.loadError != null
            Surface(
                color = if (isCached) SunSoft else MintSoft,
                shape = RoundedCornerShape(50),
            ) {
                Text(
                    text = if (isCached) "缓存" else "实时",
                    color = if (isCached) SunDeep else Mint,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun LoadingStateCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.75f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(CobaltSoft),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    color = Cobalt,
                    strokeWidth = 2.5.dp,
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "正在获取今天的空教室…",
                color = Ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "并行查询 14 个节次，通常 1–2 秒完成",
                color = InkSoft,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun ErrorStateCard(message: String, onRetry: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.75f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(CoralSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = CoralDeep,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "暂时没拿到空教室",
                color = Ink,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                color = InkSoft,
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = Cobalt, contentColor = White),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 0.dp),
                modifier = Modifier.height(44.dp),
            ) {
                Text(text = "重新获取", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun InlineErrorBanner(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = CoralSoft,
        border = BorderStroke(1.dp, Coral.copy(alpha = 0.2f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = CoralDeep,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "本次刷新失败",
                    color = CoralDeep,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$message 当前显示上次成功获取的数据。",
                    color = CoralDeep.copy(alpha = 0.9f),
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                )
            }
        }
    }
}

@Composable
private fun SlotPickerCard(
    selectedSlots: Set<Int>,
    currentSlotIndex: Int?,
    onToggleSlot: (Int) -> Unit,
    onCurrentSlot: () -> Unit,
    onAllSlots: () -> Unit,
    onClearSlots: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.75f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "选节次",
                color = Ink,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "多选时，只显示这些节次全部空闲的教室",
                color = InkSoft,
                fontSize = 11.5.sp,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (currentSlotIndex != null) {
                    QuickPill(
                        label = "此刻",
                        selected = selectedSlots == setOf(currentSlotIndex),
                        onClick = onCurrentSlot,
                    )
                }
                QuickPill(
                    label = "全天空闲",
                    selected = selectedSlots == SlotTimes.allIndices,
                    onClick = onAllSlots,
                )
                QuickPill(
                    label = "不限时段",
                    selected = selectedSlots.isEmpty(),
                    onClick = onClearSlots,
                )
            }
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in SlotTimes.all.chunked(4)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (slot in row) {
                            SlotChip(
                                modifier = Modifier.weight(1f),
                                slot = slot,
                                selected = slot.index in selectedSlots,
                                isCurrent = slot.index == currentSlotIndex,
                                onClick = { onToggleSlot(slot.index) },
                            )
                        }
                        repeat(4 - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) CobaltSoft else Paper,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) Cobalt.copy(alpha = 0.28f) else Line.copy(alpha = 0.7f),
        ),
    ) {
        Text(
            text = label,
            color = if (selected) CobaltInk else InkSoft,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun SlotChip(
    modifier: Modifier,
    slot: TimeSlot,
    selected: Boolean,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Cobalt else Paper,
        border = if (selected) null else BorderStroke(1.dp, Line.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = slot.label,
                    color = if (selected) White else Ink,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                )
                if (isCurrent) {
                    Spacer(Modifier.width(3.dp))
                    Dot(if (selected) Sun else Cobalt, 5.dp)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = slot.start,
                color = if (selected) White.copy(alpha = 0.76f) else InkSoft,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                            )
        }
    }
}

@Composable
private fun BuildingFilterRow(
    buildings: List<String>,
    counts: Map<String, Int>,
    totalCount: Int,
    selectedBuilding: String?,
    onBuilding: (String?) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "教学楼",
                color = Ink,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = selectedBuilding ?: "全部楼栋",
                color = InkSoft,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SelectablePill(
                label = "全部",
                count = totalCount,
                selected = selectedBuilding == null,
                onClick = { onBuilding(null) },
            )
            buildings.forEach { building ->
                SelectablePill(
                    label = building,
                    count = counts[building] ?: 0,
                    selected = selectedBuilding == building,
                    onClick = { onBuilding(building) },
                )
            }
        }
    }
}

@Composable
private fun SearchAndFilterRow(
    query: String,
    minCapacity: Int?,
    favoritesOnly: Boolean,
    favoriteCount: Int,
    onQuery: (String) -> Unit,
    onCapacity: (Int?) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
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
                    text = "搜索教室号，如 305",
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
            textStyle = androidx.compose.ui.text.TextStyle(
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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SelectablePill(
                label = "不限座位",
                selected = minCapacity == null,
                onClick = { onCapacity(null) },
            )
            listOf(60, 100, 150).forEach { capacity ->
                SelectablePill(
                    label = "≥${capacity}座",
                    selected = minCapacity == capacity,
                    onClick = { onCapacity(capacity) },
                )
            }
            SelectablePill(
                label = "只看收藏",
                icon = Icons.Filled.Favorite,
                count = favoriteCount,
                selected = favoritesOnly,
                onClick = onToggleFavoritesOnly,
            )
        }
    }
}

@Composable
private fun SelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    count: Int? = null,
    icon: ImageVector? = null,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) Cobalt else White,
        border = if (selected) null else BorderStroke(1.dp, Line),
    ) {
        Row(
            modifier = Modifier.padding(start = 13.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) Sun else InkMuted,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = label,
                color = if (selected) White else Ink,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                lineHeight = 16.sp,
            )
            if (count != null) {
                Spacer(Modifier.width(5.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) White.copy(alpha = 0.2f) else Paper)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = count.toString(),
                        color = if (selected) White else InkSoft,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 13.sp,
                    )
                }
            }
        }
    }
}

private fun buildFilterSummary(
    selectedSlots: Set<Int>,
    building: String?,
    minCapacity: Int?,
    favoritesOnly: Boolean,
    query: String,
): String = buildList {
    add(RoomRules.selectedSlotsLabel(selectedSlots))
    if (building != null) add(building)
    if (minCapacity != null) add("≥${minCapacity}座")
    if (favoritesOnly) add("仅收藏")
    if (query.isNotBlank()) add("“${query.trim()}”")
}.joinToString(" · ")

@Composable
private fun ResultHeader(
    count: Int,
    summary: String,
    isFilterActive: Boolean,
    onReset: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "可选教室",
                    color = Ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.width(7.dp))
                Surface(
                    color = CobaltSoft,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = "$count 间",
                        color = CobaltInk,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = summary,
                color = InkSoft,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isFilterActive) {
            TextButton(
                onClick = onReset,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(36.dp),
            ) {
                Text(
                    text = "重置",
                    color = Cobalt,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun EmptyStateCard(onReset: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.75f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(CobaltSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = Cobalt,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "没有符合条件的教室",
                color = Ink,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "试试放宽节次、座位数，或清除搜索关键词。",
                color = InkSoft,
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onReset,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = Cobalt, contentColor = White),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 0.dp),
                modifier = Modifier.height(44.dp),
            ) {
                Text(text = "重置筛选", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RoomPairRow(
    pair: List<Room>,
    campusId: String,
    favorites: Set<String>,
    selectedSlots: Set<Int>,
    onClickRoom: (Room) -> Unit,
    onToggleFavorite: (Room) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        pair.forEach { room ->
            RoomCard(
                modifier = Modifier.weight(1f),
                room = room,
                isFavorite = RoomRules.favoriteKey(campusId, room.id) in favorites,
                selectedSlots = selectedSlots,
                onClick = { onClickRoom(room) },
                onToggleFavorite = { onToggleFavorite(room) },
            )
        }
        if (pair.size == 1) {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun RoomCard(
    modifier: Modifier,
    room: Room,
    isFavorite: Boolean,
    selectedSlots: Set<Int>,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val (badgeBg, badgeFg) = buildingColors(room.building)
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
                .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 12.dp),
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
                    text = "空 ${room.availableSlots.size} 节",
                    color = InkSoft,
                    fontSize = 10.5.sp,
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
                    val emphasized = available && (selectedSlots.isEmpty() || index in selectedSlots)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                when {
                                    emphasized -> Cobalt
                                    available -> Cobalt.copy(alpha = 0.26f)
                                    else -> Line
                                },
                            ),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (selectedSlots.isNotEmpty()) {
                    "第${RoomRules.compactSlotNumbers(selectedSlots)}节可用"
                } else {
                    "空 ${RoomRules.compactSlotNumbers(room.availableSlots)} 节"
                },
                color = if (selectedSlots.isNotEmpty()) Cobalt else InkSoft,
                fontSize = 10.5.sp,
                fontWeight = if (selectedSlots.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 4.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoomDetailSheet(
    room: Room,
    selectedSlots: Set<Int>,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenRoomCourses: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val (badgeBg, badgeFg) = buildingColors(room.building)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Paper,
        contentColor = Ink,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Line) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, bottom = 26.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(8.dp),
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
                        fontSize = 36.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = White,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Line.copy(alpha = 0.7f)),
                        ) {
                            Text(
                                text = room.capacity?.let { "$it 座" } ?: "座位未知",
                                color = InkSoft,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "今日空 ${room.availableSlots.size} 节",
                            color = InkSoft,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                Surface(
                    onClick = onToggleFavorite,
                    shape = RoundedCornerShape(50),
                    color = if (isFavorite) CoralSoft else White,
                    border = BorderStroke(
                        1.dp,
                        if (isFavorite) Coral.copy(alpha = 0.25f) else Line,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = null,
                            tint = if (isFavorite) Coral else InkSoft,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isFavorite) "已收藏" else "收藏",
                            color = if (isFavorite) CoralDeep else Ink,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Line),
            )
            Spacer(Modifier.height(18.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "今日节次",
                    color = Ink,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${room.availableSlots.size} / 14 节空闲",
                    color = InkSoft,
                    fontSize = 11.5.sp,
                )
            }
            Spacer(Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in SlotTimes.all.chunked(4)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (slot in row) {
                            DetailSlotCell(
                                modifier = Modifier.weight(1f),
                                slot = slot,
                                available = slot.index in room.availableSlots,
                                selectedInFilter = slot.index in selectedSlots,
                            )
                        }
                        repeat(4 - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selectedSlots.isNotEmpty()) {
                    LegendItem(Cobalt, "筛选节次")
                }
                LegendItem(Cobalt.copy(alpha = 0.28f), "今日空闲")
                LegendItem(Line, "今日有课")
            }
            Spacer(Modifier.height(14.dp))
            Surface(
                onClick = onOpenRoomCourses,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Cobalt,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "查看教室课程安排",
                            color = White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "逐节查看占用，并匹配本人课表的课程名",
                            color = White.copy(alpha = 0.82f),
                            fontSize = 10.5.sp,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "›",
                        color = White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "空教室来自今日实时接口；临时调课、教室借用等请以现场及教务系统为准。",
                color = InkSoft,
                fontSize = 11.5.sp,
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
private fun DetailSlotCell(
    modifier: Modifier,
    slot: TimeSlot,
    available: Boolean,
    selectedInFilter: Boolean,
) {
    val emphasized = selectedInFilter && available
    Surface(
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(14.dp),
        color = when {
            emphasized -> Cobalt
            available -> CobaltSoft
            else -> White
        },
        border = when {
            emphasized -> null
            available -> BorderStroke(1.dp, Cobalt.copy(alpha = 0.16f))
            else -> BorderStroke(1.dp, Line.copy(alpha = 0.65f))
        },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = slot.label,
                    color = when {
                        emphasized -> White
                        available -> CobaltInk
                        else -> InkSoft
                    },
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                if (emphasized) {
                    Spacer(Modifier.weight(1f))
                    Dot(Sun, 4.dp)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = slot.range,
                color = when {
                    emphasized -> White.copy(alpha = 0.8f)
                    else -> InkMuted
                },
                fontSize = 9.5.sp,
                lineHeight = 12.sp,
                maxLines = 1,
                            )
        }
    }
}

@Composable
fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(color, 6.dp)
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = InkSoft,
            fontSize = 10.5.sp,
        )
    }
}