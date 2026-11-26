package com.example.vovoguard.worker

import android.content.Context
import androidx.work.*
import com.example.vovoguard.data.repository.CallRepository
import com.example.vovoguard.domain.scoring.SpamScorer
import java.util.concurrent.TimeUnit

class SuspectAnalysisWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repository = CallRepository(applicationContext)
        val db = com.example.vovoguard.data.db.AppDatabase.getInstance(applicationContext)
        val scorer = SpamScorer(db.callRecordDao())

        val thirtyDaysAgo = System.currentTimeMillis() - (30 * 24 * 60 * 60 * 1000L)
        val candidates = repository.getDistinctUnblockedNumbers(thirtyDaysAgo)

        for (number in candidates) {
            val score = scorer.calculateScore(number)
            if (score >= SpamScorer.THRESHOLD_AUTO_BLOCK) {
                val callCount = db.callRecordDao().countCallsSince(number, thirtyDaysAgo)
                repository.autoBlockNumber(number, callCount)
            }
        }

        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<SuspectAnalysisWorker>(6, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiresBatteryNotLow(true)
                        .build()
                )
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "suspect_analysis",
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
