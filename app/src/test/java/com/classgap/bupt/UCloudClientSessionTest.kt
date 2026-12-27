package com.classgap.bupt

import com.classgap.bupt.data.CloudAuthException
import com.classgap.bupt.data.UCloudClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class UCloudClientSessionTest {

    private var server: MiniHttpServer? = null

    @After
    fun tearDown() {
        server?.close()
    }

    @Test
    fun refreshesOnUnauthorizedAndRetriesOnce() {
        val calls = AtomicInteger(0)
        val seenTokens = mutableListOf<String>()
        val srv = startServer { token ->
            calls.incrementAndGet()
            seenTokens += token
            if (token == "new-token") {
                200 to """{"code":200,"success":true,"data":{"id":"u1","realName":"测试","account":"20250001"}}"""
            } else {
                401 to """{"code":401,"success":false,"msg":"token失效"}"""
            }
        }
        val saved = mutableListOf<Map<String, String>>()
        val refresherCalls = AtomicInteger(0)
        val client = UCloudClient(
            cookies = mapOf(
                UCloudClient.TOKEN_KEY to "old-token",
                UCloudClient.REFRESH_KEY to "refresh-1",
                UCloudClient.EXPIRES_KEY to (System.currentTimeMillis() + 3_600_000L).toString(),
            ),
            baseUrl = "http://127.0.0.1:${srv.port}",
            authRefresher = {
                refresherCalls.incrementAndGet()
                mapOf(
                    UCloudClient.TOKEN_KEY to "new-token",
                    UCloudClient.REFRESH_KEY to "refresh-2",
                    UCloudClient.EXPIRES_KEY to (System.currentTimeMillis() + 7_000_000L).toString(),
                )
            },
            onSessionUpdated = { saved += it },
        )
        val user = client.fetchUser()
        assertEquals("测试", user.name)
        assertEquals(2, calls.get())
        assertEquals(listOf("old-token", "new-token"), seenTokens)
        assertEquals(1, refresherCalls.get())
        assertEquals(1, saved.size)
        assertEquals("new-token", saved[0][UCloudClient.TOKEN_KEY])
        assertEquals("new-token", client.token)
    }

    @Test
    fun proactiveRefreshUsesRefreshTokenBeforeRequestWhenExpiring() {
        val seenTokens = mutableListOf<String>()
        val srv = startServer { token ->
            seenTokens += token
            200 to """{"code":200,"success":true,"data":{"id":"u2","realName":"用户","account":"20250002"}}"""
        }
        val refresherCalls = AtomicInteger(0)
        val client = UCloudClient(
            cookies = mapOf(
                UCloudClient.TOKEN_KEY to "expiring-token",
                UCloudClient.REFRESH_KEY to "refresh-1",
                UCloudClient.EXPIRES_KEY to (System.currentTimeMillis() + 30_000L).toString(),
            ),
            baseUrl = "http://127.0.0.1:${srv.port}",
            authRefresher = {
                refresherCalls.incrementAndGet()
                mapOf(
                    UCloudClient.TOKEN_KEY to "fresh-token",
                    UCloudClient.REFRESH_KEY to "refresh-2",
                    UCloudClient.EXPIRES_KEY to (System.currentTimeMillis() + 7_000_000L).toString(),
                )
            },
        )
        val user = client.fetchUser()
        assertEquals("用户", user.name)
        assertEquals(1, refresherCalls.get())
        assertEquals(listOf("fresh-token"), seenTokens)
    }

    @Test
    fun reusesConcurrentRefreshedTokenWithoutDuplicateRefresh() {
        val srv = startServer { token ->
            if (token == "new-token") {
                200 to """{"code":200,"success":true,"data":{"id":"u3","realName":"并发","account":"20250003"}}"""
            } else {
                401 to """{"code":401,"success":false,"msg":"token失效"}"""
            }
        }
        val refreshGate = CountDownLatch(1)
        val refresherCalls = AtomicInteger(0)
        val client = UCloudClient(
            cookies = mapOf(
                UCloudClient.TOKEN_KEY to "old-token",
                UCloudClient.REFRESH_KEY to "refresh-1",
                UCloudClient.EXPIRES_KEY to (System.currentTimeMillis() + 3_600_000L).toString(),
            ),
            baseUrl = "http://127.0.0.1:${srv.port}",
            authRefresher = {
                refresherCalls.incrementAndGet()
                refreshGate.await()
                Thread.sleep(150)
                mutableMapOf(
                    UCloudClient.TOKEN_KEY to "new-token",
                    UCloudClient.REFRESH_KEY to "refresh-2",
                    UCloudClient.EXPIRES_KEY to (System.currentTimeMillis() + 7_000_000L).toString(),
                )
            },
        )
        refreshGate.countDown()
        val pool = Executors.newFixedThreadPool(4)
        try {
            val futures = (1..4).map {
                CompletableFuture.supplyAsync({ client.fetchUser() }, pool)
            }
            val users = futures.map { it.get(5, TimeUnit.SECONDS) }
            assertEquals(4, users.size)
            assertTrue(users.all { it.name == "并发" })
        } finally {
            pool.shutdownNow()
        }
        assertEquals(1, refresherCalls.get())
    }

    @Test
    fun throwsAuthExceptionWhenRefreshFailsSoCallerCanPromptLogin() {
        val srv = startServer { _ ->
            401 to """{"code":401,"success":false,"msg":"token失效"}"""
        }
        val client = UCloudClient(
            cookies = mapOf(
                UCloudClient.TOKEN_KEY to "old-token",
                UCloudClient.REFRESH_KEY to "refresh-1",
                UCloudClient.EXPIRES_KEY to (System.currentTimeMillis() + 3_600_000L).toString(),
            ),
            baseUrl = "http://127.0.0.1:${srv.port}",
            authRefresher = { null },
        )
        val error = runCatching { client.fetchUser() }.exceptionOrNull()
        assertNotNull(error)
        assertTrue(error is CloudAuthException)
    }

    private fun startServer(handler: (String) -> Pair<Int, String>): MiniHttpServer {
        return MiniHttpServer(handler).also { server = it }
    }

    /** 避免依赖 jdk.httpserver 模块的最小本地 HTTP 服务，仅用于单元测试。 */
    private class MiniHttpServer(private val handler: (String) -> Pair<Int, String>) {
        private val serverSocket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        @Volatile
        private var running = true
        val port: Int get() = serverSocket.localPort

        init {
            Thread {
                while (running) {
                    val socket = try {
                        serverSocket.accept()
                    } catch (_: Exception) {
                        if (!running) break else continue
                    }
                    Thread { handle(socket) }.apply { isDaemon = true; start() }
                }
            }.apply {
                isDaemon = true
                name = "test-mini-http"
                start()
            }
        }

        private fun handle(socket: Socket) {
            socket.use { s ->
                s.soTimeout = 5_000
                val input = BufferedInputStream(s.getInputStream())
                val out = s.getOutputStream()
                val requestLine = readLine(input) ?: return
                val headers = HashMap<String, String>()
                while (true) {
                    val line = readLine(input) ?: break
                    if (line.isEmpty()) break
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        headers[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
                    }
                }
                val length = headers["content-length"]?.toIntOrNull() ?: 0
                if (length > 0) {
                    var remaining = length
                    val buffer = ByteArray(4096)
                    while (remaining > 0) {
                        val read = input.read(buffer, 0, minOf(buffer.size, remaining))
                        if (read <= 0) break
                        remaining -= read
                    }
                }
                val token = headers["blade-auth"].orEmpty()
                val (code, body) = try {
                    handler(token)
                } catch (_: Exception) {
                    500 to """{"code":500,"success":false,"msg":"test handler error"}"""
                }
                val bytes = body.toByteArray(StandardCharsets.UTF_8)
                val status = when (code) {
                    200 -> "OK"
                    401 -> "Unauthorized"
                    403 -> "Forbidden"
                    else -> "Error"
                }
                val head = "HTTP/1.1 $code $status\r\n" +
                    "Content-Type: application/json;charset=UTF-8\r\n" +
                    "Content-Length: ${bytes.size}\r\n" +
                    "Connection: close\r\n\r\n"
                out.write(head.toByteArray(StandardCharsets.US_ASCII))
                out.write(bytes)
                out.flush()
            }
        }

        private fun readLine(input: BufferedInputStream): String? {
            val buffer = ByteArrayOutputStream()
            while (true) {
                val b = input.read()
                if (b == -1) {
                    return if (buffer.size() == 0) null else String(buffer.toByteArray(), StandardCharsets.UTF_8)
                }
                if (b == '\n'.code) {
                    val bytes = buffer.toByteArray()
                    val length = if (bytes.isNotEmpty() && bytes.last() == '\r'.code.toByte()) {
                        bytes.size - 1
                    } else {
                        bytes.size
                    }
                    return String(bytes, 0, length, StandardCharsets.UTF_8)
                }
                buffer.write(b)
            }
        }

        fun close() {
            running = false
            runCatching { serverSocket.close() }
        }
    }
}