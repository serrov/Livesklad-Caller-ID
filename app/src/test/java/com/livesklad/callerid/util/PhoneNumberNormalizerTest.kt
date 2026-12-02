package com.livesklad.callerid.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumberNormalizerTest {

    private val normalizer = PhoneNumberNormalizer()

    @Test
    fun formatsRussianNumberWithPlus() {
        val result = normalizer.normalize("+7 (999) 123-45-67")

        assertEquals("+79991234567", result.e164)
        assertTrue(result.isValid)
        assertFalse(result.isHidden)
    }

    @Test
    fun formatsRussianNumberWithTrunkEight() {
        val result = normalizer.normalize("8 999 123-45-67")

        assertEquals("+79991234567", result.e164)
        assertTrue(result.isValid)
    }

    @Test
    fun formatsRussianNumberWithoutCountryCode() {
        val result = normalizer.normalize("9991234567")

        assertEquals("+79991234567", result.e164)
        assertTrue(result.isValid)
    }

    @Test
    fun formatsInternationalNumber() {
        val result = normalizer.normalize("+44 20 7946 0958")

        assertEquals("+442079460958", result.e164)
        assertTrue(result.isValid)
    }

    @Test
    fun marksShortNumberAsInvalid() {
        val result = normalizer.normalize("123")

        assertNull(result.e164)
        assertFalse(result.isValid)
        assertFalse(result.isHidden)
    }

    @Test
    fun marksEmptyNumberAsHidden() {
        val result = normalizer.normalize("")

        assertTrue(result.isHidden)
        assertNull(result.e164)
    }

    @Test
    fun marksPrivateNumberAsHidden() {
        val result = normalizer.normalize("private")

        assertTrue(result.isHidden)
        assertNull(result.e164)
    }

    @Test
    fun comparesDifferentFormatsAsSameNumber() {
        assertTrue(
            normalizer.sameNumber(
                "8 (999) 123-45-67",
                "+7 999 123 45 67"
            )
        )
    }
}
