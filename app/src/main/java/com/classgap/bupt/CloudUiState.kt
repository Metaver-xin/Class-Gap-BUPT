package com.classgap.bupt

import com.classgap.bupt.data.BuildingRoomTimetable
import com.classgap.bupt.data.CloudAssignment
import com.classgap.bupt.data.CloudAssignmentDetailData
import com.classgap.bupt.data.CloudAttachment
import com.classgap.bupt.data.CloudCourse
import com.classgap.bupt.data.CloudCourseDetail
import com.classgap.bupt.data.CloudSubmitView
import com.classgap.bupt.data.CloudUser
import com.classgap.bupt.data.JwglGrades
import com.classgap.bupt.data.RoomTimetableCatalog

enum class CloudTab { COURSES, ASSIGNMENTS, TIMETABLE, GRADES }

enum class AssignmentFilter { ALL, PENDING, SUBMITTED }

data class CloudUploadFile(
    val name: String,
    val mimeType: String,
    val bytes: ByteArray,
)

data class CloudAssignmentDetailUi(
    val assignmentId: String,
    val courseId: String,
    val courseName: String,
    val courseTeacher: String,
    val detail: CloudAssignmentDetailData? = null,
    val submitView: CloudSubmitView? = null,
    val teacherAttachments: List<CloudAttachment> = emptyList(),
    val myAttachments: List<CloudAttachment> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    val canSubmit: Boolean = false,
    val submitting: Boolean = false,
    val submitError: String? = null,
) {
    val status: Int get() = detail?.status ?: submitView?.status ?: 0
    val assignmentStatus: Int get() = submitView?.assignmentStatus ?: detail?.assignmentStatus ?: 99
    val statusLabel: String
        get() = when {
            assignmentStatus == 1 -> "已批改"
            assignmentStatus == 0 -> "已提交"
            assignmentStatus == 2 -> "已驳回"
            status == 3 -> "已截止 · 未交"
            status == 1 -> "未开始"
            else -> "待提交"
        }
}

data class CloudPreviewUi(
    val resourceId: String,
    val title: String,
    val ext: String,
    val viewerUrl: String,
    val downloadUrl: String,
    val directUrl: String,
)

data class CloudUiState(
    val sessionPresent: Boolean = false,
    val user: CloudUser? = null,
    val courses: List<CloudCourse> = emptyList(),
    val assignments: List<CloudAssignment> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val error: String? = null,
    val partialWarning: String? = null,
    val loadedAt: Long? = null,
    val tab: CloudTab = CloudTab.COURSES,
    val selectedCourseId: String? = null,
    val courseTree: CloudCourseDetail? = null,
    val courseTreeLoading: Boolean = false,
    val courseTreeError: String? = null,
    val selectedAssignmentId: String? = null,
    val assignmentDetail: CloudAssignmentDetailUi? = null,
    val preview: CloudPreviewUi? = null,
    val previewLoadingId: String? = null,
    val gradesLoading: Boolean = false,
    val grades: JwglGrades? = null,
    val gradesError: String? = null,
    val gradesTerm: String? = null,
    val reminderEnabled: Boolean = true,
    val autoLoginEnabled: Boolean = true,
    val savedCloudAccount: String? = null,
    val autoLoginRunning: Boolean = false,
    val loginVisible: Boolean = false,
) {
    val isLoggedIn: Boolean get() = sessionPresent && user != null

    /** 未完成且已开始/已截止未交的作业，最近截止排在最前。 */
    val pendingTodos: List<CloudAssignment>
        get() = assignments.filter { it.countsAsTodo }.sortedWith(todoOrder)

    val pendingCount: Int get() = pendingTodos.size

    fun course(courseId: String?): CloudCourse? = courses.firstOrNull { it.id == courseId }

    fun assignmentsOf(siteId: String): List<CloudAssignment> =
        assignments.filter { it.siteId == siteId }.sortedWith(courseAssignmentOrder)

    fun upcomingCount(siteId: String): Int =
        assignments.count { it.siteId == siteId && it.countsAsTodo }
}

data class RoomTimetableUiState(
    val tables: Map<String, BuildingRoomTimetable> = emptyMap(),
    val loadingKeys: Set<String> = emptySet(),
    val errors: Map<String, String> = emptyMap(),
    val fetchedAt: Map<String, Long> = emptyMap(),
) {
    fun tableFor(campusId: String, building: String): BuildingRoomTimetable? {
        val target = RoomTimetableCatalog.resolve(campusId, building) ?: return null
        return tables[target.cacheKey]
    }

    fun isLoading(campusId: String, building: String): Boolean {
        val target = RoomTimetableCatalog.resolve(campusId, building) ?: return false
        return target.cacheKey in loadingKeys
    }

    fun errorFor(campusId: String, building: String): String? {
        val target = RoomTimetableCatalog.resolve(campusId, building) ?: return null
        return errors[target.cacheKey]
    }

    fun fetchedAtFor(campusId: String, building: String): Long? {
        val target = RoomTimetableCatalog.resolve(campusId, building) ?: return null
        return fetchedAt[target.cacheKey]
    }
}

private val DATE_TEXT = Regex("(\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2})")

internal fun deadlineSortKey(raw: String): String =
    DATE_TEXT.find(raw)?.groupValues?.getOrNull(1) ?: raw.trim()

internal val todoOrder: Comparator<CloudAssignment> = Comparator { a, b ->
    val aUpcoming = a.status == 2
    val bUpcoming = b.status == 2
    if (aUpcoming != bUpcoming) return@Comparator if (aUpcoming) -1 else 1
    if (aUpcoming) {
        deadlineSortKey(a.endTime).compareTo(deadlineSortKey(b.endTime))
    } else {
        deadlineSortKey(b.endTime).compareTo(deadlineSortKey(a.endTime))
    }
}

internal val courseAssignmentOrder: Comparator<CloudAssignment> = Comparator { a, b ->
    val aPending = a.isPending && a.status == 2
    val bPending = b.isPending && b.status == 2
    if (aPending != bPending) return@Comparator if (aPending) -1 else 1
    if (aPending) {
        deadlineSortKey(a.endTime).compareTo(deadlineSortKey(b.endTime))
    } else {
        deadlineSortKey(b.endTime).compareTo(deadlineSortKey(a.endTime))
    }
}