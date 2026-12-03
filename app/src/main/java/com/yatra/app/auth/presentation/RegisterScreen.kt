package com.yatra.app.auth.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yatra.app.auth.domain.model.VerificationFlow
import com.yatra.app.ui.components.YatraInfoCard
import com.yatra.app.ui.components.YatraPasswordField
import com.yatra.app.ui.components.YatraPrimaryButton
import com.yatra.app.ui.components.YatraProfileAvatar
import com.yatra.app.ui.components.YatraStatusBadge
import com.yatra.app.ui.components.YatraTextField
import com.yatra.app.ui.theme.Navy
import com.yatra.app.ui.theme.Warning
import com.yatra.app.ui.theme.WarningContainer
import com.yatra.app.ui.theme.YatraSpacing

@Composable
fun RegisterScreen(
    viewModel: RegisterViewModel,
    onBack: () -> Unit,
    onAlreadyHaveAccount: () -> Unit,
    onRequiresOtp: (phoneNumber: String, flow: VerificationFlow) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        viewModel.updateAvatarUri(uri?.toString())
    }

    val initials = state.fullName
        .trim()
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "YT" }

    AuthScreenContainer(
        title = "Create your account",
        subtitle = "Register with your mobile number to join or manage YATRA tours.",
        onBack = onBack,
    ) {
        if (!state.isBackendConfigured) {
            Row(modifier = Modifier.fillMaxWidth()) {
                YatraStatusBadge(
                    label = "Supabase Auth: Not Configured",
                    containerColor = WarningContainer,
                    contentColor = Warning,
                )
            }
            Spacer(modifier = Modifier.height(YatraSpacing.medium))
        }

        YatraInfoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    YatraProfileAvatar(
                        initials = initials,
                        contentDescription = "Optional profile photo preview",
                    )
                    Spacer(modifier = Modifier.width(YatraSpacing.medium))
                    Column {
                        Text(
                            text = "Profile photo (optional)",
                            style = MaterialTheme.typography.titleMedium,
                            color = Navy,
                        )
                        Text(
                            text = if (state.avatarUri == null) {
                                "No photo selected"
                            } else {
                                "Selected on this device only; not uploaded"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextButton(
                    onClick = {
                        if (state.avatarUri == null) {
                            photoPicker.launch("image/*")
                        } else {
                            viewModel.updateAvatarUri(null)
                        }
                    },
                ) {
                    Text(if (state.avatarUri == null) "Choose" else "Remove")
                }
            }
        }

        Spacer(modifier = Modifier.height(YatraSpacing.large))

        YatraTextField(
            value = state.fullName,
            onValueChange = viewModel::updateFullName,
            label = "Full name",
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
            isError = state.fullNameError != null,
            supportingText = state.fullNameError,
        )
        Spacer(modifier = Modifier.height(YatraSpacing.small))

        YatraTextField(
            value = state.phoneNumber,
            onValueChange = viewModel::updatePhoneNumber,
            label = "Mobile number",
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next,
            ),
            isError = state.phoneError != null,
            supportingText = state.phoneError,
            leadingContent = { Text("+91") },
        )
        Spacer(modifier = Modifier.height(YatraSpacing.small))

        YatraPasswordField(
            value = state.password,
            onValueChange = viewModel::updatePassword,
            visible = state.passwordVisible,
            onVisibilityChange = viewModel::togglePasswordVisibility,
            label = "Password",
            isError = state.passwordError != null,
            supportingText = state.passwordError ?: "Minimum 8 characters with letters and numbers",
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
            label = "Confirm password",
            isError = state.confirmPasswordError != null,
            supportingText = state.confirmPasswordError,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    viewModel.submitRegistration(onRequiresOtp)
                },
            ),
        )

        Spacer(modifier = Modifier.height(YatraSpacing.small))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { viewModel.toggleAcceptedTerms(!state.acceptedTerms) }
                .padding(vertical = YatraSpacing.xSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = state.acceptedTerms,
                onCheckedChange = viewModel::toggleAcceptedTerms,
            )
            Text(
                text = "I acknowledge YATRA tour terms and consent-based privacy guidelines.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.termsError != null) {
            Text(
                text = state.termsError.orEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = YatraSpacing.small),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Spacer(modifier = Modifier.height(YatraSpacing.medium))
        AuthFeedbackBanner(errorMessage = state.errorMessage)

        YatraPrimaryButton(
            text = "Create account",
            onClick = {
                focusManager.clearFocus()
                viewModel.submitRegistration(onRequiresOtp)
            },
            loading = state.isLoading,
        )

        Spacer(modifier = Modifier.height(YatraSpacing.medium))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "Already registered?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onAlreadyHaveAccount) {
                Text("Log in")
            }
        }
    }
}
