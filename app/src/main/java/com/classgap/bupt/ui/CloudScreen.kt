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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.classgap.bupt.AppUiState
import com.classgap.bupt.AssignmentFilter
import com.classgap.bupt.CloudTab
import com.classgap.bupt.CloudUiState
import com.classgap.bupt.TimetableUiState
import com.classgap.bupt.data.CloudAssignment
import com.classgap.bupt.data.CloudAttachment
import com.classgap.bupt.data.CloudCourse
import com.classgap.bupt.data.Course
import com.classgap.bupt.data.JwglGrade
import com.classgap.bupt.data.JwglGrades
import com.classgap.bupt.data.UCloudClient
import java.util.Locale

@Composable
fun CloudScreen(
    state: CloudUiState,
    appState: AppUiState,
    timetableState: TimetableUiState,
    notificationPermissionGranted: Boolean,
    onRefresh: () -> Unit,
    onOpenLogin: () -> Unit,
    onDismissLogin: () -> Unit,
    onLoginSuccess: (String, String?, String?) -> Unit,
    onLogoutCloud: () -> Unit,
    onSelectTab: (CloudTab) -> Unit,
    onOpenCourse: (String) -> Unit,
    onCloseCourse: () -> Unit,
    onReloadCourseTree: () -> Unit,
    onOpenAssignment: (String) -> Unit,
    onCloseAssignment: () -> Unit,
    onRetryAssignment: () -> Unit,
    onSubmitAssignment: (String, List<com.classgap.bupt.CloudUploadFile>) -> Unit,
    onOpenPreview: (CloudAttachment) -> Unit,
    onClosePreview: () -> Unit,
    onRefreshGrades: () -> Unit,
    onSelectGradesTerm: (String?) -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenProfile: () -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onSelectWeek: (Int) -> Unit,
    onBackToCurrentWeek: () -> Unit,
    onRefreshTimetable: () -> Unit,
    onOpenRoom: (Course, String) -> Unit,
) {
    if (state.loginVisible) {
        CloudLoginDialog(
            onDismiss = onDismissLogin,
            onSuccess = onLoginSuccess,
        )
    }
    state.preview?.let { preview ->
        CloudPreviewDialog(
            preview = preview,
            onDismiss = onClosePreview,
        )
    }

    val detail = state.assignmentDetail
    when {
        state.selectedAssignmentId != null && detail != null -> CloudAssignmentDetailScreen(
            detail = detail,
            onBack = onCloseAssignment,
            onRetry = onRetryAssignment,
            onSubmit = onSubmitAssignment,
            onOpenPreview = onOpenPreview,
        )

        state.selectedCourseId != null -> CloudCourseDetailScreen(
            state = state,
            courseId = state.selectedCourseId,
            onBack = onCloseCourse,
            onReloadTree = onReloadCourseTree,
            onOpenAssignment = onOpenAssignment,
            onOpenPreview = onOpenPreview,
        )

        else -> CloudHome(
            state = state,
            appState = appState,
            timetableState = timetableState,
            notificationPermissionGranted = notificationPermissionGranted,
            onRefresh = onRefresh,
            onOpenLogin = onOpenLogin,
            onLogoutCloud = onLogoutCloud,
            onSelectTab = onSelectTab,
            onOpenCourse = onOpenCourse,
            onOpenAssignment = onOpenAssignment,
            onRefreshGrades = onRefreshGrades,
            onSelectGradesTerm = onSelectGradesTerm,
            onToggleReminder = onToggleReminder,
            onRequestNotificationPermission = onRequestNotificationPermission,
            onOpenProfile = onOpenProfile,
            onPrevWeek = onPrevWeek,
            onNextWeek = onNextWeek,
            onSelectWeek = onSelectWeek,
            onBackToCurrentWeek = onBackToCurrentWeek,
            onRefreshTimetable = onRefreshTimetable,
            onOpenRoom = onOpenRoom,
        )
    }
}

