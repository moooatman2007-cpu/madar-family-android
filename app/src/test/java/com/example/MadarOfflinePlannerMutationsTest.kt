package com.example.data

import com.example.domain.model.StudentPersonalItem
import com.example.domain.model.StudentPersonalItemType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MadarOfflinePlannerMutationsTest {

    @Test
    fun `queued create and completion overlay cached planner after process restart`() {
        val created = OfflineMutationRecord(
            payload = OfflineMutationPayload(
                id = "mutation-create",
                accountId = "student-account",
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_SAVE_STUDENT_PERSONAL_ITEM,
                createdAtMillis = 1_700_000_000_000L,
                boundStudentId = "student-1",
                personalItemId = "00000000-0000-0000-0000-000000000101",
                personalItemType = "TASK",
                personalItemTitle = "مراجعة الوحدة الأولى",
                personalItemDetails = "حل الأسئلة",
                personalItemDueAt = "2026-12-20T18:00:00Z",
            ),
            attemptCount = 0,
        )
        val completed = OfflineMutationRecord(
            payload = OfflineMutationPayload(
                id = "mutation-complete",
                accountId = "student-account",
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_SET_STUDENT_PERSONAL_ITEM_COMPLETED,
                createdAtMillis = 1_700_000_000_100L,
                boundStudentId = "student-1",
                personalItemId = "00000000-0000-0000-0000-000000000101",
                personalItemCompleted = true,
            ),
            attemptCount = 1,
        )

        val merged = overlayPendingStudentPlannerMutations(
            serverItems = emptyList(),
            pendingMutations = listOf(completed, created),
            boundStudentId = "student-1",
        )

        assertEquals(1, merged.size)
        assertEquals("مراجعة الوحدة الأولى", merged.single().title)
        assertEquals(StudentPersonalItemType.TASK, merged.single().type)
        assertTrue(merged.single().isCompleted)
        assertTrue(merged.single().isPendingSync)
    }

    @Test
    fun `queued update and delete apply in order without touching another student`() {
        val base = StudentPersonalItem(
            id = "00000000-0000-0000-0000-000000000202",
            type = StudentPersonalItemType.NOTE,
            title = "ملاحظة قديمة",
        )
        val update = OfflineMutationRecord(
            payload = OfflineMutationPayload(
                id = "mutation-update",
                accountId = "student-account",
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_SAVE_STUDENT_PERSONAL_ITEM,
                createdAtMillis = 100L,
                boundStudentId = "student-1",
                personalItemId = base.id,
                personalItemType = "NOTE",
                personalItemTitle = "ملاحظة معدلة",
            ),
            attemptCount = 0,
        )
        val delete = OfflineMutationRecord(
            payload = OfflineMutationPayload(
                id = "mutation-delete",
                accountId = "student-account",
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_DELETE_STUDENT_PERSONAL_ITEM,
                createdAtMillis = 200L,
                boundStudentId = "student-1",
                personalItemId = base.id,
            ),
            attemptCount = 0,
        )
        val otherStudent = OfflineMutationRecord(
            payload = OfflineMutationPayload(
                id = "mutation-other-student",
                accountId = "student-account",
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_SAVE_STUDENT_PERSONAL_ITEM,
                createdAtMillis = 300L,
                boundStudentId = "student-2",
                personalItemId = "00000000-0000-0000-0000-000000000203",
                personalItemType = "TASK",
                personalItemTitle = "لا تظهر لهذا الطالب",
            ),
            attemptCount = 0,
        )

        val merged = overlayPendingStudentPlannerMutations(
            serverItems = listOf(base),
            pendingMutations = listOf(otherStudent, delete, update),
            boundStudentId = "student-1",
        )

        assertTrue(merged.isEmpty())
    }

    @Test
    fun `queued item is visible only in the matching student scope`() {
        val pending = OfflineMutationRecord(
            payload = OfflineMutationPayload(
                id = "mutation-scope",
                accountId = "student-account",
                role = "STUDENT",
                operationType = MadarOfflineOutbox.OP_SAVE_STUDENT_PERSONAL_ITEM,
                createdAtMillis = 100L,
                boundStudentId = "student-1",
                personalItemId = "00000000-0000-0000-0000-000000000301",
                personalItemType = "REMINDER",
                personalItemTitle = "موعد المراجعة",
            ),
            attemptCount = 0,
        )

        assertTrue(
            overlayPendingStudentPlannerMutations(
                serverItems = emptyList(),
                pendingMutations = listOf(pending),
                boundStudentId = "student-2",
            ).isEmpty(),
        )
    }
}
