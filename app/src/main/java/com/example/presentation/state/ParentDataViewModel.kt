package com.example.presentation.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.config.MadarCodeConfig
import com.example.core.util.MadarChatTimeFormatter
import com.example.data.MadarChatRealtimeObserver
import com.example.data.MadarOfflineCache
import com.example.data.OfflineSyncStatus
import com.example.data.SupabaseClientProvider
import com.example.data.repository.SupabaseParentRepository
import com.example.domain.model.*
import com.example.domain.repository.ParentDataRepository
import com.example.domain.repository.UnconfiguredProductionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class ParentDashboardUiState(
    val parentAccount: ScreenUiState<ParentAccount> = ScreenUiState.Loading,
    val children: ScreenUiState<List<ChildStudent>> = ScreenUiState.Loading,
    val selectedChild: ChildStudent? = null,
    val allTeachers: List<TeacherLink> = emptyList(),
    val allTeachersState: ScreenUiState<List<TeacherLink>> = ScreenUiState.Loading,
    val selectedChildTeachers: ScreenUiState<List<TeacherLink>> = ScreenUiState.Loading,
    val recentActivities: ScreenUiState<List<ActivityEvent>> = ScreenUiState.Loading,
    val upcomingItems: ScreenUiState<List<UpcomingScheduleItem>> = ScreenUiState.Loading,
    val attendance: ScreenUiState<List<AttendanceRecord>> = ScreenUiState.Loading,
    val homework: ScreenUiState<List<HomeworkTask>> = ScreenUiState.Loading,
    val exams: ScreenUiState<List<ExamResult>> = ScreenUiState.Loading,
    val onlineRecitationResults: ScreenUiState<List<OnlineRecitationResult>> = ScreenUiState.Loading,
    val onlineAssessmentResults: ScreenUiState<List<ParentOnlineAssessmentResult>> = ScreenUiState.Loading,
    val progressSeries: ScreenUiState<List<SubjectProgressSeries>> = ScreenUiState.Loading,
    val evaluations: ScreenUiState<List<TeacherEvaluation>> = ScreenUiState.Loading,
    val reports: ScreenUiState<List<AcademicReport>> = ScreenUiState.Loading,
    val payments: ScreenUiState<List<PaymentRecord>> = ScreenUiState.Loading,
    val paymentReceipts: ScreenUiState<List<PaymentReceipt>> = ScreenUiState.Loading,
    val weeklySchedule: ScreenUiState<List<ScheduleSession>> = ScreenUiState.Loading,
    val announcements: ScreenUiState<List<AnnouncementItem>> = ScreenUiState.Loading,
    val notifications: ScreenUiState<List<NotificationItem>> = ScreenUiState.Loading,
    val messageThreads: ScreenUiState<List<MessageThread>> = ScreenUiState.Loading,
    val pendingLinks: ScreenUiState<List<PendingLinkRequest>> = ScreenUiState.Loading,
    val familyRelations: ScreenUiState<List<FamilyRelation>> = ScreenUiState.Loading,
    val weeklyInsights: ScreenUiState<List<FamilyWeeklyInsight>> = ScreenUiState.Loading,
    val offlineSyncStatus: OfflineSyncStatus? = null,
    // Filters
    val homeworkCategory: HomeworkStatus = HomeworkStatus.ALL,
    val homeworkStudentFilterId: String? = null,
    val homeworkTeacherFilterId: String? = null,
    val homeworkSearch: String = "",
    val attendanceTeacherFilterId: String? = null,
    val attendanceMonthFilter: String? = null,
    val reportCategoryFilter: ReportCategory? = null,
    val paymentStudentFilterId: String? = null,
    val scheduleWeeklyMode: Boolean = true,
    val scheduleDayIndex: Int = 0,
    val scheduleStudentFilterId: String? = null,
    val scheduleTeacherFilterId: String? = null,
    val announcementCategoryFilter: AnnouncementCategory? = null,
    val announcementStudentFilterId: String? = null,
    val notificationTypeFilter: NotificationType? = null,
    val notificationStudentFilterId: String? = null,
    val notificationTeacherFilterId: String? = null,
    val notificationOnlyUnread: Boolean = false,
    val notificationSettings: NotificationSettingsState = NotificationSettingsState(),
    val linkCodeInput: String = "",
    val inviteCodeLength: Int? = MadarCodeConfig.INVITE_CODE_LENGTH,
    val linkTargetChildId: String? = null,
    val linkStudentDisplayName: String = "",
    val linkRelationship: String = "guardian",
    val isRedeemingLinkCode: Boolean = false,
    val linkCodeResult: LinkCodePreviewResult? = null,
    val studentAccountInvitation: StudentAccountInvitation? = null,
    val studentAccountInvitationChildId: String? = null,
    val isCreatingStudentAccountInvitation: Boolean = false,
    val studentAccountInvitationError: String? = null,
    val messagingBlockedNotice: String? = null,
    val selectedMessageAttachment: MessageAttachment? = null,
    val isSendingMessage: Boolean = false,
    val attachmentUrlToOpen: String? = null,
) {
    val unreadNotificationsCount: Int
        get() = (notifications as? ScreenUiState.Success)?.data?.count { !it.isRead && !it.isArchived } ?: 0
}

