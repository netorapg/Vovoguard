package com.example.vovoguard.domain.scoring

/**
 * Parses Brazilian phone numbers in the formats the telephony stack may deliver:
 * "+55 11 91234-5678", "011912345678" (trunk prefix), "0 21 11 91234-5678"
 * (trunk + carrier code), "11912345678", "0800 123 4567", "4004-1234".
 */
object BrazilianPhoneNumber {

    private val NON_GEOGRAPHIC_PREFIXES = listOf("0800", "0300", "0303", "0500", "0900")
    private val SHARED_COST_PREFIXES = listOf("4001", "4002", "4003", "4004")

    /** Number without country code, trunk prefix or carrier code. Non-geographic numbers keep their leading 0. */
    fun toNational(rawNumber: String): String {
        var digits = rawNumber.filter { it.isDigit() }

        // Country code: only strip when the remainder still looks like a full number,
        // so a national number with DDD 55 (RS) is not mangled.
        if (digits.startsWith("55") && digits.length in 12..13) {
            digits = digits.substring(2)
        }
        // +55 800 ... arrives without the trunk 0.
        if (NON_GEOGRAPHIC_PREFIXES.any { digits.length == 10 && digits.startsWith(it.substring(1)) }) {
            return "0$digits"
        }
        if (NON_GEOGRAPHIC_PREFIXES.any { digits.startsWith(it) }) {
            return digits
        }
        if (digits.startsWith("0")) {
            digits = when (digits.length) {
                11, 12 -> digits.substring(1)   // 0 + DDD + 8/9 digits
                13, 14 -> digits.substring(3)   // 0 + carrier + DDD + 8/9 digits
                else -> digits
            }
        }
        return digits
    }

    /** The two-digit area code, or null for numbers that don't carry one (0800, 4004, short codes). */
    fun ddd(rawNumber: String): String? {
        val national = toNational(rawNumber)
        if (national.length !in 10..11 || national.startsWith("0")) return null
        val ddd = national.substring(0, 2)
        return if (ddd[0] in '1'..'9' && ddd[1] in '1'..'9') ddd else null
    }

    fun isTelemarketing(rawNumber: String): Boolean {
        val national = toNational(rawNumber)
        return NON_GEOGRAPHIC_PREFIXES.any { national.startsWith(it) } ||
            (national.length == 8 && SHARED_COST_PREFIXES.any { national.startsWith(it) })
    }
}
