package com.example

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.rules.ActivityScenarioRule
import org.robolectric.shadows.ShadowLooper
import com.example.core.designsystem.MadarTheme
import com.example.domain.model.AccountRole
import com.example.domain.model.FamilyWeeklyInsightsCalculator
import com.example.domain.model.ScreenUiState
import com.example.domain.model.VerifiedAccountSession
import com.example.presentation.screens.academics.AttendanceScreen
import com.example.presentation.screens.academics.ExamsAndResultsScreen
import com.example.presentation.screens.academics.HomeworkScreen
import com.example.presentation.screens.academics.ReportsScreen
import com.example.presentation.screens.account.AccountSettingsScreen
import com.example.presentation.screens.account.FamilyRelationsScreen
import com.example.presentation.screens.account.LinkChildScreen
import com.example.presentation.screens.account.MadarThemeMode
import com.example.presentation.screens.announcements.AnnouncementsScreen
import com.example.presentation.screens.auth.OnboardingScreen
import com.example.presentation.screens.auth.RecoverAccountScreen
import com.example.presentation.screens.auth.RegisterParentScreen
import com.example.presentation.screens.auth.SignInScreen
import com.example.presentation.screens.auth.SplashScreen
import com.example.presentation.screens.auth.StudentRegisterScreen
import com.example.presentation.screens.auth.StudentSignInScreen
import com.example.presentation.screens.auth.VerifyCodeScreen
import com.example.presentation.screens.auth.WelcomeScreen
import com.example.presentation.screens.children.ChildProfileScreen
import com.example.presentation.screens.children.ChildrenListScreen
import com.example.presentation.screens.home.HomeDashboardScreen
import com.example.presentation.screens.messaging.MessageThreadScreen
import com.example.presentation.screens.messaging.MessagingListScreen
import com.example.presentation.screens.notifications.NotificationSettingsScreen
import com.example.presentation.screens.notifications.NotificationsCenterScreen
import com.example.presentation.screens.payments.PaymentsScreen
import com.example.presentation.screens.schedule.ScheduleScreen
import com.example.presentation.screens.student.StudentAccountSettingsScreen
import com.example.presentation.screens.student.StudentAnnouncementsScreen
import com.example.presentation.screens.student.StudentAttendanceScreen
import com.example.presentation.screens.student.StudentExamsScreen
import com.example.presentation.screens.student.StudentHomeScreen
import com.example.presentation.screens.student.StudentHomeworkScreen
import com.example.presentation.screens.student.StudentJoinTeacherScreen
import com.example.presentation.screens.student.StudentMessageThreadScreen
import com.example.presentation.screens.student.StudentMessagingListScreen
import com.example.presentation.screens.student.StudentNotificationSettingsScreen
import com.example.presentation.screens.student.StudentNotificationsScreen
import com.example.presentation.screens.student.StudentReportsScreen
import com.example.presentation.screens.student.StudentScheduleScreen
import com.example.presentation.screens.student.StudentTeacherDetailsScreen
import com.example.presentation.screens.student.StudentTeachersScreen
import com.example.presentation.screens.teachers.FamilyTeachersScreen
import com.example.presentation.screens.teachers.TeacherDetailsScreen
import com.example.presentation.state.AuthUiState
import com.example.presentation.state.ParentDashboardUiState
import com.example.presentation.state.ParentSessionUiState
import com.example.presentation.state.StudentDashboardUiState
import com.example.preview.MadarPreviewData
import com.example.preview.PreviewMadarRepository
import com.example.preview.PreviewStudentRepository
import kotlinx.coroutines.runBlocking
import kotlin.math.abs

internal typealias ComposeActivityRule =
    AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>

