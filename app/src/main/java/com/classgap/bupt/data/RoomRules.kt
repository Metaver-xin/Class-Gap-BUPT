package com.classgap.bupt.data

/**
 * 与界面无关的筛选、排序和节次文案规则，便于单元测试覆盖。
 */
object RoomRules {

    fun favoriteKey(campusId: String, roomId: String): String = "$campusId|$roomId"

    fun filterRooms(
        rooms: List<Room>,
        campus: Campus,
        selectedSlots: Set<Int>,
        building: String?,
        minCapacity: Int?,
        query: String,
        favoritesOnly: Boolean,
        favoriteKeys: Set<String>,
    ): List<Room> {
        val normalizedQuery = query.trim()
        return rooms
            .filter { room ->
                matches(
                    room = room,
                    selectedSlots = selectedSlots,
                    building = building,
                    minCapacity = minCapacity,
                    query = normalizedQuery,
                    favoritesOnly = favoritesOnly,
                    favoriteKeys = favoriteKeys,
                    campusId = campus.id,
                )
            }
            .sortedWith(
                compareBy<Room> { room ->
                    if (favoriteKey(campus.id, room.id) in favoriteKeys) 0 else 1
                }.thenBy { room ->
                    val index = campus.buildingOrder.indexOf(room.building)
                    if (index >= 0) index else Int.MAX_VALUE
                }.thenBy { it.building }
                    .thenComparator { left, right ->
                        ClassroomParser.compareRoomNumbers(left.roomNo, right.roomNo)
                    },
            )
    }

    fun matches(
        room: Room,
        selectedSlots: Set<Int>,
        building: String?,
        minCapacity: Int?,
        query: String,
        favoritesOnly: Boolean,
        favoriteKeys: Set<String>,
        campusId: String,
    ): Boolean {
        if (selectedSlots.isNotEmpty() && !room.availableSlots.containsAll(selectedSlots)) return false
        if (building != null && room.building != building) return false
        if (minCapacity != null && (room.capacity ?: 0) < minCapacity) return false
        if (favoritesOnly && favoriteKey(campusId, room.id) !in favoriteKeys) return false
        val q = query.trim()
        if (q.isNotEmpty()) {
            val matchesNo = room.roomNo.contains(q, ignoreCase = true)
            val matchesBuilding = room.building.contains(q, ignoreCase = true)
            if (!matchesNo && !matchesBuilding) return false
        }
        return true
    }

    /** 楼栋筛选条上的数量：忽略当前楼栋选择，但保留其余筛选条件。 */
    fun buildingCounts(
        rooms: List<Room>,
        campus: Campus,
        selectedSlots: Set<Int>,
        minCapacity: Int?,
        query: String,
        favoritesOnly: Boolean,
        favoriteKeys: Set<String>,
    ): Map<String, Int> {
        val counts = LinkedHashMap<String, Int>()
        for (building in campus.buildingOrder) counts[building] = 0
        for (room in rooms) {
            if (matches(
                    room = room,
                    selectedSlots = selectedSlots,
                    building = null,
                    minCapacity = minCapacity,
                    query = query,
                    favoritesOnly = favoritesOnly,
                    favoriteKeys = favoriteKeys,
                    campusId = campus.id,
                )
            ) {
                counts[room.building] = (counts[room.building] ?: 0) + 1
            }
        }
        return counts.filterValues { it > 0 }
    }

    /** 当前数据中出现的楼栋，按校区标准顺序排列，未知楼栋排在后面。 */
    fun buildingsInOrder(rooms: List<Room>, campus: Campus): List<String> {
        val present = rooms.map { it.building }.toSet()
        val known = campus.buildingOrder.filter { it in present }
        val unknown = present.filter { it !in campus.buildingOrder }.sorted()
        return known + unknown
    }

    fun countAvailableInSlot(rooms: List<Room>, slotIndex: Int): Int =
        rooms.count { slotIndex in it.availableSlots }

    /** 例如 {0,1,2,4,7,8} -> "1–3、5、8–9"（均为 1-based 节次）。 */
    fun compactSlotNumbers(slots: Set<Int>): String {
        if (slots.isEmpty()) return "无"
        val sorted = slots.filter { it in SlotTimes.all.indices }.sorted()
        if (sorted.isEmpty()) return "无"
        val parts = mutableListOf<String>()
        var start = sorted.first()
        var previous = start
        for (i in 1 until sorted.size) {
            val current = sorted[i]
            if (current == previous + 1) {
                previous = current
            } else {
                parts += rangeLabel(start, previous)
                start = current
                previous = current
            }
        }
        parts += rangeLabel(start, previous)
        return parts.joinToString("、")
    }

    private fun rangeLabel(start: Int, end: Int): String =
        if (start == end) "${start + 1}" else "${start + 1}–${end + 1}"

    fun selectedSlotsLabel(selectedSlots: Set<Int>): String = when {
        selectedSlots.isEmpty() -> "任意时段有空"
        selectedSlots.size == SlotTimes.all.size -> "全天空闲"
        else -> "第${compactSlotNumbers(selectedSlots)}节"
    }
}