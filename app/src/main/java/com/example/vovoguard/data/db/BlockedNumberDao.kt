package com.example.vovoguard.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockedNumberDao {

    @Query("SELECT * FROM blocked_numbers ORDER BY blockedAt DESC")
    fun observeAllBlocked(): Flow<List<BlockedNumber>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun blockNumber(blocked: BlockedNumber)

    @Delete
    suspend fun unblockNumber(blocked: BlockedNumber)

    @Query("SELECT EXISTS(SELECT 1 FROM blocked_numbers WHERE phoneNumber = :number)")
    suspend fun isBlocked(number: String): Boolean

    @Query("SELECT COUNT(*) FROM blocked_numbers")
    fun observeTotalBlocked(): Flow<Int>
}