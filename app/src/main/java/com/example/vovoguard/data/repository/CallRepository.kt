package com.example.vovoguard.data.repository

import android.content.Context
import com.example.vovoguard.data.db.*
import com.example.vovoguard.domain.CallDecision
import com.example.vovoguard.domain.scoring.SpamScorer
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class CallRepository(private val context: Context) {

    private val db = AppDatabase.getInstance(context)
    private val callDao = db.callRecordDao()
    private val blockedDao = db.blockedNumberDao()
    private val scorer = SpamScorer(callDao)

    // Returns (decision, score) so the caller records without recalculating.
    suspend fun evaluateCall(rawNumber: String): Pair<CallDecision, Int> {
        val number = ContactsHelper.normalizeNumber(rawNumber)

        if (ContactsHelper.isInContacts(context, number)) {
            return Pair(CallDecision.ALLOW, 0)
        }

        if (blockedDao.isBlocked(number)) {
            return Pair(CallDecision.REJECT, 100)
        }

        val score = scorer.calculateScore(number)

        if (score >= SpamScorer.THRESHOLD_AUTO_BLOCK) {
            blockedDao.blockNumber(
                BlockedNumber(
                    phoneNumber = number,
                    reason = "AUTO",
                    callCount = callDao.countCallsSince(
                        number,
                        System.currentTimeMillis() - (30 * 24 * 60 * 60 * 1000L)
                    )
                )
            )
            return Pair(CallDecision.REJECT, score)
        }

        if (score >= SpamScorer.THRESHOLD_SILENCE) {
            return Pair(CallDecision.SILENCE, score)
        }

        return Pair(CallDecision.ALLOW, score)
    }

    suspend fun recordCall(rawNumber: String, decision: CallDecision, score: Int) {
        val number = ContactsHelper.normalizeNumber(rawNumber)
        callDao.insertCall(
            CallRecord(
                phoneNumber = number,
                timestamp = System.currentTimeMillis(),
                decision = decision.name,
                suspicionScore = score
            )
        )
    }

    fun observeBlockedNumbers(): Flow<List<BlockedNumber>> =
        blockedDao.observeAllBlocked()

    fun observeBlockedThisMonth(): Flow<Int> {
        val startOfMonth = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return callDao.observeBlockedThisMonth(startOfMonth)
    }

    suspend fun unblockNumber(blocked: BlockedNumber) {
        blockedDao.unblockNumber(blocked)
    }

    suspend fun blockNumber(number: String) {
        blockedDao.blockNumber(
            BlockedNumber(
                phoneNumber = ContactsHelper.normalizeNumber(number),
                reason = "MANUAL"
            )
        )
    }

    suspend fun getDistinctUnblockedNumbers(since: Long): List<String> =
        callDao.getDistinctUnblockedNumbers(since)

    suspend fun autoBlockNumber(number: String, callCount: Int) {
        blockedDao.blockNumber(
            BlockedNumber(phoneNumber = number, reason = "AUTO", callCount = callCount)
        )
    }
}
