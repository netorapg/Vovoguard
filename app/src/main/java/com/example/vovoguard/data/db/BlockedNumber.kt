package com.example.vovoguard.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blocked_numbers")
data class BlockedNumber(
    @PrimaryKey
    val phoneNumber: String,
    val blockedAt: Long = System.currentTimeMillis(),
    val reason: String,
    val callCount: Int = 0
)
