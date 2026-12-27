package com.example.presentation.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.core.config.MadarCodeConfig
import com.example.data.SupabaseClientProvider
import com.example.data.repository.SupabaseAuthRepository
import com.example.data.repository.SupabaseParentRepository
import com.example.data.repository.SupabaseStudentRepository
import com.example.domain.model.AccountRole
import com.example.domain.model.ParentAccount
import com.example.domain.model.ScreenUiState
import com.example.domain.model.VerifiedAccountSession
import com.example.domain.repository.AuthContract
import com.example.domain.repository.ParentDataRepository
import com.example.domain.repository.StudentDataRepository
import com.example.domain.repository.UnconfiguredAuthContract
import com.example.domain.repository.UnconfiguredProductionRepository
import com.example.domain.repository.UnconfiguredStudentProductionRepository
import com.example.preview.MadarPreviewData
import com.example.preview.PreviewMadarRepository
import com.example.preview.PreviewStudentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class UiStateSimulation(val labelAr: String) {
    NONE("الوضع الطبيعي"),
    LOADING("حالة التحميل (Loading)"),
    EMPTY("حالة الفراغ (Empty)"),
    ERROR("حالة الخطأ (Error)"),
    NO_INTERNET("انقطاع الإنترنت (No Internet)"),
    NO_PERMISSION("نقص الصلاحيات (No Permission)"),
    DATA_UNAVAILABLE("بيانات غير متاحة (Unavailable)"),
    PARTIAL_DATA("بيانات جزئية (Partial Data)"),
}

data class AuthUiState(
    val identifier: String = "",
    val password: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val otpCode: String = "",
    val otpLength: Int? = MadarCodeConfig.OTP_LENGTH,
    val studentActivationCodeLength: Int? = MadarCodeConfig.STUDENT_ACTIVATION_CODE_LENGTH,
    val pendingVerificationEmail: String = "",
    val pendingStudentInviteCode: String = "",
    val pendingStudentRegistration: Boolean = false,
    val requiresPasswordSetup: Boolean = false,
    val otpVerified: Boolean = false,
    val isSubmitting: Boolean = false,
    val feedbackTitle: String? = null,
    val feedbackMessage: String? = null,
)

data class ParentSessionUiState(
    val isPreviewMode: Boolean = false,
    val isAuthenticatedOrPreview: Boolean = false,
    val isSessionReady: Boolean = true,
    val verifiedSession: VerifiedAccountSession? = null,
    val availableRoles: List<AccountRole> = emptyList(),
    val isDarkTheme: Boolean = false,
    val isRtl: Boolean = true,
    val selectedChildId: String? = null,
    val stateSimulation: UiStateSimulation = UiStateSimulation.NONE,
    val parentAccount: ScreenUiState<ParentAccount> = ScreenUiState.Loading,
) {
    val activeRole: AccountRole?
        get() = verifiedSession?.role

    val verifiedStudentId: String?
        get() = if (verifiedSession?.role == AccountRole.STUDENT) verifiedSession.boundStudentId else null
}

