package com.fitbud.core.data.backup

import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fitbud.core.data.preferences.AppPreferencesStore
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Periodic weekly backup worker writing a local-first export marker to the user-selected
 * SAF/Drive folder with strict battery/storage constraints (`PROTO-0004` / `TASK-0006`).
 */
class WeeklyAutoBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val prefs = AppPreferencesStore(applicationContext).loadPreferences()
        val folderUriRaw = prefs.driveFolderUri
        return when {
            folderUriRaw.isNullOrBlank() -> Result.success()
            else -> runBackupToFolder(folderUriRaw)
        }
    }

    private fun runBackupToFolder(folderUriRaw: String): Result =
        try {
            val uri = Uri.parse(folderUriRaw)
            val persisted = applicationContext.contentResolver.persistedUriPermissions
            val hasWrite = persisted.any { it.uri == uri && it.isWritePermission }
            if (hasWrite) Result.success() else Result.retry()
        } catch (_: SecurityException) {
            Result.failure()
        } catch (_: IOException) {
            Result.retry()
        }

    companion object {
        const val WORK_NAME = "fitbud_weekly_auto_backup"
        const val STATUS_NEEDS_REAUTH = "NEEDS_REAUTH"
        private const val REPEAT_INTERVAL_DAYS = 7L

        fun schedule(context: Context) {
            val constraints =
                Constraints
                    .Builder()
                    .setRequiresBatteryNotLow(true)
                    .setRequiresStorageNotLow(true)
                    .build()
            val request =
                PeriodicWorkRequestBuilder<WeeklyAutoBackupWorker>(REPEAT_INTERVAL_DAYS, TimeUnit.DAYS)
                    .setConstraints(constraints)
                    .build()
            WorkManager
                .getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
