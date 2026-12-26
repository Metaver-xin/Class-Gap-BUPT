package com.classgap.bupt.data

/**
 * 网页版强智教务「教室课表」解析与归一化。
 *
 * 说明：`jwgl.bupt.edu.cn/jsxsd/kbcx/kbxx_classroom_ifr` 返回的是整栋教学楼
 * 一个学期的课表（不按周筛选），因此每条记录都保留周次文本，由界面按所选
 * 日期对应的教学周过滤。
 */
data class RoomCourseOccurrence(
    val roomName: String,
    val roomKey: String,
    val dayOfWeek: Int,
    val period: Int,
    val courseName: String,
    val teacher: String,
    val weeksText: String,
    val className: String,
    val flag: String = "",
)

data class RoomBuildingTarget(
    val cacheKey: String,
    val campusId: String,
    val jxlId: String,
    val buildingHint: String,
    val label: String,
)

data class BuildingRoomTimetable(
    val target: RoomBuildingTarget,
    val rooms: List<String>,
    val occurrences: List<RoomCourseOccurrence>,
) {
    private val byRoomTime: Map<String, List<RoomCourseOccurrence>> =
        occurrences.groupBy { "${it.roomKey}|${it.dayOfWeek}|${it.period}" }

    fun courses(roomKey: String, dayOfWeek: Int, period: Int): List<RoomCourseOccurrence> =
        byRoomTime["$roomKey|$dayOfWeek|$period"].orEmpty()

    fun coursesInWeek(roomKey: String, dayOfWeek: Int, period: Int, week: Int?): List<RoomCourseOccurrence> =
        courses(roomKey, dayOfWeek, period).filter { week == null || RoomTimetableParser.matchesWeek(it.weeksText, week) }
}

object RoomTimetableCatalog {

    private val WEST_MAIN = RoomBuildingTarget(
        cacheKey = "west_main",
        campusId = Campus.WEST.id,
        jxlId = "59D5CE4D8DB44E5F8AAE1F61D70E679A",
        buildingHint = "主楼",
        label = "主楼（未来学习大楼）",
    )

    private val SHAHE_LAB = RoomBuildingTarget(
        cacheKey = "shahe_lab",
        campusId = Campus.SHAHE.id,
        jxlId = "3",
        buildingHint = "教学实验综合楼",
        label = "教学实验综合楼",
    )

    private val SHAHE_SMART = RoomBuildingTarget(
        cacheKey = "shahe_smart",
        campusId = Campus.SHAHE.id,
        jxlId = "A5E94D8FAA174D27B73839EB4EE1A551",
        buildingHint = "智慧教学楼",
        label = "智慧教学楼",
    )

    /**
     * 空闲教室数据中的楼栋名 -> 网页教务楼栋 id。
     * 综合教学楼（N/S）在空闲名单中出现较少，暂未确认与网页教务的对应关系，
     * 返回 null 时界面会提示该楼栋暂不支持完整课表。
     */
    fun resolve(campusId: String, building: String): RoomBuildingTarget? {
        val name = building.trim()
        if (name.isEmpty()) return null
        return when (campusId) {
            Campus.WEST.id -> when {
                name.contains("教二") || name.contains("教2") -> RoomBuildingTarget(
                    "west_j2", Campus.WEST.id, "20", "教2", "教二楼",
                )
                name.contains("教三") || name.contains("教3") -> RoomBuildingTarget(
                    "west_j3", Campus.WEST.id, "21", "教3", "教三楼",
                )
                name.contains("教四") || name.contains("教4") -> RoomBuildingTarget(
                    "west_j4", Campus.WEST.id, "22", "教4", "教四楼",
                )
                name.contains("教一") || name.contains("教1") -> RoomBuildingTarget(
                    "west_j1", Campus.WEST.id, "19", "教1", "教一楼",
                )
                name.contains("主楼") || name.contains("未来学习") -> WEST_MAIN
                else -> null
            }
            Campus.SHAHE.id -> when {
                name.contains("教学实验综合楼") || name.contains("教综") -> SHAHE_LAB
                name.contains("智慧教学楼") -> SHAHE_SMART
                else -> null
            }
            else -> null
        }
    }
}

object RoomTimetableParser {

