package com.example.data

import android.content.Context
import com.example.BuildConfig
import com.russhwolf.settings.Settings
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.auth.SettingsCodeVerifierCache
import io.github.jan.supabase.auth.SettingsSessionManager
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.storage.Storage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Pure Kotlin validator for MADAR FAMILY Supabase client configuration.
 * Enforces HTTPS, the exact shared TeacherHub host, and a non-secret publishable/anon key.
 */
object SupabaseConfigValidator {
    const val EXPECTED_PROJECT_REF = "oknpfsvmopdsgsfbbdcs"
    const val EXPECTED_SUPABASE_HOST = "$EXPECTED_PROJECT_REF.supabase.co"

    private val forbiddenUrlMarkers = listOf(
        "your_project",
        "placeholder",
        "example",
        "<project",
        "changeme",
        "dummy",
        "localhost",
        "127.0.0.1",
        "0.0.0.0",
    )

    private val forbiddenKeyMarkers = listOf(
        "your_publishable_key",
        "your_anon_key",
        "your_key",
        "placeholder",
        "example",
        "service_role",
        "service-role",
        "servicerole",
        "supabase_admin",
        "sb_secret_",
        "secret_key",
        "changeme",
        "dummy",
        "test-key",
        "test_key",
        "<",
        ">",
    )

    fun isValidUrl(rawUrl: String?): Boolean {
        val trimmed = rawUrl?.trim()?.trimEnd('/').orEmpty()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
        val lower = trimmed.lowercase()
        if (forbiddenUrlMarkers.any { it in lower }) return false

        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (uri.userInfo != null) return false
        if (!uri.host.equals(EXPECTED_SUPABASE_HOST, ignoreCase = true)) return false
        if (uri.port != -1 && uri.port != 443) return false
        if (!uri.path.isNullOrEmpty() && uri.path != "/") return false
        if (uri.query != null || uri.fragment != null) return false
        return true
    }