@Composable
private fun CloudHome(
    state: CloudUiState,
    appState: AppUiState,
    timetableState: TimetableUiState,
    notificationPermissionGranted: Boolean,
    onRefresh: () -> Unit,
    onOpenLogin: () -> Unit,
    onLogoutCloud: () -> Unit,
    onSelectTab: (CloudTab) -> Unit,
    onOpenCourse: (String) -> Unit,
    onOpenAssignment: (String) -> Unit,
    onRefreshGrades: () -> Unit,
    onSelectGradesTerm: (String?) -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenProfile: () -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onSelectWeek: (Int) -> Unit,
    onBackToCurrentWeek: () -> Unit,
    onRefreshTimetable: () -> Unit,
    onOpenRoom: (Course, String) -> Unit,
) {
    val timetableMode = state.tab == CloudTab.TIMETABLE
    val headerRefreshing = if (timetableMode) {
        timetableState.loading || timetableState.loadingWeek != null
    } else {
        state.loading
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper),
    ) {
        CloudHomeHeader(
            state = state,
            timetableMode = timetableMode,
            refreshing = headerRefreshing,
            onRefresh = if (timetableMode) onRefreshTimetable else onRefresh,
            onLogoutCloud = onLogoutCloud,
        )

        CloudTabBar(
            selected = state.tab,
            pendingCount = state.pendingCount,
            onSelect = onSelectTab,
        )
        if (!timetableMode && state.sessionPresent && state.refreshing) {
            androidx.compose.material3.LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = Cobalt,
                trackColor = CobaltSoft,
            )
        } else {
            Spacer(Modifier.height(2.dp))
        }

        when {
            timetableMode -> TimetableScreen(
                state = appState,
                timetableState = timetableState,
                onPrevWeek = onPrevWeek,
                onNextWeek = onNextWeek,
                onSelectWeek = onSelectWeek,
                onBackToCurrentWeek = onBackToCurrentWeek,
                onRefresh = onRefreshTimetable,
                onOpenRoom = onOpenRoom,
                embedded = true,
            )

            state.autoLoginRunning -> {
                CloudLoadingCard(text = "正在使用已保存账号自动登录教学云…")
            }

            !state.sessionPresent -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.error != null) {
                    CloudInlineBanner(
                        text = state.error,
                        container = CoralSoft,
                        content = CoralDeep,
                        actionLabel = "重新登录",
                        onAction = onOpenLogin,
                    )
                }
                CloudLoginPromptCard(onOpenLogin = onOpenLogin)
                CloudFeatureHint()
            }

            state.user == null && state.loading -> {
                CloudLoadingCard(text = "正在同步教学云课程与作业…")
            }

            state.user == null && state.error != null -> {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CloudErrorCard(message = state.error, onRetry = onRefresh)
                    CloudLoginPromptCard(onOpenLogin = onOpenLogin, compact = true)
                }
            }

            state.user == null -> {
                CloudLoadingCard(text = "正在读取教学云数据…")
            }

            else -> {
                if (state.error != null) {
                    CloudInlineBanner(
                        text = state.error,
                        container = CoralSoft,
                        content = CoralDeep,
                        actionLabel = "重试",
                        onAction = onRefresh,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                    )
                }
                if (state.partialWarning != null) {
                    CloudInlineBanner(
                        text = state.partialWarning,
                        container = SunSoft,
                        content = SunDeep,
                        actionLabel = "重试",
                        onAction = onRefresh,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                    )
                }
                when (state.tab) {
                    CloudTab.COURSES -> CloudCoursesTab(
                        state = state,
                        onOpenCourse = onOpenCourse,
                    )

                    CloudTab.ASSIGNMENTS -> CloudAssignmentsTab(
                        state = state,
                        notificationPermissionGranted = notificationPermissionGranted,
                        onOpenAssignment = onOpenAssignment,
                        onToggleReminder = onToggleReminder,
                        onRequestNotificationPermission = onRequestNotificationPermission,
                        onOpenProfile = onOpenProfile,
                    )

                    CloudTab.GRADES -> CloudGradesTab(
                        state = state,
                        onRefresh = onRefreshGrades,
                        onSelectTerm = onSelectGradesTerm,
                    )

                    CloudTab.TIMETABLE -> Unit
                }
            }
        }
    }
}

