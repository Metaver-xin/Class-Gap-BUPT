package com.classgap.bupt

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.classgap.bupt.data.ApiException
import com.classgap.bupt.data.BeijingTime
import com.classgap.bupt.data.BuptApiClient
import com.classgap.bupt.data.Campus
import com.classgap.bupt.data.CampusDayData
import com.classgap.bupt.data.ClassroomParser
import com.classgap.bupt.data.Course
import com.classgap.bupt.data.CourseDates
import com.classgap.bupt.data.Curriculum
import com.classgap.bupt.data.LocalStore
import com.classgap.bupt.data.Room
import com.classgap.bupt.data.RoomRules
import com.classgap.bupt.data.SecureCredentialsStore
import com.classgap.bupt.data.SlotTimes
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
enum class MainTab { CLASSROOMS, COURSES, TIMETABLE, PROFILE }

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

class ClassGapViewModel(
    private val api: BuptApiClient,
    private val secureStore: SecureCredentialsStore,
    private val localStore: LocalStore,
) : ViewModel() {

    constructor(context: Context) : this(
        api = BuptApiClient(),
        secureStore = SecureCredentialsStore(context),
        localStore = LocalStore(context),
    )

    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private val _roomCourses = MutableStateFlow(RoomCoursesUiState())
    val roomCourses: StateFlow<RoomCoursesUiState> = _roomCourses.asStateFlow()

    private val _timetable = MutableStateFlow(TimetableUiState())
    val timetable: StateFlow<TimetableUiState> = _timetable.asStateFlow()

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
        restoreSession()
        startTicker()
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

                _state.update { s ->
                    s.copy(
                        screen = AppScreen.MAIN,
                        tab = MainTab.CLASSROOMS,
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
                        if (latest.tab == MainTab.TIMETABLE) ensureTimetableLoaded()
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
        _state.update { it.copy(tab = tab) }
        if (_state.value.screen != AppScreen.MAIN) return
        when (tab) {
            MainTab.COURSES -> ensureCoursesLoaded()
            MainTab.TIMETABLE -> ensureTimetableLoaded()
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
            when (_state.value.tab) {
                MainTab.COURSES -> ensureCoursesLoaded()
                MainTab.TIMETABLE -> ensureTimetableLoaded()
                else -> Unit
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
    }
}