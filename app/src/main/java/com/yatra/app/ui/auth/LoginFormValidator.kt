package com.yatra.app.ui.auth

data class LoginValidation(
    val phoneError: String? = null,
    val passwordError: String? = null,
) {
    val isValid: Boolean
        get() = phoneError == null && passwordError == null
}

object LoginFormValidator {
    fun validate(phoneNumber: String, password: String): LoginValidation {
        val digits = phoneNumber.filter(Char::isDigit)
        val normalizedPhone = if (digits.length == 12 && digits.startsWith("91")) {
            digits.drop(2)
        } else {
            digits
        }
        return LoginValidation(
            phoneError = if (normalizedPhone.matches(Regex("[6-9][0-9]{9}"))) {
                null
            } else {
                "Enter a valid 10-digit Indian mobile number."
            },
            passwordError = if (password.isNotBlank()) {
                null
            } else {
                "Enter your password."
            },
        )
    }
}
