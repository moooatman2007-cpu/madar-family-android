package com.example.data

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromString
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
        assertEquals(42, json.decodeFromString(serializer, FakeCipher().decrypt(stored.encryptedPayload).decodeToString()))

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
}
