package com.example

import com.example.core.config.MadarCodeConfig
import com.example.data.remote.MadarErrorMapper
import com.example.domain.model.ScreenUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MadarErrorMapperTest {

    @Test
    fun `same password rejection is not reported as an OTP failure`() {
        val result = MadarErrorMapper.mapException<Unit>(
            IllegalStateException(
                "422 same_password: New password should be different from the old password.",
            ),
            "تعذر حفظ كلمة المرور الجديدة",
        )

        assertTrue(result is ScreenUiState.Error)
        val error = result as ScreenUiState.Error
        assertEquals("كلمة المرور الجديدة مطابقة للحالية", error.title)
        assertTrue(error.description.contains("رمز التحقق صحيح"))
        assertTrue(error.description.contains("لا تحتاج إلى طلب رمز جديد"))
    }

    @Test
    fun `invalid OTP continues to show the OTP-specific message`() {
        val result = MadarErrorMapper.mapException<Boolean>(
            IllegalStateException("token is invalid"),
            "رمز التحقق غير صحيح أو منتهي الصلاحية",
        )

        assertTrue(result is ScreenUiState.Error)
        val error = result as ScreenUiState.Error
        assertEquals(MadarCodeConfig.DEFAULT_OTP_ERROR_MESSAGE, error.title)
    }
}
