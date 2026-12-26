package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/**
 * Encryption boundary for V2 Online Essay Exam drafts and photographed essay answer pages.
 *
 * Security invariants:
 * - Uses non-exportable Android Keystore AES-256-GCM keys via [AtRestCipher].
 * - Never writes plaintext session JSON or plaintext essay image copies persistently to disk.
 * - Never logs student answers, MCQ choices, short text, image paths, or decryption payloads.
 * - Corrupt ciphertext or invalidated Keystore keys are surfaced explicitly — NEVER silently
 *   treated as empty sessions.
 */
internal object ExamV2CryptoProvider {
    private const val SESSION_KEY_ALIAS = "madar_family_exam_v2_sessions_v1"
    private const val PHOTO_KEY_ALIAS = "madar_family_exam_v2_photos_v1"

    private val defaultSessionCipher: AtRestCipher by lazy {
        AndroidKeystoreAesGcmCipher(SESSION_KEY_ALIAS)
    }
    private val defaultPhotoCipher: AtRestCipher by lazy {
        AndroidKeystoreAesGcmCipher(PHOTO_KEY_ALIAS)
    }

    @Volatile
    private var testSessionCipher: AtRestCipher? = null

    @Volatile
    private var testPhotoCipher: AtRestCipher? = null

    fun sessionCipher(): AtRestCipher = testSessionCipher ?: defaultSessionCipher
    fun photoCipher(): AtRestCipher = testPhotoCipher ?: defaultPhotoCipher

    internal fun setTestCiphers(sessionCipher: AtRestCipher?, photoCipher: AtRestCipher?) {
        testSessionCipher = sessionCipher
        testPhotoCipher = photoCipher
    }

    internal fun resetTestCiphers() {
        testSessionCipher = null
        testPhotoCipher = null
    }
}

sealed interface EncryptedSessionReadOutcome {
    data object Missing : EncryptedSessionReadOutcome
    data class Loaded(val json: String, val migratedFromLegacy: Boolean = false) : EncryptedSessionReadOutcome
    data class Corrupted(
        val errorCode: String,
        val legacyPreserved: Boolean,
        val canRecoverFromServer: Boolean = true,
    ) : EncryptedSessionReadOutcome
}

/**
 * Encrypts/decrypts V2 exam session JSON with a restart-safe 7-step migration from legacy
 * plaintext SharedPreferences entries:
 * 1. Read legacy plaintext JSON
 * 2. Validate JSON via [validator]
 * 3. Encrypt via [AtRestCipher]
 * 4. Persist encrypted copy synchronously (`commit()`)
 * 5. Read back encrypted copy and decrypt
 * 6. Verify exact round-trip equality with original validated JSON
 * 7. Delete legacy plaintext key synchronously ONLY after steps 1-6 succeed
 */
