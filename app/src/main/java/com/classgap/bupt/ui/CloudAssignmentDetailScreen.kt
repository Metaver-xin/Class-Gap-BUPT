package com.classgap.bupt.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.classgap.bupt.CloudAssignmentDetailUi
import com.classgap.bupt.CloudUploadFile
import com.classgap.bupt.data.CloudAssignmentRules
import com.classgap.bupt.data.CloudAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_PICK_FILE_BYTES = 30L * 1024 * 1024
private const val MAX_ATTACHMENTS = 10

@Composable
fun CloudAssignmentDetailScreen(
    detail: CloudAssignmentDetailUi,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSubmit: (String, List<CloudUploadFile>) -> Unit,
    onOpenPreview: (CloudAttachment) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var content by remember(detail.assignmentId) { mutableStateOf("") }
    var contentInitialized by remember(detail.assignmentId) { mutableStateOf(false) }
    var pickedFiles by remember(detail.assignmentId) { mutableStateOf(listOf<CloudUploadFile>()) }
    var pickedError by remember(detail.assignmentId) { mutableStateOf<String?>(null) }

    LaunchedEffect(detail.assignmentId, detail.loading, detail.error) {
        if (!contentInitialized && !detail.loading && detail.error == null) {
            content = detail.submitView?.content.orEmpty()
            contentInitialized = true
        }
    }
    LaunchedEffect(detail.assignmentId, detail.assignmentStatus) {
        if (detail.assignmentStatus == 0 || detail.assignmentStatus == 1) {
            pickedFiles = emptyList()
            pickedError = null
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (detail.myAttachments.size + pickedFiles.size >= MAX_ATTACHMENTS) {
            pickedError = "最多添加 $MAX_ATTACHMENTS 个附件"
            return@rememberLauncherForActivityResult
        }
        val resolver = context.contentResolver
        var displayName = "附件"
        var size = -1L
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIndex >= 0 && !cursor.isNull(nameIndex)) displayName = cursor.getString(nameIndex)
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
                }
            }
        }
        if (size > MAX_PICK_FILE_BYTES) {
            pickedError = "单个附件需小于 30MB（当前文件 ${formatFileSize(size)}）"
            return@rememberLauncherForActivityResult
        }
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        scope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) { readLimitedBytes(context, uri, MAX_PICK_FILE_BYTES) }
                pickedFiles = pickedFiles + CloudUploadFile(
                    name = displayName.ifBlank { "附件" },
                    mimeType = mime,
                    bytes = bytes,
                )
                pickedError = null
            } catch (error: Exception) {
                pickedError = if (error.message == "too_large") {
                    "单个附件需小于 30MB"
                } else {
                    "读取附件失败，请重新选择文件"
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper),
    ) {
        CloudDetailTopBar(
            title = "作业详情",
            subtitle = listOf(detail.courseName, detail.courseTeacher)
                .filter { it.isNotBlank() }
                .joinToString(" · "),
            onBack = onBack,
        )

        val data = detail.detail
        when {
            detail.loading -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp),
                ) {
                    item { CloudLoadingCard(text = "正在读取作业要求与提交状态…") }
                }
            }

            detail.error != null -> {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    CloudErrorCard(message = detail.error, onRetry = onRetry)
                }
            }

            data == null -> {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                    CloudErrorCard(message = "作业数据为空，请重试。", onRetry = onRetry)
                }
            }

            else -> {
                val (statusBg, statusFg) = cloudStatusColor(detail.status, detail.assignmentStatus)
                val score = listOfNotNull(
                    detail.submitView?.assignmentScore?.takeIf { it >= 0.0 },
                    data.assignmentScore?.takeIf { it >= 0.0 },
                ).firstOrNull()
                val fullMark = data.fullMark?.takeIf { it > 0.0 }
                val comment = detail.submitView?.comment?.trim().orEmpty().ifBlank { data.teacherComment.trim() }
                val readOnlyReason = CloudAssignmentRules.unavailableReason(
                    status = detail.status,
                    assignmentStatus = detail.assignmentStatus,
                    isOvertimeCommit = data.isOvertimeCommit,
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding(),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    item(key = "header") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = White,
                            border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = detail.courseName.ifBlank { "课程作业" },
                                        color = CobaltInk,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    CloudPill(text = detail.statusLabel, bg = statusBg, fg = statusFg)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = data.title.ifBlank { "未命名作业" },
                                    color = Ink,
                                    fontSize = 20.sp,
                                    lineHeight = 26.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (detail.canSubmit) SunSoft else Paper)
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (detail.canSubmit) "截止时间" else "截止时间（当前不可提交）",
                                            color = if (detail.canSubmit) SunDeep else InkSoft,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = data.endTime.trim().ifBlank { "未设置截止时间" },
                                            color = if (detail.canSubmit) SunDeep else Ink,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    if (fullMark != null) {
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "满分",
                                                color = InkSoft,
                                                fontSize = 10.sp,
                                            )
                                            Text(
                                                text = formatScoreNumber(fullMark),
                                                color = Ink,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                        }
                                    }
                                }
                                val meta = listOf(
                                    if (data.beginTime.isNotBlank()) "开始 ${data.beginTime.trim()}" else "",
                                    if (data.chapterName.isNotBlank()) data.chapterName else "",
                                    if (data.className.isNotBlank()) data.className else "",
                                ).filter { it.isNotBlank() }.joinToString(" · ")
                                if (meta.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = meta,
                                        color = InkMuted,
                                        fontSize = 10.5.sp,
                                        lineHeight = 15.sp,
                                    )
                                }
                            }
                        }
                    }

                    if (score != null || comment.isNotBlank()) {
                        item(key = "grade") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = MintSoft,
                                border = BorderStroke(1.dp, Mint.copy(alpha = 0.25f)),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "成绩与评语",
                                            color = Color(0xFF0B7455),
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (score != null) {
                                            Text(
                                                text = formatScoreNumber(score) +
                                                    (fullMark?.let { " / ${formatScoreNumber(it)}" } ?: ""),
                                                color = Color(0xFF0B7455),
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                        }
                                    }
                                    if (comment.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = comment,
                                            color = Ink,
                                            fontSize = 12.5.sp,
                                            lineHeight = 19.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "description") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = White,
                            border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
                        ) {
                            Column(modifier = Modifier.padding(15.dp)) {
                                Text(
                                    text = "作业要求",
                                    color = Ink,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    text = data.contentText.trim().ifBlank { "教师未填写文字说明。" },
                                    color = InkSoft,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                )
                                if (detail.teacherAttachments.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = "教师附件",
                                        color = Ink,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    detail.teacherAttachments.forEach { attachment ->
                                        CloudAttachmentRow(
                                            attachment = attachment,
                                            actionLabel = "查看",
                                            onClick = { onOpenPreview(attachment) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "submission") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = White,
                            border = BorderStroke(1.dp, Line.copy(alpha = 0.8f)),
                        ) {
                            Column(modifier = Modifier.padding(15.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (detail.canSubmit) "提交作业" else "我的提交",
                                        color = Ink,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (detail.myAttachments.isNotEmpty()) {
                                        Text(
                                            text = "${detail.myAttachments.size} 个附件",
                                            color = InkMuted,
                                            fontSize = 10.5.sp,
                                        )
                                    }
                                }

                                if (detail.canSubmit) {
                                    Spacer(Modifier.height(9.dp))
                                    OutlinedTextField(
                                        value = content,
                                        onValueChange = { if (!detail.submitting) content = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = !detail.submitting,
                                        minLines = 5,
                                        maxLines = 12,
                                        placeholder = {
                                            Text(
                                                text = "输入作业内容（文字）…",
                                                color = InkMuted,
                                                fontSize = 13.sp,
                                            )
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = cloudFieldColors(),
                                    )
                                    if (detail.myAttachments.isNotEmpty()) {
                                        Spacer(Modifier.height(9.dp))
                                        Text(
                                            text = "已提交过的附件（会随本次提交一并保留）",
                                            color = InkSoft,
                                            fontSize = 10.5.sp,
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        detail.myAttachments.forEach { attachment ->
                                            CloudAttachmentRow(
                                                attachment = attachment,
                                                actionLabel = "查看",
                                                onClick = { onOpenPreview(attachment) },
                                            )
                                        }
                                    }
                                    if (pickedFiles.isNotEmpty()) {
                                        Spacer(Modifier.height(7.dp))
                                        Text(
                                            text = "本次添加的附件",
                                            color = InkSoft,
                                            fontSize = 10.5.sp,
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        pickedFiles.forEachIndexed { index, file ->
                                            PickedFileRow(
                                                file = file,
                                                enabled = !detail.submitting,
                                                onRemove = {
                                                    pickedFiles = pickedFiles.filterIndexed { i, _ -> i != index }
                                                    pickedError = null
                                                },
                                            )
                                        }
                                    }
                                    if (pickedError != null) {
                                        Spacer(Modifier.height(5.dp))
                                        Text(
                                            text = pickedError.orEmpty(),
                                            color = ErrorRed,
                                            fontSize = 11.5.sp,
                                            lineHeight = 16.sp,
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            onClick = {
                                                if (!detail.submitting) {
                                                    pickedError = null
                                                    picker.launch(arrayOf("*/*"))
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            color = Paper,
                                            border = BorderStroke(1.dp, Line),
                                        ) {
                                            Text(
                                                text = "＋ 添加附件",
                                                color = if (detail.submitting) InkMuted else Cobalt,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            )
                                        }
                                        Spacer(Modifier.weight(1f))
                                        Text(
                                            text = "最多 ${MAX_ATTACHMENTS} 个，单个 ≤ 30MB",
                                            color = InkMuted,
                                            fontSize = 9.5.sp,
                                        )
                                    }
                                    val canSubmitNow = !detail.submitting &&
                                        (content.trim().isNotEmpty() || pickedFiles.isNotEmpty() || detail.myAttachments.isNotEmpty())
                                    Spacer(Modifier.height(11.dp))
                                    if (detail.submitError != null) {
                                        CloudInlineBanner(
                                            text = detail.submitError,
                                            container = CoralSoft,
                                            content = CoralDeep,
                                            modifier = Modifier.padding(bottom = 8.dp),
                                        )
                                    }
                                    Surface(
                                        onClick = {
                                            if (canSubmitNow && !detail.submitting) {
                                                focusManager.clearFocus()
                                                pickedError = null
                                                onSubmit(content, pickedFiles)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (canSubmitNow) Cobalt else InkMuted.copy(alpha = 0.45f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(vertical = 12.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (detail.submitting) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(15.dp),
                                                    color = White,
                                                    strokeWidth = 2.dp,
                                                )
                                                Spacer(Modifier.width(8.dp))
                                            }
                                            Text(
                                                text = if (detail.submitting) "正在上传并提交…" else "提交作业",
                                                color = White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(7.dp))
                                    Text(
                                        text = "提交即向教学云正式提交，将改变作业状态；提交后可在本页查看结果。",
                                        color = InkMuted,
                                        fontSize = 10.5.sp,
                                        lineHeight = 15.sp,
                                    )
                                } else {
                                    Spacer(Modifier.height(6.dp))
                                    CloudInlineBanner(
                                        text = readOnlyReason,
                                        container = Paper,
                                        content = InkSoft,
                                    )
                                    val submittedText = detail.submitView?.content.orEmpty().trim()
                                    if (submittedText.isNotBlank()) {
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = "提交内容",
                                            color = InkSoft,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = submittedText,
                                            color = Ink,
                                            fontSize = 13.sp,
                                            lineHeight = 20.sp,
                                        )
                                    } else if (detail.assignmentStatus == 0 || detail.assignmentStatus == 1) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = "未填写文字内容。",
                                            color = InkMuted,
                                            fontSize = 12.sp,
                                        )
                                    }
                                    if (detail.myAttachments.isNotEmpty()) {
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = "提交附件",
                                            color = InkSoft,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        detail.myAttachments.forEach { attachment ->
                                            CloudAttachmentRow(
                                                attachment = attachment,
                                                actionLabel = "查看",
                                                onClick = { onOpenPreview(attachment) },
                                            )
                                        }
                                    }
                                    if (detail.assignmentStatus == 99 && detail.myAttachments.isEmpty() && submittedText.isBlank()) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = "尚未提交作业。",
                                            color = InkMuted,
                                            fontSize = 12.sp,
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
}

@Composable
private fun CloudAttachmentRow(
    attachment: CloudAttachment,
    actionLabel: String,
    onClick: () -> Unit,
) {
    val ext = attachment.ext.uppercase().ifBlank { "FILE" }
    val (bg, fg) = cloudFileColors(ext)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = ext.take(4),
                color = fg,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(9.dp))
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
                Text(
                    text = attachment.sizeText,
                    color = InkMuted,
                    fontSize = 10.sp,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        CloudPill(text = actionLabel, bg = CobaltSoft, fg = CobaltInk)
    }
}

@Composable
private fun PickedFileRow(
    file: CloudUploadFile,
    enabled: Boolean,
    onRemove: () -> Unit,
) {
    val ext = file.name.substringAfterLast('.', "").uppercase().ifBlank { "FILE" }
    val (bg, fg) = cloudFileColors(ext)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = ext.take(4),
                color = fg,
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = file.name,
                color = Ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatFileSize(file.bytes.size.toLong()),
                color = InkMuted,
                fontSize = 10.sp,
            )
        }
        IconButton(
            onClick = onRemove,
            enabled = enabled,
            modifier = Modifier.size(32.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "移除附件",
                tint = if (enabled) InkSoft else InkMuted,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

private fun readLimitedBytes(context: Context, uri: Uri, limit: Long): ByteArray {
    val stream = context.contentResolver.openInputStream(uri)
        ?: throw IllegalStateException("无法打开文件")
    stream.use { input ->
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) throw IllegalStateException("too_large")
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }
}

private fun formatScoreNumber(value: Double): String {
    return if (value == value.toLong().toDouble()) value.toLong().toString() else String.format(java.util.Locale.US, "%.1f", value)
}