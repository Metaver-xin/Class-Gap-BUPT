package com.classgap.bupt.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** 教学云登录态失效（token 过期 / 401），只清理教学云会话，不影响教务登录。 */
class CloudAuthException(message: String) : Exception(message)

/**
 * 北邮教学云（ucloud.bupt.edu.cn / apiucloud.bupt.edu.cn）客户端。
 *
 * 登录态可通过两种方式获得：App 内可见 WebView 完成 CAS 统一认证后从 CookieManager
 * 捕获 iClass-* Cookie，或由 UCloudAuthClient 原生登录后写入 access/refresh token。
 * 本类不保存任何凭据到磁盘明文；token 临近过期或请求鉴权失败时，会通过 authRefresher
 * 自动续期（refresh_token 或加密保存的账号密码）并重试当前请求一次。
 */
class UCloudClient(
    cookies: Map<String, String>,
    private val baseUrl: String = DEFAULT_BASE,
    private val authRefresher: (() -> Map<String, String>?)? = null,
    private val onSessionUpdated: ((Map<String, String>) -> Unit)? = null,
) {
    @Volatile
    private var sessionCookies: Map<String, String> = canonicalizeCookies(cookies)

    @Volatile
    private var lastRefreshAttemptAt: Long = 0L

    val token: String get() = sessionCookies[TOKEN_KEY].orEmpty()
    val identity: String get() = sessionCookies[IDENTITY_KEY]?.takeIf { it.isNotBlank() } ?: "JS005:undefined"
    val isValid: Boolean get() = token.isNotBlank()

    init {
        if (token.isBlank()) throw CloudAuthException("教学云尚未登录。")
    }

    fun fetchUser(): CloudUser {
        val data = api("GET", "/ykt-basics/info", label = "用户信息").optJSONObject("data")
            ?: throw ApiException("未获取到教学云用户信息。")
        return CloudUser(
            id = data.optString("id"),
            name = data.optString("realName").ifBlank { data.optString("name") },
            account = data.optString("account"),
            deptName = data.optString("deptName"),
            major = data.optString("major"),
            roleName = data.optString("roleName"),
        )
    }

    fun fetchCurrentCourses(): List<CloudCourse> {
        val root = api(
            "GET",
            "/ykt-site/site/list/student/current?current=1&size=100",
            label = "课程列表",
        )
        val records = root.optJSONObject("data")?.optJSONArray("records") ?: JSONArray()
        val courses = ArrayList<CloudCourse>(records.length())
        for (i in 0 until records.length()) {
            val obj = records.optJSONObject(i) ?: continue
            val teachers = ArrayList<String>()
            val teacherArr = obj.optJSONArray("teachers")
            if (teacherArr != null) {
                for (j in 0 until teacherArr.length()) {
                    val teacher = teacherArr.optJSONObject(j) ?: continue
                    val name = teacher.optString("realName").ifBlank { teacher.optString("name") }
                    if (name.isNotBlank() && name !in teachers) teachers += name
                }
            }
            courses += CloudCourse(
                id = obj.optString("id"),
                name = obj.optString("siteName").ifBlank { "未命名课程" },
                termName = obj.optString("termName"),
                courseCode = obj.optString("courseCode"),
                courseType = obj.optString("courseType"),
                kcsx = obj.optString("kcsx"),
                departmentName = obj.optString("departmentName").ifBlank { obj.optString("department") },
                teacherNames = teachers,
                studentNo = obj.optInt("studentNo", 0),
                picUrl = obj.optString("picUrl"),
            )
        }
        return courses
    }

    fun fetchAssignments(
        course: CloudCourse,
        userId: String,
    ): List<CloudAssignment> {
        val body = JSONObject()
            .put("siteId", course.id)
            .put("userId", userId)
            .put("keyword", "")
            .put("current", 1)
            .put("size", 100)
            .put("studentAssignmentStatus", JSONObject.NULL)
            .put("status", 0)
            .put("sortColumn", "")
            .put("sortType", JSONObject.NULL)
        val root = api("POST", "/ykt-site/work/student/list", jsonBody = body, label = "作业列表")
        val records = root.optJSONObject("data")?.optJSONArray("records") ?: JSONArray()
        val list = ArrayList<CloudAssignment>(records.length())
        for (i in 0 until records.length()) {
            val obj = records.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            if (id.isBlank()) continue
            list += CloudAssignment(
                id = id,
                siteId = course.id,
                courseName = course.name,
                courseTeacher = course.teacherText,
                title = obj.optString("assignmentTitle").ifBlank { "未命名作业" },
                chapterName = obj.optString("chapterName"),
                type = obj.optInt("assignmentType", 0),
                beginTime = obj.optString("assignmentBeginTime"),
                endTime = obj.optString("assignmentEndTime"),
                submitTime = obj.optString("submitTime"),
                status = obj.optInt("status", 0),
                assignmentStatus = obj.optInt("assignmentStatus", 99),
                isOverTime = obj.optInt("isOverTime", 0),
                isOpenEvaluation = obj.optInt("isOpenEvaluation", 0),
            )
        }
        return list
    }

    fun fetchAssignmentDetail(assignmentId: String): CloudAssignmentDetailData {
        val root = api(
            "GET",
            "/ykt-site/work/detail?assignmentId=${encode(assignmentId)}",
            label = "作业详情",
        )
        val data = root.optJSONObject("data") ?: throw ApiException("未获取到作业详情。")
        val resources = ArrayList<String>()
        val resourceArr = data.optJSONArray("assignmentResource")
        if (resourceArr != null) {
            for (i in 0 until resourceArr.length()) {
                val item = resourceArr.optJSONObject(i) ?: continue
                val id = item.optString("resourceId").ifBlank {
                    item.optJSONObject("resource")?.optString("id").orEmpty()
                }
                if (id.isNotBlank() && id !in resources) resources += id
            }
        }
        val contentHtml = data.optString("assignmentContent")
        return CloudAssignmentDetailData(
            id = data.optString("id").ifBlank { assignmentId },
            title = data.optString("assignmentTitle").ifBlank { "未命名作业" },
            contentHtml = contentHtml,
            contentText = CloudHtml.toPlainText(contentHtml),
            teacherComment = data.optString("assignmentComment"),
            className = data.optString("className"),
            chapterName = data.optString("chapterName"),
            assignmentType = data.optInt("assignmentType", 0),
            beginTime = data.optString("assignmentBeginTime"),
            endTime = data.optString("assignmentEndTime"),
            isOvertimeCommit = data.optInt("isOvertimeCommit", 0),
            assignmentStatus = data.optInt("assignmentStatus", 99),
            status = data.optInt("status", 0),
            fullMark = nullableDouble(data, "fullMark"),
            assignmentScore = nullableDouble(data, "assignmentScore"),
            teacherAttachmentIds = resources,
        )
    }

    fun fetchSubmitView(assignmentId: String): CloudSubmitView {
        val root = api(
            "GET",
            "/ykt-site/work/submit-view?assignmentId=${encode(assignmentId)}",
            label = "作业提交状态",
        )
        val data = root.optJSONObject("data") ?: JSONObject()
        val ids = ArrayList<String>()
        val arr = data.optJSONArray("attachmentIds")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val value = arr.optString(i).trim()
                if (value.isNotBlank()) ids += value
            }
        }
        return CloudSubmitView(
            assignmentId = data.optString("assignmentId"),
            content = data.optString("assignmentContent"),
            attachmentIds = ids,
            comment = data.optString("assignmentComment"),
            score = nullableDouble(data, "score"),
            assignmentScore = nullableDouble(data, "assignmentScore"),
            evaluation = data.optString("evaluation"),
            status = data.optInt("status", 0),
            assignmentStatus = data.optInt("assignmentStatus", 99),
            isOvertimeCommit = data.optInt("isOvertimeCommit", 0),
        )
    }

    fun fetchCourseTree(siteId: String, userId: String): CloudCourseDetail {
        val root = api(
            "POST",
            "/ykt-site/site-resource/tree/student?siteId=${encode(siteId)}&userId=${encode(userId)}",
            label = "课程课件",
        )
        val nodes = root.optJSONArray("data") ?: JSONArray()
        val folders = ArrayList<CloudCoursewareFolder>()
        var total = 0
        total = walkResourceNodes(nodes, "", folders)
        return CloudCourseDetail(siteId = siteId, folders = folders, totalFiles = total)
    }

    private fun walkResourceNodes(
        nodes: JSONArray?,
        parentPath: String,
        out: MutableList<CloudCoursewareFolder>,
    ): Int {
        if (nodes == null) return 0
        var count = 0
        for (i in 0 until nodes.length()) {
            val node = nodes.optJSONObject(i) ?: continue
            val title = node.optString("resourceName").ifBlank { "未命名章节" }
            val path = if (parentPath.isBlank()) title else "$parentPath · $title"
            val attachments = ArrayList<CloudAttachment>()
            val attachArr = node.optJSONArray("attachmentVOs")
            if (attachArr != null) {
                for (j in 0 until attachArr.length()) {
                    val attach = attachArr.optJSONObject(j) ?: continue
                    val res = attach.optJSONObject("resource") ?: continue
                    val id = res.optString("id")
                    val name = res.optString("name")
                    if (id.isBlank() || name.isBlank()) continue
                    val ext = res.optString("ext").ifBlank {
                        name.substringAfterLast('.', "")
                    }.lowercase()
                    val sizeText = res.optString("fileSizeUnit").ifBlank {
                        formatBytes(res.optLong("fileSize", 0L))
                    }
                    if (attachments.none { it.resourceId == id }) {
                        attachments += CloudAttachment(
                            resourceId = id,
                            name = name,
                            ext = ext,
                            sizeText = sizeText,
                            directUrl = res.optString("url"),
                        )
                    }
                }
            }
            if (attachments.isNotEmpty()) {
                out += CloudCoursewareFolder(
                    id = node.optString("id"),
                    title = title,
                    path = path,
                    attachments = attachments,
                )
                count += attachments.size
            }
            val children = node.optJSONArray("children")
            if (children != null && children.length() > 0) {
                count += walkResourceNodes(children, path, out)
            }
        }
        return count
    }

    fun fetchResourceInfo(ids: List<String>): Map<String, CloudAttachment> {
        if (ids.isEmpty()) return emptyMap()
        val joined = ids.joinToString(",")
        val root = api(
            "GET",
            "/blade-source/resource/list/byId?resourceIds=${encode(joined)}",
            label = "附件信息",
        )
        val arr = root.optJSONArray("data") ?: return emptyMap()
        val map = LinkedHashMap<String, CloudAttachment>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            if (id.isBlank()) continue
            val name = obj.optString("name").ifBlank { "附件" }
            val ext = obj.optString("ext").ifBlank { name.substringAfterLast('.', "") }.lowercase()
            map[id] = CloudAttachment(
                resourceId = id,
                name = name,
                ext = ext,
                sizeText = obj.optString("fileSizeUnit").ifBlank { formatBytes(obj.optLong("fileSize", 0L)) },
                directUrl = obj.optString("url"),
            )
        }
        return map
    }

    fun fetchPreview(resourceId: String): CloudPreviewInfo {
        val root = api(
            "GET",
            "/blade-source/resource/preview-url?resourceId=${encode(resourceId)}",
            label = "课件地址",
        )
        val data = root.optJSONObject("data") ?: throw ApiException("未获取到课件预览地址。")
        val previewUrl = data.optString("previewUrl")
        if (previewUrl.isBlank()) throw ApiException("未获取到课件预览地址。")
        return CloudPreviewInfo(
            previewUrl = previewUrl,
            onlinePreview = data.optString("onlinePreview"),
        )
    }

    /**
     * 上传作业附件：POST multipart/form-data 到 /blade-source/resource/upload/biz。
     * 返回附件 resourceId。
     */
    fun uploadAttachment(
        userId: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): String {
        if (bytes.isEmpty()) throw ApiException("附件内容为空：${fileName.ifBlank { "未命名文件" }}")
        var allowAuthRetry = true
        while (true) {
            maybeRefreshBeforeRequest()
            val usedToken = token
            try {
                return uploadAttachmentOnce(userId, fileName, mimeType, bytes)
            } catch (error: CloudAuthException) {
                if (allowAuthRetry && tryRefreshSession(force = true, failedToken = usedToken)) {
                    allowAuthRetry = false
                    continue
                }
                throw error
            }
        }
    }

    private fun uploadAttachmentOnce(
        userId: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): String {
        val safeName = fileName.replace("\"", "'").replace("\r", " ").replace("\n", " ").trim()
            .ifBlank { "attachment.bin" }
        val boundary = "----ClassGapBoundary${System.nanoTime()}"
        val textParts = buildString {
            append("--").append(boundary).append("\r\n")
            append("Content-Disposition: form-data; name=\"userId\"\r\n\r\n")
            append(userId).append("\r\n")
            append("--").append(boundary).append("\r\n")
            append("Content-Disposition: form-data; name=\"bizType\"\r\n\r\n")
            append("3").append("\r\n")
            append("--").append(boundary).append("\r\n")
            append("Content-Disposition: form-data; name=\"file\"; filename=\"").append(safeName).append("\"\r\n")
            append("Content-Type: ").append(mimeType.ifBlank { "application/octet-stream" }).append("\r\n\r\n")
        }.toByteArray(StandardCharsets.UTF_8)
        val tail = "\r\n--$boundary--\r\n".toByteArray(StandardCharsets.UTF_8)
        val totalLength = textParts.size + bytes.size + tail.size
        val url = URL("$baseUrl/blade-source/resource/upload/biz")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 180_000
            doOutput = true
            useCaches = false
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            applyCommonHeaders()
            setFixedLengthStreamingMode(totalLength)
        }
        try {
            connection.outputStream.use { out ->
                out.write(textParts)
                out.write(bytes)
                out.write(tail)
                out.flush()
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code == 401 || code == 403) throw CloudAuthException(AUTH_EXPIRED_MESSAGE)
            if (code !in 200..299) throw ApiException("附件上传失败（HTTP $code），请稍后重试。")
            val root = runCatching { JSONObject(text) }.getOrElse { throw ApiException("附件上传返回格式异常。") }
            ensureBusinessSuccess(root, "附件上传")
            val data = root.opt("data")
            val resourceId = when (data) {
                is String -> data
                is JSONObject -> data.optString("data").ifBlank { data.optString("resourceId") }.ifBlank { data.optString("id") }
                else -> ""
            }.trim()
            if (resourceId.isBlank()) throw ApiException("附件上传成功但未返回附件编号，请重试。")
            return resourceId
        } catch (error: CloudAuthException) {
            throw error
        } catch (error: ApiException) {
            throw error
        } catch (error: SocketTimeoutException) {
            throw ApiException("附件上传超时，请检查网络后重试。", isNetworkError = true, cause = error)
        } catch (error: IOException) {
            throw ApiException("附件上传失败，请检查网络后重试。", isNetworkError = true, cause = error)
        } finally {
            connection.disconnect()
        }
    }

    /**
     * 提交作业。字段与教学云网页端一致：先逐个上传附件得到 resourceId，再一次性提交。
     * assignmentContent 按网页端规则去除末尾空白字符。
     */
    fun submitAssignment(
        userId: String,
        assignmentId: String,
        assignmentType: Int,
        content: String,
        attachmentIds: List<String>,
        groupId: String = "",
    ) {
        val trimmed = content.replace(Regex("[\\s\\n\\t]+$"), "")
        val ids = JSONArray()
        for (id in attachmentIds) ids.put(id)
        val body = JSONObject()
            .put("attachmentIds", ids)
            .put("assignmentContent", trimmed)
            .put("assignmentId", assignmentId)
            .put("assignmentType", assignmentType)
            .put("userId", userId)
            .put("groupId", groupId)
            .put("commitId", "")
        api("POST", "/ykt-site/work/submit", jsonBody = body, label = "提交作业")
    }

    private fun api(
        method: String,
        path: String,
        jsonBody: JSONObject? = null,
        label: String,
        allowAuthRetry: Boolean = true,
    ): JSONObject {
        maybeRefreshBeforeRequest()
        val usedToken = token
        val url = URL(baseUrl + path)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12_000
            readTimeout = 28_000
            useCaches = false
            instanceFollowRedirects = false
            applyCommonHeaders()
            if (jsonBody != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json;charset=UTF-8")
                val bytes = jsonBody.toString().toByteArray(StandardCharsets.UTF_8)
                setFixedLengthStreamingMode(bytes.size)
            }
        }
        try {
            if (jsonBody != null) {
                connection.outputStream.use { it.write(jsonBody.toString().toByteArray(StandardCharsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code == 401 || code == 403) {
                throw CloudAuthException(AUTH_EXPIRED_MESSAGE)
            }
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(text).optString("msg") }.getOrNull().orEmpty()
                if (msg.contains("token", ignoreCase = true) || msg.contains("登录")) {
                    throw CloudAuthException(AUTH_EXPIRED_MESSAGE)
                }
                throw ApiException(msg.ifBlank { "$label 请求失败（HTTP $code），请稍后重试。" })
            }
            val root = runCatching { JSONObject(text) }.getOrElse {
                throw ApiException("$label 返回数据格式异常，请稍后重试。")
            }
            ensureBusinessSuccess(root, label)
            return root
        } catch (error: CloudAuthException) {
            if (allowAuthRetry && tryRefreshSession(force = true, failedToken = usedToken)) {
                return api(method, path, jsonBody, label, allowAuthRetry = false)
            }
            throw error
        } catch (error: ApiException) {
            throw error
        } catch (error: SocketTimeoutException) {
            throw ApiException("$label 请求超时，请检查网络后重试。", isNetworkError = true, cause = error)
        } catch (error: IOException) {
            throw ApiException("$label 请求失败，请检查网络后重试。", isNetworkError = true, cause = error)
        } finally {
            connection.disconnect()
        }
    }

    private fun maybeRefreshBeforeRequest() {
        if (authRefresher == null) return
        val expiresAt = sessionCookies[EXPIRES_KEY]?.toLongOrNull()
            ?: jwtExpiryMillis(token)
            ?: return
        val remaining = expiresAt - System.currentTimeMillis()
        if (remaining <= REFRESH_AHEAD_MS) {
            tryRefreshSession(force = false)
        }
    }

    /**
     * 同步刷新会话，避免并发请求重复续期。
     * @param force true 表示服务端已返回鉴权失败，需要立即尝试续期/重登；
     * @param failedToken 本次失败请求实际使用的 access_token，用于识别其他线程是否已刷新成功。
     */
    @Synchronized
    private fun tryRefreshSession(force: Boolean, failedToken: String? = null): Boolean {
        val refresher = authRefresher ?: return false
        val now = System.currentTimeMillis()
        if (force && !failedToken.isNullOrBlank() && token != failedToken && token.isNotBlank()) {
            // 其他并发请求已经更新了 token，直接重试即可。
            return true
        }
        if (!force) {
            if (now - lastRefreshAttemptAt < REFRESH_COOLDOWN_MS) return false
            val expiresAt = sessionCookies[EXPIRES_KEY]?.toLongOrNull()
                ?: jwtExpiryMillis(token)
            if (expiresAt != null && expiresAt - now > REFRESH_AHEAD_MS) return false
        }
        lastRefreshAttemptAt = now
        val updated = runCatching { refresher() }.getOrNull() ?: return false
        val normalized = canonicalizeCookies(updated)
        if (normalized[TOKEN_KEY].isNullOrBlank() || normalized[TOKEN_KEY] == token) return false
        sessionCookies = normalized
        onSessionUpdated?.invoke(normalized)
        return true
    }

    private fun ensureBusinessSuccess(root: JSONObject, label: String) {
        val code = root.optInt("code", 0)
        val success = root.optBoolean("success", false)
        if (code == 200 || (success && (code == 0 || code == 200))) return
        val msg = root.optString("msg").ifBlank { root.optString("message") }
        if (code == 401 || code == 403 ||
            msg.contains("token", ignoreCase = true) ||
            msg.contains("登录已失效") ||
            msg.contains("登录已过期")
        ) {
            throw CloudAuthException(AUTH_EXPIRED_MESSAGE)
        }
        throw ApiException(msg.ifBlank { "$label 获取失败，请稍后重试。" })
    }

    private fun HttpURLConnection.applyCommonHeaders() {
        setRequestProperty("Authorization", BASIC_AUTH)
        setRequestProperty("Tenant-Id", "000000")
        setRequestProperty("Blade-Auth", token)
        setRequestProperty("identity", identity)
        setRequestProperty("User-Agent", USER_AGENT)
        setRequestProperty("Accept", "application/json, text/plain, */*")
        setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")
        setRequestProperty("Origin", "https://ucloud.bupt.edu.cn")
        setRequestProperty("Referer", "https://ucloud.bupt.edu.cn/")
        // 教学云接口只依赖 Blade-Auth / identity 请求头；不再附带 Cookie。
        // CookieManager 中的 iClass-user-info / iClass-real_name 解码后含中文，
        // 写入 HTTP 请求头会破坏 Cookie 语义并导致服务端返回 HTTP 500。
    }

    companion object {
        const val DEFAULT_BASE = "https://apiucloud.bupt.edu.cn"
        const val TOKEN_KEY = "iClass-token"
        const val REFRESH_KEY = "iClass-refresh_token"
        const val IDENTITY_KEY = "iClass-identity"
        const val EXPIRES_KEY = "iClass-expires-at"
        const val BASIC_AUTH = "Basic c3dvcmQ6c3dvcmRfc2VjcmV0"
        const val AUTH_EXPIRED_MESSAGE = "教学云登录已过期，请重新登录。"
        private const val REFRESH_AHEAD_MS = 2 * 60_000L
        private const val REFRESH_COOLDOWN_MS = 20_000L
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0"

        private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

        fun nullableDouble(obj: JSONObject, key: String): Double? {
            if (!obj.has(key) || obj.isNull(key)) return null
            val value = obj.optDouble(key, Double.NaN)
            if (value.isNaN()) return null
            if (value < 0.0) return null
            return value
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return ""
            val kb = bytes / 1024.0
            return when {
                kb < 1024 -> String.format(java.util.Locale.US, "%.0fKB", kb)
                else -> String.format(java.util.Locale.US, "%.2fMB", kb / 1024.0)
            }
        }

        /** 从 CookieManager 返回的 "a=b; c=d" 字符串解析成 Map（值做 URL 解码）。 */
        fun parseCookieString(raw: String?): Map<String, String> {
            if (raw.isNullOrBlank()) return emptyMap()
            val map = LinkedHashMap<String, String>()
            for (part in raw.split(';')) {
                val trimmed = part.trim()
                val eq = trimmed.indexOf('=')
                if (eq <= 0) continue
                val name = trimmed.substring(0, eq).trim()
                val value = trimmed.substring(eq + 1).trim()
                if (name.isBlank()) continue
                val decoded = runCatching { java.net.URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
                map[name] = decoded
            }
            return map
        }

        /** 统一整理教学云会话字段：兼容 v1.4.0 旧 Cookie 与原生 OAuth token。 */
        fun canonicalizeCookies(raw: Map<String, String>): Map<String, String> {
            val keep = LinkedHashMap<String, String>()
            for ((key, value) in raw) {
                if (key.startsWith("iClass-") && value.isNotBlank()) keep[key] = value
            }
            val token = raw[TOKEN_KEY]?.takeIf { it.isNotBlank() }
                ?: raw["token"]?.takeIf { it.isNotBlank() }
            val refresh = raw[REFRESH_KEY]?.takeIf { it.isNotBlank() }
                ?: raw["iClass-refreshToken"]?.takeIf { it.isNotBlank() }
                ?: raw["refresh_token"]?.takeIf { it.isNotBlank() }
            val identity = raw[IDENTITY_KEY]?.takeIf { it.isNotBlank() }
                ?: raw["identity"]?.takeIf { it.isNotBlank() }
            if (!token.isNullOrBlank()) keep[TOKEN_KEY] = token
            if (!refresh.isNullOrBlank()) keep[REFRESH_KEY] = refresh
            if (!identity.isNullOrBlank()) keep[IDENTITY_KEY] = identity
            val expires = raw[EXPIRES_KEY]?.takeIf { it.isNotBlank() }
                ?: raw["expires_at"]?.takeIf { it.isNotBlank() }
                ?: token?.let { jwtExpiryMillis(it)?.toString() }
            if (!expires.isNullOrBlank()) keep[EXPIRES_KEY] = expires
            return keep
        }

        fun refreshTokenOf(cookies: Map<String, String>): String? =
            canonicalizeCookies(cookies)[REFRESH_KEY]?.takeIf { it.isNotBlank() }

        fun serializeCookies(cookies: Map<String, String>): String {
            return JSONObject(canonicalizeCookies(cookies) as Map<*, *>).toString()
        }

        fun deserializeCookies(raw: String?): Map<String, String> {
            if (raw.isNullOrBlank()) return emptyMap()
            return runCatching {
                val obj = JSONObject(raw)
                val map = LinkedHashMap<String, String>()
                for (key in obj.keys()) {
                    val value = obj.optString(key)
                    if (value.isBlank()) continue
                    if (key.startsWith("iClass-") || key == "token" || key == "refresh_token" || key == "identity") {
                        map[key] = value
                    }
                }
                canonicalizeCookies(map)
            }.getOrDefault(emptyMap())
        }
    }
}