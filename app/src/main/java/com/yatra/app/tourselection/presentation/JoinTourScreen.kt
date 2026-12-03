package com.yatra.app.tourselection.presentation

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.yatra.app.auth.domain.validation.AuthValidators
import com.yatra.app.auth.presentation.AuthFeedbackBanner
import com.yatra.app.ui.components.YatraInfoCard
import com.yatra.app.ui.components.YatraOutlinedButton
import com.yatra.app.ui.components.YatraPrimaryButton
import com.yatra.app.ui.components.YatraTextField
import com.yatra.app.ui.components.YatraTopBar
import com.yatra.app.ui.theme.Navy
import com.yatra.app.ui.theme.YatraSpacing

@Composable
fun JoinTourScreen(
    userName: String,
    isLoading: Boolean,
    joinMessage: String?,
    joinError: String?,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onSubmitInviteCode: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onLogout: () -> Unit,
) {
    var inviteCode by rememberSaveable { mutableStateOf("") }
    var localCodeError by rememberSaveable { mutableStateOf<String?>(null) }
    var qrNotice by rememberSaveable { mutableStateOf(false) }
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
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = YatraSpacing.page, vertical = YatraSpacing.small),
                verticalArrangement = Arrangement.spacedBy(YatraSpacing.medium),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        YatraTopBar(
                            title = "Join a Tour",
                            onBack = if (canGoBack) onBack else null,
                        )
                    }
                    TextButton(onClick = onOpenProfile) {
                        Text("Profile")
                    }
                }

                Text(
                    text = "Welcome, $userName",
                    style = MaterialTheme.typography.headlineLarge,
                    color = Navy,
                )
                Text(
                    text = "You don't have an active tour membership yet. Enter your tour invite code or scan an organizer QR code.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                YatraInfoCard {
                    Text(
                        text = "Enter Invite Code",
                        style = MaterialTheme.typography.titleMedium,
                        color = Navy,
                    )
                    Spacer(modifier = Modifier.height(YatraSpacing.small))
                    YatraTextField(
                        value = inviteCode,
                        onValueChange = {
                            inviteCode = it.uppercase().take(16)
                            localCodeError = null
                        },
                        label = "Tour invite code",
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done,
                        ),
                        isError = localCodeError != null,
                        supportingText = localCodeError ?: "Requests require tour organizer approval before access is granted.",
                    )
                    Spacer(modifier = Modifier.height(YatraSpacing.medium))
                    AuthFeedbackBanner(
                        errorMessage = joinError,
                        successMessage = joinMessage,
                    )
                    YatraPrimaryButton(
                        text = "Request to Join Tour",
                        onClick = {
                            focusManager.clearFocus()
                            val validationError = AuthValidators.validateInviteCode(inviteCode)
                            if (validationError != null) {
                                localCodeError = validationError
                            } else {
                                onSubmitInviteCode(inviteCode)
                            }
                        },
                        loading = isLoading,
                    )
                }

                YatraInfoCard {
                    Text(
                        text = "Join via Tour QR Code",
                        style = MaterialTheme.typography.titleMedium,
                        color = Navy,
                    )
                    Spacer(modifier = Modifier.height(YatraSpacing.xSmall))
                    Text(
                        text = "QR invitations expire and require organizer approval. Camera QR scanning will be enabled alongside tour management in a later phase.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (qrNotice) {
                        Spacer(modifier = Modifier.height(YatraSpacing.small))
                        Text(
                            text = "Camera QR scanner is planned for a later phase. Enter the alphanumeric invite code above for now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Navy,
                        )
                    }
                    Spacer(modifier = Modifier.height(YatraSpacing.medium))
                    YatraOutlinedButton(
                        text = "Scan Tour QR Code",
                        onClick = { qrNotice = true },
                    )
                }

                YatraOutlinedButton(
                    text = "Log out",
                    onClick = onLogout,
                )

                Spacer(modifier = Modifier.height(YatraSpacing.large))
            }
        }
    }
}