@Composable
private fun CloudHomeHeader(
    state: CloudUiState,
    timetableMode: Boolean,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onLogoutCloud: () -> Unit,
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
                .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(boxSize = 30.dp)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "教学云",
                        color = White,
                        fontSize = 22.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = if (timetableMode) "个人课表 · 来自北邮教务系统" else "课程 · 作业 · 课表 · 成绩",
                        color = White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                if (state.sessionPresent || timetableMode) {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !refreshing,
                    ) {
                        if (refreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = White,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = if (timetableMode) "刷新个人课表" else "刷新教学云",
                                tint = White,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = White.copy(alpha = 0.13f),
                shape = RoundedCornerShape(22.dp),
            ) {
                val user = state.user
                if (user == null) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = null,
                                tint = White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    state.autoLoginRunning -> "正在自动登录 · 北邮教学云"
                                    state.sessionPresent -> "正在连接 · 北邮教学云"
                                    else -> "未登录 · 北邮教学云"
                                },
                                color = White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = when {
                                    state.autoLoginRunning -> "使用本机加密保存的账号恢复登录…"
                                    state.sessionPresent -> "正在读取账号信息…"
                                    else -> "登录后同步课程、作业、课件与成绩"
                                },
                                color = White.copy(alpha = 0.72f),
                                fontSize = 11.5.sp,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Sun),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = user.name.take(1).ifBlank { "云" },
                                color = Ink,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user.name.ifBlank { user.account },
                                color = White,
                                fontSize = 17.sp,
                                lineHeight = 21.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = listOf(user.deptName, user.major)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                    .ifBlank { user.account },
                                color = White.copy(alpha = 0.72f),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TextButton(
                            onClick = onLogoutCloud,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "退出",
                                color = White.copy(alpha = 0.86f),
                                fontSize = 11.5.sp,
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
private fun CloudLoginPromptCard(
    onOpenLogin: () -> Unit,
    compact: Boolean = false,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = if (compact) 14.dp else 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(CobaltSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = Cobalt,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "登录北邮教学云",
                        color = Ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "统一身份认证 · 与教务系统同一学号",
                        color = InkSoft,
                        fontSize = 11.5.sp,
                    )
                }
            }
            if (!compact) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "使用北邮统一身份认证账号登录 ucloud.bupt.edu.cn，即可查看本学期课程、作业详情与待办提醒、教师上传的课件，以及查询教务最终成绩。",
                    color = InkSoft,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                )
            }
            Spacer(Modifier.height(14.dp))
            Surface(
                onClick = onOpenLogin,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Cobalt,
            ) {
                Text(
                    text = "前往统一身份认证登录",
                    color = White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "账号密码只提交给 auth.bupt.edu.cn；开启「教学云自动登录」后会用 Android 系统密钥库 AES-256-GCM 加密保存，登录过期自动续期或重登。",
                color = InkMuted,
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
            )
        }
    }
}

@Composable
private fun CloudFeatureHint() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.7f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            CloudFeatureRow("课程与课件", "按课程查看教师上传的 PPT、PDF、Word 等课件，支持在线预览与下载。")
            Spacer(Modifier.height(10.dp))
            CloudFeatureRow("作业与提醒", "查看作业要求与截止时间，设置未完成提醒，并可直接在 App 内提交文字和附件。")
            Spacer(Modifier.height(10.dp))
            CloudFeatureRow("个人课表", "无需登录教学云也能按教学周查看本人课表，点击课程可看详情并跳到对应教室当天安排。")
            Spacer(Modifier.height(10.dp))
            CloudFeatureRow("成绩查询", "读取教务最终成绩，按学期查看绩点、学分与加权成绩。")
        }
    }
}

@Composable
private fun CloudFeatureRow(title: String, body: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(Sun),
        )
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = body,
                color = InkSoft,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
            )
        }
    }
}

@Composable
private fun CloudTabBar(
    selected: CloudTab,
    pendingCount: Int,
    onSelect: (CloudTab) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 2.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(White)
            .border(1.dp, Line.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        CloudTabItem(
            modifier = Modifier.weight(1f),
            selected = selected == CloudTab.COURSES,
            label = "课程",
            onClick = { onSelect(CloudTab.COURSES) },
        )
        CloudTabItem(
            modifier = Modifier.weight(1f),
            selected = selected == CloudTab.ASSIGNMENTS,
            label = "作业",
            badge = if (pendingCount > 0) pendingCount.toString() else "",
            onClick = { onSelect(CloudTab.ASSIGNMENTS) },
        )
        CloudTabItem(
            modifier = Modifier.weight(1f),
            selected = selected == CloudTab.TIMETABLE,
            label = "课表",
            onClick = { onSelect(CloudTab.TIMETABLE) },
        )
        CloudTabItem(
            modifier = Modifier.weight(1f),
            selected = selected == CloudTab.GRADES,
            label = "成绩",
            onClick = { onSelect(CloudTab.GRADES) },
        )
    }
}

