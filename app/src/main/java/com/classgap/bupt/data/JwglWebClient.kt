package com.classgap.bupt.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

data class JwglClassroomMeta(
    val semester: String,
    val timeModeId: String,
)

data class JwglGrade(
    val term: String,
    val courseCode: String,
    val courseName: String,
    val score: String,
    val flag: String,
    val credit: Double?,
    val creditText: String,
    val hours: String,
    val gpa: Double?,
    val gpaText: String,
    val retakeTerm: String,
    val examType: String,
    val attribute: String,
    val nature: String,
    val category: String,
) {
    val scoreValue: Double? get() = score.trim().toDoubleOrNull()
    val isFailed: Boolean
        get() = scoreValue?.let { it < 60.0 } == true || score.contains("不及格") || score.contains("未通过")
}

data class JwglGrades(
    val entries: List<JwglGrade>,
    val terms: List<String>,
    val totalCourses: Int,
    val totalCredits: Double,
    val weightedGpa: Double?,
    val weightedAverage: Double?,
    val fetchedAt: Long,
)

/**
 * 网页版强智教务（jwgl.bupt.edu.cn）客户端。
 *
 * 用于两项移动教务接口无法覆盖的查询：
 *  1. 全校教室课表（kbxx_classroom_ifr）：拿到非本人课程的具体课名、教师、周次与班级；
 *  2. 学生课程成绩（kscj/cjcx_list）：教务最终成绩。
 *
 * 所有请求在 IO 线程串行执行，Cookie 只保存在内存中；不打印、不持久化凭据。
 */
