package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.SupabaseClientProvider.json
import io.github.jan.supabase.auth.auth
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.IOException
import java.net.ConnectException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.CancellationException

/**
 * The database contains only encrypted response payloads. The account/role/cache key are
 * deliberately separate columns so a query can never return one account's data to another.
 */
@Entity(
    tableName = "offline_snapshots",
    primaryKeys = ["account_id", "role", "cache_key"],
    indices = [Index(value = ["updated_at_ms"])],
)
data class OfflineSnapshotEntity(
    @androidx.room.ColumnInfo(name = "account_id") val accountId: String,
    @androidx.room.ColumnInfo(name = "role") val role: String,
    @androidx.room.ColumnInfo(name = "cache_key") val cacheKey: String,
    @androidx.room.ColumnInfo(name = "encrypted_payload") val encryptedPayload: ByteArray,
    @androidx.room.ColumnInfo(name = "updated_at_ms") val updatedAtMillis: Long,
)

@Entity(
    tableName = "offline_mutations",
    indices = [
        Index(value = ["account_id", "role", "created_at_ms"]),
        Index(value = ["status", "created_at_ms"]),
    ],
)
data class OfflineMutationEntity(
    @PrimaryKey val id: String,
    @androidx.room.ColumnInfo(name = "account_id") val accountId: String,
    @androidx.room.ColumnInfo(name = "role") val role: String,
    @androidx.room.ColumnInfo(name = "operation_type") val operationType: String,
    @androidx.room.ColumnInfo(name = "encrypted_payload") val encryptedPayload: ByteArray,
    @androidx.room.ColumnInfo(name = "created_at_ms") val createdAtMillis: Long,
    @androidx.room.ColumnInfo(name = "attempt_count", defaultValue = "0") val attemptCount: Int = 0,
    @androidx.room.ColumnInfo(name = "status", defaultValue = "'PENDING'") val status: String = "PENDING",
    @androidx.room.ColumnInfo(name = "last_error_code") val lastErrorCode: String? = null,
)

@Dao
interface OfflineSnapshotDao {
    @Query(
        "SELECT * FROM offline_snapshots " +
            "WHERE account_id = :accountId AND role = :role AND cache_key = :cacheKey LIMIT 1",
    )
    suspend fun find(accountId: String, role: String, cacheKey: String): OfflineSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(snapshot: OfflineSnapshotEntity)

    @Query(
        "DELETE FROM offline_snapshots " +
            "WHERE account_id = :accountId AND role = :role AND cache_key = :cacheKey",
    )
    suspend fun delete(accountId: String, role: String, cacheKey: String)

    @Query("DELETE FROM offline_snapshots WHERE updated_at_ms < :cutoffMillis")
    suspend fun purgeExpired(cutoffMillis: Long)

    @Query("DELETE FROM offline_snapshots WHERE account_id = :accountId")
    suspend fun deleteAccount(accountId: String)

