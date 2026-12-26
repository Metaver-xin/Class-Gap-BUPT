package com.classgap.bupt.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.classgap.bupt.CloudUiState
import com.classgap.bupt.data.CloudAttachment
import com.classgap.bupt.data.CloudCoursewareFolder

private const val COURSE_OPTION_ASSIGNMENTS = 0
private const val COURSE_OPTION_COURSEWARE = 1

@Composable
fun CloudCourseDetailScreen(
    state: CloudUiState,
    courseId: String,
    onBack: () -> Unit,
    onReloadTree: () -> Unit,
    onOpenAssignment: (String) -> Unit,
    onOpenPreview: (CloudAttachment) -> Unit,
) {
    val course = state.course(courseId)
    val tree = state.courseTree?.takeIf { it.siteId == courseId }
    val assignments = state.assignmentsOf(courseId)
    val pendingCount = assignments.count { it.countsAsTodo }
    val folders: List<CloudCoursewareFolder> = tree?.folders.orEmpty()
    val totalFiles = tree?.totalFiles ?: folders.sumOf { it.attachments.size }
    var selectedOption by remember(courseId) { mutableStateOf(COURSE_OPTION_ASSIGNMENTS) }
    // 两个选项各自维护滚动位置：切换后从对应内容顶部开始，避免沿用另一个列表的滚动偏移。
    val listState: LazyListState = remember(courseId, selectedOption) { LazyListState() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper),
    ) {
        CloudDetailTopBar(
            title = course?.name ?: "课程详情",
            subtitle = course?.let { listOf(it.teacherText, it.departmentName).filter(String::isNotBlank).joinToString(" · ") }.orEmpty(),
            onBack = onBack,
            trailing = {
                TextButton(
                    onClick = onReloadTree,
                    enabled = !state.courseTreeLoading,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (state.courseTreeLoading) "同步中…" else "刷新",
                        color = if (state.courseTreeLoading) InkMuted else Cobalt,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
        ) {
            course?.let { info ->
                CourseInfoCard(info)
                Spacer(Modifier.height(11.dp))
            }
            CourseDetailOptionBar(
                selectedOption = selectedOption,
                assignmentSubtitle = when {
                    assignments.isEmpty() -> "暂无作业"
                    pendingCount > 0 -> "${assignments.size} 项 · $pendingCount 待完成"
                    else -> "${assignments.size} 项"
                },
                assignmentHighlight = pendingCount > 0,
                coursewareSubtitle = when {
                    tree == null && state.courseTreeLoading -> "读取中…"
                    tree == null && state.courseTreeError != null -> "加载失败"
                    tree == null -> "读取中…"
                    else -> "共 $totalFiles 个文件"
                },
                onSelect = { selectedOption = it },
            )
            Spacer(Modifier.height(3.dp))
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 9.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            if (selectedOption == COURSE_OPTION_ASSIGNMENTS) {
                if (assignments.isEmpty()) {
                    item(key = "assignments_empty") {
                        CloudEmptyCard(
                            title = "这门课暂无作业",
                            body = "教师发布作业后会显示在这里，点击可查看详情、提交或查看批改。",
                        )
                    }
                } else {
                    items(assignments, key = { "assignment_${it.id}" }) { assignment ->
                        CloudAssignmentCard(
                            assignment = assignment,
                            onClick = { onOpenAssignment(assignment.id) },
                        )
                    }
                }
            } else {
                when {
                    state.courseTreeLoading && tree == null -> {
                        item(key = "tree_loading") {
                            CoursewareLoadingCard()
                        }
                    }

                    state.courseTreeError != null && tree == null -> {
                        item(key = "tree_error") {
                            CloudErrorCard(
                                message = state.courseTreeError,
                                onRetry = onReloadTree,
                            )
                        }
                    }

                    tree != null && folders.isEmpty() -> {
                        item(key = "tree_empty") {
                            CloudEmptyCard(
                                title = "教师暂未上传课件",
                                body = "教师上传 PPT、PDF、Word 等资料后会显示在这里，支持在线预览与下载。",
                            )
                        }
                    }

                    else -> {
                        items(folders.size, key = { "folder_${folders[it].id}_$it" }) { index ->
                            CoursewareFolderCard(
                                folder = folders[index],
                                previewLoadingId = state.previewLoadingId,
                                onOpenPreview = onOpenPreview,
                            )
                        }
                    }
                }
            }

            item(key = "course_detail_footnote") {
                Text(
                    text = "在上方切换「课程作业」与「教师课件」；点击作业查看详情与提交，点击课件可在线预览。",
                    color = InkMuted,
                    fontSize = 10.5.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun CourseInfoCard(info: com.classgap.bupt.data.CloudCourse) {
    val (badgeBg, badgeFg) = cloudCourseColors(info.id)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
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
                    text = info.name.take(1).ifBlank { "课" },
                    color = badgeFg,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = info.name,
                    color = Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = listOf(
                        info.teacherText,
                        info.termName,
                        info.courseType,
                        info.kcsx,
                    ).filter { it.isNotBlank() }.distinct().joinToString(" · "),
                    color = InkSoft,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                )
                if (info.courseCode.isNotBlank() || info.departmentName.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = listOf(
                            if (info.courseCode.isNotBlank()) "课程编号 ${info.courseCode}" else "",
                            info.departmentName,
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        color = InkMuted,
                        fontSize = 10.5.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseDetailOptionBar(
    selectedOption: Int,
    assignmentSubtitle: String,
    assignmentHighlight: Boolean,
    coursewareSubtitle: String,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(White)
            .border(1.dp, Line.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        CourseDetailOptionItem(
            modifier = Modifier.weight(1f),
            selected = selectedOption == COURSE_OPTION_ASSIGNMENTS,
            title = "课程作业",
            subtitle = assignmentSubtitle,
            subtitleAccent = assignmentHighlight,
            onClick = { onSelect(COURSE_OPTION_ASSIGNMENTS) },
        )
        CourseDetailOptionItem(
            modifier = Modifier.weight(1f),
            selected = selectedOption == COURSE_OPTION_COURSEWARE,
            title = "教师课件",
            subtitle = coursewareSubtitle,
            subtitleAccent = false,
            onClick = { onSelect(COURSE_OPTION_COURSEWARE) },
        )
    }
}

@Composable
private fun CourseDetailOptionItem(
    modifier: Modifier,
    selected: Boolean,
    title: String,
    subtitle: String,
    subtitleAccent: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Cobalt else Color.Transparent,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                color = if (selected) White else Ink,
                fontSize = 13.5.sp,
                lineHeight = 17.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = when {
                    selected && subtitleAccent -> Sun
                    selected -> White.copy(alpha = 0.78f)
                    subtitleAccent -> CoralDeep
                    else -> InkMuted
                },
                fontSize = 10.sp,
                lineHeight = 13.sp,
                fontWeight = if (subtitleAccent) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CoursewareLoadingCard() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp),
        shape = RoundedCornerShape(22.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = Cobalt,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.height(9.dp))
            Text(
                text = "正在读取教师上传的课件…",
                color = InkSoft,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun CoursewareFolderCard(
    folder: CloudCoursewareFolder,
    previewLoadingId: String?,
    onOpenPreview: (CloudAttachment) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = White,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Sun),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = folder.title.ifBlank { "未命名章节" },
                    color = Ink,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${folder.attachments.size} 个文件",
                    color = InkMuted,
                    fontSize = 10.5.sp,
                )
            }
            if (folder.path.isNotBlank() && folder.path != folder.title) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = folder.path,
                    color = InkMuted,
                    fontSize = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            folder.attachments.forEachIndexed { index, attachment ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .height(1.dp)
                            .background(Line.copy(alpha = 0.65f)),
                    )
                }
                CoursewareAttachmentRow(
                    attachment = attachment,
                    loading = previewLoadingId == attachment.resourceId,
                    onClick = { onOpenPreview(attachment) },
                )
            }
        }
    }
}

@Composable
private fun CoursewareAttachmentRow(
    attachment: CloudAttachment,
    loading: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ext = attachment.ext.uppercase().ifBlank { "FILE" }
        val (bg, fg) = cloudFileColors(ext)
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = ext.take(4),
                color = fg,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = attachment.name,
                color = Ink,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (attachment.sizeText.isNotBlank()) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = attachment.sizeText,
                    color = InkMuted,
                    fontSize = 10.sp,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = Cobalt,
                strokeWidth = 1.8.dp,
            )
        } else {
            CloudPill(text = "预览", bg = CobaltSoft, fg = CobaltInk)
        }
    }
}

internal fun cloudFileColors(extRaw: String): Pair<Color, Color> {
    val ext = extRaw.lowercase()
    return when (ext) {
        "ppt", "pptx" -> CoralSoft to CoralDeep
        "doc", "docx" -> CobaltSoft to CobaltInk
        "xls", "xlsx", "csv" -> MintSoft to Color(0xFF0B7455)
        "pdf" -> Color(0xFFFFECE6) to Color(0xFFB8381D)
        "zip", "rar", "7z" -> SunSoft to SunDeep
        "png", "jpg", "jpeg", "gif", "webp" -> Color(0xFFE6F6F5) to Color(0xFF0B6A75)
        "mp4", "mov", "mp3", "m4a", "wav" -> Color(0xFFE9EFFF) to Color(0xFF2448B0)
        else -> PaperDeep to InkSoft
    }
}