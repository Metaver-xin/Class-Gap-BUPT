package com.classgap.bupt.data

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** 教学云保存的账号密码被 CAS 明确拒绝。 */
class CloudPasswordRejectedException(
    message: String = "教学云账号或密码错误，请重新登录。",
) : Exception(message)

/** 原生登录被验证码/风控拦截，需要用户走一次可见 WebView 登录。 */
class CloudManualLoginRequiredException(message: String) : Exception(message)

data class CloudSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMillis: Long,
    val identity: String,
    val account: String,
    val realName: String,
) {
    val valid: Boolean get() = accessToken.isNotBlank()
}

/**
 * 北邮统一身份认证（CAS）→ 教学云 OAuth 原生客户端。
 *
 * 账号密码只在内存中拼成 CAS 登录表单提交给 auth.bupt.edu.cn，不写日志、不落盘；
 * 需要持久化时由 ViewModel 交给 SecureCredentialsStore 加密保存。
 */
class UCloudAuthClient(
    private val casLoginUrl: String = DEFAULT_CAS_LOGIN_URL,
    private val apiBase: String = UCloudClient.DEFAULT_BASE,
) {
    /** 用账号密码完成 CAS 登录并换取教学云 access_token / refresh_token。 */
    fun login(username: String, password: String): CloudSession {
        val user = username.trim()
        val pass = password.trim()
        if (user.isBlank() || pass.isBlank()) {
            throw CloudPasswordRejectedException("请输入教学云账号和密码。")
        }
        val page = getCasPage()
        val execution = extractExecution(page.body)
            ?: throw CloudManualLoginRequiredException("统一身份认证页面结构已变化，请使用网页登录。")
        val post = postCasLogin(
            cookies = page.cookies,
            username = user,
            password = pass,
            execution = execution,
        )
        if (post.code in 301..303 || post.code == 307 || post.code == 308) {
            val ticket = extractTicket(post.location)
                ?: throw CloudManualLoginRequiredException("统一身份认证未返回登录票据，请使用网页登录。")
            return exchangeTicket(ticket)
        }
        val errorText = extractErrorMessage(post.body.orEmpty())
        if (isCaptchaError(errorText)) {
            throw CloudManualLoginRequiredException("统一身份认证需要验证码，请使用网页登录一次。")
        }
        if (post.code == 401 || isCredentialError(errorText)) {
            throw CloudPasswordRejectedException()
        }
        if (isCaptchaRequired(post.body.orEmpty())) {
            throw CloudManualLoginRequiredException("统一身份认证需要验证码，请使用网页登录一次。")
        }
        throw CloudAuthException("统一身份认证登录失败（HTTP ${post.code}），请稍后重试。")
    }

    /** 用 refresh_token 续期；失败返回 null，由调用方决定是否用账号密码重新登录。 */
    fun refresh(refreshToken: String): CloudSession? {
        val token = refreshToken.trim()
        if (token.isBlank()) return null
        return try {
            val result = postForm(
                url = "$apiBase/ykt-basics/oauth/token",
                body = "grant_type=refresh_token&refresh_token=${encode(token)}",
                headers = mapOf(
                    "Authorization" to PORTAL_BASIC_AUTH,
                    "Tenant-Id" to TENANT_ID,
                ),
                readTimeoutMs = 15_000,
            )
            if (result.code !in 200..299) return null
            parseSession(result.body.orEmpty())
        } catch (_: Exception) {
            null
        }
    }

    private fun exchangeTicket(ticket: String): CloudSession {
        val result = postForm(
            url = "$apiBase/ykt-basics/oauth/token",
            body = "ticket=${encode(ticket)}&grant_type=third",
            headers = mapOf(
                "Authorization" to PORTAL_BASIC_AUTH,
                "Tenant-Id" to TENANT_ID,
            ),
            readTimeoutMs = 18_000,
        )
        if (result.code !in 200..299) {
            throw CloudAuthException("教学云登录票据兑换失败（HTTP ${result.code}），请重新登录。")
        }
        return parseSession(result.body.orEmpty())
            ?: throw CloudAuthException("教学云返回的登录凭证异常，请重新登录。")
    }

    private fun getCasPage(): CasPage {
        val connection = (URL(casLoginUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 20_000
            useCaches = false
            instanceFollowRedirects = false
            setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw CloudAuthException("无法连接北邮统一身份认证（HTTP $code），请稍后重试。")
            }
            val jar = LinkedHashMap<String, String>()
            for ((name, values) in connection.headerFields) {
                if (name?.equals("Set-Cookie", ignoreCase = true) != true) continue
                jar.putAll(parseSetCookies(values))
            }
            return CasPage(body = body, cookies = jar)
        } catch (error: SocketTimeoutException) {
            throw CloudAuthException("连接统一身份认证超时，请检查网络后重试。")
        } catch (error: IOException) {
            throw CloudAuthException("无法连接北邮统一身份认证，请检查网络后重试。")
        } finally {
            connection.disconnect()
        }
    }

    private fun postCasLogin(
        cookies: Map<String, String>,
        username: String,
        password: String,
        execution: String,
    ): HttpResponse {
        val form = buildString {
            append("username=").append(encode(username))
            append("&password=").append(encode(password))
            append("&type=username_password")
            append("&execution=").append(encode(execution))
            append("&_eventId=submit")
            append("&submit=LOGIN")
        }
        val headers = LinkedHashMap<String, String>()
        headers["Origin"] = "https://auth.bupt.edu.cn"
        headers["Referer"] = casLoginUrl
        if (cookies.isNotEmpty()) {
            headers["Cookie"] = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
        }
        return postForm(
            url = casLoginUrl,
            body = form,
            headers = headers,
            readTimeoutMs = 20_000,
        )
    }

    private fun postForm(
        url: String,
        body: String,
        headers: Map<String, String>,
        readTimeoutMs: Int,
    ): HttpResponse {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            this.readTimeout = readTimeoutMs
            useCaches = false
            instanceFollowRedirects = false
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            setRequestProperty("Accept", "application/json, text/html, */*")
            setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")
            setRequestProperty("User-Agent", USER_AGENT)
            for ((key, value) in headers) setRequestProperty(key, value)
            setFixedLengthStreamingMode(bytes.size)
        }
        try {
            connection.outputStream.use { it.write(bytes) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }
            return HttpResponse(
                code = code,
                body = text,
                location = connection.getHeaderField("Location"),
            )
        } catch (error: SocketTimeoutException) {
            throw CloudAuthException("请求北邮认证服务超时，请检查网络后重试。")
        } catch (error: IOException) {
            throw CloudAuthException("无法连接北邮认证服务，请检查网络后重试。")
        } finally {
            connection.disconnect()
        }
    }

    private fun parseSession(raw: String): CloudSession? {
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val access = obj.optString("access_token").trim()
        if (access.isBlank()) return null
        val refresh = obj.optString("refresh_token").trim()
        val expiresIn = obj.optLong("expires_in", 0L).takeIf { it > 0L } ?: 7200L
        val now = System.currentTimeMillis()
        val jwtExpiry = jwtExpiryMillis(access)
        val expiresAt = if (jwtExpiry != null) {
            minOf(now + expiresIn * 1000L, jwtExpiry)
        } else {
            now + expiresIn * 1000L
        }
        val role = obj.optString("currentRole").trim().ifBlank { "JS005" }
        val dept = obj.optString("managementDept").trim()
            .ifBlank { obj.optString("belongDept").trim() }
        val identity = if (dept.isNotBlank()) "$role:$dept" else "JS005:undefined"
        return CloudSession(
            accessToken = access,
            refreshToken = refresh,
            expiresAtMillis = expiresAt,
            identity = identity,
            account = obj.optString("account").ifBlank { obj.optString("user_name") }.trim(),
            realName = obj.optString("real_name").trim(),
        )
    }

    private data class CasPage(
        val body: String,
        val cookies: Map<String, String>,
    )

    private data class HttpResponse(
        val code: Int,
        val body: String?,
        val location: String?,
    )

    companion object {
        const val DEFAULT_CAS_LOGIN_URL =
            "https://auth.bupt.edu.cn/authserver/login?service=https://ucloud.bupt.edu.cn"
        // 教学云网页端 OAuth 公共客户端（来自官方前端 JS），只用于换取 token。
        const val PORTAL_BASIC_AUTH = "Basic cG9ydGFsOnBvcnRhbF9zZWNyZXQ="
        const val TENANT_ID = "000000"

        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0"

        private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

        internal fun parseSetCookies(values: List<String>): Map<String, String> {
            val jar = LinkedHashMap<String, String>()
            for (raw in values) {
                val pair = raw.substringBefore(';').trim()
                val eq = pair.indexOf('=')
                if (eq <= 0) continue
                val name = pair.substring(0, eq).trim()
                val value = pair.substring(eq + 1).trim()
                if (name.isNotBlank() && value.isNotBlank()) jar[name] = value
            }
            return jar
        }

        /** 从 CAS 登录页提取隐藏字段 execution。 */
        internal fun extractExecution(html: String): String? {
            if (html.isBlank()) return null
            val patterns = listOf(
                Regex(
                    """<input[^>]*name=["']execution["'][^>]*value=["']([^"']+)["']""",
                    RegexOption.IGNORE_CASE,
                ),
                Regex(
                    """<input[^>]*value=["']([^"']+)["'][^>]*name=["']execution["']""",
                    RegexOption.IGNORE_CASE,
                ),
            )
            for (pattern in patterns) {
                val match = pattern.find(html) ?: continue
                val value = decodeHtmlEntities(match.groupValues[1]).trim()
                if (value.isNotBlank()) return value
            }
            return null
        }

        /** 从 CAS 302 Location 中提取 ST ticket。 */
        internal fun extractTicket(location: String?): String? {
            if (location.isNullOrBlank()) return null
            val match = Regex("""[?&]ticket=([^&#\s]+)""").find(location) ?: return null
            val raw = match.groupValues[1]
            val decoded = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
            return decoded.trim().takeIf { it.isNotBlank() && it.startsWith("ST-") }
        }

        /** CAS 失败时错误提示位于 #errorDiv 中，避免把页面里的验证码脚本误当错误。 */
        internal fun extractErrorMessage(html: String): String? {
            if (html.isBlank()) return null
            val div = Regex(
                """<div[^>]*id=["']errorDiv["'][^>]*>(.*?)</div>""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
            ).find(html)?.groupValues?.getOrNull(1)
            val paragraph = div?.let {
                Regex("""<p[^>]*>(.*?)</p>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .find(it)?.groupValues?.getOrNull(1) ?: it
            }
            val text = decodeHtmlEntities(paragraph.orEmpty().replace(Regex("<[^>]+>"), " "))
                .replace(Regex("\\s+"), " ")
                .trim()
            return text.takeIf { it.isNotBlank() }
        }

        internal fun isCredentialError(errorText: String?): Boolean {
            val text = errorText?.lowercase().orEmpty()
            if (text.isBlank()) return false
            return text.contains("invalid credentials") ||
                text.contains("bad credentials") ||
                text.contains("密码错误") ||
                text.contains("用户名或密码") ||
                text.contains("账号或密码") ||
                text.contains("账号密码") ||
                text.contains("用户名不存在")
        }

        internal fun isCaptchaError(errorText: String?): Boolean {
            val text = errorText?.lowercase().orEmpty()
            if (text.isBlank()) return false
            return text.contains("验证码") || text.contains("captcha") ||
                text.contains("validation code") || text.contains("verification code")
        }

        private fun isCaptchaRequired(html: String): Boolean {
            val lower = html.lowercase()
            return lower.contains("captchaerror") ||
                lower.contains("captcha_required") ||
                lower.contains("请输入验证码") ||
                lower.contains("验证码错误")
        }

        private fun decodeHtmlEntities(text: String): String = text
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }
}

/** 解析 JWT 的 exp（毫秒），失败返回 null。 */
internal fun jwtExpiryMillis(token: String): Long? {
    val parts = token.split('.')
    if (parts.size < 2 || parts[1].isBlank()) return null
    return try {
        val payload = java.util.Base64.getUrlDecoder().decode(parts[1])
        val json = String(payload, StandardCharsets.UTF_8)
        val match = Regex(""""exp"\s*:\s*(\d+)""").find(json) ?: return null
        val seconds = match.groupValues[1].toLongOrNull() ?: return null
        if (seconds > 0L) seconds * 1000L else null
    } catch (_: Exception) {
        null
    }
}