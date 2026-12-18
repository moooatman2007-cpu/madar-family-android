package com.example.preview

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.example.core.designsystem.MadarTheme
import com.example.domain.model.AccountRole
import com.example.presentation.navigation.MadarAppRoot
import com.example.presentation.navigation.MadarRoutes
import com.example.presentation.state.ParentSessionViewModel

@Preview(showBackground = true, locale = "ar", widthDp = 320, heightDp = 640, fontScale = 1.0f, name = "320dp 1.0x Light RTL")
@Preview(showBackground = true, locale = "ar", widthDp = 320, heightDp = 640, fontScale = 1.5f, name = "320dp 1.5x Light RTL")
@Preview(showBackground = true, locale = "ar", widthDp = 360, heightDp = 800, fontScale = 1.0f, name = "360dp 1.0x Light RTL")
@Preview(showBackground = true, locale = "ar", widthDp = 360, heightDp = 800, fontScale = 1.3f, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "360dp 1.3x Dark RTL")
@Preview(showBackground = true, locale = "ar", widthDp = 411, heightDp = 915, fontScale = 1.0f, name = "411dp 1.0x Light RTL")
@Preview(showBackground = true, locale = "ar", widthDp = 411, heightDp = 915, fontScale = 1.5f, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "411dp 1.5x Dark RTL")
annotation class MadarResponsivePreviews

private fun createPreviewSessionViewModel(
    initialPreviewMode: Boolean,
    initialPreviewRole: AccountRole = AccountRole.PARENT,
    initialPreviewStudentId: String = "child_ahmed",
): ParentSessionViewModel = ParentSessionViewModel(
    initialPreviewMode = initialPreviewMode,
    initialPreviewRole = initialPreviewRole,
    initialPreviewStudentId = initialPreviewStudentId,
)

@MadarResponsivePreviews
@Composable
private fun WelcomeScreenPreview() {
    val sessionViewModel = remember { createPreviewSessionViewModel(initialPreviewMode = false) }
    MadarTheme(darkTheme = isSystemInDarkTheme(), isRtl = true) {
        MadarAppRoot(
            sessionViewModel = sessionViewModel,
            startDestination = MadarRoutes.WELCOME,
        )
    }
}

@MadarResponsivePreviews
@Composable
private fun ParentHomePreview() {
    val sessionViewModel = remember { createPreviewSessionViewModel(initialPreviewMode = true) }
    MadarTheme(darkTheme = isSystemInDarkTheme(), isRtl = true) {
        MadarAppRoot(
            sessionViewModel = sessionViewModel,
            startDestination = MadarRoutes.HOME,
        )
    }
}

@MadarResponsivePreviews
@Composable
private fun StudentHomePreview() {
    val sessionViewModel = remember {
        createPreviewSessionViewModel(
            initialPreviewMode = true,
            initialPreviewRole = AccountRole.STUDENT,
            initialPreviewStudentId = "child_ahmed",
        )
    }
    MadarTheme(darkTheme = isSystemInDarkTheme(), isRtl = true) {
        MadarAppRoot(
            sessionViewModel = sessionViewModel,
            startDestination = MadarRoutes.STUDENT_HOME,
        )
    }
}

@Preview(showBackground = true, locale = "ar", widthDp = 840, heightDp = 600, name = "Tablet NavigationRail")
@Composable
private fun ParentHomeTabletPreview() {
    val sessionViewModel = remember { createPreviewSessionViewModel(initialPreviewMode = true) }
    MadarTheme(darkTheme = isSystemInDarkTheme(), isRtl = true) {
        MadarAppRoot(
            sessionViewModel = sessionViewModel,
            startDestination = MadarRoutes.HOME,
        )
    }
}