@Composable
private fun CloudTabItem(
    modifier: Modifier,
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    badge: String = "",
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Cobalt else Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(vertical = 9.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = if (selected) White else InkSoft,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
            )
            if (badge.isNotBlank()) {
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) Sun else Coral)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = badge,
                        color = if (selected) Ink else White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 课程列表
// ---------------------------------------------------------------------------

@Composable
private fun CloudCoursesTab(
    state: CloudUiState,
    onOpenCourse: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(state.courses, query) {
        val keyword = query.trim()
        if (keyword.isEmpty()) {
            state.courses
        } else {
            state.courses.filter { course ->
                course.name.contains(keyword, ignoreCase = true) ||
                    course.teacherText.contains(keyword, ignoreCase = true) ||
                    course.courseCode.contains(keyword, ignoreCase = true) ||
                    course.departmentName.contains(keyword, ignoreCase = true)
            }
        }
    }
    val termName = state.courses.firstOrNull()?.termName.orEmpty().ifBlank { "当前学期" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        item(key = "courses_summary") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$termName · ${state.courses.size} 门课程",
                        color = Ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (state.pendingCount > 0) {
                            "待完成作业 ${state.pendingCount} 项，点击课程查看作业与课件"
                        } else {
                            "点击课程查看作业与教师课件"
                        },
                        color = InkSoft,
                        fontSize = 11.5.sp,
                    )
                }
            }
        }

        if (state.courses.size > 4) {
            item(key = "courses_search") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "搜索课程名 / 教师 / 课程编号",
                            color = InkMuted,
                            fontSize = 13.sp,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = InkSoft,
                            modifier = Modifier.size(19.dp),
                        )
                    },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "清空",
                                    tint = InkSoft,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else {
                        null
                    },
                    shape = RoundedCornerShape(18.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    colors = cloudFieldColors(),
                )
            }
        }

        if (filtered.isEmpty()) {
            item(key = "courses_empty") {
                CloudEmptyCard(
                    title = if (state.courses.isEmpty()) "本学期暂无课程" else "没有匹配的课程",
                    body = if (state.courses.isEmpty()) "教学云当前学期未返回课程数据，可刷新重试。" else "换一个课程名或教师关键词试试。",
                )
            }
        } else {
            items(filtered, key = { it.id }) { course ->
                CloudCourseCard(
                    course = course,
                    pendingCount = state.upcomingCount(course.id),
                    onClick = { onOpenCourse(course.id) },
                )
            }
        }
    }
}

