package com.example.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.repository.SupabaseAuthRepository
import com.example.data.repository.SupabaseParentRepository
import com.example.data.repository.SupabaseStudentRepository
import com.example.domain.model.AccountRole
import com.example.domain.model.ScreenUiState
import java.util.concurrent.TimeUnit

/**
 * Refreshes previously cached reads using the currently authenticated user session.
 * The CONNECTED constraint means WorkManager holds this request while offline and runs it
 * after Android reports a validated network. It never uses service_role credentials.
 */
class MadarOfflineSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        SupabaseClientProvider.init(applicationContext)
        if (!SupabaseClientProvider.isConfigured) return Result.success()

        return try {
            val authRepository = SupabaseAuthRepository()
            val session = authRepository.restoreVerifiedSession() ?: return Result.success()

            when (session.role) {
                AccountRole.PARENT -> refreshParentData()
                AccountRole.STUDENT -> refreshStudentData(session.boundStudentId ?: return Result.success())
            }

            MadarOfflineCache.purgeExpiredSnapshots()
            Result.success()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (MadarOfflineCache.isConnectivityFailure(error)) {
                Result.retry()
            } else {
                // Authorization/schema errors should not loop as network retries.
                Result.failure()
            }
        }
    }

    private suspend fun refreshParentData() {
        val repository = SupabaseParentRepository()
        val account = repository.getParentAccount()
        requireRemoteSuccess(account, "parent profile")
        val children = repository.getChildren()
        val childList = (children as? ScreenUiState.Success)?.data.orEmpty()
        repository.getAllTeachers()
        repository.getWeeklySchedule()
        repository.getPaymentRecords(null)
        repository.getAnnouncements(null)
        repository.getNotifications()
        repository.getMessageThreads(null)
        repository.getPendingLinkRequests()
        repository.getFamilyRelations()

        childList.forEach { child ->
            repository.getTeachersForStudent(child.id)
            repository.getRecentActivities(child.id)
            repository.getUpcomingScheduleItems(child.id)
            repository.getAttendanceRecords(child.id)
            repository.getHomeworkTasks(child.id)
            repository.getExamResults(child.id)
            repository.getSubjectProgressSeries(child.id)
            repository.getTeacherEvaluations(child.id)
            repository.getAcademicReports(child.id)
        }
    }

    private suspend fun refreshStudentData(studentId: String) {
        val repository = SupabaseStudentRepository(studentId)
        requireRemoteSuccess(repository.getStudentProfile(), "student profile")
        repository.getLinkedTeachers()
        repository.getRecentActivities()
        repository.getUpcomingScheduleItems()
        repository.getAttendanceRecords()
        repository.getHomeworkTasks()
        repository.getExamResults()
        repository.getSubjectProgressSeries()
        repository.getTeacherEvaluations()
        repository.getAcademicReports()
        repository.getWeeklySchedule()
        repository.getAnnouncements()
        repository.getNotifications()
        repository.getMessageThreads()
    }

    private fun requireRemoteSuccess(state: ScreenUiState<*>, label: String) {
        when (state) {
            is ScreenUiState.Success -> if (state.isPartial) {
                throw java.io.IOException("Cached-only response while refreshing $label.")
            }
            is ScreenUiState.NoInternet -> throw java.io.IOException("Network unavailable while refreshing $label.")
            is ScreenUiState.Error -> error("Unable to refresh $label: ${state.description}")
            is ScreenUiState.NoPermission -> error("Permission denied while refreshing $label.")
            is ScreenUiState.DataUnavailable -> error("Data unavailable while refreshing $label.")
            is ScreenUiState.Empty -> Unit
            ScreenUiState.Loading -> Unit
        }
    }
}

object MadarOfflineSyncScheduler {
    private const val ONE_TIME_WORK_NAME = "madar-family-offline-refresh"
    private const val PERIODIC_WORK_NAME = "madar-family-periodic-refresh"

    fun schedule(context: Context) {
        val appContext = context.applicationContext
        val connected = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val oneTime = OneTimeWorkRequestBuilder<MadarOfflineSyncWorker>()
            .setConstraints(connected)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(ONE_TIME_WORK_NAME)
            .build()

        val periodic = PeriodicWorkRequestBuilder<MadarOfflineSyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(connected)
            .addTag(PERIODIC_WORK_NAME)
            .build()

        WorkManager.getInstance(appContext).enqueueUniqueWork(
            ONE_TIME_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            oneTime,
        )
        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            periodic,
        )
    }

    fun requestImmediateRefresh(context: Context) {
        val appContext = context.applicationContext
        val connected = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<MadarOfflineSyncWorker>()
            .setConstraints(connected)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(ONE_TIME_WORK_NAME)
            .build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            ONE_TIME_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}
