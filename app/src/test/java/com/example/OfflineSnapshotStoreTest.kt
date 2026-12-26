package com.example.data

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.UnknownHostException

class OfflineSnapshotStoreTest {

    private class FakeCipher : AtRestCipher {
        override fun encrypt(plainText: ByteArray): ByteArray =
            plainText.map { (it.toInt() xor 0x33).toByte() }.toByteArray()

        override fun decrypt(cipherText: ByteArray): ByteArray = encrypt(cipherText)
    }

    private class MemoryDao : OfflineSnapshotDao {
        private val rows = linkedMapOf<Triple<String, String, String>, OfflineSnapshotEntity>()

        override suspend fun find(accountId: String, role: String, cacheKey: String): OfflineSnapshotEntity? =
            rows[Triple(accountId, role, cacheKey)]

        override suspend fun upsert(snapshot: OfflineSnapshotEntity) {
            rows[Triple(snapshot.accountId, snapshot.role, snapshot.cacheKey)] = snapshot
        }

        override suspend fun delete(accountId: String, role: String, cacheKey: String) {
            rows.remove(Triple(accountId, role, cacheKey))
        }

        override suspend fun purgeExpired(cutoffMillis: Long) {
            rows.entries.removeAll { it.value.updatedAtMillis < cutoffMillis }
        }

        override suspend fun deleteAccount(accountId: String) {
            rows.entries.removeAll { it.value.accountId == accountId }
            mutations.entries.removeAll { it.value.accountId == accountId }
        }

        override suspend fun latestSnapshotUpdatedAt(accountId: String, role: String): Long? =
            rows.values
                .filter { it.accountId == accountId && it.role == role }
                .maxOfOrNull { it.updatedAtMillis }

        private val mutations = linkedMapOf<String, OfflineMutationEntity>()

        override suspend fun enqueueMutation(mutation: OfflineMutationEntity) {
            mutations[mutation.id] = mutation
        }

        override suspend fun pendingMutations(
            accountId: String,
            role: String,
            limit: Int,
        ): List<OfflineMutationEntity> = mutations.values
            .filter { it.accountId == accountId && it.role == role && it.status == "PENDING" }
            .sortedBy { it.createdAtMillis }
            .take(limit)

        override suspend fun pendingMutationCount(accountId: String, role: String): Int =
            mutations.values.count { it.accountId == accountId && it.role == role && it.status == "PENDING" }

        override suspend fun deleteMutation(id: String) {
            mutations.remove(id)
        }

        override suspend fun incrementMutationAttempt(id: String) {
            mutations[id]?.let { mutations[id] = it.copy(attemptCount = it.attemptCount + 1) }
        }

        override suspend fun failMutation(id: String, errorCode: String) {
            mutations[id]?.let {
                mutations[id] = it.copy(status = "FAILED", lastErrorCode = errorCode)
            }
        }

        override suspend fun deleteMutationsForAccount(accountId: String) {
            mutations.entries.removeAll { it.value.accountId == accountId }
        }
    }

    @Test
    fun `successful remote reads are encrypted and then available offline to the same scope`() = runBlocking {
        val dao = MemoryDao()
        val store = OfflineSnapshotStore(dao, FakeCipher())
        val serializer = Int.serializer()
        val json = Json

        val online = store.readThrough(
            accountId = "parent-a",
            role = "PARENT",
            cacheKey = "children",
            serializer = serializer,
            json = json,
            maxAgeMillis = 60_000,
        ) { 42 }

        assertEquals(42, online.value)
        assertFalse(online.servedFromCache)

        val stored = dao.find("parent-a", "PARENT", "children")!!
        assertNotEquals("42", stored.encryptedPayload.decodeToString())
        assertEquals("42", FakeCipher().decrypt(stored.encryptedPayload).decodeToString())

        val offline = store.readThrough(
            accountId = "parent-a",
            role = "PARENT",
            cacheKey = "children",
            serializer = serializer,
            json = json,
            maxAgeMillis = 60_000,
        ) { throw UnknownHostException("network offline") }

        assertEquals(42, offline.value)
        assertTrue(offline.servedFromCache)
        assertEquals(stored.updatedAtMillis, offline.fetchedAtMillis)
    }

