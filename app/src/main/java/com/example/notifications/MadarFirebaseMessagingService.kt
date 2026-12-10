package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.SupabaseClientProvider
import com.example.data.repository.SupabaseAuthRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Receives Family notifications without trusting notification content as an authorization signal.
 * The server remains responsible for deciding the recipient; this service only renders the
 * already-authorized FCM message and forwards its destination to the app.
 */
class MadarFirebaseMessagingService : FirebaseMessagingService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        SupabaseClientProvider.init(applicationContext)
        ensureNotificationChannel()
    }

    @Suppress("DEPRECATION")
    override fun onNewToken(token: String) {
        if (token.isBlank()) return
        scope.launch {
            // The RPC is authenticated and will no-op/fail safely when no user session exists.
            SupabaseAuthRepository().registerFcmToken(token)
        }
    }

    @Suppress("DEPRECATION")
    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title
            ?: message.data["title"]
            ?: "مدار للأسرة"
        val body = message.notification?.body
            ?: message.data["body"].orEmpty()
        val destination = safeDeepLink(
            message.data["destination"] ?: message.data["deep_link"],
        )

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            destination?.let { data = it }
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            stableRequestCode(message.messageId ?: body),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        runCatching {
            NotificationManagerCompat.from(this).notify(
                stableRequestCode(message.messageId ?: body),
                notification,
            )
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "تحديثات مدار للأسرة",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "إشعارات الرسائل والإعلانات والحضور"
            },
        )
    }

    private fun stableRequestCode(value: String): Int = value.hashCode() and Int.MAX_VALUE

    private fun safeDeepLink(raw: String?): Uri? {
        val uri = raw?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: return null
        if (uri.scheme != "madar" || uri.host !in setOf("parent", "student")) return null
        if (uri.query != null || uri.fragment != null) return null
        return uri.takeIf {
            it.path in setOf("/home", "/notifications", "/messaging")
        }
    }

    companion object {
        const val CHANNEL_ID = "madar_family_updates"
    }
}
