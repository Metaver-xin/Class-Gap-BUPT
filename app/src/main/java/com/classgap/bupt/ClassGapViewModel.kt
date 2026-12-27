package com.classgap.bupt

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.classgap.bupt.data.ApiException
import com.classgap.bupt.data.AssignmentNotifier
import com.classgap.bupt.data.BeijingTime
import com.classgap.bupt.data.BuptApiClient
import com.classgap.bupt.data.Campus
import com.classgap.bupt.data.CampusDayData
import com.classgap.bupt.data.ClassroomParser
import com.classgap.bupt.data.CloudAssignment
import com.classgap.bupt.data.CloudAssignmentRules
import com.classgap.bupt.data.CloudAttachment
import com.classgap.bupt.data.CloudAuthException
import com.classgap.bupt.data.CloudManualLoginRequiredException
import com.classgap.bupt.data.CloudPasswordRejectedException
import com.classgap.bupt.data.CloudPreviewInfo
import com.classgap.bupt.data.CloudSession
import com.classgap.bupt.data.CloudUser
import com.classgap.bupt.data.Course
import com.classgap.bupt.data.CourseDates
import com.classgap.bupt.data.Credentials
import com.classgap.bupt.data.Curriculum
import com.classgap.bupt.data.JwglGrades
import com.classgap.bupt.data.JwglWebClient
import com.classgap.bupt.data.LocalStore
import com.classgap.bupt.data.Room
import com.classgap.bupt.data.RoomRules
import com.classgap.bupt.data.RoomTimetableCatalog
import com.classgap.bupt.data.SecureCredentialsStore
import com.classgap.bupt.data.SlotTimes
import com.classgap.bupt.data.UCloudAuthClient
import com.classgap.bupt.data.UCloudClient
import com.classgap.bupt.data.WeekdayDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class AppScreen { RESTORING, LOGIN, MAIN }
enum class MainTab { CLASSROOMS, COURSES, CLOUD, PROFILE }

data class UiNotice(val id: Long, val message: String)

data class LoginFormState(
    val userNo: String = "",
    val password: String = "",
    val rememberMe: Boolean = true,
    val passwordVisible: Boolean = false,
    val isSubmitting: Boolean = false,
    val error: String? = null,
)

data class AppUiState(
    val screen: AppScreen = AppScreen.RESTORING,
    val tab: MainTab = MainTab.CLASSROOMS,
    val login: LoginFormState = LoginFormState(),
    val campus: Campus = Campus.WEST,
    val dataByCampus: Map<String, CampusDayData> = emptyMap(),
    val loadingCampusId: String? = null,
    val loadError: String? = null,
    val selectedSlots: Set<Int> = emptySet(),
    val building: String? = null,
    val minCapacity: Int? = null,
    val query: String = "",
    val favoritesOnly: Boolean = false,
    val favorites: Set<String> = emptySet(),
    val rememberedLogin: Boolean = false,
    val nowMillis: Long = System.currentTimeMillis(),
    val notice: UiNotice? = null,
)

data class RoomCoursesUiState(
    val campus: Campus = Campus.WEST,
    val date: String = "",
    val weekDates: List<WeekdayDate> = emptyList(),
    val data: Map<String, CampusDayData> = emptyMap(),
    val loadingKey: String? = null,
    val error: String? = null,
    val building: String? = null,
    val query: String = "",
    val selectedRoomId: String? = null,
    /** 从课表跳转时按归一化教室 key 定位，等数据加载后由界面解析为具体 Room。 */
    val pendingRoomKey: String? = null,
) {
    fun dataFor(campusId: String, date: String): CampusDayData? = data["$campusId|$date"]
}

data class TimetableUiState(
    val loading: Boolean = false,
    val modeId: String? = null,
    val weeks: List<Int> = emptyList(),
    val currentWeek: Int? = null,
    val selectedWeek: Int? = null,
    val curricula: Map<Int, Curriculum> = emptyMap(),
    val loadingWeek: Int? = null,
    val error: String? = null,
    val weekError: String? = null,
) {
    val curriculum: Curriculum? get() = selectedWeek?.let { curricula[it] }
    val current: Curriculum? get() = currentWeek?.let { curricula[it] }
}

private data class TimetableBootstrap(
    val modeId: String,
    val weeks: List<Int>,
    val current: Curriculum,
)

private data class CloudLoadData(
    val user: CloudUser,
    val courses: List<com.classgap.bupt.data.CloudCourse>,
    val assignments: List<CloudAssignment>,
    val partialFailure: Boolean,
)

