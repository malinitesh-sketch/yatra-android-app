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
import com.yatra.app.tourselection.domain.model.Tour
import com.yatra.app.tourselection.domain.model.TourMembership
import com.yatra.app.ui.theme.Navy

@Composable
fun AdminDashboardScreen(
    profile: UserProfile,
    membership: TourMembership,
    activeTour: Tour?,
    hasMultipleTours: Boolean,
    onOpenProfile: () -> Unit,
    onSwitchTour: () -> Unit,
    onLogout: () -> Unit,
    onOpenFamilyBookings: () -> Unit,
    onOpenSeatPlanner: () -> Unit = {},
    onOpenLiveTracking: () -> Unit = {},
) {
    val modules = listOf(
        DashboardModuleItem(
            title = "Tour & Fleet Management",
            description = "Create/edit tours, assign buses, drivers, and manage tour schedules.",
            phaseLabel = "Planned for Phase 5",
        ),
        DashboardModuleItem(
            title = "Passenger Roster & Booking Controls",
            description = "Manage passenger records and additional booking workflows.",
            phaseLabel = "Family booking/payments available • passenger tools planned for Phase 6",
        ),
        DashboardModuleItem(
            title = "2D & 3D Seat Allocation",
            description = "Configure bus layouts, switch 2D/3D views, and assign seats separately from payment status.",
            phaseLabel = "Available",
        ),
        DashboardModuleItem(
            title = "Team Permissions & Broadcast Alerts",
            description = "Approve join requests, scope team member permissions, and send emergency alerts.",
            phaseLabel = "Planned for Phase 5 / Phase 9",
        ),
    )

    RoleDashboardScaffold(
        roleTitle = "Admin Dashboard",
        profile = profile,
        membership = membership,
        activeTour = activeTour,
        hasMultipleTours = hasMultipleTours,
        onOpenProfile = onOpenProfile,
        onSwitchTour = onSwitchTour,
        onLogout = onLogout,
    ) {
        Text(
            text = "Organizer Workspace",
            style = MaterialTheme.typography.titleLarge,
            color = Navy,
        )
        Button(
            onClick = onOpenFamilyBookings,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        ) {
            Text("Family Bookings & Cash Payments")
        }
        Button(
            onClick = onOpenSeatPlanner,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
            Text("2D & 3D Bus Seat Planner")
        }
        Button(
            onClick = onOpenLiveTracking,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
            Text("Live Bus Tracking")
        }
        modules.forEach { DashboardModulePlaceholderCard(it) }
    }
}