    @Test
    fun `direct offline reads return the encrypted snapshot without a remote request`() = runBlocking {
        val dao = MemoryDao()
        val store = OfflineSnapshotStore(dao, FakeCipher())
        val serializer = Int.serializer()
        store.readThrough("student-a", "STUDENT", "planner", serializer, Json, 60_000) { 17 }

        val cached = store.readCached(
            accountId = "student-a",
            role = "STUDENT",
            cacheKey = "planner",
            serializer = serializer,
            json = Json,
            maxAgeMillis = 60_000,
        )

        assertEquals(17, cached.value)
        assertTrue(cached.servedFromCache)
    }

    @Test
    fun `offline retention is longer than a short online refresh interval`() = runBlocking {
        val dao = MemoryDao()
        val cipher = FakeCipher()
        val serializer = Int.serializer()
        val now = System.currentTimeMillis()
        val store = OfflineSnapshotStore(dao, cipher)
        dao.upsert(
            OfflineSnapshotEntity(
                accountId = "student-a",
                role = "STUDENT",
                cacheKey = "homework-submissions",
                encryptedPayload = cipher.encrypt("23".encodeToByteArray()),
                updatedAtMillis = now - 2 * 60 * 1000L,
            ),
        )

        val cached = store.readCached(
            accountId = "student-a",
            role = "STUDENT",
            cacheKey = "homework-submissions",
            serializer = serializer,
            json = Json,
            maxAgeMillis = OFFLINE_SNAPSHOT_RETENTION_MILLIS,
        )

        assertEquals(23, cached.value)
        assertTrue(cached.servedFromCache)
    }

    @Test
    fun `offline cache never crosses account role or resource key boundaries`() = runBlocking {
        val dao = MemoryDao()
        val store = OfflineSnapshotStore(dao, FakeCipher())
        val serializer = Int.serializer()
        val json = Json

        store.readThrough("parent-a", "PARENT", "children", serializer, json, 60_000) { 1 }

        suspend fun assertMiss(account: String, role: String, key: String) {
            var thrown = false
            try {
                store.readThrough(account, role, key, serializer, json, 60_000) {
                    throw UnknownHostException("network offline")
                }
            } catch (_: UnknownHostException) {
                thrown = true
            }
            assertTrue(thrown)
        }

        assertMiss("parent-b", "PARENT", "children")
        assertMiss("parent-a", "STUDENT", "children")
        assertMiss("parent-a", "PARENT", "payments")
    }

    @Test
    fun `permission and authorization failures never return cached data`() = runBlocking {
        val store = OfflineSnapshotStore(MemoryDao(), FakeCipher())
        val serializer = Int.serializer()
        val json = Json
        store.readThrough("parent-a", "PARENT", "children", serializer, json, 60_000) { 7 }

        var failedAsPermissionError = false
        try {
            store.readThrough("parent-a", "PARENT", "children", serializer, json, 60_000) {
                throw SecurityException("RLS permission denied")
            }
        } catch (_: SecurityException) {
            failedAsPermissionError = true
        }

        assertTrue(failedAsPermissionError)
    }

    @Test
    fun `offline mutations are encrypted and isolated by account and role`() = runBlocking {
        val dao = MemoryDao()
        val store = OfflineMutationStore(dao, FakeCipher(), Json)
        val payload = OfflineMutationPayload(
            id = "00000000-0000-0000-0000-000000000001",
            accountId = "parent-a",
            role = "PARENT",
            operationType = MadarOfflineOutbox.OP_SEND_FAMILY_MESSAGE,
            createdAtMillis = 100L,
            threadId = "thread-a",
            body = "رسالة خاصة",
            fileName = "report.pdf",
            mimeType = "application/pdf",
            fileContentBase64 = "c2Vuc2l0aXZlLWZpbGU=",
        )

        store.enqueue(payload)

        val stored = dao.pendingMutations("parent-a", "PARENT", 100).single()
        val storedText = stored.encryptedPayload.decodeToString()
        assertFalse(storedText.contains("رسالة خاصة"))
        assertFalse(storedText.contains("c2Vuc2l0aXZlLWZpbGU="))
        assertEquals(payload, store.pending("parent-a", "PARENT").single().payload)
        assertTrue(store.pending("parent-b", "PARENT").isEmpty())
        assertTrue(store.pending("parent-a", "STUDENT").isEmpty())
    }

