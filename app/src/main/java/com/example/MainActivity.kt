package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.data.SupabaseClientProvider
import com.example.presentation.navigation.MadarAppRoot
import io.github.jan.supabase.auth.handleDeeplinks

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SupabaseClientProvider.init(applicationContext)
        handleAuthDeepLink(intent)
        requestNotificationPermissionIfNeeded()
        enableEdgeToEdge()
        setContent {
            MadarAppRoot()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthDeepLink(intent)
    }

    /**
     * Supabase Kotlin 3.1.4 does not import an auth callback automatically.
     * Import it before Compose starts, then notify an already-running ViewModel.
     */
    private fun handleAuthDeepLink(incomingIntent: Intent?) {
        val authIntent = incomingIntent ?: return
        val callback = authIntent.data ?: return
        if (
            callback.scheme != SupabaseClientProvider.AUTH_REDIRECT_SCHEME ||
            callback.host != SupabaseClientProvider.AUTH_REDIRECT_HOST
        ) return

        if (!SupabaseClientProvider.isConfigured) {
            Log.e(TAG, "Received Madar auth callback, but Supabase is not configured.")
            return
        }

        runCatching {
            SupabaseClientProvider.client.handleDeeplinks(authIntent) {
                SupabaseClientProvider.notifyAuthSessionImported()
                Log.i(TAG, "Madar Family authentication session imported.")
            }
        }.onFailure { error ->
            Log.e(TAG, "Unable to process Madar authentication callback.", error)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICATION_PERMISSION_REQUEST_CODE)
        }
    }

    companion object {
        private const val TAG = "MadarFamilyAuth"
        private const val NOTIFICATION_PERMISSION_REQUEST_CODE = 4101
    }
}
