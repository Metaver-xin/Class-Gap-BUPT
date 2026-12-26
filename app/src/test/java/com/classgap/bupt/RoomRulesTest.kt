package com.classgap.bupt

import com.classgap.bupt.data.BeijingTime
import com.classgap.bupt.data.Campus
import com.classgap.bupt.data.Room
import com.classgap.bupt.data.RoomRules
import com.classgap.bupt.data.SlotTimes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class RoomRulesTest {

    private val rooms = listOf(
        Room("教3-301", "教3", "301", 100, setOf(0, 1, 2)),
        Room("教3-302", "教3", "302", 50, setOf(1, 2)),
        Room("教4-401", "教4", "401", 120, setOf(0, 2)),
        Room("主楼-501", "主楼", "501", null, setOf(0, 1, 2)),
        Room("教3-205", "教3", "205", 60, setOf(1)),
    )

    @Test
    fun multiSlotFilterRequiresEverySelectedSlotToBeFree() {
        val result = RoomRules.filterRooms(
            rooms = rooms,
            campus = Campus.WEST,
            selectedSlots = setOf(0, 2),
            building = null,
            minCapacity = null,
            query = "",
            favoritesOnly = false,
            favoriteKeys = emptySet(),
        )
        assertEquals(listOf("教3-301", "教4-401", "主楼-501"), result.map { it.id })
    }

    @Test
    fun emptySlotSelectionShowsRoomsFreeAtAnyTime() {
        val result = RoomRules.filterRooms(
            rooms = rooms,
            campus = Campus.WEST,
            selectedSlots = emptySet(),
            building = null,
            minCapacity = null,
            query = "",
            favoritesOnly = false,
            favoriteKeys = emptySet(),
        )
        assertEquals(5, result.size)
        assertEquals("教3-205", result.first().id)
    }

    @Test
    fun buildingCapacityAndQueryFiltersCombine() {
        val result = RoomRules.filterRooms(
            rooms = rooms,
            campus = Campus.WEST,
            selectedSlots = emptySet(),
            building = "教3",
            minCapacity = 60,
            query = "30",
            favoritesOnly = false,
            favoriteKeys = emptySet(),
        )
        assertEquals(listOf("教3-301"), result.map { it.id })
    }

    @Test
    fun nullCapacityIsExcludedWhenMinimumCapacityIsSet() {
        val withMinimum = RoomRules.filterRooms(
            rooms = rooms,
            campus = Campus.WEST,
            selectedSlots = setOf(0, 1, 2),
            building = null,
            minCapacity = 50,
            query = "",
            favoritesOnly = false,
            favoriteKeys = emptySet(),
        )
        assertFalse(withMinimum.any { it.id == "主楼-501" })
        assertEquals(listOf("教3-301"), withMinimum.map { it.id })

        val withoutMinimum = RoomRules.filterRooms(
            rooms = rooms,
            campus = Campus.WEST,
            selectedSlots = setOf(0, 1, 2),
            building = null,
            minCapacity = null,
            query = "",
            favoritesOnly = false,
            favoriteKeys = emptySet(),
        )
        assertTrue(withoutMinimum.any { it.id == "主楼-501" })
    }

    @Test
    fun queryMatchesBuildingNameAndFavoritesArePinnedAndFilterable() {
        val favoriteKey = RoomRules.favoriteKey("01", "教4-401")
        val allWithFavorite = RoomRules.filterRooms(
            rooms = rooms,
            campus = Campus.WEST,
            selectedSlots = emptySet(),
            building = null,
            minCapacity = null,
            query = "",
            favoritesOnly = false,
            favoriteKeys = setOf(favoriteKey),
        )
        assertEquals("教4-401", allWithFavorite.first().id)

        val favoritesOnly = RoomRules.filterRooms(
            rooms = rooms,
            campus = Campus.WEST,
            selectedSlots = emptySet(),
            building = null,
            minCapacity = null,
            query = "",
            favoritesOnly = true,
            favoriteKeys = setOf(favoriteKey),
        )
        assertEquals(listOf("教4-401"), favoritesOnly.map { it.id })

        val byBuildingName = RoomRules.filterRooms(
            rooms = rooms,
            campus = Campus.WEST,
            selectedSlots = emptySet(),
            building = null,
            minCapacity = null,
            query = "主楼",
            favoritesOnly = false,
            favoriteKeys = emptySet(),
        )
        assertEquals(listOf("主楼-501"), byBuildingName.map { it.id })
    }

    @Test
    fun buildingCountsIgnoreTheSelectedBuildingButKeepOtherFilters() {
        val counts = RoomRules.buildingCounts(
            rooms = rooms,
            campus = Campus.WEST,
            selectedSlots = setOf(1, 2),
            minCapacity = null,
            query = "",
            favoritesOnly = false,
            favoriteKeys = emptySet(),
        )
        assertEquals(2, counts["教3"])
        assertEquals(1, counts["主楼"])
        assertFalse(counts.containsKey("教4"))
    }

    @Test
    fun buildingsInOrderKeepsCampusOrderAndAppendsUnknownBuildings() {
        val customRooms = rooms + Room("新楼-101", "新楼", "101", 40, setOf(0))
        val order = RoomRules.buildingsInOrder(customRooms, Campus.WEST)
        assertEquals(listOf("教3", "教4", "主楼", "新楼"), order)
    }

    @Test
    fun compactSlotFormattingAndLabels() {
        assertEquals("1–3、5、8–9", RoomRules.compactSlotNumbers(setOf(0, 1, 2, 4, 7, 8)))
        assertEquals("无", RoomRules.compactSlotNumbers(emptySet()))
        assertEquals("1–14", RoomRules.compactSlotNumbers(SlotTimes.allIndices))
        assertEquals("任意时段有空", RoomRules.selectedSlotsLabel(emptySet()))
        assertEquals("全天空闲", RoomRules.selectedSlotsLabel(SlotTimes.allIndices))
        assertEquals("第1–2节", RoomRules.selectedSlotsLabel(setOf(0, 1)))
    }

    @Test
    fun defaultSlotSelectionFollowsClock() {
        assertEquals(setOf(0), SlotTimes.defaultSelection(7 * 60))
        assertEquals(setOf(0), SlotTimes.defaultSelection(8 * 60))
        assertEquals(setOf(1), SlotTimes.defaultSelection(8 * 60 + 45))
        assertEquals(setOf(1), SlotTimes.defaultSelection(9 * 60))
        assertEquals(setOf(2), SlotTimes.defaultSelection(9 * 60 + 40))
        assertEquals(setOf(5), SlotTimes.defaultSelection(12 * 60 + 30))
        assertEquals(emptySet<Int>(), SlotTimes.defaultSelection(21 * 60 + 30))
    }

    @Test
    fun beijingTimeHelpersUseAsiaShanghai() {
        val midday = Instant.parse("2026-12-24T07:00:00Z").toEpochMilli()
        assertEquals("2026-12-24", BeijingTime.dateString(midday))
        assertEquals("12月24日 周四 · 下午好", BeijingTime.dateHeadline(midday))
        assertEquals("早上好", BeijingTime.greeting(7))
        assertEquals("夜深了", BeijingTime.greeting(1))

        val afterUtcDayBoundary = Instant.parse("2026-12-24T16:30:00Z").toEpochMilli()
        assertEquals("2026-12-25", BeijingTime.dateString(afterUtcDayBoundary))

        assertEquals("刚刚更新", BeijingTime.updatedLabel(midday - 30_000L, midday))
        assertEquals("5 分钟前更新", BeijingTime.updatedLabel(midday - 300_000L, midday))
        assertEquals("${BeijingTime.clock(midday - 7_200_000L)} 更新", BeijingTime.updatedLabel(midday - 7_200_000L, midday))
    }
}