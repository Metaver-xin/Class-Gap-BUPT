package com.classgap.bupt.data

import java.time.LocalDate

data class DayInfo(
    val label: String,
    val date: String,
    val weekNo: Int,
)

data class Course(
    val id: String,
    val name: String,
    val teacher: String,
    val roomName: String,
    val roomKey: String?,
    val dayOfWeek: Int,
    val periods: List<Int>,
    val startTime: String,
    val endTime: String,
    val weeksText: String,
    val className: String,
    val colorIndex: Int,
    val noteText: String = "",
) {
    val firstPeriod: Int get() = periods.minOrNull() ?: 1
    val lastPeriod: Int get() = periods.maxOrNull() ?: firstPeriod

    /** 将不连续的节次拆成连续区间，便于在周课表里绘制课块。 */
    fun contiguousRanges(): List<IntRange> {
        val maxPeriod = SlotTimes.all.size
        val sorted = periods.filter { it in 1..maxPeriod }.distinct().sorted()
        if (sorted.isEmpty()) return emptyList()
        val result = mutableListOf<IntRange>()
        var start = sorted.first()
        var prev = sorted.first()
        for (p in sorted.drop(1)) {
            if (p == prev + 1) {
                prev = p
            } else {
                result += start..prev
                start = p
                prev = p
            }
        }
        result += start..prev
        return result
    }
}

data class Curriculum(
    val week: Int,
    val currentWeek: Int,
    val maxWeek: Int,
    val semesterId: String,
    val days: List<DayInfo>,
    val courses: List<Course>,
    val today: String = "",
) {
    val totalPeriods: Int get() = courses.sumOf { it.periods.size }

    fun coursesOn(dayOfWeek: Int): List<Course> =
        courses.filter { it.dayOfWeek == dayOfWeek }.sortedBy { it.firstPeriod }

    fun dateForDay(dayOfWeek: Int): String =
        days.getOrNull(dayOfWeek - 1)?.date.orEmpty()

    fun coversDate(dateIso: String): Boolean = days.any { it.date == dateIso }

    /** 以该周课表为锚点，换算任意日期所在的教学周；用于教室完整课表按周过滤。 */
    fun weekForDate(dateIso: String): Int? {
        val target = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return null
        val anchorIso = days.firstOrNull()?.date?.takeIf { it.isNotBlank() } ?: return null
        val anchor = runCatching { LocalDate.parse(anchorIso) }.getOrNull() ?: return null
        val diffDays = java.time.temporal.ChronoUnit.DAYS.between(anchor, target)
        return week + Math.floorDiv(diffDays, 7L).toInt()
    }
}

/** 教室课程页日期条上的一天。 */
data class WeekdayDate(
    val date: String,
    val dayOfWeek: Int,
    val shortLabel: String,
    val dayOfMonth: Int,
    val isToday: Boolean,
)

object CourseDates {

    private val labels = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    fun todayIso(nowMillis: Long = System.currentTimeMillis()): String =
        BeijingTime.dateString(nowMillis)

    fun weekDatesFor(dateIso: String, nowMillis: Long = System.currentTimeMillis()): List<WeekdayDate> {
        val date = runCatching { LocalDate.parse(dateIso) }.getOrElse { LocalDate.now(BeijingTime.zone) }
        val monday = date.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val today = LocalDate.now(BeijingTime.zone)
        return (0..6).map { offset ->
            val day = monday.plusDays(offset.toLong())
            val iso = day.toString()
            WeekdayDate(
                date = iso,
                dayOfWeek = offset + 1,
                shortLabel = labels[offset].removePrefix("周"),
                dayOfMonth = day.dayOfMonth,
                isToday = day == today,
            )
        }
    }

    fun shiftWeek(dateIso: String, deltaWeeks: Int): String =
        runCatching { LocalDate.parse(dateIso).plusWeeks(deltaWeeks.toLong()).toString() }
            .getOrElse { todayIso() }

    fun weekdayLabel(dayOfWeek: Int): String = labels.getOrElse((dayOfWeek - 1).coerceIn(0, 6)) { "周一" }

    fun shortDate(dateIso: String): String {
        val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return ""
        return "${date.monthValue}/${date.dayOfMonth}"
    }

    fun prettyDate(dateIso: String): String {
        val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return dateIso
        return "${date.monthValue}月${date.dayOfMonth}日"
    }

    fun rangeForDays(days: List<DayInfo>): String {
        val first = days.firstOrNull()?.date?.takeIf { it.isNotBlank() } ?: return ""
        val last = days.lastOrNull()?.date?.takeIf { it.isNotBlank() } ?: return ""
        return "${prettyDate(first)} – ${prettyDate(last)}"
    }

    /** "2026-2027-1" -> "2026-2027 学年 · 第 1 学期"；无法识别时原样返回。 */
    fun semesterLabel(semesterId: String): String {
        val trimmed = semesterId.trim()
        val parts = trimmed.split("-")
        if (parts.size == 3 && parts[2].toIntOrNull() != null) {
            return "${parts[0]}-${parts[1]} 学年 · 第 ${parts[2]} 学期"
        }
        return trimmed
    }
}