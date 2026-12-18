package com.example.data.repository

import android.util.Log
import com.example.data.SupabaseClientProvider
import com.example.data.cachedRemoteSnapshot
import com.example.data.remote.AccountContextDto
import com.example.data.remote.MadarErrorMapper
import com.example.data.remote.ParentProfileDto
import com.example.data.remote.SignupResponseDto
import com.example.domain.model.AccountRole
import com.example.domain.model.ParentAccount
import com.example.domain.model.ScreenUiState
import com.example.domain.model.VerifiedAccountSession
import com.example.domain.repository.AuthContract
import com.google.firebase.messaging.FirebaseMessaging
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.coroutines.resume
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

@Serializable
private data class FcmTokenRegistrationResultDto(
    @SerialName("token_id") val tokenId: String,
    val platform: String,
    @SerialName("is_active") val isActive: Boolean,
    @SerialName("last_seen_at") val lastSeenAt: String? = null,
)

class SupabaseAuthRepository : AuthContract {

    private companion object {
        const val TAG = "MadarFamilyFCM"
    }

    private fun notConfiguredState(): ScreenUiState.DataUnavailable = ScreenUiState.DataUnavailable(
        title = "إعدادات Supabase غير مكتملة",
        description = "يرجى ضبط SUPABASE_URL و SUPABASE_ANON_KEY للاتصال بالخادم.",
    )

    suspend fun restoreVerifiedSession(): VerifiedAccountSession? {
        if (!SupabaseClientProvider.isConfigured) return null
        return runCatching {
            val client = SupabaseClientProvider.client
            val initialization = runCatching { client.auth.awaitInitialization() }
            if (initialization.isFailure &&
                !com.example.data.MadarOfflineCache.isConnectivityFailure(initialization.exceptionOrNull()!!)
            ) {
                throw initialization.exceptionOrNull()!!
            }
            val user = client.auth.currentUserOrNull() ?: return null
            // The account context is server-verified on first use and encrypted locally.
            // When the network is unavailable, reuse it only for this same Supabase Auth user.
            val ctx = fetchAccountContext() ?: return null
            mapContextToSession(ctx, user.email ?: "")
        }.getOrNull()
    }

    /**
     * Returns true only when Supabase Auth initialization completed and no user session exists.
     * A failed initialization is treated as unknown so offline launches do not erase local reminders.
     */
    suspend fun isDefinitelySignedOut(): Boolean {
        if (!SupabaseClientProvider.isConfigured) return true
        val client = SupabaseClientProvider.client
        val initialized = runCatching { client.auth.awaitInitialization() }
        if (initialized.isFailure) return false
        return client.auth.currentUserOrNull() == null
    }

    suspend fun fetchAccountContext(): AccountContextDto? {
        if (!SupabaseClientProvider.isConfigured) return null
        val client = SupabaseClientProvider.client
        val snapshot = cachedRemoteSnapshot(
            role = "ACCOUNT",
            cacheKey = "verified_account_context",
            // Keep the last server-verified role locally for up to a week so an already
            // signed-in family can open the app offline; online launch still refreshes it.
            maxAgeMillis = 7L * 24L * 60L * 60L * 1000L,
        ) {
            client.postgrest
                .rpc("get_my_madar_account_context")
                .decodeList<AccountContextDto>()
        }
        return snapshot.value.firstOrNull()
    }

