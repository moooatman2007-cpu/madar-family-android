package com.example

import com.example.domain.model.OnlineAssessmentAttemptLifecycleStateV1
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineAssessmentAttemptLifecycleStateV1Test {

    @Test
    fun firstExplicitExitAllowsOnlyTheSingleReturn() {
        val state = OnlineAssessmentAttemptLifecycleStateV1(
            attemptId = "attempt",
            status = "IN_PROGRESS",
            explicitExitCount = 1,
            canReturn = true,
        )

        assertTrue(state.canReturn)
        assertFalse(state.canExplicitlyExit)
        assertFalse(state.isClosedByExit)
    }

    @Test
    fun recordedReturnAllowsExactlyOneMoreExplicitExit() {
        val state = OnlineAssessmentAttemptLifecycleStateV1(
            attemptId = "attempt",
            status = "IN_PROGRESS",
            explicitExitCount = 1,
            returnRecorded = true,
        )

        assertFalse(state.canReturn)
        assertTrue(state.canExplicitlyExit)
        assertFalse(state.isClosedByExit)
    }

    @Test
    fun secondExplicitExitIsTerminalAndCannotBeEdited() {
        val state = OnlineAssessmentAttemptLifecycleStateV1(
            attemptId = "attempt",
            status = "CLOSED_BY_EXIT",
            explicitExitCount = 2,
            closeReason = "SECOND_EXPLICIT_EXIT",
        )

        assertTrue(state.isClosedByExit)
        assertFalse(state.canReturn)
        assertFalse(state.canExplicitlyExit)
    }

    @Test
    fun expiredAttemptCannotStartAnotherExplicitExit() {
        val state = OnlineAssessmentAttemptLifecycleStateV1(
            attemptId = "attempt",
            status = "EXPIRED",
            explicitExitCount = 0,
            deadlineExpired = true,
        )

        assertFalse(state.canExplicitlyExit)
        assertFalse(state.isClosedByExit)
    }

    @Test
    fun deadlineExpiredInProgressSessionCannotRecordAnotherExit() {
        val state = OnlineAssessmentAttemptLifecycleStateV1(
            attemptId = "attempt",
            status = "IN_PROGRESS",
            explicitExitCount = 1,
            deadlineExpired = true,
            canReturn = true,
        )

        assertFalse(state.canExplicitlyExit)
    }

    @Test
    fun returnIsNotAllowedAfterTheServerDeadline() {
        val state = OnlineAssessmentAttemptLifecycleStateV1(
            attemptId = "attempt",
            status = "IN_PROGRESS",
            explicitExitCount = 1,
            deadlineExpired = true,
            canReturn = false,
            returnRecorded = false,
        )

        assertFalse(state.canReturn)
        assertFalse(state.canExplicitlyExit)
    }
}
