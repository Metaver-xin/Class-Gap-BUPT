package com.classgap.bupt

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.classgap.bupt.data.BeijingTime
import com.classgap.bupt.ui.ClassGapBottomBar
import com.classgap.bupt.ui.ClassGapTheme
import com.classgap.bupt.ui.ClassroomScreen
import com.classgap.bupt.ui.Ink
import com.classgap.bupt.ui.LoginScreen
import com.classgap.bupt.ui.Paper
import com.classgap.bupt.ui.ProfileScreen
import com.classgap.bupt.ui.RestoringScreen
import com.classgap.bupt.ui.RoomCoursesScreen
import com.classgap.bupt.ui.Sun
import com.classgap.bupt.ui.TimetableScreen
import com.classgap.bupt.ui.White

class MainActivity : ComponentActivity() {

    private val viewModel: ClassGapViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ClassGapViewModel(applicationContext) as T
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
        setContent {
            ClassGapTheme {
                ClassGapApp(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }
}

@Composable
fun ClassGapApp(viewModel: ClassGapViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val roomCourses by viewModel.roomCourses.collectAsStateWithLifecycle()
    val timetable by viewModel.timetable.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.notice?.id) {
        val notice = state.notice
        if (notice != null) {
            snackbarHostState.showSnackbar(notice.message)
            viewModel.consumeNotice(notice.id)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Paper,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = if (state.screen == AppScreen.MAIN) {
                    Modifier
                } else {
                    Modifier.navigationBarsPadding()
                },
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = Ink,
                    contentColor = White,
                    actionColor = Sun,
                    shape = RoundedCornerShape(16.dp),
                )
            }
        },
        bottomBar = {
            if (state.screen == AppScreen.MAIN) {
                ClassGapBottomBar(
                    selectedTab = state.tab,
                    onSelect = viewModel::selectTab,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (state.screen) {
                AppScreen.RESTORING -> RestoringScreen()

                AppScreen.LOGIN -> LoginScreen(
                    login = state.login,
                    onUserChange = viewModel::onLoginUserChange,
                    onPasswordChange = viewModel::onLoginPasswordChange,
                    onToggleRemember = viewModel::toggleRememberMe,
                    onTogglePasswordVisible = viewModel::togglePasswordVisible,
                    onSubmit = viewModel::submitLogin,
                )

                AppScreen.MAIN -> {
                    val today = BeijingTime.dateString(state.nowMillis)
                    val data = state.dataByCampus[state.campus.id]?.takeIf { it.date == today }
                    when (state.tab) {
                        MainTab.CLASSROOMS -> ClassroomScreen(
                            state = state,
                            data = data,
                            onCampusChange = viewModel::switchCampus,
                            onProfile = { viewModel.selectTab(MainTab.PROFILE) },
                            onRefresh = viewModel::refreshCurrent,
                            onToggleSlot = viewModel::toggleSlot,
                            onCurrentSlot = viewModel::selectCurrentSlot,
                            onAllSlots = viewModel::selectAllSlots,
                            onClearSlots = viewModel::clearSlots,
                            onBuilding = viewModel::setBuilding,
                            onCapacity = viewModel::setMinCapacity,
                            onQuery = viewModel::setQuery,
                            onToggleFavoritesOnly = viewModel::toggleFavoritesOnly,
                            onResetFilters = viewModel::resetFilters,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onOpenRoomCourses = viewModel::openRoomFromHome,
                        )

                        MainTab.COURSES -> RoomCoursesScreen(
                            state = state,
                            courseState = roomCourses,
                            timetableState = timetable,
                            onCampusChange = viewModel::selectCoursesCampus,
                            onDateChange = viewModel::selectCoursesDate,
                            onShiftWeek = viewModel::shiftCoursesWeek,
                            onToday = viewModel::backToTodayCourses,
                            onBuilding = viewModel::setCoursesBuilding,
                            onQuery = viewModel::setCoursesQuery,
                            onRefresh = viewModel::refreshCourses,
                            onSelectRoom = { room -> viewModel.selectCourseRoom(room.id) },
                            onCloseRoom = viewModel::closeCourseRoom,
                            onToggleFavorite = { room ->
                                viewModel.toggleFavoriteForCampus(roomCourses.campus, room)
                            },
                            onOpenTimetable = { viewModel.selectTab(MainTab.TIMETABLE) },
                        )

                        MainTab.TIMETABLE -> TimetableScreen(
                            state = state,
                            timetableState = timetable,
                            onPrevWeek = { viewModel.stepTimetableWeek(-1) },
                            onNextWeek = { viewModel.stepTimetableWeek(1) },
                            onSelectWeek = viewModel::selectTimetableWeek,
                            onBackToCurrentWeek = viewModel::backToCurrentWeek,
                            onRefresh = viewModel::refreshTimetable,
                            onOpenRoom = viewModel::openRoomFromTimetable,
                        )

                        MainTab.PROFILE -> ProfileScreen(
                            state = state,
                            data = data,
                            onClearCache = viewModel::clearCache,
                            onLogout = { viewModel.logout(clearAll = false) },
                            onClearAll = { viewModel.logout(clearAll = true) },
                        )
                    }
                }
            }
        }
    }
}