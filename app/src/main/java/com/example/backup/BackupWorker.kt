package com.example.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.core.constants.AppConstants
import com.example.core.datastore.PreferencesManager
import com.example.database.AutovexDatabase
import java.util.concurrent.TimeUnit

class BackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val database = AutovexDatabase.getInstance(applicationContext)
            val preferencesManager = PreferencesManager(applicationContext)
            val backupManager = BackupManager(applicationContext, database, preferencesManager)

            val result = backupManager.createManualBackup()
            if (result.isSuccess) {
                Result.success()
            } else {
                Result.retry()
            }
        } catch (e: Exception) {
            Result.failure()
        }
    }

    companion object {
        fun schedulePeriodicBackup(context: Context) {
            if (!WorkManager.isInitialized()) return

            val backupRequest = PeriodicWorkRequestBuilder<BackupWorker>(
                24, TimeUnit.HOURS,
                6, TimeUnit.HOURS
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                AppConstants.BACKUP_WORK_TAG,
                ExistingPeriodicWorkPolicy.KEEP,
                backupRequest
            )
        }

        fun cancelPeriodicBackup(context: Context) {
            if (!WorkManager.isInitialized()) return

            WorkManager.getInstance(context).cancelUniqueWork(AppConstants.BACKUP_WORK_TAG)
        }
    }
}
