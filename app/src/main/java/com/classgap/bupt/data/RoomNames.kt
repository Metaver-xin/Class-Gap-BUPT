package com.classgap.bupt.data

/**
 * 教室名称归一化规则。
 *
 * 空闲教室接口与个人课表接口对同一间教室的写法不同，例如：
 *  - 空闲教室：教学实验综合楼-N403 / 2-435 / 未来学习大楼-101
 *  - 个人课表：教学实验综合楼-N403 / 教2-435 / 主楼-101
 * 这里统一成「去掉空白与连字符、楼栋前缀统一」的 key，用于教室内课程匹配。
 */
object RoomNames {

    private val SPACE = Regex("\\s+")

    fun compact(raw: String): String {
        var s = raw.trim().replace(SPACE, "")
        s = s.replace('－', '-').replace('—', '-').replace('–', '-')
        s = s.replace("未来学习大楼", "主楼")
        return s.replace("-", "").uppercase()
    }

    /** 把 v1.1.0 的 Room（building + roomNo）归一化成与 Course.roomKey 一致的 key。 */
    fun roomKey(building: String, roomNo: String): String = compact("$building-$roomNo")

    /** 从任意课表写法推导出与 [roomKey] 一致的归一化 key。 */
    fun courseRoomKey(roomName: String, buildingName: String = ""): String? {
        val raw = roomName.trim()
        if (raw.isEmpty()) return null
        val compactRoom = compact(raw)
        if (compactRoom.isEmpty()) return null

        val building = buildingName.trim()
        val prefix = when {
            building.contains("教一") || building.contains("教1") ||
                building.contains("第一教学") -> "教1"
            building.contains("教二") || building.contains("教2") ||
                building.contains("第二教学") -> "教2"
            building.contains("教三") || building.contains("教3") ||
                building.contains("第三教学") -> "教3"
            building.contains("教四") || building.contains("教4") ||
                building.contains("第四教学") -> "教4"
            building.contains("未来学习") || building.contains("主楼") -> "主楼"
            building.contains("智慧教学") -> "智慧教学楼"
            building.contains("教学实验综合楼") || building.contains("教综") -> "教学实验综合楼"
            else -> ""
        }

        if (prefix.isEmpty()) return compactRoom
        if (compactRoom.startsWith(prefix.uppercase())) return compactRoom

        // 教学实验综合楼的房间常常只写 N403 / S216，需要补上教学楼前缀。
        if (prefix == "教学实验综合楼") {
            val afterBuilding = compactRoom.removePrefix("教学实验综合楼")
            if (afterBuilding.startsWith("N") || afterBuilding.startsWith("S")) {
                return "教学实验综合楼$afterBuilding"
            }
            return compactRoom
        }

        // 主楼 / 教2 等：若课表只给了 435 或 2-435 这类短名，补上楼栋前缀。
        var afterBuilding = compactRoom.removePrefix(prefix.uppercase())
        val buildingDigit = when (prefix) {
            "教1" -> "1"
            "教2" -> "2"
            "教3" -> "3"
            "教4" -> "4"
            else -> null
        }
        if (buildingDigit != null &&
            afterBuilding.startsWith(buildingDigit) &&
            afterBuilding.length > buildingDigit.length
        ) {
            afterBuilding = afterBuilding.drop(buildingDigit.length)
        }
        if (afterBuilding.startsWith("教") || afterBuilding.contains("教学") || afterBuilding.contains("楼")) {
            return compactRoom
        }
        return prefix.uppercase() + afterBuilding
    }

    /** 从「教学实验综合楼-N403」「智慧教学楼-105」这类展示名中提取短教室号。 */
    fun shortRoomName(roomName: String): String {
        val trimmed = roomName.trim()
        val after = trimmed.substringAfterLast("-", "").ifEmpty { trimmed.substringAfterLast("－", "") }
        return after.ifEmpty { trimmed }
    }
}