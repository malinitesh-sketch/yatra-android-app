package com.yatra.app.auth.domain.validation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidatorsTest {
    @Test
    fun registrationValidationRejectsWeakOrMismatchedInputs() {
        val invalid = AuthValidators.validateRegistration(
            fullName = "A",
            phoneNumber = "12345",
            password = "abc",
            confirmPassword = "xyz",
            acceptedTerms = false,
        )
        assertFalse(invalid.isValid)
        assertNotNull(invalid.fullNameError)
        assertNotNull(invalid.phoneError)
        assertNotNull(invalid.passwordError)
        assertNotNull(invalid.confirmPasswordError)
        assertNotNull(invalid.termsError)
    }

    @Test
    fun registrationValidationAcceptsValidInputs() {
        val valid = AuthValidators.validateRegistration(
            fullName = "Rohan Mehta",
            phoneNumber = "9825041230",
            password = "Yatra2026",
            confirmPassword = "Yatra2026",
            acceptedTerms = true,
        )
        assertTrue(valid.isValid)
    }

    @Test
    fun otpAndInviteCodeValidation() {
        assertNull(AuthValidators.validateOtp("482910"))
        assertNotNull(AuthValidators.validateOtp("123"))
        assertNull(AuthValidators.validateInviteCode("YATRA-2026"))
        assertNotNull(AuthValidators.validateInviteCode("ab"))
    }
}
