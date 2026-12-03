package com.yatra.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yatra.app.auth.domain.model.AuthMethod
import com.yatra.app.auth.domain.model.VerificationFlow
import com.yatra.app.ui.auth.LoginViewModel
import com.yatra.app.ui.components.YatraInfoCard
import com.yatra.app.ui.components.YatraPasswordField
import com.yatra.app.ui.components.YatraPrimaryButton
import com.yatra.app.ui.components.YatraStatusBadge
import com.yatra.app.ui.components.YatraTextField
import com.yatra.app.ui.components.YatraTopBar
import com.yatra.app.ui.theme.ErrorContainer
import com.yatra.app.ui.theme.Navy
import com.yatra.app.ui.theme.Surface as YatraSurface
import com.yatra.app.ui.theme.Warning
import com.yatra.app.ui.theme.WarningContainer
import com.yatra.app.ui.theme.YatraSpacing

@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onCreateAccount: () -> Unit,
    onForgotPassword: () -> Unit,
    onNavigateToOtp: (phoneNumber: String, flow: VerificationFlow) -> Unit = { _, _ -> },
    sessionErrorMessage: String? = null,
    loginViewModel: LoginViewModel = viewModel(),
) {
    val state by loginViewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = YatraSpacing.page, vertical = YatraSpacing.small),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                YatraTopBar(title = "YATRA", onBack = onBack)
                Spacer(modifier = Modifier.height(YatraSpacing.medium))
                Text(
                    text = "Welcome back",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.headlineLarge,
                    color = Navy,
                    textAlign = TextAlign.Start,
                )
                Text(
                    text = "Sign in to continue managing your bus tour.",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (!state.isBackendConfigured) {
                    Spacer(modifier = Modifier.height(YatraSpacing.medium))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        YatraStatusBadge(
                            label = "Supabase Auth: Not Configured",
                            containerColor = WarningContainer,
                            contentColor = Warning,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(YatraSpacing.large))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(YatraSpacing.small),
                ) {
                    AuthMethodChip(
                        label = "Password",
                        selected = state.authMethod == AuthMethod.PASSWORD,
                        onClick = { loginViewModel.selectAuthMethod(AuthMethod.PASSWORD) },
                        modifier = Modifier.weight(1f),
                    )
                    AuthMethodChip(
                        label = "Mobile OTP",
                        selected = state.authMethod == AuthMethod.OTP,
                        onClick = { loginViewModel.selectAuthMethod(AuthMethod.OTP) },
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(YatraSpacing.large))

                YatraTextField(
                    value = state.phoneNumber,
                    onValueChange = loginViewModel::updatePhoneNumber,
                    label = "Mobile number",
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = if (state.authMethod == AuthMethod.PASSWORD) ImeAction.Next else ImeAction.Done,
                    ),
                    isError = state.phoneError != null,
                    supportingText = state.phoneError,
                    leadingContent = { Text("+91") },
                )

                if (state.authMethod == AuthMethod.PASSWORD) {
                    Spacer(modifier = Modifier.height(YatraSpacing.small))
                    YatraPasswordField(
                        value = state.password,
                        onValueChange = loginViewModel::updatePassword,
                        visible = state.passwordVisible,
                        onVisibilityChange = loginViewModel::togglePasswordVisibility,
                        isError = state.passwordError != null,
                        supportingText = state.passwordError,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                loginViewModel.submitLogin(onNavigateToOtp)
                            },
                        ),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onForgotPassword) {
                            Text("Forgot password?")
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(YatraSpacing.medium))
                }

                val errorMessage = state.errorMessage ?: sessionErrorMessage
                if (errorMessage != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(YatraSpacing.cornerMedium),
                        color = ErrorContainer,
                    ) {
                        Text(
                            text = errorMessage,
                            modifier = Modifier.padding(YatraSpacing.medium),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                    Spacer(modifier = Modifier.height(YatraSpacing.medium))
                } else if (state.infoMessage != null) {
                    YatraInfoCard {
                        Text(
                            text = state.infoMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(YatraSpacing.medium))
                }

                YatraPrimaryButton(
                    text = if (state.authMethod == AuthMethod.PASSWORD) "Log in" else "Send OTP",
                    onClick = {
                        focusManager.clearFocus()
                        loginViewModel.submitLogin(onNavigateToOtp)
                    },
                    loading = state.isLoading,
                )

                Spacer(modifier = Modifier.height(YatraSpacing.large))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "New to YATRA?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = onCreateAccount) {
                        Text("Create account")
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthMethodChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(YatraSpacing.cornerMedium),
        colors = if (selected) {
            ButtonDefaults.outlinedButtonColors(
                containerColor = Navy,
                contentColor = YatraSurface,
            )
        } else {
            ButtonDefaults.outlinedButtonColors(
                containerColor = YatraSurface,
                contentColor = Navy,
            )
        },
    ) {
        Text(
            text = label,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
