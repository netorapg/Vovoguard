package com.example.vovoguard.domain.scoring

import com.example.vovoguard.data.db.CallRecord
import com.example.vovoguard.data.db.CallRecordDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class SpamScorerTest {

    private val zone: ZoneId = ZoneOffset.UTC
    private val now = LocalDateTime.of(2026, 11, 26, 12, 0)

    private fun at(dateTime: LocalDateTime) = dateTime.atZone(zone).toInstant().toEpochMilli()

    private class FakeDao(private val records: List<CallRecord>) : CallRecordDao {
        override fun observeRecentCalls(): Flow<List<CallRecord>> = emptyFlow()
        override suspend fun insertCall(record: CallRecord) = Unit
        override suspend fun countCallsSince(number: String, since: Long) =
            records.count { it.phoneNumber == number && it.timestamp > since }
        override suspend fun getCallTimestamps(number: String) =
            records.filter { it.phoneNumber == number }.map { it.timestamp }
                .sortedDescending().take(50)
        override suspend fun getCallTimestampsSince(number: String, since: Long) =
            records.filter { it.phoneNumber == number && it.timestamp > since }.map { it.timestamp }
        override fun observeBlockedThisMonth(startOfMonth: Long): Flow<Int> = emptyFlow()
        override suspend fun getDistinctUnblockedNumbers(since: Long) = emptyList<String>()
    }

    private fun scorer(vararg calls: Pair<String, LocalDateTime>): SpamScorer {
        val records = calls.map { (number, time) ->
            CallRecord(phoneNumber = number, timestamp = at(time), decision = "ALLOW", suspicionScore = 0)
        }
        return SpamScorer(FakeDao(records), clock = { at(now) }, zone = zone)
    }

    private fun score(scorer: SpamScorer, number: String) = runBlocking { scorer.calculateScore(number) }

    @Test
    fun `unknown first-time caller from normal ddd scores zero`() {
        assertEquals(0, score(scorer(), "11912345678"))
    }

    @Test
    fun `telemarketing prefix adds 30`() {
        assertEquals(30, score(scorer(), "08001234567"))
    }

    @Test
    fun `high spam ddd adds 15 including trunk-prefixed format`() {
        assertEquals(15, score(scorer(), "61912345678"))
        assertEquals(15, score(scorer(), "061912345678"))
    }

    @Test
    fun `three calls on the same recent day add frequency and busy-day points`() {
        val n = "11912345678"
        val day = now.minusDays(1)
        val s = scorer(n to day.withHour(10), n to day.withHour(11), n to day.withHour(12))
        // 3 calls in 7 days -> 15, one busy day -> 10
        assertEquals(25, score(s, n))
    }

    @Test
    fun `same day-of-year in a previous year is not merged with this year`() {
        val n = "11912345678"
        val lastYear = now.minusYears(1)
        val s = scorer(
            n to lastYear.withHour(10),
            n to lastYear.withHour(11),
            n to now.withHour(9)
        )
        // Only 1 call in the last 7 days -> 10; no busy day.
        assertEquals(10, score(s, n))
    }

    @Test
    fun `busy days older than a week are ignored`() {
        val n = "11912345678"
        val old = now.minusDays(20)
        val s = scorer(n to old.withHour(10), n to old.withHour(11), n to old.withHour(12))
        assertEquals(0, score(s, n))
    }

    @Test
    fun `three after-hours calls add 20`() {
        val n = "11912345678"
        val s = scorer(
            n to now.minusDays(30).withHour(22),
            n to now.minusDays(31).withHour(6),
            n to now.minusDays(32).withHour(21)
        )
        assertEquals(20, score(s, n))
    }
}