@Composable
private fun CloudCourseCard(
    course: CloudCourse,
    pendingCount: Int,
    onClick: () -> Unit,
) {
    val (badgeBg, badgeFg) = cloudCourseColors(course.id)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
    ) {
        Row(
            modifier = Modifier.padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = course.name.take(1).ifBlank { "课" },
                    color = badgeFg,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = course.name,
                    color = Ink,
                    fontSize = 14.5.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = course.teacherText,
                    color = InkSoft,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOf(course.departmentName, course.courseType, course.kcsx)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" · ")
                if (meta.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = meta,
                        color = InkMuted,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (pendingCount > 0) {
                    CloudPill(text = "$pendingCount 项待办", bg = SunSoft, fg = SunDeep)
                } else {
                    CloudPill(text = "查看 ›", bg = CobaltSoft, fg = CobaltInk)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 作业与提醒
// ---------------------------------------------------------------------------

@Composable
private fun CloudAssignmentsTab(
    state: CloudUiState,
    notificationPermissionGranted: Boolean,
    onOpenAssignment: (String) -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    var filter by remember { mutableStateOf(AssignmentFilter.ALL) }
    val pending = state.pendingTodos
    val submittedCount = state.assignments.count { it.assignmentStatus == 0 || it.assignmentStatus == 1 }
    val list = remember(state.assignments, filter) {
        when (filter) {
            AssignmentFilter.ALL -> state.assignments
            AssignmentFilter.PENDING -> state.assignments.filter { it.countsAsTodo }
            AssignmentFilter.SUBMITTED -> state.assignments.filter { it.assignmentStatus == 0 || it.assignmentStatus == 1 }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        item(key = "reminder") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = White,
                border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(SunSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = null,
                                tint = SunDeep,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "作业未完成提醒",
                                color = Ink,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (pending.isEmpty()) {
                                    "当前没有未完成作业，开启后会在有作业待完成时提醒"
                                } else {
                                    "有 ${pending.size} 项作业待完成，系统通知提醒截止时间"
                                },
                                color = InkSoft,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                            )
                        }
                        Switch(
                            checked = state.reminderEnabled,
                            onCheckedChange = onToggleReminder,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = White,
                                checkedTrackColor = Cobalt,
                                uncheckedThumbColor = White,
                                uncheckedTrackColor = InkMuted.copy(alpha = 0.5f),
                                uncheckedBorderColor = Color.Transparent,
                            ),
                        )
                    }
                    if (state.reminderEnabled && !notificationPermissionGranted) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(CoralSoft)
                                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "系统通知权限未开启，目前仅能在 App 内看到提醒。",
                                color = CoralDeep,
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = onRequestNotificationPermission,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "开启",
                                    color = CoralDeep,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "通知设置与账号管理可在「我的」中调整",
                            color = InkMuted,
                            fontSize = 10.5.sp,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onOpenProfile,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "去设置 ›",
                                color = Cobalt,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        item(key = "filters") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CloudFilterPill(
                    label = "全部 ${state.assignments.size}",
                    selected = filter == AssignmentFilter.ALL,
                    onClick = { filter = AssignmentFilter.ALL },
                )
                CloudFilterPill(
                    label = "待完成 ${pending.size}",
                    selected = filter == AssignmentFilter.PENDING,
                    onClick = { filter = AssignmentFilter.PENDING },
                )
                CloudFilterPill(
                    label = "已提交 $submittedCount",
                    selected = filter == AssignmentFilter.SUBMITTED,
                    onClick = { filter = AssignmentFilter.SUBMITTED },
                )
            }
        }

        when {
            state.assignments.isEmpty() -> {
                item(key = "assignments_empty") {
                    CloudEmptyCard(
                        title = "暂无作业",
                        body = "本学期当前没有已发布的作业；有新作业时可下拉刷新或点击右上角刷新。",
                    )
                }
            }

            list.isEmpty() -> {
                item(key = "assignments_filter_empty") {
                    CloudEmptyCard(
                        title = if (filter == AssignmentFilter.PENDING) "没有待完成作业" else "没有符合条件的作业",
                        body = "切换筛选条件查看其他作业。",
                    )
                }
            }

            else -> {
                items(list, key = { it.id }) { assignment ->
                    CloudAssignmentCard(
                        assignment = assignment,
                        onClick = { onOpenAssignment(assignment.id) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun CloudAssignmentCard(
    assignment: CloudAssignment,
    onClick: () -> Unit,
) {
    val (statusBg, statusFg) = cloudStatusColor(assignment.status, assignment.assignmentStatus)
    val pending = assignment.countsAsTodo
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = White,
        border = BorderStroke(1.dp, if (pending) Sun.copy(alpha = 0.42f) else Line.copy(alpha = 0.8f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = assignment.courseName,
                    color = CobaltInk,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                CloudPill(text = assignment.statusLabel, bg = statusBg, fg = statusFg)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = assignment.title.ifBlank { "未命名作业" },
                color = Ink,
                fontSize = 14.5.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "截止 ${assignment.deadlineLabel}",
                    color = if (pending) CoralDeep else InkSoft,
                    fontSize = 11.sp,
                    fontWeight = if (pending) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (assignment.isGraded) {
                    Text(
                        text = "已批改",
                        color = Mint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Text(
                        text = "查看详情 ›",
                        color = Cobalt,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
internal fun CloudFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) Cobalt else White,
        border = BorderStroke(1.dp, if (selected) Cobalt else Line),
    ) {
        Text(
            text = label,
            color = if (selected) White else InkSoft,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// 成绩查询
// ---------------------------------------------------------------------------

@Composable
private fun CloudGradesTab(
    state: CloudUiState,
    onRefresh: () -> Unit,
    onSelectTerm: (String?) -> Unit,
) {
    when {
        state.gradesLoading && state.grades == null -> {
            CloudLoadingCard(text = "正在读取教务成绩…")
        }

        state.gradesError != null && state.grades == null -> {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CloudErrorCard(message = state.gradesError, onRetry = onRefresh)
            }
        }

        state.grades == null -> {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                CloudEmptyCard(
                    title = "尚未加载成绩",
                    body = "点击下方按钮从教务系统读取最终成绩。",
                    actionLabel = "加载成绩",
                    onAction = onRefresh,
                )
            }
        }

        else -> CloudGradesContent(
            grades = state.grades,
            selectedTerm = state.gradesTerm,
            loading = state.gradesLoading,
            error = state.gradesError,
            onRefresh = onRefresh,
            onSelectTerm = onSelectTerm,
        )
    }
}

@Composable
private fun CloudGradesContent(
    grades: JwglGrades,
    selectedTerm: String?,
    loading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onSelectTerm: (String?) -> Unit,
) {
    val entries = remember(grades.entries, selectedTerm) {
        if (selectedTerm == null) grades.entries else grades.entries.filter { it.term == selectedTerm }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "grades_summary") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = White,
                border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "教务最终成绩",
                                color = Ink,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "来源 jwgl.bupt.edu.cn · 更新于 ${BeijingTimeLabel(grades.fetchedAt)}",
                                color = InkMuted,
                                fontSize = 10.5.sp,
                            )
                        }
                        TextButton(
                            onClick = onRefresh,
                            enabled = !loading,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = if (loading) "刷新中…" else "刷新",
                                color = if (loading) InkMuted else Cobalt,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GradeStat(
                            modifier = Modifier.weight(1f),
                            label = "加权绩点",
                            value = formatDecimal(grades.weightedGpa, 2),
                            accent = Cobalt,
                        )
                        GradeStat(
                            modifier = Modifier.weight(1f),
                            label = "加权平均分",
                            value = formatDecimal(grades.weightedAverage, 1),
                            accent = Mint,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GradeStat(
                            modifier = Modifier.weight(1f),
                            label = "所修门数",
                            value = grades.totalCourses.toString(),
                            accent = SunDeep,
                        )
                        GradeStat(
                            modifier = Modifier.weight(1f),
                            label = "所修总学分",
                            value = formatCredit(grades.totalCredits),
                            accent = CoralDeep,
                        )
                    }
                    if (error != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "刷新失败：$error",
                            color = CoralDeep,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }

        if (grades.terms.isNotEmpty()) {
            item(key = "grades_terms") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CloudFilterPill(
                        label = "全部 ${grades.entries.size}",
                        selected = selectedTerm == null,
                        onClick = { onSelectTerm(null) },
                    )
                    for (term in grades.terms) {
                        val count = remember(grades.entries, term) { grades.entries.count { it.term == term } }
                        CloudFilterPill(
                            label = "$term · $count",
                            selected = selectedTerm == term,
                            onClick = { onSelectTerm(term) },
                        )
                    }
                }
            }
        }

        if (entries.isEmpty()) {
            item(key = "grades_empty") {
                CloudEmptyCard(
                    title = "暂无成绩记录",
                    body = "所选学期尚未公布成绩，或教务系统未返回成绩数据。",
                )
            }
        } else {
            items(entries, key = { "${it.term}|${it.courseCode}|${it.courseName}" }) { grade ->
                CloudGradeCard(grade)
            }
        }
    }
}

@Composable
private fun GradeStat(
    modifier: Modifier,
    label: String,
    value: String,
    accent: Color,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Paper)
            .padding(horizontal = 11.dp, vertical = 8.dp),
    ) {
        Text(
            text = value,
            color = accent,
            fontSize = 19.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = InkSoft,
            fontSize = 10.5.sp,
        )
    }
}

@Composable
private fun CloudGradeCard(grade: JwglGrade) {
    val scoreColor = when {
        grade.isFailed -> ErrorRed
        grade.scoreValue != null && grade.scoreValue!! >= 90.0 -> Mint
        else -> CobaltInk
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = grade.courseName.ifBlank { "未知课程" },
                    color = Ink,
                    fontSize = 13.5.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                val meta = listOf(
                    grade.term,
                    if (grade.creditText.isNotBlank()) "${grade.creditText} 学分" else "",
                    if (grade.gpaText.isNotBlank()) "绩点 ${grade.gpaText}" else "",
                    grade.examType,
                    grade.nature,
                ).filter { it.isNotBlank() }.joinToString(" · ")
                Text(
                    text = meta,
                    color = InkSoft,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (grade.flag.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = grade.flag,
                        color = if (grade.isFailed) ErrorRed else CoralDeep,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = grade.score.ifBlank { "—" },
                    color = scoreColor,
                    fontSize = 22.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
                val sub = listOf(
                    if (grade.hours.isNotBlank()) "${grade.hours}学时" else "",
                    grade.attribute,
                ).filter { it.isNotBlank() }.joinToString(" · ")
                if (sub.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = sub,
                        color = InkMuted,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 公共小组件
// ---------------------------------------------------------------------------

@Composable
internal fun CloudDetailTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Paper)
            .statusBarsPadding()
            .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                tint = Ink,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Ink,
                fontSize = 16.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = InkSoft,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
internal fun CloudPill(
    text: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg,
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp),
        )
    }
}

@Composable
internal fun CloudEmptyCard(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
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
                text = title,
                color = Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = body,
                color = InkMuted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onAction) {
                    Text(
                        text = actionLabel,
                        color = Cobalt,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
internal fun CloudErrorCard(
    message: String,
    onRetry: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = CoralSoft,
        border = BorderStroke(1.dp, Coral.copy(alpha = 0.32f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "加载失败",
                color = CoralDeep,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                color = CoralDeep.copy(alpha = 0.86f),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onRetry) {
                Text(
                    text = "重新加载",
                    color = CoralDeep,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
internal fun CloudInlineBanner(
    text: String,
    container: Color,
    content: Color,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = container,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                color = content,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null && onAction != null) {
                TextButton(
                    onClick = onAction,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = actionLabel,
                        color = content,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
internal fun CloudLoadingCard(text: String) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 16.dp)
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
                text = text,
                color = InkSoft,
                fontSize = 12.5.sp,
            )
        }
    }
}

@Composable
internal fun cloudFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Cobalt,
    unfocusedBorderColor = Line,
    focusedContainerColor = White,
    unfocusedContainerColor = White,
    disabledContainerColor = White,
    cursorColor = Cobalt,
    focusedTextColor = Ink,
    unfocusedTextColor = Ink,
)

internal fun cloudCourseColors(seed: String): Pair<Color, Color> {
    val palette = listOf(
        CobaltSoft to CobaltInk,
        SunSoft to SunDeep,
        CoralSoft to CoralDeep,
        MintSoft to Color(0xFF0B7455),
        Color(0xFFE6F6F5) to Color(0xFF0B6A75),
        Color(0xFFE9EFFF) to Color(0xFF2448B0),
    )
    val index = (seed.hashCode() and 0x7fffffff) % palette.size
    return palette[index]
}

internal fun formatDecimal(value: Double?, digits: Int): String {
    if (value == null) return "—"
    return String.format(Locale.US, "%.${digits}f", value)
}

internal fun formatCredit(value: Double): String {
    return if (value == value.toLong().toDouble()) value.toLong().toString() else String.format(Locale.US, "%.1f", value)
}

internal fun formatFileSize(bytes: Long): String = UCloudClient.formatBytes(bytes)

@Composable
private fun BeijingTimeLabel(millis: Long): String {
    val zone = com.classgap.bupt.data.BeijingTime.zone
    val time = java.time.Instant.ofEpochMilli(millis).atZone(zone)
    return "%02d-%02d %02d:%02d".format(
        time.monthValue,
        time.dayOfMonth,
        time.hour,
        time.minute,
    ) + " 北京时间"
}