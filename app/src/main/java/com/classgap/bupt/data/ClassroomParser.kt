package com.classgap.bupt.data

import org.json.JSONArray
import org.json.JSONObject

class ClassroomParseException(message: String) : Exception(message)

/**
 * 将北邮移动教务响应归一化为统一教室模型。
 * - [parse]：旧 todayClassrooms 单响应（保留用于兼容与历史夹具对照）。
 * - [parseIdleSlots]：快速接口 /student/getIdleClassroom 的 14 个逐节响应。
 * 同一教室在多个节次出现时合并 availableSlots；容量取首次出现的有效值。
 */
object ClassroomParser {

    private data class ParsedClassroom(
        val building: String,
        val room: String,
        val capacity: Int?,
    )

    private class RoomAccumulator(
        val id: String,
        val building: String,
        val roomNo: String,
        var capacity: Int?,
        val availableSlots: MutableSet<Int> = sortedSetOf(),
    )

    private val campusPrefixes = listOf("校本部", "西土城", "沙河")
    private val northBuildings = setOf(
        "N", "N楼", "N座", "北楼", "综合教学楼N", "综合教学楼N楼", "综合教学楼N座",
        "综合楼N", "综合楼N楼", "综合N",
    )
    private val southBuildings = setOf(
        "S", "S楼", "S座", "南楼", "综合教学楼S", "综合教学楼S楼", "综合教学楼S座",
        "综合楼S", "综合楼S楼", "综合S",
    )
    private val experimentNorthBuildings = setOf(
        "教学实验综合楼N", "教学实验综合楼N楼", "教学实验综合楼N座", "教学实验综合楼北",
        "教学实验综合楼北楼", "教学实验综合楼-N", "教学实验综合楼-N楼",
        "教学实验综合楼(综教)N", "教学实验综合楼（综教）N", "教学实验综合楼N(综教)",
        "教学实验综合楼N（综教）", "综教N", "综教N楼", "综教N座", "综教北", "综教北楼",
        "综教-N", "综教-N楼",
    )
    private val experimentSouthBuildings = setOf(
        "教学实验综合楼S", "教学实验综合楼S楼", "教学实验综合楼S座", "教学实验综合楼南",
        "教学实验综合楼南楼", "教学实验综合楼-S", "教学实验综合楼-S楼",
        "教学实验综合楼(综教)S", "教学实验综合楼（综教）S", "教学实验综合楼S(综教)",
        "教学实验综合楼S（综教）", "综教S", "综教S楼", "综教S座", "综教南", "综教南楼",
        "综教-S", "综教-S楼",
    )

    private val sizeRegex = Regex("""[（(]\s*(\d+)\s*[）)]""")
    private val roomRegex = Regex("""\d{3,4}(?:-\d{3,4})?""")
    private val strictRoomRegex = Regex("""^\d{3,4}(?:-\d{3,4})?$""")
    private val numberRegex = Regex("""\d+""")

    private val idleWestBuildings = setOf("教2", "教3", "教4", "主楼")
    private val idleShaheBuildings = setOf("教学实验综合楼N", "教学实验综合楼S", "智慧教学楼")
    private val idleExcludedKeywords = listOf("研究生", "预科", "报告厅", "虚拟", "会议室", "多功能")

    fun parse(
        payload: JSONObject,
        campus: Campus,
        date: String,
        fetchedAt: Long,
    ): CampusDayData {
        val code = payload.opt("code")?.toString().orEmpty()
        if (code != "1") {
            val message = firstString(payload, listOf("Msg", "msg")).ifBlank { "空教室数据返回异常" }
            throw ClassroomParseException(message)
        }
        val items: JSONArray = payload.optJSONArray("data")
            ?: throw ClassroomParseException("空教室数据格式不正确")
        if (items.length() == 0) {
            throw ClassroomParseException("教务系统暂未返回今日空教室数据")
        }

        val roomMap = LinkedHashMap<String, RoomAccumulator>()

        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val nodeName = firstString(item, listOf("NODENAME", "nodeName", "nodename"))
            val slot = nodeNameToSlot(nodeName) ?: continue
            val classroomsText = firstString(item, listOf("CLASSROOMS", "classrooms", "Classrooms"))
            if (classroomsText.isBlank()) continue

            classroomsText.split(',').forEach { raw ->
                val rawRoom = raw.trim()
                if (rawRoom.isEmpty()) return@forEach
                val parsed = parseClassroom(rawRoom) ?: return@forEach
                val normalized = normalizeBuildingName(parsed.building)
                val (building, room) = inferTeachingExperimentSide(normalized, parsed.room)
                val roomNo = extractRoomName(room, building) ?: return@forEach
                val key = "$building-$roomNo"
                val accumulator = roomMap.getOrPut(key) {
                    RoomAccumulator(
                        id = key,
                        building = building,
                        roomNo = roomNo,
                        capacity = parsed.capacity,
                    )
                }
                if (accumulator.capacity == null) accumulator.capacity = parsed.capacity
                accumulator.availableSlots.add(slot)
            }
        }

