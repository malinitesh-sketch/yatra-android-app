package com.yatra.app.ui.screens.dashboards

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.yatra.app.R
import com.yatra.app.auth.domain.model.UserProfile
import com.yatra.app.tourselection.domain.model.Tour
import com.yatra.app.tourselection.domain.model.TourMembership
import com.yatra.app.ui.components.YatraConfirmationDialog
import com.yatra.app.ui.components.YatraInfoCard
import com.yatra.app.ui.components.YatraOutlinedButton
import com.yatra.app.ui.components.YatraProfileAvatar
import com.yatra.app.ui.components.YatraStatusBadge
import com.yatra.app.ui.theme.Navy
import com.yatra.app.ui.theme.Orange
import com.yatra.app.ui.theme.SkyBlue
import com.yatra.app.ui.theme.Surface as YatraSurface
import com.yatra.app.ui.theme.YatraSpacing

data class DashboardModuleItem(
    val title: String,
    val description: String,
    val phaseLabel: String = "Planned in later phase",
)

@Composable
fun RoleDashboardScaffold(
    roleTitle: String,
    profile: UserProfile,
    membership: TourMembership,
    activeTour: Tour?,
    hasMultipleTours: Boolean,
    onOpenProfile: () -> Unit,
    onSwitchTour: () -> Unit,
    onLogout: () -> Unit,
    roleContent: @Composable ColumnScope.() -> Unit,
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
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                // Navy branded header aligned with Stitch dashboard style
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Navy,
                    shape = RoundedCornerShape(
                        bottomStart = YatraSpacing.cornerExtraLarge,
                        bottomEnd = YatraSpacing.cornerExtraLarge,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(YatraSpacing.page),
                        verticalArrangement = Arrangement.spacedBy(YatraSpacing.medium),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Surface(
                                    modifier = Modifier.size(36.dp),
                                    shape = CircleShape,
                                    color = YatraSurface,
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.ic_launcher_foreground),
                                        contentDescription = "YATRA logo",
                                        modifier = Modifier.padding(4.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(YatraSpacing.small))
                                Column {
                                    Text(
                                        text = "YATRA • $roleTitle",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Orange,
                                    )
                                    Text(
                                        text = profile.fullName,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = YatraSurface,
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                YatraProfileAvatar(
                                    initials = profile.initials,
                                    contentDescription = "Open profile for ${profile.fullName}",
                                    modifier = Modifier.size(40.dp),
                                )
                                TextButton(onClick = onOpenProfile) {
                                    Text("Profile", color = YatraSurface)
                                }
                            }
                        }

                        // Active tour card
                        YatraInfoCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = activeTour?.name ?: membership.tourName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Navy,
                                    modifier = Modifier.weight(1f),
                                )
                                YatraStatusBadge(
                                    label = membership.role.shortLabel,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = Navy,
                                )
                            }
                            Spacer(modifier = Modifier.height(YatraSpacing.xSmall))
                            if (activeTour != null) {
                                Text(
                                    text = "${activeTour.startLocation} -> ${activeTour.destination}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${activeTour.startDate} to ${activeTour.endDate} • ${activeTour.busCount} Bus(es)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SkyBlue,
                                )
                            } else {
                                Text(
                                    text = "Tour ID: ${membership.tourId} • Status: ${membership.status.displayLabel}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (hasMultipleTours) {
                                Spacer(modifier = Modifier.height(YatraSpacing.small))
                                YatraOutlinedButton(
                                    text = "Switch Active Tour",
                                    onClick = onSwitchTour,
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(YatraSpacing.page),
                    verticalArrangement = Arrangement.spacedBy(YatraSpacing.medium),
                ) {
                    roleContent()

                    Spacer(modifier = Modifier.height(YatraSpacing.small))
                    YatraOutlinedButton(
                        text = "Open Profile",
                        onClick = onOpenProfile,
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
}

@Composable
fun DashboardModulePlaceholderCard(item: DashboardModuleItem) {
    YatraInfoCard {
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            color = Navy,
        )
        Spacer(modifier = Modifier.height(YatraSpacing.xSmall))
        Text(
            text = item.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(YatraSpacing.small))
        Text(
            text = item.phaseLabel,
            style = MaterialTheme.typography.labelLarge,
            color = SkyBlue,
        )
    }
}
