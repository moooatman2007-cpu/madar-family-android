package com.example.data

import android.content.Context
import android.util.Base64
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.repository.SupabaseAuthRepository
import com.example.data.repository.SupabaseParentRepository
import com.example.data.repository.SupabaseStudentRepository
import com.example.data.repository.StudentChatGroupsRepository
import com.example.data.remote.StudentPersonalItemDto
import com.example.core.util.OnlineExamV2AutosaveStore
import com.example.domain.model.AccountRole
import com.example.domain.model.EssayAnswerPage
import com.example.domain.model.ExamSubmitReason
import com.example.domain.model.QuestionAnswerDraft
import com.example.domain.model.MessageAttachment
import com.example.domain.model.OnlineAssessmentV2
import com.example.domain.model.ScreenUiState
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Refreshes previously cached reads using the currently authenticated user session.
 * The CONNECTED constraint means WorkManager holds this request while offline and runs it
 * after Android reports a validated network. It never uses service_role credentials.
 */
class MadarOfflineSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        SupabaseClientProvider.init(applicationContext)
        if (!SupabaseClientProvider.isConfigured) return Result.success()

        return try {
            val authRepository = SupabaseAuthRepository()
            val session = authRepository.restoreVerifiedSession() ?: return Result.success()

            // Drain queued writes first. Every operation is bound to the exact authenticated
            // account and role that created it; RPC/RLS still revalidates authorization.
            drainOfflineMutations(session)

            when (session.role) {
                AccountRole.PARENT -> refreshParentData()
                AccountRole.STUDENT -> refreshStudentData(session.boundStudentId ?: return Result.success())
            }

            MadarOfflineCache.purgeExpiredSnapshots()
            Result.success()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (MadarOfflineCache.isConnectivityFailure(error)) {
                Result.retry()
            } else {
                // Authorization/schema errors should not loop as network retries.
                Result.failure()
            }
        }
    }

    private suspend fun drainOfflineMutations(session: com.example.domain.model.VerifiedAccountSession) {
        val client = SupabaseClientProvider.client
        val records = MadarOfflineCache.pendingMutations(session.userId, session.role.name)

        for (record in records) {
            val payload = record.payload
            if (
                payload.accountId != session.userId ||
                payload.role != session.role.name ||
                (session.role == AccountRole.STUDENT && payload.boundStudentId != session.boundStudentId) ||
                (session.role == AccountRole.PARENT && payload.boundStudentId != null)
            ) {
                MadarOfflineCache.failMutation(payload.id, "SESSION_SCOPE_MISMATCH")
                continue
            }

            try {
                when (payload.operationType) {
                    MadarOfflineOutbox.OP_MARK_NOTIFICATION_READ -> {
                        val notificationId = payload.notificationId ?: error("Missing notification id.")
                        client.postgrest.rpc(
                            function = "mark_family_notification_read",
                            parameters = buildJsonObject { put("p_notification_id", notificationId) },
                        )
                    }

                    MadarOfflineOutbox.OP_UPDATE_NOTIFICATION_PREFERENCES -> {
                        if (session.role == AccountRole.STUDENT && payload.boundStudentId != session.boundStudentId) {
                            error("Notification preferences belong to a different student session.")
                        }
                        val attendance = payload.preferenceAttendanceEnabled
                            ?: error("Missing attendance notification preference.")
                        val homework = payload.preferenceHomeworkEnabled
                            ?: error("Missing homework notification preference.")
                        val exams = payload.preferenceExamsEnabled
                            ?: error("Missing exam notification preference.")
                        val recitations = payload.preferenceRecitationsEnabled
                        val announcements = payload.preferenceAnnouncementsEnabled
                            ?: error("Missing announcement notification preference.")
                        val payments = payload.preferencePaymentsEnabled
                            ?: error("Missing payment notification preference.")
                        val importantAlerts = payload.preferenceImportantAlertsEnabled
                            ?: error("Missing important-alert notification preference.")
                        client.postgrest.rpc(
                            function = "update_notification_preferences",
                            parameters = buildJsonObject {
                                put("p_attendance_enabled", attendance)
                                put("p_homework_enabled", homework)
                                put("p_exams_enabled", exams)
                                put("p_recitations_enabled", recitations)
                                put("p_announcements_enabled", announcements)
                                put("p_payments_enabled", payments)
                                put("p_important_alerts_enabled", importantAlerts)
                            },
                        )
                    }

                    MadarOfflineOutbox.OP_MARK_FAMILY_THREAD_READ -> {
                        val threadId = payload.threadId ?: error("Missing family message thread id.")
                        client.postgrest.rpc(
                            function = "mark_family_thread_read",
                            parameters = buildJsonObject { put("p_thread_id", threadId) },
                        )
                    }

                    MadarOfflineOutbox.OP_MARK_STUDENT_CHAT_GROUP_READ -> {
                        if (session.role != AccountRole.STUDENT) {
                            error("Student group read receipts are only valid for a student session.")
                        }
                        val groupId = payload.chatGroupId ?: error("Missing student chat group id.")
                        client.postgrest.rpc(
                            function = "mark_teacher_chat_group_read",
                            parameters = buildJsonObject { put("p_group_id", groupId) },
                        )
                    }

                    MadarOfflineOutbox.OP_SEND_FAMILY_MESSAGE -> {
                        val threadId = payload.threadId ?: error("Missing message thread id.")
                        val body = payload.body?.takeIf { it.isNotBlank() }
                            ?: error("Missing message body.")
                        val bytes = payload.fileContentBase64?.let { encoded ->
                            // Reject oversized queued data before Base64 decoding allocates the byte array.
                            val maxEncodedLength = ((MessageAttachment.MAX_BYTES + 2) / 3) * 4
                            require(encoded.length in 4..maxEncodedLength) {
                                "Invalid queued message attachment size."
                            }
                            Base64.decode(encoded, Base64.DEFAULT)
                        }
                        if (bytes != null && (payload.fileName.isNullOrBlank() || payload.mimeType.isNullOrBlank())) {
                            error("Incomplete message attachment payload.")
                        }

                        val path = if (bytes != null) {
                            require(bytes.size in 1..MessageAttachment.MAX_BYTES) {
                                "Invalid queued message attachment size."
                            }
                            val safeName = payload.fileName.orEmpty()
                                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                                .ifBlank { "attachment" }
                            val storagePath = threadId + "/" + session.userId + "/" + payload.id + "_" + safeName
                            try {
                                client.storage.from("family-message-attachments").upload(storagePath, bytes)
                            } catch (error: Throwable) {
                                // A retry can encounter the same deterministic object path after a
                                // previous upload succeeded but the message RPC timed out.
                                // Only that duplicate-object response is safe to continue past;
                                // other upload errors must stop before creating a dangling message.
                                if (!isAlreadyUploadedObject(error)) throw error
                            }
                            storagePath
                        } else {
                            null
                        }

                        val messageId = client.postgrest.rpc(
                                function = "send_family_message_idempotent",
                                parameters = buildJsonObject {
                                    put("p_thread_id", threadId)
                                    put("p_body", body)
                                    put("p_client_request_id", payload.id)
                                    if (path != null) put("p_attachment_path", path)
                                },
                            ).decodeAs<String>()

                        if (path != null) {
                            client.postgrest.rpc(
                                    function = "register_family_message_attachment",
                                    parameters = buildJsonObject {
                                        put("p_message_id", messageId)
                                        put("p_storage_path", path)
                                        put("p_file_name", payload.fileName.orEmpty().take(255))
                                        put("p_mime_type", payload.mimeType.orEmpty())
                                        put("p_byte_size", bytes!!.size)
                                    },
                            )
                        }
                    }

                    MadarOfflineOutbox.OP_SEND_STUDENT_CHAT_GROUP_MESSAGE -> {
                        if (session.role != AccountRole.STUDENT) {
                            error("Group chat messages are only valid for a student session.")
                        }
                        val groupId = payload.chatGroupId ?: error("Missing student chat group id.")
                        val body = payload.body?.trim()?.takeIf { it.isNotEmpty() }
                            ?: error("Missing student chat group message body.")
                        check(body.length <= 4000) { "Student chat group message is too long." }
                        val messageId = client.postgrest.rpc(
                            function = "send_teacher_chat_group_message",
                            parameters = buildJsonObject {
                                put("p_group_id", groupId)
                                put("p_body", body)
                                put("p_client_request_id", payload.id)
                                put("p_message_type", "text")
                            },
                        ).decodeAs<String>()
                        check(messageId.isNotBlank()) { "The server did not confirm the queued group message." }
                    }

                    MadarOfflineOutbox.OP_SAVE_STUDENT_PERSONAL_ITEM -> {
                        if (session.role != AccountRole.STUDENT) {
                            error("Personal planner writes are only valid for a student session.")
                        }
                        val itemId = payload.personalItemId ?: error("Missing planner item id.")
                        val itemType = payload.personalItemType ?: error("Missing planner item type.")
                        val title = payload.personalItemTitle?.takeIf { it.isNotBlank() }
                            ?: error("Missing planner item title.")
                        val saved = client.postgrest.rpc(
                            function = "save_student_personal_item",
                            parameters = buildJsonObject {
                                put("p_item_id", itemId)
                                put("p_item_type", itemType)
                                put("p_title", title)
                                put("p_details", payload.personalItemDetails)
                                put("p_subject_name", payload.personalItemSubjectName)
                                put("p_due_at", payload.personalItemDueAt)
                                put("p_remind_at", payload.personalItemRemindAt)
                            },
                        ).decodeList<StudentPersonalItemDto>().firstOrNull()
                            ?: error("The server did not confirm the queued planner item.")
                        check(saved.id == itemId) { "The server returned a different planner item id." }
                    }

                    MadarOfflineOutbox.OP_SET_STUDENT_PERSONAL_ITEM_COMPLETED -> {
                        if (session.role != AccountRole.STUDENT) {
                            error("Personal planner writes are only valid for a student session.")
                        }
                        val itemId = payload.personalItemId ?: error("Missing planner item id.")
                        val completed = payload.personalItemCompleted
                            ?: error("Missing planner completion state.")
                        val updated = client.postgrest.rpc(
                            function = "set_student_personal_item_completed",
                            parameters = buildJsonObject {
                                put("p_item_id", itemId)
                                put("p_is_completed", completed)
                            },
                        ).decodeAs<Boolean>()
                        check(updated) { "The queued planner item is no longer available to this student." }
                    }

                    MadarOfflineOutbox.OP_DELETE_STUDENT_PERSONAL_ITEM -> {
                        if (session.role != AccountRole.STUDENT) {
                            error("Personal planner writes are only valid for a student session.")
                        }
                        val itemId = payload.personalItemId ?: error("Missing planner item id.")
                        client.postgrest.rpc(
                            function = "delete_student_personal_item_idempotent",
                            parameters = buildJsonObject { put("p_item_id", itemId) },
                        ).decodeAs<Boolean>()
                    }

                    MadarOfflineOutbox.OP_SUBMIT_STUDENT_HOMEWORK -> {
                        if (session.role != AccountRole.STUDENT) {
                            error("Homework submission is only valid for a student session.")
                        }
                        val studentId = session.boundStudentId ?: error("Missing verified student binding.")
                        val homeworkId = payload.homeworkId ?: error("Missing homework id.")
                        val bytes = payload.fileContentBase64?.let { Base64.decode(it, Base64.DEFAULT) }
                            ?: error("Missing queued homework file.")
                        require(bytes.size in 1..5_242_880) { "Invalid queued homework file size." }
                        val mimeType = payload.mimeType ?: error("Missing homework file type.")
                        val extension = when (mimeType) {
                            "image/jpeg" -> "jpg"
                            "image/png" -> "png"
                            "image/webp" -> "webp"
                            "application/pdf" -> "pdf"
                            else -> error("Unsupported queued homework file type.")
                        }
                        val safeName = payload.fileName.orEmpty()
                            .replace(Regex("[^A-Za-z0-9._-]"), "_")
                            .take(100)
                            .ifBlank { "submission" }
                        val storagePath = studentId + "/" + homeworkId + "/" + session.userId +
                            "/" + payload.id + "_" + safeName + "." + extension
                        val bucket = client.storage.from("family-homework-submissions")
                        var uploadError: Throwable? = null
                        try {
                            bucket.upload(storagePath, bytes)
                        } catch (error: Throwable) {
                            uploadError = error
                        }

                        try {
                            client.postgrest.rpc(
                                function = "submit_student_homework",
                                parameters = buildJsonObject {
                                    put("p_homework_id", homeworkId)
                                    put("p_storage_path", storagePath)
                                    put("p_file_name", payload.fileName.orEmpty().take(255))
                                    put("p_mime_type", mimeType)
                                    put("p_byte_size", bytes.size)
                                },
                            ).decodeAs<String>()
                        } catch (error: Throwable) {
                            val failedUpload = uploadError
                            if (failedUpload != null && MadarOfflineCache.isConnectivityFailure(failedUpload)) {
                                throw failedUpload
                            }
                            throw error
                        }
                    }

                    MadarOfflineOutbox.OP_SUBMIT_STUDENT_ONLINE_ASSESSMENT -> {
                        if (session.role != AccountRole.STUDENT) {
                            error("Online assessment submission is only valid for a student session.")
                        }
                        val studentId = session.boundStudentId
                            ?: error("Missing verified student binding.")
                        val targetId = payload.onlineAssessmentTargetId
                            ?: error("Missing online assessment target id.")
                        val attemptId = payload.onlineAssessmentAttemptId
                            ?: error("Missing online assessment attempt id.")
                        require(payload.boundStudentId == studentId) {
                            "Queued online assessment belongs to a different student."
                        }
                        require(payload.id == attemptId) {
                            "Queued online assessment attempt id does not match its idempotency key."
                        }
                        val metadata = payload.onlineAssessmentDocuments
                        require(metadata.size in 1..20) { "Invalid queued online assessment document count." }
                        require(metadata.sumOf { it.byteSize.toLong() } <= 50L * 1024L * 1024L) {
                            "Queued online assessment exceeds the total upload limit."
                        }
                        val bucket = client.storage.from("madar-assessment-submissions")
                        val documents = metadata.mapIndexed { index, document ->
                            require(document.byteSize in 1..MessageAttachment.MAX_BYTES) {
                                "Invalid queued online assessment document size."
                            }
                            require(document.sha256.matches(Regex("^[0-9a-f]{64}$"))) {
                                "Invalid queued online assessment document hash."
                            }
                            val bytes = MadarOfflineCache.readPendingAssessmentDocument(attemptId, index + 1)
                            require(bytes.size == document.byteSize) {
                                "Queued online assessment document size changed."
                            }
                            val digest = MessageDigest.getInstance("SHA-256")
                                .digest(bytes)
                                .joinToString("") { byte -> "%02x".format(byte) }
                            require(digest == document.sha256) {
                                "Queued online assessment document integrity check failed."
                            }
                            val extension = when (document.mimeType.lowercase()) {
                                "image/jpeg" -> "jpg"
                                "image/png" -> "png"
                                "image/webp" -> "webp"
                                "application/pdf" -> "pdf"
                                else -> error("Unsupported queued online assessment document type.")
                            }
                            val storagePath = session.userId + "/" + targetId + "/" + attemptId +
                                "/" + (index + 1) + "_" + digest + "." + extension
                            try {
                                bucket.upload(storagePath, bytes)
                            } catch (error: Throwable) {
                                if (!isAlreadyUploadedObject(error)) throw error
                            }
                            buildJsonObject {
                                put("document_number", index + 1)
                                put("storage_path", storagePath)
                                put("original_file_name", document.fileName.take(255))
                                put("mime_type", document.mimeType.lowercase())
                                put("byte_size", bytes.size)
                                put("sha256", digest)
                            }
                        }
                        client.postgrest.rpc(
                            function = "submit_student_online_assessment",
                            parameters = buildJsonObject {
                                put("p_target_id", targetId)
                                put("p_attempt_id", attemptId)
                                put("p_documents", buildJsonArray { documents.forEach { add(it) } })
                            },
                        ).decodeAs<String>()
                    }

                    MadarOfflineOutbox.OP_UPLOAD_ONLINE_ASSESSMENT_ESSAY_PAGE_V2 -> {
                        if (session.role != AccountRole.STUDENT) {
                            error("V2 essay page upload is only valid for a student session.")
                        }
                        val studentId = session.boundStudentId
                            ?: error("Missing verified student binding.")
                        val targetId = payload.onlineAssessmentTargetId
                            ?: error("Missing V2 target id.")
                        val attemptId = payload.onlineAssessmentAttemptId
                            ?: error("Missing V2 attempt id.")
                        require(payload.boundStudentId == studentId) {
                            "Queued V2 essay page belongs to a different student."
                        }
                        val pages = payload.v2EssayPagesJson
                            ?.takeIf { it.isNotBlank() }
                            ?.let { ExamV2PhotoStorageBridge.decodeJson<List<ExamV2PhotoStorageBridge.OutboxEssayPageV2>>(it) }
                            ?: error("Missing V2 essay page upload payload.")
                        MadarOfflineOutbox.validateOutboxEssayPageUploadV2(pages)
                        val queuedPage = pages.single()
                        val storedSession = OnlineExamV2AutosaveStore.load(applicationContext, studentId, targetId)
                            ?: throw java.io.IOException("ESSAY_PAGE_SESSION_UNAVAILABLE")
                        require(storedSession.studentId == studentId &&
                            storedSession.targetId == targetId &&
                            storedSession.attemptId == attemptId) {
                            "ESSAY_PAGE_SESSION_SCOPE_MISMATCH"
                        }

                        // A removed page is not uploaded. The encrypted local session is authoritative.
                        val page = storedSession.answersByQuestionId.values.flatMap { it.essayPages }
                            .firstOrNull { it.pageId == queuedPage.pageId }
                        if (page != null) {
                            require(page.questionId == queuedPage.questionId &&
                                page.pageOrder == queuedPage.pageOrder &&
                                page.localPath == queuedPage.localPath &&
                                (queuedPage.sha256.isBlank() || page.sha256 == queuedPage.sha256)) {
                                "ESSAY_PAGE_OUTBOX_IDENTITY_MISMATCH"
                            }
                            val confirmed = page.uploadConfirmed && page.isUploaded &&
                                !page.uploadedStoragePath.isNullOrBlank() &&
                                page.syncState == EssayAnswerPage.SYNC_STATE_CONFIRMED
                            if (!confirmed) {
                                val uploaded = SupabaseStudentRepository(studentId)
                                    .uploadStudentOnlineAssessmentEssayPageV1(targetId, attemptId, page)
                                    .getOrElse {
                                        throw java.io.IOException("ESSAY_PAGE_BACKGROUND_UPLOAD_RETRY_PENDING", it)
                                    }
                                require(uploaded.pageId == page.pageId &&
                                    uploaded.questionId == page.questionId &&
                                    uploaded.pageOrder == page.pageOrder &&
                                    uploaded.uploadConfirmed && uploaded.isUploaded &&
                                    !uploaded.uploadedStoragePath.isNullOrBlank() &&
                                    uploaded.syncState == EssayAnswerPage.SYNC_STATE_CONFIRMED) {
                                    "ESSAY_PAGE_BACKGROUND_RECEIPT_INVALID"
                                }

                                val latest = OnlineExamV2AutosaveStore.load(applicationContext, studentId, targetId)
                                    ?: throw java.io.IOException("ESSAY_PAGE_SESSION_DISAPPEARED")
                                require(latest.attemptId == attemptId) {
                                    "ESSAY_PAGE_SESSION_CHANGED_DURING_UPLOAD"
                                }
                                val stillPresent = latest.answersByQuestionId.values.flatMap { it.essayPages }
                                    .firstOrNull { it.pageId == uploaded.pageId }
                                if (stillPresent != null) {
                                    require(stillPresent.questionId == uploaded.questionId &&
                                        stillPresent.pageOrder == uploaded.pageOrder &&
                                        stillPresent.localPath == uploaded.localPath) {
                                        "ESSAY_PAGE_CHANGED_DURING_UPLOAD"
                                    }
                                    val updated = OnlineExamV2AutosaveStore.updateQuestionDraft(
                                        latest,
                                        uploaded.questionId,
                                    ) { draft ->
                                        draft.copy(essayPages = draft.essayPages.map {
                                            if (it.pageId == uploaded.pageId) uploaded else it
                                        })
                                    }
                                    OnlineExamV2AutosaveStore.save(applicationContext, updated).getOrElse {
                                        throw java.io.IOException("ESSAY_PAGE_RECEIPT_LOCAL_PERSIST_FAILED", it)
                                    }
                                }
                            }
                        }
                    }

                    MadarOfflineOutbox.OP_SAVE_ONLINE_ASSESSMENT_ANSWERS_V2 -> {
                        if (session.role != AccountRole.STUDENT) {
                            error("V2 exam answer save is only valid for a student session.")
                        }
                        val attemptId = payload.onlineAssessmentAttemptId
                            ?: error("Missing V2 attempt id.")
                        val answersRaw = payload.v2AnswersJson
                            ?: error("Missing V2 answers payload.")
                        val answers = ExamV2PhotoStorageBridge
                            .decodeJson<List<ExamV2PhotoStorageBridge.OutboxAnswerV2>>(answersRaw)
                        MadarOfflineOutbox.validateOutboxAnswersV2(answers)

                        client.postgrest.rpc(
                            function = "save_student_online_assessment_answers_v2",
                            parameters = buildJsonObject {
                                put("p_attempt_id", attemptId)
                                put("p_current_question_index", payload.v2CurrentQuestionIndex ?: 0)
                                put(
                                    "p_answers",
                                    buildJsonArray {
                                        answers.forEach { a ->
                                            add(
                                                buildJsonObject {
                                                    put("question_id", a.questionId)
                                                    put(
                                                        "selected_option_id",
                                                        a.selectedOptionId?.takeIf { it.isNotBlank() }?.let(::JsonPrimitive)
                                                            ?: JsonNull,
                                                    )
                                                    put(
                                                        "short_answer_text",
                                                        if (!a.selectedOptionId.isNullOrBlank()) "" else a.shortAnswerText,
                                                    )
                                                    put("flagged_for_review", a.flaggedForReview)
                                                },
                                            )
                                        }
                                    },
                                )
                            },
                        )
                    }

                    MadarOfflineOutbox.OP_SUBMIT_ONLINE_ASSESSMENT_V2 -> {
                        if (session.role != AccountRole.STUDENT) {
                            error("V2 exam submission is only valid for a student session.")
                        }
                        val studentId = session.boundStudentId
                            ?: error("Missing verified student binding.")
                        val targetId = payload.onlineAssessmentTargetId
                            ?: error("Missing V2 target id.")
                        val attemptId = payload.onlineAssessmentAttemptId
                            ?: error("Missing V2 attempt id.")
                        val idempotencyKey = payload.v2IdempotencyKey
                            ?: error("Missing V2 idempotency key.")
                        val submitReason = payload.v2SubmitReason
                            ?.takeIf { it == "MANUAL" || it == "AUTO_TIMEOUT" }
                            ?: error("Invalid V2 submit reason.")
                        require(payload.boundStudentId == studentId) {
                            "Queued V2 exam belongs to a different student."
                        }
                        val answers = ExamV2PhotoStorageBridge
                            .decodeJson<List<ExamV2PhotoStorageBridge.OutboxAnswerV2>>(
                                payload.v2AnswersJson ?: error("Missing V2 answers payload."),
                            )
                        MadarOfflineOutbox.validateOutboxAnswersV2(answers)

                        val essayPages = payload.v2EssayPagesJson
                            ?.takeIf { it.isNotBlank() }
                            ?.let { raw ->
                                ExamV2PhotoStorageBridge
                                    .decodeJson<List<ExamV2PhotoStorageBridge.OutboxEssayPageV2>>(raw)
                            }.orEmpty()
                        MadarOfflineOutbox.validateOutboxEssayPagesV2(essayPages)

                        // Best-effort draft save before final submit when MANUAL.
                        // Never abort AUTO_TIMEOUT if server rejects late draft save.
                        if (submitReason == "MANUAL") {
                            runCatching {
                                client.postgrest.rpc(
                                    function = "save_student_online_assessment_answers_v2",
                                    parameters = buildJsonObject {
                                        put("p_attempt_id", attemptId)
                                        put("p_current_question_index", payload.v2CurrentQuestionIndex ?: 0)
                                        put(
                                            "p_answers",
                                            buildJsonArray {
                                                answers.forEach { a ->
                                                    add(
                                                        buildJsonObject {
                                                            put("question_id", a.questionId)
                                                            put(
                                                                "selected_option_id",
                                                                a.selectedOptionId?.takeIf { it.isNotBlank() }
                                                                    ?.let(::JsonPrimitive) ?: JsonNull,
                                                            )
                                                            put(
                                                                "short_answer_text",
                                                                if (!a.selectedOptionId.isNullOrBlank()) "" else a.shortAnswerText,
                                                            )
                                                            put("flagged_for_review", a.flaggedForReview)
                                                        },
                                                    )
                                                }
                                            },
                                        )
                                    },
                                )
                            }
                        }

                        // Reuse the same production repository contract as the online screen.
                        // This prevents the offline/force-stop path from bypassing page upload
                        // confirmations, the question Manifest RPC or the Worker dispatch gate.
                        val studentRepository = SupabaseStudentRepository(studentId)
                        val domainPages = essayPages.map { page ->
                            EssayAnswerPage(
                                pageId = page.pageId,
                                questionId = page.questionId,
                                localPath = page.localPath,
                                pageOrder = page.pageOrder,
                                uploadRequestKey = page.pageId,
                                mimeType = page.mimeType,
                                byteSize = page.byteSize,
                                sha256 = page.sha256,
                                originalFileName = page.originalFileName,
                                uploadedStoragePath = page.storagePath.takeIf { it.isNotBlank() },
                                isUploaded = page.isUploaded,
                                uploadConfirmed = page.uploadConfirmed,
                                syncState = if (page.uploadConfirmed && page.isUploaded && page.storagePath.isNotBlank()) {
                                    EssayAnswerPage.SYNC_STATE_CONFIRMED
                                } else {
                                    EssayAnswerPage.SYNC_STATE_PENDING_RETRY
                                },
                            )
                        }
                        val domainAnswers = answers.map { answer ->
                            QuestionAnswerDraft(
                                questionId = answer.questionId,
                                selectedOptionId = answer.selectedOptionId,
                                shortAnswerText = answer.shortAnswerText,
                                flaggedForReview = answer.flaggedForReview,
                            )
                        }
                        val reason = if (submitReason == ExamSubmitReason.AUTO_TIMEOUT.wireValue) {
                            ExamSubmitReason.AUTO_TIMEOUT
                        } else {
                            ExamSubmitReason.MANUAL
                        }

                        // Submission RPC first. It retains its original attempt/idempotency key.
                        // AUTO_TIMEOUT upload is best-effort here; the explicit recovery below
                        // retries every page and will not proceed to Finalize on any upload error.
                        val confirmedAttemptId = studentRepository.submitStudentOnlineAssessmentV2(
                            targetId = targetId,
                            attemptId = attemptId,
                            idempotencyKey = idempotencyKey,
                            reason = reason,
                            answers = domainAnswers,
                            essayPages = domainPages,
                        ).getOrElse { throw it }

                        val serverConfirmedPages = domainPages.map { page ->
                            studentRepository.uploadStudentOnlineAssessmentEssayPageV1(
                                targetId = targetId,
                                attemptId = confirmedAttemptId,
                                page = page,
                            ).getOrElse {
                                throw java.io.IOException("ESSAY_PAGE_UPLOAD_RETRY_PENDING", it)
                            }
                        }

                        // The Repository validates the exact Production RPC counts and missing
                        // page orders, then dispatches the Worker once. Any incomplete/failed
                        // manifest remains retryable in the encrypted outbox and keeps local
                        // encrypted page/session files untouched.
                        studentRepository.finalizeStudentOnlineAssessmentQuestionPageManifestsV1(
                            attemptId = confirmedAttemptId,
                            pages = serverConfirmedPages,
                        ).getOrElse {
                            throw java.io.IOException("QUESTION_MANIFEST_FINALIZATION_RETRY_PENDING", it)
                        }

                        domainPages.forEach { page ->
                            MadarOfflineCache.completeMutation(
                                MadarOfflineOutbox.essayPageUploadMutationId(studentId, attemptId, page.pageId),
                            )
                        }

                        // Cleanup is permitted only after complete server manifest confirmation.
                        OnlineExamV2AutosaveStore.clearAfterServerConfirmation(
                            context = applicationContext,
                            studentId = studentId,
                            targetId = targetId,
                            attemptId = attemptId,
                            serverConfirmedReceipt = true,
                        )
                    }

                    else -> error("Unsupported queued operation: " + payload.operationType)
                }

                MadarOfflineCache.completeMutation(payload.id)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                if (MadarOfflineCache.isConnectivityFailure(error)) {
                    MadarOfflineCache.retryMutation(payload.id)
                    throw error
                }
                // Do not retry authorization, validation, or stale-resource failures forever.
                // The encrypted row remains marked FAILED and is never replayed under another account.
                MadarOfflineCache.failMutation(
                    payload.id,
                    error.javaClass.simpleName.ifBlank { "PERMANENT_FAILURE" },
                )
            }
        }
    }

    private suspend fun refreshParentData() {
        val repository = SupabaseParentRepository()
        requireRemoteSuccess(repository.getParentAccount(), "parent profile")
        val childrenState = repository.getChildren()
        requireRemoteSuccess(childrenState, "children")
        val childList = (childrenState as? ScreenUiState.Success)?.data.orEmpty()

        requireRemoteSuccess(repository.getAllTeachers(), "teachers")
        requireRemoteSuccess(repository.getWeeklySchedule(), "weekly schedule")
        requireRemoteSuccess(repository.getPaymentRecords(null), "payments")
        requireRemoteSuccess(repository.getPaymentReceipts(null), "payment receipts")
        requireRemoteSuccess(repository.getAnnouncements(null), "announcements")
        requireRemoteSuccess(repository.getNotifications(), "notifications")
        val parentMessageThreads = repository.getMessageThreads(null)
        requireRemoteSuccess(parentMessageThreads, "message threads")
        (parentMessageThreads as? ScreenUiState.Success)?.data.orEmpty().take(30).forEach { thread ->
            repository.getMessageThread(thread.id)
        }
        requireRemoteSuccess(repository.getPendingLinkRequests(), "pending link requests")
        requireRemoteSuccess(repository.getFamilyRelations(), "family relations")

        childList.forEach { child ->
            requireRemoteSuccess(repository.getTeachersForStudent(child.id), "child teachers")
            requireRemoteSuccess(repository.getRecentActivities(child.id), "recent activities")
            requireRemoteSuccess(repository.getUpcomingScheduleItems(child.id), "upcoming schedule")
            requireRemoteSuccess(repository.getAttendanceRecords(child.id), "attendance")
            requireRemoteSuccess(repository.getHomeworkTasks(child.id), "homework")
            requireRemoteSuccess(repository.getExamResults(child.id), "exams")
            requireRemoteSuccess(repository.getParentOnlineAssessmentResults(child.id), "online assessment results")
            requireRemoteSuccess(repository.getSubjectProgressSeries(child.id), "academic progress")
            requireRemoteSuccess(repository.getTeacherEvaluations(child.id), "teacher evaluations")
            requireRemoteSuccess(repository.getAcademicReports(child.id), "academic reports")
        }
    }

    private suspend fun refreshStudentData(studentId: String) {
        val repository = SupabaseStudentRepository(studentId)
        requireRemoteSuccess(repository.getStudentProfile(), "student profile")
        requireRemoteSuccess(repository.getLinkedTeachers(), "student teachers")
        requireRemoteSuccess(repository.getRecentActivities(), "student activities")
        requireRemoteSuccess(repository.getUpcomingScheduleItems(), "student schedule")
        requireRemoteSuccess(repository.getAttendanceRecords(), "student attendance")
        requireRemoteSuccess(repository.getHomeworkTasks(), "student homework")
        requireRemoteSuccess(repository.getStudentHomeworkSubmissions(), "student homework submissions")
        requireRemoteSuccess(repository.getStudentLearningMaterials(), "student learning materials")
        requireRemoteSuccess(repository.getExamResults(), "student exams")
        requireRemoteSuccess(repository.getStudentOnlineAssessments(), "student online assessments")
        requireRemoteSuccess(repository.getSubjectProgressSeries(), "student progress")
        requireRemoteSuccess(repository.getTeacherEvaluations(), "student evaluations")
        requireRemoteSuccess(repository.getAcademicReports(), "student reports")
        requireRemoteSuccess(repository.getWeeklySchedule(), "student weekly schedule")
        requireRemoteSuccess(repository.getAnnouncements(), "student announcements")
        requireRemoteSuccess(repository.getNotifications(), "student notifications")
        requireRemoteSuccess(repository.getPaymentReceipts(), "student payment receipts")
        requireRemoteSuccess(repository.getStudentPersonalItems(), "student personal planner")
        val studentMessageThreads = repository.getMessageThreads()
        requireRemoteSuccess(studentMessageThreads, "student messages")
        (studentMessageThreads as? ScreenUiState.Success)?.data.orEmpty().take(30).forEach { thread ->
            repository.getMessageThread(thread.id).getOrThrow()
        }
        val studentChatGroups = StudentChatGroupsRepository()
        studentChatGroups.getGroups().forEach { group ->
            studentChatGroups.getMessages(group.groupId)
        }
    }

    private fun requireRemoteSuccess(state: ScreenUiState<*>, label: String) {
        when (state) {
            is ScreenUiState.Success -> if (state.isPartial) {
                throw java.io.IOException("Cached-only response while refreshing $label.")
            }
            is ScreenUiState.NoInternet -> throw java.io.IOException("Network unavailable while refreshing $label.")
            is ScreenUiState.Error -> error("Unable to refresh $label: ${state.description}")
            is ScreenUiState.NoPermission -> error("Permission denied while refreshing $label.")
            is ScreenUiState.DataUnavailable -> error("Data unavailable while refreshing $label.")
            is ScreenUiState.Empty -> Unit
            ScreenUiState.Loading -> Unit
        }
    }
}

