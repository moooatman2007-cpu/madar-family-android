package com.example

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.robolectric.RobolectricTestRunner
import com.example.core.designsystem.MadarTheme
import com.example.domain.model.OnlineAssessmentAttemptResultV2
import com.example.presentation.screens.student.StudentOnlineAssessmentResultScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class OnlineExamResultFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun provisional(
        score: Double = 8.0,
        gradedMaximum: Double = 10.0,
        correct: Int = 8,
        incorrect: Int = 2,
        unanswered: Int = 0,
        pendingManual: Int = 0,
    ) = OnlineAssessmentAttemptResultV2(
        attemptId = "attempt-server-10q",
        status = if (pendingManual > 0) "PENDING_REVIEW" else "PROVISIONAL_RESULT",
        provisionalMcqScore = score,
        maxScore = 10.0,
        gradingStatus = if (pendingManual > 0) "PENDING_MANUAL_GRADING" else "PROVISIONAL_RESULT",
        mcqKeyValid = true,
        mcqCorrectCount = correct,
        mcqIncorrectCount = incorrect,
        mcqUnansweredCount = unanswered,
        unansweredCount = unanswered,
        pendingManualCount = pendingManual,
        gradedMaxScore = gradedMaximum,
    )

    private fun render(result: OnlineAssessmentAttemptResultV2, loadCount: AtomicInteger = AtomicInteger()) {
        composeRule.setContent {
            MadarTheme(isRtl = true) {
                StudentOnlineAssessmentResultScreen(
                    attemptId = result.attemptId,
                    onLoadResult = { id ->
                        loadCount.incrementAndGet()
                        assertEquals(result.attemptId, id)
                        Result.success(result)
                    },
                    onBack = {},
                )
            }
        }
    }

    @Test
    fun tenQuestionMcqResultShowsTrustedScoreCountsAndPercentage() {
        render(provisional())
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("exam_result_provisional_score").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("exam_result_provisional_score").assertIsDisplayed()
        composeRule.onNodeWithTag("exam_result_score_value").assertTextContains("8")
        composeRule.onNodeWithTag("exam_result_percentage").assertTextContains("80", substring = true)
        composeRule.onNodeWithTag("exam_result_counts").assertIsDisplayed()
        composeRule.onNodeWithTag("exam_result_status").assertTextContains("اكتمل التصحيح الآلي", substring = true)
    }

    @Test
    fun missingOrInvalidAnswerKeyNeverDisplaysAnInventedZeroScore() {
        val incomplete = OnlineAssessmentAttemptResultV2(
            attemptId = "attempt-no-key",
            status = "SUBMITTED",
            maxScore = 10.0,
            gradingStatus = "ANSWER_KEY_INCOMPLETE",
            mcqKeyValid = false,
            mcqCorrectCount = null,
            mcqIncorrectCount = null,
            unansweredCount = 0,
            pendingManualCount = 0,
            gradedMaxScore = null,
        )
        render(incomplete)
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("exam_result_answer_key_incomplete").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("exam_result_answer_key_incomplete").assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("exam_result_score_value").fetchSemanticsNodes().size,
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("exam_result_provisional_score").fetchSemanticsNodes().size,
        )
    }

    @Test
    fun essayAttemptShowsOnlyProvisionalMcqScoreAndManualReviewCount() {
        val mixed = provisional(
            score = 6.0,
            gradedMaximum = 8.0,
            correct = 6,
            incorrect = 2,
            unanswered = 0,
            pendingManual = 2,
        )
        render(mixed)
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("exam_result_provisional_score").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("exam_result_provisional_score").assertIsDisplayed()
        composeRule.onNodeWithTag("exam_result_score_value").assertTextContains("6")
        composeRule.onNodeWithTag("exam_result_percentage").assertTextContains("75", substring = true)
        composeRule.onNodeWithTag("exam_result_manual_review_pending").assertIsDisplayed()
        composeRule.onNodeWithText("2 سؤالًا مقاليًا", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("exam_result_status").assertTextContains("بانتظار التصحيح اليدوي")
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("exam_result_final_score").fetchSemanticsNodes().size,
        )
    }

    @Test
    fun reopeningResultScreenFetchesTheSameServerResultAgain() {
        val result = provisional()
        val loads = AtomicInteger()
        var closeResultScreen: (() -> Unit)? = null
        composeRule.setContent {
            var showingResult by remember { mutableStateOf(true) }
            SideEffect { closeResultScreen = { showingResult = false } }
            if (showingResult) {
                MadarTheme(isRtl = true) {
                    StudentOnlineAssessmentResultScreen(
                        attemptId = result.attemptId,
                        onLoadResult = {
                            loads.incrementAndGet()
                            Result.success(result)
                        },
                        onBack = {},
                    )
                }
            } else {
                androidx.compose.material3.Button(onClick = { showingResult = true }) {
                    androidx.compose.material3.Text("إعادة فتح النتيجة")
                }
            }
        }
        composeRule.waitUntil(10_000) {
            loads.get() == 1 &&
                composeRule.onAllNodesWithTag("exam_result_score_value").fetchSemanticsNodes().isNotEmpty()
        }
        // Simulate leaving the result route, then opening the same attempt again.
        composeRule.runOnIdle { closeResultScreen?.invoke() }
        composeRule.onNodeWithText("إعادة فتح النتيجة").performClick()
        composeRule.waitUntil(10_000) {
            loads.get() == 2 &&
                composeRule.onAllNodesWithTag("exam_result_score_value").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("exam_result_score_value").assertTextContains("8")
    }

    @Test
    fun resultCanBeRetriedAfterConnectivityFailure() {
        val attempts = AtomicInteger()
        val result = provisional()
        composeRule.setContent {
            MadarTheme(isRtl = true) {
                StudentOnlineAssessmentResultScreen(
                    attemptId = result.attemptId,
                    onLoadResult = {
                        if (attempts.incrementAndGet() == 1) {
                            Result.failure(IOException("offline"))
                        } else {
                            Result.success(result)
                        }
                    },
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("exam_result_retry_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("exam_result_retry_btn").performClick()
        composeRule.waitUntil(10_000) { attempts.get() == 2 }
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("exam_result_provisional_score").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("exam_result_score_value").assertTextContains("8")
        assertTrue(attempts.get() == 2)
    }
}
