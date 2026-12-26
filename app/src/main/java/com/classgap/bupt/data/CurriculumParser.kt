package com.classgap.bupt.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.abs

/**
 * 解析移动教务 `/student/curriculum` 返回的课表。
 *
 * 注意：响应里的 `topInfo[0].week` 永远是服务端「当前周」，
 * 所以课程所属周次必须用请求参数归一化，当前周单独保存在 [Curriculum.currentWeek]。
 */
object CurriculumParser {

    fun parse(root: JSONObject, requestedWeek: String): Curriculum {
        val data = root.optJSONArray("data")
            ?: throw ApiException("教务系统未返回课表数据")
        val day = data.optJSONObject(0)
            ?: throw ApiException("教务系统未返回课表数据")

        val top = day.optJSONArray("topInfo")?.optJSONObject(0)
        val serverWeek = top?.optString("week")?.toIntOrNull()
            ?: day.optString("week").toIntOrNull()
            ?: 0
        val maxWeek = (top?.optString("maxWeek")?.toIntOrNull() ?: 22).coerceIn(1, 30)
        val requested = requestedWeek.trim().toIntOrNull()
        val week = if (requestedWeek.isBlank()) serverWeek else (requested ?: serverWeek)
        val semesterId = top?.optString("semesterId")?.trim().orEmpty()
        val today = top?.optString("today")?.trim().orEmpty()

        return Curriculum(
            week = week,
            currentWeek = serverWeek,
            maxWeek = maxWeek,
            semesterId = semesterId,
            days = parseDays(day.optJSONArray("date")),
            courses = parseCourses(day),
            today = today,
        )
    }