internal enum class ResponsiveScreenId {
    SPLASH,
    ONBOARDING,
    WELCOME,
    SIGN_IN,
    REGISTER_PARENT,
    RECOVER_ACCOUNT,
    VERIFY_CODE,
    STUDENT_SIGN_IN,
    STUDENT_REGISTER,
    HOME_DASHBOARD,
    CHILDREN_LIST,
    CHILD_PROFILE,
    FAMILY_TEACHERS,
    TEACHER_DETAILS,
    SCHEDULE,
    NOTIFICATIONS_CENTER,
    NOTIFICATION_SETTINGS,
    ATTENDANCE,
    HOMEWORK,
    EXAMS_AND_RESULTS,
    REPORTS,
    PAYMENTS,
    ANNOUNCEMENTS,
    MESSAGING_LIST,
    MESSAGE_THREAD,
    LINK_CHILD,
    ACCOUNT_SETTINGS,
    FAMILY_RELATIONS,
    STUDENT_HOME,
    STUDENT_TEACHERS,
    STUDENT_TEACHER_DETAILS,
    STUDENT_SCHEDULE,
    STUDENT_ATTENDANCE,
    STUDENT_HOMEWORK,
    STUDENT_EXAMS,
    STUDENT_REPORTS,
    STUDENT_ANNOUNCEMENTS,
    STUDENT_NOTIFICATIONS,
    STUDENT_NOTIFICATION_SETTINGS,
    STUDENT_MESSAGING_LIST,
    STUDENT_MESSAGE_THREAD,
    STUDENT_JOIN_TEACHER,
    STUDENT_ACCOUNT_SETTINGS,
}

internal object ResponsiveAuditFixtures {
    const val PRIMARY_CHILD_ID = "child_ahmed"

    fun buildAuthUiState(): AuthUiState = AuthUiState(
        identifier = "parent.account@madarfamily.example.com",
        password = "Password123!",
        fullName = "عبدالله محمد المنصور القحطاني",
        email = "parent.account@madarfamily.example.com",
        phone = "0551234567",
        otpCode = "123456",
        pendingVerificationEmail = "parent.account@madarfamily.example.com",
        requiresPasswordSetup = true,
    )

    fun buildParentSession(darkTheme: Boolean): ParentSessionUiState = ParentSessionUiState(
        isPreviewMode = true,
        isAuthenticatedOrPreview = true,
        verifiedSession = VerifiedAccountSession(
            userId = "parent_preview_1",
            role = AccountRole.PARENT,
            fullName = MadarPreviewData.parentAccount.fullName,
            identifier = MadarPreviewData.parentAccount.email,
            isPreviewMode = true,
        ),
        availableRoles = listOf(AccountRole.PARENT),
        isDarkTheme = darkTheme,
        isRtl = true,
        selectedChildId = PRIMARY_CHILD_ID,
        parentAccount = ScreenUiState.Success(MadarPreviewData.parentAccount),
    )

    fun buildStudentSession(darkTheme: Boolean): ParentSessionUiState {
        val studentProfile = MadarPreviewData.studentProfiles[PRIMARY_CHILD_ID]
        return ParentSessionUiState(
            isPreviewMode = true,
            isAuthenticatedOrPreview = true,
            verifiedSession = VerifiedAccountSession(
                userId = "student_preview_1",
                role = AccountRole.STUDENT,
                fullName = studentProfile?.fullName ?: "أحمد المنصور",
                identifier = "ahmed@madarfamily.example.com",
                boundStudentId = PRIMARY_CHILD_ID,
                isPreviewMode = true,
            ),
            availableRoles = listOf(AccountRole.STUDENT),
            isDarkTheme = darkTheme,
            isRtl = true,
            selectedChildId = PRIMARY_CHILD_ID,
        )
    }

