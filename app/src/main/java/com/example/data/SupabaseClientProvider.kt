package com.example.data

import android.content.Context
import com.example.BuildConfig
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.auth.SettingsCodeVerifierCache
import io.github.jan.supabase.auth.SettingsSessionManager
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.github.jan.supabase.storage.Storage
import kotlinx.serialization.json.Json

/**
 * Provides the singleton [SupabaseClient] configured from [BuildConfig] secrets.
 * Persists Auth sessions safely in private SharedPreferences when initialized with Android Context,
 * falling back to in-memory storage during JVM unit tests.
 */
object SupabaseClientProvider {

    @Volatile
    private var appContext: Context? = null

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    val baseUrl: String
        get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    val anonKey: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://") &&
            !baseUrl.contains("placeholder", ignoreCase = true) &&
            anonKey.isNotBlank() &&
            !anonKey.contains("placeholder", ignoreCase = true)

    fun edgeFunctionUrl(functionName: String): String =
        "$baseUrl/functions/v1/${functionName.trim().trim('/')}"

    private fun resolveSettings(): Settings? {
        val ctx = appContext ?: return null
        return runCatching {
            val prefs = ctx.getSharedPreferences("madar_family_supabase_session", Context.MODE_PRIVATE)
            SharedPreferencesSettings(prefs)
        }.getOrNull()
    }

    val client: SupabaseClient by lazy {
        val url = if (baseUrl.isNotBlank()) baseUrl else "https://placeholder.supabase.co"
        val key = if (anonKey.isNotBlank()) anonKey else "placeholder-key"

        createSupabaseClient(
            supabaseUrl = url,
            supabaseKey = key,
        ) {
            install(Auth) {
                scheme = "madar"
                host = "login-callback"
                defaultRedirectUrl = "madar://login-callback"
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
            defaultSerializer = KotlinXSerializer(json)
        }
    }
}