    fun isValidPublishableKey(rawKey: String?): Boolean {
        val trimmed = rawKey?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
        val lower = trimmed.lowercase()
        if (forbiddenKeyMarkers.any { it in lower }) return false

        if (lower.startsWith("sb_secret_")) return false

        if (trimmed.startsWith("sb_publishable_")) {
            val suffix = trimmed.removePrefix("sb_publishable_")
            return suffix.length >= 16 && suffix.all { it.isLetterOrDigit() || it == '_' || it == '-' }
        }

        val parts = trimmed.split('.')
        if (parts.size != 3) return false
        if (parts.any { it.isEmpty() || !isBase64UrlToken(it) }) return false

        val payloadBytes = decodeBase64Url(parts[1]) ?: return false
        val payloadJson = payloadBytes.toString(Charsets.UTF_8)
        val jsonObj = runCatching {
            SupabaseClientProvider.json.parseToJsonElement(payloadJson).jsonObject
        }.getOrNull() ?: return false

        val role = jsonObj["role"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()
        if (role != "anon") return false

        val ref = jsonObj["ref"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()
        if (!ref.isNullOrBlank() && ref != EXPECTED_PROJECT_REF) return false

        val iss = jsonObj["iss"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()
        if (!iss.isNullOrBlank() && "supabase" !in iss) return false

        return true
    }

    fun validate(rawUrl: String?, rawKey: String?): Boolean =
        isValidUrl(rawUrl) && isValidPublishableKey(rawKey)

    private fun isBase64UrlToken(segment: String): Boolean =
        segment.all { ch ->
            ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '-' || ch == '_' || ch == '='
        }

    private fun decodeBase64Url(input: String): ByteArray? {
        val clean = input.trimEnd('=')
        if (clean.isEmpty()) return null
        val out = ByteArray((clean.length * 3) / 4)
        var outIdx = 0
        var buffer = 0
        var bits = 0
        for (ch in clean) {
            val value = when (ch) {
                in 'A'..'Z' -> ch - 'A'
                in 'a'..'z' -> ch - 'a' + 26
                in '0'..'9' -> ch - '0' + 52
                '-' -> 62
                '_' -> 63
                else -> return null
            }
            buffer = (buffer shl 6) or value
            bits += 6
            if (bits >= 8) {
                bits -= 8
                if (outIdx >= out.size) return null
                out[outIdx++] = ((buffer shr bits) and 0xFF).toByte()
            }
        }
        return if (outIdx == out.size) out else out.copyOf(outIdx)
    }
}

/**
 * Provides the singleton [SupabaseClient] configured from [BuildConfig] secrets.
 * Refuses to instantiate a client or start network traffic when configuration is missing or invalid.
 */
object SupabaseClientProvider {

    const val AUTH_REDIRECT_SCHEME = "madar"
    const val AUTH_REDIRECT_HOST = "login-callback"
    const val AUTH_REDIRECT_URL = "$AUTH_REDIRECT_SCHEME://$AUTH_REDIRECT_HOST"

    private val _authSessionImportVersion = MutableStateFlow(0L)
    val authSessionImportVersion: StateFlow<Long> = _authSessionImportVersion.asStateFlow()

    fun notifyAuthSessionImported() {
        _authSessionImportVersion.update { it + 1L }
    }

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var cachedClient: SupabaseClient? = null

    @Volatile
    private var cachedConfigSignature: String? = null

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    fun init(context: Context) {
        val applicationContext = context.applicationContext
        appContext = applicationContext
        MadarOfflineCache.initialize(applicationContext)
    }

    val baseUrl: String
        get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    val anonKey: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    val isConfigured: Boolean
        get() = SupabaseConfigValidator.validate(baseUrl, anonKey)

    fun edgeFunctionUrl(functionName: String): String {
        check(isConfigured) { "Supabase configuration is missing or invalid." }
        return "$baseUrl/functions/v1/${functionName.trim().trim('/')}"
    }

    private fun resolveSettings(): Settings? {
        val ctx = appContext ?: return null
        return runCatching { createEncryptedSupabaseSettings(ctx) }.getOrNull()
    }

    fun clientOrNull(): SupabaseClient? {
        if (!isConfigured) return null
        val url = baseUrl
        val key = anonKey
        val sig = "$url|$key"
        cachedClient?.let { existing ->
            if (cachedConfigSignature == sig) return existing
        }
        return synchronized(this) {
            if (!isConfigured) return@synchronized null
            cachedClient?.takeIf { cachedConfigSignature == sig } ?: buildClient(url, key).also {
                cachedClient = it
                cachedConfigSignature = sig
            }
        }
    }

    /**
     * Returns an already-created client without triggering Supabase/Auth initialization.
     * Safe for optional diagnostics and JVM tests that must not initialize Android lifecycle APIs.
     */
    fun cachedClientOrNull(): SupabaseClient? = cachedClient

    val client: SupabaseClient
        get() = clientOrNull()
            ?: throw IllegalStateException("Supabase configuration is missing or invalid.")

    private fun buildClient(url: String, key: String): SupabaseClient =
        createSupabaseClient(
            supabaseUrl = url,
            supabaseKey = key,
        ) {
            install(Auth) {
                scheme = AUTH_REDIRECT_SCHEME
                host = AUTH_REDIRECT_HOST
                defaultRedirectUrl = AUTH_REDIRECT_URL
                val settings = resolveSettings()
                sessionManager = if (settings != null) {
                    SettingsSessionManager(settings)
                } else {
                    MemorySessionManager()
                }
                codeVerifierCache = if (settings != null) {
                    SettingsCodeVerifierCache(settings)
                } else {
                    MemoryCodeVerifierCache()
                }
            }
            install(Postgrest)
            install(Storage)
            install(Realtime)
            install(Functions)
            defaultSerializer = KotlinXSerializer(json)
        }
}
