package com.classgap.bupt

import com.classgap.bupt.data.BeijingTime
import com.classgap.bupt.data.BuptApiClient
import com.classgap.bupt.data.Campus
import com.classgap.bupt.data.ClassroomParser
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 可选的真实接口冒烟测试：仅在设置环境变量 BUPT_TEST_USER / BUPT_TEST_PASS 时运行，
 * 用于验证生产网络客户端与响应解析对当前教务接口仍然有效。源码中不保存任何账号或 token。
 */
class BuptApiIntegrationTest {

    @Test
    fun liveFastFetchBothCampuses() {
        val user = System.getenv("BUPT_TEST_USER")
        val password = System.getenv("BUPT_TEST_PASS")
        assumeTrue(
            "Skipped live test: set BUPT_TEST_USER and BUPT_TEST_PASS",
            !user.isNullOrBlank() && !password.isNullOrBlank(),
        )

        val api = BuptApiClient()
        val loginStart = System.nanoTime()
        val token = api.login(user!!, password!!)
        val loginMs = (System.nanoTime() - loginStart) / 1_000_000
        assertTrue(token.isNotBlank())
        println("[live] login ${loginMs}ms")

        val date = BeijingTime.dateString()
        for (campus in Campus.entries) {
            val fetchStart = System.nanoTime()
            val pool = Executors.newFixedThreadPool(6)
            try {
                val futures = (0 until 14).map { index ->
                    val nodeId = (index + 1).toString().padStart(2, '0')
                    pool.submit<JSONObject> {
                        api.fetchIdleClassroomSlot(token, campus.id, date, nodeId)
                    }
                }
                val payloads = futures.mapIndexed { index, future ->
                    index to future.get(20, TimeUnit.SECONDS)
                }.toMap()
                val fetchMs = (System.nanoTime() - fetchStart) / 1_000_000
                val parsed = ClassroomParser.parseIdleSlots(
                    payloads = payloads,
                    campus = campus,
                    date = date,
                    fetchedAt = System.currentTimeMillis(),
                )
                println(
                    "[live] campus=${campus.id} rooms=${parsed.rooms.size} " +
                        "fetch14=${fetchMs}ms total=${loginMs + fetchMs}ms",
                )
                assertTrue("${campus.displayName} 应返回空教室", parsed.rooms.isNotEmpty())
                assertTrue(parsed.rooms.all { it.availableSlots.isNotEmpty() })
                assertTrue(parsed.rooms.all { room -> room.availableSlots.all { it in 0..13 } })
                assertTrue("${campus.displayName} 14 节并发查询应在 10 秒内完成", fetchMs < 10_000)
            } finally {
                pool.shutdownNow()
            }
        }
    }

    @Test
    fun liveCurriculumFetchAndSwitchWeek() {
        val user = System.getenv("BUPT_TEST_USER")
        val password = System.getenv("BUPT_TEST_PASS")
        assumeTrue(
            "Skipped live test: set BUPT_TEST_USER and BUPT_TEST_PASS",
            !user.isNullOrBlank() && !password.isNullOrBlank(),
        )

        val api = BuptApiClient()
        val token = api.login(user!!, password!!)
        val start = System.nanoTime()
        val modeId = api.fetchDefaultTimeMode(token)
        val weeks = api.fetchTeachingWeeks(token)
        val current = api.fetchCurriculum(token, "", modeId)
        val currentMs = (System.nanoTime() - start) / 1_000_000
        println(
            "[live] curriculum mode=$modeId weeks=${weeks.firstOrNull()}..${weeks.lastOrNull()} " +
                "currentWeek=${current.week} courses=${current.courses.size} ${currentMs}ms",
        )
        assertTrue(modeId.isNotBlank())
        assertTrue("应返回教学周", weeks.isNotEmpty())
        assertEquals(7, current.days.size)
        assertTrue(current.week in 1..current.maxWeek)

        val targetWeek = when {
            weeks.contains(current.week + 1) -> current.week + 1
            weeks.contains(current.week - 1) -> current.week - 1
            else -> current.week
        }
        val switched = api.fetchCurriculum(token, targetWeek.toString(), modeId)
        assertEquals("请求周次应覆盖服务端当前周", targetWeek, switched.week)
        assertEquals(current.currentWeek, switched.currentWeek)
        assertEquals(7, switched.days.size)
        println(
            "[live] curriculum week=$targetWeek courses=${switched.courses.size} " +
                "days=${switched.days.first().date}..${switched.days.last().date}",
        )
        assertTrue(switched.courses.all { it.periods.isNotEmpty() && it.roomKey != null })
    }
}