    fun buildParentUiState(): ParentDashboardUiState = runBlocking {
        val repo = PreviewMadarRepository()
        val child = MadarPreviewData.children.firstOrNull { it.id == PRIMARY_CHILD_ID }
            ?: MadarPreviewData.children.first()
        val insights = MadarPreviewData.children.map { c ->
            FamilyWeeklyInsightsCalculator.calculate(
                child = c,
                attendance = MadarPreviewData.attendanceRecords.filter { it.studentId == c.id },
                homework = MadarPreviewData.homeworkTasks.filter { it.studentId == c.id },
                exams = MadarPreviewData.examResults.filter { it.studentId == c.id },
            )
        }
        ParentDashboardUiState(
            parentAccount = repo.getParentAccount(),
            children = repo.getChildren(),
            selectedChild = child,
            allTeachers = MadarPreviewData.teachers,
            allTeachersState = repo.getAllTeachers(),
            selectedChildTeachers = repo.getTeachersForStudent(child.id),
            recentActivities = ScreenUiState.Success(MadarPreviewData.activities),
            upcomingItems = repo.getUpcomingScheduleItems(child.id),
            attendance = repo.getAttendanceRecords(child.id),
            homework = repo.getHomeworkTasks(null),
            exams = repo.getExamResults(child.id),
            progressSeries = repo.getSubjectProgressSeries(child.id),
            evaluations = repo.getTeacherEvaluations(child.id),
            reports = repo.getAcademicReports(child.id),
            payments = repo.getPaymentRecords(null),
            weeklySchedule = repo.getWeeklySchedule(),
            announcements = repo.getAnnouncements(null),
            notifications = repo.getNotifications(),
            messageThreads = repo.getMessageThreads(null),
            pendingLinks = repo.getPendingLinkRequests(),
            familyRelations = repo.getFamilyRelations(),
            weeklyInsights = ScreenUiState.Success(insights),
        )
    }

    fun buildStudentUiState(): StudentDashboardUiState = runBlocking {
        val repo = PreviewStudentRepository(PRIMARY_CHILD_ID)
        StudentDashboardUiState(
            boundStudentId = PRIMARY_CHILD_ID,
            profile = repo.getStudentProfile(),
            teachers = repo.getLinkedTeachers(),
            recentActivities = repo.getRecentActivities(),
            upcomingItems = repo.getUpcomingScheduleItems(),
            attendance = repo.getAttendanceRecords(),
            homework = repo.getHomeworkTasks(),
            exams = repo.getExamResults(),
            progressSeries = repo.getSubjectProgressSeries(),
            evaluations = repo.getTeacherEvaluations(),
            reports = repo.getAcademicReports(),
            weeklySchedule = repo.getWeeklySchedule(),
            announcements = repo.getAnnouncements(),
            notifications = repo.getNotifications(),
            messageThreads = repo.getMessageThreads(),
        )
    }

    val firstTeacherId: String
        get() = MadarPreviewData.teachers.firstOrNull { it.studentId == PRIMARY_CHILD_ID }?.id
            ?: MadarPreviewData.teachers.first().id

    val firstThreadId: String
        get() = MadarPreviewData.messageThreads.firstOrNull { it.studentId == PRIMARY_CHILD_ID }?.id
            ?: MadarPreviewData.messageThreads.first().id
}

@Composable
internal fun ResponsiveTestHost(
    fontScale: Float,
    darkTheme: Boolean,
    isRtl: Boolean = true,
    content: @Composable () -> Unit,
) {
    val baseDensity = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density = baseDensity.density, fontScale = fontScale),
    ) {
        MadarTheme(darkTheme = darkTheme, isRtl = isRtl) {
            Box(modifier = Modifier.fillMaxSize()) {
                content()
            }
        }
    }
}