        val rooms = roomMap.values.map { acc ->
            Room(
                id = acc.id,
                building = acc.building,
                roomNo = acc.roomNo,
                capacity = acc.capacity,
                availableSlots = acc.availableSlots.toSet(),
            )
        }.sortedWith(roomComparator(campus))

        return CampusDayData(
            campusId = campus.id,
            date = date,
            fetchedAt = fetchedAt,
            rooms = rooms,
        )
    }

    /**
     * 解析快速空闲教室接口 /student/getIdleClassroom 的 14 个逐节响应。
     *
     * 该接口按 jslx=05（多媒体教室）返回某节次全校空闲教室；这里只保留主要教学楼中的
     * 普通多媒体教室，剔除虚拟教室、研究生/预科专用教室和报告厅，并合并各节次得到 14 节矩阵。
     * 同一教室在同一节次可能因数据库重复记录出现多次，按 building-roomNo 去重。
     */
    fun parseIdleSlots(
        payloads: Map<Int, JSONObject>,
        campus: Campus,
        date: String,
        fetchedAt: Long,
    ): CampusDayData {
        if (payloads.isEmpty()) {
            throw ClassroomParseException("教务系统暂未返回今日空教室数据")
        }

        val roomMap = LinkedHashMap<String, RoomAccumulator>()

        for (slot in 0 until SlotTimes.all.size) {
            val payload = payloads[slot] ?: continue
            val code = payload.opt("code")?.toString().orEmpty()
            val message = firstString(payload, listOf("Msg", "msg")).trim()
            if (code != "1") {
                if (isNoIdleRoomsMessage(message)) continue
                throw ClassroomParseException(message.ifBlank { "空教室数据返回异常" })
            }
            val buildings = payload.optJSONArray("data")
            if (buildings == null) {
                if (isNoIdleRoomsMessage(message)) continue
                throw ClassroomParseException("空教室数据格式不正确")
            }

            for (buildingIndex in 0 until buildings.length()) {
                val buildingObj = buildings.optJSONObject(buildingIndex) ?: continue
                val buildingName = normalizeIdleBuilding(buildingObj.optString("teachingBuildingName"))
                if (!isIdleCandidateBuilding(buildingName, campus)) continue
                val classrooms = buildingObj.optJSONArray("classroomList") ?: continue

                for (classroomIndex in 0 until classrooms.length()) {
                    val classroom = classrooms.optJSONObject(classroomIndex) ?: continue
                    val rawName = normalizeSeparators(classroom.optString("classroomname").trim())
                    if (rawName.isEmpty()) continue
                    if (idleExcludedKeywords.any { rawName.contains(it) }) continue

                    val resolved = resolveIdleClassroom(buildingName, rawName, campus) ?: continue
                    val (building, roomNo) = resolved
                    val capacity = classroom.optString("seatnumber").trim()
                        .toIntOrNull()
                        ?.takeIf { it > 0 }
                    val key = "$building-$roomNo"
                    val accumulator = roomMap.getOrPut(key) {
                        RoomAccumulator(
                            id = key,
                            building = building,
                            roomNo = roomNo,
                            capacity = capacity,
                        )
                    }
                    if (accumulator.capacity == null) accumulator.capacity = capacity
                    accumulator.availableSlots.add(slot)
                }
            }
        }

        val rooms = roomMap.values.map { acc ->
            Room(
                id = acc.id,
                building = acc.building,
                roomNo = acc.roomNo,
                capacity = acc.capacity,
                availableSlots = acc.availableSlots.toSet(),
            )
        }.sortedWith(roomComparator(campus))

        return CampusDayData(
            campusId = campus.id,
            date = date,
            fetchedAt = fetchedAt,
            rooms = rooms,
        )
    }

    private fun normalizeIdleBuilding(value: String): String {
        var normalized = normalizeSeparators(value.trim())
        for (prefix in listOf("校本部", "沙河校区", "西土城", "沙河")) {
            val full = "$prefix-"
            if (normalized.startsWith(full)) {
                normalized = normalized.removePrefix(full).trim()
                break
            }
        }
        val compact = normalized.replace(" ", "").replace("　", "")
        return when (compact) {
            "1", "教一楼", "教1楼" -> "教1"
            "2", "教二楼", "教2楼" -> "教2"
            "3", "教三楼", "教3楼" -> "教3"
            "4", "教四楼", "教4楼" -> "教4"
            "未来学习大楼" -> "主楼"
            "智慧楼", "智慧教室楼", "智慧教室" -> "智慧教学楼"
            else -> compact.ifEmpty { "未知教学楼" }
        }
    }

    private fun isIdleCandidateBuilding(building: String, campus: Campus): Boolean = when (campus) {
        Campus.WEST -> building in idleWestBuildings
        Campus.SHAHE -> building == "教学实验综合楼" || building == "智慧教学楼"
    }

    private fun resolveIdleClassroom(
        building: String,
        rawName: String,
        campus: Campus,
    ): Pair<String, String>? {
        var name = rawName.replace(" ", "").replace("　", "")
        val prefixes = when (building) {
            "主楼" -> listOf("未来学习大楼-", "主楼-", "主-")
            "教2" -> listOf("教2-", "2-")
            "教3" -> listOf("教3-", "3-")
            "教4" -> listOf("教4-", "4-")
            "智慧教学楼" -> listOf("智慧教学楼-")
            "教学实验综合楼" -> listOf("教学实验综合楼-", "综教-")
            else -> emptyList()
        }
        for (prefix in prefixes) {
            if (name.startsWith(prefix)) {
                name = name.removePrefix(prefix).trim()
                break
            }
        }

        if (building == "教学实验综合楼") {
            if (campus != Campus.SHAHE) return null
            val side = name.firstOrNull() ?: return null
            val rest = name.drop(1).removePrefix("-")
            if (rest.isEmpty() || !rest.first().isDigit()) return null
            if (!strictRoomRegex.matches(rest)) return null
            val finalBuilding = when (side) {
                'N', 'n', '北' -> "教学实验综合楼N"
                'S', 's', '南' -> "教学实验综合楼S"
                else -> return null
            }
            return if (finalBuilding in idleShaheBuildings) finalBuilding to rest else null
        }

        if (!strictRoomRegex.matches(name)) return null
        val finalBuilding = if (campus == Campus.SHAHE) {
            if (building !in idleShaheBuildings) return null
            building
        } else {
            if (building !in idleWestBuildings) return null
            building
        }
        return finalBuilding to name
    }

    private fun isNoIdleRoomsMessage(message: String): Boolean =
        message.contains("未查询到") || message.contains("暂无空闲") || message.contains("没有空闲")

    private fun firstString(obj: JSONObject, keys: List<String>): String {
        for (key in keys) {
            val value = obj.opt(key)
            if (value != null && value != JSONObject.NULL) {
                val text = value.toString()
                if (text.isNotEmpty()) return text
            }
        }
        return ""
    }

    private fun parseClassroom(raw: String): ParsedClassroom? {
        var clean = raw.trim()
        if (clean.isEmpty()) return null

        val sizeMatch = sizeRegex.find(clean)
        val capacity = sizeMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (sizeMatch != null) clean = clean.substring(0, sizeMatch.range.first).trim()

        clean = normalizeSeparators(clean)
        val parts = clean.split('-').map { it.trim() }.filter { it.isNotEmpty() }
        val building: String
        val room: String
        if (parts.size >= 3 && parts.first() in campusPrefixes) {
            val roomStart = clean.indexOf(parts[2]).takeIf { it >= 0 } ?: clean.length
            building = clean.substring(0, roomStart).trimEnd('-').trim()
            room = clean.substring(roomStart).trim()
        } else {
            val separator = clean.indexOf('-')
            if (separator >= 0) {
                building = clean.substring(0, separator).trim()
                room = clean.substring(separator + 1).trim()
            } else {
                building = "未知教学楼"
                room = clean
            }
        }
        return ParsedClassroom(
            building = building.ifEmpty { "未知教学楼" },
            room = room.ifEmpty { clean },
            capacity = capacity,
        )
    }

    private fun normalizeBuildingName(value: String): String {
        var normalized = normalizeSeparators(value.trim())
        for (prefix in campusPrefixes) {
            val full = "$prefix-"
            if (normalized.startsWith(full)) {
                normalized = normalized.removePrefix(full).trim()
                break
            }
        }
        val compact = normalized.replace(" ", "").replace("　", "")
        return when {
            compact in setOf("1", "教一楼", "教1楼") -> "教1"
            compact in setOf("2", "教二楼", "教2楼") -> "教2"
            compact in setOf("3", "教三楼", "教3楼") -> "教3"
            compact in setOf("4", "教四楼", "教4楼") -> "教4"
            compact == "未来学习大楼" -> "主楼"
            compact in northBuildings -> "综合教学楼N"
            compact in southBuildings -> "综合教学楼S"
            compact in experimentNorthBuildings -> "教学实验综合楼N"
            compact in experimentSouthBuildings -> "教学实验综合楼S"
            compact in setOf("智慧楼", "智慧教室楼", "智慧教室") -> "智慧教学楼"
            compact.isEmpty() -> "未知教学楼"
            else -> normalized.trim()
        }
    }

    private fun inferTeachingExperimentSide(building: String, roomName: String): Pair<String, String> {
        if (building != "教学实验综合楼") return building to roomName
        val cleanRoom = normalizeSeparators(roomName.trim()).replace(" ", "").replace("　", "")
        val side = cleanRoom.firstOrNull() ?: return building to roomName
        val rest = cleanRoom.drop(1).trimStart('-')
        if (rest.isEmpty() || !rest.first().isDigit()) return building to roomName
        return when (side) {
            'N', 'n', '北' -> "教学实验综合楼N" to rest
            'S', 's', '南' -> "教学实验综合楼S" to rest
            else -> building to roomName
        }
    }

    private fun extractRoomName(value: String, building: String): String? {
        var clean = normalizeSeparators(value.trim())
        if (building.startsWith("教")) {
            val number = building.removePrefix("教")
            val prefixes = listOf("$number-", "教$number-")
            for (prefix in prefixes) {
                if (clean.startsWith(prefix)) {
                    clean = clean.removePrefix(prefix).trim()
                    break
                }
            }
        }
        return roomRegex.find(clean)?.value
    }

    private fun nodeNameToSlot(value: String): Int? {
        val number = numberRegex.find(value.trim())?.value?.toIntOrNull() ?: return null
        return if (number in 1..SlotTimes.all.size) number - 1 else null
    }

    private fun normalizeSeparators(value: String): String =
        value.replace('－', '-').replace('—', '-').replace('–', '-').replace('−', '-')

    private fun roomComparator(campus: Campus): Comparator<Room> =
        compareBy<Room> { room ->
            val index = campus.buildingOrder.indexOf(room.building)
            if (index >= 0) index else Int.MAX_VALUE
        }.thenBy { it.building }
            .thenComparator { left, right -> compareRoomNumbers(left.roomNo, right.roomNo) }

    fun compareRoomNumbers(left: String, right: String): Int {
        val a = left.split('-').mapNotNull { it.toIntOrNull() }
        val b = right.split('-').mapNotNull { it.toIntOrNull() }
        for (i in 0 until maxOf(a.size, b.size)) {
            val av = a.getOrNull(i) ?: return -1
            val bv = b.getOrNull(i) ?: return 1
            if (av != bv) return av.compareTo(bv)
        }
        return left.compareTo(right)
    }
}