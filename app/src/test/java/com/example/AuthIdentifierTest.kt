package com.example

import com.example.auth.isValidSixDigitPin
import com.example.auth.normalizeAsciiDigits
import com.example.auth.resolveAuthIdentifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthIdentifierTest {

    @Test
    fun resolveAuthIdentifier_acceptsValidEmail() {
        val res = resolveAuthIdentifier("  User.Name@Gmail.com ")
        assertNotNull(res)
        assertEquals("user.name@gmail.com", res!!.normalizedKey)
        assertFalse(res.isPhone)
        assertEquals("user.name", res.defaultDisplayName)
    }

    @Test
    fun resolveAuthIdentifier_acceptsIndianMobileAndDevanagariDigits() {
        val tenDigit = resolveAuthIdentifier("9876543210")
        assertNotNull(tenDigit)
        assertEquals("phone:919876543210", tenDigit!!.normalizedKey)
        assertTrue(tenDigit.isPhone)
        assertEquals("9876543210", tenDigit.normalizedPhone)

        val prefixed = resolveAuthIdentifier("+91 98765-43210")
        assertNotNull(prefixed)
        assertEquals("phone:919876543210", prefixed!!.normalizedKey)

        val devanagari = resolveAuthIdentifier("९८७६५४३२१०")
        assertNotNull(devanagari)
        assertEquals("phone:919876543210", devanagari!!.normalizedKey)
    }

    @Test
    fun resolveAuthIdentifier_acceptsPlainUsername() {
        val res = resolveAuthIdentifier("  sharmasrk599  ")
        assertNotNull(res)
        assertEquals("user:sharmasrk599", res!!.normalizedKey)
        assertFalse(res.isPhone)
        assertEquals("sharmasrk599", res.defaultDisplayName)
    }

    @Test
    fun resolveAuthIdentifier_rejectsInvalidPartialInputs() {
        assertNull(resolveAuthIdentifier(""))
        assertNull(resolveAuthIdentifier("ab"))
        assertNull(resolveAuthIdentifier("12345"))
        assertNull(resolveAuthIdentifier("bad@"))
        assertNull(resolveAuthIdentifier("bad@domain"))
    }

    @Test
    fun sixDigitPinValidationAndDevanagariNormalization() {
        assertEquals("123456", normalizeAsciiDigits("१२३४५६"))
        assertTrue(isValidSixDigitPin("123456"))
        assertTrue(isValidSixDigitPin("१२३४५६"))
        assertFalse(isValidSixDigitPin("12345"))
        assertFalse(isValidSixDigitPin("12345a"))
    }
}