    private fun parseDays(array: JSONArray?): List<DayInfo> {
        val result = mutableListOf<DayInfo>()
        if (array != null) {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val raw = obj.optString("xqmc").trim()
                val fallback = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[i.coerceIn(0, 6)]
                val label = when {
                    raw.startsWith("周") -> raw
                    raw == "天" -> "周日"
                    raw.length == 1 && "一二三四五六日".contains(raw) -> "周$raw"
                    else -> fallback
                }
                result += DayInfo(
                    label = label,
                    date = obj.optString("mxrq").trim(),
                    weekNo = obj.optString("zc").toIntOrNull() ?: 0,
                )
            }
        }
        if (result.isEmpty()) {
            return listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
                .map { DayInfo(it, "", 0) }
        }
        return result
    }

    private fun parseCourses(day: JSONObject): List<Course> {
        val byKey = LinkedHashMap<String, Course>()

        val flat = day.optJSONArray("courses")
        if (flat != null) {
            for (i in 0 until flat.length()) {
                val obj = flat.optJSONObject(i) ?: continue
                parseCourse(obj, null)?.let { addCourse(byKey, it) }
            }
        }

        if (byKey.isEmpty()) {
            val daysArray = day.optJSONArray("item")
            if (daysArray != null) {
                for (d in 0 until daysArray.length()) {
                    val dayNode = daysArray.opt(d)
                    collectCourses(dayNode).forEach { obj ->
                        parseCourse(obj, d + 1)?.let { addCourse(byKey, it) }
                    }
                }
            }
        }

        return byKey.values.sortedWith(
            compareBy<Course> { it.dayOfWeek }.thenBy { it.firstPeriod }.thenBy { it.name },
        )
    }

    private fun addCourse(map: MutableMap<String, Course>, course: Course) {
        val key = "${course.name}|${course.dayOfWeek}|${course.periods.joinToString(",")}|${course.roomName}|${course.teacher}"
        if (!map.containsKey(key)) map[key] = course
    }

    private fun collectCourses(node: Any?, out: MutableList<JSONObject> = mutableListOf()): List<JSONObject> {
        when (node) {
            is JSONArray -> for (i in 0 until node.length()) collectCourses(node.opt(i), out)
            is JSONObject -> {
                if (node.has("courseName")) {
                    out += node
                } else {
                    for (key in node.keys()) collectCourses(node.opt(key), out)
                }
            }
        }
        return out
    }

    private fun parseCourse(obj: JSONObject, fallbackDay: Int?): Course? {
        val name = obj.optString("courseName").trim()
        if (name.isEmpty()) return null
        val periods = parsePeriods(obj)
        if (periods.isEmpty()) return null

        val maxPeriod = SlotTimes.all.size
        val day = (obj.optString("weekDay").toIntOrNull() ?: fallbackDay ?: 1).coerceIn(1, 7)
        val roomName = obj.optString("classroomName").trim().ifEmpty {
            val building = obj.optString("buildingName").trim()
            val roomNo = obj.optString("classroomNub").trim()
            when {
                building.isNotEmpty() && roomNo.isNotEmpty() -> "$building-$roomNo"
                building.isNotEmpty() -> building
                roomNo.isNotEmpty() -> roomNo
                else -> "教室待定"
            }
        }
        val buildingName = obj.optString("buildingName").trim()
        val roomKey = RoomNames.courseRoomKey(roomName, buildingName)
        val classWeek = obj.optString("classWeek").trim()
        val weeksText = when {
            classWeek.isEmpty() -> ""
            classWeek.endsWith("周") -> classWeek
            else -> "${classWeek}周"
        }
        val startTime = obj.optString("startTime").trim()
        val endTime = obj.optString("endTIme").trim().ifEmpty { obj.optString("endTime").trim() }
        val className = obj.optString("ktmc").trim()
        val khfs = obj.optString("khfs").trim()
        val note = listOf(
            if (khfs.isNotEmpty()) "考核方式：$khfs" else "",
            obj.optString("coursesNote").trim(),
        ).filter { it.isNotEmpty() }.joinToString(" · ")

        val rawId = obj.optString("jx0404id").trim()
        val id = if (rawId.isNotEmpty()) "$rawId-$day-${periods.joinToString("-")}"
        else "$name-$day-${periods.joinToString("-")}-$roomName"

        return Course(
            id = id,
            name = name,
            teacher = obj.optString("teacherName").trim(),
            roomName = roomName,
            roomKey = roomKey,
            dayOfWeek = day,
            periods = periods.filter { it in 1..maxPeriod },
            startTime = startTime,
            endTime = endTime,
            weeksText = weeksText,
            className = className,
            colorIndex = abs(name.hashCode()) % 6,
            noteText = note,
        )
    }

    /**
     * weekNoteDetail 形如 "103,104"（第 1 天第 3、4 节），
     * 兼容仅含节次的 "03,04"；缺失时回退解析 classTime（如 "1060708" -> 6、7、8 节）。
     */
    fun parsePeriods(course: JSONObject): List<Int> {
        val maxPeriod = SlotTimes.all.size
        val detail = course.optString("weekNoteDetail").trim()
        if (detail.isNotEmpty()) {
            val tokens = detail.split(",", "，", ";", "；", " ").map { it.trim() }.filter { it.isNotEmpty() }
            val periods = tokens.mapNotNull { parsePeriodToken(it, maxPeriod) }
                .filter { it in 1..maxPeriod }.distinct().sorted()
            if (periods.isNotEmpty()) return periods
        }

        val classTime = course.optString("classTime").trim()
        val digits = classTime.filter { it.isDigit() }
        if (digits.length >= 3) {
            val rest = digits.drop(1)
            val periods = mutableListOf<Int>()
            var i = 0
            while (i + 1 < rest.length) {
                rest.substring(i, i + 2).toIntOrNull()?.let { if (it in 1..maxPeriod) periods += it }
                i += 2
            }
            val distinct = periods.distinct().sorted()
            if (distinct.isNotEmpty()) return distinct
        }
        return emptyList()
    }

    private fun parsePeriodToken(token: String, maxPeriod: Int): Int? {
        val t = token.trim()
        return when {
            t.length == 2 -> t.toIntOrNull()?.takeIf { it in 1..maxPeriod }
            t.length >= 3 -> t.substring(1).toIntOrNull()?.takeIf { it in 1..maxPeriod }
            else -> null
        }
    }
}

/** 在指定周的课表里查找某天、某节、某间教室的本人课程；找不到返回 null。 */
fun courseMatching(
    curriculum: Curriculum?,
    roomKey: String,
    dateIso: String,
    period: Int,
): Course? {
    if (curriculum == null || roomKey.isBlank()) return null
    if (curriculum.days.any { it.date.isNotBlank() } && !curriculum.coversDate(dateIso)) return null
    val weekday = runCatching { LocalDate.parse(dateIso).dayOfWeek.value }.getOrNull() ?: return null
    return curriculum.courses.firstOrNull { course ->
        course.dayOfWeek == weekday && course.roomKey == roomKey && period in course.periods
    }
}