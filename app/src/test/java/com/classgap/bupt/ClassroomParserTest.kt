package com.classgap.bupt

import com.classgap.bupt.data.Campus
import com.classgap.bupt.data.ClassroomParseException
import com.classgap.bupt.data.ClassroomParser
import com.classgap.bupt.data.SlotTimes
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassroomParserTest {

    private fun fixture(name: String): String {
        val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/$name")) {
            "Missing fixture $name"
        }
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    @Test
    fun parsesWestCampusFixtureAndNormalizesBuildingNames() {
        val data = ClassroomParser.parse(
            payload = JSONObject(fixture("classrooms_01.json")),
            campus = Campus.WEST,
            date = "2026-12-24",
            fetchedAt = 1_000L,
        )

        assertEquals("01", data.campusId)
        assertEquals("2026-12-24", data.date)
        assertTrue("expected many rooms", data.rooms.size > 50)
        assertTrue(data.rooms.any { it.building == "教2" })
        assertTrue(data.rooms.any { it.building == "教3" })
        assertTrue(data.rooms.any { it.building == "教4" })
        assertTrue(data.rooms.any { it.building == "主楼" && it.roomNo == "217-218" })
        assertTrue(data.rooms.any { it.building == "教3" && it.roomNo == "311" && it.capacity == 80 })
        assertFalse(data.rooms.any { it.building == "未来学习大楼" })
        assertFalse(data.rooms.any { it.building == "2" || it.building == "3" || it.building == "4" })
        assertTrue(data.rooms.all { it.availableSlots.isNotEmpty() })
        assertTrue(data.rooms.all { room -> room.availableSlots.all { it in 0..13 } })

        val westOrder = Campus.WEST.buildingOrder
        val indices = data.rooms.map { westOrder.indexOf(it.building) }
        assertEquals(indices.sorted(), indices)
    }

    @Test
    fun parsesShaheFixtureAndSplitsExperimentBuildingSides() {
        val data = ClassroomParser.parse(
            payload = JSONObject(fixture("classrooms_04.json")),
            campus = Campus.SHAHE,
            date = "2026-12-24",
            fetchedAt = 2_000L,
        )

        assertTrue("expected many rooms", data.rooms.size > 50)
        assertTrue(
            data.rooms.any {
                it.building == "教学实验综合楼N" && it.roomNo == "103" && it.capacity == 230
            },
        )
        assertTrue(data.rooms.any { it.building == "教学实验综合楼S" })
        assertTrue(data.rooms.any { it.building == "智慧教学楼" })
        assertFalse(data.rooms.any { it.building == "教学实验综合楼" })
        assertTrue(data.rooms.all { it.roomNo.matches(Regex("""\d{3,4}(?:-\d{3,4})?""")) })
    }

    @Test
    fun mergesSlotsAndNormalizesAliasesInSyntheticPayload() {
        val payload = JSONObject(
            """
            {
              "code": "1",
              "Msg": "success",
              "data": [
                {"NODENAME": "第1节", "NODETIME": "08:00-08:45", "CLASSROOMS": "校本部-教一楼-101(80),沙河-综合教学楼N-201(60),未知楼-301(20)"},
                {"NODENAME": "2", "NODETIME": "08:50-09:35", "CLASSROOMS": "1-101(88),综合楼S-202"},
                {"NODENAME": "15", "NODETIME": "20:10-20:55", "CLASSROOMS": "1-999(10)"},
                {"NODENAME": "3", "NODETIME": "09:50-10:35", "CLASSROOMS": ""}
              ]
            }
            """.trimIndent(),
        )

        val data = ClassroomParser.parse(payload, Campus.WEST, "2026-12-24", 10L)
        assertEquals(4, data.rooms.size)

        val room101 = data.rooms.first { it.id == "教1-101" }
        assertEquals(80, room101.capacity)
        assertEquals(setOf(0, 1), room101.availableSlots)

        val room201 = data.rooms.first { it.id == "综合教学楼N-201" }
        assertEquals(60, room201.capacity)
        assertEquals(setOf(0), room201.availableSlots)

        val unknown = data.rooms.first { it.id == "未知楼-301" }
        assertEquals(20, unknown.capacity)

        val room202 = data.rooms.first { it.id == "综合教学楼S-202" }
        assertNull(room202.capacity)
        assertEquals(setOf(1), room202.availableSlots)
        assertFalse(data.rooms.any { it.roomNo == "999" })
    }

    @Test
    fun fourteenBlankSlotsAreAValidEmptyDay() {
        val rows = JSONArray()
        for (index in 1..14) {
            rows.put(
                JSONObject()
                    .put("NODENAME", index.toString())
                    .put("NODETIME", "")
                    .put("CLASSROOMS", ""),
            )
        }
        val payload = JSONObject().put("code", "1").put("data", rows)
        val data = ClassroomParser.parse(payload, Campus.WEST, "2026-12-24", 1L)
        assertTrue(data.rooms.isEmpty())
    }

    @Test(expected = ClassroomParseException::class)
    fun rejectsFailedPayload() {
        ClassroomParser.parse(
            JSONObject().put("code", "401").put("Msg", "token失效"),
            Campus.WEST,
            "2026-12-24",
            1L,
        )
    }

    @Test(expected = ClassroomParseException::class)
    fun rejectsMissingDataArray() {
        ClassroomParser.parse(
            JSONObject().put("code", "1"),
            Campus.WEST,
            "2026-12-24",
            1L,
        )
    }

    @Test
    fun comparesRoomNumbersNaturally() {
        assertTrue(ClassroomParser.compareRoomNumbers("205", "301") < 0)
        assertTrue(ClassroomParser.compareRoomNumbers("217-218", "301") < 0)
        assertTrue(ClassroomParser.compareRoomNumbers("217", "217-218") < 0)
        assertEquals(0, ClassroomParser.compareRoomNumbers("217-218", "217-218"))
    }

    private fun idlePayloads(name: String): Map<Int, JSONObject> {
        val root = JSONObject(fixture(name))
        return (0 until 14).mapNotNull { index ->
            val key = (index + 1).toString().padStart(2, '0')
            root.optJSONObject(key)?.let { index to it }
        }.toMap()
    }

    @Test
    fun parsesFastIdleSlotsForWestCampus() {
        val data = ClassroomParser.parseIdleSlots(
            payloads = idlePayloads("idle_slots_01.json"),
            campus = Campus.WEST,
            date = "2026-12-25",
            fetchedAt = 3_000L,
        )

        assertEquals("01", data.campusId)
        assertEquals(82, data.rooms.size)
        assertEquals(
            mapOf("教2" to 10, "教3" to 34, "教4" to 14, "主楼" to 24),
            data.rooms.groupingBy { it.building }.eachCount(),
        )
        assertTrue(data.rooms.none { it.building == "教1" || it.building == "在线教学楼本部" })
        assertTrue(data.rooms.none { it.roomNo.contains("虚拟") || it.roomNo.contains("研究生") })
        assertTrue(data.rooms.all { it.roomNo.matches(Regex("""\d{3,4}(?:-\d{3,4})?""")) })
        assertEquals(data.rooms.size, data.rooms.map { it.id }.toSet().size)
        assertTrue(data.rooms.all { it.availableSlots.isNotEmpty() })
        assertTrue(data.rooms.all { room -> room.availableSlots.all { it in 0..13 } })

        val main202 = data.rooms.first { it.id == "主楼-202-203" }
        assertEquals(60, main202.capacity)
        assertEquals(setOf(0, 1, 5, 6, 9, 10, 11, 12, 13), main202.availableSlots)

        val allDay = data.rooms.first { it.id == "教3-328" }
        assertEquals(34, allDay.capacity)
        assertEquals(SlotTimes.allIndices, allDay.availableSlots)

        val westOrder = Campus.WEST.buildingOrder
        val indices = data.rooms.map { westOrder.indexOf(it.building) }
        assertEquals(indices.sorted(), indices)
    }

    @Test
    fun parsesFastIdleSlotsForShaheCampus() {
        val data = ClassroomParser.parseIdleSlots(
            payloads = idlePayloads("idle_slots_04.json"),
            campus = Campus.SHAHE,
            date = "2026-12-25",
            fetchedAt = 4_000L,
        )

        assertEquals("04", data.campusId)
        assertEquals(109, data.rooms.size)
        assertEquals(
            mapOf("教学实验综合楼N" to 39, "教学实验综合楼S" to 36, "智慧教学楼" to 34),
            data.rooms.groupingBy { it.building }.eachCount(),
        )
        assertTrue(
            data.rooms.none {
                it.building == "教学实验综合楼" || it.building == "在线教学楼沙河"
            },
        )
        assertTrue(data.rooms.all { it.roomNo.matches(Regex("""\d{3,4}(?:-\d{3,4})?""")) })
        assertEquals(data.rooms.size, data.rooms.map { it.id }.toSet().size)

        val north103 = data.rooms.first { it.id == "教学实验综合楼N-103" }
        assertEquals(230, north103.capacity)
        assertEquals(setOf(0, 1, 9, 10, 11), north103.availableSlots)

        val north404 = data.rooms.first { it.id == "教学实验综合楼N-404" }
        assertEquals(89, north404.capacity)

        val shaheOrder = Campus.SHAHE.buildingOrder
        val indices = data.rooms.map { shaheOrder.indexOf(it.building) }
        assertEquals(indices.sorted(), indices)
    }

    @Test
    fun fastIdleSlotsMatchOfficialTodayClassroomsOnSameDay() {
        for ((campus, fastName, officialName) in listOf(
            Triple(Campus.WEST, "idle_slots_01.json", "today_official_01.json"),
            Triple(Campus.SHAHE, "idle_slots_04.json", "today_official_04.json"),
        )) {
            val fast = ClassroomParser.parseIdleSlots(
                payloads = idlePayloads(fastName),
                campus = campus,
                date = "2026-12-25",
                fetchedAt = 1L,
            )
            val official = ClassroomParser.parse(
                payload = JSONObject(fixture(officialName)),
                campus = campus,
                date = "2026-12-25",
                fetchedAt = 1L,
            )
            assertTrue(official.rooms.isNotEmpty())
            val fastById = fast.rooms.associateBy { it.id }
            for (officialRoom in official.rooms) {
                val fastRoom = fastById[officialRoom.id]
                assertTrue(
                    "${campus.id} 快速接口缺少官方教室 ${officialRoom.id}",
                    fastRoom != null,
                )
                assertEquals(
                    "${campus.id} ${officialRoom.id} 逐节空闲状态应一致",
                    officialRoom.availableSlots,
                    fastRoom!!.availableSlots,
                )
            }
        }
    }

    @Test
    fun fastIdleSlotsFilterOutNonSelfStudyRooms() {
        val payload = JSONObject(
            """
            {
              "code": "1",
              "Msg": "success",
              "data": [
                {"teachingBuildingName": "校本部-教二楼", "classroomList": [
                  {"classroomname": "2-201", "seatnumber": "45"},
                  {"classroomname": "2-202", "seatnumber": ""},
                  {"classroomname": "2-202", "seatnumber": "45"},
                  {"classroomname": "虚拟教室教二楼", "seatnumber": "100"}
                ]},
                {"teachingBuildingName": "校本部-在线教学楼本部", "classroomList": [
                  {"classroomname": "在线-101", "seatnumber": "60"}
                ]},
                {"teachingBuildingName": "校本部-教一楼", "classroomList": [
                  {"classroomname": "1-101", "seatnumber": "50"}
                ]},
                {"teachingBuildingName": "沙河校区-教学实验综合楼", "classroomList": [
                  {"classroomname": "教学实验综合楼-N208", "seatnumber": "103"},
                  {"classroomname": "教学实验综合楼-S103", "seatnumber": "80"},
                  {"classroomname": "教学实验综合楼-N520（研究生上课用）", "seatnumber": "60"},
                  {"classroomname": "教学实验综合楼-报告厅", "seatnumber": "300"}
                ]},
                {"teachingBuildingName": "沙河校区-智慧教学楼", "classroomList": [
                  {"classroomname": "智慧教学楼-105", "seatnumber": "50"}
                ]}
              ]
            }
            """.trimIndent(),
        )
        val payloads = (0 until 14).associateWith { payload }

        val west = ClassroomParser.parseIdleSlots(payloads, Campus.WEST, "2026-12-25", 1L)
        assertEquals(setOf("教2-201", "教2-202"), west.rooms.map { it.id }.toSet())
        assertEquals(45, west.rooms.first { it.id == "教2-201" }.capacity)
        assertEquals(45, west.rooms.first { it.id == "教2-202" }.capacity)
        assertEquals(SlotTimes.allIndices, west.rooms.first { it.id == "教2-201" }.availableSlots)

        val shahe = ClassroomParser.parseIdleSlots(payloads, Campus.SHAHE, "2026-12-25", 1L)
        assertEquals(
            setOf("教学实验综合楼N-208", "教学实验综合楼S-103", "智慧教学楼-105"),
            shahe.rooms.map { it.id }.toSet(),
        )
    }

    @Test
    fun fastIdleSlotsTreatNoRoomsMessageAsEmptyDay() {
        val payload = JSONObject().put("code", "0").put("Msg", "未查询到空闲教室~")
        val data = ClassroomParser.parseIdleSlots(
            payloads = (0 until 14).associateWith { payload },
            campus = Campus.WEST,
            date = "2026-12-25",
            fetchedAt = 1L,
        )
        assertTrue(data.rooms.isEmpty())
    }

    @Test(expected = ClassroomParseException::class)
    fun fastIdleSlotsRejectMalformedPayload() {
        val payloads = (0 until 14).associateWith { JSONObject().put("code", "1") }
        ClassroomParser.parseIdleSlots(payloads, Campus.WEST, "2026-12-25", 1L)
    }
}