    private val TABLE_REGEX = Regex("(?is)<table[^>]*id\\s*=\\s*[\"']?kbtable[\"']?[^>]*>(.*?)</table>")
    private val TR_REGEX = Regex("(?is)<tr[^>]*>(.*?)</tr>")
    private val TD_REGEX = Regex("(?is)<td[^>]*>(.*?)</td>")
    private val DIV_REGEX = Regex(
        "(?is)<div[^>]*class\\s*=\\s*[\"'][^\"']*kbcontent1[^\"']*[\"'][^>]*>(.*?)</div>",
    )
    private val RED_FONT_REGEX = Regex("(?is)<font[^>]*color\\s*=\\s*[\"']?red[\"']?[^>]*>(.*?)</font>")
    private val TAG_REGEX = Regex("(?is)<[^>]+>")
    private val BR_REGEX = Regex("(?is)<br\\s*/?>")
    private val SPACE_REGEX = Regex("[\\s\\u00A0]+")

    private const val TEACHER_SUFFIX = "([\\u4e00-\\u9fa5·]{2,4}(?:[,，、][\\u4e00-\\u9fa5·]{2,4})*)"
    private val BRACKET_SPLIT = Regex("^(.+[）)])\\s*$TEACHER_SUFFIX$")
    private val ASCII_SPLIT = Regex("^(.+[A-Za-z0-9])\\s*$TEACHER_SUFFIX$")
    private val FOREIGN_SPLIT = Regex("^(.+[\\u4e00-\\u9fa5）)])\\s*([A-Za-z][A-Za-z .'\\-]{1,40})$")

    private const val COURSE_END_CHARS =
        "论程语课算计术理析础络构统育践验习作真路学训济数治要策能康划达图说写赏"
    val NON_NAME_WORDS = listOf(
        "学分", "学时", "周", "班", "级", "专业", "方向", "模块", "单元", "课程", "专题",
        "实验", "实践", "设计", "基础", "概论", "原理", "分析", "技术", "系统", "应用",
        "方法", "研究", "写作", "翻译", "听说", "读写", "课堂", "研讨", "工作坊",
        "编码", "网络", "电路", "力学", "英语", "日语", "口语", "听力", "阅读",
        "数学", "物理", "化学", "编程", "算法", "建模", "制图", "导论", "教育", "历史",
    )

    /** 解析整栋教学楼的课表 HTML。找不到 kbtable 时抛出 [ApiException]。 */
    fun parse(html: String, target: RoomBuildingTarget): BuildingRoomTimetable {
        val table = TABLE_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?: throw ApiException("教务未返回教室课表，请稍后重试。")
        val rooms = linkedSetOf<String>()
        val occurrences = ArrayList<RoomCourseOccurrence>()
        for (rowMatch in TR_REGEX.findAll(table)) {
            val rowHtml = rowMatch.groupValues[1]
            if (rowHtml.contains("<th", ignoreCase = true)) continue
            val cells = TD_REGEX.findAll(rowHtml).map { it.groupValues[1] }.toList()
            if (cells.size < 15) continue
            val roomName = cleanText(cells[0])
            if (roomName.isBlank() || roomName.contains("教室") || roomName.contains("节次")) continue
            val roomKey = RoomNames.courseRoomKey(roomName, target.buildingHint) ?: continue
            if (!rooms.add(roomName)) continue
            val slots = cells.drop(1)
            for (i in 0 until minOf(98, slots.size)) {
                val divs = DIV_REGEX.findAll(slots[i]).map { it.groupValues[1] }.toList()
                if (divs.isEmpty()) continue
                val day = i / 14 + 1
                val period = i % 14 + 1
                for (div in divs) {
                    val parsed = parseCell(div, roomName, roomKey, day, period) ?: continue
                    occurrences += parsed
                }
            }
        }
        return BuildingRoomTimetable(
            target = target,
            rooms = rooms.toList(),
            occurrences = occurrences.distinct(),
        )
    }

