package com.example.vovoguard.service

import android.telecom.Call
import android.telecom.CallScreeningService
import com.example.vovoguard.data.repository.CallRepository
import com.example.vovoguard.domain.CallDecision
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class VovoCallScreeningService : CallScreeningService() {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)

    private lateinit var repository: CallRepository

    override fun onCreate() {
        super.onCreate()
        repository = CallRepository(applicationContext)
    }

    override fun onScreenCall(callDetails: Call.Details) {
        // Hidden/private numbers (hospitals, clinics, public services often call this way)
        // are let through: blocking them risks missing an important call.
        val phoneNumber = callDetails.handle?.schemeSpecificPart
        if (phoneNumber.isNullOrBlank()) {
            respondToCall(callDetails, buildResponse(CallDecision.ALLOW))
            return
        }

        serviceScope.launch {
            val (decision, score) = repository.evaluateCall(phoneNumber)
            respondToCall(callDetails, buildResponse(decision))
            repository.recordCall(phoneNumber, decision, score)
        }
    }

    private fun buildResponse(decision: CallDecision): CallResponse {
        return when (decision) {
            CallDecision.ALLOW -> CallResponse.Builder()
                .setDisallowCall(false)
                .build()

            CallDecision.SILENCE -> CallResponse.Builder()
                .setDisallowCall(false)
                .setSilenceCall(true)
                .build()

            CallDecision.REJECT -> buildRejectResponse()
        }
    }

    private fun buildRejectResponse(): CallResponse {
        return CallResponse.Builder()
            .setDisallowCall(true)
            .setRejectCall(true)
            .setSkipCallLog(false)
            .setSkipNotification(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
    }
}
