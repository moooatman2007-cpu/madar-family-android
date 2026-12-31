package com.example.presentation.state

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.config.MadarCodeConfig
import com.example.core.util.MadarChatTimeFormatter
import com.example.data.MadarChatRealtimeObserver
import com.example.data.MadarOfflineCache
import com.example.data.MadarNetworkMonitor
import com.example.core.util.OnlineExamV2AutosaveStore
import com.example.core.util.OnlineAttemptPersistence
import com.example.core.util.PersistedExamSessionV2
import com.example.data.OfflineSyncStatus
import com.example.data.SupabaseClientProvider
import com.example.data.repository.SupabaseStudentRepository
import com.example.domain.model.*
import com.example.domain.repository.StudentDataRepository
import com.example.domain.repository.UnconfiguredStudentProductionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class StudentNotificationSettingsState(
    val allEnabled: Boolean = true,
    val perTeacherEnabled: Map<String, Boolean> = emptyMap(),
    val enabledTypes: Set<NotificationType> = NotificationType.entries.toSet(),
)

data class StudentDashboardUiState(
    val boundStudentId: String = "",
    val profile: ScreenUiState<StudentProfileSummary> = ScreenUiState.Loading,
    val teachers: ScreenUiState<List<TeacherLink>> = ScreenUiState.Loading,
    val recentActivities: ScreenUiState<List<ActivityEvent>> = ScreenUiState.Loading,
    val upcomingItems: ScreenUiState<List<UpcomingScheduleItem>> = ScreenUiState.Loading,
    val attendance: ScreenUiState<List<AttendanceRecord>> = ScreenUiState.Loading,
    val homework: ScreenUiState<List<HomeworkTask>> = ScreenUiState.Loading,
    val homeworkSubmissions: ScreenUiState<List<StudentHomeworkSubmission>> = ScreenUiState.Loading,
    val exams: ScreenUiState<List<ExamResult>> = ScreenUiState.Loading,
    val onlineAssessments: ScreenUiState<List<OnlineAssessment>> = ScreenUiState.Loading,
    val onlineAssessmentsV2: ScreenUiState<List<OnlineAssessmentV2>> = ScreenUiState.Loading,
    val onlineRecitations: ScreenUiState<List<OnlineRecitation>> = ScreenUiState.Loading,
    val onlineRecitationResults: ScreenUiState<List<OnlineRecitationResult>> = ScreenUiState.Loading,
    val progressSeries: ScreenUiState<List<SubjectProgressSeries>> = ScreenUiState.Loading,
    val evaluations: ScreenUiState<List<TeacherEvaluation>> = ScreenUiState.Loading,
    val reports: ScreenUiState<List<AcademicReport>> = ScreenUiState.Loading,
    val paymentReceipts: ScreenUiState<List<PaymentReceipt>> = ScreenUiState.Loading,
    val weeklySchedule: ScreenUiState<List<ScheduleSession>> = ScreenUiState.Loading,
    val learningMaterials: ScreenUiState<List<StudentLearningMaterial>> = ScreenUiState.Loading,
    val announcements: ScreenUiState<List<AnnouncementItem>> = ScreenUiState.Loading,
    val notifications: ScreenUiState<List<NotificationItem>> = ScreenUiState.Loading,
    val messageThreads: ScreenUiState<List<MessageThread>> = ScreenUiState.Loading,
    val personalItems: ScreenUiState<List<StudentPersonalItem>> = ScreenUiState.Loading,
    val isSavingPersonalItem: Boolean = false,
    val personalItemNotice: String? = null,
    val offlineSyncStatus: OfflineSyncStatus? = null,
    // Filters (strictly scoped to student's own teachers/categories — never sibling filters)
    val homeworkCategory: HomeworkStatus = HomeworkStatus.ALL,
    val homeworkTeacherFilterId: String? = null,
    val homeworkSearch: String = "",
    val attendanceTeacherFilterId: String? = null,
    val attendanceMonthFilter: String? = null,
    val scheduleWeeklyMode: Boolean = true,
    val scheduleDayIndex: Int = 0,
    val scheduleTeacherFilterId: String? = null,
    val announcementCategoryFilter: AnnouncementCategory? = null,
    val announcementTeacherFilterId: String? = null,
    val notificationTypeFilter: NotificationType? = null,
    val notificationTeacherFilterId: String? = null,
    val notificationOnlyUnread: Boolean = false,
    val notificationSettings: StudentNotificationSettingsState = StudentNotificationSettingsState(),
    val joinCodeInput: String = "",
    val joinCodeLength: Int? = MadarCodeConfig.INVITE_CODE_LENGTH,
    val joinCodeResult: LinkCodePreviewResult? = null,
    val isEvaluatingJoinCode: Boolean = false,
    val isJoiningTeacher: Boolean = false,
    val messagingBlockedNotice: String? = null,
    val selectedMessageAttachment: MessageAttachment? = null,
    val isSendingMessage: Boolean = false,
    val attachmentUrlToOpen: String? = null,
    val submissionBlockedNotice: String? = null,
    val isSubmittingHomework: Boolean = false,
    val isSubmittingOnlineAssessment: Boolean = false,
    val isStartingOnlineAssessment: Boolean = false,
    val isSyncingExamDraftV2: Boolean = false,
    val onlineAssessmentNotice: String? = null,
    val examV2SyncNotice: String? = null,
    val isStartingOnlineRecitation: Boolean = false,
    val isUploadingOnlineRecitation: Boolean = false,
    val recitationUploadProgress: Float = 0f,
    val recitationNotice: String? = null,
    val recitationSuccessMessage: String? = null,
    val onlineRecitationError: String? = null,
    val activeRecitationAttempt: OnlineRecitationStartResult? = null,
) {
    val unreadNotificationsCount: Int
        get() = (notifications as? ScreenUiState.Success)?.data?.count { !it.isRead && !it.isArchived } ?: 0

    val availableOnlineExamsCount: Int
        get() {
            val v2 = (onlineAssessmentsV2 as? ScreenUiState.Success)?.data
            if (!v2.isNullOrEmpty()) {
                return v2.count { !it.isDraft && it.canStartNewAttempt() }
            }
            return (onlineAssessments as? ScreenUiState.Success)?.data?.count { item ->
                val lastSt = item.lastAttemptStatus?.uppercase().orEmpty()
                val targetSt = item.targetStatus.uppercase()
                val isClosed = targetSt == "CLOSED" || targetSt == "LOCKED" || targetSt == "EXPIRED"
                val isDone = lastSt == "APPROVED" || lastSt == "SUBMITTED" || lastSt == "GRADED" || lastSt == "PENDING_REVIEW"
                val hasAttemptsLeft = item.attemptsCount < item.maxAttempts || lastSt == "IN_PROGRESS" || item.retakesAllowed
                !isClosed && !isDone && hasAttemptsLeft
            } ?: 0
        }

    val pendingOnlineRecitationsCount: Int
        get() = (onlineRecitations as? ScreenUiState.Success)?.data?.count { item ->
            item.effectiveStatus == OnlineRecitationStatus.NOT_RECORDED ||
                item.effectiveStatus == OnlineRecitationStatus.IN_PROGRESS ||
                item.effectiveStatus == OnlineRecitationStatus.RECORDED
        } ?: 0
}

private data class StudentDashboardLoadDetails(
    val profile: ScreenUiState<StudentProfileSummary>,
    val teachers: ScreenUiState<List<TeacherLink>>,
    val activities: ScreenUiState<List<ActivityEvent>>,
    val upcoming: ScreenUiState<List<UpcomingScheduleItem>>,
    val attendance: ScreenUiState<List<AttendanceRecord>>,
    val homework: ScreenUiState<List<HomeworkTask>>,
    val homeworkSubmissions: ScreenUiState<List<StudentHomeworkSubmission>>,
    val exams: ScreenUiState<List<ExamResult>>,
    val onlineAssessments: ScreenUiState<List<OnlineAssessment>>,
    val onlineAssessmentsV2: ScreenUiState<List<OnlineAssessmentV2>>,
    val onlineRecitations: ScreenUiState<List<OnlineRecitation>>,
    val onlineRecitationResults: ScreenUiState<List<OnlineRecitationResult>>,
    val progress: ScreenUiState<List<SubjectProgressSeries>>,
    val evaluations: ScreenUiState<List<TeacherEvaluation>>,
    val reports: ScreenUiState<List<AcademicReport>>,
    val paymentReceipts: ScreenUiState<List<PaymentReceipt>>,
    val schedule: ScreenUiState<List<ScheduleSession>>,
    val learningMaterials: ScreenUiState<List<StudentLearningMaterial>>,
    val announcements: ScreenUiState<List<AnnouncementItem>>,
    val notifications: ScreenUiState<List<NotificationItem>>,
    val threads: ScreenUiState<List<MessageThread>>,
    val personalItems: ScreenUiState<List<StudentPersonalItem>>,
)

