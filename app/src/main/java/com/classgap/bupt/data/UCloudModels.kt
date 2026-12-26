package com.classgap.bupt.data

data class CloudUser(
    val id: String,
    val name: String,
    val account: String,
    val deptName: String,
    val major: String,
    val roleName: String,
)

data class CloudCourse(
    val id: String,
    val name: String,
    val termName: String,
    val courseCode: String,
    val courseType: String,
    val kcsx: String,
    val departmentName: String,
    val teacherNames: List<String>,
    val studentNo: Int,
    val picUrl: String,
) {
    val teacherText: String get() = teacherNames.filter { it.isNotBlank() }.joinToString("、").ifBlank { "教师未公布" }
}

data class CloudAssignment(
    val id: String,
    val siteId: String,
    val courseName: String,
    val courseTeacher: String,
    val title: String,
    val chapterName: String,
    val type: Int,
    val beginTime: String,
    val endTime: String,
    val submitTime: String,
    val status: Int,
    val assignmentStatus: Int,
    val isOverTime: Int,
    val isOpenEvaluation: Int,
) {
    val isPending: Boolean get() = assignmentStatus == 99 || assignmentStatus == 2
    val isSubmitted: Boolean get() = assignmentStatus == 0 || assignmentStatus == 1
    val isGraded: Boolean get() = assignmentStatus == 1
    val isRejected: Boolean get() = assignmentStatus == 2
    val isInProgress: Boolean get() = status == 2
    val isOverdue: Boolean get() = status == 3

    val statusLabel: String
        get() = when {
            assignmentStatus == 1 -> "已批改"
            assignmentStatus == 0 -> "已提交"
            assignmentStatus == 2 -> "已驳回"
            status == 1 -> "未开始"
            status == 3 -> "已截止 · 未交"
            else -> "待提交"
        }

    val deadlineLabel: String get() = endTime.trim().ifBlank { "未设置截止时间" }

    /** 未完成且已开始（或已截止未交），用于提醒与待办统计。 */
    val countsAsTodo: Boolean get() = isPending && status != 1
}

data class CloudAttachment(
    val resourceId: String,
    val name: String,
    val ext: String,
    val sizeText: String,
    val directUrl: String = "",
)

data class CloudCoursewareFolder(
    val id: String,
    val title: String,
    val path: String,
    val attachments: List<CloudAttachment>,
)

data class CloudCourseDetail(
    val siteId: String,
    val folders: List<CloudCoursewareFolder>,
    val totalFiles: Int,
)

data class CloudAssignmentDetailData(
    val id: String,
    val title: String,
    val contentHtml: String,
    val contentText: String,
    val teacherComment: String,
    val className: String,
    val chapterName: String,
    val assignmentType: Int,
    val beginTime: String,
    val endTime: String,
    val isOvertimeCommit: Int,
    val assignmentStatus: Int,
    val status: Int,
    val fullMark: Double?,
    val assignmentScore: Double?,
    val teacherAttachmentIds: List<String>,
)

data class CloudSubmitView(
    val assignmentId: String,
    val content: String,
    val attachmentIds: List<String>,
    val comment: String,
    val score: Double?,
    val assignmentScore: Double?,
    val evaluation: String,
    val status: Int,
    val assignmentStatus: Int,
    val isOvertimeCommit: Int,
) {
    val isSubmitted: Boolean get() = assignmentStatus == 0 || assignmentStatus == 1
    val isGraded: Boolean get() = assignmentStatus == 1
    val isRejected: Boolean get() = assignmentStatus == 2
}

data class CloudPreviewInfo(
    val previewUrl: String,
    val onlinePreview: String,
) {
    /** 在 WebView / 浏览器里预览课件的最终地址。 */
    fun viewerUrl(ext: String): String {
        val lower = ext.lowercase()
        return if (lower in OFFICE_EXTS && onlinePreview.isNotBlank()) {
            onlinePreview + java.net.URLEncoder.encode(previewUrl, "UTF-8")
        } else {
            previewUrl
        }
    }

    companion object {
        private val OFFICE_EXTS = setOf("ppt", "pptx", "doc", "docx", "xls", "xlsx", "pdf")
    }
}

object CloudAssignmentRules {
    /**
     * 与教学云网页端 showPage 一致的可提交判断：
     *  - status=1 未开始：不可提交；
     *  - status=2 进行中：未提交(99) / 被驳回(2) 可提交；已提交(0)、已批改(1) 只读；
     *  - status=3 已截止：未提交(99) / 被驳回(2) 且允许逾期补交(isOvertimeCommit=0) 仍可提交；
     *    已批改/已提交只读；不允许逾期补交则只读。
     */
    fun canSubmit(status: Int, assignmentStatus: Int, isOvertimeCommit: Int): Boolean = when (status) {
        2 -> assignmentStatus == 99 || assignmentStatus == 2
        3 -> (assignmentStatus == 99 || assignmentStatus == 2) && isOvertimeCommit == 0
        else -> false
    }

    fun unavailableReason(status: Int, assignmentStatus: Int, isOvertimeCommit: Int): String = when {
        assignmentStatus == 1 -> "作业已批改，仅可查看"
        status == 1 -> "作业尚未开始，暂不可提交"
        status == 3 && assignmentStatus == 0 -> "作业已提交，仅可查看"
        status == 3 && assignmentStatus == 2 && isOvertimeCommit != 0 -> "作业已截止且不允许逾期补交"
        status == 3 && assignmentStatus == 99 && isOvertimeCommit != 0 -> "作业已截止，不可提交"
        status == 3 -> "作业已截止，仅可查看"
        assignmentStatus == 0 -> "作业已提交，等待教师批改"
        else -> "当前状态不可提交"
    }
}

internal object CloudHtml {
    private val BR = Regex("(?is)<br\\s*/?>")
    private val BLOCK_END = Regex("(?is)</(p|div|li|tr|h[1-6])>")
    private val LI = Regex("(?is)<li[^>]*>")
    private val TAG = Regex("(?is)<[^>]+>")
    private val SPACES = Regex("[ \\t\\u00A0]+")
    private val NEWLINES = Regex("\\n{3,}")

    fun toPlainText(html: String): String {
        var text = html
            .replace(BR, "\n")
            .replace(LI, "\n• ")
            .replace(BLOCK_END, "\n")
        text = text.replace(TAG, "")
        text = RoomTimetableParser.decodeHtml(text)
        text = text.lines().joinToString("\n") { it.trim() }
        return text.replace(NEWLINES, "\n\n").trim()
    }
}