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
import com.classgap.bupt.data.LocalStore
import com.classgap.bupt.data.Room
import com.classgap.bupt.data.RoomRules
import com.classgap.bupt.data.SecureCredentialsStore
import com.classgap.bupt.data.SlotTimes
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
enum class MainTab { CLASSROOMS, PROFILE }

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

    @Volatile
    private var sessionToken: String? = null

    @Volatile
    private var sessionUser: String? = null

    @Volatile
    private var sessionPassword: String? = null

    private var authJob: Job? = null
    private var refreshJob: Job? = null
    private var prefetchJob: Job? = null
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

    private suspend fun fetchCampus(campusId: String): CampusDayData {
        val user = sessionUser ?: throw ApiException("登录已过期，请重新登录。", isAuthError = true)
        val pass = sessionPassword ?: throw ApiException("登录已过期，请重新登录。", isAuthError = true)
        val campus = Campus.fromId(campusId)

        var token = sessionToken
        if (token.isNullOrBlank()) {
            token = api.login(user, pass)
            sessionToken = token
        }

        val requestDate = BeijingTime.dateString()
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
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // 后台预取失败不打扰当前校区；用户切换过去时会走正常的加载与错误提示。
            }
        }
    }

    private suspend fun expireSession() {
        prefetchJob?.cancel()
        val account = sessionUser ?: _state.value.login.userNo
        sessionToken = null
        sessionUser = null
        sessionPassword = null
        withContext(Dispatchers.IO) {
            secureStore.clear()
            localStore.clearClassroomCache()
        }
        val now = System.currentTimeMillis()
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
        if (current.screen != AppScreen.MAIN || current.loadingCampusId != null) return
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
                    if (latest.screen == AppScreen.MAIN && latest.loadingCampusId == null) {
                        loadCampus(latest.campus.id, userInitiated = false)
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
        val campus = _state.value.campus
        val key = RoomRules.favoriteKey(campus.id, room.id)
        _state.update { s ->
            val next = if (key in s.favorites) s.favorites - key else s.favorites + key
            localStore.saveFavorites(next)
            s.copy(favorites = next)
        }
    }

    fun selectTab(tab: MainTab) {
        _state.update { it.copy(tab = tab) }
    }

    fun clearCache() {
        val current = _state.value
        if (current.screen != AppScreen.MAIN) return
        refreshJob?.cancel()
        prefetchJob?.cancel()
        viewModelScope.launch {
            withContext(Dispatchers.IO) { localStore.clearClassroomCache() }
            _state.update { s ->
                s.copy(
                    dataByCampus = emptyMap(),
                    building = null,
                    minCapacity = null,
                    query = "",
                    favoritesOnly = false,
                    loadError = null,
                    loadingCampusId = null,
                    nowMillis = System.currentTimeMillis(),
                    notice = UiNotice(++noticeSequence, "缓存已清除，正在重新获取"),
                )
            }
            loadCampus(_state.value.campus.id, userInitiated = false)
        }
    }

    fun logout(clearAll: Boolean) {
        val keepCampus = _state.value.campus
        val keepFavorites = _state.value.favorites
        refreshJob?.cancel()
        prefetchJob?.cancel()
        authJob?.cancel()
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
            _state.update { s ->
                AppUiState(
                    screen = AppScreen.LOGIN,
                    campus = if (clearAll) Campus.WEST else keepCampus,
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