package com.yatra.app.auth.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yatra.app.auth.domain.model.VerificationFlow
import com.yatra.app.ui.components.YatraInfoCard
import com.yatra.app.ui.components.YatraPrimaryButton
import com.yatra.app.ui.components.YatraStatusBadge
import com.yatra.app.ui.components.YatraTextField
import com.yatra.app.ui.theme.Navy
import com.yatra.app.ui.theme.Warning
import com.yatra.app.ui.theme.WarningContainer
import com.yatra.app.ui.theme.YatraSpacing

@Composable
fun OtpVerificationScreen(
    viewModel: OtpVerificationViewModel,
    onBack: () -> Unit,
    onVerified: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current

    val flowTitle = when (state.flow) {
        VerificationFlow.SIGN_UP_OTP -> "Verify your account"
        VerificationFlow.LOGIN_OTP -> "Verify login OTP"
        VerificationFlow.PASSWORD_RECOVERY_OTP -> "Verify recovery OTP"
    }

    AuthScreenContainer(
        title = flowTitle,
        subtitle = "Enter the 6-digit verification code sent via SMS.",
        onBack = onBack,
    ) {
        if (!state.isBackendConfigured) {
            Row(modifier = Modifier.fillMaxWidth()) {
                YatraStatusBadge(
                    label = "OTP Provider: Not Configured",
                    containerColor = WarningContainer,
                    contentColor = Warning,
                )
            }
            Spacer(modifier = Modifier.height(YatraSpacing.medium))
        }

        YatraInfoCard {
            Text(
                text = "Mobile number",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(YatraSpacing.xSmall))
            Text(
                text = state.phoneNumber.ifBlank { "No mobile number selected" },
                style = MaterialTheme.typography.titleLarge,
                color = Navy,
            )
        }

        Spacer(modifier = Modifier.height(YatraSpacing.large))

        YatraTextField(
            value = state.otpCode,
            onValueChange = viewModel::updateOtpCode,
            label = "6-digit OTP",
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword,
                imeAction = ImeAction.Done,
            ),
            isError = state.otpError != null,
            supportingText = state.otpError,
        )

        Spacer(modifier = Modifier.height(YatraSpacing.medium))
        AuthFeedbackBanner(
            errorMessage = state.errorMessage,
            infoMessage = state.infoMessage,
        )

        YatraPrimaryButton(
            text = "Verify OTP",
            onClick = {
                focusManager.clearFocus()
                viewModel.verifyOtp(onVerified)
            },
            loading = state.isLoading,
        )

        Spacer(modifier = Modifier.height(YatraSpacing.medium))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (state.resendSecondsRemaining > 0) {
                Text(
                    text = "Resend OTP in ${state.resendSecondsRemaining}s",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                TextButton(
                    onClick = viewModel::resendOtp,
                    enabled = state.canResend,
                ) {
                    Text(if (state.isResending) "Sending..." else "Resend OTP")
                }
            }
        }
    }
}
