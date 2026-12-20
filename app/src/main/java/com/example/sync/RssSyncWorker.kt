package com.example.sync

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.RssSyncManager
import com.example.data.SanctuaryDatabase
import java.util.concurrent.TimeUnit

/**
 * Periodischer WorkManager-Job, der abonnierte RSS-Feeds bei bestehender
 * Internetverbindung im Hintergrund aktualisiert und offline als Markdown speichert.
 */
class RssSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val db = SanctuaryDatabase.getInstance(applicationContext)
            val manager = RssSyncManager(db.rssDao())
            manager.syncAllEnabled()
            Result.success()
        } catch (t: Throwable) {
            Log.e("RssSyncWorker", "RSS sync failed", t)
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}

object RssSyncScheduler {
    private const val UNIQUE_WORK_NAME = "sanctuary_rss_sync_periodic"

    fun schedulePeriodic(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<RssSyncWorker>(6L, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
