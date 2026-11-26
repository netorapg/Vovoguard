package com.example.vovoguard.domain.scoring

import com.example.vovoguard.data.db.CallRecordDao
import java.util.Calendar

class SpamScorer(private val dao: CallRecordDao) {

    companion object {
        const val THRESHOLD_AUTO_BLOCK = 25

        val TELEMARKETING_PREFIXES = listOf("0800", "0300", "4001", "4003", "4004")

        val HIGH_SPAM_DDDS = listOf("61", "71", "81")
    }

    suspend fun calculateScore(phoneNumber: String): Int {
        var score = 0
        val normalizedNumber = phoneNumber.filter { it.isDigit() }

        if (TELEMARKETING_PREFIXES.any { normalizedNumber.startsWith(it) }) {
            score += 30
        }

        val ddd = when {
            normalizedNumber.startsWith("55") -> normalizedNumber.substring(2, 4)
            normalizedNumber.length >= 2 -> normalizedNumber.substring(0, 2)
            else -> ""
        }
        if (ddd in HIGH_SPAM_DDDS) {
            score += 15
        }

        val sevenDaysAgo = System.currentTimeMillis() - (7 * 24 * 60 * 60 * 1000L)
        val callCount = dao.countCallsSince(normalizedNumber, sevenDaysAgo)
        score += when {
            callCount >= 10 -> 40
            callCount >= 5  -> 25
            callCount >= 3  -> 15
            callCount >= 1  -> 10
            else            -> 0
        }

        val timestamps = dao.getCallTimestamps(normalizedNumber)
        val afterHoursCalls = timestamps.count {timestamp ->
            val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            hour < 8 || hour >= 20
        }
        if (afterHoursCalls >= 3) {
            score += 20
        }

        val callsPerDay = timestamps
            .groupBy { timestamp ->
                Calendar.getInstance().apply { timeInMillis = timestamp }
                    .get(Calendar.DAY_OF_YEAR)
            }
            .values
            .count { it.size >= 3 }
        score += callsPerDay * 10

        return score
    }
}