    @Query("SELECT MAX(updated_at_ms) FROM offline_snapshots WHERE account_id = :accountId AND role = :role")
    suspend fun latestSnapshotUpdatedAt(accountId: String, role: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueMutation(mutation: OfflineMutationEntity)

    @Query(
        "SELECT * FROM offline_mutations " +
            "WHERE account_id = :accountId AND role = :role AND status = 'PENDING' " +
            "ORDER BY created_at_ms ASC LIMIT :limit",
    )
    suspend fun pendingMutations(
        accountId: String,
        role: String,
        limit: Int,
    ): List<OfflineMutationEntity>

    @Query("SELECT COUNT(*) FROM offline_mutations WHERE account_id = :accountId AND role = :role AND status = 'PENDING'")
    suspend fun pendingMutationCount(accountId: String, role: String): Int

    @Query("DELETE FROM offline_mutations WHERE id = :id")
    suspend fun deleteMutation(id: String)

    @Query("UPDATE offline_mutations SET attempt_count = attempt_count + 1 WHERE id = :id AND status = 'PENDING'")
    suspend fun incrementMutationAttempt(id: String)

    @Query(
        "UPDATE offline_mutations SET status = 'FAILED', last_error_code = :errorCode " +
            "WHERE id = :id AND status = 'PENDING'",
    )
    suspend fun failMutation(id: String, errorCode: String)

    @Query("DELETE FROM offline_mutations WHERE account_id = :accountId")
    suspend fun deleteMutationsForAccount(accountId: String)
}

@Database(
    entities = [OfflineSnapshotEntity::class, OfflineMutationEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class MadarOfflineDatabase : RoomDatabase() {
    abstract fun offlineSnapshotDao(): OfflineSnapshotDao
}

internal val MADAR_OFFLINE_DATABASE_MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS offline_mutations (
                id TEXT NOT NULL PRIMARY KEY,
                account_id TEXT NOT NULL,
                role TEXT NOT NULL,
                operation_type TEXT NOT NULL,
                encrypted_payload BLOB NOT NULL,
                created_at_ms INTEGER NOT NULL,
                attempt_count INTEGER NOT NULL DEFAULT 0,
                status TEXT NOT NULL DEFAULT 'PENDING',
                last_error_code TEXT
            )
            """.trimIndent(),
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_offline_mutations_account_id_role_created_at_ms " +
                "ON offline_mutations(account_id, role, created_at_ms)",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_offline_mutations_status_created_at_ms " +
                "ON offline_mutations(status, created_at_ms)",
        )
    }
}

internal interface AtRestCipher {
    fun encrypt(plainText: ByteArray): ByteArray
    fun decrypt(cipherText: ByteArray): ByteArray
}

/** AES-256-GCM encryption with non-exportable Android Keystore keys. */
internal class AndroidKeystoreAesGcmCipher(
    private val keyAlias: String,
) : AtRestCipher {

    override fun encrypt(plainText: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(plainText)
        val iv = cipher.iv
        require(iv.size in 12..16) { "Unexpected AES-GCM IV length." }
        return byteArrayOf(iv.size.toByte()) + iv + encrypted
    }

    override fun decrypt(cipherText: ByteArray): ByteArray {
        require(cipherText.isNotEmpty()) { "Encrypted payload is empty." }
        val ivSize = cipherText[0].toInt() and 0xFF
        require(ivSize in 12..16 && cipherText.size > 1 + ivSize) {
            "Encrypted payload header is invalid."
        }
        val iv = cipherText.copyOfRange(1, 1 + ivSize)
        val encrypted = cipherText.copyOfRange(1 + ivSize, cipherText.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_SIZE_BITS, iv))
        return cipher.doFinal(encrypted)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(keyAlias, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_SIZE_BITS = 128
    }
}

data class OfflineSnapshotResult<T>(
    val value: T,
    val servedFromCache: Boolean,
    val fetchedAtMillis: Long,
)

data class OfflineSyncStatus(
    val lastSnapshotAtMillis: Long?,
    val pendingMutationCount: Int,
)

@Serializable
internal data class OfflineAssessmentDocument(
    val fileName: String,
    val mimeType: String,
    val byteSize: Int,
    val sha256: String,
)

@Serializable
internal data class OfflineMutationPayload(
    val id: String,
    val accountId: String,
    val role: String,
    val operationType: String,
    val createdAtMillis: Long,
    val boundStudentId: String? = null,
    val notificationId: String? = null,
    val preferenceAttendanceEnabled: Boolean? = null,
    val preferenceHomeworkEnabled: Boolean? = null,
    val preferenceExamsEnabled: Boolean? = null,
    val preferenceRecitationsEnabled: Boolean = true,
    val preferenceAnnouncementsEnabled: Boolean? = null,
    val preferencePaymentsEnabled: Boolean? = null,
    val preferenceImportantAlertsEnabled: Boolean? = null,
    val threadId: String? = null,
    val body: String? = null,
    val homeworkId: String? = null,
    val personalItemId: String? = null,
    val personalItemType: String? = null,
    val personalItemTitle: String? = null,
    val personalItemDetails: String? = null,
    val personalItemSubjectName: String? = null,
    val personalItemDueAt: String? = null,
    val personalItemRemindAt: String? = null,
    val personalItemCompleted: Boolean? = null,
    val chatGroupId: String? = null,
    val onlineAssessmentTargetId: String? = null,
    val onlineAssessmentAttemptId: String? = null,
    val onlineAssessmentDocuments: List<OfflineAssessmentDocument> = emptyList(),
    // Distinct V2 Online Essay Exam fields (stored strictly inside encrypted Room BLOB; never converted from V1).
    val v2AssessmentId: String? = null,
    val v2IdempotencyKey: String? = null,
    val v2SubmitReason: String? = null,
    val v2CurrentQuestionIndex: Int? = null,
    val v2AnswersJson: String? = null,
    val v2EssayPagesJson: String? = null,
    val fileName: String? = null,
    val mimeType: String? = null,
    /** Base64 is used only inside the encrypted Room payload, never in a plaintext column. */
    val fileContentBase64: String? = null,
)

internal data class OfflineMutationRecord(
    val payload: OfflineMutationPayload,
    val attemptCount: Int,
)

internal class EncryptedAssessmentDocumentStore(
    private val rootDirectory: java.io.File,
    private val cipher: AtRestCipher,
) {
    fun save(attemptId: String, documentNumber: Int, bytes: ByteArray) {
        require(runCatching { java.util.UUID.fromString(attemptId) }.isSuccess)
        require(documentNumber in 1..20 && bytes.isNotEmpty() && bytes.size <= 25 * 1024 * 1024)
        val directory = java.io.File(rootDirectory, attemptId)
        if (!directory.exists() && !directory.mkdirs()) {
            error("Unable to create encrypted submission storage.")
        }
        val target = java.io.File(directory, "$documentNumber.enc")
        if (target.isFile) {
            val existing = cipher.decrypt(target.readBytes())
            require(existing.contentEquals(bytes)) {
                "An attempt already has a different document at this position."
            }
            return
        }
        val temporary = java.io.File(
            directory,
            documentNumber.toString() + "." + java.util.UUID.randomUUID().toString() + ".tmp",
        )
        try {
            temporary.writeBytes(cipher.encrypt(bytes))
            if (!temporary.renameTo(target)) {
                error("Unable to commit encrypted submission document.")
            }
        } finally {
            temporary.delete()
        }
    }

    fun read(attemptId: String, documentNumber: Int): ByteArray {
        require(runCatching { java.util.UUID.fromString(attemptId) }.isSuccess)
        require(documentNumber in 1..20)
        val encryptedFile = java.io.File(
            rootDirectory,
            attemptId + "/" + documentNumber + ".enc",
        )
        require(encryptedFile.isFile && encryptedFile.length() in 1..(26L * 1024 * 1024)) {
            "Encrypted queued assessment document is missing or invalid."
        }
        return cipher.decrypt(encryptedFile.readBytes())
    }

    fun delete(attemptId: String) {
        if (runCatching { java.util.UUID.fromString(attemptId) }.isFailure) return
        java.io.File(rootDirectory, attemptId).deleteRecursively()
    }
}

internal class OfflineMutationStore(
    private val dao: OfflineSnapshotDao,
    private val cipher: AtRestCipher,
    private val json: Json,
) {
    suspend fun enqueue(payload: OfflineMutationPayload) {
        require(payload.id.isNotBlank() && payload.accountId.isNotBlank())
        require(payload.role == "PARENT" || payload.role == "STUDENT")
        val serialized = json.encodeToString(payload).encodeToByteArray()
        dao.enqueueMutation(
            OfflineMutationEntity(
                id = payload.id,
                accountId = payload.accountId,
                role = payload.role,
                operationType = payload.operationType,
                encryptedPayload = cipher.encrypt(serialized),
                createdAtMillis = payload.createdAtMillis,
            ),
        )
    }

    suspend fun pending(accountId: String, role: String): List<OfflineMutationRecord> =
        dao.pendingMutations(accountId, role, 100).mapNotNull { entity ->
            val decoded = runCatching {
                json.decodeFromString<OfflineMutationPayload>(
                    cipher.decrypt(entity.encryptedPayload).decodeToString(),
                )
            }.getOrNull()
            if (
                decoded == null ||
                decoded.id != entity.id ||
                decoded.accountId != accountId ||
                decoded.role != role ||
                decoded.operationType != entity.operationType
            ) {
                dao.failMutation(entity.id, "INVALID_ENCRYPTED_PAYLOAD")
                null
            } else {
                OfflineMutationRecord(decoded, entity.attemptCount)
            }
        }

    suspend fun complete(id: String) = dao.deleteMutation(id)

    suspend fun retry(id: String) = dao.incrementMutationAttempt(id)

    suspend fun fail(id: String, errorCode: String) =
        dao.failMutation(id, errorCode.take(80).ifBlank { "PERMANENT_FAILURE" })

    suspend fun clearAccount(accountId: String) = dao.deleteMutationsForAccount(accountId)
}

internal class OfflineSnapshotStore(
    private val dao: OfflineSnapshotDao,
    private val cipher: AtRestCipher,
) {
    suspend fun <T> readCached(
        accountId: String,
        role: String,
        cacheKey: String,
        serializer: KSerializer<T>,
        json: Json,
        maxAgeMillis: Long,
    ): OfflineSnapshotResult<T> {
        val cached = dao.find(accountId, role, cacheKey)
            ?: throw IOException("No offline snapshot is available for $cacheKey.")
        val age = System.currentTimeMillis() - cached.updatedAtMillis
        if (age < 0 || age > maxAgeMillis) {
            throw IOException("The offline snapshot for $cacheKey has expired.")
        }
        val decoded = runCatching {
            val clearPayload = cipher.decrypt(cached.encryptedPayload).decodeToString()
            json.decodeFromString(serializer, clearPayload)
        }.getOrElse { error ->
            // A damaged or invalidated Keystore entry must never be treated as usable data.
            runCatching { dao.delete(accountId, role, cacheKey) }
            throw error
        }
        return OfflineSnapshotResult(
            value = decoded,
            servedFromCache = true,
            fetchedAtMillis = cached.updatedAtMillis,
        )
    }

    suspend fun <T> readThrough(
        accountId: String,
        role: String,
        cacheKey: String,
        serializer: KSerializer<T>,
        json: Json,
        maxAgeMillis: Long,
        remote: suspend () -> T,
    ): OfflineSnapshotResult<T> {
        try {
            val freshValue = remote()
            val now = System.currentTimeMillis()
            runCatching {
                val encoded = json.encodeToString(serializer, freshValue)
                dao.upsert(
                    OfflineSnapshotEntity(
                        accountId = accountId,
                        role = role,
                        cacheKey = cacheKey,
                        encryptedPayload = cipher.encrypt(encoded.encodeToByteArray()),
                        updatedAtMillis = now,
                    ),
                )
            }
            return OfflineSnapshotResult(freshValue, servedFromCache = false, fetchedAtMillis = now)
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            if (!MadarOfflineCache.isConnectivityFailure(error)) throw error

            val cached = dao.find(accountId, role, cacheKey) ?: throw error
            val age = System.currentTimeMillis() - cached.updatedAtMillis
            if (age < 0 || age > maxAgeMillis) throw error

            val decoded = runCatching {
                val clearPayload = cipher.decrypt(cached.encryptedPayload).decodeToString()
                json.decodeFromString(serializer, clearPayload)
            }.getOrElse {
                // A damaged or invalidated Keystore entry must never be treated as usable data.
                runCatching { dao.delete(accountId, role, cacheKey) }
                throw error
            }

            return OfflineSnapshotResult(
                value = decoded,
                servedFromCache = true,
                fetchedAtMillis = cached.updatedAtMillis,
            )
        }
    }
}

object MadarOfflineCache {
    private const val DATABASE_NAME = "madar_family_offline.db"
    private const val CACHE_KEY_ALIAS = "madar_family_offline_snapshots_v1"
    private const val DEFAULT_MAX_AGE_MILLIS = OFFLINE_SNAPSHOT_RETENTION_MILLIS

    @Volatile
    private var database: MadarOfflineDatabase? = null

    @Volatile
    private var applicationContext: Context? = null

    private val cipher: AtRestCipher by lazy { AndroidKeystoreAesGcmCipher(CACHE_KEY_ALIAS) }

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        applicationContext = appContext
        if (database != null) return
        synchronized(this) {
            if (database != null) return
            database = Room.databaseBuilder(
                appContext,
                MadarOfflineDatabase::class.java,
                DATABASE_NAME,
            ).addMigrations(MADAR_OFFLINE_DATABASE_MIGRATION_1_2).build()
        }
    }

    internal suspend fun <T> readCached(
        accountId: String,
        role: String,
        cacheKey: String,
        serializer: KSerializer<T>,
        json: Json,
        maxAgeMillis: Long = DEFAULT_MAX_AGE_MILLIS,
    ): OfflineSnapshotResult<T> {
        val dao = requireNotNull(database) {
            "Madar offline cache was not initialized. Call SupabaseClientProvider.init(context) first."
        }.offlineSnapshotDao()
        return OfflineSnapshotStore(dao, cipher).readCached(
            accountId = accountId,
            role = role,
            cacheKey = cacheKey,
            serializer = serializer,
            json = json,
            maxAgeMillis = maxAgeMillis,
        )
    }

    internal suspend fun <T> readThrough(
        accountId: String,
        role: String,
        cacheKey: String,
        serializer: KSerializer<T>,
        json: Json,
        maxAgeMillis: Long = DEFAULT_MAX_AGE_MILLIS,
        remote: suspend () -> T,
    ): OfflineSnapshotResult<T> {
        val dao = requireNotNull(database) {
            "Madar offline cache was not initialized. Call SupabaseClientProvider.init(context) first."
        }.offlineSnapshotDao()
        return OfflineSnapshotStore(dao, cipher).readThrough(
            accountId = accountId,
            role = role,
            cacheKey = cacheKey,
            serializer = serializer,
            json = json,
            maxAgeMillis = maxAgeMillis,
            remote = remote,
        )
    }

    suspend fun purgeExpiredSnapshots(maxAgeMillis: Long = DEFAULT_MAX_AGE_MILLIS) {
        val dao = database?.offlineSnapshotDao() ?: return
        dao.purgeExpired(System.currentTimeMillis() - maxAgeMillis)
    }

    /** Metadata belongs only to the active authenticated account and role. */
    suspend fun getSyncStatus(role: String): OfflineSyncStatus {
        require(role == "PARENT" || role == "STUDENT")
        // Diagnostics must not create a Supabase client just to read optional metadata.
        // In preview/JVM tests no client exists; in production the repository has already
        // initialized the authenticated client before the dashboard asks for sync status.
        val client = SupabaseClientProvider.cachedClientOrNull()
            ?: return OfflineSyncStatus(lastSnapshotAtMillis = null, pendingMutationCount = 0)
        val accountId = runCatching { client.auth.currentUserOrNull()?.id }.getOrNull()
            ?: return OfflineSyncStatus(lastSnapshotAtMillis = null, pendingMutationCount = 0)
        val dao = database?.offlineSnapshotDao()
            ?: return OfflineSyncStatus(lastSnapshotAtMillis = null, pendingMutationCount = 0)
        return OfflineSyncStatus(
            lastSnapshotAtMillis = dao.latestSnapshotUpdatedAt(accountId, role),
            pendingMutationCount = dao.pendingMutationCount(accountId, role),
        )
    }

    suspend fun clearAccount(accountId: String) {
        listOf("PARENT", "STUDENT").forEach { role ->
            pendingMutations(accountId, role).forEach { record ->
                deletePendingAssessmentDocuments(record.payload.id)
            }
        }
        database?.offlineSnapshotDao()?.deleteAccount(accountId)
        database?.offlineSnapshotDao()?.deleteMutationsForAccount(accountId)
    }

    internal fun persistPendingAssessmentDocument(attemptId: String, documentNumber: Int, bytes: ByteArray) {
        val context = requireNotNull(applicationContext) { "Madar offline cache is not initialized." }
        EncryptedAssessmentDocumentStore(
            java.io.File(context.noBackupFilesDir, "offline-assessment-submissions"),
            cipher,
        ).save(attemptId, documentNumber, bytes)
    }

    internal fun readPendingAssessmentDocument(attemptId: String, documentNumber: Int): ByteArray {
        val context = requireNotNull(applicationContext) { "Madar offline cache is not initialized." }
        return EncryptedAssessmentDocumentStore(
            java.io.File(context.noBackupFilesDir, "offline-assessment-submissions"),
            cipher,
        ).read(attemptId, documentNumber)
    }

    internal fun deletePendingAssessmentDocuments(attemptId: String) {
        val context = applicationContext ?: return
        EncryptedAssessmentDocumentStore(
            java.io.File(context.noBackupFilesDir, "offline-assessment-submissions"),
            cipher,
        ).delete(attemptId)
    }

    internal suspend fun enqueueMutation(payload: OfflineMutationPayload) {
        val dao = requireNotNull(database) {
            "Madar offline cache was not initialized."
        }.offlineSnapshotDao()
        OfflineMutationStore(dao, cipher, SupabaseClientProvider.json).enqueue(payload)
        applicationContext?.let(MadarOfflineSyncScheduler::requestImmediateRefresh)
    }

    internal suspend fun pendingMutations(
        accountId: String,
        role: String,
    ): List<OfflineMutationRecord> {
        val dao = database?.offlineSnapshotDao() ?: return emptyList()
        return OfflineMutationStore(dao, cipher, SupabaseClientProvider.json).pending(accountId, role)
    }

    internal suspend fun completeMutation(id: String) {
        database?.offlineSnapshotDao()?.deleteMutation(id)
        deletePendingAssessmentDocuments(id)
    }

    internal suspend fun retryMutation(id: String) {
        database?.offlineSnapshotDao()?.incrementMutationAttempt(id)
    }

    internal suspend fun failMutation(id: String, errorCode: String) {
        database?.offlineSnapshotDao()?.failMutation(id, errorCode.take(80))
        deletePendingAssessmentDocuments(id)
    }

    internal fun isConnectivityFailure(error: Throwable): Boolean {
        val chain = generateSequence(error) { it.cause }.take(8).toList()
        if (chain.any {
                it is UnknownHostException ||
                    it is SocketTimeoutException ||
                    it is ConnectException ||
                    it is SocketException ||
                    it is IOException
            }
        ) return true

        return chain.any { cause ->
            cause.javaClass.simpleName.contains("Timeout", ignoreCase = true) ||
                cause.javaClass.simpleName.contains("UnresolvedAddress", ignoreCase = true) ||
                cause.message.orEmpty().let { message ->
                    listOf(
                        "unable to resolve host",
                        "network is unreachable",
                        "failed to connect",
                        "connection timed out",
                        "no address associated",
                    ).any { marker -> message.contains(marker, ignoreCase = true) }
                }
        }
    }
}

/** Offline copies remain available for 30 days, independent of online refresh intervals. */
internal const val OFFLINE_SNAPSHOT_RETENTION_MILLIS = 30L * 24L * 60L * 60L * 1000L

/**
 * Only authenticated identities may use the local cache. Each repository supplies its role
 * and a resource key (including the bound student ID for student-scoped requests).
 */
internal suspend inline fun <reified T> cachedRemoteSnapshot(
    role: String,
    cacheKey: String,
    maxAgeMillis: Long = 7L * 24L * 60L * 60L * 1000L,
    crossinline remote: suspend () -> T,
): OfflineSnapshotResult<T> {
    val authenticatedAccountId = SupabaseClientProvider.client.auth.currentUserOrNull()?.id
        ?: throw IllegalStateException("An authenticated account is required to access offline data.")
    val serializer = serializer<T>()
    if (MadarNetworkMonitor.isOnline.value == false) {
        // A short online refresh interval must not expire the offline copy.
        // Preserve the last known snapshot for a fixed offline-retention window instead.
        return MadarOfflineCache.readCached(
            accountId = authenticatedAccountId,
            role = role,
            cacheKey = cacheKey,
            serializer = serializer,
            json = SupabaseClientProvider.json,
            maxAgeMillis = maxOf(maxAgeMillis, OFFLINE_SNAPSHOT_RETENTION_MILLIS),
        )
    }
    return MadarOfflineCache.readThrough(
        accountId = authenticatedAccountId,
        role = role,
        cacheKey = cacheKey,
        serializer = serializer,
        json = SupabaseClientProvider.json,
        // If the backend becomes unreachable while Android still reports a validated
        // connection, serve the last known encrypted snapshot within the offline window.
        maxAgeMillis = maxOf(maxAgeMillis, OFFLINE_SNAPSHOT_RETENTION_MILLIS),
    ) { remote() }
}
