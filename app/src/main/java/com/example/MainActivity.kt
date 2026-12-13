package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.data.SupabaseClientProvider
import com.example.data.MadarOfflineSyncScheduler
import com.example.data.MadarNetworkMonitor
import com.example.notifications.MadarNotificationDeepLinks
import com.example.presentation.navigation.MadarAppRoot
import io.github.jan.supabase.auth.handleDeeplinks
import kotlinx.coroutines.flow.MutableSharedFlow

class MainActivity : ComponentActivity() {
    private val notificationNavigationIntents = MutableSharedFlow<Intent>(replay = 1, extraBufferCapacity = 1)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SupabaseClientProvider.init(applicationContext)
        MadarNetworkMonitor.initialize(applicationContext)
        MadarOfflineSyncScheduler.schedule(applicationContext)
        handleAuthDeepLink(intent)
        forwardNotificationNavigation(intent)
        requestNotificationPermissionIfNeeded()
        enableEdgeToEdge()
        setContent {
            MadarAppRoot(incomingNavigationIntents = notificationNavigationIntents)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthDeepLink(intent)
        forwardNotificationNavigation(intent)
    }

    private fun forwardNotificationNavigation(incomingIntent: Intent?) {
        val source = incomingIntent ?: return
        // Foreground/local notifications carry the URI in Intent.data. Firebase-rendered
        // background notifications return FCM data keys as extras on the launcher Intent.
        val rawDeepLink = source.data?.toString()
            ?: source.getStringExtra("deep_link")
            ?: return
        if (!MadarNotificationDeepLinks.isSafeDeepLink(rawDeepLink)) return

        val navigationIntent = Intent(source).apply {
            data = Uri.parse(rawDeepLink)
        }
        notificationNavigationIntents.tryEmit(navigationIntent)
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
