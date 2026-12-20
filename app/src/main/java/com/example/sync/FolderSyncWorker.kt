package com.example.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.ImportExportManager
import com.example.data.SanctuaryDatabase
import com.example.data.SanctuaryRepository
import com.example.data.SettingsRepository
import com.example.widget.SanctuaryWidgetUpdater
import java.util.concurrent.TimeUnit

class FolderSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val appCtx = applicationContext
        val settingsRepo = SettingsRepository(appCtx)
        val cfg = settingsRepo.getFolderSyncConfigOnce()
        if (!cfg.isConfigured || !cfg.enabled) {
            FolderSyncScheduler.cancelPeriodic(appCtx)
            return Result.success()
        }

        val db = SanctuaryDatabase.getInstance(appCtx)
        val importExport = ImportExportManager(appCtx)
        val repository = SanctuaryRepository(appCtx, db.sanctuaryDao(), settingsRepo, importExport)
        val manager = FolderSyncManager(appCtx, repository, settingsRepo)
        return try {
            val outcome = manager.syncNowDetailed(reason = "workmanager", forceFullVerify = false)
            if (outcome.pulledChanges) {
                SanctuaryWidgetUpdater.updateAllNow(appCtx)
            }
            Result.success()
        } catch (t: Throwable) {
            Log.e("FolderSyncWorker", "Background folder sync failed", t)
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        } finally {
            manager.shutdown()
        }
    }
}

object FolderSyncScheduler {
    private const val UNIQUE_WORK_NAME = "sanctuary_folder_sync_periodic"

    fun syncPeriodicRegistration(
        context: Context,
        enabled: Boolean,
        configured: Boolean
    ) {
        val appCtx = context.applicationContext
        if (enabled && configured) {
            val request = PeriodicWorkRequestBuilder<FolderSyncWorker>(15L, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        } else {
            cancelPeriodic(appCtx)
        }
    }

    fun cancelPeriodic(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
    }
}
