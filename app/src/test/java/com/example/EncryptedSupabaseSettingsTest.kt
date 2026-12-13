package com.example.data

import com.russhwolf.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EncryptedSupabaseSettingsTest {

    private class FakeCipher : AtRestCipher {
        override fun encrypt(plainText: ByteArray): ByteArray =
            plainText.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()

        override fun decrypt(cipherText: ByteArray): ByteArray = encrypt(cipherText)
    }

    private class MemorySettings : Settings {
        private val values = linkedMapOf<String, Any>()
        override val keys: Set<String> get() = values.keys.toSet()
        override val size: Int get() = values.size

        override fun clear() = values.clear()
        override fun remove(key: String) { values.remove(key) }
        override fun hasKey(key: String): Boolean = values.containsKey(key)

        override fun putInt(key: String, value: Int) { values[key] = value }
        override fun getInt(key: String, defaultValue: Int): Int = getIntOrNull(key) ?: defaultValue
        override fun getIntOrNull(key: String): Int? = values[key] as? Int

        override fun putLong(key: String, value: Long) { values[key] = value }
        override fun getLong(key: String, defaultValue: Long): Long = getLongOrNull(key) ?: defaultValue
        override fun getLongOrNull(key: String): Long? = values[key] as? Long

        override fun putString(key: String, value: String) { values[key] = value }
        override fun getString(key: String, defaultValue: String): String = getStringOrNull(key) ?: defaultValue
        override fun getStringOrNull(key: String): String? = values[key] as? String

        override fun putFloat(key: String, value: Float) { values[key] = value }
        override fun getFloat(key: String, defaultValue: Float): Float = getFloatOrNull(key) ?: defaultValue
        override fun getFloatOrNull(key: String): Float? = values[key] as? Float

        override fun putDouble(key: String, value: Double) { values[key] = value }
        override fun getDouble(key: String, defaultValue: Double): Double = getDoubleOrNull(key) ?: defaultValue
        override fun getDoubleOrNull(key: String): Double? = values[key] as? Double

        override fun putBoolean(key: String, value: Boolean) { values[key] = value }
        override fun getBoolean(key: String, defaultValue: Boolean): Boolean = getBooleanOrNull(key) ?: defaultValue
        override fun getBooleanOrNull(key: String): Boolean? = values[key] as? Boolean
    }

    @Test
    fun `new auth values are encrypted before reaching preferences and round trip correctly`() {
        val delegate = MemorySettings()
        val secure = EncryptedSupabaseSettings(delegate, FakeCipher())
        val tokenPayload = """{"access_token":"private-session-token","refresh_token":"refresh-secret"}"""

        secure.putString("supabase_session", tokenPayload)

        val rawValue = delegate.getStringOrNull("supabase_session")!!
        assertTrue(rawValue.startsWith("ENC1:"))
        assertFalse(rawValue.contains("private-session-token"))
        assertFalse(rawValue.contains("refresh-secret"))
        assertEquals(tokenPayload, secure.getStringOrNull("supabase_session"))
    }

    @Test
    fun `legacy plaintext auth values are migrated on first read`() {
        val delegate = MemorySettings()
        val legacy = """{"access_token":"legacy-access-token"}"""
        delegate.putString("legacy_session", legacy)
        val secure = EncryptedSupabaseSettings(delegate, FakeCipher())

        assertEquals(legacy, secure.getStringOrNull("legacy_session"))
        assertTrue(delegate.getStringOrNull("legacy_session")!!.startsWith("ENC1:"))
        assertFalse(delegate.getStringOrNull("legacy_session")!!.contains("legacy-access-token"))
    }

    @Test
    fun `all supported primitive types survive encrypted persistence`() {
        val secure = EncryptedSupabaseSettings(MemorySettings(), FakeCipher())
        secure.putInt("int", 17)
        secure.putLong("long", 99L)
        secure.putFloat("float", 1.25f)
        secure.putDouble("double", 4.5)
        secure.putBoolean("bool", true)
        secure.putString("text", "value")

        assertEquals(17, secure.getInt("int", -1))
        assertEquals(99L, secure.getLong("long", -1))
        assertEquals(1.25f, secure.getFloat("float", -1f), 0.0001f)
        assertEquals(4.5, secure.getDouble("double", -1.0), 0.0001)
        assertTrue(secure.getBoolean("bool", false))
        assertEquals("value", secure.getString("text", ""))
    }
}
