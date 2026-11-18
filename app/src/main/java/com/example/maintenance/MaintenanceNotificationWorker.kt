package com.example.maintenance

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.core.constants.AppConstants
import com.example.database.AutovexDatabase
import java.util.concurrent.TimeUnit

class MaintenanceNotificationWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val database = AutovexDatabase.getInstance(applicationContext)
            val prefs = com.example.core.datastore.PreferencesManager(applicationContext)
            MaintenanceNotificationHelper.evaluateAndNotify(
                context = applicationContext,
                database = database,
                preferencesManager = prefs
            )
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val IMMEDIATE_WORK_NAME = "autovex_maintenance_immediate_check"

        fun schedulePeriodicCheck(context: Context) {
            if (!WorkManager.isInitialized()) return

            val request = PeriodicWorkRequestBuilder<MaintenanceNotificationWorker>(
                12, TimeUnit.HOURS,
                2, TimeUnit.HOURS
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                AppConstants.MAINTENANCE_WORK_TAG,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun triggerImmediateCheck(context: Context) {
            if (!WorkManager.isInitialized()) return

            val request = OneTimeWorkRequestBuilder<MaintenanceNotificationWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
