package com.scriptedgenius.filemanager.core.background

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.scriptedgenius.filemanager.FolioApplication
import com.scriptedgenius.filemanager.core.data.SafeFileOperations
import java.io.File
import java.util.concurrent.TimeUnit

class IndexWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? FolioApplication ?: return Result.failure()
        return runCatching {
            // 1. Run incremental Room + FTS4 storage scan
            app.container.indexer.runIncrementalScan()

            // 2. Auto-purge Recycle Bin items older than 30 days
            val cutoffMs = System.currentTimeMillis() - SafeFileOperations.TRASH_RETENTION_MS
            val trashDao = app.container.database.trashDao()
            val expired = trashDao.getOlderThan(cutoffMs)
            if (expired.isNotEmpty()) {
                val removedKeys = mutableListOf<String>()
                expired.forEach { entry ->
                    SafeFileOperations.deleteTreeHard(File(entry.trashPath))
                    removedKeys.add(entry.trashPath)
                }
                trashDao.deleteByPaths(removedKeys)
            }

            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_PERIODIC_NAME = "folio_periodic_index_work"
        private const val UNIQUE_EXPEDITED_NAME = "folio_expedited_index_work"

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiresCharging(false)
                .setRequiresDeviceIdle(true)
                .build()

            val request = PeriodicWorkRequestBuilder<IndexWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()

            runCatching {
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    UNIQUE_PERIODIC_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            }
        }

        fun enqueueExpedited(context: Context) {
            val request = OneTimeWorkRequestBuilder<IndexWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()

            runCatching {
                WorkManager.getInstance(context).enqueueUniqueWork(
                    UNIQUE_EXPEDITED_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
            }
        }
    }
}
