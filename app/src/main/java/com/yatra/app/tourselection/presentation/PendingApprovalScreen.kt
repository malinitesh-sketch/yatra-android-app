package com.yatra.app.tourselection.presentation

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yatra.app.profile.presentation.membershipStatusColors
import com.yatra.app.tourselection.domain.model.TourMembership
import com.yatra.app.ui.components.YatraInfoCard
import com.yatra.app.ui.components.YatraOutlinedButton
import com.yatra.app.ui.components.YatraPrimaryButton
import com.yatra.app.ui.components.YatraStatusBadge
import com.yatra.app.ui.components.YatraTopBar
import com.yatra.app.ui.theme.Navy
import com.yatra.app.ui.theme.Warning
import com.yatra.app.ui.theme.WarningContainer
import com.yatra.app.ui.theme.YatraSpacing

@Composable
fun PendingApprovalScreen(
    userName: String,
    pendingMemberships: List<TourMembership>,
    onRefreshStatus: () -> Unit,
    onJoinAnotherTour: () -> Unit,
    onOpenProfile: () -> Unit,
    onLogout: () -> Unit,
) {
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        YatraTopBar(title = "Approval Pending")
                    }
                    TextButton(onClick = onOpenProfile) {
                        Text("Profile")
                    }
                }

                YatraStatusBadge(
                    label = "Pending Organizer Approval",
                    containerColor = WarningContainer,
                    contentColor = Warning,
                )

                Text(
                    text = "Hi $userName, your request is under review",
                    style = MaterialTheme.typography.headlineLarge,
                    color = Navy,
                )
                Text(
                    text = "Tour dashboards, passenger records, and live tracking remain locked until an authorized tour organizer approves your membership.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                pendingMemberships.forEach { membership ->
                    val (bg, fg) = membershipStatusColors(membership.status)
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
                                    text = "Requested role: ${membership.role.displayName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            YatraStatusBadge(
                                label = membership.status.displayLabel,
                                containerColor = bg,
                                contentColor = fg,
                            )
                        }
                    }
                }

                YatraPrimaryButton(
                    text = "Refresh Approval Status",
                    onClick = onRefreshStatus,
                )
                YatraOutlinedButton(
                    text = "Join Another Tour",
                    onClick = onJoinAnotherTour,
                )
                YatraOutlinedButton(
                    text = "Log out",
                    onClick = onLogout,
                )

                Spacer(modifier = Modifier.height(YatraSpacing.large))
            }
        }
    }
}
