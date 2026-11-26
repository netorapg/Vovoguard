package com.example.vovoguard.data.repository

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ContactsHelper {

    fun normalizeNumber(number: String): String {
        return number.filter { it.isDigit() }
    }

    // Uses PhoneLookup — the system does the normalization and index lookup,
    // avoiding a full contacts table scan on every incoming call.
    suspend fun isInContacts(context: Context, phoneNumber: String): Boolean {
        return withContext(Dispatchers.IO) {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber)
            )
            val cursor = context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup._ID),
                null,
                null,
                null
            )
            cursor?.use { it.count > 0 } ?: false
        }
    }
}
