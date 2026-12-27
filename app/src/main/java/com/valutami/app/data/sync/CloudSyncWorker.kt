package com.valutami.app.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.valutami.app.BuildConfig
import com.valutami.app.ValutaMiApplication
import java.util.concurrent.TimeUnit

class CloudSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? ValutaMiApplication ?: return Result.failure()
        if (!app.syncManager.isAvailable || !app.syncManager.state.value.isSignedIn) {
            return Result.success()
        }
        val res = app.syncManager.syncNow()
        return if (res.success || !res.canRetry) Result.success() else Result.retry()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "valutami_cloud_sync"

        /** Waits a moment, so that several edits in a row travel together. */
        fun enqueueOneShot(context: Context) {
            if (!BuildConfig.FIREBASE_ENABLED) return
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<CloudSyncWorker>()
                .setConstraints(constraints)
                .setInitialDelay(10, TimeUnit.SECONDS)
                .build()
            // Saving a grade must never fail because the sync could not be scheduled: the next edit tries again.
            runCatching { WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, req) }
        }
    }
}
