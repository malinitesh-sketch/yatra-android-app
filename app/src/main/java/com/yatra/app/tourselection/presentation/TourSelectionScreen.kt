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
import com.yatra.app.tourselection.domain.MembershipResolution
import com.yatra.app.tourselection.domain.model.Tour
import com.yatra.app.tourselection.domain.model.TourMembership
import com.yatra.app.ui.components.YatraEmptyState
import com.yatra.app.ui.components.YatraErrorView
import com.yatra.app.ui.components.YatraInfoCard
import com.yatra.app.ui.components.YatraLoadingView
import com.yatra.app.ui.components.YatraOutlinedButton
import com.yatra.app.ui.components.YatraPrimaryButton
import com.yatra.app.ui.components.YatraStatusBadge
import com.yatra.app.ui.components.YatraTopBar
import com.yatra.app.ui.theme.Navy
import com.yatra.app.ui.theme.SkyBlue
import com.yatra.app.ui.theme.YatraSpacing

@Composable
fun TourSelectionScreen(
    userName: String,
    resolution: MembershipResolution,
    onSelectTour: (tourId: String) -> Unit,
    onJoinTour: () -> Unit,
    onOpenProfile: () -> Unit,
    onRetry: () -> Unit,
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
                        YatraTopBar(title = "Select Tour")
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
                    text = "Choose an approved tour to open your tour-scoped dashboard.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                when (resolution) {
                    MembershipResolution.Loading -> {
                        YatraLoadingView(message = "Loading your tour memberships...")
                    }
                    is MembershipResolution.Error -> {
                        YatraInfoCard {
                            YatraErrorView(
                                message = resolution.message,
                                onRetry = onRetry,
                            )
                        }
                    }
                    is MembershipResolution.RequiresTourSelection -> {
                        ApprovedToursList(
                            memberships = resolution.approvedMemberships,
                            toursById = resolution.toursById,
                            onSelectTour = onSelectTour,
                        )
                        if (resolution.pendingMemberships.isNotEmpty()) {
                            PendingSummarySection(resolution.pendingMemberships)
                        }
                    }
                    is MembershipResolution.ActiveTourSelected -> {
                        ApprovedToursList(
                            memberships = resolution.approvedMemberships,
                            toursById = resolution.toursById,
                            onSelectTour = onSelectTour,
                        )
                    }
                    else -> {
                        YatraInfoCard {
                            YatraEmptyState(
                                title = "No approved tours available",
                                description = "Join a tour with an invite code or wait for organizer approval.",
                            )
                        }
                    }
                }

                YatraOutlinedButton(
                    text = "Join Tour with Invite Code",
                    onClick = onJoinTour,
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

@Composable
private fun ApprovedToursList(
    memberships: List<TourMembership>,
    toursById: Map<String, Tour>,
    onSelectTour: (String) -> Unit,
) {
    memberships.forEach { membership ->
        val tour = toursById[membership.tourId]
        val (bg, fg) = membershipStatusColors(membership.status)
        YatraInfoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tour?.name ?: membership.tourName,
                    style = MaterialTheme.typography.titleLarge,
                    color = Navy,
                    modifier = Modifier.weight(1f),
                )
                YatraStatusBadge(
                    label = membership.role.shortLabel,
                    containerColor = bg,
                    contentColor = fg,
                )
            }
            Spacer(modifier = Modifier.height(YatraSpacing.xSmall))
            if (tour != null) {
                Text(
                    text = "${tour.startLocation} -> ${tour.destination}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${tour.startDate} to ${tour.endDate} • ${tour.busCount} Bus(es)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "Role in this tour: ${membership.role.displayName}",
                style = MaterialTheme.typography.bodyMedium,
                color = SkyBlue,
            )
            Spacer(modifier = Modifier.height(YatraSpacing.medium))
            YatraPrimaryButton(
                text = "Open ${membership.role.shortLabel} Dashboard",
                onClick = { onSelectTour(membership.tourId) },
            )
        }
    }
}

@Composable
private fun PendingSummarySection(pending: List<TourMembership>) {
    Text(
        text = "Awaiting Organizer Approval",
        style = MaterialTheme.typography.titleMedium,
        color = Navy,
    )
    pending.forEach { item ->
        val (bg, fg) = membershipStatusColors(item.status)
        YatraInfoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.tourName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Navy,
                    )
                    Text(
                        text = "Requested role: ${item.role.displayName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                YatraStatusBadge(
                    label = item.status.displayLabel,
                    containerColor = bg,
                    contentColor = fg,
                )
            }
        }
    }
}