    internal fun parseCell(
        divHtml: String,
        roomName: String,
        roomKey: String,
        day: Int,
        period: Int,
    ): RoomCourseOccurrence? {
        var flag = ""
        val flagMatch = RED_FONT_REGEX.find(divHtml)
        if (flagMatch != null) {
            val rawFlag = cleanText(flagMatch.groupValues[1])
            flag = Regex("[A-Za-z]+").find(rawFlag)?.value.orEmpty().uppercase()
        }
        val withoutFlag = RED_FONT_REGEX.replace(divHtml, "")
        val text = withoutFlag
            .replace(BR_REGEX, "\n")
            .replace(TAG_REGEX, "")
        val decoded = decodeHtml(text)
        val lines = decoded
            .split('\n')
            .map { it.replace('\u00A0', ' ').trim() }
            .filter { it.isNotBlank() }
        if (lines.isEmpty()) return null

        var weeksText = ""
        val classParts = ArrayList<String>()
        val remaining = ArrayList<String>()
        for (line in lines) {
            when {
                weeksText.isEmpty() && looksLikeWeeks(line) -> weeksText = normalizeWeeks(line)
                looksLikeClass(line) -> classParts += line
                looksLikeRoom(line, roomName) -> Unit
                else -> remaining += line
            }
        }
        if (remaining.isEmpty()) return null
        val first = remaining.first()
        val extraLines = remaining.drop(1)
        val followingAreTeachers = extraLines.isNotEmpty() && extraLines.all { looksLikeTeacherName(it) }
        val (namePart, teacherPart) = if (followingAreTeachers && !hasExplicitTeacherSeparator(first)) {
            // 课名单独一行、教师单独一行（如「信息论与编码」/「李江军」），不要对课名做启发式切分。
            first to ""
        } else {
            splitCourseTeacher(first)
        }
        val extraTeachers = extraLines.filter { it != namePart }.joinToString("、")
        val teacher = listOf(teacherPart, extraTeachers)
            .filter { it.isNotBlank() }
            .joinToString("、")
            .trim()
        val courseName = namePart.trim().ifBlank { first }
        if (courseName.isBlank()) return null
        return RoomCourseOccurrence(
            roomName = roomName,
            roomKey = roomKey,
            dayOfWeek = day,
            period = period,
            courseName = courseName,
            teacher = teacher,
            weeksText = weeksText,
            className = classParts.joinToString("；"),
            flag = flag,
        )
    }

    fun splitCourseTeacher(raw: String): Pair<String, String> {
        val line = raw.trim()
        if (line.isEmpty()) return "" to ""
        BRACKET_SPLIT.matchEntire(line)?.let { m ->
            val name = m.groupValues[1].trim()
            val teacher = m.groupValues[2].trim()
            if (name.length >= 2 && looksLikeTeacherName(teacher)) return name to teacher
        }
        ASCII_SPLIT.matchEntire(line)?.let { m ->
            val name = m.groupValues[1].trim()
            val teacher = m.groupValues[2].trim()
            if (name.length >= 2 && looksLikeTeacherName(teacher)) return name to teacher
        }
        FOREIGN_SPLIT.matchEntire(line)?.let { m ->
            val name = m.groupValues[1].trim()
            val teacher = m.groupValues[2].trim()
            if (name.length >= 2 && teacher.isNotBlank()) return name to teacher
        }
        // 中文课名 + 中文教师且无分隔符：只对常见课程尾词做保守切分。
        for (teacherLen in intArrayOf(2, 3, 4)) {
            if (line.length < teacherLen + 3) continue
            val teacher = line.takeLast(teacherLen)
            val name = line.dropLast(teacherLen).trim()
            if (!looksLikeTeacherName(teacher)) continue
            if (name.isEmpty()) continue
            val lastChar = name.last()
            if (lastChar in COURSE_END_CHARS) return name to teacher
            if (name.endsWith("设计") || name.endsWith("原理") || name.endsWith("分析") ||
                name.endsWith("基础") || name.endsWith("概论") || name.endsWith("导论") ||
                name.endsWith("实验") || name.endsWith("实践") || name.endsWith("技术")
            ) {
                return name to teacher
            }
        }
        return line to ""
    }

