package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.MadarOfflineDatabase
import com.example.data.MADAR_OFFLINE_DATABASE_MIGRATION_1_2
import com.example.data.OfflineMutationEntity
import com.example.data.OfflineSnapshotEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MadarOfflineSnapshotDaoTest {

    private lateinit var database: MadarOfflineDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            MadarOfflineDatabase::class.java,
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `offline snapshots are isolated by authenticated account role and resource key`() = runBlocking {
        val dao = database.offlineSnapshotDao()
        dao.upsert(
            OfflineSnapshotEntity(
                accountId = "parent-account-a",
                role = "PARENT",
                cacheKey = "children",
                encryptedPayload = byteArrayOf(1, 2, 3),
                updatedAtMillis = 100L,
            ),
        )
        dao.upsert(
            OfflineSnapshotEntity(
                accountId = "student-account-a",
                role = "STUDENT",
                cacheKey = "children",
                encryptedPayload = byteArrayOf(4, 5, 6),
                updatedAtMillis = 100L,
            ),
        )
        dao.upsert(
            OfflineSnapshotEntity(
                accountId = "parent-account-b",
                role = "PARENT",
                cacheKey = "children",
                encryptedPayload = byteArrayOf(7, 8, 9),
                updatedAtMillis = 100L,
            ),
        )

        assertEquals(
            listOf<Byte>(1, 2, 3),
            dao.find("parent-account-a", "PARENT", "children")!!.encryptedPayload.toList(),
        )
        assertEquals(
            listOf<Byte>(4, 5, 6),
            dao.find("student-account-a", "STUDENT", "children")!!.encryptedPayload.toList(),
        )
        assertNull(dao.find("student-account-a", "PARENT", "children"))
        assertNull(dao.find("parent-account-b", "STUDENT", "children"))
        assertNull(dao.find("parent-account-b", "PARENT", "payments"))
    }

    @Test
    fun `version one offline database upgrades without losing encrypted snapshots`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "madar_offline_migration_test.db"
        context.deleteDatabase(dbName)

        val legacy = context.openOrCreateDatabase(dbName, Context.MODE_PRIVATE, null)
        legacy.execSQL(
            """
            CREATE TABLE IF NOT EXISTS offline_snapshots (
                account_id TEXT NOT NULL,
                role TEXT NOT NULL,
                cache_key TEXT NOT NULL,
                encrypted_payload BLOB NOT NULL,
                updated_at_ms INTEGER NOT NULL,
                PRIMARY KEY(account_id, role, cache_key)
            )
            """.trimIndent(),
        )
        legacy.execSQL(
            "CREATE INDEX IF NOT EXISTS index_offline_snapshots_updated_at_ms " +
                "ON offline_snapshots(updated_at_ms)",
        )
        legacy.execSQL(
            "INSERT INTO offline_snapshots " +
                "(account_id, role, cache_key, encrypted_payload, updated_at_ms) " +
                "VALUES ('parent-a', 'PARENT', 'children', X'010203', 123)",
        )
        legacy.version = 1
        legacy.close()

        val upgraded = Room.databaseBuilder(
            context,
            MadarOfflineDatabase::class.java,
            dbName,
        ).addMigrations(MADAR_OFFLINE_DATABASE_MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        try {
            val dao = upgraded.offlineSnapshotDao()
            assertEquals(
                listOf<Byte>(1, 2, 3),
                dao.find("parent-a", "PARENT", "children")!!.encryptedPayload.toList(),
            )

            dao.enqueueMutation(
                OfflineMutationEntity(
                    id = "00000000-0000-0000-0000-000000000001",
                    accountId = "parent-a",
                    role = "PARENT",
                    operationType = "MARK_NOTIFICATION_READ",
                    encryptedPayload = byteArrayOf(9, 8, 7),
                    createdAtMillis = 456L,
                ),
            )
            val pending = dao.pendingMutations("parent-a", "PARENT", 100)
            assertEquals(1, pending.size)
            assertEquals("PENDING", pending.single().status)
            assertEquals(0, pending.single().attemptCount)
        } finally {
            upgraded.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `account cleanup removes only that account's encrypted snapshots`() = runBlocking {
        val dao = database.offlineSnapshotDao()
        dao.upsert(
            OfflineSnapshotEntity("account-a", "PARENT", "children", byteArrayOf(1), 100L),
        )
        dao.upsert(
            OfflineSnapshotEntity("account-b", "PARENT", "children", byteArrayOf(2), 100L),
        )

        dao.deleteAccount("account-a")

        assertNull(dao.find("account-a", "PARENT", "children"))
        assertEquals(2, dao.find("account-b", "PARENT", "children")!!.encryptedPayload.single().toInt())
    }
}
