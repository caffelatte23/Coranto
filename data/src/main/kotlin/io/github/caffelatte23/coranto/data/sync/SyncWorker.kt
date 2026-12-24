package io.github.caffelatte23.coranto.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.caffelatte23.coranto.data.db.Digest
import java.util.concurrent.TimeUnit

interface SyncHost {
    val syncRunner: SyncRunner

    suspend fun onSynced(
        result: SyncResult,
        digest: Digest?,
    )
}

class SyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val host = applicationContext as SyncHost
        val result = host.syncRunner.run()
        host.onSynced(result, result.digest)
        return Result.success()
    }
}

fun scheduleSync(
    context: Context,
    intervalMin: Int,
    wifiOnly: Boolean,
    keep: Boolean = false,
) {
    val network = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
    val request =
        PeriodicWorkRequestBuilder<SyncWorker>(intervalMin.toLong(), TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
            .build()
    val policy = if (keep) ExistingPeriodicWorkPolicy.KEEP else ExistingPeriodicWorkPolicy.UPDATE
    WorkManager.getInstance(context).enqueueUniquePeriodicWork("sync", policy, request)
}
