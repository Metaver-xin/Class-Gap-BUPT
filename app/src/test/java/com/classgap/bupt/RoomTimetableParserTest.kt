package com.classgap.bupt

import com.classgap.bupt.data.Campus
import com.classgap.bupt.data.RoomNames
import com.classgap.bupt.data.RoomTimetableCatalog
import com.classgap.bupt.data.RoomTimetableParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomTimetableParserTest {

    private fun div(html: String) = "<div class=\"kbcontent1\">$html</div>"

    private fun row(roomName: String, slots: Map<Int, String>): String {
        val cells = (0 until 98).joinToString("") { index ->
            "<td>${slots[index].orEmpty()}</td>"
        }
        return "<tr><td>$roomName</td>$cells</tr>"
    }

    private fun sampleHtml(): String {
        val slots = mapOf(
            0 to (
                div("通信网理论基础B胡智群<br>(3-18周)<br>[2024211103-2024211104]班<br>3-417<span><font color='red'>&nbspO</font></span>") +
                    div("信息论与编码<br>李江军<br>(3-4,13-14,16-18周)<br>2025213103班")
                ),
            1 to div("智能基础架构与数据架构Mona JABER<br>(6-8周)<br>3-417"),
            2 to div("Python程序设计王智立<br>1-16周<br>3-417"),
            3 to div("离散数学（下）樊玲<br>3-18周<br>3-417"),
            4 to div("电子信息工程专业实习<br>(1周)<br><br>[2023215117-2023215118]班<br>3-417"),
            14 to div("高等数学A<br>张三<br>(1-16周)<br>3-417"),
        )
        return "<html><body><table id=\"kbtable\"><tr><th>教室</th></tr>${row("3-417", slots)}</table></body></html>"
    }

    @Test
    fun parsesWholeBuildingTableAndKeepsAllCoursesInOneCell() {
        val target = RoomTimetableCatalog.resolve(Campus.WEST.id, "教3")
        assertNotNull(target)
        val table = RoomTimetableParser.parse(sampleHtml(), target!!)
        assertEquals(listOf("3-417"), table.rooms)

        val mondayFirst = table.courses("教3417", 1, 1)
        assertEquals(2, mondayFirst.size)
        val first = mondayFirst[0]
        assertEquals("通信网理论基础B", first.courseName)
        assertEquals("胡智群", first.teacher)
        assertEquals("3-18周", first.weeksText)
        assertEquals("[2024211103-2024211104]班", first.className)
        assertEquals("O", first.flag)

        val second = mondayFirst[1]
        assertEquals("信息论与编码", second.courseName)
        assertEquals("李江军", second.teacher)
        assertEquals("3-4,13-14,16-18周", second.weeksText)
        assertEquals("2025213103班", second.className)
    }

    @Test
    fun parsesGluedTeacherNamesAndForeignTeachers() {
        val target = RoomTimetableCatalog.resolve(Campus.WEST.id, "教3")!!
        val table = RoomTimetableParser.parse(sampleHtml(), target)
        val tuesdaySecond = table.courses("教3417", 1, 2).single()
        assertEquals("智能基础架构与数据架构", tuesdaySecond.courseName)
        assertEquals("Mona JABER", tuesdaySecond.teacher)
        val wednesdayThird = table.courses("教3417", 1, 3).single()
        assertEquals("Python程序设计", wednesdayThird.courseName)
        assertEquals("王智立", wednesdayThird.teacher)
        val thursdayFourth = table.courses("教3417", 1, 4).single()
        assertEquals("离散数学（下）", thursdayFourth.courseName)
        assertEquals("樊玲", thursdayFourth.teacher)
        val fridayFifth = table.courses("教3417", 1, 5).single()
        assertEquals("电子信息工程专业实习", fridayFifth.courseName)
        assertEquals("", fridayFifth.teacher)
        assertEquals("[2023215117-2023215118]班", fridayFifth.className)
    }

    @Test
    fun filtersBySelectedTeachingWeek() {
        val target = RoomTimetableCatalog.resolve(Campus.WEST.id, "教3")!!
        val table = RoomTimetableParser.parse(sampleHtml(), target)
        val mondayFirst = table.coursesInWeek("教3417", 1, 1, 1)
        // 第 1 周第 1 节：通信网为 3-18 周、信息论与编码为 3-4/13-14/16-18 周，均不在第 1 周。
        assertTrue(mondayFirst.isEmpty())
        val mondayFirstWeek13 = table.coursesInWeek("教3417", 1, 1, 13)
        assertEquals(listOf("信息论与编码", "通信网理论基础B"), mondayFirstWeek13.map { it.courseName }.sorted())
        val mondayFifth = table.coursesInWeek("教3417", 1, 5, 1)
        // 第 1 周第 5 节是「1周」的电子信息工程专业实习。
        assertEquals(listOf("电子信息工程专业实习"), mondayFifth.map { it.courseName })
        val mondayFifthWeek2 = table.coursesInWeek("教3417", 1, 5, 2)
        assertTrue(mondayFifthWeek2.isEmpty())
    }

    @Test
    fun matchesWeekHandlesRangesParityAndCommaLists() {
        assertTrue(RoomTimetableParser.matchesWeek("3-18周", 3))
        assertTrue(RoomTimetableParser.matchesWeek("3-18周", 18))
        assertFalse(RoomTimetableParser.matchesWeek("3-18周", 19))
        assertTrue(RoomTimetableParser.matchesWeek("(3-4,13-14,16-18周)", 13))
        assertFalse(RoomTimetableParser.matchesWeek("3-4,13-14,16-18周", 5))
        assertTrue(RoomTimetableParser.matchesWeek("3-18周(单)", 5))
        assertFalse(RoomTimetableParser.matchesWeek("3-18周(单)", 6))
        assertTrue(RoomTimetableParser.matchesWeek("3-18周(双)", 6))
        assertFalse(RoomTimetableParser.matchesWeek("3-18周(双)", 7))
        assertTrue(RoomTimetableParser.matchesWeek("", 7))
    }

    @Test
    fun splitCourseTeacherIsConservative() {
        assertEquals("通信网理论基础B" to "胡智群", RoomTimetableParser.splitCourseTeacher("通信网理论基础B胡智群"))
        assertEquals("信息论与编码" to "", RoomTimetableParser.splitCourseTeacher("信息论与编码"))
        assertEquals("从0到1的技术创业（双创）" to "徐连明", RoomTimetableParser.splitCourseTeacher("从0到1的技术创业（双创）徐连明"))
        assertEquals("电子信息工程专业实习" to "", RoomTimetableParser.splitCourseTeacher("电子信息工程专业实习"))
        assertEquals("大学英语" to "", RoomTimetableParser.splitCourseTeacher("大学英语"))
    }

    @Test
    fun roomKeyResolvesEverySupportedBuilding() {
        assertEquals("教3417", RoomNames.roomKey("教3", "417"))
        assertEquals("教1101", RoomNames.courseRoomKey("1-101", "教1"))
        assertEquals("教1101", RoomNames.roomKey("教1", "101"))
        assertEquals("主楼402403", RoomNames.courseRoomKey("未来学习大楼-402-403", "主楼"))
        assertEquals("主楼402403", RoomNames.roomKey("主楼", "402-403"))
        assertEquals("教学实验综合楼N411", RoomNames.courseRoomKey("教学实验综合楼-N411", "教学实验综合楼"))
        assertEquals("教学实验综合楼N411", RoomNames.roomKey("教学实验综合楼N", "411"))
        assertEquals("智慧教学楼102", RoomNames.courseRoomKey("智慧教学楼-102", "智慧教学楼"))
        assertEquals("智慧教学楼102", RoomNames.roomKey("智慧教学楼", "102"))

        assertNotNull(RoomTimetableCatalog.resolve(Campus.WEST.id, "教1"))
        assertNotNull(RoomTimetableCatalog.resolve(Campus.WEST.id, "教2"))
        assertNotNull(RoomTimetableCatalog.resolve(Campus.WEST.id, "主楼"))
        assertNotNull(RoomTimetableCatalog.resolve(Campus.SHAHE.id, "教学实验综合楼N"))
        assertNull(RoomTimetableCatalog.resolve(Campus.SHAHE.id, "综合教学楼N"))
        assertNull(RoomTimetableCatalog.resolve(Campus.WEST.id, "科研楼"))
    }
}