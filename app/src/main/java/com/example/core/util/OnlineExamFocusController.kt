package com.example.core.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ExamFocusSessionState(
    val isActive: Boolean = false,
    val studentId: String = "",
    val targetId: String = "",
    val attemptId: String = "",
    val title: String = "",
    val startedAtMillis: Long = 0L,
    val endsAtMillis: Long? = null,
    val timeLimitMinutes: Int? = null,
)

/**
 * Coordinates distraction-free notifications during an active online exam session.
 *
 * Notifications are NEVER dropped, deleted, or blocked via Do Not Disturb.
 * Instead, while an exam session is active, incoming app notifications are routed to
 * [SILENT_CHANNEL_ID] (IMPORTANCE_LOW, no heads-up banner, no sound/vibration) so they remain
 * accessible in the notification shade without interrupting the student.
 *
 * Session state is persisted in private SharedPreferences so it survives Activity recreation
 * and process death.
 */
object OnlineExamFocusController {

    const val DEFAULT_CHANNEL_ID = "madar_family_updates"
    const val SILENT_CHANNEL_ID = "madar_exam_focus_silent"

    private const val PREFS_NAME = "madar_exam_focus_state"
    private const val KEY_ACTIVE = "is_active"
    private const val KEY_STUDENT_ID = "student_id"
    private const val KEY_TARGET_ID = "target_id"
    private const val KEY_ATTEMPT_ID = "attempt_id"
    private const val KEY_TITLE = "title"
    private const val KEY_STARTED_AT = "started_at_millis"
    private const val KEY_ENDS_AT = "ends_at_millis"
    private const val KEY_TIME_LIMIT = "time_limit_minutes"

    private val _state = MutableStateFlow(ExamFocusSessionState())
    val state: StateFlow<ExamFocusSessionState> = _state.asStateFlow()

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                DEFAULT_CHANNEL_ID,
                "تحديثات مدار للأسرة",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "إشعارات الرسائل والإعلانات والحضور"
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                SILENT_CHANNEL_ID,
                "إشعارات هادئة أثناء الامتحان",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "تصل الإشعارات بصمت داخل مركز الإشعارات دون مقاطعة الطالب أثناء جلسة الامتحان."
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                setShowBadge(false)
            },
        )
    }

    fun restore(context: Context): ExamFocusSessionState {
        ensureChannels(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val active = prefs.getBoolean(KEY_ACTIVE, false)
        val restored = if (!active) {
            ExamFocusSessionState()
        } else {
            ExamFocusSessionState(
                isActive = true,
                studentId = prefs.getString(KEY_STUDENT_ID, "").orEmpty(),
                targetId = prefs.getString(KEY_TARGET_ID, "").orEmpty(),
                attemptId = prefs.getString(KEY_ATTEMPT_ID, "").orEmpty(),
                title = prefs.getString(KEY_TITLE, "").orEmpty(),
                startedAtMillis = prefs.getLong(KEY_STARTED_AT, 0L),
                endsAtMillis = if (prefs.contains(KEY_ENDS_AT)) prefs.getLong(KEY_ENDS_AT, 0L) else null,
                timeLimitMinutes = if (prefs.contains(KEY_TIME_LIMIT)) prefs.getInt(KEY_TIME_LIMIT, 0) else null,
            )
        }
        _state.value = restored
        return restored
    }

    fun activate(
        context: Context,
        studentId: String,
        targetId: String,
        attemptId: String,
        title: String,
        startedAtMillis: Long = System.currentTimeMillis(),
        endsAtMillis: Long? = null,
        timeLimitMinutes: Int? = null,
    ) {
        ensureChannels(context)
        val next = ExamFocusSessionState(
            isActive = true,
            studentId = studentId,
            targetId = targetId,
            attemptId = attemptId,
            title = title,
            startedAtMillis = startedAtMillis,
            endsAtMillis = endsAtMillis,
            timeLimitMinutes = timeLimitMinutes,
        )
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ACTIVE, true)
            .putString(KEY_STUDENT_ID, next.studentId)
            .putString(KEY_TARGET_ID, next.targetId)
            .putString(KEY_ATTEMPT_ID, next.attemptId)
            .putString(KEY_TITLE, next.title)
            .putLong(KEY_STARTED_AT, next.startedAtMillis)
            .apply {
                if (next.endsAtMillis != null) putLong(KEY_ENDS_AT, next.endsAtMillis) else remove(KEY_ENDS_AT)
                if (next.timeLimitMinutes != null) putInt(KEY_TIME_LIMIT, next.timeLimitMinutes) else remove(KEY_TIME_LIMIT)
            }
            .apply()
        _state.value = next
    }

    fun deactivate(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
        _state.value = ExamFocusSessionState()
    }

    fun isExamFocusActive(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val active = prefs.getBoolean(KEY_ACTIVE, false)
        if (_state.value.isActive != active) {
            restore(context)
        }
        return active
    }

    fun resolveChannelId(context: Context): String {
        ensureChannels(context)
        return if (isExamFocusActive(context)) SILENT_CHANNEL_ID else DEFAULT_CHANNEL_ID
    }

    fun resolveNotificationPriority(context: Context): Int =
        if (isExamFocusActive(context)) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH
}
