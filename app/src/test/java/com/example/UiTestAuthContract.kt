package com.example

import com.example.domain.model.ParentAccount
import com.example.domain.model.ScreenUiState
import com.example.domain.model.VerifiedAccountSession
import com.example.domain.repository.AuthContract

/** A deterministic, network-free AuthContract for isolated Compose navigation tests. */
internal fun createUiTestAuthContract(): AuthContract = object : AuthContract {
    override suspend fun signIn(identifier: String, password: String): ScreenUiState<ParentAccount> =
        ScreenUiState.DataUnavailable("اختبار واجهة", "لا يستخدم هذا الاختبار تسجيل دخول حقيقيًا.")

    override suspend fun signInStudent(identifier: String, password: String): ScreenUiState<VerifiedAccountSession> =
        ScreenUiState.DataUnavailable("اختبار واجهة", "لا يستخدم هذا الاختبار تسجيل دخول حقيقيًا.")

    override suspend fun registerParent(fullName: String, email: String, phone: String, password: String): ScreenUiState<ParentAccount> =
        ScreenUiState.DataUnavailable("اختبار واجهة", "لا يستخدم هذا الاختبار تسجيلًا حقيقيًا.")

    override suspend fun requestPasswordReset(identifier: String): ScreenUiState<String> =
        ScreenUiState.DataUnavailable("اختبار واجهة", "لا يستخدم هذا الاختبار إرسال بريد حقيقيًا.")

    override suspend fun resendOtpCode(email: String): ScreenUiState<String> = ScreenUiState.Success("تم إنشاء رمز اختباري.")
    override suspend fun verifyOtpCode(email: String, code: String): ScreenUiState<Boolean> = ScreenUiState.Success(true)
    override suspend fun requestLoginOtp(email: String): ScreenUiState<String> = ScreenUiState.Success("تم إنشاء رمز اختباري.")
}
