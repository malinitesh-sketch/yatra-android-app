package com.yatra.app.auth.domain.validation

import com.yatra.app.ui.auth.LoginFormValidator

data class RegisterValidation(
    val fullNameError: String? = null,
    val phoneError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val termsError: String? = null,
) {
    val isValid: Boolean
        get() = fullNameError == null &&
            phoneError == null &&
            passwordError == null &&
            confirmPasswordError == null &&
            termsError == null
}

data class PasswordResetValidation(
    val phoneError: String? = null,
    val otpError: String? = null,
    val newPasswordError: String? = null,
    val confirmPasswordError: String? = null,
) {
    val isValid: Boolean
        get() = phoneError == null &&
            otpError == null &&
            newPasswordError == null &&
            confirmPasswordError == null
}

object AuthValidators {
    private val indianMobileRegex = Regex("[6-9][0-9]{9}")
    private val otpRegex = Regex("[0-9]{6}")
    private val inviteCodeRegex = Regex("[A-Z0-9-]{4,16}")
    private val aliasEmailRegex = Regex("u([0-9]{10,15})@yatra\\.app")

    fun normalizeIndianDigits(phoneNumber: String): String {
        val digits = phoneNumber.filter(Char::isDigit)
        return if (digits.length == 12 && digits.startsWith("91")) {
            digits.drop(2)
        } else {
            digits
        }
    }

    fun toE164IndianPhone(phoneNumber: String): String? {
        val normalized = normalizeIndianDigits(phoneNumber)
        return if (normalized.matches(indianMobileRegex)) "+91$normalized" else null
    }

    fun toCanonicalPhoneDigits(phoneNumber: String): String? {
        val e164 = toE164IndianPhone(phoneNumber)
        if (e164 != null) {
            return e164.filter(Char::isDigit)
        }
        val digits = phoneNumber.filter(Char::isDigit)
        return digits.takeIf { it.length in 10..15 }
    }

    fun toSupabaseAuthEmail(phoneNumber: String): String? {
        val digits = toCanonicalPhoneDigits(phoneNumber) ?: return null
        return "u$digits@yatra.app"
    }

    fun extractPhoneFromAliasEmail(email: String?): String? {
        if (email.isNullOrBlank()) return null
        val match = aliasEmailRegex.matchEntire(email.trim().lowercase()) ?: return null
        val digits = match.groupValues[1]
        return toE164IndianPhone(digits) ?: "+$digits"
    }

    fun validatePhone(phoneNumber: String): String? {
        val normalized = normalizeIndianDigits(phoneNumber)
        return if (normalized.matches(indianMobileRegex)) {
            null
        } else {
            "Enter a valid 10-digit Indian mobile number."
        }
    }

    fun validateLogin(phoneNumber: String, password: String) =
        LoginFormValidator.validate(phoneNumber, password)

    fun validateNewPassword(password: String): String? {
        if (password.length < 8) {
            return "Password must be at least 8 characters."
        }
        val hasLetter = password.any(Char::isLetter)
        val hasDigit = password.any(Char::isDigit)
        if (!hasLetter || !hasDigit) {
            return "Include at least one letter and one number."
        }
        return null
    }

    fun validateRegistration(
        fullName: String,
        phoneNumber: String,
        password: String,
        confirmPassword: String,
        acceptedTerms: Boolean,
    ): RegisterValidation {
        val trimmedName = fullName.trim()
        val nameError = when {
            trimmedName.isEmpty() -> "Enter your full name."
            trimmedName.length < 2 -> "Name must be at least 2 characters."
            else -> null
        }
        val phoneError = validatePhone(phoneNumber)
        val passwordError = validateNewPassword(password)
        val confirmError = when {
            confirmPassword.isBlank() -> "Confirm your password."
            confirmPassword != password -> "Passwords do not match."
            else -> null
        }
        val termsError = if (acceptedTerms) {
            null
        } else {
            "Please acknowledge the YATRA terms and privacy notice."
        }
        return RegisterValidation(
            fullNameError = nameError,
            phoneError = phoneError,
            passwordError = passwordError,
            confirmPasswordError = confirmError,
            termsError = termsError,
        )
    }

    fun validateOtp(otp: String): String? {
        val digits = otp.filter(Char::isDigit)
        return if (digits.matches(otpRegex)) {
            null
        } else {
            "Enter the 6-digit OTP code."
        }
    }

    fun validatePasswordResetCompletion(
        phoneNumber: String,
        otp: String,
        newPassword: String,
        confirmPassword: String,
    ): PasswordResetValidation {
        val phoneError = validatePhone(phoneNumber)
        val otpError = validateOtp(otp)
        val passwordError = validateNewPassword(newPassword)
        val confirmError = when {
            confirmPassword.isBlank() -> "Confirm your new password."
            confirmPassword != newPassword -> "Passwords do not match."
            else -> null
        }
        return PasswordResetValidation(
            phoneError = phoneError,
            otpError = otpError,
            newPasswordError = passwordError,
            confirmPasswordError = confirmError,
        )
    }

    fun validateInviteCode(code: String): String? {
        val normalized = code.trim().uppercase()
        return if (normalized.matches(inviteCodeRegex)) {
            null
        } else {
            "Enter a valid tour invite code (4-16 letters or digits)."
        }
    }
}
