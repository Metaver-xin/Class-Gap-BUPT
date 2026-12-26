package com.classgap.bupt.data

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class Campus(
    val id: String,
    val displayName: String,
    val shortName: String,
    val area: String,
    val buildingOrder: List<String>,
) {
    WEST(
        id = "01",
        displayName = "西土城校区",
        shortName = "西土城",
        area = "海淀区 · 校本部",
        buildingOrder = listOf("教1", "教2", "教3", "教4", "主楼"),
    ),
    SHAHE(
        id = "04",
        displayName = "沙河校区",
        shortName = "沙河",
        area = "昌平区 · 沙河高教园",
        buildingOrder = listOf(
            "综合教学楼N",
            "综合教学楼S",
            "教学实验综合楼N",
            "教学实验综合楼S",
            "智慧教学楼",
        ),
    );

    companion object {
        fun fromId(id: String?): Campus = entries.firstOrNull { it.id == id } ?: WEST
    }
}

data class TimeSlot(
    val index: Int,
    val start: String,
    val end: String,
    val startMinutes: Int,
    val endMinutes: Int,
) {
    val number: Int get() = index + 1
    val label: String get() = "第${number}节"
    val range: String get() = "$start–$end"
}

object SlotTimes {
    val all: List<TimeSlot> = listOf(
        TimeSlot(0, "08:00", "08:45", 8 * 60, 8 * 60 + 45),
        TimeSlot(1, "08:50", "09:35", 8 * 60 + 50, 9 * 60 + 35),
        TimeSlot(2, "09:50", "10:35", 9 * 60 + 50, 10 * 60 + 35),
        TimeSlot(3, "10:40", "11:25", 10 * 60 + 40, 11 * 60 + 25),
        TimeSlot(4, "11:30", "12:15", 11 * 60 + 30, 12 * 60 + 15),
        TimeSlot(5, "13:00", "13:45", 13 * 60, 13 * 60 + 45),
        TimeSlot(6, "13:50", "14:35", 13 * 60 + 50, 14 * 60 + 35),
        TimeSlot(7, "14:45", "15:30", 14 * 60 + 45, 15 * 60 + 30),
        TimeSlot(8, "15:40", "16:25", 15 * 60 + 40, 16 * 60 + 25),
        TimeSlot(9, "16:35", "17:20", 16 * 60 + 35, 17 * 60 + 20),
        TimeSlot(10, "17:25", "18:10", 17 * 60 + 25, 18 * 60 + 10),
        TimeSlot(11, "18:30", "19:15", 18 * 60 + 30, 19 * 60 + 15),
        TimeSlot(12, "19:20", "20:05", 19 * 60 + 20, 20 * 60 + 5),
        TimeSlot(13, "20:10", "20:55", 20 * 60 + 10, 20 * 60 + 55),
    )

    val allIndices: Set<Int> = all.indices.toSet()

    fun slot(index: Int): TimeSlot? = all.getOrNull(index)

    fun currentIndex(minuteOfDay: Int): Int? =
        all.firstOrNull { minuteOfDay >= it.startMinutes && minuteOfDay < it.endMinutes }?.index

    fun nextIndex(minuteOfDay: Int): Int? =
        all.firstOrNull { it.startMinutes > minuteOfDay }?.index

    /**
     * 默认节次：正在上课则看当前节；课间则看下一节；当天课程全部结束后返回空集，
     * 表示展示今日任意时段有空的所有教室。
     */
    fun defaultSelection(minuteOfDay: Int): Set<Int> {
        val current = currentIndex(minuteOfDay)
        if (current != null) return setOf(current)
        val next = nextIndex(minuteOfDay)
        return if (next != null) setOf(next) else emptySet()
    }
}

data class Room(
    val id: String,
    val building: String,
    val roomNo: String,
    val capacity: Int?,
    val availableSlots: Set<Int>,
) {
    val displayName: String get() = "$building · $roomNo"
}

data class CampusDayData(
    val campusId: String,
    val date: String,
    val fetchedAt: Long,
    val rooms: List<Room>,
)

object BeijingTime {
    val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val clockFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun dateString(millis: Long = System.currentTimeMillis()): String =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toString()

    fun minutesOfDay(millis: Long = System.currentTimeMillis()): Int {
        val time = Instant.ofEpochMilli(millis).atZone(zone).toLocalTime()
        return time.hour * 60 + time.minute
    }

    fun dateHeadline(millis: Long = System.currentTimeMillis()): String {
        val dateTime = Instant.ofEpochMilli(millis).atZone(zone)
        val weekdays = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        val weekday = weekdays[dateTime.dayOfWeek.value - 1]
        return "${dateTime.monthValue}月${dateTime.dayOfMonth}日 $weekday · ${greeting(dateTime.hour)}"
    }

    fun greeting(hour: Int): String = when (hour) {
        in 5..8 -> "早上好"
        in 9..11 -> "上午好"
        in 12..13 -> "中午好"
        in 14..17 -> "下午好"
        in 18..22 -> "晚上好"
        else -> "夜深了"
    }

    fun clock(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(zone).format(clockFormatter)

    fun updatedLabel(fetchedAt: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diff = (nowMillis - fetchedAt).coerceAtLeast(0L)
        return when {
            diff < 60_000L -> "刚刚更新"
            diff < 3_600_000L -> "${diff / 60_000L} 分钟前更新"
            dateString(fetchedAt) == dateString(nowMillis) -> "${clock(fetchedAt)} 更新"
            else -> "${dateString(fetchedAt).substring(5)} ${clock(fetchedAt)} 更新"
        }
    }
}