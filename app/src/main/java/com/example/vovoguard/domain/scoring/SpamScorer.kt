package com.example.vovoguard.domain.scoring

import com.example.vovoguard.data.db.CallRecordDao
import java.time.Instant
import java.time.ZoneId

class SpamScorer(
    private val dao: CallRecordDao,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault()
) {

    companion object {
        const val THRESHOLD_AUTO_BLOCK = 25
        const val THRESHOLD_SILENCE = 10

        val HIGH_SPAM_DDDS = listOf("61", "71", "81")

        private const val SEVEN_DAYS_MS = 7 * 24 * 60 * 60 * 1000L
    }

    suspend fun calculateScore(phoneNumber: String): Int {
        var score = 0
        val normalizedNumber = phoneNumber.filter { it.isDigit() }

        if (BrazilianPhoneNumber.isTelemarketing(normalizedNumber)) {
            score += 30
        }

        if (BrazilianPhoneNumber.ddd(normalizedNumber) in HIGH_SPAM_DDDS) {
            score += 15
        }

        val sevenDaysAgo = clock() - SEVEN_DAYS_MS
        val callCount = dao.countCallsSince(normalizedNumber, sevenDaysAgo)
        score += when {
            callCount >= 10 -> 40
            callCount >= 5  -> 25
            callCount >= 3  -> 15
            callCount >= 1  -> 10
            else            -> 0
        }

        val afterHoursCalls = dao.getCallTimestamps(normalizedNumber).count { timestamp ->
            val hour = Instant.ofEpochMilli(timestamp).atZone(zone).hour
            hour < 8 || hour >= 20
        }
        if (afterHoursCalls >= 3) {
            score += 20
        }

        // Days in the last week with 3+ calls; grouping by full date avoids
        // merging the same day-of-year across different years.
        val busyDays = dao.getCallTimestampsSince(normalizedNumber, sevenDaysAgo)
            .groupBy { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
            .values
            .count { it.size >= 3 }
        score += busyDays * 10

        return score
    }
}
