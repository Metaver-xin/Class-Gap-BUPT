package com.classgap.bupt

import com.classgap.bupt.data.RoomNames
import org.junit.Assert.assertEquals
import org.junit.Test

class RoomNamesTest {

    @Test
    fun matchesShaheRoomWrittenTwoWays() {
        val roomKey = RoomNames.compact("教学实验综合楼N-403")
        assertEquals("教学实验综合楼N403", roomKey)
        assertEquals(roomKey, RoomNames.courseRoomKey("教学实验综合楼-N403", "教学实验综合楼"))
        assertEquals(roomKey, RoomNames.courseRoomKey("N403", "教学实验综合楼"))
        assertEquals(roomKey, RoomNames.courseRoomKey("N-403", "教学实验综合楼"))
        assertEquals(roomKey, RoomNames.roomKey("教学实验综合楼N", "403"))
    }

    @Test
    fun matchesMainBuildingWrittenTwoWays() {
        assertEquals("主楼101", RoomNames.compact("未来学习大楼-101"))
        assertEquals("主楼101", RoomNames.courseRoomKey("未来学习大楼-101", ""))
        assertEquals("主楼101", RoomNames.courseRoomKey("主楼-101", "主楼"))
        assertEquals("主楼101", RoomNames.courseRoomKey("101", "主楼"))
        assertEquals("主楼101", RoomNames.roomKey("主楼", "101"))
    }

    @Test
    fun addsTeachingBuildingPrefixForShortRoomName() {
        assertEquals("教2435", RoomNames.courseRoomKey("2-435", "教二楼"))
        assertEquals("教2435", RoomNames.courseRoomKey("教2-435", "教二楼"))
        assertEquals("教2435", RoomNames.roomKey("教2", "435"))
        assertEquals("教3417", RoomNames.courseRoomKey("3-417", "教三楼"))
        assertEquals("教4414", RoomNames.courseRoomKey("4-414", "教四楼"))
        assertEquals("智慧教学楼105", RoomNames.courseRoomKey("智慧教学楼-105", "智慧教学楼"))
        assertEquals("智慧教学楼105", RoomNames.courseRoomKey("105", "智慧教学楼"))
        assertEquals("智慧教学楼105", RoomNames.roomKey("智慧教学楼", "105"))
    }

    @Test
    fun extractsShortRoomNameFromDisplayName() {
        assertEquals("N403", RoomNames.shortRoomName("教学实验综合楼-N403"))
        assertEquals("105", RoomNames.shortRoomName("智慧教学楼-105"))
        assertEquals("435", RoomNames.shortRoomName("教2-435"))
    }
}