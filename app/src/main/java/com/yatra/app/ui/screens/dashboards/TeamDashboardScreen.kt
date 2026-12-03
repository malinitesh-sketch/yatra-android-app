package com.yatra.app.ui.screens.dashboards

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yatra.app.auth.domain.model.UserProfile
import com.yatra.app.permissions.Permission
import com.yatra.app.tourselection.domain.model.Tour
import com.yatra.app.tourselection.domain.model.TourMembership
import com.yatra.app.ui.components.YatraEmptyState
import com.yatra.app.ui.components.YatraInfoCard
import com.yatra.app.ui.theme.Navy

@Composable
fun TeamDashboardScreen(
    profile: UserProfile,
    membership: TourMembership,
    activeTour: Tour?,
    assignedPermissions: Set<Permission>,
    hasMultipleTours: Boolean,
    onOpenProfile: () -> Unit,
    onSwitchTour: () -> Unit,
    onLogout: () -> Unit,
    onOpenFamilyBookings: () -> Unit,
    onOpenSeatPlanner: () -> Unit = {},
    onOpenLiveTracking: () -> Unit = {},
) {
    RoleDashboardScaffold(
        roleTitle = "Team Dashboard",
        profile = profile,
        membership = membership,
        activeTour = activeTour,
        hasMultipleTours = hasMultipleTours,
        onOpenProfile = onOpenProfile,
        onSwitchTour = onSwitchTour,
        onLogout = onLogout,
    ) {
        if (Permission.PAYMENT_RECORD in assignedPermissions) {
            Button(
                onClick = onOpenFamilyBookings,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            ) {
                Text("Family Bookings & Cash Payments")
            }
        }
        if (Permission.SEAT_ASSIGN in assignedPermissions || Permission.SEAT_VIEW in assignedPermissions) {
            Button(
                onClick = onOpenSeatPlanner,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            ) {
                Text("2D & 3D Bus Seat Planner")
            }
        }
        if (Permission.LOCATION_VIEW in assignedPermissions) {
            Button(
                onClick = onOpenLiveTracking,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            ) {
                Text("Live Bus Tracking")
            }
        }
        Text(
            text = "Assigned Tour Responsibilities",
            style = MaterialTheme.typography.titleLarge,
            color = Navy,
        )
        if (assignedPermissions.isEmpty()) {
            YatraInfoCard {
                YatraEmptyState(
                    title = "No permissions assigned yet",
                    description = "Your tour organizer has not assigned any action permissions for this tour.",
                )
            }
        } else {
            assignedPermissions.forEach { permission ->
                DashboardModulePlaceholderCard(
                    DashboardModuleItem(
                        title = permission.title,
                        description = "Scoped to ${activeTour?.name ?: membership.tourName} (${permission.category}).",
                        phaseLabel = "Authorized for this tour • UI planned in Phase 4+",
                    ),
                )
            }
        }
    }
}