@Composable
internal fun RenderAuditScreen(
    screen: ResponsiveScreenId,
    darkTheme: Boolean,
    authState: AuthUiState,
    parentState: ParentDashboardUiState,
    studentState: StudentDashboardUiState,
) {
    val childId = ResponsiveAuditFixtures.PRIMARY_CHILD_ID
    val teacherId = ResponsiveAuditFixtures.firstTeacherId
    val threadId = ResponsiveAuditFixtures.firstThreadId

    key(screen, darkTheme) {
        when (screen) {
            ResponsiveScreenId.SPLASH -> SplashScreen(onFinished = {})
            ResponsiveScreenId.ONBOARDING -> OnboardingScreen(onComplete = {})
            ResponsiveScreenId.WELCOME -> WelcomeScreen(
                onSignInClick = {},
                onCreateParentAccountClick = {},
                onStudentLoginClick = {},
                onEnterPreviewMode = {},
                onEnterEmptyProductionMode = {},
            )
            ResponsiveScreenId.SIGN_IN -> SignInScreen(
                authState = authState,
                onUpdateField = { _, _ -> },
                onSubmit = {},
                onRecoverClick = {},
                onVerifyClick = {},
                onCreateAccountClick = {},
                onEnterPreviewMode = {},
                onBack = {},
            )
            ResponsiveScreenId.REGISTER_PARENT -> RegisterParentScreen(
                authState = authState,
                onUpdateField = { _, _, _, _ -> },
                onSubmit = {},
                onVerifyClick = {},
                onBack = {},
                onSwitchToStudentRegister = {},
            )
            ResponsiveScreenId.RECOVER_ACCOUNT -> RecoverAccountScreen(
                authState = authState,
                onUpdateIdentifier = {},
                onSubmit = {},
                onGoToVerify = {},
                onBack = {},
            )
            ResponsiveScreenId.VERIFY_CODE -> VerifyCodeScreen(
                authState = authState,
                onUpdateCode = {},
                onUpdatePassword = {},
                onSubmit = {},
                onResendClick = {},
                onBack = {},
            )
            ResponsiveScreenId.STUDENT_SIGN_IN -> StudentSignInScreen(
                authState = authState,
                onUpdateField = { _, _ -> },
                onSubmit = {},
                onRecoverClick = {},
                onRegisterClick = {},
                onEnterStudentPreviewMode = {},
                onEnterStudentEmptyProductionMode = {},
                onBack = {},
            )
            ResponsiveScreenId.STUDENT_REGISTER -> StudentRegisterScreen(
                authState = authState,
                onSubmit = { _, _, _ -> },
                onBack = {},
                onSwitchToParentRegister = {},
            )
            ResponsiveScreenId.HOME_DASHBOARD -> HomeDashboardScreen(
                uiState = parentState,
                isPreviewMode = true,
                onSelectChild = {},
                onOpenNotifications = {},
                onOpenChildren = {},
                onOpenChildProfile = {},
                onOpenTeacherDetails = { _, _ -> },
                onOpenAllTeachers = {},
                onOpenSchedule = {},
                onOpenHomework = {},
                onOpenExams = {},
                onOpenAttendance = {},
                onOpenPayments = {},
                onOpenAnnouncements = {},
                onOpenLinkChild = {},
                onOpenAccount = {},
                onOpenMessaging = {},
                onRetry = {},
            )
            ResponsiveScreenId.CHILDREN_LIST -> ChildrenListScreen(
                uiState = parentState,
                onChildClick = {},
                onAddChildClick = {},
                onRetry = {},
            )
            ResponsiveScreenId.CHILD_PROFILE -> ChildProfileScreen(
                childId = childId,
                uiState = parentState,
                onBack = {},
                onOpenTeacherDetails = { _, _ -> },
                onOpenFullAttendance = {},
                onOpenFullHomework = {},
                onOpenFullExams = {},
                onOpenFullReports = {},
                onOpenFullPayments = {},
                onOpenFullAnnouncements = {},
                onLinkTeacher = {},
                onCreateStudentAccountInvitation = { _, _ -> },
                onRetry = {},
            )
            ResponsiveScreenId.FAMILY_TEACHERS -> FamilyTeachersScreen(
                uiState = parentState,
                onBack = {},
                onOpenTeacherDetails = { _, _ -> },
                onRetry = {},
            )
            ResponsiveScreenId.TEACHER_DETAILS -> TeacherDetailsScreen(
                studentId = childId,
                teacherId = teacherId,
                uiState = parentState,
                onRetry = {},
                onBack = {},
                onOpenMessagingThread = {},
            )
            ResponsiveScreenId.SCHEDULE -> ScheduleScreen(
                uiState = parentState,
                onSetWeeklyMode = {},
                onSelectDay = {},
                onSelectFilters = { _, _ -> },
                onOpenTeacherDetails = { _, _ -> },
                onRetry = {},
            )
            ResponsiveScreenId.NOTIFICATIONS_CENTER -> NotificationsCenterScreen(
                uiState = parentState,
                onSelectFilters = { _, _, _, _ -> },
                onNotificationClick = {},
                onArchiveNotification = {},
                onOpenSettings = {},
                onRetry = {},
            )
            ResponsiveScreenId.NOTIFICATION_SETTINGS -> NotificationSettingsScreen(
                uiState = parentState,
                onToggleAll = {},
                onToggleChild = { _, _ -> },
                onToggleTeacher = { _, _ -> },
                onToggleType = {},
                onBack = {},
            )
            ResponsiveScreenId.ATTENDANCE -> AttendanceScreen(
                studentId = childId,
                uiState = parentState,
                onSelectTeacherFilter = {},
                onSelectMonthFilter = {},
                onRetry = {},
                onBack = {},
            )
            ResponsiveScreenId.HOMEWORK -> HomeworkScreen(
                uiState = parentState,
                onSelectCategory = {},
                onSelectStudentFilter = {},
                onSelectTeacherFilter = {},
                onSearchChange = {},
                onRetry = {},
                onBack = {},
            )
            ResponsiveScreenId.EXAMS_AND_RESULTS -> ExamsAndResultsScreen(
                studentId = childId,
                uiState = parentState,
                onRetry = {},
                onBack = {},
            )
            ResponsiveScreenId.REPORTS -> ReportsScreen(
                studentId = childId,
                uiState = parentState,
                onSelectCategory = {},
                onRetry = {},
                onBack = {},
            )
            ResponsiveScreenId.PAYMENTS -> PaymentsScreen(
                uiState = parentState,
                onSelectStudentFilter = {},
                onRetry = {},
                onBack = {},
            )
            ResponsiveScreenId.ANNOUNCEMENTS -> AnnouncementsScreen(
                uiState = parentState,
                onSelectFilters = { _, _ -> },
                onRetry = {},
                onBack = {},
            )
            ResponsiveScreenId.MESSAGING_LIST -> MessagingListScreen(
                uiState = parentState,
                onOpenThread = {},
                onRetry = {},
                onBack = {},
                showBack = false,
            )
            ResponsiveScreenId.MESSAGE_THREAD -> MessageThreadScreen(
                threadId = threadId,
                uiState = parentState,
                onAttemptSend = { _, _ -> },
                onRefreshThread = {},
                onAttachmentSelected = {},
                onOpenAttachment = {},
                onResolveAttachmentUrl = { null },
                onClearAttachmentUrl = {},
                onDismissBlockedNotice = {},
                onToggleReaction = { _, _ -> },
                onReportThread = {},
                onBlockThread = {},
                onStartRealtime = {},
                onStopRealtime = {},
                onBack = {},
                onRetry = {},
            )
            ResponsiveScreenId.LINK_CHILD -> LinkChildScreen(
                uiState = parentState,
                onCodeChange = {},
                onEvaluateCode = {},
                onSelectTargetChild = {},
                onRelationshipChange = {},
                onRetry = {},
                onBack = {},
            )
            ResponsiveScreenId.ACCOUNT_SETTINGS -> AccountSettingsScreen(
                sessionState = ResponsiveAuditFixtures.buildParentSession(darkTheme),
                uiState = parentState,
                onTogglePreviewMode = {},
                onToggleDarkTheme = {},
                onToggleRtl = {},
                themeMode = if (darkTheme) MadarThemeMode.DARK else MadarThemeMode.LIGHT,
                onSelectThemeMode = {},
                onSelectSimulation = {},
                onOpenLinkChild = {},
                onOpenNotificationsSettings = {},
                onOpenMessaging = {},
                onOpenPayments = {},
                onOpenFamilyRelations = {},
                onDeleteAccount = {},
                onSignOut = {},
                showBack = true,
                onBack = {},
            )
            ResponsiveScreenId.FAMILY_RELATIONS -> FamilyRelationsScreen(
                uiState = parentState,
                onRetry = {},
                onBack = {},
            )
            ResponsiveScreenId.STUDENT_HOME -> StudentHomeScreen(
                uiState = studentState,
                isPreviewMode = true,
                onOpenNotifications = {},
                onOpenTeachers = {},
                onOpenTeacherDetails = {},
                onOpenSchedule = {},
                onOpenHomework = {},
                onOpenExams = {},
                onOpenReports = {},
                onOpenAttendance = {},
                onOpenAnnouncements = {},
                onOpenJoinTeacher = {},
                onOpenMessaging = {},
                onRetry = {},
            )
            ResponsiveScreenId.STUDENT_TEACHERS -> StudentTeachersScreen(
                uiState = studentState,
                onTeacherClick = {},
                onJoinTeacherClick = {},
                onRetry = {},
            )
            ResponsiveScreenId.STUDENT_TEACHER_DETAILS -> StudentTeacherDetailsScreen(
                teacherId = teacherId,
                uiState = studentState,
                onRetry = {},
                onBack = {},
                onOpenMessagingThread = {},
            )
            ResponsiveScreenId.STUDENT_SCHEDULE -> StudentScheduleScreen(
                uiState = studentState,
                onSetWeeklyMode = {},
                onSelectDay = {},
                onSelectTeacherFilter = {},
                onOpenTeacherDetails = {},
                onRetry = {},
            )
            ResponsiveScreenId.STUDENT_ATTENDANCE -> StudentAttendanceScreen(
                uiState = studentState,
                onSelectTeacherFilter = {},
                onSelectMonthFilter = {},
                onRetry = {},
                onBack = {},
            )
            ResponsiveScreenId.STUDENT_HOMEWORK -> StudentHomeworkScreen(
                uiState = studentState,
                onSelectCategory = {},
                onSelectTeacherFilter = {},
                onSearchChange = {},
                onAttemptSubmitHomework = { _, _ -> },
                onDismissSubmissionNotice = {},
                onRetry = {},
                onBack = {},
            )
            ResponsiveScreenId.STUDENT_EXAMS -> StudentExamsScreen(
                uiState = studentState,
                onRetry = {},
                onBack = {},
            )
            ResponsiveScreenId.STUDENT_REPORTS -> StudentReportsScreen(
                uiState = studentState,
                onRetry = {},
                onBack = {},
            )
            ResponsiveScreenId.STUDENT_ANNOUNCEMENTS -> StudentAnnouncementsScreen(
                uiState = studentState,
                onSelectFilters = { _, _ -> },
                onRetry = {},
                onBack = {},
            )
            ResponsiveScreenId.STUDENT_NOTIFICATIONS -> StudentNotificationsScreen(
                uiState = studentState,
                onSelectFilters = { _, _, _ -> },
                onNotificationClick = {},
                onArchiveNotification = {},
                onOpenSettings = {},
                onRetry = {},
            )
            ResponsiveScreenId.STUDENT_NOTIFICATION_SETTINGS -> StudentNotificationSettingsScreen(
                uiState = studentState,
                onToggleAll = {},
                onToggleTeacher = { _, _ -> },
                onToggleType = {},
                onBack = {},
            )
            ResponsiveScreenId.STUDENT_MESSAGING_LIST -> StudentMessagingListScreen(
                uiState = studentState,
                onOpenThread = {},
                onRetry = {},
                onBack = {},
            )
            ResponsiveScreenId.STUDENT_MESSAGE_THREAD -> StudentMessageThreadScreen(
                threadId = threadId,
                uiState = studentState,
                onAttemptSend = { _, _ -> },
                onRefreshThread = {},
                onAttachmentSelected = {},
                onOpenAttachment = {},
                onResolveAttachmentUrl = { null },
                onClearAttachmentUrl = {},
                onDismissBlockedNotice = {},
                onToggleReaction = { _, _ -> },
                onReportThread = {},
                onBlockThread = {},
                onStartRealtime = {},
                onStopRealtime = {},
                onBack = {},
                onRetry = {},
            )
            ResponsiveScreenId.STUDENT_JOIN_TEACHER -> StudentJoinTeacherScreen(
                uiState = studentState,
                onCodeChange = {},
                onEvaluateCode = {},
                onJoinTeacher = {},
                onBack = {},
            )
            ResponsiveScreenId.STUDENT_ACCOUNT_SETTINGS -> StudentAccountSettingsScreen(
                sessionState = ResponsiveAuditFixtures.buildStudentSession(darkTheme),
                uiState = studentState,
                onTogglePreviewMode = {},
                onToggleDarkTheme = {},
                onToggleRtl = {},
                onSelectSimulation = {},
                onOpenJoinTeacher = {},
                onOpenMessaging = {},
                onOpenNotificationsSettings = {},
                onDeleteAccount = {},
                onSignOut = {},
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Suppress("DEPRECATION")
internal fun ComposeActivityRule.collectHorizontalOverflowIssues(
    expectedWidthDp: Int,
    contextLabel: String,
    toleranceDp: Float = 2f,
    minInteractiveDp: Float = 20f,
): List<String> {
    val issues = mutableListOf<String>()
    val density = activity.resources.displayMetrics.density
    val root = onRoot(useUnmergedTree = true).fetchSemanticsNode()
    val rootWidthPx = root.size.width.toFloat()
    val rootHeightPx = root.size.height.toFloat()
    if (rootWidthPx <= 0f || rootHeightPx <= 0f) {
        issues += "$contextLabel: root has zero size (${root.size.width}x${root.size.height})"
        return issues
    }
    val actualWidthDp = rootWidthPx / density
    if (abs(actualWidthDp - expectedWidthDp) > 2f) {
        issues += "$contextLabel: expected width ${expectedWidthDp}dp but got ${"%.1f".format(actualWidthDp)}dp"
    }

    val tolPx = toleranceDp * density
    val minInteractivePx = minInteractiveDp * density

    fun describe(node: SemanticsNode): String {
        val tag = node.config.getOrNull(SemanticsProperties.TestTag)
        val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ")?.take(32)
        val desc = node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")?.take(32)
        val role = node.config.getOrNull(SemanticsProperties.Role)
        return buildString {
            append("id=${node.id}")
            if (tag != null) append(" tag=$tag")
            if (role != null) append(" role=$role")
            if (!text.isNullOrBlank()) append(" text=\"$text\"")
            if (!desc.isNullOrBlank()) append(" desc=\"$desc\"")
        }
    }

    fun walk(node: SemanticsNode, insideHorizontalScroll: Boolean) {
        val isHorizontalScroller =
            node.config.contains(SemanticsProperties.HorizontalScrollAxisRange) ||
                node.config.contains(SemanticsProperties.EditableText)
        val invisible = node.config.getOrNull(SemanticsProperties.InvisibleToUser) != null
        val placed = node.layoutInfo.isPlaced && node.layoutInfo.isAttached
        val w = node.size.width.toFloat()
        val h = node.size.height.toFloat()

        if (!invisible && placed && !insideHorizontalScroll && w > 0f && h > 0f) {
            val left = node.positionInRoot.x
            val right = left + w
            if (left < -tolPx || right > rootWidthPx + tolPx) {
                issues += "$contextLabel: horizontal overflow [${describe(node)}] " +
                    "left=${"%.1f".format(left / density)}dp right=${"%.1f".format(right / density)}dp " +
                    "width=${"%.1f".format(w / density)}dp viewport=${"%.1f".format(actualWidthDp)}dp"
            }

            val role = node.config.getOrNull(SemanticsProperties.Role)
            val isActionRole = role == Role.Button || role == Role.Tab ||
                role == Role.Checkbox || role == Role.Switch || role == Role.RadioButton
            if (isActionRole && node.config.contains(SemanticsActions.OnClick)) {
                if (w < minInteractivePx || h < minInteractivePx) {
                    issues += "$contextLabel: crushed control [${describe(node)}] " +
                        "size=${"%.1f".format(w / density)}x${"%.1f".format(h / density)}dp"
                }
            }
        }

        val childInsideHScroll = insideHorizontalScroll || isHorizontalScroller
        node.children.forEach { child -> walk(child, childInsideHScroll) }
    }

    walk(root, insideHorizontalScroll = false)
    return issues
}

internal fun ComposeActivityRule.settleFrames(advanceMs: Long = 600L) {
    runOnUiThread {
        Snapshot.sendApplyNotifications()
        ShadowLooper.idleMainLooper()
    }
    repeat(3) {
        mainClock.advanceTimeByFrame()
        runOnUiThread { ShadowLooper.idleMainLooper() }
    }
    if (advanceMs > 0L) {
        mainClock.advanceTimeBy(advanceMs)
        mainClock.advanceTimeByFrame()
        runOnUiThread { ShadowLooper.idleMainLooper() }
    }
    waitForIdle()
}
