package com.yatra.app.profile.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.yatra.app.auth.domain.model.AccountStatus
import com.yatra.app.auth.domain.model.UserProfile
import com.yatra.app.tourselection.domain.model.MembershipStatus
import com.yatra.app.tourselection.domain.model.TourMembership
import com.yatra.app.ui.components.YatraConfirmationDialog
import com.yatra.app.ui.components.YatraEmptyState
import com.yatra.app.ui.components.YatraInfoCard
import com.yatra.app.ui.components.YatraOutlinedButton
import com.yatra.app.ui.components.YatraPrimaryButton
import com.yatra.app.ui.components.YatraProfileAvatar
import com.yatra.app.ui.components.YatraStatusBadge
import com.yatra.app.ui.components.YatraTopBar
import com.yatra.app.ui.theme.Blocked
import com.yatra.app.ui.theme.BlockedContainer
import com.yatra.app.ui.theme.Error
import com.yatra.app.ui.theme.ErrorContainer
import com.yatra.app.ui.theme.Navy
import com.yatra.app.ui.theme.SkyBlue
import com.yatra.app.ui.theme.Success
import com.yatra.app.ui.theme.SuccessContainer
import com.yatra.app.ui.theme.Warning
import com.yatra.app.ui.theme.WarningContainer
import com.yatra.app.ui.theme.YatraSpacing

@Composable
fun UserProfileScreen(
    profile: UserProfile,
    memberships: List<TourMembership>,
    activeTourId: String?,
    onBack: () -> Unit,
    onSwitchTour: () -> Unit,
    onJoinTour: () -> Unit,
    onLogout: () -> Unit,
) {
    var showLogoutDialog by remember { mutableStateOf(false) }

    if (showLogoutDialog) {
        YatraConfirmationDialog(
            title = "Log out of YATRA?",
            message = "Your active session will be cleared from this device.",
            confirmLabel = "Log out",
            onConfirm = {
                showLogoutDialog = false
                onLogout()
            },
            onDismiss = { showLogoutDialog = false },
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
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
                YatraTopBar(title = "My Profile", onBack = onBack)

                YatraInfoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        YatraProfileAvatar(
                            initials = profile.initials,
                            contentDescription = "Profile photo for ${profile.fullName}",
                        )
                        Spacer(modifier = Modifier.width(YatraSpacing.medium))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.fullName,
                                style = MaterialTheme.typography.titleLarge,
                                color = Navy,
                            )
                            Text(
                                text = profile.phoneNumber.ifBlank { "No mobile number" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(YatraSpacing.small))
                            val (bg, fg) = accountStatusColors(profile.accountStatus)
                            YatraStatusBadge(
                                label = profile.accountStatus.displayLabel,
                                containerColor = bg,
                                contentColor = fg,
                            )
                        }
                    }
                }

                Text(
                    text = "Joined Tours & Roles",
                    style = MaterialTheme.typography.titleMedium,
                    color = Navy,
                )

                if (memberships.isEmpty()) {
                    YatraInfoCard {
                        YatraEmptyState(
                            title = "No tour memberships",
                            description = "Join a tour with an invite code or wait for an organizer invitation.",
                        )
                    }
                } else {
                    memberships.forEach { membership ->
                        YatraInfoCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = membership.tourName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Navy,
                                    )
                                    Text(
                                        text = "Role: ${membership.role.displayName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SkyBlue,
                                    )
                                    if (membership.tourId == activeTourId) {
                                        Text(
                                            text = "Active tour",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Success,
                                        )
                                    }
                                }
                                val (bg, fg) = membershipStatusColors(membership.status)
                                YatraStatusBadge(
                                    label = membership.status.displayLabel,
                                    containerColor = bg,
                                    contentColor = fg,
                                )
                            }
                        }
                    }
                }

                if (memberships.any { it.status == MembershipStatus.APPROVED }) {
                    YatraPrimaryButton(
                        text = "Switch Active Tour",
                        onClick = onSwitchTour,
                    )
                }

                YatraOutlinedButton(
                    text = "Join Another Tour",
                    onClick = onJoinTour,
                )

                YatraOutlinedButton(
                    text = "Log out",
                    onClick = { showLogoutDialog = true },
                )

                Spacer(modifier = Modifier.height(YatraSpacing.large))
            }
        }
    }
}

private fun accountStatusColors(status: AccountStatus): Pair<Color, Color> = when (status) {
    AccountStatus.ACTIVE -> SuccessContainer to Success
    AccountStatus.UNVERIFIED -> WarningContainer to Warning
    AccountStatus.SUSPENDED -> ErrorContainer to Error
    AccountStatus.DEACTIVATED -> BlockedContainer to Blocked
}

internal fun membershipStatusColors(status: MembershipStatus): Pair<Color, Color> = when (status) {
    MembershipStatus.APPROVED -> SuccessContainer to Success
    MembershipStatus.PENDING -> WarningContainer to Warning
    MembershipStatus.SUSPENDED -> ErrorContainer to Error
    MembershipStatus.REVOKED -> BlockedContainer to Blocked
}
