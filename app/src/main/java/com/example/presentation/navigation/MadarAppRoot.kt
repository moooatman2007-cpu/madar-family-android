package com.example.presentation.navigation

import android.content.Intent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.example.data.MadarNetworkMonitor
import com.example.data.MadarOfflineSyncScheduler
import com.example.notifications.StudentPlannerReminderScheduler
import com.example.core.components.MadarBottomBar
import com.example.core.components.MadarBottomTab
import com.example.core.components.MadarEmptyState
import com.example.core.components.StudentBottomBar
import com.example.core.components.rememberIsImeVisible
import com.example.core.designsystem.MadarSizes
import com.example.core.components.StudentBottomTab
import com.example.core.designsystem.MadarEditorialText
import com.example.core.designsystem.MadarMotionDefaults
import com.example.core.designsystem.MadarTheme
import com.example.core.designsystem.MadarThemeTokens
import com.example.domain.model.AccountRole
import com.example.domain.model.NotificationDestination
import com.example.domain.model.OnlineAssessmentActivityType
import com.example.presentation.screens.academics.AttendanceScreen
import com.example.presentation.screens.academics.ExamsAndResultsScreen
import com.example.presentation.screens.academics.HomeworkScreen
import com.example.presentation.screens.academics.ReportsScreen
import com.example.presentation.screens.account.AccountSettingsScreen
import com.example.presentation.screens.account.FamilyRelationsScreen
import com.example.presentation.screens.account.LinkChildScreen
import com.example.presentation.screens.account.MadarThemeMode
import com.example.presentation.screens.announcements.AnnouncementsScreen
import com.example.presentation.screens.auth.RecoverAccountScreen
import com.example.presentation.screens.auth.RegisterParentScreen
import com.example.presentation.screens.auth.SignInScreen
import com.example.presentation.screens.auth.SplashScreen
import com.example.presentation.screens.auth.StudentSignInScreen
import com.example.presentation.screens.auth.StudentRegisterScreen
import com.example.presentation.screens.auth.VerifyCodeScreen
import com.example.presentation.screens.auth.WelcomeScreen
import com.example.presentation.screens.children.ChildProfileScreen
import com.example.presentation.screens.children.ChildrenListScreen
import com.example.presentation.screens.teachers.FamilyTeachersScreen
import com.example.presentation.screens.home.HomeDashboardScreen
import com.example.presentation.screens.messaging.MessageThreadScreen
import com.example.presentation.screens.messaging.MessagingListScreen
import com.example.presentation.screens.notifications.NotificationSettingsScreen
import com.example.presentation.screens.notifications.NotificationsCenterScreen
import com.example.presentation.screens.payments.PaymentsScreen
import com.example.presentation.screens.schedule.ScheduleScreen
import com.example.presentation.screens.student.StudentAccountSettingsScreen
import com.example.presentation.screens.student.StudentPaymentsScreen
import com.example.presentation.screens.student.StudentAnnouncementsScreen
import com.example.presentation.screens.student.StudentAttendanceScreen
import com.example.presentation.screens.student.StudentExamsScreen
import com.example.presentation.screens.student.StudentReportsScreen
import com.example.presentation.screens.student.StudentHomeScreen
import com.example.presentation.screens.student.StudentStudyHubScreen
import com.example.presentation.screens.student.StudentLearningMaterialsScreen
import com.example.presentation.screens.student.StudentWeeklyGoalsScreen
import com.example.presentation.screens.student.StudentFlashcardPracticeScreen
import com.example.presentation.screens.student.StudentHomeworkScreen
import com.example.presentation.screens.student.StudentJoinTeacherScreen
import com.example.core.util.OnlineExamFocusController
import com.example.presentation.screens.student.StudentMessageThreadScreen
import com.example.presentation.screens.student.StudentOnlineExamSessionScreen
import com.example.presentation.screens.student.StudentOnlineAssessmentResultScreen
import com.example.presentation.screens.student.StudentOnlineExamsScreen
import com.example.presentation.screens.student.StudentOnlineRecitationsScreen
import com.example.presentation.screens.student.StudentRecitationStudioScreen
import com.example.presentation.screens.student.StudentMessagingListScreen
import com.example.presentation.screens.student.StudentChatGroupsScreen
import com.example.presentation.screens.student.StudentChatGroupThreadScreen
import com.example.presentation.screens.student.StudentNotificationSettingsScreen
import com.example.presentation.screens.student.StudentNotificationsScreen
import com.example.presentation.screens.student.StudentPlannerScreen
import com.example.presentation.screens.student.StudentScheduleScreen
import com.example.presentation.screens.student.StudentTeacherDetailsScreen
import com.example.presentation.screens.student.StudentTeachersScreen
import com.example.presentation.screens.teachers.TeacherDetailsScreen
import com.example.presentation.state.ParentDataViewModel
import com.example.presentation.state.ParentSessionViewModel
import com.example.presentation.state.StudentDataViewModel

private val parentRoutesSet = setOf(
    MadarRoutes.HOME,
    MadarRoutes.CHILDREN,
    MadarRoutes.FAMILY_TEACHERS,
    MadarRoutes.SCHEDULE,
    MadarRoutes.NOTIFICATIONS,
    MadarRoutes.ACCOUNT,
    MadarRoutes.CHILD_PROFILE,
    MadarRoutes.TEACHER_DETAILS,
    MadarRoutes.ATTENDANCE,
    MadarRoutes.HOMEWORK,
    MadarRoutes.EXAMS,
    MadarRoutes.REPORTS,
    MadarRoutes.PAYMENTS,
    MadarRoutes.ANNOUNCEMENTS,
    MadarRoutes.NOTIFICATION_SETTINGS,
    MadarRoutes.MESSAGING,
    MadarRoutes.MESSAGE_THREAD,
    MadarRoutes.LINK_CHILD,
    MadarRoutes.FAMILY_RELATIONS,
)

private val studentRoutesSet = setOf(
    MadarRoutes.STUDENT_HOME,
    MadarRoutes.STUDENT_STUDY,
    MadarRoutes.STUDENT_MATERIALS,
    MadarRoutes.STUDENT_WEEKLY_GOALS,
    MadarRoutes.STUDENT_FLASHCARD_PRACTICE,
    MadarRoutes.STUDENT_TEACHERS,
    MadarRoutes.STUDENT_SCHEDULE,
    MadarRoutes.STUDENT_NOTIFICATIONS,
    MadarRoutes.STUDENT_ACCOUNT,
    MadarRoutes.STUDENT_TEACHER_DETAILS,
    MadarRoutes.STUDENT_ATTENDANCE,
    MadarRoutes.STUDENT_HOMEWORK,
    MadarRoutes.STUDENT_EXAMS,
    MadarRoutes.STUDENT_ONLINE_EXAMS,
    MadarRoutes.STUDENT_ONLINE_QUESTION_RECITATIONS,
    MadarRoutes.STUDENT_ONLINE_EXAM_SESSION,
    MadarRoutes.STUDENT_ONLINE_EXAM_RESULT,
    MadarRoutes.STUDENT_ONLINE_RECITATIONS,
    MadarRoutes.STUDENT_RECITATION_STUDIO,
    MadarRoutes.STUDENT_REPORTS,
    MadarRoutes.STUDENT_PAYMENTS,
    MadarRoutes.STUDENT_ANNOUNCEMENTS,
    MadarRoutes.STUDENT_NOTIFICATION_SETTINGS,
    MadarRoutes.STUDENT_JOIN_TEACHER,
    MadarRoutes.STUDENT_MESSAGING,
    MadarRoutes.STUDENT_MESSAGE_THREAD,
    MadarRoutes.STUDENT_CHAT_GROUPS,
    MadarRoutes.STUDENT_CHAT_GROUP_THREAD,
    MadarRoutes.STUDENT_PLANNER,
)

private val authRoutesSet = setOf(
    MadarRoutes.WELCOME,
    MadarRoutes.SIGN_IN,
    MadarRoutes.REGISTER_PARENT,
    MadarRoutes.RECOVER_ACCOUNT,
    MadarRoutes.VERIFY_CODE,
    MadarRoutes.STUDENT_LOGIN_INFO,
    MadarRoutes.REGISTER_STUDENT,
)