class StudentDataViewModel(
    initialRepository: StudentDataRepository = UnconfiguredStudentProductionRepository(),
) : ViewModel() {

    private var repository: StudentDataRepository = initialRepository
    private var currentSimulation: UiStateSimulation = UiStateSimulation.NONE
    private var lastLoadedPreviewMode: Boolean? = null
    private var lastLoadedStudentId: String? = null
    private var loadJob: Job? = null
    private var loadGeneration: Long = 0L
    // Every immutable exam snapshot is encrypted and synchronously committed on IO.
    // The mutex serializes writes so an older tap can never overwrite a newer answer.
    private val examSessionPersistenceMutex = Mutex()
    private val inFlightExamSubmitAttempts = ConcurrentHashMap.newKeySet<String>()

    private val _uiState = MutableStateFlow(StudentDashboardUiState())
    val uiState: StateFlow<StudentDashboardUiState> = _uiState.asStateFlow()

    fun syncWithSession(
        isPreviewMode: Boolean,
        boundStudentId: String,
        simulation: UiStateSimulation,
    ) {
        val repoChanged = lastLoadedPreviewMode != isPreviewMode
        val simChanged = currentSimulation != simulation
        val studentChanged = lastLoadedStudentId != boundStudentId

        if (!repoChanged && !simChanged && !studentChanged) return

        repository = resolveStudentRepository(isPreviewMode, boundStudentId)
        currentSimulation = simulation
        lastLoadedPreviewMode = isPreviewMode
        lastLoadedStudentId = boundStudentId

        loadAll(boundStudentId)
        refreshNotificationPreferences()
    }

    fun refresh() {
        val sid = lastLoadedStudentId ?: repository.boundStudentId
        loadAll(sid)
        refreshNotificationPreferences()
    }

    private fun refreshNotificationPreferences() {
        val sourceRepository = repository as? SupabaseStudentRepository ?: return
        val requestedStudentId = lastLoadedStudentId ?: sourceRepository.boundStudentId
        viewModelScope.launch {
            val preferences = sourceRepository.getStudentNotificationPreferences().getOrNull()
                ?: return@launch
            if (
                repository !== sourceRepository ||
                lastLoadedStudentId != requestedStudentId ||
                sourceRepository.boundStudentId != requestedStudentId
            ) return@launch
            _uiState.update { state ->
                state.copy(
                    notificationSettings = StudentNotificationSettingsState(
                        allEnabled = preferences.allChildrenEnabled,
                        perTeacherEnabled = state.notificationSettings.perTeacherEnabled,
                        enabledTypes = preferences.enabledTypes,
                    ),
                )
            }
        }
    }

    private fun persistStudentNotificationPreferences(settings: StudentNotificationSettingsState) {
        val sourceRepository = repository as? SupabaseStudentRepository ?: return
        viewModelScope.launch {
            sourceRepository.saveStudentNotificationPreferences(
                allEnabled = settings.allEnabled,
                enabledTypes = settings.enabledTypes,
            )
        }
    }

    fun clearSessionData() {
        // Invalidate and cancel in-flight work before removing the current identity.
        loadGeneration += 1
        loadJob?.cancel()
        loadJob = null
        lastLoadedPreviewMode = null
        lastLoadedStudentId = null
        currentSimulation = UiStateSimulation.NONE
        repository = UnconfiguredStudentProductionRepository()
        _uiState.value = StudentDashboardUiState()
    }

    private fun loadAll(boundStudentId: String) {
        val requestGeneration = ++loadGeneration
        val sourceRepository = repository
        val simulation = currentSimulation
        loadJob?.cancel()

        loadJob = viewModelScope.launch {
            // Load each student section concurrently; every repository call is scoped to
            // the already-verified student identity held by sourceRepository.
            val details = coroutineScope {
                val profileRequest = async { sourceRepository.getStudentProfile() }
                val teachersRequest = async { sourceRepository.getLinkedTeachers() }
                val activitiesRequest = async { sourceRepository.getRecentActivities() }
                val upcomingRequest = async { sourceRepository.getUpcomingScheduleItems() }
                val attendanceRequest = async { sourceRepository.getAttendanceRecords() }
                val homeworkRequest = async { sourceRepository.getHomeworkTasks() }
                val homeworkSubmissionsRequest = async { sourceRepository.getStudentHomeworkSubmissions() }
                val examsRequest = async { sourceRepository.getExamResults() }
                val onlineAssessmentsRequest = async { sourceRepository.getStudentOnlineAssessments() }
                val onlineAssessmentsV2Request = async { sourceRepository.getStudentOnlineAssessmentsV2() }
                val onlineRecitationsRequest = async { sourceRepository.getStudentOnlineRecitations() }
                val onlineRecitationResultsRequest = async { sourceRepository.getStudentOnlineRecitationResults() }
                val progressRequest = async { sourceRepository.getSubjectProgressSeries() }
                val evaluationsRequest = async { sourceRepository.getTeacherEvaluations() }
                val reportsRequest = async { sourceRepository.getAcademicReports() }
                val paymentReceiptsRequest = async { sourceRepository.getPaymentReceipts() }
                val scheduleRequest = async { sourceRepository.getWeeklySchedule() }
                val learningMaterialsRequest = async { sourceRepository.getStudentLearningMaterials() }
                val announcementsRequest = async { sourceRepository.getAnnouncements() }
                val notificationsRequest = async { sourceRepository.getNotifications() }
                val threadsRequest = async { sourceRepository.getMessageThreads() }
                val personalItemsRequest = async { sourceRepository.getStudentPersonalItems() }

                StudentDashboardLoadDetails(
                    profile = profileRequest.await(),
                    teachers = teachersRequest.await(),
                    activities = activitiesRequest.await(),
                    upcoming = upcomingRequest.await(),
                    attendance = attendanceRequest.await(),
                    homework = homeworkRequest.await(),
                    homeworkSubmissions = homeworkSubmissionsRequest.await(),
                    exams = examsRequest.await(),
                    onlineAssessments = onlineAssessmentsRequest.await(),
                    onlineAssessmentsV2 = onlineAssessmentsV2Request.await(),
                    onlineRecitations = onlineRecitationsRequest.await(),
                    onlineRecitationResults = onlineRecitationResultsRequest.await(),
                    progress = progressRequest.await(),
                    evaluations = evaluationsRequest.await(),
                    reports = reportsRequest.await(),
                    paymentReceipts = paymentReceiptsRequest.await(),
                    schedule = scheduleRequest.await(),
                    learningMaterials = learningMaterialsRequest.await(),
                    announcements = announcementsRequest.await(),
                    notifications = notificationsRequest.await(),
                    threads = threadsRequest.await(),
                    personalItems = personalItemsRequest.await(),
                )
            }

            if (requestGeneration != loadGeneration) return@launch
            val offlineSyncStatus = runCatching { MadarOfflineCache.getSyncStatus("STUDENT") }.getOrNull()
            val teacherList = (details.teachers as? ScreenUiState.Success)?.data.orEmpty()

            _uiState.update { prev ->
                if (requestGeneration != loadGeneration) return@update prev

                prev.copy(
                    boundStudentId = boundStudentId,
                    profile = applySim(details.profile, simulation),
                    teachers = applySim(details.teachers, simulation),
                    recentActivities = applySim(details.activities, simulation),
                    upcomingItems = applySim(details.upcoming, simulation),
                    attendance = applySim(details.attendance, simulation),
                    homework = applySim(details.homework, simulation),
                    homeworkSubmissions = applySim(details.homeworkSubmissions, simulation),
                    exams = applySim(details.exams, simulation),
                    onlineAssessments = applySim(details.onlineAssessments, simulation),
                    onlineAssessmentsV2 = applySim(details.onlineAssessmentsV2, simulation),
                    onlineRecitations = applySim(details.onlineRecitations, simulation),
                    onlineRecitationResults = applySim(details.onlineRecitationResults, simulation),
                    progressSeries = applySim(details.progress, simulation),
                    evaluations = applySim(details.evaluations, simulation),
                    reports = applySim(details.reports, simulation),
                    paymentReceipts = applySim(details.paymentReceipts, simulation),
                    weeklySchedule = applySim(details.schedule, simulation),
                    learningMaterials = applySim(details.learningMaterials, simulation),
                    announcements = applySim(details.announcements, simulation),
                    notifications = applySim(details.notifications, simulation),
                    messageThreads = applySim(details.threads, simulation),
                    personalItems = applySim(details.personalItems, simulation),
                    offlineSyncStatus = offlineSyncStatus,
                    notificationSettings = prev.notificationSettings.copy(
                        perTeacherEnabled = teacherList.associate {
                            it.id to (prev.notificationSettings.perTeacherEnabled[it.id] ?: true)
                        },
                    ),
                )
            }
        }
    }

    private fun <T> applySim(original: ScreenUiState<T>, sim: UiStateSimulation): ScreenUiState<T> {
        return when (sim) {
            UiStateSimulation.NONE -> original
            UiStateSimulation.LOADING -> ScreenUiState.Loading
            UiStateSimulation.EMPTY -> ScreenUiState.Empty(
                title = "لا توجد سجلات حاليًا",
                description = "عند انضمامك إلى مدرس أو إضافة حصص وواجبات جديدة ستظهر تفاصيلك هنا.",
                actionLabel = "تحديث البيانات",
            )
            UiStateSimulation.ERROR -> ScreenUiState.Error(
                title = "تعذر تحميل بيانات الطالب",
                description = "حدث خطأ غير متوقع أثناء جلب البيانات. يرجى المحاولة مرة أخرى.",
            )
            UiStateSimulation.NO_INTERNET -> ScreenUiState.NoInternet()
            UiStateSimulation.NO_PERMISSION -> ScreenUiState.NoPermission(
                permissionName = "الكاميرا / الإشعارات",
                description = "يرجى منح الصلاحية المطلوبة لإتمام العملية.",
            )
            UiStateSimulation.DATA_UNAVAILABLE -> ScreenUiState.DataUnavailable(
                title = "البيانات غير متاحة حاليًا",
                description = "هذا القسم بانتظار المزامنة مع الخادم.",
            )
            UiStateSimulation.PARTIAL_DATA -> when (original) {
                is ScreenUiState.Success -> original.copy(
                    isPartial = true,
                    partialNotice = "يتم عرض بياناتك المتاحة محليًا؛ بعض التحديثات بانتظار المزامنة.",
                )
                else -> original
            }
        }
    }

    fun setHomeworkCategory(category: HomeworkStatus) {
        _uiState.update { it.copy(homeworkCategory = category) }
    }

    fun setHomeworkTeacherFilter(teacherId: String?) {
        _uiState.update { it.copy(homeworkTeacherFilterId = teacherId) }
    }

    fun setHomeworkSearch(query: String) {
        _uiState.update { it.copy(homeworkSearch = query) }
    }

    fun setAttendanceFilters(
        teacherId: String? = _uiState.value.attendanceTeacherFilterId,
        month: String? = _uiState.value.attendanceMonthFilter,
    ) {
        _uiState.update { it.copy(attendanceTeacherFilterId = teacherId, attendanceMonthFilter = month) }
    }

    fun setScheduleMode(weekly: Boolean) {
        _uiState.update { it.copy(scheduleWeeklyMode = weekly) }
    }

    fun setScheduleDay(dayIndex: Int) {
        _uiState.update { it.copy(scheduleDayIndex = dayIndex) }
    }

    fun setScheduleTeacherFilter(teacherId: String?) {
        _uiState.update { it.copy(scheduleTeacherFilterId = teacherId) }
    }

    fun setAnnouncementFilters(category: AnnouncementCategory?, teacherId: String?) {
        _uiState.update { it.copy(announcementCategoryFilter = category, announcementTeacherFilterId = teacherId) }
    }

    fun setNotificationFilters(
        type: NotificationType? = _uiState.value.notificationTypeFilter,
        teacherId: String? = _uiState.value.notificationTeacherFilterId,
        onlyUnread: Boolean = _uiState.value.notificationOnlyUnread,
    ) {
        _uiState.update {
            it.copy(
                notificationTypeFilter = type,
                notificationTeacherFilterId = teacherId,
                notificationOnlyUnread = onlyUnread,
            )
        }
    }

    fun markNotificationRead(notificationId: String) {
        val repo = repository as? SupabaseStudentRepository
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
            val next = it.notificationSettings.copy(allEnabled = enabled)
            persistStudentNotificationPreferences(next)
            it.copy(notificationSettings = next)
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
        if (type == NotificationType.PAYMENT) return
        _uiState.update {
            val set = it.notificationSettings.enabledTypes.toMutableSet()
            if (type in set) set.remove(type) else set.add(type)
            val next = it.notificationSettings.copy(enabledTypes = set)
            persistStudentNotificationPreferences(next)
            it.copy(notificationSettings = next)
        }
    }

    fun updateJoinCodeInput(code: String) {
        _uiState.update { it.copy(joinCodeInput = code, joinCodeResult = null) }
    }

    fun evaluateJoinCode(codeOverride: String? = null) {
        val code = (codeOverride ?: _uiState.value.joinCodeInput).trim()
        if (code.isBlank() || _uiState.value.isEvaluatingJoinCode || _uiState.value.isJoiningTeacher) return
        _uiState.update {
            it.copy(joinCodeInput = code, joinCodeResult = null, isEvaluatingJoinCode = true)
        }
        viewModelScope.launch {
            val result = repository.evaluateTeacherJoinCode(code)
            _uiState.update {
                it.copy(joinCodeInput = code, joinCodeResult = result, isEvaluatingJoinCode = false)
            }
        }
    }

    fun joinTeacher() {
        val current = _uiState.value
        if (current.isJoiningTeacher || current.joinCodeResult?.validationState != LinkCodeValidationState.VALID) return
        val repo = repository as? SupabaseStudentRepository
        if (repo == null) {
            _uiState.update {
                it.copy(joinCodeResult = it.joinCodeResult?.copy(
                    validationState = LinkCodeValidationState.INVALID,
                    message = "الانضمام الفعلي يتطلب حساب طالب متصلًا بالخادم.",
                ))
            }
            return
        }
        val code = current.joinCodeInput.trim()
        val previous = current.joinCodeResult
        _uiState.update { it.copy(isJoiningTeacher = true) }
        viewModelScope.launch {
            repo.redeemTeacherJoinCode(code)
                .onSuccess { outcome ->
                    _uiState.update {
                        it.copy(
                            isJoiningTeacher = false,
                            joinCodeResult = outcome.copy(
                                teacherName = previous?.teacherName,
                                subjectName = previous?.subjectName,
                            ),
                        )
                    }
                    if (outcome.validationState == LinkCodeValidationState.LINK_SUCCESS) refresh()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isJoiningTeacher = false,
                            joinCodeResult = previous?.copy(
                                validationState = LinkCodeValidationState.INVALID,
                                message = error.message ?: "تعذر إكمال الانضمام. حاول مرة أخرى.",
                            ),
                        )
                    }
                }
        }
    }

    fun attemptSubmitHomework(task: HomeworkTask, attachment: MessageAttachment) {
        if (_uiState.value.isSubmittingHomework) return
        val repo = repository as? SupabaseStudentRepository
        if (repo == null) {
            _uiState.update { it.copy(submissionBlockedNotice = "تسليم الواجب متاح للحسابات المتصلة بالخادم فقط.") }
            return
        }
        if (!attachment.isAllowedForHomework()) {
            _uiState.update {
                it.copy(submissionBlockedNotice = "نوع الملف أو حجمه غير مسموح. اختر PDF أو صورة بحجم لا يتجاوز 5 ميجابايت.")
            }
            return
        }
        _uiState.update {
            it.copy(isSubmittingHomework = true, submissionBlockedNotice = "جارٍ رفع الملف وتسجيل تسليم الواجب...")
        }
        viewModelScope.launch {
            val result = repo.submitHomework(task.id, attachment)
            if (result.isSuccess && result.getOrNull().orEmpty().startsWith("queued:")) {
                _uiState.update {
                    it.copy(
                        isSubmittingHomework = false,
                        submissionBlockedNotice = "تم حفظ ملف «${task.title}» مشفّرًا على الجهاز، وسيتم رفعه وإرسال التسليم تلقائيًا عند عودة الإنترنت.",
                    )
                }
            } else if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        isSubmittingHomework = false,
                        submissionBlockedNotice = "تم رفع الملف وتسجيل تسليم «${task.title}» بنجاح.",
                    )
                }
                refresh()
            } else {
                val reason = result.exceptionOrNull()?.message
                _uiState.update {
                    it.copy(
                        isSubmittingHomework = false,
                        submissionBlockedNotice = reason?.takeIf { it.isNotBlank() }
                            ?: "تعذر تسليم الواجب. تحقق من الاتصال وحاول مرة أخرى.",
                    )
                }
            }
        }
    }

    fun attemptSubmitOnlineAssessment(assessment: OnlineAssessment, attachments: List<MessageAttachment>) {
        if (_uiState.value.isSubmittingOnlineAssessment) return
        if (assessment.targetId.isBlank() || attachments.isEmpty() || attachments.size > 20) {
            _uiState.update {
                it.copy(onlineAssessmentNotice = "الامتحان أو ملفات الإجابة غير صالحة.")
            }
            return
        }

        // Capture the verified student repository before launching asynchronous hashing/upload.
        // A student switch during upload must never paint the previous student's result into the new session.
        val sourceRepository = repository
        val submittedStudentId = lastLoadedStudentId ?: sourceRepository.boundStudentId
        _uiState.update {
            it.copy(
                isSubmittingOnlineAssessment = true,
                onlineAssessmentNotice = "جارٍ تجهيز ${attachments.size} ملفًا وتسجيل محاولة تسليم ثابتة...",
            )
        }
        viewModelScope.launch {
            val attemptId = try {
                withContext(Dispatchers.Default) {
                    madarOnlineAssessmentAttemptId(assessment.targetId, attachments, assessment.attemptSequence)
                }
            } catch (error: Throwable) {
                if (_uiState.value.boundStudentId == submittedStudentId) {
                    _uiState.update { state ->
                        state.copy(
                            isSubmittingOnlineAssessment = false,
                            onlineAssessmentNotice = error.message ?: "تعذر تجهيز رقم محاولة التسليم.",
                        )
                    }
                }
                return@launch
            }

            val result = sourceRepository.submitStudentOnlineAssessment(
                assessment.targetId,
                attachments,
                attemptId,
            )
            // The response belongs to the captured student only. Ignore it after a session switch.
            if (_uiState.value.boundStudentId != submittedStudentId) return@launch

            result.fold(
                onSuccess = { submissionId ->
                    val queuedOffline = submissionId.startsWith("queued:")
                    _uiState.update { state ->
                        state.copy(
                            isSubmittingOnlineAssessment = false,
                            onlineAssessmentNotice = if (queuedOffline) {
                                "حُفظت الإجابة مشفّرة على الجهاز. لم تُرسل للخادم بعد؛ سيبدأ رفعها تلقائيًا عند عودة الإنترنت."
                            } else {
                                "تم إرسال الإجابة. الدرجة لن تظهر إلا بعد مراجعة المدرس واعتمادها."
                            },
                        )
                    }
                    if (!queuedOffline) refresh()
                },
                onFailure = { error ->
                    _uiState.update { state ->
                        state.copy(
                            isSubmittingOnlineAssessment = false,
                            onlineAssessmentNotice = (error.message
                                ?: "تعذر إرسال الإجابة. تحقق من الاتصال وحاول مرة أخرى.") +
                                " أعد اختيار نفس الملفات لإعادة المحاولة دون إنشاء محاولة جديدة.",
                        )
                    }
                },
            )
        }
    }


    fun dismissSubmissionNotice() {
        _uiState.update { it.copy(submissionBlockedNotice = null) }
    }

    fun clearOnlineAssessmentNotice() {
        _uiState.update { it.copy(onlineAssessmentNotice = null) }
    }

    fun refreshOnlineAssessments() {
        val requestStudentId = _uiState.value.boundStudentId
        val sourceRepository = repository
        if (requestStudentId.isBlank() || sourceRepository.boundStudentId != requestStudentId) return
        viewModelScope.launch {
            val (v1Result, v2Result) = coroutineScope {
                val v1Req = async { sourceRepository.getStudentOnlineAssessments() }
                val v2Req = async { sourceRepository.getStudentOnlineAssessmentsV2() }
                v1Req.await() to v2Req.await()
            }
            _uiState.update { state ->
                if (state.boundStudentId != requestStudentId || lastLoadedStudentId != requestStudentId) {
                    return@update state
                }
                state.copy(
                    onlineAssessments = v1Result,
                    onlineAssessmentsV2 = v2Result,
                )
            }
        }
    }

    fun startOnlineAssessmentV2(
        assessment: OnlineAssessmentV2,
        idempotencyKey: String,
        onStarted: (OnlineAssessmentAttemptSnapshotV2) -> Unit = {},
    ) {
        val activityReference = if (assessment.activityType == OnlineAssessmentActivityType.RECITATION) "هذا التسميع" else "هذا الامتحان"
        val activityLabel = if (assessment.activityType == OnlineAssessmentActivityType.RECITATION) "التسميع" else "الامتحان"
        if (_uiState.value.isStartingOnlineAssessment) return
        if (assessment.isDraft) {
            _uiState.update { it.copy(onlineAssessmentNotice = "$activityReference مسودة غير منشورة ولا يمكن بدؤه.") }
            return
        }
        if (assessment.targetId.isBlank() || idempotencyKey.isBlank()) {
            _uiState.update { it.copy(onlineAssessmentNotice = "تعذر بدء $activityLabel: بيانات الجلسة غير مكتملة.") }
            return
        }
        if (MadarNetworkMonitor.isOnline.value == false) {
            _uiState.update { it.copy(onlineAssessmentNotice = "يلزم الاتصال بالإنترنت لبدء $activityLabel من الخادم.") }
            return
        }
        val sourceRepository = repository
        val submittedStudentId = lastLoadedStudentId ?: sourceRepository.boundStudentId
        _uiState.update { it.copy(isStartingOnlineAssessment = true, onlineAssessmentNotice = null) }
        viewModelScope.launch {
            val result = sourceRepository.startStudentOnlineAssessmentV2(
                targetId = assessment.targetId,
                assessmentId = assessment.assessmentId,
                idempotencyKey = idempotencyKey,
            )
            if (_uiState.value.boundStudentId != submittedStudentId || lastLoadedStudentId != submittedStudentId) {
                return@launch
            }
            result.fold(
                onSuccess = { snapshot ->
                    _uiState.update { it.copy(isStartingOnlineAssessment = false, onlineAssessmentNotice = null) }
                    onStarted(snapshot)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isStartingOnlineAssessment = false,
                            onlineAssessmentNotice = error.message
                                ?: "تعذر بدء $activityLabel حاليًا. تحقق من الاتصال وحاول مرة أخرى.",
                        )
                    }
                },
            )
        }
    }

    fun resyncExamAttemptAfterReboot(
        assessment: OnlineAssessmentV2,
        idempotencyKey: String,
        onResynced: (OnlineAssessmentAttemptSnapshotV2) -> Unit = {},
        onFailed: (String) -> Unit = {},
    ) {
        if (assessment.targetId.isBlank() || idempotencyKey.isBlank()) {
            onFailed("بيانات استعادة الجلسة غير مكتملة.")
            return
        }
        if (MadarNetworkMonitor.isOnline.value == false) {
            onFailed("لا يوجد اتصال بالإنترنت. إجاباتك المشفّرة محفوظة بأمان بانتظار استعادة الوقت من الخادم.")
            return
        }
        val sourceRepository = repository
        val requestStudentId = lastLoadedStudentId ?: sourceRepository.boundStudentId
        viewModelScope.launch {
            val result = sourceRepository.startStudentOnlineAssessmentV2(
                targetId = assessment.targetId,
                assessmentId = assessment.assessmentId,
                idempotencyKey = idempotencyKey,
            )
            if (_uiState.value.boundStudentId != requestStudentId || lastLoadedStudentId != requestStudentId) {
                return@launch
            }
            result.fold(
                onSuccess = { snapshot -> onResynced(snapshot) },
                onFailure = { error ->
                    val msg = error.message ?: "تعذر استعادة الوقت من الخادم الآن. إجاباتك محفوظة بأمان."
                    onFailed(msg)
                },
            )
        }
    }

    suspend fun getOnlineAssessmentQuestionProcessingStatusV1(
        attemptId: String,
    ): Result<List<StudentQuestionProcessingStatusV1>> {
        if (attemptId.isBlank()) {
            return Result.failure(IllegalArgumentException("معرّف المحاولة غير صالح."))
        }
        val sourceRepository = repository
        val requestStudentId = lastLoadedStudentId ?: sourceRepository.boundStudentId
        val result = sourceRepository.getStudentOnlineAssessmentQuestionProcessingStatusV1(attemptId)
        if (_uiState.value.boundStudentId != requestStudentId ||
            lastLoadedStudentId != requestStudentId
        ) {
            return Result.failure(IllegalStateException("STUDENT_SESSION_CHANGED"))
        }
        return result
    }

    suspend fun finalizeOnlineAssessmentQuestionPageManifestsV1(
        attemptId: String,
        pages: List<EssayAnswerPage>,
    ): Result<Unit> {
        if (attemptId.isBlank() || pages.isEmpty()) return Result.success(Unit)
        val sourceRepository = repository
        if (sourceRepository.isPreviewSource || sourceRepository.boundStudentId.isBlank()) {
            return Result.failure(IllegalStateException("STUDENT_SESSION_UNAVAILABLE"))
        }
        if (MadarNetworkMonitor.isOnline.value != true) {
            return Result.failure(java.io.IOException("ESSAY_UPLOAD_OFFLINE"))
        }
        return sourceRepository.finalizeStudentOnlineAssessmentQuestionPageManifestsV1(attemptId, pages)
    }

    fun getOnlineAssessmentAttemptLifecycleStateV1(
        attemptId: String,
        onLoaded: (Result<OnlineAssessmentAttemptLifecycleStateV1>) -> Unit,
    ) {
        if (attemptId.isBlank()) {
            onLoaded(Result.failure(IllegalArgumentException("معرّف المحاولة غير صالح.")))
            return
        }
        val sourceRepository = repository
        val requestStudentId = lastLoadedStudentId ?: sourceRepository.boundStudentId
        viewModelScope.launch {
            val result = sourceRepository.getStudentOnlineAssessmentAttemptLifecycleStateV1(attemptId)
            if (_uiState.value.boundStudentId != requestStudentId ||
                lastLoadedStudentId != requestStudentId) return@launch
            onLoaded(result)
        }
    }

    fun recordOnlineAssessmentExplicitExitV1(
        attemptId: String,
        exitRequestKey: String,
        expectedExitCount: Int,
        onRecorded: (Result<OnlineAssessmentAttemptLifecycleStateV1>) -> Unit,
    ) {
        if (MadarNetworkMonitor.isOnline.value == false) {
            onRecorded(Result.failure(java.io.IOException("يلزم الاتصال بالإنترنت لتأكيد المغادرة من الخادم.")))
            return
        }
        val sourceRepository = repository
        val requestStudentId = lastLoadedStudentId ?: sourceRepository.boundStudentId
        viewModelScope.launch {
            val result = sourceRepository.recordStudentOnlineAssessmentExitV1(
                attemptId = attemptId,
                exitRequestKey = exitRequestKey,
                expectedExitCount = expectedExitCount,
            )
            if (_uiState.value.boundStudentId != requestStudentId ||
                lastLoadedStudentId != requestStudentId) return@launch
            result.onSuccess { state ->
                _uiState.update {
                    it.copy(
                        onlineAssessmentNotice = when {
                            state.isClosedByExit ->
                                "أُغلقت المحاولة نهائيًا بعد المغادرة الثانية. احتُفظ بآخر إجابات أكد الخادم حفظها، ولا توجد درجة معتمدة بعد."
                            state.explicitExitCount == 1 ->
                                "تم تسجيل المغادرة الأولى من الخادم. يمكنك العودة مرة واحدة قبل انتهاء الوقت."
                            else -> it.onlineAssessmentNotice
                        },
                    )
                }
                refreshOnlineAssessments()
            }
            onRecorded(result)
        }
    }

    fun recordOnlineAssessmentExplicitReturnV1(
        attemptId: String,
        returnRequestKey: String,
        expectedExitCount: Int,
        onRecorded: (Result<OnlineAssessmentAttemptLifecycleStateV1>) -> Unit,
    ) {
        if (MadarNetworkMonitor.isOnline.value == false) {
            onRecorded(Result.failure(java.io.IOException("يلزم الاتصال بالإنترنت لتأكيد العودة إلى المحاولة.")))
            return
        }
        val sourceRepository = repository
        val requestStudentId = lastLoadedStudentId ?: sourceRepository.boundStudentId
        viewModelScope.launch {
            val result = sourceRepository.recordStudentOnlineAssessmentReturnV1(
                attemptId = attemptId,
                returnRequestKey = returnRequestKey,
                expectedExitCount = expectedExitCount,
            )
            if (_uiState.value.boundStudentId != requestStudentId ||
                lastLoadedStudentId != requestStudentId) return@launch
            result.onSuccess { state ->
                _uiState.update {
                    it.copy(
                        onlineAssessmentNotice = when {
                            state.deadlineExpired || state.status.equals("EXPIRED", ignoreCase = true) ->
                                "انتهى وقت المحاولة أثناء الغياب. سيعتمد النظام آخر إجابات أكد الخادم حفظها."
                            state.returnRecorded ->
                                "تم تأكيد العودة للمحاولة نفسها. يستمر المؤقت من موعد الخادم الأصلي."
                            else -> it.onlineAssessmentNotice
                        },
                    )
                }
                refreshOnlineAssessments()
            }
            onRecorded(result)
        }
    }

    /**
     * Persist the current encrypted local exam snapshot away from the UI thread.
     *
     * Answer state is already published by Compose before this call. A FIFO mutex preserves
     * snapshot order while the AES-GCM encryption and SharedPreferences commit run on IO.
     */
    fun persistExamSessionLocally(
        context: Context,
        session: PersistedExamSessionV2,
        onComplete: (Result<Unit>) -> Unit = {},
    ) {
        if (session.studentId.isBlank() || session.targetId.isBlank()) {
            onComplete(Result.failure(IllegalArgumentException("SESSION_SCOPE_MISSING")))
            return
        }
        viewModelScope.launch {
            val result = try {
                examSessionPersistenceMutex.withLock {
                    withContext(Dispatchers.IO) {
                        OnlineExamV2AutosaveStore.save(context.applicationContext, session).getOrThrow()
                    }
                }
                Result.success(Unit)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Result.failure(error)
            }
            onComplete(result)
        }
    }

    /**
     * Run local cleanup through the same serialized IO writer as autosaves. This prevents a
     * queued snapshot from recreating a draft after the server has confirmed final submission.
     */
    fun clearExamSessionLocally(
        context: Context,
        studentId: String,
        targetId: String,
        attemptId: String,
    ) {
        if (studentId.isBlank() || targetId.isBlank() || attemptId.isBlank()) return
        viewModelScope.launch {
            examSessionPersistenceMutex.withLock {
                withContext(Dispatchers.IO) {
                    val confirmedSession = OnlineExamV2AutosaveStore.load(
                        context.applicationContext,
                        studentId,
                        targetId,
                    )
                    confirmedSession
                        ?.takeIf { it.attemptId == attemptId }
                        ?.answersByQuestionId
                        ?.values
                        ?.flatMap { it.essayPages }
                        ?.forEach { page ->
                            com.example.data.MadarOfflineCache.completeMutation(
                                com.example.data.MadarOfflineOutbox.essayPageUploadMutationId(
                                    studentId,
                                    attemptId,
                                    page.pageId,
                                ),
                            )
                        }
                    OnlineExamV2AutosaveStore.clearAfterServerConfirmation(
                        context = context.applicationContext,
                        studentId = studentId,
                        targetId = targetId,
                        attemptId = attemptId,
                        serverConfirmedReceipt = true,
                    )
                    OnlineAttemptPersistence.clearExamDraft(
                        context = context.applicationContext,
                        studentId = studentId,
                        targetId = targetId,
                    )
                }
            }
        }
    }

    suspend fun queueOnlineAssessmentEssayPageV2(
        studentId: String,
        targetId: String,
        attemptId: String,
        page: EssayAnswerPage,
    ): Result<Unit> {
        val sourceRepository = repository
        if (studentId.isBlank() || targetId.isBlank() || attemptId.isBlank() ||
            _uiState.value.boundStudentId != studentId ||
            sourceRepository.boundStudentId != studentId ||
            sourceRepository.isPreviewSource
        ) return Result.failure(SecurityException("STUDENT_SESSION_UNAVAILABLE"))
        return runCatching {
            com.example.data.MadarOfflineOutbox.enqueueEssayPageUploadV2(
                studentId = studentId,
                targetId = targetId,
                attemptId = attemptId,
                page = page,
            )
            Unit
        }
    }

    fun removeQueuedEssayPageUploadV2(studentId: String, attemptId: String, pageId: String) {
        if (studentId.isBlank() || attemptId.isBlank() || pageId.isBlank()) return
        val sourceRepository = repository
        if (_uiState.value.boundStudentId != studentId ||
            sourceRepository.boundStudentId != studentId ||
            sourceRepository.isPreviewSource
        ) return
        viewModelScope.launch {
            com.example.data.MadarOfflineCache.completeMutation(
                com.example.data.MadarOfflineOutbox.essayPageUploadMutationId(studentId, attemptId, pageId),
            )
        }
    }

    fun syncExamDraftAnswersV2(
        attemptId: String,
        currentQuestionIndex: Int,
        answers: List<QuestionAnswerDraft>,
        onSynced: () -> Unit = {},
    ) {
        if (attemptId.isBlank()) return
        val sourceRepository = repository
        val requestStudentId = lastLoadedStudentId ?: sourceRepository.boundStudentId
        if (MadarNetworkMonitor.isOnline.value == false) {
            viewModelScope.launch {
                enqueueV2AnswersDraftOutbox(requestStudentId, attemptId, currentQuestionIndex, answers)
            }
            _uiState.update { it.copy(examV2SyncNotice = PENDING_SERVER_CONFIRMATION_AR) }
            return
        }
        _uiState.update { it.copy(isSyncingExamDraftV2 = true) }
        viewModelScope.launch {
            val result = sourceRepository.saveStudentOnlineAssessmentAnswersV2(
                attemptId = attemptId,
                currentQuestionIndex = currentQuestionIndex,
                answers = answers,
            )
            if (_uiState.value.boundStudentId != requestStudentId || lastLoadedStudentId != requestStudentId) {
                return@launch
            }
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSyncingExamDraftV2 = false,
                            examV2SyncNotice = "تم حفظ المسودة على الخادم.",
                        )
                    }
                    onSynced()
                },
                onFailure = { error ->
                    if (MadarOfflineCache.isConnectivityFailure(error)) {
                        enqueueV2AnswersDraftOutbox(requestStudentId, attemptId, currentQuestionIndex, answers)
                    }
                    _uiState.update {
                        it.copy(
                            isSyncingExamDraftV2 = false,
                            examV2SyncNotice = PENDING_SERVER_CONFIRMATION_AR,
                        )
                    }
                },
            )
        }
    }

    suspend fun uploadOnlineAssessmentEssayPageV1(
        targetId: String,
        attemptId: String,
        page: EssayAnswerPage,
    ): Result<EssayAnswerPage> {
        val sourceRepository = repository
        if (sourceRepository.isPreviewSource || sourceRepository.boundStudentId.isBlank() ||
            sourceRepository.boundStudentId != (lastLoadedStudentId ?: sourceRepository.boundStudentId)
        ) {
            return Result.failure(IllegalStateException("STUDENT_SESSION_UNAVAILABLE"))
        }
        if (MadarNetworkMonitor.isOnline.value != true) {
            return Result.failure(java.io.IOException("ESSAY_UPLOAD_OFFLINE"))
        }
        return sourceRepository.uploadStudentOnlineAssessmentEssayPageV1(
            targetId = targetId,
            attemptId = attemptId,
            page = page,
        )
    }

    fun submitOnlineAssessmentV2(
        assessment: OnlineAssessmentV2,
        attemptId: String,
        idempotencyKey: String,
        reason: ExamSubmitReason,
        answers: List<QuestionAnswerDraft>,
        essayPages: List<EssayAnswerPage>,
        onServerConfirmed: (String) -> Unit = {},
        onPendingConfirmation: (String) -> Unit = {},
    ) {
        val activityLabel = if (assessment.activityType == OnlineAssessmentActivityType.RECITATION) "التسميع" else "الامتحان"
        if (attemptId.isBlank() || idempotencyKey.isBlank()) {
            val msg = "بيانات محاولة $activityLabel غير مكتملة. لم يتم تأكيد التسليم."
            _uiState.update { it.copy(onlineAssessmentNotice = msg, examV2SyncNotice = msg) }
            onPendingConfirmation(msg)
            return
        }
        // A tap, timeout callback, or reconnect event may race. One in-flight request per
        // server attempt is allowed; the backend idempotency key remains the final authority.
        if (!inFlightExamSubmitAttempts.add(attemptId)) return
        if (_uiState.value.isSubmittingOnlineAssessment) {
            inFlightExamSubmitAttempts.remove(attemptId)
            return
        }

        val sourceRepository = repository
        val submittedStudentId = lastLoadedStudentId ?: sourceRepository.boundStudentId

        if (MadarNetworkMonitor.isOnline.value == false) {
            viewModelScope.launch {
                try {
                    if (reason != ExamSubmitReason.AUTO_TIMEOUT) {
                        enqueueV2SubmitOutbox(
                            studentId = submittedStudentId,
                            assessment = assessment,
                            attemptId = attemptId,
                            idempotencyKey = idempotencyKey,
                            reason = reason,
                            answers = answers,
                            essayPages = essayPages,
                        )
                    }
                } finally {
                    inFlightExamSubmitAttempts.remove(attemptId)
                }
            }
            _uiState.update {
                it.copy(
                    isSubmittingOnlineAssessment = false,
                    onlineAssessmentNotice = PENDING_SERVER_CONFIRMATION_AR,
                    examV2SyncNotice = PENDING_SERVER_CONFIRMATION_AR,
                )
            }
            onPendingConfirmation(PENDING_SERVER_CONFIRMATION_AR)
            return
        }

        _uiState.update {
            it.copy(
                isSubmittingOnlineAssessment = true,
                onlineAssessmentNotice = if (reason == ExamSubmitReason.AUTO_TIMEOUT) {
                    "انتهى الوقت • جارٍ إرسال إجاباتك تلقائيًا..."
                } else {
                    "جارٍ تأكيد تسليم $activityLabel وتصحيح الأسئلة الموضوعية..."
                },
            )
        }
        viewModelScope.launch {
            try {
                val result = sourceRepository.submitStudentOnlineAssessmentV2(
                    targetId = assessment.targetId,
                    attemptId = attemptId,
                    idempotencyKey = idempotencyKey,
                    reason = reason,
                    answers = answers,
                    essayPages = essayPages,
                )
                if (
                    _uiState.value.boundStudentId != submittedStudentId ||
                    lastLoadedStudentId != submittedStudentId
                ) {
                    return@launch
                }
                result.fold(
                    onSuccess = { confirmedId ->
                        _uiState.update {
                            it.copy(
                                isSubmittingOnlineAssessment = false,
                                examV2SyncNotice = null,
                                onlineAssessmentNotice = "تم تأكيد تسليم $activityLabel من الخادم. جارٍ تحميل النتيجة وحالة التصحيح...",
                            )
                        }
                        refreshOnlineAssessments()
                        onServerConfirmed(confirmedId.ifBlank { attemptId })
                    },
                    onFailure = { error ->
                        val isTransient = MadarOfflineCache.isConnectivityFailure(error)
                        if (isTransient && reason != ExamSubmitReason.AUTO_TIMEOUT) {
                            enqueueV2SubmitOutbox(
                                studentId = submittedStudentId,
                                assessment = assessment,
                                attemptId = attemptId,
                                idempotencyKey = idempotencyKey,
                                reason = reason,
                                answers = answers,
                                essayPages = essayPages,
                            )
                        }
                        val msg = if (isTransient) {
                            PENDING_SERVER_CONFIRMATION_AR
                        } else {
                            error.message ?: PENDING_SERVER_CONFIRMATION_AR
                        }
                        _uiState.update {
                            it.copy(
                                isSubmittingOnlineAssessment = false,
                                examV2SyncNotice = if (isTransient) PENDING_SERVER_CONFIRMATION_AR else null,
                                onlineAssessmentNotice = msg,
                            )
                        }
                        onPendingConfirmation(msg)
                    },
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                val msg = error.message ?: PENDING_SERVER_CONFIRMATION_AR
                _uiState.update {
                    it.copy(
                        isSubmittingOnlineAssessment = false,
                        onlineAssessmentNotice = msg,
                    )
                }
                onPendingConfirmation(msg)
            } finally {
                inFlightExamSubmitAttempts.remove(attemptId)
                _uiState.update { current ->
                    if (current.isSubmittingOnlineAssessment) current.copy(isSubmittingOnlineAssessment = false)
                    else current
                }
            }
        }
    }

    suspend fun getStudentOnlineAssessmentAttemptResultV2(
        attemptId: String,
    ): Result<OnlineAssessmentAttemptResultV2> {
        if (attemptId.isBlank()) {
            return Result.failure(IllegalArgumentException("معرّف المحاولة غير صالح."))
        }
        val currentStudentId = _uiState.value.boundStudentId
        val sourceRepository = repository
        if (
            currentStudentId.isBlank() ||
            sourceRepository.boundStudentId != currentStudentId ||
            (lastLoadedStudentId != null && lastLoadedStudentId != currentStudentId)
        ) {
            return Result.failure(SecurityException("جلسة الطالب غير متاحة لهذه النتيجة."))
        }
        return sourceRepository.getStudentOnlineAssessmentAttemptResultsV2(attemptId)
    }

    private suspend fun enqueueV2AnswersDraftOutbox(
        studentId: String,
        attemptId: String,
        currentQuestionIndex: Int,
        answers: List<QuestionAnswerDraft>,
    ) {
        if (studentId.isBlank() || attemptId.isBlank()) return
        runCatching {
            val encoded = com.example.data.ExamV2PhotoStorageBridge.encodeJson(
                answers.map { a ->
                    com.example.data.ExamV2PhotoStorageBridge.OutboxAnswerV2(
                        questionId = a.questionId,
                        selectedOptionId = a.selectedOptionId?.takeIf { it.isNotBlank() },
                        shortAnswerText = if (!a.selectedOptionId.isNullOrBlank()) "" else a.shortAnswerText,
                        flaggedForReview = a.flaggedForReview,
                    )
                },
            )
            val mutationId = UUID.nameUUIDFromBytes(
                "v2_save:$studentId:$attemptId".toByteArray(),
            ).toString()
            com.example.data.MadarOfflineOutbox.enqueue(
                id = mutationId,
                role = "STUDENT",
                operationType = com.example.data.MadarOfflineOutbox.OP_SAVE_ONLINE_ASSESSMENT_ANSWERS_V2,
                boundStudentId = studentId,
                onlineAssessmentAttemptId = attemptId,
                v2CurrentQuestionIndex = currentQuestionIndex,
                v2AnswersJson = encoded,
            )
        }
    }

    private suspend fun enqueueV2SubmitOutbox(
        studentId: String,
        assessment: OnlineAssessmentV2,
        attemptId: String,
        idempotencyKey: String,
        reason: ExamSubmitReason,
        answers: List<QuestionAnswerDraft>,
        essayPages: List<EssayAnswerPage>,
    ) {
        if (studentId.isBlank() || attemptId.isBlank() || idempotencyKey.isBlank()) return
        runCatching {
            val answersJson = com.example.data.ExamV2PhotoStorageBridge.encodeJson(
                answers.map { a ->
                    com.example.data.ExamV2PhotoStorageBridge.OutboxAnswerV2(
                        questionId = a.questionId,
                        selectedOptionId = a.selectedOptionId?.takeIf { it.isNotBlank() },
                        shortAnswerText = if (!a.selectedOptionId.isNullOrBlank()) "" else a.shortAnswerText,
                        flaggedForReview = a.flaggedForReview,
                    )
                },
            )
            val pagesJson = com.example.data.ExamV2PhotoStorageBridge.encodeJson(
                essayPages.map { p ->
                    com.example.data.ExamV2PhotoStorageBridge.OutboxEssayPageV2(
                        pageId = p.pageId,
                        questionId = p.questionId,
                        localPath = p.localPath,
                        pageOrder = p.pageOrder,
                        mimeType = "image/jpeg",
                        byteSize = p.byteSize,
                        sha256 = p.sha256,
                        originalFileName = p.originalFileName,
                        storagePath = p.uploadedStoragePath.orEmpty(),
                        isUploaded = p.isUploaded,
                        uploadConfirmed = p.uploadConfirmed,
                    )
                },
            )
            val mutationId = UUID.nameUUIDFromBytes(
                "v2_submit:$studentId:$attemptId:$idempotencyKey".toByteArray(),
            ).toString()
            com.example.data.MadarOfflineOutbox.enqueue(
                id = mutationId,
                role = "STUDENT",
                operationType = com.example.data.MadarOfflineOutbox.OP_SUBMIT_ONLINE_ASSESSMENT_V2,
                boundStudentId = studentId,
                onlineAssessmentTargetId = assessment.targetId,
                onlineAssessmentAttemptId = attemptId,
                v2AssessmentId = assessment.assessmentId,
                v2IdempotencyKey = idempotencyKey,
                v2SubmitReason = reason.wireValue,
                v2CurrentQuestionIndex = 0,
                v2AnswersJson = answersJson,
                v2EssayPagesJson = pagesJson,
            )
        }
    }

    private companion object {
        const val PENDING_SERVER_CONFIRMATION_AR = "إجاباتك محفوظة على الجهاز وتنتظر تأكيد الخادم"
    }

    fun startOnlineAssessment(
        assessment: OnlineAssessment,
        idempotencyKey: String,
        onStarted: (OnlineAssessmentStartResult) -> Unit = {},
    ) {
        if (_uiState.value.isStartingOnlineAssessment) return
        if (assessment.targetId.isBlank() || idempotencyKey.isBlank()) {
            _uiState.update {
                it.copy(onlineAssessmentNotice = "تعذر بدء الامتحان: بيانات الجلسة غير مكتملة.")
            }
            return
        }
        if (MadarNetworkMonitor.isOnline.value == false) {
            _uiState.update {
                it.copy(onlineAssessmentNotice = "يلزم الاتصال بالإنترنت لبدء جلسة الامتحان من الخادم.")
            }
            return
        }
        val sourceRepository = repository
        val submittedStudentId = lastLoadedStudentId ?: sourceRepository.boundStudentId
        _uiState.update {
            it.copy(
                isStartingOnlineAssessment = true,
                onlineAssessmentNotice = null,
            )
        }
        viewModelScope.launch {
            val result = sourceRepository.startStudentOnlineAssessment(assessment.targetId, idempotencyKey)
            if (_uiState.value.boundStudentId != submittedStudentId || lastLoadedStudentId != submittedStudentId) {
                return@launch
            }
            result.fold(
                onSuccess = { startResult ->
                    _uiState.update {
                        it.copy(
                            isStartingOnlineAssessment = false,
                            onlineAssessmentNotice = null,
                        )
                    }
                    onStarted(startResult)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isStartingOnlineAssessment = false,
                            onlineAssessmentNotice = error.message
                                ?: "تعذر بدء الامتحان حاليًا. تحقق من الاتصال وحاول مرة أخرى.",
                        )
                    }
                },
            )
        }
    }

    fun refreshOnlineRecitations() {
        val requestStudentId = _uiState.value.boundStudentId
        val sourceRepository = repository
        if (requestStudentId.isBlank() || sourceRepository.boundStudentId != requestStudentId) return
        viewModelScope.launch {
            val (recitationsState, resultsState) = coroutineScope {
                val recitationsReq = async { sourceRepository.getStudentOnlineRecitations() }
                val resultsReq = async { sourceRepository.getStudentOnlineRecitationResults() }
                recitationsReq.await() to resultsReq.await()
            }
            _uiState.update { state ->
                if (state.boundStudentId != requestStudentId || lastLoadedStudentId != requestStudentId) {
                    return@update state
                }
                state.copy(
                    onlineRecitations = recitationsState,
                    onlineRecitationResults = resultsState,
                )
            }
        }
    }

    fun startOnlineRecitation(
        recitation: OnlineRecitation,
        idempotencyKey: String,
        onStarted: (OnlineRecitationStartResult) -> Unit = {},
    ) {
        if (_uiState.value.isStartingOnlineRecitation) return
        if (recitation.targetId.isBlank() || idempotencyKey.isBlank()) {
            _uiState.update {
                it.copy(onlineRecitationError = "بيانات مهمة التسميع غير مكتملة.")
            }
            return
        }
        if (MadarNetworkMonitor.isOnline.value == false) {
            _uiState.update {
                it.copy(onlineRecitationError = "لا يمكن بدء محاولة تسميع جديدة دون اتصال بالإنترنت. يمكنك التسجيل والاحتفاظ بالملف على الجهاز.")
            }
            return
        }
        val sourceRepository = repository
        val submittedStudentId = lastLoadedStudentId ?: sourceRepository.boundStudentId
        _uiState.update {
            it.copy(
                isStartingOnlineRecitation = true,
                onlineRecitationError = null,
                recitationNotice = null,
                recitationSuccessMessage = null,
            )
        }
        viewModelScope.launch {
            val result = sourceRepository.startStudentOnlineRecitation(recitation.targetId, idempotencyKey)
            if (_uiState.value.boundStudentId != submittedStudentId || lastLoadedStudentId != submittedStudentId) {
                return@launch
            }
            result.fold(
                onSuccess = { startResult ->
                    _uiState.update {
                        it.copy(
                            isStartingOnlineRecitation = false,
                            activeRecitationAttempt = startResult,
                            onlineRecitationError = null,
                        )
                    }
                    onStarted(startResult)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isStartingOnlineRecitation = false,
                            onlineRecitationError = error.message
                                ?: "تعذر بدء محاولة التسميع. تحقق من الاتصال وحاول مرة أخرى.",
                        )
                    }
                },
            )
        }
    }

    fun submitOnlineRecitation(
        attemptId: String,
        storagePrefix: String,
        audioFile: File,
        fileName: String,
        mimeType: String,
        durationSeconds: Int,
        studentNote: String,
        onConfirmed: () -> Unit = {},
    ) {
        if (_uiState.value.isUploadingOnlineRecitation) return
        if (attemptId.isBlank() || storagePrefix.isBlank()) {
            _uiState.update {
                it.copy(onlineRecitationError = "تعذر العثور على معرّف المحاولة. أعد المحاولة بعد التحقق من الاتصال.")
            }
            return
        }
        if (MadarNetworkMonitor.isOnline.value == false) {
            _uiState.update {
                it.copy(
                    onlineRecitationError = "أنت غير متصل بالإنترنت. تم الاحتفاظ بالتسجيل على جهازك ويمكنك رفعه فور عودة الاتصال.",
                )
            }
            return
        }
        if (!audioFile.exists() || audioFile.length() <= 0L) {
            _uiState.update {
                it.copy(onlineRecitationError = "ملف التسجيل الصوتي غير موجود أو فارغ.")
            }
            return
        }
        val validationError = OnlineRecitationValidation.validateAudio(
            byteSize = audioFile.length(),
            durationSeconds = durationSeconds,
            mimeType = mimeType,
        )
        if (validationError != null) {
            _uiState.update { it.copy(onlineRecitationError = validationError) }
            return
        }

        val sourceRepository = repository
        val submittedStudentId = lastLoadedStudentId ?: sourceRepository.boundStudentId
        _uiState.update {
            it.copy(
                isUploadingOnlineRecitation = true,
                recitationUploadProgress = 0.08f,
                onlineRecitationError = null,
                recitationSuccessMessage = null,
                recitationNotice = "جارٍ تجهيز التسجيل الصوتي ورفعه بأمان إلى الخادم...",
            )
        }
        viewModelScope.launch {
            val fileBytes = try {
                withContext(Dispatchers.IO) { audioFile.readBytes() }
            } catch (error: Throwable) {
                if (_uiState.value.boundStudentId == submittedStudentId && lastLoadedStudentId == submittedStudentId) {
                    _uiState.update {
                        it.copy(
                            isUploadingOnlineRecitation = false,
                            recitationUploadProgress = 0f,
                            recitationNotice = null,
                            onlineRecitationError = error.message ?: "تعذر قراءة الملف الصوتي من الجهاز.",
                        )
                    }
                }
                return@launch
            }
            val result = sourceRepository.submitStudentOnlineRecitation(
                attemptId = attemptId,
                storagePrefix = storagePrefix,
                fileBytes = fileBytes,
                fileName = fileName,
                mimeType = mimeType,
                durationSeconds = durationSeconds,
                studentNote = studentNote.trim().ifBlank { null },
                onProgress = { progress ->
                    if (_uiState.value.boundStudentId == submittedStudentId && lastLoadedStudentId == submittedStudentId) {
                        _uiState.update { it.copy(recitationUploadProgress = progress.coerceIn(0f, 1f)) }
                    }
                },
            )
            if (_uiState.value.boundStudentId != submittedStudentId || lastLoadedStudentId != submittedStudentId) {
                return@launch
            }
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isUploadingOnlineRecitation = false,
                            recitationUploadProgress = 1f,
                            recitationNotice = null,
                            onlineRecitationError = null,
                            recitationSuccessMessage = "تم رفع التسجيل الصوتي وتأكيد تسليمه من الخادم بنجاح. ستظهر الدرجة وملاحظة المدرس بعد المراجعة والاعتماد.",
                            activeRecitationAttempt = null,
                        )
                    }
                    refreshOnlineRecitations()
                    onConfirmed()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isUploadingOnlineRecitation = false,
                            recitationUploadProgress = 0f,
                            recitationNotice = null,
                            recitationSuccessMessage = null,
                            onlineRecitationError = error.message
                                ?: "تعذر رفع التسجيل الصوتي أو تأكيده من الخادم. تم الاحتفاظ بملفك محليًا؛ حاول الإرسال مرة أخرى.",
                        )
                    }
                },
            )
        }
    }

    fun dismissRecitationNotice() {
        _uiState.update {
            it.copy(
                recitationNotice = null,
                recitationSuccessMessage = null,
                onlineRecitationError = null,
            )
        }
    }

    fun clearRecitationSessionState() {
        _uiState.update {
            it.copy(
                isStartingOnlineRecitation = false,
                isUploadingOnlineRecitation = false,
                recitationUploadProgress = 0f,
                recitationNotice = null,
                recitationSuccessMessage = null,
                onlineRecitationError = null,
                activeRecitationAttempt = null,
            )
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

    /** Refreshes a thread already authorized for this verified student account. */
    private fun removeUnavailableStudentThread(threadId: String) {
        val notice = "المحادثة لم تعد متاحة لهذا الحساب. تحقق من أن ارتباطك بالمدرس ما زال نشطًا أو تواصل مع المدرس."
        _uiState.update { current ->
            val existing = (current.messageThreads as? ScreenUiState.Success)?.data.orEmpty()
            if (existing.none { it.id == threadId }) return@update current
            val remaining = existing.filterNot { it.id == threadId }
            current.copy(
                messageThreads = if (remaining.isEmpty()) {
                    ScreenUiState.Empty("المحادثة غير متاحة", notice)
                } else {
                    ScreenUiState.Success(remaining)
                },
                messagingBlockedNotice = notice,
                selectedMessageAttachment = null,
            )
        }
    }

    private var activeMessageRealtimeThreadId: String? = null
    private var messageRealtimeJob: Job? = null
    private var messageThreadRefreshJob: Job? = null
    private var messageThreadsRefreshJob: Job? = null

    private fun updateMessageThread(threadId: String, transform: (MessageThread) -> MessageThread) {
        _uiState.update { current ->
            val thread = (current.messageThreads as? ScreenUiState.Success)?.data
                ?.firstOrNull { it.id == threadId } ?: return@update current
            current.copy(messageThreads = mergeMessageThread(current.messageThreads, transform(thread)))
        }
    }

    /** Refreshes only the student contact directory while the messaging list is visible. */
    fun refreshMessageThreads() {
        val repo = repository as? SupabaseStudentRepository ?: return
        val expectedStudentId = repo.boundStudentId
        messageThreadsRefreshJob?.cancel()
        messageThreadsRefreshJob = viewModelScope.launch {
            val threads = repo.getMessageThreads()
            _uiState.update { current ->
                if (current.boundStudentId != expectedStudentId) current
                else current.copy(messageThreads = threads)
            }
        }
    }

    fun startMessageRealtime(threadId: String) {
        val repo = repository as? SupabaseStudentRepository ?: return
        if (threadId.isBlank() || !SupabaseClientProvider.isConfigured) return
        val thread = (_uiState.value.messageThreads as? ScreenUiState.Success)?.data
            ?.firstOrNull { it.id == threadId } ?: return
        if (!thread.allowStudentParticipation) return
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
        val repo = repository as? SupabaseStudentRepository ?: return
        messageThreadRefreshJob?.cancel()
        messageThreadRefreshJob = viewModelScope.launch {
            // Coalesce message and reaction notifications to reduce redundant reads.
            delay(100)
            repo.getMessageThread(threadId)
                .onSuccess { refreshed ->
                    if (refreshed == null) {
                        removeUnavailableStudentThread(threadId)
                    } else {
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
                .onFailure {
                    _uiState.update { current ->
                        if (current.messageThreads is ScreenUiState.Success &&
                            current.messageThreads.data.any { it.id == threadId }
                        ) current.copy(messagingBlockedNotice = "تعذر تحديث المحادثة. تحقق من الاتصال وحاول مرة أخرى.")
                        else current
                    }
                }
        }
    }

    fun toggleMessageReaction(threadId: String, messageId: String, reaction: String) {
        val repo = repository as? SupabaseStudentRepository ?: return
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
            // The Realtime event refreshes the active thread; avoid a duplicate thread fetch.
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
        val repo = repository as? SupabaseStudentRepository
        if (repo == null) {
            attemptSendMessage(draft)
            return
        }
        val authorizedThread = (_uiState.value.messageThreads as? ScreenUiState.Success)?.data
            ?.firstOrNull { it.id == threadId }
        if (authorizedThread?.allowStudentParticipation != true) {
            _uiState.update {
                it.copy(
                    selectedMessageAttachment = null,
                    messagingBlockedNotice = "المحادثة موقوفة حاليًا لأسباب تتعلق بالسلامة أو لأن ارتباطك بالمدرس لم يعد نشطًا.",
                )
            }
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
                    senderRole = "STUDENT",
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
                        // Re-check the server-side student link and safety status only after a rejected send.
                        val accessCheck = repo.getMessageThread(threadId)
                        if (accessCheck.isSuccess && accessCheck.getOrNull() == null) {
                            removeUnavailableStudentThread(threadId)
                        } else {
                            _uiState.update {
                                it.copy(messagingBlockedNotice = "تعذر إرسال الرسالة أو المرفق. تحقق من الاتصال وحاول مرة أخرى.")
                            }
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
        val repo = repository as? SupabaseStudentRepository ?: return
        viewModelScope.launch {
            repo.createSignedAttachmentUrl(storagePath).onSuccess { url ->
                _uiState.update { it.copy(attachmentUrlToOpen = url) }
            }.onFailure {
                _uiState.update { it.copy(messagingBlockedNotice = "تعذر فتح المرفق. قد يكون الرابط منتهيًا أو لا تملك صلاحية الوصول.") }
            }
        }
    }

    suspend fun resolveMessageAttachmentUrl(storagePath: String): String? {
        val repo = repository as? SupabaseStudentRepository ?: return null
        return repo.createSignedAttachmentUrl(storagePath).getOrNull()
    }

    fun clearAttachmentUrl() {
        _uiState.update { it.copy(attachmentUrlToOpen = null) }
    }

    fun reportMessageThread(threadId: String) {
        val repo = repository as? SupabaseStudentRepository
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
        val repo = repository as? SupabaseStudentRepository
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
                messagingBlockedNotice = "خدمة المراسلة المباشرة غير مفعلة بعد بالخلفية المعتمدة. لا يتم إرسال رسائل وهمية في هذه النسخة.",
            )
        }
    }

    fun saveStudentPersonalItem(item: StudentPersonalItem) {
        if (_uiState.value.isSavingPersonalItem) return
        val requestStudentId = _uiState.value.boundStudentId
        val sourceRepository = repository
        if (requestStudentId.isBlank() || sourceRepository.boundStudentId != requestStudentId) {
            _uiState.update { it.copy(personalItemNotice = "سجّل الدخول بحساب الطالب قبل الحفظ.") }
            return
        }
        if (item.title.isBlank()) {
            _uiState.update { it.copy(personalItemNotice = "اكتب عنوانًا قبل الحفظ.") }
            return
        }
        _uiState.update { it.copy(isSavingPersonalItem = true, personalItemNotice = null) }
        viewModelScope.launch {
            sourceRepository.saveStudentPersonalItem(item).fold(
                onSuccess = { saved ->
                    _uiState.update { state ->
                        if (state.boundStudentId != requestStudentId || lastLoadedStudentId != requestStudentId) {
                            return@update state
                        }
                        val current = (state.personalItems as? ScreenUiState.Success)?.data.orEmpty()
                        val updated = (current.filterNot { it.id == saved.id } + saved)
                            .sortedWith(compareBy<StudentPersonalItem> { it.isCompleted }.thenBy { it.dueAt ?: it.createdAt })
                        state.copy(
                            personalItems = ScreenUiState.Success(updated),
                            isSavingPersonalItem = false,
                            personalItemNotice = if (saved.isPendingSync) {
                                "تم حفظ العنصر على الجهاز، وسيُرسل تلقائيًا عند عودة الإنترنت."
                            } else {
                                "تم حفظ العنصر في جدولك."
                            },
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update { state ->
                        if (state.boundStudentId != requestStudentId || lastLoadedStudentId != requestStudentId) {
                            return@update state
                        }
                        state.copy(
                            isSavingPersonalItem = false,
                            personalItemNotice = error.message ?: "تعذر حفظ العنصر. تحقق من الاتصال وحاول مرة أخرى.",
                        )
                    }
                },
            )
        }
    }

    fun setStudentPersonalItemCompleted(itemId: String, completed: Boolean) {
        val requestStudentId = _uiState.value.boundStudentId
        val sourceRepository = repository
        if (itemId.isBlank() || requestStudentId.isBlank() ||
            sourceRepository.boundStudentId != requestStudentId
        ) return
        viewModelScope.launch {
            sourceRepository.setStudentPersonalItemCompleted(itemId, completed).fold(
                onSuccess = {
                    val queuedOffline = MadarNetworkMonitor.isOnline.value == false
                    _uiState.update { state ->
                        if (state.boundStudentId != requestStudentId || lastLoadedStudentId != requestStudentId) {
                            return@update state
                        }
                        val current = (state.personalItems as? ScreenUiState.Success)?.data.orEmpty()
                        state.copy(
                            personalItems = ScreenUiState.Success(
                                current.map {
                                    if (it.id == itemId) it.copy(
                                        isCompleted = completed,
                                        isPendingSync = it.isPendingSync || queuedOffline,
                                    ) else it
                                }.sortedWith(compareBy<StudentPersonalItem> { it.isCompleted }.thenBy { it.dueAt ?: it.createdAt }),
                            ),
                            personalItemNotice = if (queuedOffline) {
                                "تم حفظ تحديث المهمة على الجهاز، وسيُرسل تلقائيًا عند عودة الإنترنت."
                            } else null,
                        )
                    }
                },
                onFailure = {
                    _uiState.update { state ->
                        if (state.boundStudentId != requestStudentId || lastLoadedStudentId != requestStudentId) {
                            return@update state
                        }
                        state.copy(personalItemNotice = "تعذر تحديث العنصر. حدّث الصفحة وحاول مرة أخرى.")
                    }
                    if (lastLoadedStudentId == requestStudentId) refreshStudentPersonalItems()
                },
            )
        }
    }

    fun deleteStudentPersonalItem(itemId: String) {
        val requestStudentId = _uiState.value.boundStudentId
        val sourceRepository = repository
        if (itemId.isBlank() || requestStudentId.isBlank() ||
            sourceRepository.boundStudentId != requestStudentId
        ) return
        viewModelScope.launch {
            sourceRepository.deleteStudentPersonalItem(itemId).fold(
                onSuccess = {
                    val queuedOffline = MadarNetworkMonitor.isOnline.value == false
                    _uiState.update { state ->
                        if (state.boundStudentId != requestStudentId || lastLoadedStudentId != requestStudentId) {
                            return@update state
                        }
                        val current = (state.personalItems as? ScreenUiState.Success)?.data.orEmpty()
                        state.copy(
                            personalItems = ScreenUiState.Success(current.filterNot { it.id == itemId }),
                            personalItemNotice = if (queuedOffline) {
                                "تم حذف العنصر من هذا الجهاز، وسيُزامن الحذف عند عودة الإنترنت."
                            } else {
                                "تم حذف العنصر."
                            },
                        )
                    }
                },
                onFailure = {
                    _uiState.update { state ->
                        if (state.boundStudentId != requestStudentId || lastLoadedStudentId != requestStudentId) {
                            return@update state
                        }
                        state.copy(personalItemNotice = "تعذر حذف العنصر. حدّث الصفحة وحاول مرة أخرى.")
                    }
                    if (lastLoadedStudentId == requestStudentId) refreshStudentPersonalItems()
                },
            )
        }
    }

    fun refreshStudentPersonalItems() {
        val requestStudentId = _uiState.value.boundStudentId
        val sourceRepository = repository
        if (requestStudentId.isBlank() || sourceRepository.boundStudentId != requestStudentId) return
        viewModelScope.launch {
            val result = sourceRepository.getStudentPersonalItems()
            _uiState.update { state ->
                if (state.boundStudentId != requestStudentId || lastLoadedStudentId != requestStudentId) {
                    return@update state
                }
                state.copy(personalItems = result)
            }
        }
    }

    fun dismissPersonalItemNotice() {
        _uiState.update { it.copy(personalItemNotice = null) }
    }

    fun dismissMessagingNotice() {
        _uiState.update { it.copy(messagingBlockedNotice = null) }
    }
}


/**
 * Stable idempotency key for a student attempt. Re-selecting the same ordered files
 * after an app restart produces the same UUID; different content/order creates a
 * different id. This is an idempotency key, never an authentication credential.
 */
internal fun madarOnlineAssessmentAttemptId(
    targetId: String,
    attachments: List<MessageAttachment>,
    attemptSequence: Int = 0,
): String {
    require(targetId.isNotBlank()) { "الامتحان المحدد غير صالح." }
    require(attachments.isNotEmpty() && attachments.size <= 20) { "عدد ملفات التسليم غير صالح." }

    val digest = MessageDigest.getInstance("SHA-256")
    fun updatePart(bytes: ByteArray) {
        digest.update(ByteBuffer.allocate(4).putInt(bytes.size).array())
        digest.update(bytes)
    }

    updatePart("MADAR-ONLINE-ASSESSMENT-v1".toByteArray(Charsets.UTF_8))
    updatePart(targetId.toByteArray(Charsets.UTF_8))
    require(attemptSequence >= 0) { "رقم تسلسل المحاولة غير صالح." }
    updatePart(ByteBuffer.allocate(4).putInt(attemptSequence).array())
    updatePart(ByteBuffer.allocate(4).putInt(attachments.size).array())
    attachments.forEachIndexed { index, attachment ->
        require(attachment.isAllowed()) { "يوجد ملف غير مدعوم أو غير مكتمل." }
        updatePart(ByteBuffer.allocate(4).putInt(index + 1).array())
        updatePart(attachment.mimeType.lowercase().toByteArray(Charsets.UTF_8))
        updatePart(MessageDigest.getInstance("SHA-256").digest(attachment.content))
    }

    val uuidBytes = digest.digest().copyOfRange(0, 16)
    // RFC 9562 version 8 (custom SHA-256 name-based id) + RFC variant bits.
    uuidBytes[6] = ((uuidBytes[6].toInt() and 0x0f) or 0x80).toByte()
    uuidBytes[8] = ((uuidBytes[8].toInt() and 0x3f) or 0x80).toByte()
    val buffer = ByteBuffer.wrap(uuidBytes)
    return UUID(buffer.long, buffer.long).toString()
}
