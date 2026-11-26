package com.example.vovoguard.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface CallRecordDao {

    @Query("SELECT * FROM call_records ORDER BY timestamp DESC LIMIT 100")
    fun observeRecentCalls(): Flow<List<CallRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCall(record: CallRecord)

    @Query("""
        SELECT COUNT(*) FROM call_records
        WHERE phoneNumber = :number
        AND timestamp > :since
    """)
    suspend fun countCallsSince(number: String, since: Long): Int

    @Query("""
        SELECT timestamp FROM call_records
        WHERE phoneNumber = :number
        ORDER BY timestamp DESC
        LIMIT 50
    """)
    suspend fun getCallTimestamps(number: String): List<Long>

    @Query("""
        SELECT timestamp FROM call_records
        WHERE phoneNumber = :number
        AND timestamp > :since
    """)
    suspend fun getCallTimestampsSince(number: String, since: Long): List<Long>

    @Query("""
        SELECT COUNT(*) FROM call_records
        WHERE decision IN ('SILENCE', 'REJECT')
        AND timestamp > :startOfMonth
    """)
    fun observeBlockedThisMonth(startOfMonth: Long): Flow<Int>

    @Query("""
        SELECT DISTINCT phoneNumber FROM call_records
        WHERE timestamp > :since
        AND phoneNumber NOT IN (SELECT phoneNumber FROM blocked_numbers)
    """)
    suspend fun getDistinctUnblockedNumbers(since: Long): List<String>
}