class ParentSessionViewModel(
    private val authContract: AuthContract = if (SupabaseClientProvider.isConfigured) {
        SupabaseAuthRepository()
    } else {
        UnconfiguredAuthContract()
    },
    initialPreviewMode: Boolean = false,
    initialPreviewRole: AccountRole = AccountRole.PARENT,
    initialPreviewStudentId: String = "child_ahmed",
) : ViewModel() {

    fun restoreSessionIfAvailable() {
        val repo = authContract as? SupabaseAuthRepository ?: return
        viewModelScope.launch {
            val restored = repo.restoreVerifiedSession()
            if (restored == null) {
                // Do not discard persisted student reminders while Auth is still unavailable offline.
                if (repo.isDefinitelySignedOut()) {
                    _sessionState.update { it.copy(isSessionReady = true) }
                }
                return@launch
            }
            val ctx = repo.fetchAccountContext()
            val roles = ctx?.availableRoles?.mapNotNull { r ->
                runCatching { AccountRole.valueOf(r.uppercase()) }.getOrNull()
            }.orEmpty()
            _sessionState.update {
                it.copy(
                    isPreviewMode = false,
                    isAuthenticatedOrPreview = true,
                    isSessionReady = true,
                    verifiedSession = restored,
                    availableRoles = roles,
                )
            }
            if (!restored.isPreviewMode) {
                launch { repo.registerCurrentFcmToken() }
            }
        }
    }

    fun switchVerifiedRole(targetRole: AccountRole) {
        val repo = authContract as? SupabaseAuthRepository ?: return
        if (targetRole !in _sessionState.value.availableRoles) return
        viewModelScope.launch {
            val result = repo.switchActiveRole(targetRole)
            if (result is ScreenUiState.Success) {
                _sessionState.update {
                    it.copy(
                        verifiedSession = result.data,
                        selectedChildId = if (targetRole == AccountRole.STUDENT) null else it.selectedChildId,
                    )
                }
            }
        }
    }

    private fun buildInitialSession(
        previewMode: Boolean,
        role: AccountRole,
        studentId: String,
    ): VerifiedAccountSession? {
        if (!previewMode) return null
        return when (role) {
            AccountRole.PARENT -> VerifiedAccountSession(
                userId = MadarPreviewData.parentAccount.id,
                role = AccountRole.PARENT,
                fullName = MadarPreviewData.parentAccount.fullName,
                identifier = MadarPreviewData.parentAccount.email,
                boundStudentId = null,
                isPreviewMode = true,
            )
            AccountRole.STUDENT -> {
                val student = MadarPreviewData.studentProfiles[studentId]
                VerifiedAccountSession(
                    userId = "student_session_$studentId",
                    role = AccountRole.STUDENT,
                    fullName = student?.fullName ?: "طالب مدار",
                    identifier = student?.email ?: studentId,
                    boundStudentId = studentId,
                    isPreviewMode = true,
                )
            }
        }
    }

    private val _sessionState = MutableStateFlow(
        ParentSessionUiState(
            isPreviewMode = initialPreviewMode,
            isAuthenticatedOrPreview = initialPreviewMode,
            isSessionReady = initialPreviewMode || authContract !is SupabaseAuthRepository,
            verifiedSession = buildInitialSession(initialPreviewMode, initialPreviewRole, initialPreviewStudentId),
        ),
    )
    val sessionState: StateFlow<ParentSessionUiState> = _sessionState.asStateFlow()

    private val _authState = MutableStateFlow(AuthUiState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    init {
        if (!initialPreviewMode && authContract is SupabaseAuthRepository) {
            restoreSessionIfAvailable()
            viewModelScope.launch {
                var lastImportVersion = SupabaseClientProvider.authSessionImportVersion.value
                SupabaseClientProvider.authSessionImportVersion.collect { version ->
                    if (version != lastImportVersion) {
                        lastImportVersion = version
                        restoreSessionIfAvailable()
                    }
                }
            }
        }
    }

    fun enterPreviewMode() {
        if (!BuildConfig.DEBUG) return
        _sessionState.update {
            it.copy(
                isPreviewMode = true,
                isAuthenticatedOrPreview = true,
                isSessionReady = true,
                verifiedSession = VerifiedAccountSession(
                    userId = MadarPreviewData.parentAccount.id,
                    role = AccountRole.PARENT,
                    fullName = MadarPreviewData.parentAccount.fullName,
                    identifier = MadarPreviewData.parentAccount.email,
                    boundStudentId = null,
                    isPreviewMode = true,
                ),
            )
        }
    }

    fun enterStudentPreviewMode(studentId: String = "child_ahmed") {
        if (!BuildConfig.DEBUG) return
        val profile = MadarPreviewData.studentProfiles[studentId]
        _sessionState.update {
            it.copy(
                isPreviewMode = true,
                isAuthenticatedOrPreview = true,
                isSessionReady = true,
                selectedChildId = null,
                verifiedSession = VerifiedAccountSession(
                    userId = "student_session_$studentId",
                    role = AccountRole.STUDENT,
                    fullName = profile?.fullName ?: "طالب مدار",
                    identifier = profile?.email ?: studentId,
                    boundStudentId = studentId,
                    isPreviewMode = true,
                ),
            )
        }
    }

    fun enterProductionUnconnectedMode() {
        _sessionState.update {
            it.copy(
                isPreviewMode = false,
                isAuthenticatedOrPreview = true,
                isSessionReady = true,
                verifiedSession = VerifiedAccountSession(
                    userId = "unconfigured_parent",
                    role = AccountRole.PARENT,
                    fullName = "ولي الأمر",
                    identifier = "",
                    boundStudentId = null,
                    isPreviewMode = false,
                ),
            )
        }
    }

    fun enterStudentProductionUnconnectedMode(studentId: String = "child_ahmed") {
        _sessionState.update {
            it.copy(
                isPreviewMode = false,
                isAuthenticatedOrPreview = true,
                isSessionReady = true,
                selectedChildId = null,
                verifiedSession = VerifiedAccountSession(
                    userId = "unconfigured_student_$studentId",
                    role = AccountRole.STUDENT,
                    fullName = "حساب الطالب",
                    identifier = "",
                    boundStudentId = studentId,
                    isPreviewMode = false,
                ),
            )
        }
    }

    /**
     * Toggles Preview vs Unconnected Production ONLY within the currently verified role & identity.
     * Never changes role or studentId.
     */
    fun togglePreviewModeWithinVerifiedRole(enablePreview: Boolean) {
        val current = _sessionState.value.verifiedSession ?: return
        when (current.role) {
            AccountRole.PARENT -> {
                if (enablePreview) enterPreviewMode() else enterProductionUnconnectedMode()
            }
            AccountRole.STUDENT -> {
                val sid = current.boundStudentId ?: return
                if (enablePreview) enterStudentPreviewMode(sid) else enterStudentProductionUnconnectedMode(sid)
            }
        }
    }

    fun deleteAccount(onResult: (String?) -> Unit) {
        if (_sessionState.value.isPreviewMode) {
            onResult("لا يمكن حذف حساب من وضع المعاينة التجريبية.")
            return
        }
        val repo = authContract as? SupabaseAuthRepository
        if (repo == null) {
            onResult("خدمة حذف الحساب غير متاحة في هذا الوضع.")
            return
        }
        viewModelScope.launch {
            repo.deleteCurrentAccount()
                .onSuccess { onResult(null) }
                .onFailure { error -> onResult(error.message ?: "تعذر حذف الحساب الآن. حاول مرة أخرى.") }
        }
    }
    fun signOutToWelcome() {
        val repo = authContract as? SupabaseAuthRepository
        if (repo != null) {
            viewModelScope.launch { repo.signOut() }
        }
        _sessionState.update {
            it.copy(
                isPreviewMode = false,
                isAuthenticatedOrPreview = false,
                isSessionReady = true,
                verifiedSession = null,
                availableRoles = emptyList(),
                selectedChildId = null,
                stateSimulation = UiStateSimulation.NONE,
            )
        }
        _authState.value = AuthUiState()
    }

    fun selectChild(childId: String) {
        // Only parent sessions may switch across children; student sessions remain locked to verifiedStudentId
        if (_sessionState.value.activeRole == AccountRole.STUDENT) return
        _sessionState.update { it.copy(selectedChildId = childId) }
    }

    fun toggleDarkTheme(enabled: Boolean) {
        _sessionState.update { it.copy(isDarkTheme = enabled) }
    }

    fun toggleRtl(enabled: Boolean) {
        _sessionState.update { it.copy(isRtl = enabled) }
    }

    fun setStateSimulation(simulation: UiStateSimulation) {
        _sessionState.update { it.copy(stateSimulation = simulation) }
    }

    fun updateAuthField(
        identifier: String? = null,
        password: String? = null,
        fullName: String? = null,
        email: String? = null,
        phone: String? = null,
        otpCode: String? = null,
    ) {
        _authState.update {
            it.copy(
                identifier = identifier ?: it.identifier,
                password = password ?: it.password,
                fullName = fullName ?: it.fullName,
                email = email ?: it.email,
                phone = phone ?: it.phone,
                otpCode = otpCode ?: it.otpCode,
                feedbackTitle = null,
                feedbackMessage = null,
            )
        }
    }

    fun submitSignIn() {
        val current = _authState.value
        if (current.isSubmitting) return
        if (current.identifier.isBlank() || current.password.isBlank()) {
            _authState.update {
                it.copy(
                    feedbackTitle = "بيانات ناقصة",
                    feedbackMessage = "يرجى إدخال البريد الإلكتروني أو رقم الجوال وكلمة المرور.",
                )
            }
            return
        }
        viewModelScope.launch {
            _authState.update { it.copy(isSubmitting = true, feedbackTitle = null, feedbackMessage = null) }
            when (val result = authContract.signIn(current.identifier, current.password)) {
                is ScreenUiState.Success -> {
                    _sessionState.update {
                        it.copy(
                            isPreviewMode = result.data.isPreviewMode,
                            isAuthenticatedOrPreview = true,
                            isSessionReady = true,
                            verifiedSession = VerifiedAccountSession(
                                userId = result.data.id,
                                role = AccountRole.PARENT,
                                fullName = result.data.fullName,
                                identifier = result.data.email,
                                boundStudentId = null,
                                isPreviewMode = result.data.isPreviewMode,
                            ),
                        )
                    }
                    _authState.update {
                        it.copy(
                            password = "",
                            isSubmitting = false,
                            feedbackTitle = null,
                            feedbackMessage = null,
                        )
                    }
                    if (!result.data.isPreviewMode) {
                        (authContract as? SupabaseAuthRepository)?.let { repo ->
                            launch { repo.registerCurrentFcmToken() }
                        }
                    }
                }
                is ScreenUiState.NoInternet -> {
                    _authState.update {
                        it.copy(
                            isSubmitting = false,
                            feedbackTitle = "لا يوجد اتصال بالإنترنت",
                            feedbackMessage = result.description,
                        )
                    }
                }
                is ScreenUiState.NoPermission -> {
                    _authState.update {
                        it.copy(
                            isSubmitting = false,
                            feedbackTitle = result.permissionName,
                            feedbackMessage = result.description,
                        )
                    }
                }
                is ScreenUiState.Empty -> {
                    _authState.update {
                        it.copy(
                            isSubmitting = false,
                            feedbackTitle = result.title,
                            feedbackMessage = result.description,
                        )
                    }
                }
                is ScreenUiState.DataUnavailable -> {
                    _authState.update {
                        it.copy(
                            isSubmitting = false,
                            feedbackTitle = result.title,
                            feedbackMessage = result.description,
                        )
                    }
                }
                is ScreenUiState.Error -> {
                    _authState.update {
                        it.copy(
                            isSubmitting = false,
                            feedbackTitle = result.title,
                            feedbackMessage = result.description,
                        )
                    }
                }
                ScreenUiState.Loading -> {
                    _authState.update {
                        it.copy(
                            isSubmitting = false,
                            feedbackTitle = "تعذر تسجيل الدخول",
                            feedbackMessage = "يرجى المحاولة مرة أخرى.",
                        )
                    }
                }
            }
        }
    }

    fun requestLoginOtp(onOtpRequested: () -> Unit = {}) {
        val email = _authState.value.identifier.trim().lowercase()
        if (email.isBlank() || !email.contains("@")) {
            _authState.update {
                it.copy(
                    feedbackTitle = "أدخل البريد الإلكتروني",
                    feedbackMessage = "أدخل البريد الإلكتروني المسجل بالحساب لإرسال رمز الدخول.",
                )
            }
            return
        }
        _authState.update {
            it.copy(
                identifier = email,
                password = "",
                otpCode = "",
                pendingVerificationEmail = email,
                requiresPasswordSetup = false,
                pendingStudentRegistration = false,
                otpVerified = false,
                isSubmitting = true,
                feedbackTitle = null,
                feedbackMessage = null,
            )
        }
        onOtpRequested()
        viewModelScope.launch {
            when (val result = authContract.requestLoginOtp(email)) {
                is ScreenUiState.Success -> _authState.update {
                    it.copy(isSubmitting = false, feedbackTitle = "تم طلب رمز الدخول", feedbackMessage = result.data)
                }
                is ScreenUiState.DataUnavailable -> _authState.update {
                    it.copy(isSubmitting = false, feedbackTitle = result.title, feedbackMessage = result.description)
                }
                is ScreenUiState.Error -> _authState.update {
                    it.copy(isSubmitting = false, feedbackTitle = result.title, feedbackMessage = result.description)
                }
                else -> _authState.update {
                    it.copy(isSubmitting = false, feedbackTitle = "تعذر إرسال الرمز", feedbackMessage = "تحقق من البريد الإلكتروني واتصال الإنترنت ثم حاول مرة أخرى.")
                }
            }
        }
    }

    fun submitStudentSignIn() {
        val current = _authState.value
        if (current.isSubmitting) return
        if (current.identifier.isBlank() || current.password.isBlank()) {
            _authState.update {
                it.copy(
                    feedbackTitle = "بيانات ناقصة",
                    feedbackMessage = "يرجى إدخال رمز الطالب أو بريده الإلكتروني وكلمة المرور.",
                )
            }
            return
        }
        viewModelScope.launch {
            _authState.update { it.copy(isSubmitting = true, feedbackTitle = null, feedbackMessage = null) }
            when (val result = authContract.signInStudent(current.identifier, current.password)) {
                is ScreenUiState.Success -> {
                    val session = result.data
                    if (session.role == AccountRole.STUDENT && !session.boundStudentId.isNullOrBlank()) {
                        _sessionState.update {
                            it.copy(
                                isPreviewMode = session.isPreviewMode,
                                isAuthenticatedOrPreview = true,
                                isSessionReady = true,
                                selectedChildId = null,
                                verifiedSession = session,
                            )
                        }
                        _authState.update {
                            it.copy(
                                password = "",
                                isSubmitting = false,
                                feedbackTitle = null,
                                feedbackMessage = null,
                            )
                        }
                        if (!session.isPreviewMode) {
                            (authContract as? SupabaseAuthRepository)?.let { repo ->
                                launch { repo.registerCurrentFcmToken() }
                            }
                        }
                    } else {
                        _authState.update {
                            it.copy(
                                isSubmitting = false,
                                feedbackTitle = "تعذر التحقق من هوية الطالب",
                                feedbackMessage = "الحساب المُرجع لا يحمل صلاحية طالب صالحة ومرتبطة برقم طالب.",
                            )
                        }
                    }
                }
                is ScreenUiState.NoInternet -> {
                    _authState.update {
                        it.copy(
                            isSubmitting = false,
                            feedbackTitle = "لا يوجد اتصال بالإنترنت",
                            feedbackMessage = result.description,
                        )
                    }
                }
                is ScreenUiState.NoPermission -> {
                    _authState.update {
                        it.copy(
                            isSubmitting = false,
                            feedbackTitle = result.permissionName,
                            feedbackMessage = result.description,
                        )
                    }
                }
                is ScreenUiState.Empty -> {
                    _authState.update {
                        it.copy(
                            isSubmitting = false,
                            feedbackTitle = result.title,
                            feedbackMessage = result.description,
                        )
                    }
                }
                is ScreenUiState.DataUnavailable -> {
                    _authState.update {
                        it.copy(
                            isSubmitting = false,
                            feedbackTitle = result.title,
                            feedbackMessage = result.description,
                        )
                    }
                }
                is ScreenUiState.Error -> {
                    _authState.update {
                        it.copy(
                            isSubmitting = false,
                            feedbackTitle = result.title,
                            feedbackMessage = result.description,
                        )
                    }
                }
                ScreenUiState.Loading -> {
                    _authState.update {
                        it.copy(
                            isSubmitting = false,
                            feedbackTitle = "تعذر تسجيل الدخول",
                            feedbackMessage = "يرجى المحاولة مرة أخرى.",
                        )
                    }
                }
            }
        }
    }

    fun submitStudentRegistration(
        email: String,
        password: String,
        inviteCode: String,
        onRegistrationComplete: () -> Unit = {},
    ) {
        val cleanEmail = email.trim().lowercase()
        val cleanCode = inviteCode.filter { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '-' }.uppercase()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@") || password.length < 8 || cleanCode.count { it in 'A'..'Z' || it in '0'..'9' } < MadarCodeConfig.INVITE_CODE_MIN_LENGTH) {
            _authState.update {
                it.copy(
                    feedbackTitle = "تحقق من بيانات الطالب",
                    feedbackMessage = "أدخل بريدًا إلكترونيًا صحيحًا، وكلمة مرور لا تقل عن 8 أحرف، وكود الدعوة كاملًا.",
                )
            }
            return
        }
        if (_authState.value.isSubmitting) return
        viewModelScope.launch {
            _authState.update { it.copy(isSubmitting = true, feedbackTitle = null, feedbackMessage = null) }
            when (val result = authContract.registerStudentWithInvite(cleanEmail, password, cleanCode)) {
                is ScreenUiState.Success -> {
                    _authState.update {
                        it.copy(
                            identifier = cleanEmail,
                            email = cleanEmail,
                            password = "",
                            otpCode = "",
                            pendingVerificationEmail = cleanEmail,
                            pendingStudentInviteCode = cleanCode,
                            pendingStudentRegistration = true,
                            requiresPasswordSetup = false,
                            otpVerified = false,
                            isSubmitting = false,
                            feedbackTitle = "الحساب بانتظار تأكيد البريد",
                            feedbackMessage = "أرسلنا رمز تحقق إلى بريد الطالب. لن يتم ربط الابن أو استهلاك كود الدعوة قبل إدخال الرمز الصحيح.",
                        )
                    }
                    onRegistrationComplete()
                }
                is ScreenUiState.Error -> _authState.update {
                    it.copy(isSubmitting = false, feedbackTitle = result.title, feedbackMessage = result.description)
                }
                is ScreenUiState.DataUnavailable -> _authState.update {
                    it.copy(isSubmitting = false, feedbackTitle = result.title, feedbackMessage = result.description)
                }
                else -> _authState.update {
                    it.copy(
                        isSubmitting = false,
                        feedbackTitle = "تعذر إنشاء حساب الطالب",
                        feedbackMessage = "لم يتم تأكيد إنشاء الحساب. تحقق من الكود والبريد وحاول مرة أخرى.",
                    )
                }
            }
        }
    }

    fun submitRegister(onRegistrationReady: () -> Unit = {}) {
        val current = _authState.value
        if (current.isSubmitting) return
        val normalizedEmail = current.email.trim().lowercase()
        if (current.fullName.isBlank() || normalizedEmail.isBlank() || current.password.length < 8) {
            _authState.update {
                it.copy(
                    feedbackTitle = "تحقق من المدخلات",
                    feedbackMessage = "يرجى إدخال الاسم الكامل، البريد الإلكتروني، وكلمة مرور لا تقل عن 8 أحرف.",
                )
            }
            return
        }
        viewModelScope.launch {
            _authState.update { it.copy(isSubmitting = true) }
            val result = authContract.registerParent(
                current.fullName,
                normalizedEmail,
                current.phone,
                current.password,
            )
            // DataUnavailable is used by the repository only for the accepted, pending-verification
            // signup result. Do not treat configuration or network errors as a successful signup.
            val isRegistrationAccepted = when (result) {
                is ScreenUiState.Success -> true
                is ScreenUiState.DataUnavailable -> result.title.startsWith("تم إنشاء الحساب")
                else -> false
            }
            val msg = when (result) {
                is ScreenUiState.DataUnavailable -> result.title to result.description
                is ScreenUiState.Error -> result.title to result.description
                else -> "تم إنشاء الحساب" to "تم إنشاء الحساب بنجاح. أرسلنا رمز التحقق إلى بريدك."
            }
            _authState.update {
                it.copy(
                    isSubmitting = false,
                    password = if (isRegistrationAccepted) "" else it.password,
                    otpCode = if (isRegistrationAccepted) "" else it.otpCode,
                    requiresPasswordSetup = if (isRegistrationAccepted) false else it.requiresPasswordSetup,
                    pendingStudentRegistration = if (isRegistrationAccepted) false else it.pendingStudentRegistration,
                    otpVerified = if (isRegistrationAccepted) false else it.otpVerified,
                    pendingVerificationEmail = if (isRegistrationAccepted) normalizedEmail else it.pendingVerificationEmail,
                    feedbackTitle = msg.first,
                    feedbackMessage = msg.second,
                )
            }
            // Move directly to verification after the backend confirms account creation.
            // The verification screen exposes resend and password-recovery actions.
            if (isRegistrationAccepted) onRegistrationReady()
        }
    }

    fun submitRecoverAccount(onOtpRequested: () -> Unit = {}) {
        val email = _authState.value.identifier.trim().lowercase()
        if (email.isBlank() || !email.contains("@")) {
            _authState.update {
                it.copy(
                    feedbackTitle = "أدخل البريد الإلكتروني",
                    feedbackMessage = "أدخل البريد المسجل بالحساب لإرسال رمز استعادة كلمة المرور.",
                )
            }
            return
        }

        _authState.update {
            it.copy(
                identifier = email,
                password = "",
                otpCode = "",
                pendingVerificationEmail = email,
                requiresPasswordSetup = true,
                otpVerified = false,
                isSubmitting = true,
                feedbackTitle = null,
                feedbackMessage = null,
            )
        }
        viewModelScope.launch {
            when (val result = authContract.resendOtpCode(email)) {
                is ScreenUiState.Success -> {
                    _authState.update {
                        it.copy(
                            isSubmitting = false,
                            feedbackTitle = "تم إرسال رمز الاستعادة",
                            feedbackMessage = "أدخل رمز التحقق المرسل إلى $email، ثم اختر كلمة مرور جديدة لا تقل عن 8 أحرف.",
                        )
                    }
                    onOtpRequested()
                }
                is ScreenUiState.Error -> _authState.update {
                    it.copy(
                        isSubmitting = false,
                        feedbackTitle = result.title,
                        feedbackMessage = result.description,
                    )
                }
                is ScreenUiState.DataUnavailable -> _authState.update {
                    it.copy(
                        isSubmitting = false,
                        feedbackTitle = result.title,
                        feedbackMessage = result.description,
                    )
                }
                else -> _authState.update {
                    it.copy(
                        isSubmitting = false,
                        feedbackTitle = "تعذر إرسال رمز الاستعادة",
                        feedbackMessage = "تعذر إرسال الرمز الآن. تحقق من البريد وحاول مرة أخرى.",
                    )
                }
            }
        }
    }

    fun clearFeedback() {
        _authState.update { it.copy(feedbackTitle = null, feedbackMessage = null) }
    }

    fun submitVerifyCode(onStudentRegistrationComplete: () -> Unit = {}) {
        val current = _authState.value
        if (current.isSubmitting) return
        val targetEmail = current.pendingVerificationEmail.ifBlank {
            current.email.trim().ifBlank { current.identifier.trim() }.lowercase()
        }
        val requiredMinLength = current.otpLength?.coerceIn(
            MadarCodeConfig.OTP_FIXED_MIN_LENGTH,
            MadarCodeConfig.OTP_MAX_LENGTH,
        ) ?: MadarCodeConfig.OTP_MIN_LENGTH
        val maxAllowedLength = current.otpLength?.coerceIn(
            MadarCodeConfig.OTP_FIXED_MIN_LENGTH,
            MadarCodeConfig.OTP_MAX_LENGTH,
        ) ?: MadarCodeConfig.OTP_MAX_LENGTH
        if (targetEmail.isBlank() || (!current.otpVerified && current.otpCode.length !in requiredMinLength..maxAllowedLength)) {
            _authState.update {
                it.copy(
                    feedbackTitle = "بيانات غير مكتملة",
                    feedbackMessage = "يرجى التأكد من البريد وإدخال رمز التحقق كاملاً.",
                )
            }
            return
        }
        if (current.requiresPasswordSetup && current.password.length < 8) {
            _authState.update {
                it.copy(
                    feedbackTitle = "أنشئ كلمة مرور جديدة",
                    feedbackMessage = "بعد التحقق من البريد، أدخل كلمة مرور جديدة لا تقل عن 8 أحرف.",
                )
            }
            return
        }

        viewModelScope.launch {
            _authState.update { it.copy(isSubmitting = true, feedbackTitle = null, feedbackMessage = null) }
            val verification = if (current.otpVerified) ScreenUiState.Success(true)
                else authContract.verifyOtpCode(targetEmail, current.otpCode)

            when (verification) {
                is ScreenUiState.Success -> {
                    if (current.pendingStudentRegistration) {
                        when (
                            val completion = authContract.completeStudentRegistrationWithInvite(
                                targetEmail,
                                current.pendingStudentInviteCode,
                            )
                        ) {
                            is ScreenUiState.Success -> {
                                _sessionState.update {
                                    it.copy(
                                        isPreviewMode = false,
                                        isAuthenticatedOrPreview = true,
                                        isSessionReady = true,
                                        selectedChildId = null,
                                        verifiedSession = completion.data,
                                        availableRoles = listOf(AccountRole.STUDENT),
                                    )
                                }
                                _authState.update {
                                    it.copy(
                                        isSubmitting = false,
                                        pendingStudentRegistration = false,
                                        pendingStudentInviteCode = "",
                                        pendingVerificationEmail = "",
                                        otpVerified = false,
                                        feedbackTitle = "تم التحقق وربط حساب الطالب",
                                        feedbackMessage = "تم تأكيد البريد وربط الحساب بالابن بنجاح.",
                                    )
                                }
                                (authContract as? SupabaseAuthRepository)?.let { repo ->
                                    launch { repo.registerCurrentFcmToken() }
                                }
                                onStudentRegistrationComplete()
                            }
                            is ScreenUiState.DataUnavailable -> _authState.update {
                                it.copy(isSubmitting = false, otpVerified = true, feedbackTitle = completion.title, feedbackMessage = completion.description)
                            }
                            is ScreenUiState.Error -> _authState.update {
                                it.copy(isSubmitting = false, otpVerified = true, feedbackTitle = completion.title, feedbackMessage = completion.description)
                            }
                            else -> _authState.update {
                                it.copy(
                                    isSubmitting = false,
                                    otpVerified = true,
                                    feedbackTitle = "تم تأكيد البريد",
                                    feedbackMessage = "تعذر إكمال ربط الطالب الآن. أعد المحاولة دون طلب رمز جديد.",
                                )
                            }
                        }
                    } else {
                        val passwordResult = if (current.password.length >= 8) {
                            authContract.setPasswordForCurrentUser(current.password)
                        } else ScreenUiState.Success(Unit)

                        when (passwordResult) {
                            is ScreenUiState.Success -> {
                                _authState.update {
                                    it.copy(
                                        isSubmitting = false,
                                        otpVerified = false,
                                        requiresPasswordSetup = false,
                                        feedbackTitle = "تم التحقق بنجاح",
                                        feedbackMessage = "تم تأكيد البريد وحفظ كلمة المرور. جارٍ فتح حسابك.",
                                    )
                                }
                                restoreSessionIfAvailable()
                            }
                            is ScreenUiState.DataUnavailable -> _authState.update {
                                it.copy(
                                    isSubmitting = false,
                                    otpVerified = true,
                                    requiresPasswordSetup = true,
                                    feedbackTitle = passwordResult.title,
                                    feedbackMessage = passwordResult.description,
                                )
                            }
                            is ScreenUiState.Error -> _authState.update {
                                it.copy(
                                    isSubmitting = false,
                                    otpVerified = true,
                                    requiresPasswordSetup = true,
                                    feedbackTitle = passwordResult.title,
                                    feedbackMessage = passwordResult.description,
                                )
                            }
                            else -> _authState.update {
                                it.copy(
                                    isSubmitting = false,
                                    otpVerified = true,
                                    requiresPasswordSetup = true,
                                    feedbackTitle = "تم التحقق من البريد",
                                    feedbackMessage = "أدخل كلمة مرور جديدة ثم اضغط حفظ كلمة المرور.",
                                )
                            }
                        }
                    }
                }
                is ScreenUiState.NoInternet -> _authState.update {
                    it.copy(
                        isSubmitting = false,
                        feedbackTitle = "لا يوجد اتصال بالإنترنت",
                        feedbackMessage = "تحقق من اتصالك بالشبكة ثم أعد المحاولة.",
                    )
                }
                is ScreenUiState.DataUnavailable -> _authState.update {
                    it.copy(isSubmitting = false, feedbackTitle = verification.title, feedbackMessage = verification.description)
                }
                is ScreenUiState.Error -> _authState.update {
                    it.copy(isSubmitting = false, feedbackTitle = verification.title, feedbackMessage = verification.description)
                }
                else -> _authState.update {
                    it.copy(
                        isSubmitting = false,
                        feedbackTitle = "تعذر التحقق",
                        feedbackMessage = MadarCodeConfig.DEFAULT_OTP_ERROR_MESSAGE,
                    )
                }
            }
        }
    }

    fun resendOtpCode() {
        val current = _authState.value
        val targetEmail = current.pendingVerificationEmail.ifBlank {
            current.email.trim().ifBlank { current.identifier.trim() }.lowercase()
        }
        if (targetEmail.isBlank() || current.isSubmitting) return
        viewModelScope.launch {
            _authState.update { it.copy(isSubmitting = true) }
            val result = if (current.pendingStudentRegistration) {
                authContract.resendStudentSignupOtpCode(targetEmail)
            } else {
                authContract.resendOtpCode(targetEmail)
            }
            val msg = when (result) {
                is ScreenUiState.Success -> "تمت محاولة إعادة الإرسال" to result.data
                is ScreenUiState.DataUnavailable -> result.title to result.description
                is ScreenUiState.Error -> result.title to result.description
                else -> "إعادة إرسال الرمز" to "تحقق من بريدك الإلكتروني بعد قليل."
            }
            _authState.update {
                it.copy(
                    isSubmitting = false,
                    pendingVerificationEmail = targetEmail,
                    feedbackTitle = msg.first,
                    feedbackMessage = msg.second,
                )
            }
        }
    }

    /**
     * Changes the password for the currently authenticated parent or student.
     * Supabase Auth validates the current session and applies the configured reauthentication policy.
     */
    fun changePassword(
        currentPassword: String,
        newPassword: String,
        onResult: (String?) -> Unit,
    ) {
        if (_sessionState.value.isPreviewMode) {
            onResult("تغيير كلمة المرور غير متاح في وضع المعاينة.")
            return
        }
        if (currentPassword.isBlank()) {
            onResult("أدخل كلمة المرور الحالية.")
            return
        }
        if (newPassword.length < 8) {
            onResult("يجب أن تتكون كلمة المرور من 8 أحرف على الأقل.")
            return
        }
        if (currentPassword == newPassword) {
            onResult("اختر كلمة مرور جديدة مختلفة عن الحالية.")
            return
        }
        viewModelScope.launch {
            val result = authContract.changePasswordForCurrentUser(currentPassword, newPassword)
            onResult(
                when (result) {
                    is ScreenUiState.Success -> null
                    is ScreenUiState.Error -> result.description
                    is ScreenUiState.DataUnavailable -> result.description
                    is ScreenUiState.NoInternet -> result.description
                    is ScreenUiState.NoPermission -> result.description
                    else -> "تعذر تحديث كلمة المرور. تحقق من كلمة المرور الحالية وحاول مرة أخرى."
                },
            )
        }
    }

    fun clearAuthFeedback() {
        _authState.update { it.copy(feedbackTitle = null, feedbackMessage = null) }
    }
}

fun resolveRepository(isPreviewMode: Boolean): ParentDataRepository = when {
    isPreviewMode -> PreviewMadarRepository()
    SupabaseClientProvider.isConfigured -> SupabaseParentRepository()
    else -> UnconfiguredProductionRepository()
}

fun resolveStudentRepository(isPreviewMode: Boolean, boundStudentId: String): StudentDataRepository = when {
    isPreviewMode && boundStudentId.isNotBlank() -> PreviewStudentRepository(boundStudentId)
    SupabaseClientProvider.isConfigured && boundStudentId.isNotBlank() -> SupabaseStudentRepository(boundStudentId)
    else -> UnconfiguredStudentProductionRepository(boundStudentId)
}