internal class EncryptedExamV2SessionStore(
    private val prefs: SharedPreferences,
    private val cipher: AtRestCipher,
) {
    fun saveEncrypted(encKey: String, plainJson: String): Result<Unit> = runCatching {
        val encrypted = cipher.encrypt(plainJson.encodeToByteArray())
        val encoded = ENCRYPTED_PREFIX + Base64.encodeToString(encrypted, Base64.NO_WRAP)
        val ok = prefs.edit().putString(encKey, encoded).commit()
        check(ok) { "SESSION_ENCRYPT_WRITE_FAILED" }
    }

    fun loadOrMigrate(
        encKey: String,
        legacyKey: String,
        validator: (String) -> Boolean,
    ): EncryptedSessionReadOutcome {
        val storedEncrypted = runCatching { prefs.getString(encKey, null) }.getOrNull()
        if (storedEncrypted != null) {
            if (!storedEncrypted.startsWith(ENCRYPTED_PREFIX)) {
                // Corrupt header; never silently discard or treat as missing.
                return EncryptedSessionReadOutcome.Corrupted(
                    errorCode = "ENCRYPTED_PREFIX_INVALID",
                    legacyPreserved = prefs.contains(legacyKey),
                )
            }
            return try {
                val rawBytes = Base64.decode(storedEncrypted.removePrefix(ENCRYPTED_PREFIX), Base64.NO_WRAP)
                val decrypted = cipher.decrypt(rawBytes).decodeToString()
                if (!validator(decrypted)) {
                    EncryptedSessionReadOutcome.Corrupted(
                        errorCode = "DECRYPTED_SESSION_SCHEMA_INVALID",
                        legacyPreserved = prefs.contains(legacyKey),
                    )
                } else {
                    EncryptedSessionReadOutcome.Loaded(json = decrypted, migratedFromLegacy = false)
                }
            } catch (_: Throwable) {
                // Covers KeyPermanentlyInvalidatedException, AEADBadTagException, lost Keystore key,
                // truncated/corrupt ciphertext, or Base64 error. NEVER log payload or return Missing.
                EncryptedSessionReadOutcome.Corrupted(
                    errorCode = "SESSION_DECRYPTION_FAILED",
                    legacyPreserved = prefs.contains(legacyKey),
                )
            }
        }

        val legacyJson = runCatching { prefs.getString(legacyKey, null) }.getOrNull()
            ?: return EncryptedSessionReadOutcome.Missing

        // Step 1 & 2: Read old JSON and validate schema/scope before touching anything.
        val isValidLegacy = runCatching { validator(legacyJson) }.getOrDefault(false)
        if (!isValidLegacy) {
            return EncryptedSessionReadOutcome.Corrupted(
                errorCode = "LEGACY_SESSION_INVALID",
                legacyPreserved = true,
            )
        }

        // Step 3 & 4: Encrypt and write encrypted copy synchronously.
        val encoded = try {
            val encrypted = cipher.encrypt(legacyJson.encodeToByteArray())
            ENCRYPTED_PREFIX + Base64.encodeToString(encrypted, Base64.NO_WRAP)
        } catch (_: Throwable) {
            return EncryptedSessionReadOutcome.Corrupted(
                errorCode = "LEGACY_MIGRATION_ENCRYPT_FAILED",
                legacyPreserved = true,
            )
        }
        val wroteEncrypted = runCatching {
            prefs.edit().putString(encKey, encoded).commit()
        }.getOrDefault(false)
        if (!wroteEncrypted) {
            return EncryptedSessionReadOutcome.Corrupted(
                errorCode = "LEGACY_MIGRATION_WRITE_FAILED",
                legacyPreserved = true,
            )
        }

        // Step 5 & 6: Read back encrypted copy, decrypt, and verify exact equality.
        val verified = runCatching {
            val readBack = prefs.getString(encKey, null) ?: return@runCatching false
            if (!readBack.startsWith(ENCRYPTED_PREFIX)) return@runCatching false
            val decrypted = cipher.decrypt(
                Base64.decode(readBack.removePrefix(ENCRYPTED_PREFIX), Base64.NO_WRAP),
            ).decodeToString()
            decrypted == legacyJson && validator(decrypted)
        }.getOrDefault(false)

        if (!verified) {
            // Remove ONLY the unverified encrypted copy; legacy plaintext MUST remain intact.
            runCatching { prefs.edit().remove(encKey).commit() }
            return EncryptedSessionReadOutcome.Corrupted(
                errorCode = "LEGACY_MIGRATION_VERIFY_FAILED",
                legacyPreserved = true,
            )
        }

        // Step 7: Delete legacy plaintext ONLY after steps 1-6 succeeded and were verified.
        runCatching { prefs.edit().remove(legacyKey).commit() }
        return EncryptedSessionReadOutcome.Loaded(json = legacyJson, migratedFromLegacy = true)
    }

    fun removeConfirmed(encKey: String, legacyKey: String) {
        prefs.edit().remove(encKey).remove(legacyKey).commit()
    }

    companion object {
        const val ENCRYPTED_PREFIX = "ENC_V2:"
    }
}

/**
 * Encrypted file store for V2 photographed essay answer pages.
 *
 * Files are written atomically (`.tmp` -> `renameTo` `.enc`) inside `noBackupFilesDir`,
 * verified by decrypting and comparing byte equality immediately after commit, and decrypted
 * strictly in memory when previewed or uploaded.
 */
