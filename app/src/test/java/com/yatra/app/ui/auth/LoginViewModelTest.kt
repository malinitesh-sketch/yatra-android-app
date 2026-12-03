package com.yatra.app.ui.auth

import com.yatra.app.auth.domain.model.AuthMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginViewModelTest {
    @Test
    fun invalidLoginInputsPopulateFieldErrors() {
        val vm = LoginViewModel()
        vm.updatePhoneNumber("12345")
        vm.updatePassword("")
        vm.submitLogin()

        val state = vm.uiState.value
        assertNotNull(state.phoneError)
        assertNotNull(state.passwordError)
        assertFalse(state.isLoading)
    }

    @Test
    fun otpMethodValidationRequiresValidMobileNumberOnly() {
        val vm = LoginViewModel()
        vm.selectAuthMethod(AuthMethod.OTP)
        vm.updatePhoneNumber("9825041230")
        vm.submitLogin()

        val state = vm.uiState.value
        assertNull(state.phoneError)
        assertNull(state.passwordError)
        assertNotNull(state.infoMessage)
    }

    @Test
    fun togglePasswordVisibilityFlipsState() {
        val vm = LoginViewModel()
        assertFalse(vm.uiState.value.passwordVisible)
        vm.togglePasswordVisibility()
        assertTrue(vm.uiState.value.passwordVisible)
    }

    @Test
    fun phoneInputFiltersNonDigitsAndCapsAtTen() {
        val vm = LoginViewModel()
        vm.updatePhoneNumber("98250-41230-99")
        assertEquals("9825041230", vm.uiState.value.phoneNumber)
    }
}
