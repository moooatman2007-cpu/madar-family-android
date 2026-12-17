package com.example.data.remote

import com.example.core.config.MadarCodeConfig
import com.example.domain.model.ScreenUiState
import java.io.IOException
import java.net.UnknownHostException

object MadarErrorMapper {
    fun <T> mapException(throwable: Throwable, fallbackTitle: String): ScreenUiState<T> {
        val causeChain = generateSequence(throwable) { it.cause }.toList()
        val combinedMessage = causeChain.mapNotNull { it.message }.joinToString(" | ")
        val raw = combinedMessage.uppercase()
        val isConnectivityIssue = causeChain.any { cause ->
            cause is UnknownHostException || cause is IOException ||
                cause::class.java.simpleName.contains("Timeout", ignoreCase = true) ||
                cause::class.java.simpleName.contains("UnresolvedAddress", ignoreCase = true)
        } || raw.contains("UNABLE TO RESOLVE HOST") ||
            raw.contains("UNRESOLVED") ||
            raw.contains("TIMEOUT") ||
            raw.contains("TIMED OUT") ||
            raw.contains("FAILED TO CONNECT") ||
            raw.contains("CONNECTION REFUSED") ||
            raw.contains("NETWORK IS UNREACHABLE") ||
            raw.contains("NO ROUTE TO HOST") ||
            raw.contains("SOFTWARE CAUSED CONNECTION ABORT")

        if (isConnectivityIssue) {
            return ScreenUiState.NoInternet()
        }

        return when {
            raw.contains("INVALID_CREDENTIALS") ||
                raw.contains("INVALID LOGIN CREDENTIALS") ||
                raw.contains("INVALID_GRANT") ||
                raw.contains("INVALID EMAIL OR PASSWORD") -> ScreenUiState.Error(
                title = "بيانات الدخول غير صحيحة",
                description = "البريد الإلكتروني أو كلمة المرور غير صحيحة. تأكد من إدخال نفس البيانات التي استخدمتها عند إنشاء الحساب.",
            )
            raw.contains("EMAIL_NOT_CONFIRMED") ||
                raw.contains("EMAIL NOT CONFIRMED") ||
                raw.contains("NOT_CONFIRMED") ||
                raw.contains("USER_BANNED") ||
                raw.contains("ACCOUNT_DISABLED") ||
                raw.contains("USER_DISABLED") ||
                raw.contains("NOT_ACTIVATED") ||
                raw.contains("ACCOUNT_INACTIVE") -> ScreenUiState.Error(
                title = "الحساب غير مفعّل",
                description = "حسابك غير مفعّل بعد. يرجى تأكيد بريدك الإلكتروني أو تفعيل الحساب أولاً ثم إعادة المحاولة.",
            )
            raw.contains("INVALID_EMAIL") ||
                raw.contains("UNABLE TO VALIDATE EMAIL ADDRESS") ||
                (raw.contains("VALIDATION_FAILED") && raw.contains("EMAIL")) -> ScreenUiState.Error(
                title = "صيغة البريد غير صحيحة",
                description = "يرجى التحقق من كتابة البريد الإلكتروني بشكل صحيح والمحاولة مرة أخرى.",
            )
            raw.contains("SAME_PASSWORD") ||
                raw.contains("NEW PASSWORD SHOULD BE DIFFERENT FROM THE OLD PASSWORD") -> ScreenUiState.Error(
                title = "كلمة المرور الجديدة مطابقة للحالية",
                description = "رمز التحقق صحيح وتم تأكيد بريدك. أدخل كلمة مرور مختلفة عن كلمة المرور الحالية؛ لا تحتاج إلى طلب رمز جديد.",
            )
            raw.contains("OTP_EXPIRED") ||
                raw.contains("TOKEN HAS EXPIRED") ||
                raw.contains("INVALID_OTP") ||
                raw.contains("OTP_INVALID") ||
                raw.contains("TOKEN IS INVALID") -> ScreenUiState.Error(
                title = MadarCodeConfig.DEFAULT_OTP_ERROR_MESSAGE,
                description = MadarCodeConfig.DEFAULT_OTP_ERROR_MESSAGE,
            )
            raw.contains("UNAUTHENTICATED") || raw.contains("JWT") -> ScreenUiState.Error(
                title = "انتهت الجلسة",
                description = "يرجى تسجيل الدخول مجدداً للمتابعة.",
            )
            raw.contains("INVALID_ROLE") || raw.contains("NO_PERMISSION") -> ScreenUiState.NoPermission(
                permissionName = "صلاحية الحساب",
                description = "حسابك الحالي لا يملك صلاحية الوصول إلى هذه البيانات.",
            )
            raw.contains("NOT_LINKED") -> ScreenUiState.Empty(
                title = "لا توجد بيانات مرتبطة بعد",
                description = "أكمل ربط الحساب بكود الدعوة المعتمد لعرض البيانات.",
            )
            raw.contains("RATE_LIMITED") ||
                raw.contains("OVER_REQUEST_RATE_LIMIT") ||
                raw.contains("OVER_EMAIL_SEND_RATE_LIMIT") ||
                raw.contains("TOO_MANY_REQUESTS") -> ScreenUiState.Error(
                title = "تم تجاوز عدد المحاولات",
                description = "تم تقييد المحاولات مؤقتاً لحماية حسابك. يرجى المحاولة بعد 15 دقيقة.",
            )
            else -> ScreenUiState.Error(
                title = fallbackTitle,
                description = "تعذر إتمام الطلب في الوقت الحالي. يرجى المحاولة مرة أخرى.",
            )
        }
    }

    fun mapCodeErrorMessage(code: String?): String = when (code?.uppercase()) {
        "INVITATION_EXPIRED", "EXPIRED" -> "انتهت صلاحية كود الدعوة. اطلب كوداً جديداً."
        "INVITATION_USED", "INVITATION_REDEEMED" -> "تم استخدام هذا الكود مسبقاً ولا يمكن إعادة استخدامه."
        "INVITATION_REVOKED" -> "تم إلغاء هذا الكود من مصدره."
        "ALREADY_LINKED" -> "هذا الطالب مربوط بالفعل بهوية عائلية."
        "RATE_LIMITED" -> "تجاوزت الحد المسموح للمحاولات. يرجى الانتظار 15 دقيقة."
        "INVALID_CODE" -> "كود الدعوة غير صحيح. تأكد من كتابته بشكل دقيق."
        else -> "تعذر التحقق من كود الدعوة حالياً."
    }
}