internal class EncryptedEssayPhotoStore(
    private val rootDir: File,
    private val cipher: AtRestCipher,
) {
    private fun sanitize(raw: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)

    fun questionDir(studentId: String, attemptId: String, questionId: String): File =
        File(rootDir, "${sanitize(studentId)}/${sanitize(attemptId)}/${sanitize(questionId)}")

    fun saveEncryptedAtomic(
        studentId: String,
        attemptId: String,
        questionId: String,
        pageId: String,
        plainJpegBytes: ByteArray,
    ): Result<File> = runCatching {
        require(plainJpegBytes.isNotEmpty()) { "ملف الصورة فارغ." }
        require(plainJpegBytes.size <= MAX_PLAIN_PAGE_BYTES) { "حجم الصورة يتجاوز الحد المسموح (25 ميجابايت)." }

        val dir = questionDir(studentId, attemptId, questionId)
        if (!dir.exists() && !dir.mkdirs()) {
            error("تعذر إنشاء مجلد التخزين الآمن للصورة.")
        }

        val target = File(dir, "${sanitize(pageId)}.enc")
        val temp = File(dir, "${sanitize(pageId)}.${UUID.randomUUID()}.tmp")
        try {
            val encrypted = cipher.encrypt(plainJpegBytes)
            temp.writeBytes(encrypted)
            check(temp.exists() && temp.length() > 0L) { "تعذر كتابة الصورة المشفّرة." }
            if (target.exists()) target.delete()
            check(temp.renameTo(target)) { "تعذر اعتماد حفظ الصورة المشفّرة." }

            // Immediate round-trip integrity check before reporting success to the student.
            val verifyDecrypted = cipher.decrypt(target.readBytes())
            if (!verifyDecrypted.contentEquals(plainJpegBytes)) {
                target.delete()
                error("فشل التحقق من سلامة تشفير الصورة.")
            }
            target
        } finally {
            if (temp.exists()) runCatching { temp.delete() }
        }
    }

    fun readDecryptedInMemory(localPath: String): Result<ByteArray> = runCatching {
        val file = File(localPath)
        require(file.isFile && file.length() > 0L) { "PHOTO_FILE_MISSING" }
        require(file.length() <= MAX_ENCRYPTED_PAGE_BYTES) { "PHOTO_FILE_TOO_LARGE" }
        cipher.decrypt(file.readBytes())
    }

    fun readDecryptedAndVerifySha256(localPath: String, expectedSha256: String): Result<ByteArray> =
        readDecryptedInMemory(localPath).mapCatching { plainBytes ->
            val actual = sha256Hex(plainBytes)
            if (expectedSha256.isNotBlank()) {
                check(actual.equals(expectedSha256, ignoreCase = true)) { "PHOTO_INTEGRITY_MISMATCH" }
            }
            plainBytes
        }

    fun deleteSinglePage(localPath: String): Boolean {
        val file = File(localPath)
        return if (file.exists()) runCatching { file.delete() }.getOrDefault(false) else true
    }

    fun deleteAttemptAfterConfirmation(
        studentId: String,
        attemptId: String,
        serverConfirmedReceipt: Boolean,
    ) {
        if (!serverConfirmedReceipt) return
        val dir = File(rootDir, "${sanitize(studentId)}/${sanitize(attemptId)}")
        if (dir.exists()) runCatching { dir.deleteRecursively() }
    }

    companion object {
        const val ROOT_DIR_NAME = "exam_answers_v2"
        private const val MAX_PLAIN_PAGE_BYTES = 25 * 1024 * 1024
        private const val MAX_ENCRYPTED_PAGE_BYTES = 26L * 1024L * 1024L

        fun sha256Hex(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256")
                .digest(bytes)
                .joinToString("") { b -> "%02x".format(b.toInt() and 0xff) }
    }
}

/**
 * Public facade allowing presentation & camera layers to store and preview encrypted V2 essay
 * images strictly in memory without writing plaintext image files to disk.
 */
object ExamV2PhotoStorageBridge {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun rootDir(context: Context): File =
        File(context.noBackupFilesDir, EncryptedEssayPhotoStore.ROOT_DIR_NAME)

    fun saveEncryptedPageBytes(
        context: Context,
        studentId: String,
        attemptId: String,
        questionId: String,
        pageId: String,
        plainJpegBytes: ByteArray,
    ): Result<File> = EncryptedEssayPhotoStore(
        rootDir = rootDir(context),
        cipher = ExamV2CryptoProvider.photoCipher(),
    ).saveEncryptedAtomic(
        studentId = studentId,
        attemptId = attemptId,
        questionId = questionId,
        pageId = pageId,
        plainJpegBytes = plainJpegBytes,
    )

    /**
     * Decrypts a stored `.enc` essay page strictly into memory for Coil `AsyncImage(model = bytes)`
     * or private bucket upload. For legacy unencrypted `.jpg` paths created before migration,
     * reads bytes directly so existing sessions stay viewable.
     */
    fun readPageBytesInMemory(localPath: String): Result<ByteArray> {
        val file = File(localPath)
        if (!file.isFile || file.length() <= 0L) {
            return Result.failure(IllegalStateException("ملف الصورة غير موجود."))
        }
        return if (file.name.endsWith(".enc", ignoreCase = true)) {
            EncryptedEssayPhotoStore(
                rootDir = file.parentFile ?: file,
                cipher = ExamV2CryptoProvider.photoCipher(),
            ).readDecryptedInMemory(localPath)
        } else {
            runCatching { file.readBytes() }
        }
    }

    fun readPageBytesAndVerifySha256(localPath: String, expectedSha256: String): Result<ByteArray> =
        readPageBytesInMemory(localPath).mapCatching { plain ->
            val actual = EncryptedEssayPhotoStore.sha256Hex(plain)
            if (expectedSha256.isNotBlank()) {
                check(actual.equals(expectedSha256, ignoreCase = true)) { "PHOTO_INTEGRITY_MISMATCH" }
            }
            plain
        }

    fun saveEncryptedSession(
        prefs: SharedPreferences,
        encKey: String,
        plainJson: String,
    ): Result<Unit> = EncryptedExamV2SessionStore(
        prefs = prefs,
        cipher = ExamV2CryptoProvider.sessionCipher(),
    ).saveEncrypted(encKey, plainJson)

    fun loadOrMigrateSession(
        prefs: SharedPreferences,
        encKey: String,
        legacyKey: String,
        validator: (String) -> Boolean,
    ): EncryptedSessionReadOutcome = EncryptedExamV2SessionStore(
        prefs = prefs,
        cipher = ExamV2CryptoProvider.sessionCipher(),
    ).loadOrMigrate(encKey, legacyKey, validator)

    fun removeConfirmedSession(prefs: SharedPreferences, encKey: String, legacyKey: String) {
        EncryptedExamV2SessionStore(
            prefs = prefs,
            cipher = ExamV2CryptoProvider.sessionCipher(),
        ).removeConfirmed(encKey, legacyKey)
    }

    fun deleteAttemptPhotosIfConfirmed(
        context: Context,
        studentId: String,
        attemptId: String,
        serverConfirmedReceipt: Boolean,
    ) {
        EncryptedEssayPhotoStore(
            rootDir = rootDir(context),
            cipher = ExamV2CryptoProvider.photoCipher(),
        ).deleteAttemptAfterConfirmation(studentId, attemptId, serverConfirmedReceipt)
    }

    fun deleteSingleEncryptedPage(localPath: String): Boolean = runCatching {
        val file = File(localPath)
        if (file.exists()) file.delete() else true
    }.getOrDefault(false)

    /** Encodes a list of DTOs cleanly for encrypted Room outbox payloads. */
    inline fun <reified T> encodeJson(value: T): String =
        Json { ignoreUnknownKeys = true; encodeDefaults = true }.encodeToString(value)

    inline fun <reified T> decodeJson(raw: String): T =
        Json { ignoreUnknownKeys = true; encodeDefaults = true }.decodeFromString(raw)

    /** Shared V2 Outbox serialization schema entries stored inside encrypted Room BLOBs. */
    @Serializable
    data class OutboxAnswerV2(
        val questionId: String,
        val selectedOptionId: String? = null,
        val shortAnswerText: String = "",
        val flaggedForReview: Boolean = false,
    )

    @Serializable
    data class OutboxEssayPageV2(
        val pageId: String,
        val questionId: String,
        val localPath: String,
        val pageOrder: Int,
        val mimeType: String = "image/jpeg",
        val byteSize: Long = 0L,
        val sha256: String = "",
        val originalFileName: String = "",
        val storagePath: String = "",
        val isUploaded: Boolean = false,
        val uploadConfirmed: Boolean = false,
    )
}
