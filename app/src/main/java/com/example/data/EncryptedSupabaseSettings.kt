package com.example.data

import android.content.Context
import android.util.Base64
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings

/**
 * Secure adapter for Supabase Kotlin's SettingsSessionManager and SettingsCodeVerifierCache.
 * New values are AES-GCM encrypted before SharedPreferences sees them.
 */
internal class EncryptedSupabaseSettings(
    private val delegate: Settings,
    private val cipher: AtRestCipher,
) : Settings {

    override val keys: Set<String> get() = delegate.keys
    override val size: Int get() = delegate.size

    override fun clear() = delegate.clear()
    override fun remove(key: String) = delegate.remove(key)
    override fun hasKey(key: String): Boolean = delegate.hasKey(key)

    override fun putInt(key: String, value: Int) = putEncoded(key, "I", value.toString())
    override fun getInt(key: String, defaultValue: Int): Int = getIntOrNull(key) ?: defaultValue
    override fun getIntOrNull(key: String): Int? = getDecoded(key, "I")?.toIntOrNull()

    override fun putLong(key: String, value: Long) = putEncoded(key, "L", value.toString())
    override fun getLong(key: String, defaultValue: Long): Long = getLongOrNull(key) ?: defaultValue
    override fun getLongOrNull(key: String): Long? = getDecoded(key, "L")?.toLongOrNull()

    override fun putString(key: String, value: String) = putEncoded(key, "S", value)
    override fun getString(key: String, defaultValue: String): String = getStringOrNull(key) ?: defaultValue
    override fun getStringOrNull(key: String): String? = getDecoded(key, "S")

    override fun putFloat(key: String, value: Float) = putEncoded(key, "F", value.toString())
    override fun getFloat(key: String, defaultValue: Float): Float = getFloatOrNull(key) ?: defaultValue
    override fun getFloatOrNull(key: String): Float? = getDecoded(key, "F")?.toFloatOrNull()

    override fun putDouble(key: String, value: Double) = putEncoded(key, "D", value.toString())
    override fun getDouble(key: String, defaultValue: Double): Double = getDoubleOrNull(key) ?: defaultValue
    override fun getDoubleOrNull(key: String): Double? = getDecoded(key, "D")?.toDoubleOrNull()

    override fun putBoolean(key: String, value: Boolean) = putEncoded(key, "B", value.toString())
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = getBooleanOrNull(key) ?: defaultValue
    override fun getBooleanOrNull(key: String): Boolean? = getDecoded(key, "B")?.toBooleanStrictOrNull()

    private fun putEncoded(key: String, type: String, value: String) {
        val clearText = "$type|$value".encodeToByteArray()
        val encrypted = cipher.encrypt(clearText)
        delegate.putString(key, ENCRYPTED_PREFIX + Base64.encodeToString(encrypted, Base64.NO_WRAP))
    }

    private fun getDecoded(key: String, expectedType: String): String? {
        val stored = runCatching { delegate.getStringOrNull(key) }.getOrNull()
        if (stored != null && stored.startsWith(ENCRYPTED_PREFIX)) {
            val encoded = stored.removePrefix(ENCRYPTED_PREFIX)
            return runCatching {
                val clearText = cipher.decrypt(Base64.decode(encoded, Base64.NO_WRAP)).decodeToString()
                val separator = clearText.indexOf('|')
                if (separator <= 0 || clearText.substring(0, separator) != expectedType) null
                else clearText.substring(separator + 1)
            }.getOrElse {
                // Never interpret a failed encrypted value as legacy plaintext.
                delegate.remove(key)
                null
            }
        }

        // Lazy one-time migration for values written by the previous plaintext SDK settings store.
        val legacyValue = when (expectedType) {
            "S" -> stored
            "I" -> runCatching { delegate.getIntOrNull(key) }.getOrNull()?.toString()
            "L" -> runCatching { delegate.getLongOrNull(key) }.getOrNull()?.toString()
            "F" -> runCatching { delegate.getFloatOrNull(key) }.getOrNull()?.toString()
            "D" -> runCatching { delegate.getDoubleOrNull(key) }.getOrNull()?.toString()
            "B" -> runCatching { delegate.getBooleanOrNull(key) }.getOrNull()?.toString()
            else -> null
        } ?: return null

        runCatching { putEncoded(key, expectedType, legacyValue) }
        return legacyValue
    }

    companion object {
        private const val ENCRYPTED_PREFIX = "ENC1:"
    }
}

/**
 * Eagerly migrates all legacy SDK entries. The migration is restart-safe: values already carrying
 * the ENC1 marker are skipped, so an interrupted migration can safely continue next launch.
 */
internal fun createEncryptedSupabaseSettings(context: Context): Settings {
    val preferences = context.getSharedPreferences(
        "madar_family_supabase_session",
        Context.MODE_PRIVATE,
    )
    val delegate = SharedPreferencesSettings(preferences)
    val secure = EncryptedSupabaseSettings(
        delegate = delegate,
        cipher = AndroidKeystoreAesGcmCipher("madar_family_supabase_auth_v1"),
    )

    delegate.keys.toList().forEach { key ->
        val stringValue = runCatching { delegate.getStringOrNull(key) }.getOrNull()
        if (stringValue?.startsWith("ENC1:") == true) return@forEach
        when {
            stringValue != null -> secure.getStringOrNull(key)
            runCatching { delegate.getIntOrNull(key) }.getOrNull() != null -> secure.getIntOrNull(key)
            runCatching { delegate.getLongOrNull(key) }.getOrNull() != null -> secure.getLongOrNull(key)
            runCatching { delegate.getFloatOrNull(key) }.getOrNull() != null -> secure.getFloatOrNull(key)
            runCatching { delegate.getDoubleOrNull(key) }.getOrNull() != null -> secure.getDoubleOrNull(key)
            runCatching { delegate.getBooleanOrNull(key) }.getOrNull() != null -> secure.getBooleanOrNull(key)
        }
    }

    return secure
}
