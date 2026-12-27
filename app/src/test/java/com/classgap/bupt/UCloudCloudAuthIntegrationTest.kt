package com.classgap.bupt

import com.classgap.bupt.data.UCloudAuthClient
import com.classgap.bupt.data.UCloudClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/**
 * 可选的真实教学云认证冒烟测试：仅在设置环境变量 BUPT_CLOUD_TEST_USER / BUPT_CLOUD_TEST_PASS 时运行。
 * 验证原生 CAS 登录 → ticket 换 token → 401 自动用 refresh_token 续期并重试 → 课程列表可用。
 * 源码与日志中不保存账号、密码或 token。
 */
class UCloudCloudAuthIntegrationTest {

    @Test
    fun liveNativeLoginRefreshAndFetchCourses() {
        val user = System.getenv("BUPT_CLOUD_TEST_USER")
        val password = System.getenv("BUPT_CLOUD_TEST_PASS")
        assumeTrue(
            "Skipped live cloud auth test: set BUPT_CLOUD_TEST_USER and BUPT_CLOUD_TEST_PASS",
            !user.isNullOrBlank() && !password.isNullOrBlank(),
        )
        val auth = UCloudAuthClient()
        val start = System.nanoTime()
        val session = auth.login(user!!, password!!)
        val loginMs = (System.nanoTime() - start) / 1_000_000
        assertTrue(session.accessToken.isNotBlank())
        assertTrue(session.refreshToken.isNotBlank())
        assertTrue(session.identity.contains(":"))
        assertTrue(session.expiresAtMillis > System.currentTimeMillis() + 60_000L)
        println("[live-cloud] native CAS login ${loginMs}ms, courses will be fetched next")

        // 1) 用故意失效的 access_token + 很晚的过期时间，强制服务端返回 401 后自动 refresh 并重试。
        val refreshCalls = AtomicInteger(0)
        val updated = mutableListOf<Map<String, String>>()
        val invalidAccess = "invalid.${System.currentTimeMillis()}.token"
        val client = UCloudClient(
            cookies = mapOf(
                UCloudClient.TOKEN_KEY to invalidAccess,
                UCloudClient.REFRESH_KEY to session.refreshToken,
                UCloudClient.IDENTITY_KEY to session.identity,
                UCloudClient.EXPIRES_KEY to (System.currentTimeMillis() + 3_600_000L).toString(),
            ),
            authRefresher = {
                refreshCalls.incrementAndGet()
                val refreshed = auth.refresh(session.refreshToken)
                    ?: error("refresh_token 续期失败")
                UCloudClient.canonicalizeCookies(
                    mapOf(
                        UCloudClient.TOKEN_KEY to refreshed.accessToken,
                        UCloudClient.REFRESH_KEY to refreshed.refreshToken,
                        UCloudClient.IDENTITY_KEY to refreshed.identity,
                        UCloudClient.EXPIRES_KEY to refreshed.expiresAtMillis.toString(),
                    ),
                )
            },
            onSessionUpdated = { updated += it },
        )
        val info = client.fetchUser()
        assertTrue(info.id.isNotBlank())
        assertEquals(1, refreshCalls.get())
        assertEquals(1, updated.size)
        assertNotEquals(invalidAccess, client.token)
        val courses = client.fetchCurrentCourses()
        assertTrue("应能读取教学云课程列表", courses.isNotEmpty())
        println("[live-cloud] 401 auto-refresh ok, courses=${courses.size}")

        // 2) 再用已过期的 expires-at 客户端验证请求前主动续期。
        val refreshedCookies = updated.first()
        val proactiveRefreshCalls = AtomicInteger(0)
        val proactiveClient = UCloudClient(
            cookies = refreshedCookies + (UCloudClient.EXPIRES_KEY to "0"),
            authRefresher = {
                proactiveRefreshCalls.incrementAndGet()
                val refreshed = auth.refresh(
                    refreshedCookies[UCloudClient.REFRESH_KEY].orEmpty(),
                ) ?: error("主动续期失败")
                UCloudClient.canonicalizeCookies(
                    mapOf(
                        UCloudClient.TOKEN_KEY to refreshed.accessToken,
                        UCloudClient.REFRESH_KEY to refreshed.refreshToken,
                        UCloudClient.IDENTITY_KEY to refreshed.identity,
                        UCloudClient.EXPIRES_KEY to refreshed.expiresAtMillis.toString(),
                    ),
                )
            },
        )
        val info2 = proactiveClient.fetchUser()
        assertTrue(info2.id.isNotBlank())
        assertEquals(1, proactiveRefreshCalls.get())
        assertNotEquals(refreshedCookies[UCloudClient.TOKEN_KEY], proactiveClient.token)
        println("[live-cloud] proactive refresh ok")
    }
}