@Composable
fun MadarAppRoot(
    sessionViewModel: ParentSessionViewModel = viewModel(),
    dataViewModel: ParentDataViewModel = viewModel(),
    studentDataViewModel: StudentDataViewModel = viewModel(),
    startDestination: String = MadarRoutes.SPLASH,
    incomingNavigationIntents: Flow<Intent> = emptyFlow(),
) {
    val sessionState by sessionViewModel.sessionState.collectAsStateWithLifecycle()
    val authState by sessionViewModel.authState.collectAsStateWithLifecycle()
    val uiState by dataViewModel.uiState.collectAsStateWithLifecycle()
    val studentUiState by studentDataViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isNetworkOnline by MadarNetworkMonitor.isOnline.collectAsStateWithLifecycle()
    val wasOffline = remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        OnlineExamFocusController.restore(context)
    }

    LaunchedEffect(
        sessionState.isAuthenticatedOrPreview,
        sessionState.isSessionReady,
        sessionState.activeRole,
        sessionState.verifiedStudentId,
    ) {
        val hasLiveVerifiedSession = sessionState.verifiedSession?.let { verified ->
            !verified.isPreviewMode && !verified.userId.startsWith("unconfigured_")
        } == true
        if (sessionState.isAuthenticatedOrPreview &&
            hasLiveVerifiedSession &&
            (sessionState.activeRole == AccountRole.PARENT ||
                (sessionState.activeRole == AccountRole.STUDENT && !sessionState.verifiedStudentId.isNullOrBlank()))
        ) {
            MadarOfflineSyncScheduler.requestImmediateRefresh(context)
        }
    }

    LaunchedEffect(
        isNetworkOnline,
        sessionState.isAuthenticatedOrPreview,
        sessionState.activeRole,
        sessionState.selectedChildId,
        sessionState.verifiedStudentId,
    ) {
        when (isNetworkOnline) {
            false -> wasOffline.value = true
            true -> {
                if (wasOffline.value && sessionState.isAuthenticatedOrPreview) {
                    // A reconnect must drain encrypted mutations (including one-page essay
                    // uploads) immediately instead of waiting for the six-hour periodic worker.
                    MadarOfflineSyncScheduler.requestImmediateRefresh(context)
                    when (sessionState.activeRole) {
                        AccountRole.PARENT -> dataViewModel.refresh(sessionState.selectedChildId)
                        AccountRole.STUDENT -> studentDataViewModel.refresh()
                        null -> Unit
                    }
                }
                wasOffline.value = false
            }
            null -> Unit
        }
    }

    LaunchedEffect(
        sessionState.isPreviewMode,
        sessionState.activeRole,
        sessionState.verifiedStudentId,
        sessionState.selectedChildId,
        sessionState.stateSimulation,
        sessionState.isAuthenticatedOrPreview,
        sessionState.isSessionReady,
    ) {
        if (sessionState.isSessionReady) {
            val activeReminderStudentId = if (
                sessionState.isAuthenticatedOrPreview && sessionState.activeRole == AccountRole.STUDENT
            ) sessionState.verifiedStudentId else null
            // Persist the last reminder identity so stale private reminders are also cancelled
            // after process death/restart, not only during an in-memory account switch.
            val reminderPreferences = context.getSharedPreferences("madar_student_planner", android.content.Context.MODE_PRIVATE)
            val previousReminderStudentId = reminderPreferences.getString("active_student_id", null)
            if (previousReminderStudentId != activeReminderStudentId) {
                if (!previousReminderStudentId.isNullOrBlank()) {
                    StudentPlannerReminderScheduler.cancelStudent(context, previousReminderStudentId)
                }
                if (activeReminderStudentId.isNullOrBlank() || !previousReminderStudentId.isNullOrBlank()) {
                    StudentPlannerReminderScheduler.cancelAll(context)
                }
                reminderPreferences.edit().apply {
                    if (activeReminderStudentId.isNullOrBlank()) remove("active_student_id")
                    else putString("active_student_id", activeReminderStudentId)
                }.apply()
            }
    
        }
        if (!sessionState.isAuthenticatedOrPreview) {
            // A signed-out session must not retain either role's previously loaded data or exam focus state.
            OnlineExamFocusController.deactivate(context)
            dataViewModel.clearSessionData()
            studentDataViewModel.clearSessionData()
            return@LaunchedEffect
        }
        when (sessionState.activeRole) {
            AccountRole.PARENT -> {
                // Keep the role boundary strict even when both ViewModels remain in the same Activity.
                studentDataViewModel.clearSessionData()
                dataViewModel.syncWithSession(
                    isPreviewMode = sessionState.isPreviewMode,
                    preferredChildId = sessionState.selectedChildId,
                    simulation = sessionState.stateSimulation,
                )
            }
            AccountRole.STUDENT -> {
                dataViewModel.clearSessionData()
                val sid = sessionState.verifiedStudentId
                if (!sid.isNullOrBlank()) {
                    studentDataViewModel.syncWithSession(
                        isPreviewMode = sessionState.isPreviewMode,
                        boundStudentId = sid,
                        simulation = sessionState.stateSimulation,
                    )
                } else {
                    studentDataViewModel.clearSessionData()
                }
            }
            null -> {
                dataViewModel.clearSessionData()
                studentDataViewModel.clearSessionData()
            }
        }
    }

    LaunchedEffect(sessionState.activeRole, studentUiState.boundStudentId, studentUiState.personalItems) {
        val studentId = studentUiState.boundStudentId
        if (sessionState.activeRole == AccountRole.STUDENT && studentId.isNotBlank()) {
            (studentUiState.personalItems as? com.example.domain.model.ScreenUiState.Success)
                ?.data
                ?.forEach { item ->
                    StudentPlannerReminderScheduler.schedule(context, studentId, item)
                }
        }
    }

    val systemIsDark = isSystemInDarkTheme()
    var useAutoTheme by rememberSaveable { mutableStateOf(false) }
    val currentThemeMode = when {
        useAutoTheme -> MadarThemeMode.AUTO
        sessionState.isDarkTheme -> MadarThemeMode.DARK
        else -> MadarThemeMode.LIGHT
    }
    val effectiveDarkTheme = if (useAutoTheme) systemIsDark else sessionState.isDarkTheme
    LaunchedEffect(useAutoTheme, systemIsDark) {
        if (useAutoTheme && sessionState.isDarkTheme != systemIsDark) {
            sessionViewModel.toggleDarkTheme(systemIsDark)
        }
    }

    MadarTheme(
        darkTheme = effectiveDarkTheme,
        isRtl = sessionState.isRtl,
    ) {
        val navController = rememberNavController()
        LaunchedEffect(
            navController,
            incomingNavigationIntents,
            sessionState.isAuthenticatedOrPreview,
            sessionState.activeRole,
        ) {
            // Keep cold-start taps queued until Supabase restores the authenticated role.
            // Never allow a parent notification to route into the student graph (or vice versa).
            if (!sessionState.isAuthenticatedOrPreview) return@LaunchedEffect
            incomingNavigationIntents.collect { incomingIntent ->
                val expectedHost = when (sessionState.activeRole) {
                    AccountRole.PARENT -> "parent"
                    AccountRole.STUDENT -> "student"
                    null -> null
                }
                if (incomingIntent.data?.host == expectedHost) {
                    navController.handleDeepLink(incomingIntent)
                }
            }
        }
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        val previousRoute = remember { mutableStateOf<String?>(null) }

        LaunchedEffect(currentRoute) {
            val prev = previousRoute.value
            if (prev != null && prev != currentRoute) {
                when (currentRoute) {
                    MadarRoutes.SIGN_IN,
                    MadarRoutes.REGISTER_PARENT,
                    MadarRoutes.REGISTER_STUDENT -> sessionViewModel.clearFeedback()
                    MadarRoutes.STUDENT_LOGIN_INFO -> {
                        val isStudentRegisterSuccess =
                            prev == MadarRoutes.REGISTER_STUDENT &&
                                sessionViewModel.authState.value.feedbackTitle == "تم إنشاء حساب الطالب"
                        if (!isStudentRegisterSuccess) {
                            sessionViewModel.clearFeedback()
                        }
                    }
                }
            }
            previousRoute.value = currentRoute
        }

        // Verified role routing after credential sign-in + cross-role route guard
        LaunchedEffect(sessionState.isAuthenticatedOrPreview, sessionState.activeRole, currentRoute) {
            if (!sessionState.isAuthenticatedOrPreview) {
                if (currentRoute in parentRoutesSet || currentRoute in studentRoutesSet) {
                    navController.navigate(MadarRoutes.WELCOME) {
                        popUpTo(0) { inclusive = true }
                    }
                }
                return@LaunchedEffect
            }
            val role = sessionState.activeRole
            val isOnPreHomeRoute = currentRoute in authRoutesSet ||
                currentRoute == MadarRoutes.SPLASH
            when (role) {
                AccountRole.PARENT -> {
                    if (currentRoute in studentRoutesSet || isOnPreHomeRoute) {
                        navController.navigate(MadarRoutes.HOME) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }
                AccountRole.STUDENT -> {
                    if (currentRoute in parentRoutesSet || isOnPreHomeRoute) {
                        navController.navigate(MadarRoutes.STUDENT_HOME) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }
                null -> Unit
            }
        }

        val activeParentTab = if (sessionState.activeRole == AccountRole.PARENT) {
            when {
                currentRoute == MadarRoutes.CHILD_PROFILE -> MadarBottomTab.CHILDREN
                else -> MadarBottomTab.entries.firstOrNull { it.route == currentRoute }
                    ?: if (currentRoute == null) MadarBottomTab.HOME else null
            }
        } else null

        val showParentPrimaryNav = sessionState.activeRole == AccountRole.PARENT &&
            (activeParentTab != null || currentRoute == MadarRoutes.NOTIFICATIONS)

        val activeStudentTab = if (sessionState.activeRole == AccountRole.STUDENT) {
            when (currentRoute) {
                MadarRoutes.STUDENT_NOTIFICATIONS,
                MadarRoutes.STUDENT_TEACHERS,
                MadarRoutes.STUDENT_ANNOUNCEMENTS,
                MadarRoutes.STUDENT_TEACHER_DETAILS,
                MadarRoutes.STUDENT_MESSAGE_THREAD,
                MadarRoutes.STUDENT_CHAT_GROUPS,
                MadarRoutes.STUDENT_CHAT_GROUP_THREAD -> StudentBottomTab.MESSAGES
                MadarRoutes.STUDENT_HOMEWORK,
                MadarRoutes.STUDENT_EXAMS,
                MadarRoutes.STUDENT_ONLINE_EXAMS,
                MadarRoutes.STUDENT_ONLINE_RECITATIONS,
                MadarRoutes.STUDENT_ATTENDANCE,
                MadarRoutes.STUDENT_REPORTS,
                MadarRoutes.STUDENT_STUDY,
                MadarRoutes.STUDENT_MATERIALS,
                MadarRoutes.STUDENT_WEEKLY_GOALS,
                MadarRoutes.STUDENT_FLASHCARD_PRACTICE -> StudentBottomTab.STUDY
                MadarRoutes.STUDENT_PLANNER -> StudentBottomTab.SCHEDULE
                MadarRoutes.STUDENT_PAYMENTS -> StudentBottomTab.ACCOUNT
                else -> StudentBottomTab.entries.firstOrNull { it.route == currentRoute }
                    ?: if (currentRoute == null) StudentBottomTab.HOME else null
            }
        } else null

        val showPrimaryNav = showParentPrimaryNav || activeStudentTab != null

        val isImeVisible by rememberIsImeVisible()

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= MadarSizes.expandedWidthBreakpoint && showPrimaryNav

            val isAuthRoute = currentRoute in setOf(
                MadarRoutes.SPLASH,
                MadarRoutes.WELCOME,
                MadarRoutes.SIGN_IN,
                MadarRoutes.REGISTER_PARENT,
                MadarRoutes.RECOVER_ACCOUNT,
                MadarRoutes.VERIFY_CODE,
                MadarRoutes.STUDENT_LOGIN_INFO,
                MadarRoutes.REGISTER_STUDENT,
            )
            val isStudentRoute = currentRoute?.startsWith("student") == true || activeStudentTab != null
            Scaffold(
                containerColor = when {
                    isStudentRoute -> com.example.presentation.screens.student.cosmic.CosmicPalette.BgBottom
                    isAuthRoute -> com.example.presentation.screens.auth.CosmicAuthPalette.BgBottom
                    else -> MaterialTheme.colorScheme.background
                },
                contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
                bottomBar = {
                    if (showPrimaryNav && !useNavRail && !isImeVisible) {
                        if (showParentPrimaryNav) {
                            MadarBottomBar(
                                currentTab = activeParentTab,
                                unreadNotificationsCount = uiState.unreadNotificationsCount,
                                onTabSelected = { tab ->
                                    when {
                                        currentRoute == MadarRoutes.NOTIFICATIONS -> {
                                            val popped = navController.popBackStack()
                                            if (tab != MadarBottomTab.HOME || !popped) {
                                                navigateToRouteTab(navController, tab.route)
                                            }
                                        }
                                        tab == MadarBottomTab.CHILDREN && currentRoute == MadarRoutes.CHILD_PROFILE -> {
                                            if (!navController.popBackStack(MadarRoutes.CHILDREN, inclusive = false)) {
                                                navigateToRouteTab(navController, tab.route)
                                            }
                                        }
                                        else -> navigateToRouteTab(navController, tab.route)
                                    }
                                },
                            )
                        } else if (activeStudentTab != null) {
                            StudentBottomBar(
                                currentTab = activeStudentTab,
                                unreadNotificationsCount = studentUiState.unreadNotificationsCount,
                                onTabSelected = { tab -> navigateToRouteTab(navController, tab.route) },
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding),
                ) {
                    val isFocusedExamRoute = currentRoute == MadarRoutes.STUDENT_ONLINE_EXAM_SESSION
                    if (sessionState.isAuthenticatedOrPreview && isNetworkOnline == false && !isFocusedExamRoute) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = "أنت تعمل دون اتصال. نعرض البيانات المحفوظة، وستُزامن العمليات المؤجلة تلقائيًا عند عودة الإنترنت.",
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                    if (useNavRail) {
                        val ext = MadarThemeTokens.colors
                        if (showParentPrimaryNav) {
                            NavigationRail(
                                modifier = Modifier.testTag("parent_navigation_rail"),
                                containerColor = MaterialTheme.colorScheme.surface,
                                header = {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                                    ) {
                                        Text(
                                            text = "مدار",
                                            style = MadarEditorialText.editorialIndex,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                },
                            ) {
                                MadarBottomTab.entries.forEach { tab ->
                                    val selected = tab == activeParentTab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            when {
                                                currentRoute == MadarRoutes.NOTIFICATIONS -> {
                                                    val popped = navController.popBackStack()
                                                    if (tab != MadarBottomTab.HOME || !popped) {
                                                        navigateToRouteTab(navController, tab.route)
                                                    }
                                                }
                                                tab == MadarBottomTab.CHILDREN && currentRoute == MadarRoutes.CHILD_PROFILE -> {
                                                    if (!navController.popBackStack(MadarRoutes.CHILDREN, inclusive = false)) {
                                                        navigateToRouteTab(navController, tab.route)
                                                    }
                                                }
                                                else -> navigateToRouteTab(navController, tab.route)
                                            }
                                        },
                                        modifier = Modifier.testTag(tab.testTag),
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                        icon = {
                                            val iconVec = if (selected) tab.selectedIcon else tab.unselectedIcon
                                            Icon(iconVec, contentDescription = tab.label)
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                    )
                                }
                            }
                            VerticalDivider(color = ext.hairline, modifier = Modifier.fillMaxHeight())
                        } else if (activeStudentTab != null) {
                            NavigationRail(
                                modifier = Modifier.testTag("student_navigation_rail"),
                                containerColor = MaterialTheme.colorScheme.surface,
                                header = {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                                    ) {
                                        Text(
                                            text = "طالب",
                                            style = MadarEditorialText.editorialIndex,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                },
                            ) {
                                StudentBottomTab.entries.forEach { tab ->
                                    val selected = tab == activeStudentTab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateToRouteTab(navController, tab.route) },
                                        modifier = Modifier.testTag(tab.testTag),
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.secondary,
                                            selectedTextColor = MaterialTheme.colorScheme.secondary,
                                            indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                        icon = {
                                            val iconVec = if (selected) tab.selectedIcon else tab.unselectedIcon
                                            if (tab == StudentBottomTab.HOME && studentUiState.unreadNotificationsCount > 0) {
                                                BadgedBox(
                                                    badge = { Badge(containerColor = MaterialTheme.colorScheme.error) { Text(studentUiState.unreadNotificationsCount.toString()) } },
                                                ) {
                                                    Icon(iconVec, contentDescription = tab.label)
                                                }
                                            } else {
                                                Icon(iconVec, contentDescription = tab.label)
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                    )
                                }
                            }
                            VerticalDivider(color = ext.hairline, modifier = Modifier.fillMaxHeight())
                        }
                    }

                    val reduceMotion = MadarThemeTokens.reduceMotion
                    val parentTabRoutes = remember { MadarBottomTab.entries.map { it.route }.toSet() }
                    val studentTabRoutes = remember { StudentBottomTab.entries.map { it.route }.toSet() }
                    NavHost(
                        navController = navController,
                        startDestination = startDestination,
                        modifier = Modifier.weight(1f),
                        enterTransition = {
                            if (reduceMotion) {
                                EnterTransition.None
                            } else {
                                val target = targetState.destination.route
                                val isTopTab = target in parentTabRoutes || target in studentTabRoutes
                                if (isTopTab) {
                                    fadeIn(MadarMotionDefaults.normalTween()) +
                                        scaleIn(
                                            initialScale = 0.96f,
                                            animationSpec = MadarMotionDefaults.normalTween(),
                                        )
                                } else {
                                    fadeIn(MadarMotionDefaults.normalTween()) +
                                        slideInHorizontally(MadarMotionDefaults.normalTween()) { it / 14 }
                                }
                            }
                        },
                        exitTransition = {
                            if (reduceMotion) ExitTransition.None
                            else fadeOut(MadarMotionDefaults.fastTween())
                        },
                        popEnterTransition = {
                            if (reduceMotion) EnterTransition.None
                            else fadeIn(MadarMotionDefaults.normalTween())
                        },
                        popExitTransition = {
                            if (reduceMotion) ExitTransition.None
                            else fadeOut(MadarMotionDefaults.fastTween()) +
                                slideOutHorizontally(MadarMotionDefaults.fastTween()) { it / 14 }
                        },
                    ) {
                        // ==================== AUTH ====================
                        composable(MadarRoutes.SPLASH) {
                            SplashScreen(
                                onFinished = {
                                    val target = when {
                                        !sessionState.isAuthenticatedOrPreview -> MadarRoutes.WELCOME
                                        sessionState.activeRole == AccountRole.PARENT -> MadarRoutes.HOME
                                        sessionState.activeRole == AccountRole.STUDENT -> MadarRoutes.STUDENT_HOME
                                        else -> MadarRoutes.WELCOME
                                    }
                                    navController.navigate(target) {
                                        popUpTo(MadarRoutes.SPLASH) { inclusive = true }
                                    }
                                },
                            )
                        }

                        composable(MadarRoutes.WELCOME) {
                            WelcomeScreen(
                                onSignInClick = { sessionViewModel.clearFeedback(); navController.navigate(MadarRoutes.SIGN_IN) },
                                onCreateParentAccountClick = { sessionViewModel.clearFeedback(); navController.navigate(MadarRoutes.REGISTER_PARENT) },
                                onStudentLoginClick = { sessionViewModel.clearFeedback(); navController.navigate(MadarRoutes.STUDENT_LOGIN_INFO) },
                                onEnterPreviewMode = {
                                    sessionViewModel.enterPreviewMode()
                                    navController.navigate(MadarRoutes.HOME) {
                                        popUpTo(MadarRoutes.WELCOME) { inclusive = true }
                                    }
                                },
                                onEnterEmptyProductionMode = {
                                    sessionViewModel.enterProductionUnconnectedMode()
                                    navController.navigate(MadarRoutes.HOME) {
                                        popUpTo(MadarRoutes.WELCOME) { inclusive = true }
                                    }
                                },
                            )
                        }

                        composable(MadarRoutes.SIGN_IN) {
                            SignInScreen(
                                authState = authState,
                                onUpdateField = { id, pw -> sessionViewModel.updateAuthField(identifier = id, password = pw) },
                                onSubmit = { sessionViewModel.submitSignIn() },
                                onRecoverClick = { sessionViewModel.clearFeedback(); navController.navigate(MadarRoutes.RECOVER_ACCOUNT) },
                                onVerifyClick = {
                                    sessionViewModel.clearFeedback()
                                    sessionViewModel.requestLoginOtp {
                                        navController.navigate(MadarRoutes.VERIFY_CODE)
                                    }
                                },
                                onCreateAccountClick = {
                                    sessionViewModel.clearFeedback()
                                    navController.navigate(MadarRoutes.REGISTER_PARENT)
                                },
                                onEnterPreviewMode = {
                                    sessionViewModel.enterPreviewMode()
                                    navController.navigate(MadarRoutes.HOME) {
                                        popUpTo(MadarRoutes.WELCOME) { inclusive = true }
                                    }
                                },
                                onBack = { sessionViewModel.clearFeedback(); navController.popBackStack() },
                            )
                        }

                        composable(MadarRoutes.REGISTER_PARENT) {
                            RegisterParentScreen(
                                authState = authState,
                                onUpdateField = { name, email, phone, pw ->
                                    sessionViewModel.updateAuthField(fullName = name, email = email, phone = phone, password = pw)
                                },
                                onSubmit = {
                                    sessionViewModel.submitRegister {
                                        sessionViewModel.clearFeedback()
                                        navController.navigate(MadarRoutes.VERIFY_CODE) {
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                onVerifyClick = { sessionViewModel.clearFeedback(); navController.navigate(MadarRoutes.VERIFY_CODE) },
                                onBack = { sessionViewModel.clearFeedback(); navController.popBackStack() },
                                onSwitchToStudentRegister = {
                                    sessionViewModel.clearFeedback()
                                    navController.navigate(MadarRoutes.REGISTER_STUDENT) {
                                        popUpTo(MadarRoutes.REGISTER_PARENT) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }

                        composable(MadarRoutes.RECOVER_ACCOUNT) {
                            RecoverAccountScreen(
                                authState = authState,
                                onUpdateIdentifier = { sessionViewModel.updateAuthField(identifier = it) },
                                onSubmit = {
                                    sessionViewModel.submitRecoverAccount {
                                        sessionViewModel.clearFeedback()
                                        navController.navigate(MadarRoutes.VERIFY_CODE)
                                    }
                                },
                                onGoToVerify = { sessionViewModel.clearFeedback(); navController.navigate(MadarRoutes.VERIFY_CODE) },
                                onBack = { sessionViewModel.clearFeedback(); navController.popBackStack() },
                            )
                        }

                        composable(MadarRoutes.VERIFY_CODE) {
                            VerifyCodeScreen(
                                authState = authState,
                                onUpdateCode = { sessionViewModel.updateAuthField(otpCode = it) },
                                onUpdatePassword = { sessionViewModel.updateAuthField(password = it) },
                                onSubmit = {
                                    sessionViewModel.submitVerifyCode {
                                        navController.navigate(MadarRoutes.STUDENT_HOME) {
                                            popUpTo(MadarRoutes.WELCOME) { inclusive = true }
                                        }
                                    }
                                },
                                onResendClick = { sessionViewModel.resendOtpCode() },
                                onBack = { sessionViewModel.clearFeedback(); navController.popBackStack() },
                            )
                        }

                        composable(MadarRoutes.STUDENT_LOGIN_INFO) {
                            StudentSignInScreen(
                                authState = authState,
                                onUpdateField = { id, pw -> sessionViewModel.updateAuthField(identifier = id, password = pw) },
                                onSubmit = { sessionViewModel.submitStudentSignIn() },
                                onRecoverClick = {
                                    sessionViewModel.clearFeedback()
                                    navController.navigate(MadarRoutes.RECOVER_ACCOUNT)
                                },
                                onRegisterClick = {
                                    sessionViewModel.clearFeedback()
                                    navController.navigate(MadarRoutes.REGISTER_STUDENT)
                                },
                                onEnterStudentPreviewMode = {
                                    sessionViewModel.enterStudentPreviewMode()
                                    navController.navigate(MadarRoutes.STUDENT_HOME) {
                                        popUpTo(MadarRoutes.WELCOME) { inclusive = true }
                                    }
                                },
                                onEnterStudentEmptyProductionMode = {
                                    sessionViewModel.enterStudentProductionUnconnectedMode()
                                    navController.navigate(MadarRoutes.STUDENT_HOME) {
                                        popUpTo(MadarRoutes.WELCOME) { inclusive = true }
                                    }
                                },
                                onBack = {
                                    sessionViewModel.clearFeedback()
                                    navController.popBackStack()
                                },
                            )
                        }

                        composable(MadarRoutes.REGISTER_STUDENT) {
                            StudentRegisterScreen(
                                authState = authState,
                                onSubmit = { email, password, inviteCode ->
                                    sessionViewModel.submitStudentRegistration(email, password, inviteCode) {
                                        navController.navigate(MadarRoutes.VERIFY_CODE) {
                                            popUpTo(MadarRoutes.REGISTER_STUDENT) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                onBack = {
                                    sessionViewModel.clearFeedback()
                                    navController.popBackStack()
                                },
                                onSwitchToParentRegister = {
                                    sessionViewModel.clearFeedback()
                                    navController.navigate(MadarRoutes.REGISTER_PARENT) {
                                        popUpTo(MadarRoutes.REGISTER_STUDENT) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }

                        // ==================== PARENT EXPERIENCE (ROLE GUARDED) ====================
                        composable(
                            route = MadarRoutes.HOME,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/home" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            HomeDashboardScreen(
                                uiState = uiState,
                                isPreviewMode = sessionState.isPreviewMode,
                                onSelectChild = { sessionViewModel.selectChild(it) },
                                onOpenNotifications = {
                                    navController.navigate(MadarRoutes.NOTIFICATIONS) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenChildren = { navigateToRouteTab(navController, MadarBottomTab.CHILDREN.route) },
                                onOpenChildProfile = { navController.navigate(MadarRoutes.childProfile(it)) },
                                onOpenTeacherDetails = { sid, tid -> navController.navigate(MadarRoutes.teacherDetails(sid, tid)) },
                                onOpenAllTeachers = { navController.navigate(MadarRoutes.FAMILY_TEACHERS) },
                                onOpenSchedule = { navigateToRouteTab(navController, MadarBottomTab.SCHEDULE.route) },
                                onOpenHomework = { navController.navigate(MadarRoutes.HOMEWORK) },
                                onOpenExams = { navController.navigate(MadarRoutes.exams(it)) },
                                onOpenAttendance = { navController.navigate(MadarRoutes.attendance(it)) },
                                onOpenPayments = { navController.navigate(MadarRoutes.PAYMENTS) },
                                onOpenAnnouncements = { navController.navigate(MadarRoutes.ANNOUNCEMENTS) },
                                onOpenLinkChild = { dataViewModel.prepareNewChildLink(); navController.navigate(MadarRoutes.LINK_CHILD) },
                                onOpenAccount = { navigateToRouteTab(navController, MadarBottomTab.ACCOUNT.route) },
                                onOpenMessaging = { navigateToRouteTab(navController, MadarBottomTab.MESSAGING.route) },
                                onRetry = { dataViewModel.refresh(sessionState.selectedChildId) },
                            )
                        }

                        composable(
                            route = MadarRoutes.CHILDREN,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/children" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            ChildrenListScreen(
                                uiState = uiState,
                                onChildClick = { childId ->
                                    sessionViewModel.selectChild(childId)
                                    navController.navigate(MadarRoutes.childProfile(childId))
                                },
                                onAddChildClick = { dataViewModel.prepareNewChildLink(); navController.navigate(MadarRoutes.LINK_CHILD) },
                                onRetry = { dataViewModel.refresh(sessionState.selectedChildId) },
                            )
                        }

                        composable(
                            route = MadarRoutes.FAMILY_TEACHERS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/teachers" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            FamilyTeachersScreen(
                                uiState = uiState,
                                onBack = { navController.popBackStack() },
                                onOpenTeacherDetails = { studentId, teacherId ->
                                    navController.navigate(MadarRoutes.teacherDetails(studentId, teacherId))
                                },
                                onRetry = { dataViewModel.refresh(sessionState.selectedChildId) },
                            )
                        }

                        composable(
                            route = MadarRoutes.SCHEDULE,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/schedule" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            ScheduleScreen(
                                uiState = uiState,
                                onSetWeeklyMode = { dataViewModel.setScheduleMode(it) },
                                onSelectDay = { dataViewModel.setScheduleDay(it) },
                                onSelectFilters = { s, t -> dataViewModel.setScheduleFilters(s, t) },
                                onOpenTeacherDetails = { sid, tid -> navController.navigate(MadarRoutes.teacherDetails(sid, tid)) },
                                onRetry = { dataViewModel.refresh(sessionState.selectedChildId) },
                            )
                        }

                        composable(
                            route = MadarRoutes.NOTIFICATIONS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/notifications" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            NotificationsCenterScreen(
                                uiState = uiState,
                                onSelectFilters = { t, s, tid, unread ->
                                    dataViewModel.setNotificationFilters(t, s, tid, unread)
                                },
                                onNotificationClick = { notif ->
                                    dataViewModel.markNotificationRead(notif.id)
                                    sessionViewModel.selectChild(notif.studentId)
                                    when (notif.destination) {
                                        NotificationDestination.ATTENDANCE -> navController.navigate(MadarRoutes.attendance(notif.studentId))
                                        NotificationDestination.HOMEWORK -> navController.navigate(MadarRoutes.HOMEWORK)
                                        NotificationDestination.EXAMS,
                                        NotificationDestination.ONLINE_EXAMS,
                                        NotificationDestination.ONLINE_RECITATIONS -> navController.navigate(MadarRoutes.exams(notif.studentId))
                                        NotificationDestination.ANNOUNCEMENTS -> navController.navigate(MadarRoutes.ANNOUNCEMENTS)
                                        NotificationDestination.PAYMENTS -> navController.navigate(MadarRoutes.PAYMENTS)
                                        NotificationDestination.TEACHER_DETAILS -> navController.navigate(MadarRoutes.teacherDetails(notif.studentId, notif.teacherId))
                                    }
                                },
                                onArchiveNotification = { dataViewModel.archiveNotification(it) },
                                onOpenSettings = { navController.navigate(MadarRoutes.NOTIFICATION_SETTINGS) },
                                onRetry = { dataViewModel.refresh(sessionState.selectedChildId) },
                            )
                        }

                        composable(
                            route = MadarRoutes.ACCOUNT,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/account" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            AccountSettingsScreen(
                                sessionState = sessionState,
                                uiState = uiState,
                                onToggleDarkTheme = { sessionViewModel.toggleDarkTheme(it) },
                                onToggleRtl = { sessionViewModel.toggleRtl(it) },
                                themeMode = currentThemeMode,
                                onSelectThemeMode = { mode ->
                                    when (mode) {
                                        MadarThemeMode.AUTO -> {
                                            useAutoTheme = true
                                            sessionViewModel.toggleDarkTheme(systemIsDark)
                                        }
                                        MadarThemeMode.LIGHT -> {
                                            useAutoTheme = false
                                            sessionViewModel.toggleDarkTheme(false)
                                        }
                                        MadarThemeMode.DARK -> {
                                            useAutoTheme = false
                                            sessionViewModel.toggleDarkTheme(true)
                                        }
                                    }
                                },
                                onOpenLinkChild = { dataViewModel.prepareNewChildLink(); navController.navigate(MadarRoutes.LINK_CHILD) },
                                onOpenNotificationsSettings = { navController.navigate(MadarRoutes.NOTIFICATION_SETTINGS) },
                                onOpenMessaging = { navigateToRouteTab(navController, MadarBottomTab.MESSAGING.route) },
                                onOpenPayments = { navController.navigate(MadarRoutes.PAYMENTS) },
                                onOpenFamilyRelations = { navController.navigate(MadarRoutes.FAMILY_RELATIONS) },
                                onDeleteAccount = { onResult -> sessionViewModel.deleteAccount(onResult) },
                                onChangePassword = { currentPassword, newPassword, onResult ->
                                    sessionViewModel.changePassword(currentPassword, newPassword, onResult)
                                },
                                onSignOut = {
                                    sessionViewModel.signOutToWelcome()
                                    navController.navigate(MadarRoutes.WELCOME) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                },
                                showBack = navController.previousBackStackEntry != null,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.CHILD_PROFILE,
                            arguments = listOf(navArgument("childId") { type = NavType.StringType }),
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/child/{childId}" }),
                        ) { entry ->
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            val childId = entry.arguments?.getString("childId") ?: ""
                            LaunchedEffect(childId) {
                                if (childId.isNotBlank() && sessionState.selectedChildId != childId) {
                                    sessionViewModel.selectChild(childId)
                                }
                            }
                            ChildProfileScreen(
                                childId = childId,
                                uiState = uiState,
                                onBack = { navController.popBackStack() },
                                onOpenTeacherDetails = { sid, tid -> navController.navigate(MadarRoutes.teacherDetails(sid, tid)) },
                                onOpenFullAttendance = { navController.navigate(MadarRoutes.attendance(it)) },
                                onOpenFullHomework = { navController.navigate(MadarRoutes.HOMEWORK) },
                                onOpenFullExams = { navController.navigate(MadarRoutes.exams(it)) },
                                onOpenFullReports = { navController.navigate(MadarRoutes.reports(it)) },
                                onOpenFullPayments = { navController.navigate(MadarRoutes.PAYMENTS) },
                                onOpenFullAnnouncements = { navController.navigate(MadarRoutes.ANNOUNCEMENTS) },
                                onLinkTeacher = { dataViewModel.prepareTeacherLink(childId); navController.navigate(MadarRoutes.LINK_CHILD) },
                                onCreateStudentAccountInvitation = { id, regenerate -> dataViewModel.createStudentAccountInvitation(id, regenerate) },
                                onRetry = { dataViewModel.refresh(childId) },
                            )
                        }

                        composable(
                            route = MadarRoutes.TEACHER_DETAILS,
                            arguments = listOf(
                                navArgument("studentId") { type = NavType.StringType },
                                navArgument("teacherId") { type = NavType.StringType },
                            ),
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/teacher/{studentId}/{teacherId}" }),
                        ) { entry ->
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            val studentId = entry.arguments?.getString("studentId") ?: ""
                            val teacherId = entry.arguments?.getString("teacherId") ?: ""
                            TeacherDetailsScreen(
                                studentId = studentId,
                                teacherId = teacherId,
                                uiState = uiState,
                                onRetry = { dataViewModel.refresh(studentId) },
                                onBack = { navController.popBackStack() },
                                onOpenMessagingThread = { allowStudentParticipation ->
                                    dataViewModel.openOrCreateTeacherThread(
                                        studentId = studentId,
                                        teacherId = teacherId,
                                        allowStudentParticipation = allowStudentParticipation,
                                    ) { realId ->
                                        navController.navigate(MadarRoutes.messageThread(realId))
                                    }
                                },
                            )
                        }

                        composable(
                            route = MadarRoutes.ATTENDANCE,
                            arguments = listOf(navArgument("studentId") { type = NavType.StringType }),
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/attendance/{studentId}" }),
                        ) { entry ->
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            val studentId = entry.arguments?.getString("studentId") ?: ""
                            AttendanceScreen(
                                studentId = studentId,
                                uiState = uiState,
                                onSelectTeacherFilter = { dataViewModel.setAttendanceFilters(teacherId = it) },
                                onSelectMonthFilter = { dataViewModel.setAttendanceFilters(month = it) },
                                onRetry = { dataViewModel.refresh(studentId) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.HOMEWORK,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/homework" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            HomeworkScreen(
                                uiState = uiState,
                                onSelectCategory = { dataViewModel.setHomeworkCategory(it) },
                                onSelectStudentFilter = { dataViewModel.setHomeworkStudentFilter(it) },
                                onSelectTeacherFilter = { dataViewModel.setHomeworkTeacherFilter(it) },
                                onSearchChange = { dataViewModel.setHomeworkSearch(it) },
                                onRetry = { dataViewModel.refresh(sessionState.selectedChildId) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.EXAMS,
                            arguments = listOf(navArgument("studentId") { type = NavType.StringType }),
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/exams/{studentId}" }),
                        ) { entry ->
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            val studentId = entry.arguments?.getString("studentId") ?: ""
                            ExamsAndResultsScreen(
                                studentId = studentId,
                                uiState = uiState,
                                onRetry = { dataViewModel.refresh(studentId) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.REPORTS,
                            arguments = listOf(navArgument("studentId") { type = NavType.StringType }),
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/reports/{studentId}" }),
                        ) { entry ->
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            val studentId = entry.arguments?.getString("studentId") ?: ""
                            ReportsScreen(
                                studentId = studentId,
                                uiState = uiState,
                                onSelectCategory = { dataViewModel.setReportCategoryFilter(it) },
                                onRetry = { dataViewModel.refresh(studentId) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.PAYMENTS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/payments" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            PaymentsScreen(
                                uiState = uiState,
                                onSelectStudentFilter = { dataViewModel.setPaymentStudentFilter(it) },
                                onRetry = { dataViewModel.refresh(sessionState.selectedChildId) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.ANNOUNCEMENTS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/announcements" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            AnnouncementsScreen(
                                uiState = uiState,
                                onSelectFilters = { c, s -> dataViewModel.setAnnouncementFilters(c, s) },
                                onRetry = { dataViewModel.refresh(sessionState.selectedChildId) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.NOTIFICATION_SETTINGS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/notification-settings" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            NotificationSettingsScreen(
                                uiState = uiState,
                                onToggleAll = { dataViewModel.toggleAllNotificationsSetting(it) },
                                onToggleChild = { id, e -> dataViewModel.toggleChildNotificationSetting(id, e) },
                                onToggleTeacher = { id, e -> dataViewModel.toggleTeacherNotificationSetting(id, e) },
                                onToggleType = { dataViewModel.toggleNotificationTypeSetting(it) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.MESSAGING,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/messages" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            MessagingListScreen(
                                uiState = uiState,
                                onOpenThread = { navController.navigate(MadarRoutes.messageThread(it)) },
                                onRetry = { dataViewModel.refresh(sessionState.selectedChildId) },
                                onBack = { navController.popBackStack() },
                                showBack = false,
                            )
                        }

                        composable(
                            route = MadarRoutes.MESSAGE_THREAD,
                            arguments = listOf(navArgument("threadId") { type = NavType.StringType }),
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/messages/{threadId}" }),
                        ) { entry ->
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            val threadId = entry.arguments?.getString("threadId") ?: ""
                            MessageThreadScreen(
                                threadId = threadId,
                                uiState = uiState,
                                onAttemptSend = { text, attachment -> dataViewModel.sendMessage(threadId, text, attachment) },
                                onRefreshThread = { dataViewModel.refreshMessageThread(it) },
                                onAttachmentSelected = { dataViewModel.selectMessageAttachment(it) },
                                onOpenAttachment = { dataViewModel.openMessageAttachment(it) },
                                onResolveAttachmentUrl = { dataViewModel.resolveMessageAttachmentUrl(it) },
                                onClearAttachmentUrl = { dataViewModel.clearAttachmentUrl() },
                                onDismissBlockedNotice = { dataViewModel.dismissMessagingNotice() },
                                onToggleReaction = { messageId, emoji -> dataViewModel.toggleMessageReaction(threadId, messageId, emoji) },
                                onReportThread = { dataViewModel.reportMessageThread(threadId) },
                                onBlockThread = { dataViewModel.blockMessageThread(threadId) },
                                onStartRealtime = { dataViewModel.startMessageRealtime(it) },
                                onStopRealtime = { dataViewModel.stopMessageRealtime(it) },
                                onBack = { navController.popBackStack() },
                                onRetry = {
                                    dataViewModel.refresh(sessionState.selectedChildId)
                                    dataViewModel.refreshMessageThread(threadId)
                                },
                            )
                        }

                        composable(
                            route = MadarRoutes.LINK_CHILD,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/link-child" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            LinkChildScreen(
                                uiState = uiState,
                                onCodeChange = { dataViewModel.updateLinkCodeInput(it) },
                                onEvaluateCode = { dataViewModel.evaluateLinkCode(it) },
                                onSelectTargetChild = { dataViewModel.setLinkTargetChild(it) },
                                onRelationshipChange = { dataViewModel.setLinkRelationship(it) },
                                onRetry = { dataViewModel.refresh(sessionState.selectedChildId) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.FAMILY_RELATIONS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://parent/family" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.PARENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            FamilyRelationsScreen(
                                uiState = uiState,
                                onRetry = { dataViewModel.refresh(sessionState.selectedChildId) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        // ==================== STUDENT EXPERIENCE (ROLE GUARDED) ====================
                        composable(
                            route = MadarRoutes.STUDENT_HOME,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/home" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentHomeScreen(
                                uiState = studentUiState,
                                isPreviewMode = sessionState.isPreviewMode,
                                onOpenNotifications = { navController.navigate(MadarRoutes.STUDENT_NOTIFICATIONS) },
                                onOpenTeacherDetails = { tid -> navController.navigate(MadarRoutes.studentTeacherDetails(tid)) },
                                onOpenSchedule = { navigateToRouteTab(navController, StudentBottomTab.SCHEDULE.route) },
                                onOpenHomework = { navController.navigate(MadarRoutes.STUDENT_HOMEWORK) },
                                onOpenExams = { navController.navigate(MadarRoutes.STUDENT_EXAMS) },
                                onOpenReports = { navController.navigate(MadarRoutes.STUDENT_REPORTS) },
                                onOpenPayments = { navController.navigate(MadarRoutes.STUDENT_PAYMENTS) },
                                onOpenAttendance = { navController.navigate(MadarRoutes.STUDENT_ATTENDANCE) },
                                onOpenAnnouncements = { navController.navigate(MadarRoutes.STUDENT_ANNOUNCEMENTS) },
                                onOpenMessaging = { navController.navigate(MadarRoutes.STUDENT_MESSAGING) },
                                onOpenPersonalSchedule = { navController.navigate(MadarRoutes.STUDENT_PLANNER) },
                                onOpenOnlineExams = { navController.navigate(MadarRoutes.STUDENT_ONLINE_EXAMS) },
                                onOpenOnlineRecitations = { navController.navigate(MadarRoutes.STUDENT_ONLINE_RECITATIONS) },
                                onOpenQuestionRecitations = { navController.navigate(MadarRoutes.STUDENT_ONLINE_QUESTION_RECITATIONS) },
                                onRetry = { studentDataViewModel.refresh() },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_STUDY,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/study" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentStudyHubScreen(
                                onOpenHomework = { navController.navigate(MadarRoutes.STUDENT_HOMEWORK) },
                                onOpenExams = { navController.navigate(MadarRoutes.STUDENT_EXAMS) },
                                onOpenAttendance = { navController.navigate(MadarRoutes.STUDENT_ATTENDANCE) },
                                onOpenReports = { navController.navigate(MadarRoutes.STUDENT_REPORTS) },
                                onOpenTeachers = { navController.navigate(MadarRoutes.STUDENT_TEACHERS) },
                                onOpenJoinTeacher = { navController.navigate(MadarRoutes.STUDENT_JOIN_TEACHER) },
                                onOpenPlanner = { navController.navigate(MadarRoutes.STUDENT_PLANNER) },
                                onOpenMaterials = { navController.navigate(MadarRoutes.STUDENT_MATERIALS) },
                                onOpenWeeklyGoals = { navController.navigate(MadarRoutes.STUDENT_WEEKLY_GOALS) },
                                onOpenFlashcards = { navController.navigate(MadarRoutes.STUDENT_FLASHCARD_PRACTICE) },
                                onOpenSchedule = { navController.navigate(MadarRoutes.STUDENT_SCHEDULE) },
                                onOpenOnlineExams = { navController.navigate(MadarRoutes.STUDENT_ONLINE_EXAMS) },
                                onOpenQuestionRecitations = { navController.navigate(MadarRoutes.STUDENT_ONLINE_QUESTION_RECITATIONS) },
                                onOpenAudioRecitations = { navController.navigate(MadarRoutes.STUDENT_ONLINE_RECITATIONS) },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_MATERIALS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/materials" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentLearningMaterialsScreen(
                                uiState = studentUiState,
                                onRetry = { studentDataViewModel.refresh() },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_WEEKLY_GOALS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/weekly-goals" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentWeeklyGoalsScreen(
                                uiState = studentUiState,
                                onBack = { navController.popBackStack() },
                                onOpenPlanner = { navController.navigate(MadarRoutes.STUDENT_PLANNER) },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_FLASHCARD_PRACTICE,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/flashcards" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentFlashcardPracticeScreen(
                                uiState = studentUiState,
                                onBack = { navController.popBackStack() },
                                onOpenPlanner = { navController.navigate(MadarRoutes.STUDENT_PLANNER) },
                                onMarkLearned = { id -> studentDataViewModel.setStudentPersonalItemCompleted(id, true) },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_TEACHERS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/teachers" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentTeachersScreen(
                                uiState = studentUiState,
                                onTeacherClick = { tid -> navController.navigate(MadarRoutes.studentTeacherDetails(tid)) },
                                onJoinTeacherClick = { navController.navigate(MadarRoutes.STUDENT_JOIN_TEACHER) },
                                onRetry = { studentDataViewModel.refresh() },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_TEACHER_DETAILS,
                            arguments = listOf(navArgument("teacherId") { type = NavType.StringType }),
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/teacher/{teacherId}" }),
                        ) { entry ->
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            val teacherId = entry.arguments?.getString("teacherId") ?: ""
                            StudentTeacherDetailsScreen(
                                teacherId = teacherId,
                                uiState = studentUiState,
                                onRetry = { studentDataViewModel.refresh() },
                                onBack = { navController.popBackStack() },
                                onOpenMessagingThread = { tid -> navController.navigate(MadarRoutes.studentMessageThread(tid)) },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_SCHEDULE,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/schedule" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentScheduleScreen(
                                uiState = studentUiState,
                                onSetWeeklyMode = { studentDataViewModel.setScheduleMode(it) },
                                onSelectDay = { studentDataViewModel.setScheduleDay(it) },
                                onSelectTeacherFilter = { studentDataViewModel.setScheduleTeacherFilter(it) },
                                onOpenTeacherDetails = { tid -> navController.navigate(MadarRoutes.studentTeacherDetails(tid)) },
                                onRetry = { studentDataViewModel.refresh() },
                                onOpenPlanner = { navController.navigate(MadarRoutes.STUDENT_PLANNER) },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_PLANNER,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/planner" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentPlannerScreen(
                                uiState = studentUiState,
                                onBack = { navController.popBackStack() },
                                onRefresh = { studentDataViewModel.refreshStudentPersonalItems() },
                                onSave = { studentDataViewModel.saveStudentPersonalItem(it) },
                                onToggleCompleted = { id, completed ->
                                    studentDataViewModel.setStudentPersonalItemCompleted(id, completed)
                                },
                                onDelete = { studentDataViewModel.deleteStudentPersonalItem(it) },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_ATTENDANCE,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/attendance" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentAttendanceScreen(
                                uiState = studentUiState,
                                onSelectTeacherFilter = { studentDataViewModel.setAttendanceFilters(teacherId = it) },
                                onSelectMonthFilter = { studentDataViewModel.setAttendanceFilters(month = it) },
                                onRetry = { studentDataViewModel.refresh() },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_HOMEWORK,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/homework" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentHomeworkScreen(
                                uiState = studentUiState,
                                onSelectCategory = { studentDataViewModel.setHomeworkCategory(it) },
                                onSelectTeacherFilter = { studentDataViewModel.setHomeworkTeacherFilter(it) },
                                onSearchChange = { studentDataViewModel.setHomeworkSearch(it) },
                                onAttemptSubmitHomework = { task, attachment ->
                                    studentDataViewModel.attemptSubmitHomework(task, attachment)
                                },
                                onDismissSubmissionNotice = { studentDataViewModel.dismissSubmissionNotice() },
                                onRetry = { studentDataViewModel.refresh() },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_EXAMS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/exams" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentExamsScreen(
                                uiState = studentUiState,
                                onSubmitOnlineAssessment = { assessment, attachment ->
                                    studentDataViewModel.attemptSubmitOnlineAssessment(assessment, attachment)
                                },
                                onRetry = { studentDataViewModel.refresh() },
                                onBack = { navController.popBackStack() },
                                onOpenOnlineExams = { navController.navigate(MadarRoutes.STUDENT_ONLINE_EXAMS) },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_ONLINE_EXAMS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/online-exams" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentOnlineExamsScreen(
                                uiState = studentUiState,
                                onStartExam = { assessment, idemKey, onStarted ->
                                    studentDataViewModel.startOnlineAssessmentV2(assessment, idemKey, onStarted)
                                },
                                onStartExamV2 = { assessmentV2, idemKey, onStarted ->
                                    studentDataViewModel.startOnlineAssessmentV2(assessmentV2, idemKey, onStarted)
                                },
                                onOpenExamSession = { targetId ->
                                    navController.navigate(MadarRoutes.studentOnlineExamSession(targetId))
                                },
                                onOpenExamResult = { targetId, attemptId ->
                                    navController.navigate(MadarRoutes.studentOnlineExamResult(targetId, attemptId))
                                },
                                onRefresh = { studentDataViewModel.refreshOnlineAssessments() },
                                onDismissNotice = { studentDataViewModel.clearOnlineAssessmentNotice() },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_ONLINE_QUESTION_RECITATIONS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/online-question-recitations" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentOnlineExamsScreen(
                                uiState = studentUiState,
                                onStartExam = { assessment, idemKey, onStarted ->
                                    studentDataViewModel.startOnlineAssessmentV2(assessment, idemKey, onStarted)
                                },
                                onStartExamV2 = { assessmentV2, idemKey, onStarted ->
                                    studentDataViewModel.startOnlineAssessmentV2(assessmentV2, idemKey, onStarted)
                                },
                                onOpenExamSession = { targetId ->
                                    navController.navigate(MadarRoutes.studentOnlineExamSession(targetId))
                                },
                                onOpenExamResult = { targetId, attemptId ->
                                    navController.navigate(MadarRoutes.studentOnlineExamResult(targetId, attemptId))
                                },
                                onRefresh = { studentDataViewModel.refreshOnlineAssessments() },
                                onDismissNotice = { studentDataViewModel.clearOnlineAssessmentNotice() },
                                onBack = { navController.popBackStack() },
                                activityTypeFilter = OnlineAssessmentActivityType.RECITATION,
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_ONLINE_EXAM_SESSION,
                            arguments = listOf(navArgument("targetId") { type = NavType.StringType }),
                        ) { entry ->
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            val targetId = android.net.Uri.decode(entry.arguments?.getString("targetId").orEmpty())
                            StudentOnlineExamSessionScreen(
                                targetId = targetId,
                                uiState = studentUiState,
                                onOpenResult = { confirmedAttemptId ->
                                    navController.navigate(MadarRoutes.studentOnlineExamResult(targetId, confirmedAttemptId)) {
                                        popUpTo(MadarRoutes.studentOnlineExamSession(targetId)) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                },
                                onSubmitAnswer = { assessment, attachments ->
                                    studentDataViewModel.attemptSubmitOnlineAssessment(assessment, attachments)
                                },
                                onDismissNotice = { studentDataViewModel.clearOnlineAssessmentNotice() },
                                onExitSession = { navController.popBackStack() },
                                onGetAttemptLifecycleStateV1 = { attemptId, onLoaded ->
                                    studentDataViewModel.getOnlineAssessmentAttemptLifecycleStateV1(attemptId, onLoaded)
                                },
                                onRecordExplicitExitV1 = { attemptId, requestKey, expectedCount, onRecorded ->
                                    studentDataViewModel.recordOnlineAssessmentExplicitExitV1(
                                        attemptId,
                                        requestKey,
                                        expectedCount,
                                        onRecorded,
                                    )
                                },
                                onRecordExplicitReturnV1 = { attemptId, requestKey, expectedCount, onRecorded ->
                                    studentDataViewModel.recordOnlineAssessmentExplicitReturnV1(
                                        attemptId,
                                        requestKey,
                                        expectedCount,
                                        onRecorded,
                                    )
                                },
                                onPersistSessionV2 = { snapshot, onComplete ->
                                    studentDataViewModel.persistExamSessionLocally(
                                        context = context,
                                        session = snapshot,
                                        onComplete = onComplete,
                                    )
                                },
                                onClearSessionV2 = { studentId, targetId, attemptId ->
                                    studentDataViewModel.clearExamSessionLocally(
                                        context = context,
                                        studentId = studentId,
                                        targetId = targetId,
                                        attemptId = attemptId,
                                    )
                                },
                                onSyncDraftV2 = { attemptId, currentIdx, answers ->
                                    studentDataViewModel.syncExamDraftAnswersV2(attemptId, currentIdx, answers)
                                },
                                onResyncAfterReboot = { assessmentV2, idempotencyKey, onResynced, onFailed ->
                                    studentDataViewModel.resyncExamAttemptAfterReboot(
                                        assessment = assessmentV2,
                                        idempotencyKey = idempotencyKey,
                                        onResynced = onResynced,
                                        onFailed = onFailed,
                                    )
                                },
                                onSubmitExamV2 = { assessmentV2, attemptId, idempotencyKey, reason, answers, essayPages, onConfirmed, onPending ->
                                    studentDataViewModel.submitOnlineAssessmentV2(
                                        assessment = assessmentV2,
                                        attemptId = attemptId,
                                        idempotencyKey = idempotencyKey,
                                        reason = reason,
                                        answers = answers,
                                        essayPages = essayPages,
                                        onServerConfirmed = { confirmedAttemptId -> onConfirmed(confirmedAttemptId) },
                                        onPendingConfirmation = { onPending() },
                                    )
                                },
                                onUploadEssayPageV1 = { uploadTargetId, uploadAttemptId, page ->
                                    studentDataViewModel.uploadOnlineAssessmentEssayPageV1(
                                        targetId = uploadTargetId,
                                        attemptId = uploadAttemptId,
                                        page = page,
                                    )
                                },
                                onFinalizeQuestionPageManifestsV1 = { manifestAttemptId, pages ->
                                    studentDataViewModel.finalizeOnlineAssessmentQuestionPageManifestsV1(
                                        attemptId = manifestAttemptId,
                                        pages = pages,
                                    )
                                },
                                onQueueEssayPageUploadV2 = { queueStudentId, queueTargetId, queueAttemptId, page ->
                                    studentDataViewModel.queueOnlineAssessmentEssayPageV2(
                                        studentId = queueStudentId,
                                        targetId = queueTargetId,
                                        attemptId = queueAttemptId,
                                        page = page,
                                    )
                                },
                                onRemoveEssayPageUploadV2 = { queueStudentId, queueAttemptId, pageId ->
                                    studentDataViewModel.removeQueuedEssayPageUploadV2(
                                        studentId = queueStudentId,
                                        attemptId = queueAttemptId,
                                        pageId = pageId,
                                    )
                                },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_ONLINE_EXAM_RESULT,
                            arguments = listOf(
                                navArgument("targetId") { type = NavType.StringType },
                                navArgument("attemptId") { type = NavType.StringType },
                            ),
                        ) { entry ->
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            val targetId = android.net.Uri.decode(entry.arguments?.getString("targetId").orEmpty())
                            val attemptId = android.net.Uri.decode(entry.arguments?.getString("attemptId").orEmpty())
                            val activityLabel = ((studentUiState.onlineAssessmentsV2 as? com.example.domain.model.ScreenUiState.Success)
                                ?.data?.firstOrNull { it.targetId == targetId && !it.isDraft }
                                ?.activityType?.labelAr ?: "النشاط")
                            StudentOnlineAssessmentResultScreen(
                                attemptId = attemptId,
                                onLoadResult = { id -> studentDataViewModel.getStudentOnlineAssessmentAttemptResultV2(id) },
                                onLoadQuestionStatuses = { id ->
                                    studentDataViewModel.getOnlineAssessmentQuestionProcessingStatusV1(id)
                                },
                                onBack = { navController.popBackStack() },
                                activityLabel = activityLabel,
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_ONLINE_RECITATIONS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/online-recitations" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentOnlineRecitationsScreen(
                                uiState = studentUiState,
                                onOpenStudio = { targetId ->
                                    navController.navigate(MadarRoutes.studentRecitationStudio(targetId))
                                },
                                onRefresh = { studentDataViewModel.refreshOnlineRecitations() },
                                onDismissNotice = { studentDataViewModel.dismissRecitationNotice() },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_RECITATION_STUDIO,
                            arguments = listOf(navArgument("targetId") { type = NavType.StringType }),
                        ) { entry ->
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            val targetId = android.net.Uri.decode(entry.arguments?.getString("targetId").orEmpty())
                            StudentRecitationStudioScreen(
                                targetId = targetId,
                                uiState = studentUiState,
                                onStartRecitationAttempt = { recitation, idemKey, onStarted ->
                                    studentDataViewModel.startOnlineRecitation(recitation, idemKey, onStarted)
                                },
                                onSubmitRecitation = { attemptId, prefix, file, fileName, mime, dur, note, onConfirmed ->
                                    studentDataViewModel.submitOnlineRecitation(
                                        attemptId = attemptId,
                                        storagePrefix = prefix,
                                        audioFile = file,
                                        fileName = fileName,
                                        mimeType = mime,
                                        durationSeconds = dur,
                                        studentNote = note,
                                        onConfirmed = onConfirmed,
                                    )
                                },
                                onDismissNotice = { studentDataViewModel.dismissRecitationNotice() },
                                onClearSessionState = { studentDataViewModel.clearRecitationSessionState() },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_PAYMENTS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/payments" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentPaymentsScreen(
                                uiState = studentUiState,
                                onRetry = { studentDataViewModel.refresh() },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_REPORTS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/reports" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentReportsScreen(
                                uiState = studentUiState,
                                onRetry = { studentDataViewModel.refresh() },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_ANNOUNCEMENTS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/announcements" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentAnnouncementsScreen(
                                uiState = studentUiState,
                                onSelectFilters = { cat, tid -> studentDataViewModel.setAnnouncementFilters(cat, tid) },
                                onRetry = { studentDataViewModel.refresh() },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_NOTIFICATIONS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/notifications" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentNotificationsScreen(
                                uiState = studentUiState,
                                onSelectFilters = { type, tid, unread ->
                                    studentDataViewModel.setNotificationFilters(type, tid, unread)
                                },
                                onNotificationClick = { notif ->
                                    studentDataViewModel.markNotificationRead(notif.id)
                                    when (notif.destination) {
                                        NotificationDestination.ATTENDANCE -> navController.navigate(MadarRoutes.STUDENT_ATTENDANCE)
                                        NotificationDestination.HOMEWORK -> navController.navigate(MadarRoutes.STUDENT_HOMEWORK)
                                        NotificationDestination.EXAMS -> navController.navigate(MadarRoutes.STUDENT_EXAMS)
                                        NotificationDestination.ONLINE_EXAMS -> navController.navigate(MadarRoutes.STUDENT_ONLINE_EXAMS)
                                        NotificationDestination.ONLINE_RECITATIONS -> navController.navigate(MadarRoutes.STUDENT_ONLINE_QUESTION_RECITATIONS)
                                        NotificationDestination.ANNOUNCEMENTS -> navController.navigate(MadarRoutes.STUDENT_ANNOUNCEMENTS)
                                        NotificationDestination.TEACHER_DETAILS -> navController.navigate(MadarRoutes.studentTeacherDetails(notif.teacherId))
                                        NotificationDestination.PAYMENTS -> navigateToRouteTab(navController, StudentBottomTab.ACCOUNT.route)
                                    }
                                },
                                onArchiveNotification = { studentDataViewModel.archiveNotification(it) },
                                onOpenSettings = { navController.navigate(MadarRoutes.STUDENT_NOTIFICATION_SETTINGS) },
                                onRetry = { studentDataViewModel.refresh() },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_NOTIFICATION_SETTINGS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/notification-settings" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentNotificationSettingsScreen(
                                uiState = studentUiState,
                                onToggleAll = { studentDataViewModel.toggleAllNotificationsSetting(it) },
                                onToggleTeacher = { tid, e -> studentDataViewModel.toggleTeacherNotificationSetting(tid, e) },
                                onToggleType = { studentDataViewModel.toggleNotificationTypeSetting(it) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_JOIN_TEACHER,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/join-teacher" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentJoinTeacherScreen(
                                uiState = studentUiState,
                                onCodeChange = { studentDataViewModel.updateJoinCodeInput(it) },
                                onEvaluateCode = { studentDataViewModel.evaluateJoinCode(it) },
                                onJoinTeacher = { studentDataViewModel.joinTeacher() },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_MESSAGING,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/messages" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentMessagingListScreen(
                                uiState = studentUiState,
                                onOpenThread = { navController.navigate(MadarRoutes.studentMessageThread(it)) },
                                onRetry = { studentDataViewModel.refreshMessageThreads() },
                                onBack = { navController.popBackStack() },
                                onOpenTeachers = { navController.navigate(MadarRoutes.STUDENT_TEACHERS) },
                                onOpenAnnouncements = { navController.navigate(MadarRoutes.STUDENT_ANNOUNCEMENTS) },
                                onOpenChatGroups = { navController.navigate(MadarRoutes.STUDENT_CHAT_GROUPS) },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_CHAT_GROUPS,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/chat-groups" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentChatGroupsScreen(
                                onOpenGroup = { groupId -> navController.navigate(MadarRoutes.studentChatGroupThread(groupId)) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_CHAT_GROUP_THREAD,
                            arguments = listOf(navArgument("groupId") { type = NavType.StringType }),
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/chat-groups/{groupId}" }),
                        ) { entry ->
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentChatGroupThreadScreen(
                                groupId = entry.arguments?.getString("groupId").orEmpty(),
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_MESSAGE_THREAD,
                            arguments = listOf(navArgument("threadId") { type = NavType.StringType }),
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/messages/{threadId}" }),
                        ) { entry ->
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            val threadId = entry.arguments?.getString("threadId") ?: ""
                            StudentMessageThreadScreen(
                                threadId = threadId,
                                uiState = studentUiState,
                                onAttemptSend = { text, attachment -> studentDataViewModel.sendMessage(threadId, text, attachment) },
                                onRefreshThread = { studentDataViewModel.refreshMessageThread(it) },
                                onAttachmentSelected = { studentDataViewModel.selectMessageAttachment(it) },
                                onOpenAttachment = { studentDataViewModel.openMessageAttachment(it) },
                                onResolveAttachmentUrl = { studentDataViewModel.resolveMessageAttachmentUrl(it) },
                                onClearAttachmentUrl = { studentDataViewModel.clearAttachmentUrl() },
                                onDismissBlockedNotice = { studentDataViewModel.dismissMessagingNotice() },
                                onToggleReaction = { messageId, emoji -> studentDataViewModel.toggleMessageReaction(threadId, messageId, emoji) },
                                onReportThread = { studentDataViewModel.reportMessageThread(threadId) },
                                onBlockThread = { studentDataViewModel.blockMessageThread(threadId) },
                                onStartRealtime = { studentDataViewModel.startMessageRealtime(it) },
                                onStopRealtime = { studentDataViewModel.stopMessageRealtime(it) },
                                onBack = { navController.popBackStack() },
                                onRetry = {
                                    studentDataViewModel.refresh()
                                    studentDataViewModel.refreshMessageThread(threadId)
                                },
                            )
                        }

                        composable(
                            route = MadarRoutes.STUDENT_ACCOUNT,
                            deepLinks = listOf(navDeepLink { uriPattern = "madar://student/account" }),
                        ) {
                            if (sessionState.activeRole != AccountRole.STUDENT) {
                                RoleBlockedPlaceholder()
                                return@composable
                            }
                            StudentAccountSettingsScreen(
                                sessionState = sessionState,
                                uiState = studentUiState,
                                onToggleDarkTheme = { sessionViewModel.toggleDarkTheme(it) },
                                onToggleRtl = { sessionViewModel.toggleRtl(it) },
                                onOpenJoinTeacher = { navController.navigate(MadarRoutes.STUDENT_JOIN_TEACHER) },
                                onOpenMessaging = { navController.navigate(MadarRoutes.STUDENT_MESSAGING) },
                                onOpenPayments = { navController.navigate(MadarRoutes.STUDENT_PAYMENTS) },
                                onOpenNotificationsSettings = { navController.navigate(MadarRoutes.STUDENT_NOTIFICATION_SETTINGS) },
                                onDeleteAccount = { onResult -> sessionViewModel.deleteAccount(onResult) },
                                onChangePassword = { currentPassword, newPassword, onResult ->
                                    sessionViewModel.changePassword(currentPassword, newPassword, onResult)
                                },
                                onSignOut = {
                                    sessionViewModel.signOutToWelcome()
                                    studentDataViewModel.clearSessionData()
                                    navController.navigate(MadarRoutes.WELCOME) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                },
                            )
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun RoleBlockedPlaceholder() {
    MadarEmptyState(
        title = "صلاحية الوصول غير متطابقة",
        description = "يتم التحقق من هوية الحساب وتوجيهك إلى الشاشة المصرح بها فقط.",
    )
}

private fun navigateToRouteTab(navController: NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