    suspend fun switchActiveRole(targetRole: AccountRole): ScreenUiState<VerifiedAccountSession> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val client = SupabaseClientProvider.client
            client.postgrest.rpc(
                function = "set_my_active_madar_role",
                parameters = buildJsonObject { put("p_role", targetRole.name) },
            )
            val ctx = fetchAccountContext()
                ?: return ScreenUiState.Error("تعذر تحديث الدور", "لم يتم العثور على سياق الحساب.")
            val email = client.auth.currentUserOrNull()?.email ?: ""
            val session = mapContextToSession(ctx, email)
                ?: return ScreenUiState.NoPermission("تبديل الدور", "هذا الدور غير مرتبط بحسابك.")
            ScreenUiState.Success(session)
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تبديل الدور") }
    }

    suspend fun registerFcmToken(deviceToken: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            check(SupabaseClientProvider.isConfigured) { "Supabase is not configured." }
            val cleanToken = deviceToken.trim()
            require(cleanToken.length >= 16) { "Firebase returned an invalid device token." }

            val client = SupabaseClientProvider.client
            client.auth.awaitInitialization()
            check(client.auth.currentUserOrNull() != null) {
                "No authenticated Family account is available for FCM token registration."
            }

            // Confirm the database actually activated this token; an HTTP/RPC call that
            // returns no row must not be reported as a successful device registration.
            val registered = client.postgrest.rpc(
                function = "register_fcm_token",
                parameters = buildJsonObject {
                    put("p_device_token", cleanToken)
                    put("p_platform", "android")
                },
            ).decodeList<FcmTokenRegistrationResultDto>()

            check(
                registered.size == 1 &&
                    registered.single().tokenId.isNotBlank() &&
                    registered.single().isActive
            ) { "Supabase did not confirm activation of this device's FCM token." }
        }.onFailure { error ->
            Log.w(TAG, "FCM device-token registration failed: ${error.javaClass.simpleName}", error)
        }
    }

    /**
     * Re-registers the current device token after a verified parent/student session is available.
     * A missing token or server rejection is a real failure, not a silent success. A short retry
     * handles Firebase token initialization racing the first login/session restore.
     */
    suspend fun registerCurrentFcmToken(): Result<Unit> = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null

        for (attempt in 1..3) {
            val token = currentFcmToken()
            if (token.isNullOrBlank()) {
                lastError = IllegalStateException("Firebase has not provided a device token yet.")
            } else {
                val result = registerFcmToken(token)
                if (result.isSuccess) return@withContext Result.success(Unit)
                lastError = result.exceptionOrNull()
            }

            if (attempt < 3) delay(500L * attempt)
        }

        val error = lastError ?: IllegalStateException("Unable to register the FCM device token.")
        Log.w(TAG, "FCM token registration did not succeed after retries: ${error.javaClass.simpleName}", error)
        Result.failure(error)
    }

    /**
     * Deactivate the token while the current Supabase identity is still authenticated.
     * This must run before auth.signOut(), otherwise auth.uid() is no longer available.
     */
    suspend fun deactivateCurrentFcmToken(): Result<Unit> = runCatching {
        if (!SupabaseClientProvider.isConfigured) return@runCatching
        val client = SupabaseClientProvider.client
        client.auth.awaitInitialization()
        if (client.auth.currentUserOrNull() == null) return@runCatching
        val token = currentFcmToken() ?: return@runCatching
        client.postgrest.rpc(
            function = "deactivate_push_notification_token",
            parameters = buildJsonObject { put("p_device_token", token) },
        )
    }

    private suspend fun currentFcmToken(): String? = suspendCancellableCoroutine { continuation ->
        try {
            FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                if (!continuation.isActive) return@addOnCompleteListener
                val token = if (task.isSuccessful) {
                    task.result?.trim()?.takeIf { it.isNotEmpty() }
                } else {
                    null
                }
                continuation.resume(token)
            }
        } catch (_: Exception) {
            if (continuation.isActive) continuation.resume(null)
        }
    }

    /** Permanently deletes the authenticated Family account through the server-side deletion endpoint. */
    suspend fun deleteCurrentAccount(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            check(SupabaseClientProvider.isConfigured) { "خدمة الحذف غير متاحة دون اتصال بالخادم." }
            val client = SupabaseClientProvider.client
            client.auth.awaitInitialization()
            val user = client.auth.currentUserOrNull()
                ?: throw IllegalStateException("سجّل الدخول مرة أخرى قبل حذف الحساب.")
            val accessToken = client.auth.currentSessionOrNull()?.accessToken
                ?: throw IllegalStateException("جلسة الدخول غير متاحة. سجّل الدخول مرة أخرى.")

            // Deactivate the device token before the account is deleted.
            deactivateCurrentFcmToken()
            val connection = (URL(SupabaseClientProvider.edgeFunctionUrl("delete-madar-family-account")).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("apikey", SupabaseClientProvider.anonKey)
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            connection.outputStream.use { it.write(JSONObject().put("confirmDeletion", true).toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val responseText = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            connection.disconnect()
            val response = runCatching { JSONObject(responseText) }.getOrNull()
            if (status !in 200..299 || response?.optBoolean("success", false) != true) {
                throw IllegalStateException(response?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: "تعذر إكمال حذف الحساب. حاول مرة أخرى.")
            }

            // Server-side data deletion succeeded. Clear local session/cache and the Firebase device token.
            runCatching { client.auth.signOut() }
            runCatching { com.example.data.MadarOfflineCache.clearAccount(user.id) }
            runCatching { FirebaseMessaging.getInstance().deleteToken() }
            Unit
        }
    }

    suspend fun signOut() {
        if (!SupabaseClientProvider.isConfigured) return
        val accountId = runCatching {
            SupabaseClientProvider.client.auth.currentUserOrNull()?.id
        }.getOrNull()
        // Deactivate server-side before the authenticated user is cleared.
        deactivateCurrentFcmToken()
        runCatching { SupabaseClientProvider.client.auth.signOut() }
        // Explicit logout removes all local academic snapshots for this identity.
        if (!accountId.isNullOrBlank()) runCatching { com.example.data.MadarOfflineCache.clearAccount(accountId) }
        // Also invalidate the local Firebase token so an offline logout cannot keep reusing it.
        runCatching { FirebaseMessaging.getInstance().deleteToken() }
    }

    override suspend fun signIn(identifier: String, password: String): ScreenUiState<ParentAccount> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val client = SupabaseClientProvider.client
            client.auth.signInWith(Email) {
                email = identifier.trim().lowercase()
                this.password = password
            }

            val ctx = fetchAccountContext()
                ?: return ScreenUiState.NoPermission("صلاحية الحساب", "لا يوجد ملف ولي أمر مرتبط بهذا الحساب.")

            if ("PARENT" !in ctx.availableRoles) {
                client.auth.signOut()
                return ScreenUiState.NoPermission(
                    permissionName = "حساب ولي أمر",
                    description = "هذا الحساب غير مسجل كولي أمر. استخدم بوابة الطالب إذا كان حسابك لطالب.",
                )
            }

            if (ctx.activeRole != "PARENT") {
                client.postgrest.rpc(
                    function = "set_my_active_madar_role",
                    parameters = buildJsonObject { put("p_role", "PARENT") },
                )
            }

            val profile = client.postgrest
                .rpc("get_parent_profile")
                .decodeList<ParentProfileDto>()
                .firstOrNull()
                ?: return ScreenUiState.Error("بيانات الحساب غير مكتملة", "تعذر تحميل ملف ولي الأمر.")

            ScreenUiState.Success(
                ParentAccount(
                    id = profile.id,
                    fullName = profile.fullName,
                    email = profile.email ?: identifier.trim(),
                    phone = profile.phone ?: "",
                    roleLabel = "ولي أمر موثق",
                    isPreviewMode = false,
                ),
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تسجيل الدخول") }
    }

    override suspend fun signInStudent(identifier: String, password: String): ScreenUiState<VerifiedAccountSession> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val client = SupabaseClientProvider.client
            client.auth.signInWith(Email) {
                email = identifier.trim().lowercase()
                this.password = password
            }

            val ctx = fetchAccountContext()
                ?: return ScreenUiState.NoPermission("هوية الطالب", "تعذر التحقق من هوية الطالب.")

            if ("STUDENT" !in ctx.availableRoles || ctx.boundStudentId.isNullOrBlank()) {
                client.auth.signOut()
                return ScreenUiState.NoPermission(
                    permissionName = "حساب طالب موثق",
                    description = "هذا الحساب غير مرتبط بهوية طالب معتمدة. اطلب من ولي الأمر إصدار كود دعوة للطالب.",
                )
            }

            if (ctx.activeRole != "STUDENT") {
                client.postgrest.rpc(
                    function = "set_my_active_madar_role",
                    parameters = buildJsonObject { put("p_role", "STUDENT") },
                )
            }

            val session = mapContextToSession(ctx.copy(activeRole = "STUDENT"), identifier.trim())
                ?: return ScreenUiState.NoPermission("هوية الطالب", "لا يمكن تأكيد هوية الطالب.")

            ScreenUiState.Success(session)
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تسجيل دخول الطالب") }
    }

    override suspend fun registerParent(
        fullName: String,
        email: String,
        phone: String,
        password: String,
    ): ScreenUiState<ParentAccount> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val payload = buildJsonObject {
                put("accountType", "PARENT")
                put("email", email.trim().lowercase())
                put("password", password)
                put("fullName", fullName.trim())
                if (phone.isNotBlank()) put("phone", phone.trim())
            }
            val resp = callSignupEdgeFunction(payload.toString())
            if (resp.userId.isNullOrBlank()) {
                return ScreenUiState.Error(
                    title = "تعذر إنشاء الحساب",
                    description = signupErrorMessage(
                        errorCode = resp.errorCode,
                        serverMessage = resp.message,
                        fallback = "يرجى التحقق من البيانات والمحاولة مرة أخرى.",
                    ),
                )
            }
            ScreenUiState.DataUnavailable(
                title = if (resp.requiresEmailVerification) "تم إنشاء الحساب — فعّل بريدك" else "تم إنشاء الحساب",
                description = if (resp.requiresEmailVerification) {
                    resp.message ?: "أرسلنا رمز تحقق إلى ${email.trim()}. أدخل الرمز هنا لإكمال التسجيل."
                } else {
                    "تم إنشاء حساب ولي الأمر بنجاح. يمكنك تسجيل الدخول الآن."
                },
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر إنشاء حساب ولي الأمر") }
    }

    override suspend fun registerStudentWithInvite(
        email: String,
        password: String,
        inviteCode: String,
    ): ScreenUiState<String> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val payload = buildJsonObject {
                put("accountType", "STUDENT")
                put("email", email.trim().lowercase())
                put("password", password)
                put("studentInviteCode", inviteCode.trim())
            }
            val resp = callSignupEdgeFunction(payload.toString())
            if (
                resp.userId.isNullOrBlank() ||
                resp.accountType != "STUDENT" ||
                !resp.requiresEmailVerification ||
                !resp.otpDeliveryStatus.equals("REQUESTED", ignoreCase = true)
            ) {
                return ScreenUiState.Error(
                    title = "تعذر إرسال تحقق حساب الطالب",
                    description = signupErrorMessage(
                        errorCode = resp.errorCode,
                        serverMessage = resp.message,
                        fallback = resp.message ?: "لم يؤكد الخادم إرسال رمز تأكيد البريد.",
                    ),
                )
            }
            ScreenUiState.Success(
                resp.message ?: "تم إنشاء حساب الطالب غير المفعّل. أدخل رمز البريد لإكمال ربطه بالابن.",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر إنشاء حساب الطالب") }
    }

    override suspend fun resendStudentSignupOtpCode(email: String): ScreenUiState<String> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val cleanEmail = email.trim().lowercase()
            if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
                return ScreenUiState.Error("بيانات غير صالحة", "يرجى إدخال بريد إلكتروني صحيح.")
            }
            val payload = buildJsonObject {
                put("action", "RESEND_STUDENT_SIGNUP_OTP")
                put("email", cleanEmail)
            }
            val resp = callSignupEdgeFunction(payload.toString())
            if (resp.otpDeliveryStatus.equals("REQUESTED", ignoreCase = true)) {
                ScreenUiState.Success(resp.message ?: "تم طلب رمز تأكيد البريد مرة أخرى.")
            } else {
                ScreenUiState.Error("تعذر إرسال رمز الطالب", resp.message ?: "حاول مرة أخرى بعد قليل.")
            }
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر إعادة إرسال رمز بريد الطالب") }
    }

    override suspend fun completeStudentRegistrationWithInvite(
        email: String,
        inviteCode: String,
    ): ScreenUiState<VerifiedAccountSession> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val client = SupabaseClientProvider.client
            val accessToken = client.auth.currentSessionOrNull()?.accessToken
                ?: return ScreenUiState.Error(
                    "جلسة التحقق غير متاحة",
                    "أكد البريد من جديد ثم أعد إكمال تسجيل الطالب.",
                )
            val payload = buildJsonObject {
                put("action", "COMPLETE_STUDENT_SIGNUP")
                put("email", email.trim().lowercase())
                put("studentInviteCode", inviteCode)
            }
            val resp = callSignupEdgeFunction(payload.toString(), accessToken)
            if (
                resp.accountType != "STUDENT" ||
                resp.userId.isNullOrBlank() ||
                resp.boundStudentId.isNullOrBlank()
            ) {
                return ScreenUiState.Error(
                    title = "تعذر ربط حساب الطالب",
                    description = resp.message ?: signupErrorMessage(
                        resp.errorCode,
                        resp.message,
                        "تعذر تأكيد ملكية البريد وربط سجل الطالب.",
                    ),
                )
            }
            ScreenUiState.Success(
                VerifiedAccountSession(
                    userId = resp.userId,
                    role = AccountRole.STUDENT,
                    fullName = "طالب مدار",
                    identifier = email.trim().lowercase(),
                    boundStudentId = resp.boundStudentId,
                    isPreviewMode = false,
                ),
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر إكمال تسجيل الطالب بعد التحقق") }
    }

    override suspend fun requestPasswordReset(identifier: String): ScreenUiState<String> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            SupabaseClientProvider.client.auth.resetPasswordForEmail(identifier.trim().lowercase())
            ScreenUiState.DataUnavailable(
                title = "تم إرسال رابط الاستعادة",
                description = "إذا كان البريد الإلكتروني مسجلاً لدينا فستصلك رسالة استعادة كلمة المرور.",
            )
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر إرسال رابط الاستعادة") }
    }

    override suspend fun resendOtpCode(email: String): ScreenUiState<String> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val cleanEmail = email.trim().lowercase()
            if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
                return ScreenUiState.Error("بيانات غير صالحة", "يرجى إدخال بريد إلكتروني صحيح.")
            }
            val payload = buildJsonObject {
                put("action", "RESEND_OTP")
                put("email", cleanEmail)
            }
            val resp = callSignupEdgeFunction(payload.toString())
            if (resp.otpDeliveryStatus.equals("REQUESTED", ignoreCase = true)) {
                ScreenUiState.Success(
                    resp.message ?: "تم طلب إرسال رمز جديد. تحقق من بريدك الإلكتروني.",
                )
            } else {
                ScreenUiState.Error(
                    title = "تعذر تأكيد إرسال الرمز",
                    description = "لم يؤكد الخادم إرسال رمز جديد. لا تستخدم رمزًا قديمًا؛ حاول مرة أخرى بعد قليل.",
                )
            }
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر إعادة إرسال رمز التحقق") }
    }

    override suspend fun requestLoginOtp(email: String): ScreenUiState<String> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val cleanEmail = email.trim().lowercase()
            if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
                return ScreenUiState.Error("بيانات غير صالحة", "يرجى إدخال بريد إلكتروني صحيح.")
            }
            val payload = buildJsonObject {
                put("action", "REQUEST_LOGIN_OTP")
                put("email", cleanEmail)
            }
            val response = callSignupEdgeFunction(payload.toString())
            if (response.otpDeliveryStatus.equals("REQUESTED", ignoreCase = true)) {
                ScreenUiState.Success(
                    response.message
                        ?: "تم طلب رمز الدخول. تحقق من الوارد والرسائل غير المرغوب فيها.",
                )
            } else {
                ScreenUiState.Error(
                    title = "تعذر تأكيد إرسال رمز الدخول",
                    description = "لم يؤكد الخادم إرسال الرمز. لا تستخدم أي رمز قديم؛ حاول مجددًا بعد قليل.",
                )
            }
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر إرسال رمز الدخول") }
    }

    override suspend fun verifyOtpCode(email: String, code: String): ScreenUiState<Boolean> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        return runCatching {
            val cleanEmail = email.trim().lowercase()
            val cleanCode = code.trim()
            if (cleanEmail.isBlank() || cleanCode.length < 4) {
                return ScreenUiState.Error("بيانات غير صالحة", "يرجى إدخال البريد الإلكتروني ورمز التحقق بشكل صحيح.")
            }
            SupabaseClientProvider.client.auth.verifyEmailOtp(
                type = OtpType.Email.EMAIL,
                email = cleanEmail,
                token = cleanCode,
            )
            ScreenUiState.Success(true)
        }.getOrElse { MadarErrorMapper.mapException(it, "رمز التحقق غير صحيح أو منتهي الصلاحية") }
    }

    override suspend fun setPasswordForCurrentUser(password: String): ScreenUiState<Unit> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        if (password.length < 8) {
            return ScreenUiState.Error("كلمة المرور قصيرة", "يجب أن تتكون كلمة المرور الجديدة من 8 أحرف على الأقل.")
        }
        return runCatching {
            SupabaseClientProvider.client.auth.updateUser {
                this.password = password
            }
            ScreenUiState.Success(Unit)
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر حفظ كلمة المرور الجديدة") }
    }

    override suspend fun changePasswordForCurrentUser(
        currentPassword: String,
        newPassword: String,
    ): ScreenUiState<Unit> {
        if (!SupabaseClientProvider.isConfigured) return notConfiguredState()
        if (currentPassword.isBlank()) {
            return ScreenUiState.Error("أدخل كلمة المرور الحالية", "يلزم تأكيد كلمة المرور الحالية لحماية حسابك.")
        }
        if (newPassword.length < 8) {
            return ScreenUiState.Error("كلمة المرور قصيرة", "يجب أن تتكون كلمة المرور الجديدة من 8 أحرف على الأقل.")
        }
        return runCatching {
            SupabaseClientProvider.client.auth.updateUser {
                password = newPassword
                this.currentPassword = currentPassword
            }
            ScreenUiState.Success(Unit)
        }.getOrElse { MadarErrorMapper.mapException(it, "تعذر تغيير كلمة المرور. تحقق من كلمة المرور الحالية.") }
    }

    private fun signupErrorMessage(
        errorCode: String?,
        serverMessage: String?,
        fallback: String,
    ): String = when (errorCode?.uppercase()) {
        "DUPLICATE_ACCOUNT" ->
            "هذا البريد مسجل بالفعل. لا تنشئ حسابًا جديدًا؛ ارجع إلى شاشة الدخول، أو افتح التحقق واضغط إعادة إرسال الرمز."
        "WEAK_PASSWORD" ->
            "كلمة المرور يجب ألا تقل عن 8 أحرف."
        "INVALID_ROLE" ->
            "نوع الحساب غير صحيح. اختر حساب ولي أمر أو طالب."
        "PARENT_PROFILE_SETUP_FAILED" ->
            "تم إنشاء الحساب لكن تعذر تجهيز ملف ولي الأمر. افتح شاشة التحقق واضغط إعادة إرسال الرمز."
        "INVALID_INVITATION", "INVALID_CODE" ->
            "كود دعوة الطالب غير صحيح. راجع ولي الأمر واطلب كودًا صالحًا."
        "INVITATION_EXPIRED", "EXPIRED" ->
            "انتهت صلاحية كود الدعوة. اطلب كودًا جديدًا."
        "INVITATION_USED", "INVITATION_REDEEMED" ->
            "تم استخدام كود الدعوة مسبقًا."
        "RATE_LIMITED" ->
            "تم تجاوز عدد محاولات التسجيل. انتظر قليلًا ثم حاول مرة أخرى."
        else -> serverMessage?.takeIf { it.isNotBlank() && it.none { ch -> ch.code < 0x20 } } ?: fallback
    }

    private suspend fun callSignupEdgeFunction(
        jsonBody: String,
        accessToken: String? = null,
    ): SignupResponseDto = withContext(Dispatchers.IO) {
        check(SupabaseClientProvider.isConfigured) { "Supabase configuration is missing or invalid." }
        val url = URL(SupabaseClientProvider.edgeFunctionUrl("madar-family-auth-signup"))
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("apikey", SupabaseClientProvider.anonKey)
            if (!accessToken.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
        }
        conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "{}"
        SupabaseClientProvider.json.decodeFromString<SignupResponseDto>(text)
    }

    private fun mapContextToSession(ctx: AccountContextDto, email: String): VerifiedAccountSession? {
        val role = when (ctx.activeRole?.uppercase()) {
            "PARENT" -> AccountRole.PARENT
            "STUDENT" -> AccountRole.STUDENT
            else -> when {
                "PARENT" in ctx.availableRoles -> AccountRole.PARENT
                "STUDENT" in ctx.availableRoles -> AccountRole.STUDENT
                else -> return null
            }
        }
        if (role == AccountRole.STUDENT && ctx.boundStudentId.isNullOrBlank()) return null
        return VerifiedAccountSession(
            userId = ctx.authenticatedUserId,
            role = role,
            fullName = if (role == AccountRole.STUDENT) "طالب مدار" else "ولي الأمر",
            identifier = email,
            boundStudentId = if (role == AccountRole.STUDENT) ctx.boundStudentId else null,
            isPreviewMode = false,
        )
    }
}
