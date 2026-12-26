package com.classgap.bupt.data

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class ApiException(
    message: String,
    val isAuthError: Boolean = false,
    val isNetworkError: Boolean = false,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * 北邮移动教务（学生端）客户端。
 * 只访问 jwglweixin.bupt.edu.cn 官方 HTTPS 接口，不记录、不打印任何凭据或 token。
 */
class BuptApiClient(
    private val origin: String = DEFAULT_ORIGIN,
) {
    fun login(userNo: String, password: String): String {
        val account = userNo.trim()
        if (account.isEmpty() || password.isEmpty()) {
            throw ApiException("请输入学号和密码。", isAuthError = true)
        }
        val body = buildString {
            append("userNo=").append(URLEncoder.encode(account, "UTF-8"))
            append("&pwd=").append(URLEncoder.encode(password, "UTF-8"))
        }
        val payload = requestJson(
            path = "/bjyddx/login",
            method = "POST",
            referer = "$origin/sjd/#/login",
            token = null,
            contentType = "application/x-www-form-urlencoded; charset=UTF-8",
            body = body,
            label = "登录",
        )
        val code = payload.opt("code")?.toString().orEmpty()
        if (code != "1") {
            val serverMessage = firstMessage(payload)
            val authError = code == "401" || looksLikeCredentialError(serverMessage)
            throw ApiException(
                message = if (authError) {
                    "账号或密码不正确，请重新输入。"
                } else {
                    serverMessage.ifBlank { "登录失败，请检查账号和密码后重试。" }
                },
                isAuthError = authError,
            )
        }
        val token = payload.optJSONObject("data")?.optString("token")?.trim().orEmpty()
        if (token.isEmpty()) {
            throw ApiException("教务系统登录成功但未返回会话凭证，请稍后重试。")
        }
        return token
    }

    /** 取移动教务默认节次模式 id（kbjcmsid），随课表请求一起发送。 */
    fun fetchDefaultTimeMode(token: String): String {
        if (token.isBlank()) throw ApiException("登录已过期，请重新登录。", isAuthError = true)
        val payload = requestJson(
            path = "/bjyddx/Get_sjkbms",
            method = "POST",
            referer = "$origin/sjd/",
            token = token,
            contentType = null,
            body = null,
            label = "节次模式",
        )
        requireSuccess(payload, "节次模式")
        val array = payload.optJSONArray("data") ?: throw ApiException("未获取到节次模式")
        val modes = mutableListOf<Triple<String, String, String>>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            modes += Triple(
                obj.optString("mrms").trim(),
                obj.optString("kbjcmsmc").trim(),
                obj.optString("kbjcmsid").trim(),
            )
        }
        val chosen = modes.firstOrNull { it.first == "1" }
            ?: modes.firstOrNull { it.second.contains("默认") }
            ?: modes.firstOrNull { it.third.isNotEmpty() }
        return chosen?.third?.takeIf { it.isNotBlank() }
            ?: throw ApiException("未找到可用的节次模式")
    }

    /** 取可查询的教学周列表（接口可能包含 0 周，过滤后按升序返回）。 */
    fun fetchTeachingWeeks(token: String): List<Int> {
        if (token.isBlank()) throw ApiException("登录已过期，请重新登录。", isAuthError = true)
        val payload = requestJson(
            path = "/bjyddx/teachingWeek",
            method = "POST",
            referer = "$origin/sjd/",
            token = token,
            contentType = null,
            body = null,
            label = "教学周",
        )
        requireSuccess(payload, "教学周")
        val array = payload.optJSONArray("data") ?: return (1..22).toList()
        val weeks = mutableListOf<Int>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val week = obj.optString("week").toIntOrNull() ?: continue
            if (week >= 1) weeks += week
        }
        return weeks.distinct().sorted().ifEmpty { (1..22).toList() }
    }

    /** week 传 "" 表示当前周；返回的 Curriculum.week 已按请求周次归一化。 */
    fun fetchCurriculum(token: String, week: String, kbjcmsid: String): Curriculum {
        if (token.isBlank()) throw ApiException("登录已过期，请重新登录。", isAuthError = true)
        val path = "/bjyddx/student/curriculum?week=" + URLEncoder.encode(week, "UTF-8") +
            "&kbjcmsid=" + URLEncoder.encode(kbjcmsid, "UTF-8")
        val payload = requestJson(
            path = path,
            method = "POST",
            referer = "$origin/sjd/",
            token = token,
            contentType = null,
            body = null,
            label = "个人课表",
        )
        requireSuccess(payload, "个人课表")
        return CurriculumParser.parse(payload, week)
    }

    private fun requireSuccess(payload: JSONObject, label: String) {
        val code = payload.opt("code")?.toString().orEmpty()
        if (code == "1") return
        val serverMessage = firstMessage(payload)
        val authError = code == "401" || looksLikeSessionError(serverMessage)
        if (authError) {
            throw ApiException("登录状态已过期，请重新登录。", isAuthError = true)
        }
        throw ApiException(serverMessage.ifBlank { "${label}获取失败，请稍后重试。" })
    }

    /**
     * 快速空闲教室接口（单节次）。官方 `jslx=05` 表示多媒体教室，返回字段中的
     * `classroomname` 才是展示用教室名，`classroomnumber` 是数据库编号。
     */
    fun fetchIdleClassroomSlot(
        token: String,
        campusId: String,
        date: String,
        nodeId: String,
    ): JSONObject {
        if (token.isBlank()) throw ApiException("登录已过期，请重新登录。", isAuthError = true)
        val path = buildString {
            append("/bjyddx/student/getIdleClassroom?date=")
            append(URLEncoder.encode(date, "UTF-8"))
            append("&nodeId=").append(URLEncoder.encode(nodeId, "UTF-8"))
            append("&buildingId=&campusId=").append(URLEncoder.encode(campusId, "UTF-8"))
            append("&jslx=05")
        }
        val payload = requestJson(
            path = path,
            method = "GET",
            referer = "$origin/sjd/",
            token = token,
            contentType = null,
            body = null,
            label = "空教室数据",
        )
        val code = payload.opt("code")?.toString().orEmpty()
        if (code != "1") {
            val serverMessage = firstMessage(payload)
            val authError = code == "401" || looksLikeSessionError(serverMessage)
            if (authError) {
                throw ApiException("登录状态已过期，请重新登录。", isAuthError = true)
            }
            if (serverMessage.contains("未查询到") || serverMessage.contains("暂无空闲")) {
                return payload
            }
            throw ApiException(serverMessage.ifBlank { "空教室数据获取失败，请稍后重试。" })
        }
        return payload
    }

    private fun requestJson(
        path: String,
        method: String,
        referer: String,
        token: String?,
        contentType: String?,
        body: String?,
        label: String,
    ): JSONObject {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(origin + path).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 10_000
                readTimeout = 15_000
                instanceFollowRedirects = false
                useCaches = false
                setRequestProperty("Accept", "application/json, text/plain, */*")
                setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")
                setRequestProperty("Origin", origin)
                setRequestProperty("Referer", referer)
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36",
                )
                if (token != null) setRequestProperty("token", token)
                if (contentType != null) setRequestProperty("Content-Type", contentType)
                if (body != null) {
                    doOutput = true
                    outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
                }
            }

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (status == 401) {
                throw ApiException("登录状态已过期，请重新登录。", isAuthError = true)
            }
            if (status !in 200..299) {
                val parsed = runCatching { JSONObject(text) }.getOrNull()
                val serverMessage = parsed?.let { firstMessage(it) }.orEmpty()
                throw ApiException(
                    serverMessage.ifBlank { "${label}获取失败（HTTP $status），请稍后重试。" },
                    isNetworkError = status >= 500,
                )
            }

            val payload = try {
                JSONObject(text)
            } catch (error: Exception) {
                throw ApiException("${label}返回了无法识别的数据，请稍后重试。", cause = error)
            }
            return payload
        } catch (error: ApiException) {
            throw error
        } catch (error: SocketTimeoutException) {
            runCatching { connection?.disconnect() }
            throw ApiException(
                "连接教务系统超时，请检查网络后重试。",
                isNetworkError = true,
                cause = error,
            )
        } catch (error: IOException) {
            runCatching { connection?.disconnect() }
            throw ApiException(
                "无法连接教务系统，请检查网络后重试。",
                isNetworkError = true,
                cause = error,
            )
        }
        // 成功读取完响应后不调用 disconnect()，让 HttpURLConnection 的连接池复用 TLS 连接，
        // 14 个节次的并发请求可以复用少量握手好的连接，明显降低整体耗时。
    }

    private fun firstMessage(payload: JSONObject): String =
        payload.optString("Msg").ifBlank { payload.optString("msg") }.trim()

    private fun looksLikeCredentialError(message: String): Boolean =
        Regex("密码|账号|用户|学号|credential|password|user", RegexOption.IGNORE_CASE)
            .containsMatchIn(message)

    private fun looksLikeSessionError(message: String): Boolean =
        Regex(
            "token\\s*(?:已?失效|已?过期|expired|invalid)|未登录|请重新登录|(?:登录|认证)(?:状态)?已?(?:失效|过期|超时)",
            RegexOption.IGNORE_CASE,
        ).containsMatchIn(message)

    companion object {
        const val DEFAULT_ORIGIN = "https://jwglweixin.bupt.edu.cn"
    }
}