package com.example.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.core.designsystem.MadarTheme
import com.example.domain.model.AccountRole
import com.example.presentation.navigation.MadarAppRoot
import com.example.presentation.navigation.MadarRoutes
import com.example.presentation.state.ParentSessionViewModel

@Preview(showBackground = true, locale = "ar", name = "Welcome Screen RTL")
@Composable
private fun WelcomeScreenPreview() {
    MadarTheme(isRtl = true) {
        MadarAppRoot(
            sessionViewModel = ParentSessionViewModel(initialPreviewMode = false),
            startDestination = MadarRoutes.WELCOME,
        )
    }
}

@Preview(showBackground = true, locale = "ar", name = "Parent Home Dashboard RTL")
@Composable
private fun ParentHomePreview() {
    MadarTheme(isRtl = true) {
        MadarAppRoot(
            sessionViewModel = ParentSessionViewModel(initialPreviewMode = true),
            startDestination = MadarRoutes.HOME,
        )
    }
}

@Preview(showBackground = true, locale = "ar", name = "Student Home Dashboard RTL")
@Composable
private fun StudentHomePreview() {
    MadarTheme(isRtl = true) {
        MadarAppRoot(
            sessionViewModel = ParentSessionViewModel(
                initialPreviewMode = true,
                initialPreviewRole = AccountRole.STUDENT,
                initialPreviewStudentId = "child_ahmed",
            ),
            startDestination = MadarRoutes.STUDENT_HOME,
        )
    }
}

@Preview(showBackground = true, locale = "ar", widthDp = 840, heightDp = 600, name = "Tablet NavigationRail")
@Composable
private fun ParentHomeTabletPreview() {
    MadarTheme(isRtl = true) {
        MadarAppRoot(
            sessionViewModel = ParentSessionViewModel(initialPreviewMode = true),
            startDestination = MadarRoutes.HOME,
        )
    }
}
