package com.yatra.app.ui.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginFormValidatorTest {
    @Test
    fun acceptsValidIndianMobileNumberAndNonBlankPassword() {
        val result = LoginFormValidator.validate("9825041230", "yatra-demo")

        assertTrue(result.isValid)
        assertNull(result.phoneError)
        assertNull(result.passwordError)
    }

    @Test
    fun rejectsInvalidMobileNumberAndBlankPassword() {
        val result = LoginFormValidator.validate("12345", "   ")

        assertFalse(result.isValid)
        assertNotNull(result.phoneError)
        assertNotNull(result.passwordError)
    }

    @Test
    fun acceptsFormattedMobileNumberByValidatingItsDigits() {
        val result = LoginFormValidator.validate("+91 98250 41230", "password")

        assertTrue(result.isValid)
    }
}
