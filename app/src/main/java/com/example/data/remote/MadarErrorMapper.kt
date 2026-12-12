package com.example.data.remote

import com.example.domain.model.ScreenUiState
import java.io.IOException
import java.net.UnknownHostException

object MadarErrorMapper {
    fun <T> mapException(throwable: Throwable, fallbackTitle: String): ScreenUiState<T> {
        if (throwable is UnknownHostException || throwable is IOException ||
            (throwable.message?.contains("Unable to resolve host", ignoreCase = true) == true) ||
            (throwable.message?.contains("timeout", ignoreCase = true) == true)
        ) {
            return ScreenUiState.NoInternet()
        }

        val raw = throwable.message.orEmpty().uppercase()
        return when {
            raw.contains("INVALID_CREDENTIALS") ||
                raw.contains("INVALID LOGIN CREDENTIALS") ||
                raw.contains("INVALID_GRANT") -> ScreenUiState.Error(
                title = "بيانات الدخول غير صحيحة",
                description = "البريد الإلكتروني أو كلمة المرور غير صحيحة. تأكد من إدخال نفس البيانات التي استخدمتها عند إنشاء الحساب.",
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
            raw.contains("RATE_LIMITED") -> ScreenUiState.Error(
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
