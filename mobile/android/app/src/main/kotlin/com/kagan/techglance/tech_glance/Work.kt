package com.kagan.techglance.tech_glance

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

object Work {
    private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun enqueueSync(context: Context) {
        val req = OneTimeWorkRequest.Builder(FeedSyncWorker::class.java)
            .setConstraints(network)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("sync", ExistingWorkPolicy.APPEND_OR_REPLACE, req)
    }

    fun ensurePeriodic(context: Context) {
        val req = PeriodicWorkRequest.Builder(FeedSyncWorker::class.java, 12, TimeUnit.HOURS)
            .setConstraints(network)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("sync-periodic", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun requestOnDemand(context: Context, kind: String, url: String, itemId: String): String {
        val requestId = if (kind == "refresh") "" else "r" + UUID.randomUUID().toString().replace("-", "").take(16)
        val data = Data.Builder()
            .putString("mode", "on_demand")
            .putString("kind", kind)
            .putString("url", url)
            .putString("item_id", itemId)
            .putString("request_id", requestId)
            .build()
        val req = OneTimeWorkRequest.Builder(DispatchWorker::class.java)
            .setConstraints(network)
            .setInputData(data)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        WorkManager.getInstance(context).enqueue(req)
        return requestId
    }

    fun fetchResult(context: Context, requestId: String) {
        val req = OneTimeWorkRequest.Builder(ResultWorker::class.java)
            .setConstraints(network)
            .setInputData(Data.Builder().putString("request_id", requestId).build())
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("result-$requestId", ExistingWorkPolicy.KEEP, req)
    }

    fun checkBriefing(context: Context, date: String, slot: String) {
        val req = OneTimeWorkRequest.Builder(BriefingCheckWorker::class.java)
            .setConstraints(network)
            .setInputData(Data.Builder().putString("date", date).putString("slot", slot).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("briefing-$date-$slot", ExistingWorkPolicy.KEEP, req)
    }
}

class FeedSyncWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val result = FeedSync.run(applicationContext)
        return if (result == "error" && runAttemptCount < 3) Result.retry() else Result.success()
    }
}

class DispatchWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val prefs = TgPrefs(applicationContext)
        if (!prefs.configured) return Result.failure()
        val inputs = linkedMapOf("mode" to (inputData.getString("mode") ?: "on_demand"))
        listOf("kind", "url", "item_id", "request_id").forEach { key ->
            val value = inputData.getString(key) ?: ""
            if (value.isNotEmpty()) inputs[key] = value
        }
        val code = try {
            GitHub(prefs).dispatch(inputs)
        } catch (e: IOException) {
            return if (runAttemptCount < 3) Result.retry() else fail("Bağlantı hatası")
        }
        if (code != 204) return fail("GitHub HTTP $code")
        val requestId = inputs["request_id"] ?: ""
        if (requestId.isNotEmpty()) prefs.addPending(requestId, inputs["url"] ?: "", inputs["item_id"] ?: "")
        return Result.success()
    }

    private fun fail(reason: String): Result {
        Notifier.system(applicationContext, "İstek gönderilemedi", "$reason. Ayarlar ekranından token ve repo adını kontrol et.")
        return Result.failure()
    }
}

class ResultWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val requestId = inputData.getString("request_id") ?: return Result.failure()
        val ok = try {
            FeedSync.fetchResult(applicationContext, requestId)
        } catch (e: IOException) {
            false
        }
        return if (ok || runAttemptCount >= 4) Result.success() else Result.retry()
    }
}

class BriefingCheckWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val date = inputData.getString("date") ?: return Result.failure()
        val slot = inputData.getString("slot") ?: return Result.failure()
        val ok = try {
            FeedSync.fetchBriefing(applicationContext, date, slot)
        } catch (e: IOException) {
            false
        }
        return if (ok || runAttemptCount >= 2) Result.success() else Result.retry()
    }
}