class ClassGapViewModel(
    private val api: BuptApiClient,
    private val secureStore: SecureCredentialsStore,
    private val localStore: LocalStore,
    private val appContext: Context? = null,
) : ViewModel() {

    constructor(context: Context) : this(
        api = BuptApiClient(),
        secureStore = SecureCredentialsStore(context),
        localStore = LocalStore(context),
        appContext = context.applicationContext,
    )

    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private val _roomCourses = MutableStateFlow(RoomCoursesUiState())
    val roomCourses: StateFlow<RoomCoursesUiState> = _roomCourses.asStateFlow()

    private val _timetable = MutableStateFlow(TimetableUiState())
    val timetable: StateFlow<TimetableUiState> = _timetable.asStateFlow()

    private val _cloud = MutableStateFlow(CloudUiState(reminderEnabled = true))
    val cloud: StateFlow<CloudUiState> = _cloud.asStateFlow()

    private val _roomTimetable = MutableStateFlow(RoomTimetableUiState())
    val roomTimetable: StateFlow<RoomTimetableUiState> = _roomTimetable.asStateFlow()

    @Volatile
    private var sessionToken: String? = null

    @Volatile
    private var sessionUser: String? = null

    @Volatile
    private var sessionPassword: String? = null

    private var authJob: Job? = null
    private var refreshJob: Job? = null
    private var prefetchJob: Job? = null
    private var courseJob: Job? = null
    private var timetableJob: Job? = null
    private var weekJob: Job? = null
    private var noticeSequence = 0L

    private val jwglWebClient = JwglWebClient()
    private val cloudAuthClient = UCloudAuthClient()
    @Volatile
    private var cloudClient: UCloudClient? = null
    @Volatile
    private var cloudCookies: Map<String, String> = emptyMap()
    @Volatile
    private var savedCloudCredentials: Credentials? = null
    @Volatile
    private var cloudRecoveryError: String? = null
    private var cloudAutoLoginJob: Job? = null
    private var cloudJob: Job? = null
    private var cloudCourseJob: Job? = null
    private var cloudAssignmentJob: Job? = null
    private var cloudPreviewJob: Job? = null
    private var gradesJob: Job? = null
    private val roomTimetableJobs = mutableMapOf<String, Job?>()
    private var pendingCloudIntent = false

    init {
        val now = System.currentTimeMillis()
        val savedCampus = Campus.fromId(localStore.lastCampusId())
        val today = BeijingTime.dateString(now)
        val cached = localStore.loadCampusData(savedCampus.id, today)
        _state.value = AppUiState(
            screen = AppScreen.RESTORING,
            campus = savedCampus,
            favorites = localStore.favorites(),
            dataByCampus = if (cached != null) mapOf(savedCampus.id to cached) else emptyMap(),
            selectedSlots = SlotTimes.defaultSelection(BeijingTime.minutesOfDay(now)),
            nowMillis = now,
        )
        _roomCourses.value = RoomCoursesUiState(
            campus = savedCampus,
            date = today,
            weekDates = CourseDates.weekDatesFor(today, now),
        )
        _cloud.value = CloudUiState(
            reminderEnabled = localStore.assignmentReminderEnabled(),
            autoLoginEnabled = localStore.cloudAutoLoginEnabled(),
        )
        restoreCloudSession()
        restoreSession()
        startTicker()
    }

    private fun restoreCloudSession() {
        viewModelScope.launch {
            val (raw, credentials) = withContext(Dispatchers.IO) {
                secureStore.loadCloudCookies() to secureStore.loadCloudCredentials()
            }
            savedCloudCredentials = credentials
            val autoLogin = localStore.cloudAutoLoginEnabled()
            val cookies = UCloudClient.deserializeCookies(raw)
            _cloud.update {
                it.copy(
                    autoLoginEnabled = autoLogin,
                    savedCloudAccount = credentials?.userNo,
                )
            }
            if (cookies[UCloudClient.TOKEN_KEY].isNullOrBlank()) return@launch
            cloudCookies = cookies
            cloudClient = buildCloudClient(cookies)
            _cloud.update { it.copy(sessionPresent = true) }
            if (_state.value.screen == AppScreen.MAIN) maybeRefreshCloudForReminder()
        }
    }

    private fun restoreSession() {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { secureStore.load() }
            if (saved == null) {
                _state.update { current ->
                    current.copy(
                        screen = AppScreen.LOGIN,
                        login = current.login.copy(
                            userNo = "",
                            password = "",
                            rememberMe = true,
                            isSubmitting = false,
                            error = null,
                        ),
                        rememberedLogin = false,
                        nowMillis = System.currentTimeMillis(),
                    )
                }
                return@launch
            }
            _state.update { current ->
                current.copy(
                    screen = AppScreen.RESTORING,
                    rememberedLogin = true,
                    login = current.login.copy(
                        userNo = saved.userNo,
                        password = saved.password,
                        rememberMe = true,
                        isSubmitting = true,
                        error = null,
                    ),
                )
            }
            launchAuthentication(
                userNo = saved.userNo,
                password = saved.password,
                rememberMe = true,
                fromRestore = true,
            )
        }
    }

    fun onLoginUserChange(value: String) {
        _state.update { current ->
            current.copy(
                login = current.login.copy(
                    userNo = value.take(32),
                    error = null,
                ),
            )
        }
    }

    fun onLoginPasswordChange(value: String) {
        _state.update { current ->
            current.copy(
                login = current.login.copy(
                    password = value.take(128),
                    error = null,
                ),
            )
        }
    }

    fun toggleRememberMe() {
        _state.update { current ->
            current.copy(login = current.login.copy(rememberMe = !current.login.rememberMe))
        }
    }

    fun togglePasswordVisible() {
        _state.update { current ->
            current.copy(login = current.login.copy(passwordVisible = !current.login.passwordVisible))
        }
    }

    fun submitLogin() {
        val current = _state.value
        if (current.login.isSubmitting) return
        val userNo = current.login.userNo.trim()
        val password = current.login.password
        val validationError = when {
            userNo.isEmpty() -> "请输入学号"
            password.isEmpty() -> "请输入密码"
            else -> null
        }
        if (validationError != null) {
            _state.update { it.copy(login = it.login.copy(error = validationError)) }
            return
        }
        _state.update {
            it.copy(
                login = it.login.copy(
                    userNo = userNo,
                    isSubmitting = true,
                    error = null,
                ),
            )
        }
        launchAuthentication(
            userNo = userNo,
            password = password,
            rememberMe = current.login.rememberMe,
            fromRestore = false,
        )
    }

    private fun launchAuthentication(
        userNo: String,
        password: String,
        rememberMe: Boolean,
        fromRestore: Boolean,
    ) {
        if (authJob?.isActive == true) return
        authJob = viewModelScope.launch {
            try {
                val token = withContext(Dispatchers.IO) { api.login(userNo, password) }
                sessionToken = token
                sessionUser = userNo
                sessionPassword = password

                val savedSecurely = if (rememberMe) {
                    withContext(Dispatchers.IO) { secureStore.save(userNo, password) }
                } else {
                    withContext(Dispatchers.IO) { secureStore.clear() }
                    savedCloudCredentials = null
                    cloudRecoveryError = null
                    false
                }

                val now = System.currentTimeMillis()
                val today = BeijingTime.dateString(now)
                val campus = _state.value.campus
                val cached = withContext(Dispatchers.IO) {
                    localStore.loadCampusData(campus.id, today)
                }
                courseJob?.cancel(); courseJob = null
                timetableJob?.cancel(); timetableJob = null
                weekJob?.cancel(); weekJob = null
                _roomCourses.value = RoomCoursesUiState(
                    campus = campus,
                    date = today,
                    weekDates = CourseDates.weekDatesFor(today, now),
                )
                _timetable.value = TimetableUiState()
                if (!fromRestore) {
                    // 新的账号登录：清空上一个账号的网页教务 / 教学云 / 教室课表会话。
                    // 若教学云加密保存的账号与当前教务账号不同，也一并清除，避免跨账号自动登录。
                    val savedCloudAccount = savedCloudCredentials?.userNo
                    val differentCloudAccount = savedCloudAccount != null &&
                        !savedCloudAccount.equals(userNo, ignoreCase = true)
                    resetCloudState(
                        clearStoredCookies = true,
                        clearSavedCredentials = differentCloudAccount,
                    )
                    jwglWebClient.clearSession()
                    clearRoomTimetableState()
                }
                val openCloudAfterLogin = pendingCloudIntent
                pendingCloudIntent = false

                _state.update { s ->
                    s.copy(
                        screen = AppScreen.MAIN,
                        tab = if (openCloudAfterLogin) MainTab.CLOUD else MainTab.CLASSROOMS,
                        campus = campus,
                        login = s.login.copy(
                            isSubmitting = false,
                            error = null,
                            password = "",
                        ),
                        rememberedLogin = rememberMe && savedSecurely,
                        dataByCampus = if (cached != null) {
                            s.dataByCampus + (campus.id to cached)
                        } else {
                            s.dataByCampus
                        },
                        selectedSlots = SlotTimes.defaultSelection(
                            BeijingTime.minutesOfDay(now),
                        ),
                        building = null,
                        minCapacity = null,
                        query = "",
                        favoritesOnly = false,
                        loadError = null,
                        loadingCampusId = null,
                        nowMillis = now,
                        notice = if (rememberMe && !savedSecurely) {
                            UiNotice(++noticeSequence, "系统密钥库暂时不可用，本次登录信息未保存")
                        } else {
                            s.notice
                        },
                    )
                }
                loadCampus(campus.id, userInitiated = false)
                if (openCloudAfterLogin) {
                    _cloud.update { it.copy(tab = CloudTab.ASSIGNMENTS) }
                    ensureCloudLoaded()
                } else {
                    maybeRefreshCloudForReminder()
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val authError = error is ApiException && error.isAuthError
                if (authError) {
                    withContext(Dispatchers.IO) { secureStore.clear() }
                }
                val message = friendlyMessage(error)
                _state.update { s ->
                    s.copy(
                        screen = AppScreen.LOGIN,
                        loadingCampusId = null,
                        rememberedLogin = if (authError) false else s.rememberedLogin,
                        login = s.login.copy(
                            userNo = s.login.userNo.ifBlank { userNo },
                            password = if (fromRestore && authError) "" else s.login.password,
                            isSubmitting = false,
                            error = if (fromRestore && authError) {
                                "已保存的登录信息已失效，请重新输入密码。"
                            } else {
                                message
                            },
                        ),
                        nowMillis = System.currentTimeMillis(),
                    )
                }
            }
        }
    }

    fun refreshCurrent() {
        val current = _state.value
        if (current.screen != AppScreen.MAIN) return
        if (current.loadingCampusId != null) return
        loadCampus(current.campus.id, userInitiated = true)
    }

    fun switchCampus(campus: Campus) {
        val current = _state.value
        if (current.campus == campus) return
        refreshJob?.cancel()
        prefetchJob?.cancel()
        val now = System.currentTimeMillis()
        val today = BeijingTime.dateString(now)
        val cached = localStore.loadCampusData(campus.id, today)
        localStore.saveLastCampusId(campus.id)
        _state.update { s ->
            s.copy(
                campus = campus,
                building = null,
                minCapacity = null,
                query = "",
                favoritesOnly = false,
                loadError = null,
                loadingCampusId = null,
                dataByCampus = if (cached != null) s.dataByCampus + (campus.id to cached) else s.dataByCampus,
                nowMillis = now,
            )
        }
        if (_state.value.screen == AppScreen.MAIN) {
            val isFresh = cached != null && now - cached.fetchedAt <= CACHE_TTL_MS
            if (!isFresh) {
                loadCampus(campus.id, userInitiated = false)
            }
        }
    }

    private fun loadCampus(campusId: String, userInitiated: Boolean) {
        if (_state.value.screen != AppScreen.MAIN) return
        refreshJob?.cancel()
        prefetchJob?.cancel()
        refreshJob = viewModelScope.launch {
            _state.update { s ->
                if (s.screen == AppScreen.MAIN) {
                    s.copy(loadingCampusId = campusId, loadError = null)
                } else {
                    s
                }
            }
            try {
                val result = withContext(Dispatchers.IO) { fetchCampus(campusId) }
                withContext(Dispatchers.IO) { localStore.saveCampusData(result) }
                val campus = Campus.fromId(campusId)
                _state.update { s ->
                    val updatedMap = s.dataByCampus + (campusId to result)
                    val validBuildings = RoomRules.buildingsInOrder(result.rooms, campus)
                    val updatedBuilding = s.building?.takeIf { it in validBuildings }
                    s.copy(
                        dataByCampus = updatedMap,
                        loadingCampusId = if (s.loadingCampusId == campusId) null else s.loadingCampusId,
                        loadError = if (s.campus.id == campusId) null else s.loadError,
                        building = if (s.campus.id == campusId) updatedBuilding else s.building,
                        nowMillis = System.currentTimeMillis(),
                    )
                }
                syncCoursesWithCampusData(campusId, result)
                prefetchOtherCampus(campusId)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (error is ApiException && error.isAuthError) {
                    expireSession()
                    return@launch
                }
                val message = friendlyMessage(error)
                _state.update { s ->
                    if (s.loadingCampusId == campusId) {
                        s.copy(
                            loadingCampusId = null,
                            loadError = message,
                            nowMillis = System.currentTimeMillis(),
                        )
                    } else {
                        s
                    }
                }
            }
        }
    }

    private suspend fun fetchCampus(
        campusId: String,
        requestDate: String = BeijingTime.dateString(),
    ): CampusDayData {
        val user = sessionUser ?: throw ApiException("登录已过期，请重新登录。", isAuthError = true)
        val pass = sessionPassword ?: throw ApiException("登录已过期，请重新登录。", isAuthError = true)
        val campus = Campus.fromId(campusId)

        var token = sessionToken
        if (token.isNullOrBlank()) {
            token = api.login(user, pass)
            sessionToken = token
        }

        val payloads = try {
            fetchIdleSlots(token, campusId, requestDate)
        } catch (error: ApiException) {
            if (!error.isAuthError) throw error
            val refreshedToken = api.login(user, pass)
            sessionToken = refreshedToken
            fetchIdleSlots(refreshedToken, campusId, requestDate)
        }
        val now = System.currentTimeMillis()
        return ClassroomParser.parseIdleSlots(
            payloads = payloads,
            campus = campus,
            date = requestDate,
            fetchedAt = now,
        )
    }

    /**
     * 并行查询 14 个节次的空闲教室，最多同时 6 个 HTTP 请求。
     * 单个节次遇到非鉴权类网络错误时重试一次；鉴权失败直接抛出，由调用方统一重登后重试。
     */
    private suspend fun fetchIdleSlots(
        token: String,
        campusId: String,
        date: String,
    ): Map<Int, JSONObject> = coroutineScope {
        val semaphore = Semaphore(SLOT_FETCH_CONCURRENCY)
        val deferred = (0 until SlotTimes.all.size).map { index ->
            async(Dispatchers.IO) {
                val nodeId = (index + 1).toString().padStart(2, '0')
                semaphore.withPermit {
                    try {
                        api.fetchIdleClassroomSlot(token, campusId, date, nodeId)
                    } catch (error: ApiException) {
                        if (error.isAuthError) throw error
                        delay(120L)
                        api.fetchIdleClassroomSlot(token, campusId, date, nodeId)
                    }
                }
            }
        }
        deferred.awaitAll().mapIndexed { index, payload -> index to payload }.toMap()
    }

    /** 当前校区加载完成后，在后台预取另一校区，切换校区时可直接命中缓存。 */
    private fun prefetchOtherCampus(loadedCampusId: String) {
        val other = Campus.entries.firstOrNull { it.id != loadedCampusId } ?: return
        if (_state.value.screen != AppScreen.MAIN) return
        prefetchJob?.cancel()
        prefetchJob = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { fetchCampus(other.id) }
                withContext(Dispatchers.IO) { localStore.saveCampusData(result) }
                _state.update { s ->
                    if (s.screen == AppScreen.MAIN) {
                        s.copy(dataByCampus = s.dataByCampus + (other.id to result))
                    } else {
                        s
                    }
                }
                syncCoursesWithCampusData(other.id, result)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // 后台预取失败不打扰当前校区；用户切换过去时会走正常的加载与错误提示。
            }
        }
    }

    private suspend fun expireSession() {
        prefetchJob?.cancel()
        courseJob?.cancel(); courseJob = null
        timetableJob?.cancel(); timetableJob = null
        weekJob?.cancel(); weekJob = null
        val account = sessionUser ?: _state.value.login.userNo
        sessionToken = null
        sessionUser = null
        sessionPassword = null
        withContext(Dispatchers.IO) {
            secureStore.clear()
            localStore.clearClassroomCache()
        }
        val now = System.currentTimeMillis()
        _roomCourses.value = RoomCoursesUiState(
            campus = _state.value.campus,
            date = BeijingTime.dateString(now),
            weekDates = CourseDates.weekDatesFor(BeijingTime.dateString(now), now),
        )
        _timetable.value = TimetableUiState()
        _state.update { s ->
            s.copy(
                screen = AppScreen.LOGIN,
                tab = MainTab.CLASSROOMS,
                loadingCampusId = null,
                loadError = null,
                dataByCampus = emptyMap(),
                rememberedLogin = false,
                login = LoginFormState(
                    userNo = account,
                    password = "",
                    rememberMe = true,
                    isSubmitting = false,
                    error = "登录状态已过期，请重新输入密码。",
                ),
                building = null,
                minCapacity = null,
                query = "",
                favoritesOnly = false,
                nowMillis = now,
            )
        }
    }

    fun onAppResumed() {
        val now = System.currentTimeMillis()
        val current = _state.value
        _state.update { it.copy(nowMillis = now) }
        if (current.screen != AppScreen.MAIN) return
        if (current.tab == MainTab.COURSES) ensureCoursesLoaded()
        if (current.tab == MainTab.CLOUD) {
            val cloud = _cloud.value
            val loadedAt = cloud.loadedAt
            if (cloud.sessionPresent && (loadedAt == null || now - loadedAt > CLOUD_REFRESH_MS)) {
                if (!cloud.loading) refreshCloudInternal(silent = cloud.user != null)
            }
        }
        if (current.loadingCampusId != null) return
        val today = BeijingTime.dateString(now)
        val data = current.dataByCampus[current.campus.id]?.takeIf { it.date == today }
        val needsRefresh = data == null || now - data.fetchedAt > CACHE_TTL_MS
        if (needsRefresh) {
            loadCampus(current.campus.id, userInitiated = false)
        }
    }

    private fun startTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                val now = System.currentTimeMillis()
                val previous = _state.value
                val oldDate = BeijingTime.dateString(previous.nowMillis)
                val newDate = BeijingTime.dateString(now)
                if (oldDate != newDate) {
                    _state.update { s ->
                        s.copy(
                            nowMillis = now,
                            dataByCampus = s.dataByCampus.filterValues { it.date == newDate },
                            selectedSlots = SlotTimes.defaultSelection(BeijingTime.minutesOfDay(now)),
                            building = null,
                            minCapacity = null,
                            query = "",
                            favoritesOnly = false,
                        )
                    }
                    val latest = _state.value
                    courseJob?.cancel(); courseJob = null
                    timetableJob?.cancel(); timetableJob = null
                    weekJob?.cancel(); weekJob = null
                    _roomCourses.value = RoomCoursesUiState(
                        campus = latest.campus,
                        date = newDate,
                        weekDates = CourseDates.weekDatesFor(newDate, now),
                    )
                    _timetable.value = TimetableUiState()
                    if (latest.screen == AppScreen.MAIN) {
                        if (latest.loadingCampusId == null) {
                            loadCampus(latest.campus.id, userInitiated = false)
                        }
                        if (latest.tab == MainTab.COURSES) ensureCoursesLoaded()
                        if (latest.tab == MainTab.CLOUD && _cloud.value.tab == CloudTab.TIMETABLE) {
                            ensureTimetableLoaded()
                        }
                    }
                } else {
                    _state.update { it.copy(nowMillis = now) }
                }
            }
        }
    }

    fun toggleSlot(slotIndex: Int) {
        if (slotIndex !in SlotTimes.all.indices) return
        _state.update { s ->
            val next = if (slotIndex in s.selectedSlots) {
                s.selectedSlots - slotIndex
            } else {
                s.selectedSlots + slotIndex
            }
            s.copy(selectedSlots = next)
        }
    }

    fun selectCurrentSlot() {
        val current = SlotTimes.currentIndex(BeijingTime.minutesOfDay(System.currentTimeMillis()))
        if (current != null) {
            _state.update { it.copy(selectedSlots = setOf(current)) }
        }
    }

    fun selectAllSlots() {
        _state.update { it.copy(selectedSlots = SlotTimes.allIndices) }
    }

    fun clearSlots() {
        _state.update { it.copy(selectedSlots = emptySet()) }
    }

    fun setBuilding(building: String?) {
        _state.update { it.copy(building = building) }
    }

    fun setMinCapacity(capacity: Int?) {
        _state.update { it.copy(minCapacity = capacity) }
    }

    fun setQuery(value: String) {
        _state.update { it.copy(query = value.take(30)) }
    }

    fun toggleFavoritesOnly() {
        _state.update { it.copy(favoritesOnly = !it.favoritesOnly) }
    }

    fun resetFilters() {
        val now = System.currentTimeMillis()
        _state.update { s ->
            s.copy(
                selectedSlots = SlotTimes.defaultSelection(BeijingTime.minutesOfDay(now)),
                building = null,
                minCapacity = null,
                query = "",
                favoritesOnly = false,
                nowMillis = now,
            )
        }
    }

    fun toggleFavorite(room: Room) {
        toggleFavoriteForCampus(_state.value.campus, room)
    }

    fun toggleFavoriteForCampus(campus: Campus, room: Room) {
        val key = RoomRules.favoriteKey(campus.id, room.id)
        _state.update { s ->
            val next = if (key in s.favorites) s.favorites - key else s.favorites + key
            localStore.saveFavorites(next)
            s.copy(favorites = next)
        }
    }

    fun selectTab(tab: MainTab) {
        val previous = _state.value.tab
        if (tab == MainTab.CLOUD && previous == MainTab.CLOUD && _state.value.screen == AppScreen.MAIN) {
            // 再次点击底部「教学云」：先回到课程/作业列表。
            if (_cloud.value.selectedAssignmentId != null) {
                closeCloudAssignment()
            } else if (_cloud.value.selectedCourseId != null) {
                closeCloudCourse()
            } else if (_cloud.value.tab != CloudTab.COURSES) {
                _cloud.update { it.copy(tab = CloudTab.COURSES) }
                ensureCloudLoaded()
            }
            return
        }
        _state.update { it.copy(tab = tab) }
        if (_state.value.screen != AppScreen.MAIN) return
        when (tab) {
            MainTab.COURSES -> ensureCoursesLoaded()
            MainTab.CLOUD -> when (_cloud.value.tab) {
                CloudTab.TIMETABLE -> ensureTimetableLoaded()
                CloudTab.GRADES -> ensureGradesLoaded()
                else -> ensureCloudLoaded()
            }
            else -> Unit
        }
    }

    fun clearCache() {
        val current = _state.value
        if (current.screen != AppScreen.MAIN) return
        refreshJob?.cancel()
        prefetchJob?.cancel()
        courseJob?.cancel(); courseJob = null
        timetableJob?.cancel(); timetableJob = null
        weekJob?.cancel(); weekJob = null
        clearRoomTimetableState()
        gradesJob?.cancel(); gradesJob = null
        _cloud.update { it.copy(grades = null, gradesError = null, gradesLoading = false) }
        val clearedAt = System.currentTimeMillis()
        _roomCourses.value = RoomCoursesUiState(
            campus = _roomCourses.value.campus,
            date = BeijingTime.dateString(clearedAt),
            weekDates = CourseDates.weekDatesFor(BeijingTime.dateString(clearedAt), clearedAt),
        )
        _timetable.value = TimetableUiState()
        viewModelScope.launch {
            withContext(Dispatchers.IO) { localStore.clearClassroomCache() }
            val now = System.currentTimeMillis()
            _state.update { s ->
                s.copy(
                    dataByCampus = emptyMap(),
                    building = null,
                    minCapacity = null,
                    query = "",
                    favoritesOnly = false,
                    loadError = null,
                    loadingCampusId = null,
                    nowMillis = now,
                    notice = UiNotice(++noticeSequence, "缓存已清除，正在重新获取"),
                )
            }
            loadCampus(_state.value.campus.id, userInitiated = false)
            if (_state.value.tab == MainTab.CLOUD && _cloud.value.tab == CloudTab.TIMETABLE) {
                ensureTimetableLoaded()
            }
        }
    }

    fun logout(clearAll: Boolean) {
        val keepCampus = _state.value.campus
        val keepFavorites = _state.value.favorites
        refreshJob?.cancel()
        prefetchJob?.cancel()
        authJob?.cancel()
        courseJob?.cancel(); courseJob = null
        timetableJob?.cancel(); timetableJob = null
        weekJob?.cancel(); weekJob = null
        cloudJob?.cancel(); cloudJob = null
        cloudCourseJob?.cancel(); cloudCourseJob = null
        cloudAssignmentJob?.cancel(); cloudAssignmentJob = null
        cloudPreviewJob?.cancel(); cloudPreviewJob = null
        gradesJob?.cancel(); gradesJob = null
        jwglWebClient.clearSession()
        clearRoomTimetableState()
        resetCloudState(clearStoredCookies = true)
        pendingCloudIntent = false
        appContext?.let { AssignmentNotifier.cancel(it) }
        sessionToken = null
        sessionUser = null
        sessionPassword = null
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                secureStore.clear()
                localStore.clearClassroomCache()
                if (clearAll) localStore.clearAll()
            }
            val now = System.currentTimeMillis()
            val nextCampus = if (clearAll) Campus.WEST else keepCampus
            _roomCourses.value = RoomCoursesUiState(
                campus = nextCampus,
                date = BeijingTime.dateString(now),
                weekDates = CourseDates.weekDatesFor(BeijingTime.dateString(now), now),
            )
            _timetable.value = TimetableUiState()
            _state.update { s ->
                AppUiState(
                    screen = AppScreen.LOGIN,
                    campus = nextCampus,
                    favorites = if (clearAll) emptySet() else keepFavorites,
                    selectedSlots = SlotTimes.defaultSelection(BeijingTime.minutesOfDay(now)),
                    nowMillis = now,
                    notice = UiNotice(
                        ++noticeSequence,
                        if (clearAll) "本地数据已清除" else "已退出登录",
                    ),
                )
            }
        }
    }

    // ---------------------------------------------------------------------
    // 教室课程（在 v1.1.0 的 14 节空闲矩阵上增加占用与本人课程名）
    // ---------------------------------------------------------------------

    /** 从空教室详情直接进入该教室的课程视图，复用已加载的数据，不重复请求。 */
    fun openRoomFromHome(room: Room) {
        val main = _state.value
        val today = BeijingTime.dateString(main.nowMillis)
        val data = main.dataByCampus[main.campus.id]?.takeIf { it.date == today }
        val key = "${main.campus.id}|$today"
        _roomCourses.update { s ->
            s.copy(
                campus = main.campus,
                date = today,
                weekDates = CourseDates.weekDatesFor(today, main.nowMillis),
                data = if (data != null) s.data + (key to data) else s.data,
                building = null,
                query = "",
                selectedRoomId = room.id,
                pendingRoomKey = null,
                error = null,
            )
        }
        _state.update { it.copy(tab = MainTab.COURSES) }
        ensureCoursesLoaded()
    }

    /** 从个人课表课程详情跳到对应教室当天安排；支持任意已查看的教学周日期。 */
    fun openRoomFromTimetable(course: Course, dateIso: String) {
        val roomKey = course.roomKey ?: return
        if (dateIso.isBlank()) return
        val campus = if (roomKey.startsWith("教学实验综合楼") || roomKey.startsWith("智慧教学楼")) {
            Campus.SHAHE
        } else {
            Campus.WEST
        }
        val now = System.currentTimeMillis()
        _roomCourses.update { s ->
            s.copy(
                campus = campus,
                date = dateIso,
                weekDates = CourseDates.weekDatesFor(dateIso, now),
                building = null,
                query = "",
                selectedRoomId = null,
                pendingRoomKey = roomKey,
                error = null,
            )
        }
        _state.update { it.copy(tab = MainTab.COURSES) }
        ensureCoursesLoaded()
    }

    fun selectCoursesCampus(campus: Campus) {
        if (_roomCourses.value.campus == campus) return
        _roomCourses.update {
            it.copy(
                campus = campus,
                building = null,
                query = "",
                selectedRoomId = null,
                pendingRoomKey = null,
                error = null,
            )
        }
        ensureCoursesLoaded()
    }

    fun selectCoursesDate(date: String) {
        if (date.isBlank()) return
        val now = System.currentTimeMillis()
        _roomCourses.update {
            it.copy(
                date = date,
                weekDates = CourseDates.weekDatesFor(date, now),
                building = null,
                query = "",
                selectedRoomId = null,
                pendingRoomKey = null,
                error = null,
            )
        }
        ensureCoursesLoaded()
    }

    fun shiftCoursesWeek(deltaWeeks: Int) {
        val current = _roomCourses.value
        val base = current.date.ifBlank { BeijingTime.dateString() }
        selectCoursesDate(CourseDates.shiftWeek(base, deltaWeeks))
    }

    fun backToTodayCourses() {
        selectCoursesDate(BeijingTime.dateString())
    }

    fun setCoursesBuilding(building: String?) {
        _roomCourses.update { it.copy(building = building) }
    }

    fun setCoursesQuery(query: String) {
        _roomCourses.update { it.copy(query = query.take(30)) }
    }

    fun selectCourseRoom(roomId: String) {
        _roomCourses.update { it.copy(selectedRoomId = roomId, pendingRoomKey = null) }
    }

    fun closeCourseRoom() {
        _roomCourses.update { it.copy(selectedRoomId = null, pendingRoomKey = null) }
    }

    fun refreshCourses() {
        val current = _roomCourses.value
        if (current.date.isBlank()) return
        loadCourseRooms(current.campus.id, current.date, force = true)
        ensureTimetableLoaded()
    }

    fun ensureCoursesLoaded() {
        if (_state.value.screen != AppScreen.MAIN) return
        val now = System.currentTimeMillis()
        val today = BeijingTime.dateString(now)
        val before = _roomCourses.value
        val date = before.date.ifBlank { today }
        val weekDates = CourseDates.weekDatesFor(date, now)
        if (before.date != date || before.weekDates != weekDates) {
            _roomCourses.update { it.copy(date = date, weekDates = weekDates) }
        }
        val state = _roomCourses.value
        val key = "${state.campus.id}|${state.date}"
        if (state.date == today) {
            val mainData = _state.value.dataByCampus[state.campus.id]?.takeIf { it.date == today }
            if (mainData != null && state.data[key]?.fetchedAt != mainData.fetchedAt) {
                _roomCourses.update { it.copy(data = it.data + (key to mainData)) }
            }
        }
        val current = _roomCourses.value
        val cached = current.data[key]
        val fresh = cached != null && now - cached.fetchedAt <= CACHE_TTL_MS
        if ((cached == null || !fresh) && current.loadingKey != key) {
            loadCourseRooms(current.campus.id, current.date, force = false)
        }
        // 课表数据用于叠加「本人的课程名」；后台加载，不阻塞教室列表。
        ensureTimetableLoaded()
    }

    private fun loadCourseRooms(campusId: String, date: String, force: Boolean) {
        if (_state.value.screen != AppScreen.MAIN) return
        val key = "$campusId|$date"
        if (!force) {
            val cached = _roomCourses.value.data[key]
            if (cached != null && System.currentTimeMillis() - cached.fetchedAt <= CACHE_TTL_MS) return
        }
        courseJob?.cancel()
        _roomCourses.update { s ->
            s.copy(
                loadingKey = key,
                error = if (s.campus.id == campusId && s.date == date) null else s.error,
            )
        }
        courseJob = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { fetchCampus(campusId, date) }
                val now = System.currentTimeMillis()
                if (date == BeijingTime.dateString(now)) {
                    withContext(Dispatchers.IO) { localStore.saveCampusData(result) }
                    _state.update { s ->
                        if (s.screen == AppScreen.MAIN) {
                            s.copy(dataByCampus = s.dataByCampus + (campusId to result), nowMillis = now)
                        } else {
                            s
                        }
                    }
                }
                _roomCourses.update { s ->
                    s.copy(
                        data = s.data + (key to result),
                        loadingKey = if (s.loadingKey == key) null else s.loadingKey,
                        error = if (s.campus.id == campusId && s.date == date) null else s.error,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (error is ApiException && error.isAuthError) {
                    expireSession()
                    return@launch
                }
                val message = friendlyMessage(error)
                _roomCourses.update { s ->
                    if (s.campus.id == campusId && s.date == date) {
                        s.copy(
                            loadingKey = if (s.loadingKey == key) null else s.loadingKey,
                            error = message,
                        )
                    } else {
                        s.copy(loadingKey = if (s.loadingKey == key) null else s.loadingKey)
                    }
                }
            }
        }
    }

    private fun syncCoursesWithCampusData(campusId: String, result: CampusDayData) {
        val today = BeijingTime.dateString()
        if (result.date != today) return
        val key = "$campusId|$today"
        _roomCourses.update { s ->
            if (s.date != today) return@update s
            s.copy(
                data = s.data + (key to result),
                loadingKey = if (s.loadingKey == key) null else s.loadingKey,
                error = if (s.campus.id == campusId && s.date == today) null else s.error,
            )
        }
    }

    // ---------------------------------------------------------------------
    // 个人课表
    // ---------------------------------------------------------------------

    fun ensureTimetableLoaded() {
        if (_state.value.screen != AppScreen.MAIN) return
        val ts = _timetable.value
        if (ts.loading || ts.currentWeek != null) return
        bootstrapTimetable()
    }

    private fun bootstrapTimetable() {
        val ts = _timetable.value
        if (ts.loading) return
        timetableJob?.cancel()
        _timetable.update { it.copy(loading = true, error = null, weekError = null) }
        timetableJob = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    runWithSession { token ->
                        val modeId = api.fetchDefaultTimeMode(token)
                        val weeks = api.fetchTeachingWeeks(token)
                        val current = api.fetchCurriculum(token, "", modeId)
                        TimetableBootstrap(modeId, weeks, current)
                    }
                }
                _timetable.update { s ->
                    s.copy(
                        loading = false,
                        modeId = result.modeId,
                        weeks = result.weeks,
                        currentWeek = result.current.currentWeek,
                        selectedWeek = result.current.week,
                        curricula = s.curricula + (result.current.week to result.current),
                        loadingWeek = null,
                        error = null,
                        weekError = null,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (error is ApiException && error.isAuthError) {
                    expireSession()
                    return@launch
                }
                val message = friendlyMessage(error)
                _timetable.update { s ->
                    if (s.currentWeek == null) s.copy(loading = false, error = message) else s
                }
            }
        }
    }

    fun refreshTimetable() {
        val ts = _timetable.value
        if (ts.loading) return
        val modeId = ts.modeId
        val week = ts.selectedWeek ?: ts.currentWeek
        if (modeId != null && week != null) {
            _timetable.update { it.copy(curricula = it.curricula - week, weekError = null, error = null) }
            loadTimetableWeek(week)
        } else {
            _timetable.update { it.copy(error = null) }
            bootstrapTimetable()
        }
    }

    fun selectTimetableWeek(week: Int) {
        val ts = _timetable.value
        if (ts.currentWeek == null) {
            ensureTimetableLoaded()
            return
        }
        val minWeek = ts.weeks.minOrNull() ?: 1
        val maxWeek = ts.weeks.maxOrNull() ?: (ts.curriculum?.maxWeek ?: 22)
        val target = week.coerceIn(minWeek, maxWeek)
        if (target == ts.selectedWeek && ts.curricula[target] != null) return
        val cached = ts.curricula[target]
        if (cached != null) {
            weekJob?.cancel(); weekJob = null
            _timetable.update { it.copy(selectedWeek = target, loadingWeek = null, weekError = null) }
            return
        }
        loadTimetableWeek(target)
    }

    fun stepTimetableWeek(delta: Int) {
        val ts = _timetable.value
        val base = ts.selectedWeek ?: ts.currentWeek ?: return
        selectTimetableWeek(base + delta)
    }

    fun backToCurrentWeek() {
        val current = _timetable.value.currentWeek ?: return
        selectTimetableWeek(current)
    }

    private fun loadTimetableWeek(week: Int) {
        val modeId = _timetable.value.modeId
        if (modeId == null) {
            bootstrapTimetable()
            return
        }
        weekJob?.cancel()
        _timetable.update { it.copy(selectedWeek = week, loadingWeek = week, weekError = null) }
        weekJob = viewModelScope.launch {
            try {
                val curriculum = withContext(Dispatchers.IO) {
                    runWithSession { token -> api.fetchCurriculum(token, week.toString(), modeId) }
                }
                _timetable.update { s ->
                    val updated = s.curricula + (week to curriculum)
                    if (s.selectedWeek == week && s.loadingWeek == week) {
                        s.copy(curricula = updated, loadingWeek = null, weekError = null)
                    } else {
                        s.copy(
                            curricula = updated,
                            loadingWeek = if (s.loadingWeek == week) null else s.loadingWeek,
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (error is ApiException && error.isAuthError) {
                    expireSession()
                    return@launch
                }
                val message = friendlyMessage(error)
                _timetable.update { s ->
                    if (s.selectedWeek == week && s.loadingWeek == week) {
                        s.copy(loadingWeek = null, weekError = message)
                    } else {
                        s.copy(loadingWeek = if (s.loadingWeek == week) null else s.loadingWeek)
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // 教室完整课表（网页版强智教务：整栋楼的学期课表，按周过滤）
    // ---------------------------------------------------------------------

    fun ensureRoomTimetable(campusId: String, building: String) {
        loadRoomTimetable(campusId, building, force = false)
    }

    fun reloadRoomTimetable(campusId: String, building: String) {
        loadRoomTimetable(campusId, building, force = true)
    }

    private fun loadRoomTimetable(campusId: String, building: String, force: Boolean) {
        if (_state.value.screen != AppScreen.MAIN) return
        val target = RoomTimetableCatalog.resolve(campusId, building) ?: return
        val key = target.cacheKey
        val current = _roomTimetable.value
        if (!force) {
            val fetchedAt = current.fetchedAt[key]
            if (current.tables.containsKey(key) && fetchedAt != null &&
                System.currentTimeMillis() - fetchedAt <= ROOM_TIMETABLE_TTL_MS
            ) {
                return
            }
        }
        if (key in current.loadingKeys) return
        val user = sessionUser ?: return
        val pass = sessionPassword ?: return
        _roomTimetable.update {
            it.copy(loadingKeys = it.loadingKeys + key, errors = it.errors - key)
        }
        roomTimetableJobs[key]?.cancel()
        roomTimetableJobs[key] = viewModelScope.launch {
            try {
                val table = withContext(Dispatchers.IO) {
                    jwglWebClient.fetchBuildingTimetable(campusId, building, user, pass)
                }
                _roomTimetable.update { s ->
                    s.copy(
                        tables = s.tables + (key to table),
                        loadingKeys = s.loadingKeys - key,
                        errors = s.errors - key,
                        fetchedAt = s.fetchedAt + (key to System.currentTimeMillis()),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val message = friendlyMessage(error)
                _roomTimetable.update { s ->
                    s.copy(
                        loadingKeys = s.loadingKeys - key,
                        errors = s.errors + (key to message),
                    )
                }
            }
        }
    }

    private fun clearRoomTimetableState() {
        roomTimetableJobs.values.forEach { it?.cancel() }
        roomTimetableJobs.clear()
        _roomTimetable.value = RoomTimetableUiState()
    }

    // ---------------------------------------------------------------------
    // 教学云：课程 / 作业 / 课件 / 成绩 / 提醒
    // ---------------------------------------------------------------------

    fun openCloudLogin() {
        _cloud.update { it.copy(loginVisible = true) }
    }

    fun dismissCloudLogin() {
        _cloud.update { it.copy(loginVisible = false) }
    }

    fun logoutCloud() {
        resetCloudState(clearStoredCookies = true, clearSavedCredentials = true)
        appContext?.let { AssignmentNotifier.cancel(it) }
        _state.update { it.copy(notice = UiNotice(++noticeSequence, "已退出教学云，并清除保存的账号密码")) }
    }

    /** 教学云可见 WebView 完成 CAS 登录后，从 CookieManager 取到的 iClass-* Cookie。 */
    fun onCloudLoginCookies(
        rawCookie: String,
        username: String? = null,
        password: String? = null,
    ) {
        val keep = UCloudClient.canonicalizeCookies(UCloudClient.parseCookieString(rawCookie))
        if (keep[UCloudClient.TOKEN_KEY].isNullOrBlank()) return
        cloudAutoLoginJob?.cancel(); cloudAutoLoginJob = null
        cloudCookies = keep
        cloudClient = buildCloudClient(keep)
        cloudRecoveryError = null
        _cloud.update {
            it.copy(
                sessionPresent = true,
                loginVisible = false,
                error = null,
                autoLoginRunning = false,
                autoLoginEnabled = localStore.cloudAutoLoginEnabled(),
            )
        }
        viewModelScope.launch {
            val raw = UCloudClient.serializeCookies(keep)
            withContext(Dispatchers.IO) { secureStore.saveCloudCookies(raw) }
        }
        if (!username.isNullOrBlank() && !password.isNullOrBlank()) {
            saveCloudCredentialsInternal(username, password)
        }
        refreshCloudInternal(silent = false)
    }

    fun toggleCloudAutoLogin(enabled: Boolean) {
        localStore.setCloudAutoLoginEnabled(enabled)
        if (!enabled) {
            cloudAutoLoginJob?.cancel(); cloudAutoLoginJob = null
            savedCloudCredentials = null
            cloudRecoveryError = null
            _cloud.update {
                it.copy(
                    autoLoginEnabled = false,
                    savedCloudAccount = null,
                    autoLoginRunning = false,
                    loading = false,
                )
            }
            viewModelScope.launch {
                withContext(Dispatchers.IO) { secureStore.clearCloudCredentials() }
            }
            _state.update {
                it.copy(notice = UiNotice(++noticeSequence, "已关闭教学云自动登录，并清除已保存的账号密码"))
            }
        } else {
            _cloud.update { it.copy(autoLoginEnabled = true) }
            _state.update {
                it.copy(notice = UiNotice(++noticeSequence, "已开启教学云自动登录，登录一次后生效"))
            }
        }
    }

    fun clearCloudCredentials() {
        cloudAutoLoginJob?.cancel(); cloudAutoLoginJob = null
        savedCloudCredentials = null
        cloudRecoveryError = null
        _cloud.update {
            it.copy(
                savedCloudAccount = null,
                autoLoginRunning = false,
                loading = false,
            )
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { secureStore.clearCloudCredentials() }
        }
        _state.update {
            it.copy(notice = UiNotice(++noticeSequence, "已清除保存的教学云账号密码"))
        }
    }

    fun selectCloudTab(tab: CloudTab) {
        _cloud.update { it.copy(tab = tab) }
        when (tab) {
            CloudTab.GRADES -> ensureGradesLoaded()
            CloudTab.TIMETABLE -> ensureTimetableLoaded()
            else -> ensureCloudLoaded()
        }
    }

    /** 从教室课程页的「查看个人课表」进入教学云内的课表页。 */
    fun openCloudTimetable() {
        if (_state.value.screen != AppScreen.MAIN) return
        cloudCourseJob?.cancel(); cloudCourseJob = null
        cloudAssignmentJob?.cancel(); cloudAssignmentJob = null
        cloudPreviewJob?.cancel(); cloudPreviewJob = null
        _cloud.update {
            it.copy(
                tab = CloudTab.TIMETABLE,
                selectedCourseId = null,
                courseTree = null,
                courseTreeError = null,
                courseTreeLoading = false,
                selectedAssignmentId = null,
                assignmentDetail = null,
                preview = null,
                previewLoadingId = null,
            )
        }
        _state.update { it.copy(tab = MainTab.CLOUD) }
        ensureTimetableLoaded()
    }

    fun ensureCloudLoaded() {
        if (_state.value.screen != AppScreen.MAIN) return
        val current = _cloud.value
        if (!current.sessionPresent) {
            if (current.autoLoginEnabled && current.savedCloudAccount != null) {
                autoLoginCloudInternal()
            }
            return
        }
        if (current.user == null && !current.loading) {
            refreshCloudInternal(silent = false)
        } else if (current.tab == CloudTab.GRADES) {
            ensureGradesLoaded()
        }
    }

    fun refreshCloud() {
        if (_state.value.screen != AppScreen.MAIN) return
        val current = _cloud.value
        if (!current.sessionPresent) {
            if (current.autoLoginEnabled && (savedCloudCredentials != null || current.savedCloudAccount != null)) {
                autoLoginCloudInternal()
            } else {
                openCloudLogin()
            }
            return
        }
        refreshCloudInternal(silent = current.user != null)
    }

    /** 无有效教学云会话时，用加密保存的账号密码静默走一次原生 CAS 登录。 */
    private fun autoLoginCloudInternal() {
        if (_state.value.screen != AppScreen.MAIN) return
        if (cloudAutoLoginJob?.isActive == true) return
        if (_cloud.value.sessionPresent) return
        if (!localStore.cloudAutoLoginEnabled()) return
        if (savedCloudCredentials == null) return
        cloudAutoLoginJob?.cancel()
        _cloud.update {
            it.copy(
                autoLoginRunning = true,
                loading = true,
                error = null,
                autoLoginEnabled = localStore.cloudAutoLoginEnabled(),
                savedCloudAccount = savedCloudCredentials?.userNo,
            )
        }
        cloudAutoLoginJob = viewModelScope.launch {
            val cookies = withContext(Dispatchers.IO) { recoverCloudSessionBlocking() }
            if (cookies != null && !cookies[UCloudClient.TOKEN_KEY].isNullOrBlank()) {
                cloudCookies = cookies
                cloudClient = buildCloudClient(cookies)
                _cloud.update {
                    it.copy(
                        sessionPresent = true,
                        autoLoginRunning = false,
                        error = null,
                        savedCloudAccount = savedCloudCredentials?.userNo,
                    )
                }
                refreshCloudInternal(silent = false)
            } else {
                val message = cloudRecoveryError ?: "自动登录教学云失败，请重新登录一次。"
                _cloud.update {
                    it.copy(
                        sessionPresent = false,
                        autoLoginRunning = false,
                        loading = false,
                        error = message,
                        savedCloudAccount = savedCloudCredentials?.userNo,
                    )
                }
            }
        }
    }

    private fun maybeRefreshCloudForReminder() {
        if (_state.value.screen != AppScreen.MAIN) return
        val current = _cloud.value
        if (!current.reminderEnabled || !current.sessionPresent) return
        if (current.loading) return
        val loadedAt = current.loadedAt
        if (loadedAt != null && System.currentTimeMillis() - loadedAt <= CLOUD_REFRESH_MS) {
            handleAssignmentReminder()
            return
        }
        refreshCloudInternal(silent = true)
    }

    private fun buildCloudClient(cookies: Map<String, String>): UCloudClient {
        return UCloudClient(
            cookies = cookies,
            authRefresher = { recoverCloudSessionBlocking() },
            onSessionUpdated = { updated ->
                cloudCookies = updated
                _cloud.update { it.copy(sessionPresent = true) }
            },
        )
    }

    private fun buildCloudSessionCookies(
        session: CloudSession,
        identityOverride: String? = null,
    ): Map<String, String> {
        return UCloudClient.canonicalizeCookies(
            mapOf(
                UCloudClient.TOKEN_KEY to session.accessToken,
                UCloudClient.REFRESH_KEY to session.refreshToken,
                UCloudClient.IDENTITY_KEY to (
                    identityOverride?.takeIf { it.isNotBlank() } ?: session.identity
                    ),
                UCloudClient.EXPIRES_KEY to session.expiresAtMillis.toString(),
            ),
        )
    }

    /**
     * 在后台线程恢复教学云会话：
     * 1) 先用 refresh_token 续期（无需账号密码）；
     * 2) 续期失败且开启自动登录时，用加密保存的账号密码原生 CAS 重登。
     */
    @Synchronized
    private fun recoverCloudSessionBlocking(): Map<String, String>? {
        val current = cloudCookies
        val refreshToken = UCloudClient.refreshTokenOf(current)
        if (!refreshToken.isNullOrBlank()) {
            val refreshed = runCatching { cloudAuthClient.refresh(refreshToken) }.getOrNull()
            if (refreshed != null) {
                val cookies = buildCloudSessionCookies(
                    session = refreshed,
                    identityOverride = current[UCloudClient.IDENTITY_KEY],
                )
                cloudCookies = cookies
                cloudRecoveryError = null
                runCatching { secureStore.saveCloudCookies(UCloudClient.serializeCookies(cookies)) }
                return cookies
            }
        }
        if (!localStore.cloudAutoLoginEnabled()) {
            cloudRecoveryError = null
            return null
        }
        val creds = savedCloudCredentials
            ?: runCatching { secureStore.loadCloudCredentials() }.getOrNull()
        if (creds == null) {
            cloudRecoveryError = null
            return null
        }
        savedCloudCredentials = creds
        return try {
            val session = cloudAuthClient.login(creds.userNo, creds.password)
            val cookies = buildCloudSessionCookies(session)
            cloudCookies = cookies
            cloudRecoveryError = null
            runCatching { secureStore.saveCloudCookies(UCloudClient.serializeCookies(cookies)) }
            cookies
        } catch (error: CloudPasswordRejectedException) {
            savedCloudCredentials = null
            runCatching { secureStore.clearCloudCredentials() }
            cloudRecoveryError = "教学云保存的账号密码已失效，请重新登录。"
            null
        } catch (error: CloudManualLoginRequiredException) {
            cloudRecoveryError = error.message ?: "教学云自动登录需要验证码，请手动登录一次。"
            null
        } catch (error: CloudAuthException) {
            cloudRecoveryError = error.message ?: "自动登录教学云失败，请检查网络后重试。"
            null
        } catch (_: Exception) {
            cloudRecoveryError = "自动登录教学云失败，请稍后重试。"
            null
        }
    }

    private fun saveCloudCredentialsInternal(username: String, password: String) {
        val user = username.trim()
        val pass = password.trim()
        if (user.isBlank() || pass.isBlank()) return
        if (!localStore.cloudAutoLoginEnabled()) return
        savedCloudCredentials = Credentials(user, pass)
        cloudRecoveryError = null
        _cloud.update { it.copy(savedCloudAccount = user, autoLoginEnabled = true) }
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { secureStore.saveCloudCredentials(user, pass) }
            if (!saved) {
                savedCloudCredentials = null
                _cloud.update { it.copy(savedCloudAccount = null) }
                _state.update {
                    it.copy(notice = UiNotice(++noticeSequence, "系统密钥库暂时不可用，教学云账号密码未保存"))
                }
            }
        }
    }

    private fun ensureCloudClient(): UCloudClient {
        cloudClient?.let { return it }
        if (cloudCookies[UCloudClient.TOKEN_KEY].isNullOrBlank()) {
            throw CloudAuthException("教学云尚未登录。")
        }
        return buildCloudClient(cloudCookies).also { cloudClient = it }
    }

    private fun refreshCloudInternal(silent: Boolean) {
        if (_state.value.screen != AppScreen.MAIN) return
        val current = _cloud.value
        if (!current.sessionPresent) return
        if (cloudJob?.isActive == true) return
        _cloud.update {
            it.copy(
                loading = true,
                refreshing = silent && it.user != null,
                error = null,
                partialWarning = null,
            )
        }
        cloudJob = viewModelScope.launch {
            try {
                val client = ensureCloudClient()
                val result = withContext(Dispatchers.IO) {
                    val user = client.fetchUser()
                    val courses = client.fetchCurrentCourses()
                    val failures = java.util.concurrent.atomic.AtomicInteger(0)
                    val lists = coroutineScope {
                        courses.map { course ->
                            async(Dispatchers.IO) {
                                try {
                                    client.fetchAssignments(course, user.id)
                                } catch (error: CloudAuthException) {
                                    throw error
                                } catch (_: Exception) {
                                    failures.incrementAndGet()
                                    emptyList()
                                }
                            }
                        }.awaitAll()
                    }
                    CloudLoadData(
                        user = user,
                        courses = courses,
                        assignments = sortGlobalAssignments(lists.flatten()),
                        partialFailure = failures.get() > 0,
                    )
                }
                _cloud.update { s ->
                    s.copy(
                        sessionPresent = true,
                        user = result.user,
                        courses = result.courses,
                        assignments = result.assignments,
                        loading = false,
                        refreshing = false,
                        error = null,
                        partialWarning = if (result.partialFailure) "部分课程的作业列表加载失败，可下拉刷新重试。" else null,
                        loadedAt = System.currentTimeMillis(),
                    )
                }
                handleAssignmentReminder()
            } catch (error: CancellationException) {
                throw error
            } catch (error: CloudAuthException) {
                clearCloudSession(error.message ?: "教学云登录已过期，请重新登录。")
            } catch (error: Exception) {
                _cloud.update {
                    it.copy(loading = false, refreshing = false, error = friendlyMessage(error))
                }
            }
        }
    }

    private fun sortGlobalAssignments(list: List<CloudAssignment>): List<CloudAssignment> =
        list.sortedWith(Comparator { a, b ->
            val aTodo = a.countsAsTodo
            val bTodo = b.countsAsTodo
            if (aTodo != bTodo) return@Comparator if (aTodo) -1 else 1
            if (aTodo) {
                todoOrder.compare(a, b)
            } else {
                deadlineSortKey(b.endTime).compareTo(deadlineSortKey(a.endTime))
            }
        })

    private fun clearCloudSession(message: String) {
        val reminder = _cloud.value.reminderEnabled
        val tab = _cloud.value.tab
        val recoveryMessage = cloudRecoveryError
        cloudRecoveryError = null
        cloudAutoLoginJob?.cancel(); cloudAutoLoginJob = null
        cloudClient = null
        cloudCookies = emptyMap()
        _cloud.value = CloudUiState(
            reminderEnabled = reminder,
            tab = tab,
            error = recoveryMessage ?: message,
            autoLoginEnabled = localStore.cloudAutoLoginEnabled(),
            savedCloudAccount = savedCloudCredentials?.userNo,
        )
        viewModelScope.launch {
            withContext(Dispatchers.IO) { secureStore.clearCloudCookies() }
        }
    }

    private fun resetCloudState(
        clearStoredCookies: Boolean,
        clearSavedCredentials: Boolean = false,
    ) {
        cloudJob?.cancel(); cloudJob = null
        cloudCourseJob?.cancel(); cloudCourseJob = null
        cloudAssignmentJob?.cancel(); cloudAssignmentJob = null
        cloudPreviewJob?.cancel(); cloudPreviewJob = null
        cloudAutoLoginJob?.cancel(); cloudAutoLoginJob = null
        if (clearSavedCredentials) {
            savedCloudCredentials = null
            cloudRecoveryError = null
            viewModelScope.launch {
                withContext(Dispatchers.IO) { secureStore.clearCloudCredentials() }
            }
        }
        cloudClient = null
        cloudCookies = emptyMap()
        _cloud.value = CloudUiState(
            reminderEnabled = localStore.assignmentReminderEnabled(),
            autoLoginEnabled = localStore.cloudAutoLoginEnabled(),
            savedCloudAccount = if (clearSavedCredentials) null else savedCloudCredentials?.userNo,
        )
        if (clearStoredCookies) {
            viewModelScope.launch {
                withContext(Dispatchers.IO) { secureStore.clearCloudCookies() }
            }
        }
    }

    fun openCloudCourse(courseId: String) {
        val current = _cloud.value
        if (current.courses.none { it.id == courseId }) return
        cloudAssignmentJob?.cancel(); cloudAssignmentJob = null
        _cloud.update {
            it.copy(
                selectedCourseId = courseId,
                courseTree = null,
                courseTreeError = null,
                courseTreeLoading = false,
                selectedAssignmentId = null,
                assignmentDetail = null,
            )
        }
        loadCourseTree(courseId, force = true)
    }

    fun reloadCloudCourseTree() {
        val courseId = _cloud.value.selectedCourseId ?: return
        loadCourseTree(courseId, force = true)
    }

    fun closeCloudCourse() {
        cloudCourseJob?.cancel(); cloudCourseJob = null
        cloudAssignmentJob?.cancel(); cloudAssignmentJob = null
        _cloud.update {
            it.copy(
                selectedCourseId = null,
                courseTree = null,
                courseTreeError = null,
                courseTreeLoading = false,
                selectedAssignmentId = null,
                assignmentDetail = null,
            )
        }
    }

    private fun loadCourseTree(courseId: String, force: Boolean) {
        val current = _cloud.value
        if (!force && current.courseTree?.siteId == courseId) return
        val user = current.user ?: return
        cloudCourseJob?.cancel()
        _cloud.update { it.copy(courseTreeLoading = true, courseTreeError = null) }
        cloudCourseJob = viewModelScope.launch {
            try {
                val tree = withContext(Dispatchers.IO) {
                    ensureCloudClient().fetchCourseTree(courseId, user.id)
                }
                if (_cloud.value.selectedCourseId == courseId) {
                    _cloud.update {
                        it.copy(courseTree = tree, courseTreeLoading = false, courseTreeError = null)
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: CloudAuthException) {
                clearCloudSession(error.message ?: "教学云登录已过期，请重新登录。")
            } catch (error: Exception) {
                if (_cloud.value.selectedCourseId == courseId) {
                    _cloud.update {
                        it.copy(courseTreeLoading = false, courseTreeError = friendlyMessage(error))
                    }
                }
            }
        }
    }

    fun openCloudAssignment(assignmentId: String) {
        val current = _cloud.value
        val assignment = current.assignments.firstOrNull { it.id == assignmentId }
        val course = current.course(assignment?.siteId ?: current.selectedCourseId)
        val courseId = assignment?.siteId ?: course?.id.orEmpty()
        val courseName = assignment?.courseName ?: course?.name.orEmpty()
        val teacher = assignment?.courseTeacher ?: course?.teacherText.orEmpty()
        cloudAssignmentJob?.cancel()
        _cloud.update {
            it.copy(
                selectedAssignmentId = assignmentId,
                assignmentDetail = CloudAssignmentDetailUi(
                    assignmentId = assignmentId,
                    courseId = courseId,
                    courseName = courseName,
                    courseTeacher = teacher,
                    loading = true,
                ),
            )
        }
        loadAssignmentDetail(assignmentId, courseId, courseName, teacher)
    }

    fun retryCloudAssignment() {
        val current = _cloud.value.assignmentDetail ?: return
        openCloudAssignment(current.assignmentId)
    }

    fun closeCloudAssignment() {
        cloudAssignmentJob?.cancel(); cloudAssignmentJob = null
        _cloud.update {
            it.copy(selectedAssignmentId = null, assignmentDetail = null)
        }
    }

    private fun loadAssignmentDetail(
        assignmentId: String,
        courseId: String,
        courseName: String,
        teacher: String,
    ) {
        cloudAssignmentJob = viewModelScope.launch {
            try {
                val bundle = withContext(Dispatchers.IO) {
                    fetchAssignmentBundle(ensureCloudClient(), assignmentId, courseId, courseName, teacher)
                }
                if (_cloud.value.selectedAssignmentId == assignmentId) {
                    _cloud.update { it.copy(assignmentDetail = bundle) }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: CloudAuthException) {
                clearCloudSession(error.message ?: "教学云登录已过期，请重新登录。")
            } catch (error: Exception) {
                if (_cloud.value.selectedAssignmentId == assignmentId) {
                    _cloud.update { state ->
                        state.copy(
                            assignmentDetail = state.assignmentDetail?.copy(
                                loading = false,
                                error = friendlyMessage(error),
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun fetchAssignmentBundle(
        client: UCloudClient,
        assignmentId: String,
        courseId: String,
        courseName: String,
        teacher: String,
    ): CloudAssignmentDetailUi {
        val detail = client.fetchAssignmentDetail(assignmentId)
        val rawSubmit = client.fetchSubmitView(assignmentId)
        val effectiveStatus = if (detail.status != 0) detail.status else rawSubmit.status
        val effectiveAssignmentStatus = if (rawSubmit.assignmentStatus in listOf(0, 1, 2, 99)) {
            rawSubmit.assignmentStatus
        } else {
            detail.assignmentStatus
        }
        val submit = rawSubmit.copy(
            status = effectiveStatus,
            assignmentStatus = effectiveAssignmentStatus,
            isOvertimeCommit = detail.isOvertimeCommit,
        )
        val teacherIds = detail.teacherAttachmentIds
        val myIds = submit.attachmentIds
        val allIds = (teacherIds + myIds).distinct()
        val info = if (allIds.isEmpty()) {
            emptyMap()
        } else {
            try {
                client.fetchResourceInfo(allIds)
            } catch (error: CloudAuthException) {
                throw error
            } catch (_: Exception) {
                emptyMap()
            }
        }
        val teacherAttachments = teacherIds.map { id ->
            info[id] ?: CloudAttachment(id, "教师附件（编号 ${id.takeLast(4)}）", "", "")
        }
        val myAttachments = myIds.map { id ->
            info[id] ?: CloudAttachment(id, "我的附件（编号 ${id.takeLast(4)}）", "", "")
        }
        return CloudAssignmentDetailUi(
            assignmentId = assignmentId,
            courseId = courseId,
            courseName = courseName,
            courseTeacher = teacher,
            detail = detail,
            submitView = submit,
            teacherAttachments = teacherAttachments,
            myAttachments = myAttachments,
            loading = false,
            error = null,
            canSubmit = CloudAssignmentRules.canSubmit(
                status = effectiveStatus,
                assignmentStatus = effectiveAssignmentStatus,
                isOvertimeCommit = detail.isOvertimeCommit,
            ),
        )
    }

    fun submitCloudAssignment(content: String, files: List<CloudUploadFile>) {
        val current = _cloud.value
        val detailUi = current.assignmentDetail ?: return
        if (detailUi.submitting || detailUi.loading || detailUi.error != null) return
        if (!detailUi.canSubmit) return
        val user = current.user ?: return
        val trimmed = content.replace(Regex("[\\s\\n\\t]+$"), "")
        if (trimmed.isEmpty() && files.isEmpty() && detailUi.myAttachments.isEmpty()) {
            _cloud.update { state ->
                state.copy(
                    assignmentDetail = state.assignmentDetail?.copy(
                        submitError = "请填写作业内容或添加附件后再提交。",
                    ),
                )
            }
            return
        }
        val totalUpload = files.sumOf { it.bytes.size.toLong() }
        if (totalUpload > MAX_SUBMIT_UPLOAD_BYTES) {
            _cloud.update { state ->
                state.copy(
                    assignmentDetail = state.assignmentDetail?.copy(
                        submitError = "本次附件合计超过 100MB，请减少附件后重试。",
                    ),
                )
            }
            return
        }
        val assignmentId = detailUi.assignmentId
        _cloud.update { state ->
            state.copy(
                assignmentDetail = state.assignmentDetail?.copy(
                    submitting = true,
                    submitError = null,
                ),
            )
        }
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    val client = ensureCloudClient()
                    val uploadedIds = files.map { file ->
                        client.uploadAttachment(
                            userId = user.id,
                            fileName = file.name,
                            mimeType = file.mimeType,
                            bytes = file.bytes,
                        )
                    }
                    val ids = detailUi.myAttachments.map { it.resourceId } + uploadedIds
                    client.submitAssignment(
                        userId = user.id,
                        assignmentId = assignmentId,
                        assignmentType = detailUi.detail?.assignmentType ?: 0,
                        content = trimmed,
                        attachmentIds = ids,
                    )
                    fetchAssignmentBundle(
                        client = client,
                        assignmentId = assignmentId,
                        courseId = detailUi.courseId,
                        courseName = detailUi.courseName,
                        teacher = detailUi.courseTeacher,
                    )
                }
                if (_cloud.value.selectedAssignmentId == assignmentId) {
                    _cloud.update { it.copy(assignmentDetail = updated) }
                }
                _state.update {
                    it.copy(notice = UiNotice(++noticeSequence, "作业提交成功"))
                }
                refreshCloudInternal(silent = true)
            } catch (error: CancellationException) {
                throw error
            } catch (error: CloudAuthException) {
                clearCloudSession(error.message ?: "教学云登录已过期，请重新登录。")
            } catch (error: Exception) {
                val message = friendlyMessage(error)
                _cloud.update { state ->
                    if (state.assignmentDetail?.assignmentId == assignmentId) {
                        state.copy(
                            assignmentDetail = state.assignmentDetail.copy(
                                submitting = false,
                                submitError = message,
                            ),
                        )
                    } else {
                        state
                    }
                }
            }
        }
    }

    fun toggleAssignmentReminder(enabled: Boolean) {
        localStore.setAssignmentReminderEnabled(enabled)
        _cloud.update { it.copy(reminderEnabled = enabled) }
        if (!enabled) {
            appContext?.let { AssignmentNotifier.cancel(it) }
        } else if (_cloud.value.assignments.isNotEmpty()) {
            handleAssignmentReminder()
        } else {
            maybeRefreshCloudForReminder()
        }
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        if (granted) {
            handleAssignmentReminder()
        } else {
            _state.update {
                it.copy(notice = UiNotice(++noticeSequence, "未授予通知权限，作业提醒暂只在 App 内显示"))
            }
        }
    }

    private fun handleAssignmentReminder() {
        val context = appContext ?: return
        val current = _cloud.value
        if (!current.reminderEnabled) return
        val todos = current.pendingTodos
        if (todos.isEmpty()) {
            AssignmentNotifier.cancel(context)
            localStore.saveReminderSignature("", System.currentTimeMillis())
            return
        }
        val signature = todos.take(6).joinToString("|") { "${it.id}:${it.status}:${it.assignmentStatus}" } +
            "#${todos.size}"
        val now = System.currentTimeMillis()
        val lastAt = localStore.lastReminderAt()
        if (signature == localStore.lastReminderSignature() && now - lastAt < REMINDER_REPEAT_MS) return
        if (!AssignmentNotifier.hasPermission(context)) return
        AssignmentNotifier.notifyPending(context, todos)
        localStore.saveReminderSignature(signature, now)
    }

    // ---------------------------------------------------------------------
    // 教学云课件预览
    // ---------------------------------------------------------------------

    fun openCloudPreview(attachment: CloudAttachment) {
        val current = _cloud.value
        if (current.previewLoadingId != null) return
        _cloud.update { it.copy(previewLoadingId = attachment.resourceId) }
        cloudPreviewJob?.cancel()
        cloudPreviewJob = viewModelScope.launch {
            try {
                val info: CloudPreviewInfo = withContext(Dispatchers.IO) {
                    ensureCloudClient().fetchPreview(attachment.resourceId)
                }
                _cloud.update { state ->
                    state.copy(
                        previewLoadingId = null,
                        preview = CloudPreviewUi(
                            resourceId = attachment.resourceId,
                            title = attachment.name,
                            ext = attachment.ext,
                            viewerUrl = info.viewerUrl(attachment.ext),
                            downloadUrl = info.previewUrl,
                            directUrl = attachment.directUrl,
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: CloudAuthException) {
                _cloud.update { it.copy(previewLoadingId = null) }
                clearCloudSession(error.message ?: "教学云登录已过期，请重新登录。")
            } catch (error: Exception) {
                _cloud.update { it.copy(previewLoadingId = null) }
                _state.update {
                    it.copy(notice = UiNotice(++noticeSequence, friendlyMessage(error)))
                }
            }
        }
    }

    fun closeCloudPreview() {
        cloudPreviewJob?.cancel(); cloudPreviewJob = null
        _cloud.update { it.copy(preview = null, previewLoadingId = null) }
    }

    // ---------------------------------------------------------------------
    // 教务成绩（网页版强智教务最终成绩）
    // ---------------------------------------------------------------------

    fun ensureGradesLoaded() {
        val current = _cloud.value
        if (current.gradesLoading || current.grades != null) return
        loadGrades()
    }

    fun refreshGrades() {
        if (_cloud.value.gradesLoading) return
        loadGrades()
    }

    fun selectGradesTerm(term: String?) {
        _cloud.update { it.copy(gradesTerm = term) }
    }

    private fun loadGrades() {
        val user = sessionUser
        val pass = sessionPassword
        if (user == null || pass == null) {
            _cloud.update { it.copy(gradesError = "登录已过期，请重新登录。") }
            return
        }
        gradesJob?.cancel()
        _cloud.update { it.copy(gradesLoading = true, gradesError = null) }
        gradesJob = viewModelScope.launch {
            try {
                val result: JwglGrades = withContext(Dispatchers.IO) {
                    jwglWebClient.fetchGrades(user, pass)
                }
                _cloud.update { state ->
                    state.copy(
                        gradesLoading = false,
                        grades = result,
                        gradesError = null,
                        gradesTerm = state.gradesTerm?.takeIf { it in result.terms },
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _cloud.update {
                    it.copy(gradesLoading = false, gradesError = friendlyMessage(error))
                }
            }
        }
    }

    fun handleOpenCloudIntent(open: Boolean) {
        if (!open) return
        _cloud.update { it.copy(tab = CloudTab.ASSIGNMENTS) }
        if (_state.value.screen == AppScreen.MAIN) {
            _state.update { it.copy(tab = MainTab.CLOUD) }
            ensureCloudLoaded()
        } else {
            pendingCloudIntent = true
        }
    }

    /** 用现有账号密码换取/刷新 token；鉴权失效时重登一次再重试。 */
    private fun <T> runWithSession(block: (String) -> T): T {
        val user = sessionUser ?: throw ApiException("登录已过期，请重新登录。", isAuthError = true)
        val pass = sessionPassword ?: throw ApiException("登录已过期，请重新登录。", isAuthError = true)
        var token = sessionToken
        if (token.isNullOrBlank()) {
            token = api.login(user, pass)
            sessionToken = token
        }
        return try {
            block(token)
        } catch (error: ApiException) {
            if (!error.isAuthError) throw error
            val refreshed = api.login(user, pass)
            sessionToken = refreshed
            block(refreshed)
        }
    }

    fun consumeNotice(id: Long) {
        _state.update { s ->
            if (s.notice?.id == id) s.copy(notice = null) else s
        }
    }

    private fun friendlyMessage(error: Exception): String = when (error) {
        is ApiException -> error.message ?: "操作失败，请稍后重试。"
        else -> "操作失败，请稍后重试。"
    }

    companion object {
        private const val CACHE_TTL_MS = 60_000L
        private const val SLOT_FETCH_CONCURRENCY = 6
        private const val CLOUD_REFRESH_MS = 10 * 60_000L
        private const val ROOM_TIMETABLE_TTL_MS = 10 * 60_000L
        private const val REMINDER_REPEAT_MS = 6 * 60 * 60_000L
        private const val MAX_SUBMIT_UPLOAD_BYTES = 100L * 1024 * 1024
    }
}