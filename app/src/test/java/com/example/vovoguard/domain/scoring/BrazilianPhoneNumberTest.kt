package com.example.vovoguard.domain.scoring

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrazilianPhoneNumberTest {

    @Test
    fun `ddd from plain national mobile`() {
        assertEquals("11", BrazilianPhoneNumber.ddd("11912345678"))
    }

    @Test
    fun `ddd from international format`() {
        assertEquals("61", BrazilianPhoneNumber.ddd("+55 61 91234-5678"))
    }

    @Test
    fun `ddd with trunk prefix is not read as 01`() {
        assertEquals("11", BrazilianPhoneNumber.ddd("011912345678"))
        assertEquals("71", BrazilianPhoneNumber.ddd("07132345678"))
    }

    @Test
    fun `ddd with trunk and carrier code`() {
        assertEquals("81", BrazilianPhoneNumber.ddd("0 21 81 91234-5678"))
        assertEquals("81", BrazilianPhoneNumber.ddd("0218132345678"))
    }

    @Test
    fun `national number with DDD 55 is not stripped as country code`() {
        assertEquals("55", BrazilianPhoneNumber.ddd("55991234567"))
    }

    @Test
    fun `non geographic numbers have no ddd`() {
        assertNull(BrazilianPhoneNumber.ddd("08001234567"))
        assertNull(BrazilianPhoneNumber.ddd("40041234"))
    }

    @Test
    fun `telemarketing prefixes`() {
        assertTrue(BrazilianPhoneNumber.isTelemarketing("0800 123 4567"))
        assertTrue(BrazilianPhoneNumber.isTelemarketing("+55 800 123 4567"))
        assertTrue(BrazilianPhoneNumber.isTelemarketing("03001234567"))
        assertTrue(BrazilianPhoneNumber.isTelemarketing("4004-1234"))
        assertFalse(BrazilianPhoneNumber.isTelemarketing("11912345678"))
        // A landline with DDD whose local part starts with 4003 is not shared-cost
        assertFalse(BrazilianPhoneNumber.isTelemarketing("1140031234"))
    }
}