object MadarOfflineSyncScheduler {
    private const val ONE_TIME_WORK_NAME = "madar-family-offline-refresh"
    private const val PERIODIC_WORK_NAME = "madar-family-periodic-refresh"

    fun schedule(context: Context) {
        val appContext = context.applicationContext
        val connected = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val oneTime = OneTimeWorkRequestBuilder<MadarOfflineSyncWorker>()
            .setConstraints(connected)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(ONE_TIME_WORK_NAME)
            .build()

        val periodic = PeriodicWorkRequestBuilder<MadarOfflineSyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(connected)
            .addTag(PERIODIC_WORK_NAME)
            .build()

        WorkManager.getInstance(appContext).enqueueUniqueWork(
            ONE_TIME_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            oneTime,
        )
        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            periodic,
        )
    }

    fun requestImmediateRefresh(context: Context) {
        val appContext = context.applicationContext
        val connected = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<MadarOfflineSyncWorker>()
            .setConstraints(connected)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(ONE_TIME_WORK_NAME)
            .build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            ONE_TIME_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}

private fun isAlreadyUploadedObject(error: Throwable): Boolean {
    var current: Throwable? = error
    while (current != null) {
        val message = current.message.orEmpty().lowercase()
        if (
            message.contains("already exists") ||
            message.contains("resource already exists") ||
            message.contains("object already exists")
        ) {
            return true
        }
        current = current.cause
    }
    return false
}
