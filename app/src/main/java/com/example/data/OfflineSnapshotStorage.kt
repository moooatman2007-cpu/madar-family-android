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
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.SupabaseClientProvider.json
import io.github.jan.supabase.auth.auth
import kotlinx.serialization.KSerializer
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
}

@Database(
    entities = [OfflineSnapshotEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class MadarOfflineDatabase : RoomDatabase() {
    abstract fun offlineSnapshotDao(): OfflineSnapshotDao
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

internal class OfflineSnapshotStore(
    private val dao: OfflineSnapshotDao,
    private val cipher: AtRestCipher,
) {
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
    private const val DEFAULT_MAX_AGE_MILLIS = 7L * 24L * 60L * 60L * 1000L

    @Volatile
    private var database: MadarOfflineDatabase? = null

    private val cipher: AtRestCipher by lazy { AndroidKeystoreAesGcmCipher(CACHE_KEY_ALIAS) }

    fun initialize(context: Context) {
        if (database != null) return
        synchronized(this) {
            if (database != null) return
            database = Room.databaseBuilder(
                context.applicationContext,
                MadarOfflineDatabase::class.java,
                DATABASE_NAME,
            ).build()
        }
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

    suspend fun clearAccount(accountId: String) {
        database?.offlineSnapshotDao()?.deleteAccount(accountId)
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
    return MadarOfflineCache.readThrough(
        accountId = authenticatedAccountId,
        role = role,
        cacheKey = cacheKey,
        serializer = serializer<T>(),
        json = SupabaseClientProvider.json,
        maxAgeMillis = maxAgeMillis,
    ) { remote() }
}
