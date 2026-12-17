package com.example.notifications

import android.annotation.SuppressLint
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.MainActivity
import com.example.R
import com.example.domain.model.StudentPersonalItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

/**
 * Persistent local reminders for the signed-in student's own planner.
 * WorkManager is used so reminders survive process death and device restarts.
 */
object StudentPlannerReminderScheduler {
    private const val UNIQUE_PREFIX = "madar-student-planner:"
    private const val STUDENT_TAG_PREFIX = "madar-student-planner-student:"
    private const val ALL_REMINDERS_TAG = "madar-student-planner-reminder"

    fun schedule(context: Context, studentId: String, item: StudentPersonalItem) {
        if (studentId.isBlank() || item.id.isBlank()) return
        // Robolectric and some lightweight app hosts intentionally omit the WorkManager
        // initializer. Never let reminder scheduling crash navigation or authentication.
        val workManager = workManagerOrNull(context) ?: return
        val workName = uniqueName(studentId, item.id)
        val reminder = item.remindAt
        if (item.isCompleted || reminder.isNullOrBlank()) {
            workManager.cancelUniqueWork(workName)
            return
        }

        val reminderInstant = runCatching { OffsetDateTime.parse(reminder).toInstant() }.getOrNull() ?: return
        val delayMillis = ChronoUnit.MILLIS.between(java.time.Instant.now(), reminderInstant)
        if (delayMillis <= 0L) {
            WorkManager.getInstance(context).cancelUniqueWork(workName)
            return
        }

        val request = OneTimeWorkRequestBuilder<StudentPlannerReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    KEY_STUDENT_ID to studentId,
                    KEY_ITEM_ID to item.id,
                    KEY_TITLE to item.title.take(160),
                    KEY_DETAILS to item.details.orEmpty().take(500),
                ),
            )
            .addTag(STUDENT_TAG_PREFIX + studentId)
            .addTag(ALL_REMINDERS_TAG)
            .build()

        workManager.enqueueUniqueWork(
            workName,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancel(context: Context, studentId: String, itemId: String) {
        if (studentId.isBlank() || itemId.isBlank()) return
        workManagerOrNull(context)?.cancelUniqueWork(uniqueName(studentId, itemId))
    }

    fun cancelStudent(context: Context, studentId: String) {
        if (studentId.isBlank()) return
        workManagerOrNull(context)?.cancelAllWorkByTag(STUDENT_TAG_PREFIX + studentId)
    }

    fun cancelAll(context: Context) {
        workManagerOrNull(context)?.cancelAllWorkByTag(ALL_REMINDERS_TAG)
    }

    private fun workManagerOrNull(context: Context): WorkManager? =
        runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull()

    private fun uniqueName(studentId: String, itemId: String) = "$UNIQUE_PREFIX$studentId:$itemId"

    internal const val KEY_STUDENT_ID = "student_id"
    internal const val KEY_ITEM_ID = "item_id"
    internal const val KEY_TITLE = "title"
    internal const val KEY_DETAILS = "details"
}

class StudentPlannerReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    @SuppressLint("MissingPermission")
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val studentId = inputData.getString(StudentPlannerReminderScheduler.KEY_STUDENT_ID).orEmpty()
        val itemId = inputData.getString(StudentPlannerReminderScheduler.KEY_ITEM_ID).orEmpty()
        val title = inputData.getString(StudentPlannerReminderScheduler.KEY_TITLE).orEmpty()
        val details = inputData.getString(StudentPlannerReminderScheduler.KEY_DETAILS).orEmpty()

        if (studentId.isBlank() || itemId.isBlank() || title.isBlank()) return@withContext Result.failure()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return@withContext Result.success()
        }

        createNotificationChannel()
        val destination = Uri.parse("madar://student/planner")
        val intent = Intent(Intent.ACTION_VIEW, destination, applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val requestCode = itemId.hashCode() and Int.MAX_VALUE
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val body = details.ifBlank { "موعدك المحدد وصل. افتح جدولك الشخصي لمتابعة المهمة." }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("تذكير من جدولك الشخصي")
            .setContentText(title)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$title\n$body"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(requestCode, notification)
        }.fold(
            onSuccess = { Result.success() },
            onFailure = { Result.retry() },
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "تذكيرات جدول الطالب",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "تذكيرات الملاحظات والمهام والمواعيد الشخصية للطالب."
            },
        )
    }

    companion object {
        const val CHANNEL_ID = "madar_student_personal_reminders"
    }
}
