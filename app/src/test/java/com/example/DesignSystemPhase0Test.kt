package com.example

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.School
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.example.core.components.AppSegmentedTabItem
import com.example.core.components.AppSegmentedTabs
import com.example.core.components.Avatar
import com.example.core.components.EmptyState
import com.example.core.components.ListRow
import com.example.core.components.MadarEmptyVisual
import com.example.core.components.MadarSkeletonVariant
import com.example.core.components.SectionHeader
import com.example.core.components.SkeletonLoader
import com.example.core.components.StatTile
import com.example.core.components.StatusChip
import com.example.core.designsystem.DarkExtendedColors
import com.example.core.designsystem.LightExtendedColors
import com.example.core.designsystem.MadarDarkColorScheme
import com.example.core.designsystem.MadarElevation
import com.example.core.designsystem.MadarLightColorScheme
import com.example.core.designsystem.MadarMotionDefaults
import com.example.core.designsystem.MadarRadius
import com.example.core.designsystem.MadarSizes
import com.example.core.designsystem.MadarSemanticTone
import com.example.core.designsystem.MadarSpacingTokens
import com.example.core.designsystem.MadarTextScale
import com.example.core.designsystem.MadarTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.max
import kotlin.math.min

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DesignSystemPhase0Test {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun contrastRatio(fg: Color, bg: Color): Float {
        val l1 = fg.luminance() + 0.05f
        val l2 = bg.luminance() + 0.05f
        return max(l1, l2) / min(l1, l2)
    }

    @Test
    fun `design system tokens enforce 4dp spacing, radii, typography scale, motion and WCAG AA contrast`() {
        val spacing = MadarSpacingTokens()
        assertEquals(listOf(4.dp, 8.dp, 12.dp, 16.dp, 24.dp, 32.dp), listOf(
            spacing.space4,
            spacing.space8,
            spacing.space12,
            spacing.space16,
            spacing.space24,
            spacing.space32,
        ))
        assertEquals(16.dp, spacing.screenHorizontal)
        assertEquals(12.dp, MadarRadius.card)
        assertEquals(999.dp, MadarRadius.chip)
        assertEquals(20.dp, MadarRadius.bottomSheet)
        assertEquals(0.dp, MadarElevation.card)

        assertEquals(48.dp, MadarSizes.buttonPrimaryMinHeight)
        assertEquals(48.dp, MadarSizes.buttonSecondaryMinHeight)
        assertEquals(48.dp, MadarSizes.buttonTextMinHeight)
        assertEquals(14.dp, MadarSizes.iconXs)
        assertEquals(16.dp, MadarSizes.iconSm)
        assertEquals(20.dp, MadarSizes.iconLg)
        assertEquals(22.dp, MadarSizes.iconXl)
        assertEquals(24.dp, MadarSizes.icon2xl)
        assertEquals(28.dp, MadarSizes.iconHero)

        assertEquals(28f, MadarTextScale.Display.fontSize.value)
        assertEquals(20f, MadarTextScale.Title.fontSize.value)
        assertEquals(15f, MadarTextScale.Body.fontSize.value)
        assertEquals(12f, MadarTextScale.Caption.fontSize.value)
        assertEquals("tnum", MadarTextScale.Body.fontFeatureSettings)

        assertEquals(150, MadarMotionDefaults.FastDurationMs)
        assertEquals(250, MadarMotionDefaults.NormalDurationMs)
        assertEquals(400, MadarMotionDefaults.SlowDurationMs)

        // Contrast checks >= 4.5:1 Light
        val lightPairs = listOf(
            MadarLightColorScheme.onPrimary to MadarLightColorScheme.primary,
            MadarLightColorScheme.onPrimaryContainer to MadarLightColorScheme.primaryContainer,
            MadarLightColorScheme.onSurface to MadarLightColorScheme.surface,
            MadarLightColorScheme.onSurfaceVariant to MadarLightColorScheme.surface,
            MadarLightColorScheme.onBackground to MadarLightColorScheme.background,
            LightExtendedColors.onSuccessContainer to LightExtendedColors.successContainer,
            LightExtendedColors.onWarningContainer to LightExtendedColors.warningContainer,
            LightExtendedColors.onErrorContainer to LightExtendedColors.errorContainer,
        )
        lightPairs.forEachIndexed { idx, (fg, bg) ->
            val ratio = contrastRatio(fg, bg)
            assertTrue("Light pair #$idx contrast $ratio < 4.5", ratio >= 4.5f)
        }

        // Contrast checks >= 4.5:1 Dark
        val darkPairs = listOf(
            MadarDarkColorScheme.onPrimary to MadarDarkColorScheme.primary,
            MadarDarkColorScheme.onPrimaryContainer to MadarDarkColorScheme.primaryContainer,
            MadarDarkColorScheme.onSurface to MadarDarkColorScheme.surface,
            MadarDarkColorScheme.onSurfaceVariant to MadarDarkColorScheme.surface,
            MadarDarkColorScheme.onBackground to MadarDarkColorScheme.background,
            DarkExtendedColors.onSuccessContainer to DarkExtendedColors.successContainer,
            DarkExtendedColors.onWarningContainer to DarkExtendedColors.warningContainer,
            DarkExtendedColors.onErrorContainer to DarkExtendedColors.errorContainer,
        )
        darkPairs.forEachIndexed { idx, (fg, bg) ->
            val ratio = contrastRatio(fg, bg)
            assertTrue("Dark pair #$idx contrast $ratio < 4.5", ratio >= 4.5f)
        }
    }

    @Test
    fun `reusable phase 0 components render cleanly with expected dimensions and interactions`() {
        var selectedTab by mutableIntStateOf(0)
        var actionClicks = 0
        var tileClicks = 0

        composeRule.setContent {
            MadarTheme(darkTheme = false, isRtl = true) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    SectionHeader(
                        title = "المتابعة",
                        onActionClick = { actionClicks++ },
                        actionTag = "section_view_all",
                    )
                    StatusChip(
                        label = "مؤكد السداد",
                        tone = MadarSemanticTone.SUCCESS,
                        showDot = true,
                    )
                    StatTile(
                        title = "الحضور",
                        value = "94%",
                        icon = Icons.Rounded.CheckCircle,
                        statusTone = MadarSemanticTone.SUCCESS,
                        onClick = { tileClicks++ },
                        tag = "test_stat_tile",
                    )
                    AppSegmentedTabs(
                        tabs = listOf(
                            AppSegmentedTabItem("نظرة عامة", Icons.Rounded.Home, "seg_0"),
                            AppSegmentedTabItem("المتابعة", Icons.AutoMirrored.Rounded.Assignment, "seg_1"),
                            AppSegmentedTabItem("المدرسون", Icons.Rounded.School, "seg_2"),
                        ),
                        selectedIndex = selectedTab,
                        onTabSelected = { selectedTab = it },
                    )
                    ListRow(
                        title = "إعدادات الإشعارات",
                        subtitle = "تخصيص التنبيهات",
                        leadingIcon = Icons.Rounded.CheckCircle,
                        showChevron = true,
                        onClick = {},
                        tag = "test_list_row",
                    )
                    Avatar(
                        name = "أحمد محمد",
                        size = 44.dp,
                        onClick = {},
                        tag = "test_avatar",
                    )
                    EmptyState(
                        title = "مفيش واجبات دلوقتي، يوم هادي ✨",
                        message = "كل الواجبات مسلّمة أو لم تُضف واجبات جديدة بعد.",
                        visual = MadarEmptyVisual.HOMEWORK,
                    )
                    SkeletonLoader(variant = MadarSkeletonVariant.STAT_GRID)
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("section_view_all").performClick()
        assertEquals(1, actionClicks)

        val tileHeight = composeRule.onNodeWithTag("test_stat_tile").getUnclippedBoundsInRoot().height
        assertTrue("StatTile height should be 96dp, was $tileHeight", tileHeight in 95.dp..97.dp)
        composeRule.onNodeWithTag("test_stat_tile").performClick()
        assertEquals(1, tileClicks)

        composeRule.onNodeWithTag("seg_1").performClick()
        assertEquals(1, selectedTab)

        composeRule.onNodeWithTag("test_list_row").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("test_avatar").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("madar_empty_state").performScrollTo().assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("تحديث").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("madar_loading_state").performScrollTo().assertIsDisplayed()
    }
}
