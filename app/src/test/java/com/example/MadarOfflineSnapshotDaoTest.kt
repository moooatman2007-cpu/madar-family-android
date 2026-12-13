package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.MadarOfflineDatabase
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
@Config(sdk = [35])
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