private data class ParentDashboardLoadDetails(
    val childTeachers: ScreenUiState<List<TeacherLink>>,
    val activities: ScreenUiState<List<ActivityEvent>>,
    val upcoming: ScreenUiState<List<UpcomingScheduleItem>>,
    val attendance: ScreenUiState<List<AttendanceRecord>>,
    val homework: ScreenUiState<List<HomeworkTask>>,
    val exams: ScreenUiState<List<ExamResult>>,
    val onlineRecitationResults: ScreenUiState<List<OnlineRecitationResult>>,
    val onlineAssessmentResults: ScreenUiState<List<ParentOnlineAssessmentResult>>,
    val progress: ScreenUiState<List<SubjectProgressSeries>>,
    val evaluations: ScreenUiState<List<TeacherEvaluation>>,
    val reports: ScreenUiState<List<AcademicReport>>,
    val payments: ScreenUiState<List<PaymentRecord>>,
    val paymentReceipts: ScreenUiState<List<PaymentReceipt>>,
    val schedule: ScreenUiState<List<ScheduleSession>>,
    val announcements: ScreenUiState<List<AnnouncementItem>>,
    val notifications: ScreenUiState<List<NotificationItem>>,
    val threads: ScreenUiState<List<MessageThread>>,
    val pendingLinks: ScreenUiState<List<PendingLinkRequest>>,
    val relations: ScreenUiState<List<FamilyRelation>>,
)