class JwglWebClient(
    private val origin: String = DEFAULT_ORIGIN,
) {
    private val cookies = LinkedHashMap<String, String>()
    private var loggedIn = false
    private var meta: JwglClassroomMeta? = null

    private data class HttpResult(
        val code: Int,
        val body: String,
        val location: String?,
    )

    @Synchronized
    fun clearSession() {
        loggedIn = false
        cookies.clear()
        meta = null
    }

    @Synchronized
    fun fetchBuildingTimetable(
        campusId: String,
        building: String,
        user: String,
        password: String,
    ): BuildingRoomTimetable {
        val target = RoomTimetableCatalog.resolve(campusId, building)
            ?: throw ApiException("该楼栋暂不支持查看完整课表，请查看其他楼栋或教室。")
        ensureLoggedIn(user, password)
        val meta = meta ?: loadClassroomMeta().also { this.meta = it }
        val form = linkedMapOf(
            "xnxqh" to meta.semester,
            "kbjcmsid" to meta.timeModeId,
            "skyx" to "",
            "xqid" to campusId,
            "jzwid" to target.jxlId,
            "skjsid" to "",
            "skjs" to "",
            "zc1" to "",
            "zc2" to "",
            "skxq1" to "",
            "skxq2" to "",
            "jc1" to "",
            "jc2" to "",
        )
        var html = postForm(
            path = "/jsxsd/kbcx/kbxx_classroom_ifr",
            form = form,
            referer = "$origin/jsxsd/kbcx/kbxx_classroom",
            label = "教室课表",
        )
        if (isLoginPage(html)) {
            relogin(user, password)
            html = postForm(
                path = "/jsxsd/kbcx/kbxx_classroom_ifr",
                form = form,
                referer = "$origin/jsxsd/kbcx/kbxx_classroom",
                label = "教室课表",
            )
        }
        if (isLoginPage(html)) {
            throw ApiException("网页教务登录状态失效，请稍后重试。")
        }
        return RoomTimetableParser.parse(html, target)
    }

    @Synchronized
    fun fetchGrades(user: String, password: String): JwglGrades {
        ensureLoggedIn(user, password)
        var body = fetchGradeList(user, password)
        if (isLoginPage(body)) {
            relogin(user, password)
            body = fetchGradeList(user, password)
        }
        if (isLoginPage(body)) {
            throw ApiException("网页教务登录状态失效，请稍后重试。")
        }
        return parseGrades(body, System.currentTimeMillis())
    }

    private fun fetchGradeList(user: String, password: String): String {
        getPage("/jsxsd/kscj/cjcx_query", referer = "$origin/jsxsd/kscj/cjcx_query", label = "成绩查询")
        return postForm(
            path = "/jsxsd/kscj/cjcx_list",
            form = linkedMapOf(
                "kksj" to "",
                "kcxz" to "",
                "kcmc" to "",
                "xsfs" to "max",
            ),
            referer = "$origin/jsxsd/kscj/cjcx_query",
            label = "课程成绩",
        )
    }

    private fun loadClassroomMeta(): JwglClassroomMeta {
        val html = getPage(
            "/jsxsd/kbcx/kbxx_classroom",
            referer = "$origin/jsxsd/framework/xsMain_bjyddx.jsp",
            label = "教室课表入口",
        )
        if (isLoginPage(html)) {
            throw ApiException("网页教务登录状态失效，请稍后重试。")
        }
        return parseClassroomMeta(html)
    }

    private fun ensureLoggedIn(user: String, password: String) {
        if (loggedIn && cookies.isNotEmpty()) return
        login(user, password)
    }

    private fun relogin(user: String, password: String) {
        loggedIn = false
        cookies.clear()
        meta = null
        login(user, password)
    }

    private fun login(user: String, password: String) {
        val account = user.trim()
        if (account.isEmpty() || password.isEmpty()) {
            throw ApiException("登录已过期，请重新登录。", isAuthError = true)
        }
        cookies.clear()
        loggedIn = false
        meta = null
        try {
            request("GET", "$origin/", followRedirects = true, label = "网页教务")
            val seed = request(
                method = "POST",
                url = "$origin/Logon.do?method=logon&flag=sess",
                body = "",
                contentType = "application/x-www-form-urlencoded",
                referer = "$origin/",
                followRedirects = false,
                label = "网页教务",
            )
            val parts = seed.body.trim().split("#")
            if (parts.size < 2 || parts[0].isBlank() || parts[1].isBlank()) {
                throw ApiException("网页教务暂时无法登录，请稍后重试。")
            }
            var scode = parts[0]
            val sxh = parts[1]
            val code = "$account%%%$password"
            val encoded = buildString {
                for ((index, ch) in code.withIndex()) {
                    if (index < 20 && index < sxh.length) {
                        val take = sxh[index].digitToIntOrNull() ?: 0
                        val safeTake = take.coerceIn(0, scode.length)
                        append(ch)
                        append(scode.substring(0, safeTake))
                        scode = scode.substring(safeTake)
                    } else {
                        append(ch)
                    }
                }
            }
            val loginResult = request(
                method = "POST",
                url = "$origin/Logon.do?method=logon",
                form = linkedMapOf(
                    "userAccount" to account,
                    "userPassword" to password,
                    "encoded" to encoded,
                ),
                referer = "$origin/",
                followRedirects = false,
                label = "网页教务登录",
            )
            val location = loginResult.location
            if (!location.isNullOrBlank()) {
                val absolute = URL(URL("$origin/"), location).toString()
                request("GET", absolute, referer = "$origin/", followRedirects = true, label = "网页教务登录")
            } else if (isLoginPage(loginResult.body)) {
                throw ApiException("网页教务登录失败，请确认教务系统账号密码后可重试。")
            }
            loggedIn = cookies.isNotEmpty()
        } catch (error: ApiException) {
            throw error
        } catch (error: IOException) {
            throw ApiException("网页教务连接超时，请稍后重试。", isNetworkError = true, cause = error)
        }
    }

    private fun getPage(path: String, referer: String, label: String): String =
        request(
            method = "GET",
            url = "$origin$path",
            referer = referer,
            followRedirects = true,
            label = label,
        ).body

    private fun postForm(
        path: String,
        form: Map<String, String>,
        referer: String,
        label: String,
    ): String = request(
        method = "POST",
        url = "$origin$path",
        form = form,
        referer = referer,
        followRedirects = true,
        label = label,
    ).body

    private fun request(
        method: String,
        url: String,
        form: Map<String, String>? = null,
        body: String? = null,
        contentType: String? = null,
        referer: String? = null,
        followRedirects: Boolean = true,
        label: String = "网页教务",
    ): HttpResult {
        val encodedBody: ByteArray? = when {
            form != null -> form.entries.joinToString("&") { (key, value) ->
                "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
            }.toByteArray(StandardCharsets.UTF_8)
            body != null -> body.toByteArray(StandardCharsets.UTF_8)
            else -> null
        }
        val finalContentType = when {
            encodedBody == null -> null
            contentType != null -> contentType
            else -> "application/x-www-form-urlencoded; charset=UTF-8"
        }
        var lastError: Exception? = null
        var attempt = 0
        while (attempt < 2) {
            attempt++
            try {
                return executeWithRedirects(
                    method = method,
                    url = url,
                    bodyBytes = encodedBody,
                    contentType = finalContentType,
                    referer = referer,
                    followRedirects = followRedirects,
                )
            } catch (error: ApiException) {
                throw error
            } catch (error: IOException) {
                lastError = error
                if (attempt < 2) {
                    try {
                        Thread.sleep(600L)
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                    }
                }
            }
        }
        throw ApiException(
            "$label 请求失败：${lastError?.message?.take(60).orEmpty().ifBlank { "网络异常" }}",
            isNetworkError = true,
            cause = lastError,
        )
    }

    private fun executeWithRedirects(
        method: String,
        url: String,
        bodyBytes: ByteArray?,
        contentType: String?,
        referer: String?,
        followRedirects: Boolean,
    ): HttpResult {
        var currentUrl = url
        var currentMethod = method
        var currentBody = bodyBytes
        var currentContentType = contentType
        var currentReferer = referer
        var redirects = 0
        while (true) {
            val result = executeOnce(
                method = currentMethod,
                url = currentUrl,
                bodyBytes = currentBody,
                contentType = currentContentType,
                referer = currentReferer,
            )
            if (followRedirects && result.code in 300..399 && !result.location.isNullOrBlank() && redirects < 4) {
                val next = URL(URL(currentUrl), result.location).toString()
                currentUrl = next
                currentMethod = "GET"
                currentBody = null
                currentContentType = null
                currentReferer = currentUrl
                redirects++
                continue
            }
            return result
        }
    }

    private fun executeOnce(
        method: String,
        url: String,
        bodyBytes: ByteArray?,
        contentType: String?,
        referer: String?,
    ): HttpResult {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12_000
            readTimeout = 32_000
            instanceFollowRedirects = false
            useCaches = false
            setRequestProperty("User-Agent", DESKTOP_UA)
            setRequestProperty("Accept", "text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8")
            setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")
            if (!referer.isNullOrBlank()) setRequestProperty("Referer", referer)
            val cookie = cookieHeader()
            if (cookie.isNotBlank()) setRequestProperty("Cookie", cookie)
            if (bodyBytes != null) {
                doOutput = true
                if (!contentType.isNullOrBlank()) setRequestProperty("Content-Type", contentType)
                setFixedLengthStreamingMode(bodyBytes.size)
            }
        }
        try {
            if (bodyBytes != null) {
                connection.outputStream.use { it.write(bodyBytes) }
            }
            val code = connection.responseCode
            captureCookies(connection)
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val charset = charsetFrom(connection.contentType)
            val text = stream?.bufferedReader(charset)?.use { it.readText() }.orEmpty()
            return HttpResult(
                code = code,
                body = text,
                location = connection.getHeaderField("Location"),
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun captureCookies(connection: HttpURLConnection) {
        val fields = connection.headerFields ?: return
        for ((key, values) in fields) {
            if (key == null || !key.equals("Set-Cookie", ignoreCase = true)) continue
            for (raw in values.orEmpty()) {
                val first = raw.substringBefore(';').trim()
                val eq = first.indexOf('=')
                if (eq <= 0) continue
                val name = first.substring(0, eq).trim()
                val value = first.substring(eq + 1).trim()
                if (name.isBlank()) continue
                if (value.isEmpty() || value.equals("deleteMe", ignoreCase = true)) {
                    cookies.remove(name)
                } else {
                    cookies[name] = value
                }
            }
        }
    }

    private fun cookieHeader(): String =
        cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }

    private fun charsetFrom(contentType: String?): java.nio.charset.Charset {
        val match = contentType?.let { Regex("(?i)charset=([^;]+)").find(it) }?.groupValues?.getOrNull(1)?.trim()
        return runCatching { java.nio.charset.Charset.forName(match ?: "UTF-8") }.getOrDefault(Charsets.UTF_8)
    }

    private fun isLoginPage(html: String): Boolean =
        html.contains("id=\"userAccount\"") || html.contains("id='userAccount'") ||
            (html.contains("Logon.do") && html.contains("userPassword"))

    internal fun parseClassroomMeta(html: String): JwglClassroomMeta {
        val semester = selectValue(html, "xnxqh") ?: "2026-2027-1"
        val mode = selectValue(html, "kbjcmsid") ?: "9475847A3F3033D1E05377B5030AA94D"
        return JwglClassroomMeta(semester = semester, timeModeId = mode)
    }

    private fun selectValue(html: String, id: String): String? {
        val select = Regex(
            "(?is)<select[^>]*id\\s*=\\s*[\"']$id[\"'][^>]*>(.*?)</select>",
        ).find(html)?.groupValues?.getOrNull(1) ?: return null
        val options = Regex("(?is)<option[^>]*value\\s*=\\s*[\"']([^\"']*)[\"'][^>]*>").findAll(select)
        val selected = Regex("(?is)<option[^>]*value\\s*=\\s*[\"']([^\"']*)[\"'][^>]*selected[^>]*>")
            .find(select)?.groupValues?.getOrNull(1)
        return (selected ?: options.firstOrNull()?.groupValues?.getOrNull(1))?.trim()?.takeIf { it.isNotEmpty() }
    }

    internal fun parseGrades(html: String, fetchedAt: Long): JwglGrades {
        val table = TABLE_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?: findGradeTable(html)
            ?: throw ApiException("未解析到成绩列表，请稍后重试。")
        val entries = ArrayList<JwglGrade>()
        for (row in TR_REGEX.findAll(table)) {
            val rowHtml = row.groupValues[1]
            val cells = TD_REGEX.findAll(rowHtml).map { cleanCell(it.groupValues[1]) }.toList()
            if (cells.size < 12) continue
            val term = cells[1]
            if (!TERM_REGEX.matches(term)) continue
            val creditText = cells[7].trim()
            val gpaText = cells[9].trim()
            entries += JwglGrade(
                term = term,
                courseCode = cells[2],
                courseName = cells[3],
                score = cells[5],
                flag = cells[6],
                credit = creditText.toDoubleOrNull(),
                creditText = creditText,
                hours = cells[8],
                gpa = gpaText.toDoubleOrNull(),
                gpaText = gpaText,
                retakeTerm = cells[10],
                examType = cells[11],
                attribute = cells.getOrElse(12) { "" },
                nature = cells.getOrElse(13) { "" },
                category = cells.getOrElse(14) { "" },
            )
        }
        val plain = html.replace(TAG_REGEX, " ").replace("&nbsp;", " ")
        val totalCourses = Regex("所修门数\\s*[:：]?\\s*(\\d+)").find(plain)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: entries.size
        val totalCredits = Regex("所修总学分\\s*[:：]?\\s*([0-9]+(?:\\.[0-9]+)?)").find(plain)
            ?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            ?: entries.mapNotNull { it.credit }.sum()
        var gpaCreditSum = 0.0
        var gpaWeighted = 0.0
        var scoreCreditSum = 0.0
        var scoreWeighted = 0.0
        for (entry in entries) {
            val credit = entry.credit ?: continue
            if (credit <= 0.0) continue
            entry.gpa?.let {
                gpaCreditSum += credit
                gpaWeighted += it * credit
            }
            entry.scoreValue?.let {
                scoreCreditSum += credit
                scoreWeighted += it * credit
            }
        }
        val weightedGpa = if (gpaCreditSum > 0.0) gpaWeighted / gpaCreditSum else null
        val weightedAverage = if (scoreCreditSum > 0.0) scoreWeighted / scoreCreditSum else null
        val terms = entries.map { it.term }.distinct().sortedDescending()
        return JwglGrades(
            entries = entries,
            terms = terms,
            totalCourses = totalCourses,
            totalCredits = totalCredits,
            weightedGpa = weightedGpa,
            weightedAverage = weightedAverage,
            fetchedAt = fetchedAt,
        )
    }

    private fun findGradeTable(html: String): String? {
        for (table in Regex("(?is)<table[^>]*>(.*?)</table>").findAll(html)) {
            val content = table.groupValues[1]
            if (content.contains("开课学期") && content.contains("课程名称")) return content
        }
        return null
    }

    private fun cleanCell(raw: String): String {
        val text = BR_REGEX.replace(raw, " ").replace(TAG_REGEX, "")
        return RoomTimetableParser.decodeHtml(text)
            .replace('\u00A0', ' ')
            .replace(SPACE_REGEX, " ")
            .trim()
    }

    companion object {
        const val DEFAULT_ORIGIN = "https://jwgl.bupt.edu.cn"
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36"
        private val TABLE_REGEX = Regex("(?is)<table[^>]*id\\s*=\\s*[\"']?dataList[\"']?[^>]*>(.*?)</table>")
        private val TR_REGEX = Regex("(?is)<tr[^>]*>(.*?)</tr>")
        private val TD_REGEX = Regex("(?is)<t[dh][^>]*>(.*?)</t[dh]>")
        private val TAG_REGEX = Regex("(?is)<[^>]+>")
        private val BR_REGEX = Regex("(?is)<br\\s*/?>")
        private val SPACE_REGEX = Regex("[\\s\\u00A0]+")
        private val TERM_REGEX = Regex("\\d{4}-\\d{4}-[12]")

        fun formatOneDecimal(value: Double?): String =
            if (value == null) "--" else String.format(Locale.US, "%.1f", value)

        fun formatTwoDecimals(value: Double?): String =
            if (value == null) "--" else String.format(Locale.US, "%.2f", value)
    }
}