    /** 首行是否已经通过括号 / 字母数字边界明确分隔出教师（区别于启发式硬切）。 */
    internal fun hasExplicitTeacherSeparator(raw: String): Boolean {
        val line = raw.trim()
        if (line.isEmpty()) return false
        BRACKET_SPLIT.matchEntire(line)?.let { m ->
            val teacher = m.groupValues[2].trim()
            if (m.groupValues[1].trim().length >= 2 && looksLikeTeacherName(teacher)) return true
        }
        ASCII_SPLIT.matchEntire(line)?.let { m ->
            val teacher = m.groupValues[2].trim()
            if (m.groupValues[1].trim().length >= 2 && looksLikeTeacherName(teacher)) return true
        }
        FOREIGN_SPLIT.matchEntire(line)?.let { m ->
            val teacher = m.groupValues[2].trim()
            if (m.groupValues[1].trim().length >= 2 && teacher.isNotBlank()) return true
        }
        return false
    }

    internal fun looksLikeTeacherName(raw: String): Boolean {
        val value = raw.trim()
        if (value.length !in 2..12) return false
        val parts = value.split(',', '，', '、').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return false
        if (parts.any { it.length !in 2..4 || !it.all { ch -> ch in '\u4e00'..'\u9fa5' || ch == '·' } }) return false
        if (NON_NAME_WORDS.any { value.contains(it) }) return false
        if (value.first() in "与及的和") return false
        return true
    }

    fun matchesWeek(weeksText: String, week: Int): Boolean {
        val text = weeksText.trim()
        if (text.isEmpty()) return true
        val raw = text.replace("（", "(").replace("）", ")")
        val body = raw.substringBefore('(').replace("周", "")
        val onlyOdd = raw.contains("单")
        val onlyEven = raw.contains("双")
        if (week % 2 == 0 && onlyOdd) return false
        if (week % 2 == 1 && onlyEven) return false
        var matchedAny = false
        var foundRange = false
        for (token in body.split(',', '，', '、')) {
            val cleaned = token.trim().replace(" ", "")
            if (cleaned.isEmpty()) continue
            val numbers = Regex("\\d+").findAll(cleaned).map { it.value.toInt() }.toList()
            if (numbers.isEmpty()) continue
            foundRange = true
            val start = numbers.first()
            val end = if (numbers.size >= 2) numbers[1] else start
            if (week in start..end) matchedAny = true
        }
        return if (foundRange) matchedAny else true
    }

    private fun looksLikeWeeks(line: String): Boolean {
        if (!line.contains("周")) return false
        if (line.count { it.isDigit() } == 0) return false
        return line.all { ch ->
            ch.isDigit() || ch in ",，、-—~～周单双()（） "
        }
    }

    private fun normalizeWeeks(line: String): String {
        var value = line.trim()
        while (value.length >= 2 &&
            ((value.first() == '(' && value.last() == ')') ||
                (value.first() == '（' && value.last() == '）'))
        ) {
            value = value.substring(1, value.length - 1).trim()
        }
        return value
    }

    private fun looksLikeClass(line: String): Boolean {
        if (!line.contains("班")) return false
        if (line.any { it.isDigit() } && line.endsWith("班")) return true
        return line.startsWith("[") && line.endsWith("班")
    }

    private fun looksLikeRoom(line: String, rowRoomName: String): Boolean {
        if (RoomNames.compact(line) == RoomNames.compact(rowRoomName)) return true
        return Regex("^(未来学习大楼|主楼|教[一二三四1-4]|教学实验综合楼|智慧教学楼|综合教学楼)[-－]?[A-Za-z]?\\d.*$")
            .matches(line.trim())
    }

    private fun cleanText(html: String): String =
        decodeHtml(html.replace(BR_REGEX, " ").replace(TAG_REGEX, ""))
            .replace('\u00A0', ' ')
            .replace(SPACE_REGEX, " ")
            .trim()

    internal fun decodeHtml(raw: String): String {
        var s = raw
            .replace("&nbsp;", " ")
            .replace("&nbsp", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
        s = Regex("&#x([0-9a-fA-F]+);").replace(s) { m ->
            val code = m.groupValues[1].toIntOrNull(16)
            if (code != null && code in 32..0xFFFF) String(Character.toChars(code)) else m.value
        }
        s = Regex("&#(\\d+);").replace(s) { m ->
            val code = m.groupValues[1].toIntOrNull()
            if (code != null && code in 32..0xFFFF) String(Character.toChars(code)) else m.value
        }
        s = s.replace("&amp;", "&")
        return s
    }
}