class ParentDataViewModel(
    initialRepository: ParentDataRepository = UnconfiguredProductionRepository(),
) : ViewModel() {

    private var repository: ParentDataRepository = initialRepository
    private var currentSimulation: UiStateSimulation = UiStateSimulation.NONE
    private var lastLoadedPreviewMode: Boolean? = null
    private var lastLoadedChildId: String? = null
    private var loadJob: Job? = null
    private var loadGeneration: Long = 0L

    private val _uiState = MutableStateFlow(ParentDashboardUiState())
    val uiState: StateFlow<ParentDashboardUiState> = _uiState.asStateFlow()

    fun syncWithSession(
        isPreviewMode: Boolean,
        preferredChildId: String?,
        simulation: UiStateSimulation,
    ) {
        val repoChanged = lastLoadedPreviewMode != isPreviewMode
        val simChanged = currentSimulation != simulation
        val childChanged = lastLoadedChildId != preferredChildId

        if (!repoChanged && !simChanged && !childChanged) return

        repository = resolveRepository(isPreviewMode)
        currentSimulation = simulation
        lastLoadedPreviewMode = isPreviewMode

        loadAll(preferredChildId)
        refreshNotificationPreferences()
    }

    fun refresh(preferredChildId: String? = _uiState.value.selectedChild?.id) {
        loadAll(preferredChildId)
        refreshNotificationPreferences()
    }

    private fun refreshNotificationPreferences() {
        val sourceRepository = repository as? SupabaseParentRepository ?: return
        viewModelScope.launch {
            val settings = sourceRepository.getNotificationPreferences().getOrNull() ?: return@launch
            if (repository !== sourceRepository) return@launch
            _uiState.update { it.copy(notificationSettings = settings) }
        }
    }

    private fun loadAll(preferredChildId: String?) {
        val requestGeneration = ++loadGeneration
        val sourceRepository = repository
        val simulation = currentSimulation
        loadJob?.cancel()

        loadJob = viewModelScope.launch {
            // These requests are independent. Start them together so dashboard time is
            // bounded by the slowest request instead of the sum of all request times.
            val (account, childrenResult, allTeachersResult) = coroutineScope {
                val accountRequest = async { sourceRepository.getParentAccount() }
                val childrenRequest = async { sourceRepository.getChildren() }
                val teachersRequest = async { sourceRepository.getAllTeachers() }

                Triple(
                    accountRequest.await(),
                    childrenRequest.await(),
                    teachersRequest.await(),
                )
            }

            if (requestGeneration != loadGeneration) return@launch

            val childrenList = (childrenResult as? ScreenUiState.Success)?.data.orEmpty()
            val allTeachersList = (allTeachersResult as? ScreenUiState.Success)?.data.orEmpty()
            val chosenChild = childrenList.firstOrNull { it.id == preferredChildId }
                ?: childrenList.firstOrNull()
            val studentId = chosenChild?.id.orEmpty()

            val details = coroutineScope {
                val childTeachersRequest = async {
                    if (studentId.isNotEmpty()) sourceRepository.getTeachersForStudent(studentId)
                    else allTeachersResult
                }
                val activitiesRequest = async { sourceRepository.getRecentActivities(studentId) }
                val upcomingRequest = async { sourceRepository.getUpcomingScheduleItems(studentId) }
                val attendanceRequest = async { sourceRepository.getAttendanceRecords(studentId) }
                val homeworkRequest = async { sourceRepository.getHomeworkTasks(null) }
                val examsRequest = async { sourceRepository.getExamResults(studentId) }
                val onlineRecitationResultsRequest = async {
                    if (studentId.isNotEmpty()) sourceRepository.getParentOnlineRecitationResults(studentId)
                    else ScreenUiState.Success(emptyList())
                }
                val onlineAssessmentResultsRequest = async {
                    if (studentId.isNotEmpty()) sourceRepository.getParentOnlineAssessmentResults(studentId)
                    else ScreenUiState.Success(emptyList())
                }
                val progressRequest = async { sourceRepository.getSubjectProgressSeries(studentId) }
                val evaluationsRequest = async { sourceRepository.getTeacherEvaluations(studentId) }
                val reportsRequest = async { sourceRepository.getAcademicReports(studentId) }
                val paymentsRequest = async { sourceRepository.getPaymentRecords(null) }
                val paymentReceiptsRequest = async { sourceRepository.getPaymentReceipts(null) }
                val scheduleRequest = async { sourceRepository.getWeeklySchedule() }
                val announcementsRequest = async { sourceRepository.getAnnouncements(null) }
                val notificationsRequest = async { sourceRepository.getNotifications() }
                val threadsRequest = async { sourceRepository.getMessageThreads(null) }
                val pendingLinksRequest = async { sourceRepository.getPendingLinkRequests() }
                val relationsRequest = async { sourceRepository.getFamilyRelations() }

                ParentDashboardLoadDetails(
                    childTeachers = childTeachersRequest.await(),
                    activities = activitiesRequest.await(),
                    upcoming = upcomingRequest.await(),
                    attendance = attendanceRequest.await(),
                    homework = homeworkRequest.await(),
                    exams = examsRequest.await(),
                    onlineRecitationResults = onlineRecitationResultsRequest.await(),
                    onlineAssessmentResults = onlineAssessmentResultsRequest.await(),
                    progress = progressRequest.await(),
                    evaluations = evaluationsRequest.await(),
                    reports = reportsRequest.await(),
                    payments = paymentsRequest.await(),
                    paymentReceipts = paymentReceiptsRequest.await(),
                    schedule = scheduleRequest.await(),
                    announcements = announcementsRequest.await(),
                    notifications = notificationsRequest.await(),
                    threads = threadsRequest.await(),
                    pendingLinks = pendingLinksRequest.await(),
                    relations = relationsRequest.await(),
                )
            }

            if (requestGeneration != loadGeneration) return@launch
            val weeklyInsights = loadWeeklyInsights(
                sourceRepository = sourceRepository,
                children = childrenList,
                selectedChildId = studentId,
                selectedAttendance = details.attendance,
                selectedExams = details.exams,
                allHomework = details.homework,
            )
            if (requestGeneration != loadGeneration) return@launch
            val offlineSyncStatus = runCatching { MadarOfflineCache.getSyncStatus("PARENT") }.getOrNull()
            lastLoadedChildId = chosenChild?.id

            _uiState.update { prev ->
                if (requestGeneration != loadGeneration) return@update prev

                prev.copy(
                    parentAccount = applySim(account, simulation),
                    children = applySim(childrenResult, simulation),
                    selectedChild = chosenChild,
                    allTeachers = allTeachersList,
                    allTeachersState = applySim(allTeachersResult, simulation),
                    selectedChildTeachers = applySim(details.childTeachers, simulation),
                    recentActivities = applySim(details.activities, simulation),
                    upcomingItems = applySim(details.upcoming, simulation),
                    attendance = applySim(details.attendance, simulation),
                    homework = applySim(details.homework, simulation),
                    exams = applySim(details.exams, simulation),
                    onlineRecitationResults = applySim(details.onlineRecitationResults, simulation),
                    onlineAssessmentResults = applySim(details.onlineAssessmentResults, simulation),
                    progressSeries = applySim(details.progress, simulation),
                    evaluations = applySim(details.evaluations, simulation),
                    reports = applySim(details.reports, simulation),
                    payments = applySim(details.payments, simulation),
                    paymentReceipts = applySim(details.paymentReceipts, simulation),
                    weeklySchedule = applySim(details.schedule, simulation),
                    announcements = applySim(details.announcements, simulation),
                    notifications = applySim(details.notifications, simulation),
                    messageThreads = applySim(details.threads, simulation),
                    pendingLinks = applySim(details.pendingLinks, simulation),
                    familyRelations = applySim(details.relations, simulation),
                    weeklyInsights = applySim(weeklyInsights, simulation),
                    offlineSyncStatus = offlineSyncStatus,
                    notificationSettings = prev.notificationSettings.copy(
                        perChildEnabled = childrenList.associate {
                            it.id to (prev.notificationSettings.perChildEnabled[it.id] ?: true)
                        },
                        perTeacherEnabled = allTeachersList.associate {
                            it.id to (prev.notificationSettings.perTeacherEnabled[it.id] ?: true)
                        },
                    ),
                )
            }
        }
    }

    private suspend fun loadWeeklyInsights(
        sourceRepository: ParentDataRepository,
        children: List<ChildStudent>,
        selectedChildId: String,
        selectedAttendance: ScreenUiState<List<AttendanceRecord>>,
        selectedExams: ScreenUiState<List<ExamResult>>,
        allHomework: ScreenUiState<List<HomeworkTask>>,
    ): ScreenUiState<List<FamilyWeeklyInsight>> {
        if (children.isEmpty()) {
            return ScreenUiState.Empty("لا توجد بيانات أسبوعية", "اربط أبناءك بمدرسيهم لبدء إنشاء التقرير الأسري.")
        }

        val homework = (allHomework as? ScreenUiState.Success)?.data.orEmpty()
        val semaphore = Semaphore(permits = 3)
        data class ChildWeeklySources(
            val childId: String,
            val attendance: List<AttendanceRecord>,
            val exams: List<ExamResult>,
            val isPartial: Boolean,
        )

        val rows = coroutineScope {
            children.map { child ->
                async {
                    semaphore.withPermit {
                        val attendanceState = if (child.id == selectedChildId) {
                            selectedAttendance
                        } else {
                            sourceRepository.getAttendanceRecords(child.id)
                        }
                        val examState = if (child.id == selectedChildId) {
                            selectedExams
                        } else {
                            sourceRepository.getExamResults(child.id)
                        }
                        fun needsOfflineNotice(state: ScreenUiState<*>): Boolean = when (state) {
                            is ScreenUiState.Success -> state.isPartial
                            is ScreenUiState.Empty -> false
                            ScreenUiState.Loading -> true
                            is ScreenUiState.Error,
                            is ScreenUiState.NoInternet,
                            is ScreenUiState.NoPermission,
                            is ScreenUiState.DataUnavailable -> true
                        }
                        ChildWeeklySources(
                            childId = child.id,
                            attendance = (attendanceState as? ScreenUiState.Success)?.data.orEmpty(),
                            exams = (examState as? ScreenUiState.Success)?.data.orEmpty(),
                            isPartial = needsOfflineNotice(attendanceState) || needsOfflineNotice(examState),
                        )
                    }
                }
            }.awaitAll()
        }

        val attendanceByChild = rows.associate { it.childId to it.attendance }
        val examsByChild = rows.associate { it.childId to it.exams }
        val insights = FamilyWeeklyInsightsCalculator.calculateFamily(
            children = children,
            attendanceByStudent = attendanceByChild,
            homework = homework,
            examsByStudent = examsByChild,
        )
        val homeworkIsPartial = when (allHomework) {
            is ScreenUiState.Success -> allHomework.isPartial
            is ScreenUiState.Empty -> false
            ScreenUiState.Loading -> true
            is ScreenUiState.Error,
            is ScreenUiState.NoInternet,
            is ScreenUiState.NoPermission,
            is ScreenUiState.DataUnavailable -> true
        }
        val anyPartial = rows.any { it.isPartial } || homeworkIsPartial
        return ScreenUiState.Success(
            data = insights,
            isPartial = anyPartial,
            partialNotice = if (anyPartial) {
                "بعض مؤشرات التقرير مأخوذة من آخر بيانات محفوظة دون اتصال."
            } else {
                null
            },
        )
    }

    /**
     * Drop every parent-scoped value when signing out or switching to a student account.
     * Incrementing the generation also prevents a late network response from restoring old data.
     */
    fun clearSessionData() {
        loadGeneration += 1
        loadJob?.cancel()
        loadJob = null
        lastLoadedPreviewMode = null
        lastLoadedChildId = null
        currentSimulation = UiStateSimulation.NONE
        repository = UnconfiguredProductionRepository()
        _uiState.value = ParentDashboardUiState()
    }

    private fun <T> applySim(original: ScreenUiState<T>, sim: UiStateSimulation): ScreenUiState<T> {
        return when (sim) {
            UiStateSimulation.NONE -> original
            UiStateSimulation.LOADING -> ScreenUiState.Loading
            UiStateSimulation.EMPTY -> ScreenUiState.Empty(
                title = "لا توجد سجلات حاليًا",
                description = "عند إضافة بيانات أو ربط معلمين جدد ستظهر التفاصيل هنا بشكل منظم.",
                actionLabel = "تحديث البيانات",
            )
            UiStateSimulation.ERROR -> ScreenUiState.Error(
                title = "حدث خطأ غير متوقع",
                description = "تعذر إتمام الطلب في هذه اللحظة. يرجى المحاولة مرة أخرى.",
            )
            UiStateSimulation.NO_INTERNET -> ScreenUiState.NoInternet()
            UiStateSimulation.NO_PERMISSION -> ScreenUiState.NoPermission(
                permissionName = "الكاميرا / الإشعارات",
                description = "يلزم منح الصلاحية المطلوبة لإتمام هذه العملية بأمان.",
            )
            UiStateSimulation.DATA_UNAVAILABLE -> ScreenUiState.DataUnavailable(
                title = "البيانات غير متاحة حاليًا",
                description = "الخدمة غير متوفرة مؤقتًا أو لم يتم مزامنة هذا القسم بعد.",
            )
            UiStateSimulation.PARTIAL_DATA -> when (original) {
                is ScreenUiState.Success -> original.copy(
                    isPartial = true,
                    partialNotice = "يتم عرض البيانات المتاحة محليًا؛ بعض تفاصيل المدرسين بانتظار التحديث.",
                )
                else -> original
            }
        }
    }

    // Filters & Interactive UI Controls
    fun setHomeworkCategory(category: HomeworkStatus) {
        _uiState.update { it.copy(homeworkCategory = category) }
    }

    fun setHomeworkStudentFilter(studentId: String?) {
        _uiState.update { it.copy(homeworkStudentFilterId = studentId, homeworkTeacherFilterId = null) }
    }

    fun setHomeworkTeacherFilter(teacherId: String?) {
        _uiState.update { it.copy(homeworkTeacherFilterId = teacherId) }
    }

    fun setHomeworkSearch(query: String) {
        _uiState.update { it.copy(homeworkSearch = query) }
    }

    fun setAttendanceFilters(teacherId: String? = _uiState.value.attendanceTeacherFilterId, month: String? = _uiState.value.attendanceMonthFilter) {
        _uiState.update { it.copy(attendanceTeacherFilterId = teacherId, attendanceMonthFilter = month) }
    }

    fun setReportCategoryFilter(category: ReportCategory?) {
        _uiState.update { it.copy(reportCategoryFilter = category) }
    }

    fun setPaymentStudentFilter(studentId: String?) {
        _uiState.update { it.copy(paymentStudentFilterId = studentId) }
    }

    fun setScheduleMode(weekly: Boolean) {
        _uiState.update { it.copy(scheduleWeeklyMode = weekly) }
    }

    fun setScheduleDay(dayIndex: Int) {
        _uiState.update { it.copy(scheduleDayIndex = dayIndex) }
    }

    fun setScheduleFilters(studentId: String?, teacherId: String?) {
        _uiState.update { it.copy(scheduleStudentFilterId = studentId, scheduleTeacherFilterId = teacherId) }
    }

    fun setAnnouncementFilters(category: AnnouncementCategory?, studentId: String?) {
        _uiState.update { it.copy(announcementCategoryFilter = category, announcementStudentFilterId = studentId) }
    }

    fun setNotificationFilters(
        type: NotificationType? = _uiState.value.notificationTypeFilter,
        studentId: String? = _uiState.value.notificationStudentFilterId,
        teacherId: String? = _uiState.value.notificationTeacherFilterId,
        onlyUnread: Boolean = _uiState.value.notificationOnlyUnread,
    ) {
        _uiState.update {
            it.copy(
                notificationTypeFilter = type,
                notificationStudentFilterId = studentId,
                notificationTeacherFilterId = teacherId,
                notificationOnlyUnread = onlyUnread,
            )
        }
    }

    fun markNotificationRead(notificationId: String) {
        val repo = repository as? SupabaseParentRepository
        if (repo != null) {
            viewModelScope.launch { repo.markNotificationRead(notificationId) }
        }
        _uiState.update { state ->
            val current = state.notifications
            if (current is ScreenUiState.Success) {
                state.copy(
                    notifications = current.copy(
                        data = current.data.map {
                            if (it.id == notificationId) it.copy(isRead = true) else it
                        },
                    ),
                )
            } else state
        }
    }

    fun archiveNotification(notificationId: String) {
        _uiState.update { state ->
            val current = state.notifications
            if (current is ScreenUiState.Success) {
                state.copy(
                    notifications = current.copy(
                        data = current.data.map {
                            if (it.id == notificationId) it.copy(isArchived = true) else it
                        },
                    ),
                )
            } else state
        }
    }

    fun toggleAllNotificationsSetting(enabled: Boolean) {
        _uiState.update {
            val next = it.notificationSettings.copy(allChildrenEnabled = enabled)
            persistPrefs(next)
            it.copy(notificationSettings = next)
        }
    }

    fun toggleChildNotificationSetting(studentId: String, enabled: Boolean) {
        _uiState.update {
            val map = it.notificationSettings.perChildEnabled.toMutableMap()
            map[studentId] = enabled
            it.copy(notificationSettings = it.notificationSettings.copy(perChildEnabled = map))
        }
    }

    fun toggleTeacherNotificationSetting(teacherId: String, enabled: Boolean) {
        _uiState.update {
            val map = it.notificationSettings.perTeacherEnabled.toMutableMap()
            map[teacherId] = enabled
            it.copy(notificationSettings = it.notificationSettings.copy(perTeacherEnabled = map))
        }
    }

    fun toggleNotificationTypeSetting(type: NotificationType) {
        _uiState.update {
            val set = it.notificationSettings.enabledTypes.toMutableSet()
            if (type in set) set.remove(type) else set.add(type)
            val next = it.notificationSettings.copy(enabledTypes = set)
            persistPrefs(next)
            it.copy(notificationSettings = next)
        }
    }

    private fun persistPrefs(settings: NotificationSettingsState) {
        val repo = repository as? SupabaseParentRepository ?: return
        viewModelScope.launch { repo.saveNotificationPreferences(settings) }
    }

    fun updateLinkCodeInput(code: String) {
        val normalized = code
            .filter { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '-' }
            .uppercase()
            .take(20)
        _uiState.update { it.copy(linkCodeInput = normalized, linkCodeResult = null) }
    }

    fun setLinkTargetChild(childId: String?) {
        _uiState.update {
            it.copy(
                linkTargetChildId = childId,
                linkCodeResult = null,
            )
        }
    }

    fun setLinkRelationship(relationship: String) {
        if (relationship !in setOf("father", "mother", "guardian", "other")) return
        _uiState.update { it.copy(linkRelationship = relationship, linkCodeResult = null) }
    }

    fun prepareNewChildLink() {
        _uiState.update {
            it.copy(
                linkCodeInput = "",
                linkTargetChildId = null,
                linkStudentDisplayName = "",
                linkRelationship = "guardian",
                linkCodeResult = null,
            )
        }
    }

    fun prepareTeacherLink(familyStudentId: String) {
        val availableChildIds = (_uiState.value.children as? ScreenUiState.Success)
            ?.data
            ?.map { it.id }
            .orEmpty()
        val safeTarget = familyStudentId.takeIf { it in availableChildIds }
        _uiState.update {
            it.copy(
                linkCodeInput = "",
                linkTargetChildId = safeTarget,
                linkStudentDisplayName = "",
                linkRelationship = "guardian",
                linkCodeResult = null,
            )
        }
    }

    fun createStudentAccountInvitation(familyStudentId: String, regenerate: Boolean = false) {
        val current = _uiState.value
        if (current.isCreatingStudentAccountInvitation) return
        val child = (current.children as? ScreenUiState.Success)?.data?.firstOrNull { it.id == familyStudentId }
        if (child == null) {
            _uiState.update { it.copy(studentAccountInvitationError = "تعذر العثور على الابن ضمن قائمة الأبناء المحمّلة. حدّث البيانات وحاول مرة أخرى.") }
            return
        }
        if (!child.canManageLinks) {
            _uiState.update { it.copy(studentAccountInvitationError = "إصدار حساب الطالب متاح لولي الأمر الذي يملك صلاحية إدارة روابط هذا الابن فقط.") }
            return
        }
        if (child.hasStudentAccount) {
            _uiState.update { it.copy(studentAccountInvitationError = "هذا الابن لديه حساب طالب مفعّل بالفعل.") }
            return
        }
        if (!regenerate && current.studentAccountInvitationChildId == familyStudentId && current.studentAccountInvitation != null) return

        _uiState.update {
            it.copy(
                // A successful regeneration revokes the previous code server-side.
                // Clear it before the request so a lost response can never leave a
                // revoked code visible as if it were still valid.
                studentAccountInvitation = null,
                isCreatingStudentAccountInvitation = true,
                studentAccountInvitationError = null,
                studentAccountInvitationChildId = familyStudentId,
            )
        }
        viewModelScope.launch {
            val result = runCatching { repository.createStudentAccountInvitation(familyStudentId).getOrThrow() }
            _uiState.update { state ->
                if (result.isSuccess) {
                    state.copy(
                        studentAccountInvitation = result.getOrThrow(),
                        studentAccountInvitationChildId = familyStudentId,
                        isCreatingStudentAccountInvitation = false,
                        studentAccountInvitationError = null,
                    )
                } else {
                    val rawMessage = result.exceptionOrNull()?.message.orEmpty()
                    val message = when {
                        rawMessage.contains("already", ignoreCase = true) || rawMessage.contains("bound account", ignoreCase = true) ->
                            "هذا الابن لديه حساب طالب مفعّل بالفعل. حدّث ملف الابن للتأكد من الحالة."
                        rawMessage.contains("permission", ignoreCase = true) || rawMessage.contains("authorized", ignoreCase = true) ->
                            "ليس لديك صلاحية إصدار دعوة حساب لهذا الابن."
                        else -> "تعذر إصدار كود حساب الطالب. تحقق من الاتصال وحاول مرة أخرى."
                    }
                    state.copy(
                        isCreatingStudentAccountInvitation = false,
                        studentAccountInvitationError = message,
                    )
                }
            }
        }
    }

    fun evaluateLinkCode(codeOverride: String? = null) {
        val current = _uiState.value
        if (current.isRedeemingLinkCode) return

        // Preserve separators for the preview-only repository; the production
        // repository strips separators before invoking the server-side RPC.
        val code = (codeOverride ?: current.linkCodeInput)
            .filter { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '-' }
            .uppercase()
        val codeLength = code.count { it in 'A'..'Z' || it in '0'..'9' }
        if (codeLength < 8) {
            _uiState.update {
                it.copy(
                    linkCodeResult = LinkCodePreviewResult(
                        validationState = LinkCodeValidationState.INVALID,
                        message = "أدخل كود الدعوة المكوّن من 8 أحرف على الأقل.",
                    ),
                )
            }
            return
        }

        val targetChildId = current.linkTargetChildId
        // The client only offers ids from the loaded child list (or the id returned by
        // a just-completed redemption). The RPC remains the security boundary and checks
        // can_parent_manage_family_student before it attaches any teacher record.
        val childrenLoaded = current.children is ScreenUiState.Success ||
            current.children is ScreenUiState.Empty
        if (!childrenLoaded) {
            _uiState.update {
                it.copy(
                    linkCodeResult = LinkCodePreviewResult(
                        validationState = LinkCodeValidationState.INVALID,
                        message = "يجب تحميل قائمة الأبناء أولًا حتى لا يتم إنشاء ملف مكرر بالخطأ.",
                    ),
                )
            }
            return
        }

        val childDisplayName = current.linkStudentDisplayName.ifBlank { null }
        val relationship = current.linkRelationship
        _uiState.update { it.copy(linkCodeInput = code, isRedeemingLinkCode = true, linkCodeResult = null) }

        viewModelScope.launch {
            val result = try {
                val repo = repository
                if (repo is SupabaseParentRepository) {
                    repo.redeemLinkCode(
                        code = code,
                        targetFamilyStudentId = targetChildId,
                        studentDisplayName = childDisplayName,
                        relationship = relationship,
                    )
                } else {
                    repo.evaluateLinkCode(code)
                }
            } catch (_: Exception) {
                LinkCodePreviewResult(
                    validationState = LinkCodeValidationState.INVALID,
                    message = "تعذر الاتصال بالخادم للتحقق من كود الدعوة. تحقق من الإنترنت وحاول مرة أخرى.",
                )
            }

            val linkedFamilyStudentId = result.familyStudentId ?: targetChildId
            _uiState.update {
                it.copy(
                    linkCodeInput = if (result.validationState == LinkCodeValidationState.LINK_SUCCESS) "" else code,
                    linkTargetChildId = if (result.validationState == LinkCodeValidationState.LINK_SUCCESS) linkedFamilyStudentId else targetChildId,
                    isRedeemingLinkCode = false,
                    linkCodeResult = result,
                )
            }
            if (result.validationState == LinkCodeValidationState.LINK_SUCCESS) {
                // Select the exact family identity returned by the transaction. This makes
                // the next invitation naturally attach another teacher to the same child.
                refresh(linkedFamilyStudentId ?: _uiState.value.selectedChild?.id)
            }
        }
    }

    private fun mergeMessageThread(
        current: ScreenUiState<List<MessageThread>>,
        refreshed: MessageThread,
    ): ScreenUiState<List<MessageThread>> {
        val items = (current as? ScreenUiState.Success)?.data.orEmpty()
        val updated = if (items.any { it.id == refreshed.id }) {
            items.map { if (it.id == refreshed.id) refreshed else it }
        } else {
            listOf(refreshed) + items
        }
        return ScreenUiState.Success(updated)
    }

    /** Refreshes one open conversation without reloading the entire parent dashboard. */
    private var activeMessageRealtimeThreadId: String? = null
    private var messageRealtimeJob: Job? = null
    private var messageThreadRefreshJob: Job? = null

    private fun updateMessageThread(threadId: String, transform: (MessageThread) -> MessageThread) {
        _uiState.update { current ->
            val thread = (current.messageThreads as? ScreenUiState.Success)?.data
                ?.firstOrNull { it.id == threadId } ?: return@update current
            current.copy(messageThreads = mergeMessageThread(current.messageThreads, transform(thread)))
        }
    }

    fun startMessageRealtime(threadId: String) {
        val repo = repository as? SupabaseParentRepository ?: return
        if (threadId.isBlank() || !SupabaseClientProvider.isConfigured) return
        if (activeMessageRealtimeThreadId == threadId && messageRealtimeJob?.isActive == true) return
        messageRealtimeJob?.cancel()
        activeMessageRealtimeThreadId = threadId
        viewModelScope.launch { repo.markMessageThreadRead(threadId) }
        messageRealtimeJob = MadarChatRealtimeObserver.observe(
            client = SupabaseClientProvider.client,
            threadId = threadId,
            scope = viewModelScope,
            onChanged = { refreshMessageThread(threadId) },
        )
    }

    fun stopMessageRealtime(threadId: String) {
        if (activeMessageRealtimeThreadId != threadId) return
        messageRealtimeJob?.cancel()
        messageRealtimeJob = null
        activeMessageRealtimeThreadId = null
    }

    private val resolvedServerIdsByClientId = ConcurrentHashMap<String, String>()

    fun refreshMessageThread(threadId: String) {
        val repo = repository as? SupabaseParentRepository ?: return
        messageThreadRefreshJob?.cancel()
        messageThreadRefreshJob = viewModelScope.launch {
            // Coalesce paired message/reaction Realtime events into one lightweight refresh.
            delay(100)
            runCatching { repo.getMessageThread(threadId) }.onSuccess { refreshed ->
                if (refreshed == null) return@onSuccess
                val now = System.currentTimeMillis()
                updateMessageThread(threadId) { current ->
                    val localPending = current.messages.filter { local ->
                        val cId = local.clientId
                        val knownServerId = cId?.let { resolvedServerIdsByClientId[it] }
                        val isLocallyUnconfirmed = local.id.startsWith("local-") ||
                            (cId != null && (now - local.createdAtMillis) < 15_000L)
                        isLocallyUnconfirmed && refreshed.messages.none { remote ->
                            (cId != null && remote.clientId == cId) ||
                                (knownServerId != null && remote.id == knownServerId) ||
                                (!local.id.startsWith("local-") && remote.id == local.id)
                        }
                    }
                    refreshed.copy(messages = refreshed.messages + localPending)
                }
            }
        }
    }

    fun toggleMessageReaction(threadId: String, messageId: String, reaction: String) {
        val repo = repository as? SupabaseParentRepository ?: return
        if (messageId.startsWith("local-")) return
        var previousReactions: List<MessageReaction>? = null
        updateMessageThread(threadId) { thread ->
            thread.copy(
                messages = thread.messages.map { msg ->
                    if (msg.id == messageId) {
                        previousReactions = msg.reactions
                        msg.copy(reactions = applyOptimisticReaction(msg.reactions, reaction))
                    } else msg
                },
            )
        }
        viewModelScope.launch {
            repo.toggleMessageReaction(messageId, reaction)
                .onFailure {
                    val rollback = previousReactions
                    if (rollback != null) {
                        updateMessageThread(threadId) { thread ->
                            thread.copy(
                                messages = thread.messages.map { msg ->
                                    if (msg.id == messageId) msg.copy(reactions = rollback) else msg
                                },
                            )
                        }
                    }
                    _uiState.update { it.copy(messagingBlockedNotice = "تعذر حفظ التفاعل. تحقق من اتصالك وحاول مرة أخرى.") }
                }
            // The Realtime event refreshes the active thread; no second read is needed here.
        }
    }

    private fun applyOptimisticReaction(
        existing: List<MessageReaction>,
        targetEmoji: String,
    ): List<MessageReaction> {
        val currentMine = existing.firstOrNull { it.reactedByMe }?.emoji
        val adjusted = existing.mapNotNull { item ->
            when {
                item.emoji == targetEmoji && currentMine == targetEmoji -> {
                    val nextCount = item.count - 1
                    if (nextCount > 0) item.copy(count = nextCount, reactedByMe = false) else null
                }
                item.emoji == currentMine -> {
                    val nextCount = item.count - 1
                    if (nextCount > 0) item.copy(count = nextCount, reactedByMe = false) else null
                }
                item.emoji == targetEmoji -> {
                    item.copy(count = item.count + 1, reactedByMe = true)
                }
                else -> item
            }
        }.toMutableList()
        if (currentMine != targetEmoji && adjusted.none { it.emoji == targetEmoji }) {
            adjusted += MessageReaction(emoji = targetEmoji, count = 1, reactedByMe = true)
        }
        return adjusted
    }

    fun sendMessage(threadId: String, draft: String, attachment: MessageAttachment? = null) {
        if ((draft.isBlank() && attachment == null) || _uiState.value.isSendingMessage) return
        val repo = repository as? SupabaseParentRepository
        if (repo == null) {
            attemptSendMessage(draft)
            return
        }
        val cleanText = draft.trim()
        val previewText = cleanText.ifBlank { if (attachment?.isAudio == true) "رسالة صوتية" else "مرفق" }
        val clientId = UUID.randomUUID().toString()
        val localId = "local-$clientId"
        val nowMillis = System.currentTimeMillis()
        val timeLabel = MadarChatTimeFormatter.formatMessageTime(nowMillis)
        updateMessageThread(threadId) { thread ->
            thread.copy(
                lastMessagePreview = previewText,
                lastTimestampLabel = timeLabel,
                messages = thread.messages + ChatMessage(
                    id = localId,
                    senderIsParent = true,
                    text = cleanText,
                    timestampLabel = timeLabel,
                    attachmentName = attachment?.fileName,
                    deliveryStatusLabel = "جارٍ الإرسال",
                    senderRole = "PARENT",
                    attachmentMimeType = attachment?.mimeType,
                    clientId = clientId,
                    createdAtMillis = nowMillis,
                ),
            )
        }
        _uiState.update { it.copy(isSendingMessage = true, messagingBlockedNotice = null) }
        viewModelScope.launch {
            try {
                val result = repo.sendMessage(threadId, cleanText, attachment, clientRequestId = clientId)
                val serverId = result.getOrNull()
                when {
                    result.isSuccess && serverId.orEmpty().startsWith("queued:") -> {
                        val queuedId = "local-" + serverId!!.removePrefix("queued:")
                        updateMessageThread(threadId) { thread ->
                            thread.copy(
                                messages = thread.messages.map { message ->
                                    if (message.id == localId) {
                                        message.copy(
                                            id = queuedId,
                                            deliveryStatusLabel = "محفوظ على الجهاز • بانتظار الإرسال",
                                        )
                                    } else message
                                },
                            )
                        }
                        _uiState.update {
                            it.copy(
                                selectedMessageAttachment = null,
                                messagingBlockedNotice = "تم حفظ الرسالة ومرفقها مشفّرين على هذا الجهاز. ستظهر في المحادثة وتُرسل تلقائيًا عند عودة الإنترنت.",
                            )
                        }
                        refreshMessageThread(threadId)
                    }
                    result.isSuccess && !serverId.isNullOrBlank() -> {
                        resolvedServerIdsByClientId[clientId] = serverId
                        updateMessageThread(threadId) { thread ->
                            thread.copy(
                                lastMessagePreview = previewText,
                                messages = thread.messages.map { message ->
                                    if (message.id == localId || message.clientId == clientId) {
                                        message.copy(id = serverId, deliveryStatusLabel = "مرسلة")
                                    } else message
                                },
                            )
                        }
                        _uiState.update { it.copy(selectedMessageAttachment = null) }
                    }
                    else -> {
                        updateMessageThread(threadId) { thread ->
                            thread.copy(messages = thread.messages.filterNot { it.id == localId })
                        }
                        _uiState.update {
                            it.copy(messagingBlockedNotice = "تعذر إرسال الرسالة أو المرفق. تحقق من الاتصال وحاول مرة أخرى.")
                        }
                    }
                }
            } finally {
                _uiState.update { it.copy(isSendingMessage = false) }
            }
        }
    }

    fun selectMessageAttachment(attachment: MessageAttachment?) {
        if (attachment == null || attachment.isAllowed()) {
            _uiState.update { it.copy(selectedMessageAttachment = attachment, messagingBlockedNotice = null) }
        } else {
            _uiState.update { it.copy(messagingBlockedNotice = "نوع الملف أو حجمه غير مسموح. الحد الأقصى 25 ميجابايت.") }
        }
    }

    fun openMessageAttachment(storagePath: String) {
        val repo = repository as? SupabaseParentRepository ?: return
        viewModelScope.launch {
            repo.createSignedAttachmentUrl(storagePath).onSuccess { url ->
                _uiState.update { it.copy(attachmentUrlToOpen = url) }
            }.onFailure {
                _uiState.update { it.copy(messagingBlockedNotice = "تعذر فتح المرفق. قد يكون الرابط منتهيًا أو لا تملك صلاحية الوصول.") }
            }
        }
    }

    suspend fun resolveMessageAttachmentUrl(storagePath: String): String? {
        val repo = repository as? SupabaseParentRepository ?: return null
        return repo.createSignedAttachmentUrl(storagePath).getOrNull()
    }

    fun clearAttachmentUrl() {
        _uiState.update { it.copy(attachmentUrlToOpen = null) }
    }

    fun openOrCreateTeacherThread(
        studentId: String,
        teacherId: String,
        allowStudentParticipation: Boolean,
        onOpened: (String) -> Unit,
    ) {
        val repo = repository as? SupabaseParentRepository
        if (repo == null) {
            _uiState.update {
                it.copy(messagingBlockedNotice = "فتح المحادثة يحتاج اتصالًا بحساب ولي الأمر الحقيقي. لم يتم إنشاء محادثة تجريبية أو إرسال رسالة وهمية.")
            }
            return
        }
        viewModelScope.launch {
            val res = repo.createOrOpenThread(studentId, teacherId, allowStudentParticipation)
            val tid = res.getOrNull()
            if (!tid.isNullOrBlank()) {
                val refreshed = repo.getMessageThreads(null)
                _uiState.update { it.copy(messageThreads = refreshed) }
                onOpened(tid)
            } else {
                _uiState.update {
                    it.copy(messagingBlockedNotice = "تعذر فتح قناة المحادثة مع هذا المعلم.")
                }
            }
        }
    }

    fun reportMessageThread(threadId: String) {
        val repo = repository as? SupabaseParentRepository
        if (repo == null) {
            _uiState.update { it.copy(messagingBlockedNotice = "الإبلاغ يحتاج حسابًا حقيقيًا متصلًا بالخادم.") }
            return
        }
        viewModelScope.launch {
            repo.reportMessageThread(threadId)
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(messagingBlockedNotice = "تم إرسال بلاغ السلامة إلى فريق المراجعة. لن يظهر البلاغ للطرف الآخر.")
                    }
                }
                .onFailure {
                    _uiState.update { state ->
                        state.copy(messagingBlockedNotice = "تعذر إرسال البلاغ الآن. تحقق من الاتصال وحاول مرة أخرى.")
                    }
                }
        }
    }

    fun blockMessageThread(threadId: String) {
        val repo = repository as? SupabaseParentRepository
        if (repo == null) {
            _uiState.update { it.copy(messagingBlockedNotice = "الحظر يحتاج حسابًا حقيقيًا متصلًا بالخادم.") }
            return
        }
        viewModelScope.launch {
            repo.blockMessageThread(threadId)
                .onSuccess {
                    refreshMessageThread(threadId)
                    _uiState.update { state ->
                        state.copy(messagingBlockedNotice = "تم حظر المحادثة وإغلاق الإرسال والمرفقات من الخادم.")
                    }
                }
                .onFailure {
                    _uiState.update { state ->
                        state.copy(messagingBlockedNotice = "تعذر حظر المحادثة الآن. تحقق من الاتصال وحاول مرة أخرى.")
                    }
                }
        }
    }

    fun attemptSendMessage(draft: String) {
        if (draft.isBlank()) return
        _uiState.update {
            it.copy(
                messagingBlockedNotice = "خدمة إرسال الرسائل المباشرة غير مفعلة بعد في هذه النسخة (واجهة أمامية فقط). لا يتم إرسال رسائل وهمية أو حفظ محادثة محلية كإرسال حقيقي.",
            )
        }
    }

    fun dismissMessagingNotice() {
        _uiState.update { it.copy(messagingBlockedNotice = null) }
    }
}
