package com.yatra.app.auth.presentation

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yatra.app.ui.components.YatraPasswordField
import com.yatra.app.ui.components.YatraPrimaryButton
import com.yatra.app.ui.components.YatraStatusBadge
import com.yatra.app.ui.components.YatraTextField
import com.yatra.app.ui.theme.Warning
import com.yatra.app.ui.theme.WarningContainer
import com.yatra.app.ui.theme.YatraSpacing

@Composable
fun ForgotPasswordScreen(
    viewModel: ForgotPasswordViewModel,
    onBack: () -> Unit,
    onResetComplete: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current

    AuthScreenContainer(
        title = "Reset your password",
        subtitle = "Verify your registered mobile number with an SMS OTP to set a new password.",
        onBack = onBack,
    ) {
        if (!state.isBackendConfigured) {
            Row(modifier = Modifier.fillMaxWidth()) {
                YatraStatusBadge(
                    label = "Recovery SMS: Supabase Not Configured",
                    containerColor = WarningContainer,
                    contentColor = Warning,
                )
            }
            Spacer(modifier = Modifier.height(YatraSpacing.medium))
        }

        YatraTextField(
            value = state.phoneNumber,
            onValueChange = viewModel::updatePhoneNumber,
            label = "Registered mobile number",
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = if (state.otpRequested) ImeAction.Next else ImeAction.Done,
            ),
            isError = state.phoneError != null,
            supportingText = state.phoneError,
            leadingContent = { Text("+91") },
        )

        Spacer(modifier = Modifier.height(YatraSpacing.medium))

        if (!state.otpRequested) {
            AuthFeedbackBanner(
                errorMessage = state.errorMessage,
                successMessage = state.successMessage,
            )

            YatraPrimaryButton(
                text = "Send Recovery OTP",
                onClick = {
                    focusManager.clearFocus()
                    viewModel.requestRecoveryOtp()
                },
                loading = state.isLoading,
            )
        } else {
            YatraTextField(
                value = state.otpCode,
                onValueChange = viewModel::updateOtpCode,
                label = "6-digit recovery OTP",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Next,
                ),
                isError = state.otpError != null,
                supportingText = state.otpError,
            )
            Spacer(modifier = Modifier.height(YatraSpacing.small))

            YatraPasswordField(
                value = state.newPassword,
                onValueChange = viewModel::updateNewPassword,
                visible = state.newPasswordVisible,
                onVisibilityChange = viewModel::toggleNewPasswordVisibility,
                label = "New password",
                isError = state.newPasswordError != null,
                supportingText = state.newPasswordError ?: "Minimum 8 characters with letters and numbers",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next,
                ),
            )
            Spacer(modifier = Modifier.height(YatraSpacing.small))

            YatraPasswordField(
                value = state.confirmPassword,
                onValueChange = viewModel::updateConfirmPassword,
                visible = state.confirmPasswordVisible,
                onVisibilityChange = viewModel::toggleConfirmPasswordVisibility,
                label = "Confirm new password",
                isError = state.confirmPasswordError != null,
                supportingText = state.confirmPasswordError,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        viewModel.submitPasswordReset(onResetComplete)
                    },
                ),
            )

            Spacer(modifier = Modifier.height(YatraSpacing.medium))
            AuthFeedbackBanner(
                errorMessage = state.errorMessage,
                successMessage = state.successMessage,
            )

            YatraPrimaryButton(
                text = "Update password",
                onClick = {
                    focusManager.clearFocus()
                    viewModel.submitPasswordReset(onResetComplete)
                },
                loading = state.isLoading,
            )

            Spacer(modifier = Modifier.height(YatraSpacing.small))
            TextButton(onClick = viewModel::requestRecoveryOtp) {
                Text("Resend recovery OTP")
            }
        }
    }
}
