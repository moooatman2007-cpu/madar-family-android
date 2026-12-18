package com.example.data

import com.example.domain.model.StudentPersonalItem
import com.example.domain.model.StudentPersonalItemType
import java.time.Instant

/**
 * Replays the active student's encrypted pending planner writes over the last server snapshot.
 * Only mutations created by the same authenticated student are considered.
 */
internal fun overlayPendingStudentPlannerMutations(
    serverItems: List<StudentPersonalItem>,
    pendingMutations: List<OfflineMutationRecord>,
    boundStudentId: String,
): List<StudentPersonalItem> {
    if (boundStudentId.isBlank() || pendingMutations.isEmpty()) return serverItems

    val items = serverItems.associateByTo(linkedMapOf()) { it.id }
    pendingMutations
        .asSequence()
        .map { it.payload }
        .filter {
            it.role == "STUDENT" &&
                it.boundStudentId == boundStudentId &&
                it.operationType in setOf(
                    MadarOfflineOutbox.OP_SAVE_STUDENT_PERSONAL_ITEM,
                    MadarOfflineOutbox.OP_SET_STUDENT_PERSONAL_ITEM_COMPLETED,
                    MadarOfflineOutbox.OP_DELETE_STUDENT_PERSONAL_ITEM,
                )
        }
        .sortedBy { it.createdAtMillis }
        .forEach { mutation ->
            val itemId = mutation.personalItemId ?: return@forEach
            when (mutation.operationType) {
                MadarOfflineOutbox.OP_SAVE_STUDENT_PERSONAL_ITEM -> {
                    val title = mutation.personalItemTitle?.trim()?.takeIf { it.isNotEmpty() }
                        ?: return@forEach
                    val type = runCatching {
                        StudentPersonalItemType.valueOf(mutation.personalItemType ?: "NOTE")
                    }.getOrDefault(StudentPersonalItemType.NOTE)
                    val previous = items[itemId]
                    val timestamp = Instant.ofEpochMilli(mutation.createdAtMillis).toString()
                    items[itemId] = StudentPersonalItem(
                        id = itemId,
                        type = type,
                        title = title,
                        details = mutation.personalItemDetails,
                        subjectName = mutation.personalItemSubjectName,
                        dueAt = mutation.personalItemDueAt,
                        remindAt = mutation.personalItemRemindAt,
                        isCompleted = previous?.isCompleted ?: false,
                        createdAt = previous?.createdAt?.takeIf { it.isNotBlank() } ?: timestamp,
                        updatedAt = timestamp,
                        isPendingSync = true,
                    )
                }

                MadarOfflineOutbox.OP_SET_STUDENT_PERSONAL_ITEM_COMPLETED -> {
                    val previous = items[itemId] ?: return@forEach
                    items[itemId] = previous.copy(
                        isCompleted = mutation.personalItemCompleted ?: false,
                        isPendingSync = true,
                    )
                }

                MadarOfflineOutbox.OP_DELETE_STUDENT_PERSONAL_ITEM -> {
                    items.remove(itemId)
                }
            }
        }

    return items.values.sortedWith(
        compareBy<StudentPersonalItem> { it.isCompleted }
            .thenBy { it.dueAt ?: it.createdAt },
    )
}
