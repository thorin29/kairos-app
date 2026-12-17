package com.kairos.app.data.share

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Tells the server Share my location was switched on or off, or its location
 * permission taken away (0.643.7). It used to be one try: offline, the
 * parents never heard. Now it waits for a network and retries for a day.
 */
class ReportSharingWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val on = inputData.getBoolean(KEY_ON, false)
        val reason = inputData.getString(KEY_REASON) ?: return Result.success()
        val container = (applicationContext as? com.kairos.app.KairosApp)?.container ?: return Result.retry()
        val told = runCatching { container.sessionRepository.reportSharingFromBackground(on = on, reason = reason) }.getOrDefault(false)
        return when {
            told == null || told -> Result.success()
            runAttemptCount >= MAX_TRIES -> Result.failure()
            else -> Result.retry()
        }
    }

    companion object {
        private const val KEY_ON = "on"
        private const val KEY_REASON = "reason"
        private const val UNIQUE = "report-sharing"
        /** With backoff from 30 s doubling, about a day of tries. */
        private const val MAX_TRIES = 12

        fun enqueue(context: Context, on: Boolean, reason: String) {
            val data = Data.Builder().putBoolean(KEY_ON, on).putString(KEY_REASON, reason).build()
            val req = OneTimeWorkRequestBuilder<ReportSharingWorker>()
                .setInputData(data)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(UNIQUE, ExistingWorkPolicy.REPLACE, req)
        }
    }
}
