package com.classgap.bupt

import com.classgap.bupt.data.Course
import com.classgap.bupt.data.CurriculumParser
import com.classgap.bupt.data.courseMatching
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CurriculumParserTest {

    private fun course(
        name: String,
        teacher: String,
        room: String,
        building: String,
        day: String,
        weekNote: String,
        classTime: String,
        start: String,
        end: String,
        weeks: String,
    ): JSONObject = JSONObject()
        .put("courseName", name)
        .put("teacherName", teacher)
        .put("classroomName", room)
        .put("buildingName", building)
        .put("weekDay", day)
        .put("weekNoteDetail", weekNote)
        .put("classTime", classTime)
        .put("startTime", start)
        .put("endTIme", end)
        .put("classWeek", weeks)
        .put("ktmc", "[2025218701-2025218703]班")
        .put("khfs", "考试")
        .put("jx0404id", "ID-$name")

    private fun root(weekdayDates: List<String>, courses: List<JSONObject>): JSONObject {
        val days = JSONArray()
        val labels = listOf("一", "二", "三", "四", "五", "六", "日")
        for (i in 0..6) {
            days.put(
                JSONObject()
                    .put("xqmc", labels[i])
                    .put("mxrq", weekdayDates[i])
                    .put("zc", "18"),
            )
        }
        val courseArray = JSONArray()
        courses.forEach { courseArray.put(it) }
        val top = JSONObject()
            .put("semesterId", "2026-2027-1")
            .put("week", "17")
            .put("today", "2026-12-26")
            .put("weekday", "星期六")
            .put("maxWeek", "22")
        val data0 = JSONObject()
            .put("date", days)
            .put("courses", courseArray)
            .put("item", JSONArray())
            .put("topInfo", JSONArray().put(top))
            .put("week", "17")
        return JSONObject()
            .put("code", "1")
            .put("Msg", "success~")
            .put("data", JSONArray().put(data0))
    }

    @Test
    fun parsesWeekCoursesAndNormalizesRequestedWeek() {
        val courses = listOf(
            course(
                "概率论", "杨建奎", "教学实验综合楼-N403", "教学实验综合楼", "1",
                "103,104", "10304", "09:50", "11:25", "3-18",
            ),
            course(
                "数字系统设计", "张老师", "智慧教学楼-105", "智慧教学楼", "1",
                "", "1060708", "13:00", "15:30", "3-18",
            ),
            course(
                "流行音乐赏析", "李老师", "教学实验综合楼-N511", "教学实验综合楼", "1",
                "113,114", "11314", "19:20", "20:55", "3-9,11-18",
            ),
            // 重复项应被去重
            course(
                "概率论", "杨建奎", "教学实验综合楼-N403", "教学实验综合楼", "1",
                "103,104", "10304", "09:50", "11:25", "3-18",
            ),
        )
        val json = root(
            listOf("2026-12-28", "2026-12-29", "2026-12-30", "2026-12-31", "2027-01-01", "2027-01-02", "2027-01-03"),
            courses,
        )
        val curriculum = CurriculumParser.parse(json, "18")

        assertEquals(18, curriculum.week)
        assertEquals(17, curriculum.currentWeek)
        assertEquals(22, curriculum.maxWeek)
        assertEquals("2026-2027-1", curriculum.semesterId)
        assertEquals(7, curriculum.days.size)
        assertEquals("周一", curriculum.days[0].label)
        assertEquals("2026-12-28", curriculum.days[0].date)
        assertEquals(18, curriculum.days[0].weekNo)
        assertEquals(3, curriculum.courses.size)
        assertEquals(7, curriculum.totalPeriods)
        assertEquals(3, curriculum.coursesOn(1).size)
        assertEquals(0, curriculum.coursesOn(2).size)

        val probability = curriculum.courses.first { it.name == "概率论" }
        assertEquals(listOf(3, 4), probability.periods)
        assertEquals("教学实验综合楼N403", probability.roomKey)
        assertEquals("杨建奎", probability.teacher)
        assertEquals("3-18周", probability.weeksText)
        assertEquals(listOf(3..4), probability.contiguousRanges())
        assertEquals("考核方式：考试", probability.noteText.substringBefore(" · "))

        val digital = curriculum.courses.first { it.name == "数字系统设计" }
        assertEquals(listOf(6, 7, 8), digital.periods)
        assertEquals("智慧教学楼105", digital.roomKey)

        val music = curriculum.courses.first { it.name == "流行音乐赏析" }
        assertEquals(listOf(13, 14), music.periods)
        assertEquals("教学实验综合楼N511", music.roomKey)
    }

    @Test
    fun blankWeekUsesServerCurrentWeek() {
        val json = root(
            listOf("2026-12-21", "2026-12-22", "2026-12-23", "2026-12-24", "2026-12-25", "2026-12-26", "2026-12-27"),
            listOf(
                course(
                    "概率论", "杨建奎", "教学实验综合楼-N403", "教学实验综合楼", "1",
                    "103,104", "10304", "09:50", "11:25", "3-18",
                ),
            ),
        )
        val curriculum = CurriculumParser.parse(json, "")
        assertEquals(17, curriculum.week)
        assertEquals(17, curriculum.currentWeek)
        assertEquals("周一", curriculum.days.first().label)
    }

    @Test
    fun parsesNestedItemWhenFlatCoursesMissing() {
        val nestedCourse = course(
            "信号分析与处理", "王老师", "教学实验综合楼-N201", "教学实验综合楼", "",
            "202,203,204", "2020304", "08:50", "11:25", "3-18",
        )
        val day1 = JSONArray().put(JSONArray().put(nestedCourse))
        val item = JSONArray()
        item.put(day1)
        for (i in 1..6) item.put(JSONArray())
        val top = JSONObject()
            .put("semesterId", "2026-2027-1")
            .put("week", "17")
            .put("maxWeek", "22")
        val data0 = JSONObject()
            .put("date", JSONArray())
            .put("courses", JSONArray())
            .put("item", item)
            .put("topInfo", JSONArray().put(top))
        val json = JSONObject().put("code", 1).put("data", JSONArray().put(data0))

        val curriculum = CurriculumParser.parse(json, "17")
        assertEquals(1, curriculum.courses.size)
        val c = curriculum.courses.first()
        assertEquals(1, c.dayOfWeek)
        assertEquals(listOf(2, 3, 4), c.periods)
        assertEquals(7, curriculum.days.size)
        assertNotNull(c.roomKey)
    }

    @Test
    fun splitsNonContiguousPeriodsAndParsesTwoDigitTokens() {
        val c = course(
            "专题实验", "赵老师", "教3-401", "教三楼", "3",
            "301,302,305", "3010205", "08:00", "11:00", "1-16",
        ).put("weekNoteDetail", "03,04,07")
        val periods = CurriculumParser.parsePeriods(c)
        assertEquals(listOf(3, 4, 7), periods)

        val parsed = Course(
            id = "x",
            name = "专题实验",
            teacher = "赵老师",
            roomName = "教3-401",
            roomKey = "教3401",
            dayOfWeek = 3,
            periods = periods,
            startTime = "",
            endTime = "",
            weeksText = "",
            className = "",
            colorIndex = 0,
        )
        assertEquals(listOf(3..4, 7..7), parsed.contiguousRanges())
        assertTrue(parsed.firstPeriod == 3 && parsed.lastPeriod == 7)
    }

    @Test
    fun parsesClassTimeFallbackForDoubleDigitPeriod() {
        val c = JSONObject().put("classTime", "110").put("weekNoteDetail", "")
        assertEquals(listOf(10), CurriculumParser.parsePeriods(c))

        val c2 = JSONObject().put("classTime", "1060708").put("weekNoteDetail", "")
        assertEquals(listOf(6, 7, 8), CurriculumParser.parsePeriods(c2))
    }

    @Test
    fun courseMatchingRequiresDateWeekdayRoomAndPeriod() {
        val json = root(
            listOf("2026-12-28", "2026-12-29", "2026-12-30", "2026-12-31", "2027-01-01", "2027-01-02", "2027-01-03"),
            listOf(
                course(
                    "概率论", "杨建奎", "教学实验综合楼-N403", "教学实验综合楼", "1",
                    "103,104", "10304", "09:50", "11:25", "3-18",
                ),
            ),
        )
        val curriculum = CurriculumParser.parse(json, "18")
        val key = "教学实验综合楼N403"
        assertNotNull(courseMatching(curriculum, key, "2026-12-28", 3))
        assertNotNull(courseMatching(curriculum, key, "2026-12-28", 4))
        assertNull(courseMatching(curriculum, key, "2026-12-28", 5))
        assertNull(courseMatching(curriculum, key, "2026-12-22", 3))
        assertNull(courseMatching(curriculum, "教学实验综合楼N404", "2026-12-28", 3))
        assertNull(courseMatching(curriculum, "智慧教学楼105", "2026-12-28", 6))
        assertNull(courseMatching(null, key, "2026-12-28", 3))
    }
}