    @Test
    fun `offline online assessment metadata is encrypted and preserves deterministic attempt identity`() = runBlocking {
        val dao = MemoryDao()
        val store = OfflineMutationStore(dao, FakeCipher(), Json)
        val attemptId = "00000000-0000-4000-8000-000000000091"
        val payload = OfflineMutationPayload(
            id = attemptId,
            accountId = "student-account",
            role = "STUDENT",
            operationType = MadarOfflineOutbox.OP_SUBMIT_STUDENT_ONLINE_ASSESSMENT,
            createdAtMillis = 910L,
            boundStudentId = "00000000-0000-4000-8000-000000000092",
            onlineAssessmentTargetId = "00000000-0000-4000-8000-000000000093",
            onlineAssessmentAttemptId = attemptId,
            onlineAssessmentDocuments = listOf(
                OfflineAssessmentDocument(
                    fileName = "answer-page-1.jpg",
                    mimeType = "image/jpeg",
                    byteSize = 1024,
                    sha256 = "a".repeat(64),
                ),
                OfflineAssessmentDocument(
                    fileName = "answer-page-2.pdf",
                    mimeType = "application/pdf",
                    byteSize = 2048,
                    sha256 = "b".repeat(64),
                ),
            ),
        )

        store.enqueue(payload)

        val stored = dao.pendingMutations("student-account", "STUDENT", 100).single()
        val ciphertextText = stored.encryptedPayload.decodeToString()
        assertFalse(ciphertextText.contains("answer-page-1.jpg"))
        assertFalse(ciphertextText.contains("a".repeat(64)))
        val restored = store.pending("student-account", "STUDENT").single().payload
        assertEquals(payload, restored)
        assertTrue(store.pending("other-student", "STUDENT").isEmpty())
        assertTrue(store.pending("student-account", "PARENT").isEmpty())
    }

    @Test
    fun `student notification receipt remains bound to the verified child identity`() = runBlocking {
        val dao = MemoryDao()
        val store = OfflineMutationStore(dao, FakeCipher(), Json)
        val payload = OfflineMutationPayload(
            id = "00000000-0000-0000-0000-000000000004",
            accountId = "student-account",
            role = "STUDENT",
            operationType = MadarOfflineOutbox.OP_MARK_NOTIFICATION_READ,
            createdAtMillis = 400L,
            boundStudentId = "family-student-verified",
            notificationId = "notification-1",
        )

        store.enqueue(payload)

        val restored = store.pending("student-account", "STUDENT").single().payload
        assertEquals("family-student-verified", restored.boundStudentId)
        assertEquals("notification-1", restored.notificationId)
    }

    @Test
    fun `family and student chat read receipts remain encrypted and session scoped`() = runBlocking {
        val dao = MemoryDao()
        val store = OfflineMutationStore(dao, FakeCipher(), Json)
        val parentRead = OfflineMutationPayload(
            id = "00000000-0000-0000-0000-000000000071",
            accountId = "parent-account",
            role = "PARENT",
            operationType = MadarOfflineOutbox.OP_MARK_FAMILY_THREAD_READ,
            createdAtMillis = 710L,
            threadId = "parent-thread",
        )
        val studentRead = OfflineMutationPayload(
            id = "00000000-0000-0000-0000-000000000072",
            accountId = "student-account",
            role = "STUDENT",
            operationType = MadarOfflineOutbox.OP_MARK_FAMILY_THREAD_READ,
            createdAtMillis = 720L,
            boundStudentId = "verified-student",
            threadId = "student-thread",
        )
        val groupRead = OfflineMutationPayload(
            id = "00000000-0000-0000-0000-000000000073",
            accountId = "student-account",
            role = "STUDENT",
            operationType = MadarOfflineOutbox.OP_MARK_STUDENT_CHAT_GROUP_READ,
            createdAtMillis = 730L,
            boundStudentId = "verified-student",
            chatGroupId = "00000000-0000-0000-0000-000000000073",
        )

        store.enqueue(parentRead)
        store.enqueue(studentRead)
        store.enqueue(groupRead)

        val restoredParent = store.pending("parent-account", "PARENT").single().payload
        val restoredStudent = store.pending("student-account", "STUDENT").map { it.payload }
        assertEquals(parentRead, restoredParent)
        assertEquals(listOf(studentRead, groupRead), restoredStudent)
        assertTrue(store.pending("parent-account", "STUDENT").isEmpty())
        assertTrue(store.pending("student-account", "PARENT").isEmpty())
        assertFalse(
            dao.pendingMutations("student-account", "STUDENT", 10).any {
                it.encryptedPayload.decodeToString().contains("student-thread")
            },
        )
    }

