package com.example.vovoguard.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.vovoguard.data.db.BlockedNumber
import com.example.vovoguard.data.repository.CallRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CallRepository(application)

    val blockedNumbers: Flow<List<BlockedNumber>> = repository.observeBlockedNumbers()
    val blockedThisMonth: Flow<Int> = repository.observeBlockedThisMonth()

    fun unblock(blocked: BlockedNumber) {
        viewModelScope.launch { repository.unblockNumber(blocked) }
    }

    fun blockNumber(number: String) {
        viewModelScope.launch { repository.blockNumber(number) }
    }
}