    @Test
    fun `failed offline mutation is retained but never auto replayed`() = runBlocking {
        val dao = MemoryDao()
        val store = OfflineMutationStore(dao, FakeCipher(), Json)
        val payload = OfflineMutationPayload(
            id = "00000000-0000-0000-0000-000000000002",
            accountId = "student-a",
            role = "STUDENT",
            operationType = MadarOfflineOutbox.OP_SUBMIT_STUDENT_HOMEWORK,
            createdAtMillis = 200L,
            boundStudentId = "family-student-a",
            homeworkId = "homework-a",
        )

        store.enqueue(payload)
        store.fail(payload.id, "NO_PERMISSION")

        assertTrue(store.pending("student-a", "STUDENT").isEmpty())
    }

    @Test
    fun `student planner edits are encrypted and survive outbox decoding`() = runBlocking {
        val dao = MemoryDao()
        val store = OfflineMutationStore(dao, FakeCipher(), Json)
        val payload = OfflineMutationPayload(
            id = "00000000-0000-0000-0000-000000000099",
            accountId = "student-account",
            role = "STUDENT",
            operationType = MadarOfflineOutbox.OP_SAVE_STUDENT_PERSONAL_ITEM,
            createdAtMillis = 900L,
            boundStudentId = "family-student-9",
            personalItemId = "00000000-0000-0000-0000-000000000199",
            personalItemType = "TASK",
            personalItemTitle = "مراجعة الدرس",
            personalItemDetails = "حل الواجب",
            personalItemSubjectName = "الرياضيات",
            personalItemDueAt = "2026-12-20T18:00:00Z",
        )

        store.enqueue(payload)

        val encrypted = dao.pendingMutations("student-account", "STUDENT", 10).single()
        assertFalse(encrypted.encryptedPayload.decodeToString().contains("مراجعة الدرس"))
        assertEquals(payload, store.pending("student-account", "STUDENT").single().payload)
    }

    @Test
    fun `clearing an account removes its encrypted queued writes`() = runBlocking {
        val dao = MemoryDao()
        val store = OfflineMutationStore(dao, FakeCipher(), Json)
        val payload = OfflineMutationPayload(
            id = "00000000-0000-0000-0000-000000000003",
            accountId = "parent-a",
            role = "PARENT",
            operationType = MadarOfflineOutbox.OP_MARK_NOTIFICATION_READ,
            createdAtMillis = 300L,
            notificationId = "notification-a",
        )

        store.enqueue(payload)
        store.clearAccount("parent-a")

        assertTrue(store.pending("parent-a", "PARENT").isEmpty())
    }

    @Test
    fun `expired snapshots are not used as offline data`() = runBlocking {
        val dao = MemoryDao()
        val store = OfflineSnapshotStore(dao, FakeCipher())
        val serializer = Int.serializer()
        val json = Json
        store.readThrough("parent-a", "PARENT", "children", serializer, json, 60_000) { 9 }
        val cached = dao.find("parent-a", "PARENT", "children")!!
        dao.upsert(cached.copy(updatedAtMillis = System.currentTimeMillis() - 10_000))

        var networkErrorPropagated = false
        try {
            store.readThrough("parent-a", "PARENT", "children", serializer, json, 1) {
                throw UnknownHostException("network offline")
            }
        } catch (_: UnknownHostException) {
            networkErrorPropagated = true
        }
        assertTrue(networkErrorPropagated)
    }
    @Test
    fun `queued notification preferences stay encrypted and parent scoped`() = runBlocking {
        val dao = MemoryDao()
        val cipher = FakeCipher()
        val store = OfflineMutationStore(dao, cipher, Json)
        val mutation = OfflineMutationPayload(
            id = "00000000-0000-0000-0000-000000000081",
            accountId = "parent-account",
            role = "PARENT",
            operationType = MadarOfflineOutbox.OP_UPDATE_NOTIFICATION_PREFERENCES,
            createdAtMillis = 810L,
            preferenceAttendanceEnabled = true,
            preferenceHomeworkEnabled = false,
            preferenceExamsEnabled = true,
            preferenceAnnouncementsEnabled = true,
            preferencePaymentsEnabled = false,
            preferenceImportantAlertsEnabled = true,
        )

        store.enqueue(mutation)

        val stored = dao.pendingMutations("parent-account", "PARENT", 10).single()
        assertFalse(stored.encryptedPayload.decodeToString().contains("parent-account"))
        assertFalse(stored.encryptedPayload.decodeToString().contains("UPDATE_NOTIFICATION_PREFERENCES"))

        val restored = store.pending("parent-account", "PARENT").single().payload
        assertEquals(mutation, restored)
        assertTrue(store.pending("student-account", "STUDENT").isEmpty())
    }

}
