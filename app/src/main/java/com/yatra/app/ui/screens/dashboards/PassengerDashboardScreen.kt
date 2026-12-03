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
fun PassengerDashboardScreen(
    profile: UserProfile,
    membership: TourMembership,
    activeTour: Tour?,
    hasMultipleTours: Boolean,
    onOpenProfile: () -> Unit,
    onSwitchTour: () -> Unit,
    onLogout: () -> Unit,
    onOpenLiveTracking: () -> Unit = {},
    onOpenLocationSharing: () -> Unit = {},
) {
    val modules = listOf(
        DashboardModuleItem(
            title = "My Bus & Seat Allocation",
            description = "View your assigned bus, seat number, and family booking group.",
            phaseLabel = "Planned for Phase 5 / Phase 6",
        ),
        DashboardModuleItem(
            title = "My Payment Summary",
            description = "Inspect your personal booking total, paid amount, and receipts.",
            phaseLabel = "Planned for Phase 5",
        ),
        DashboardModuleItem(
            title = "Live Bus Map & Itinerary",
            description = "Follow route progress, upcoming halts, and live bus location.",
            phaseLabel = "Phase 7 route preview available • live GPS feed pending",
        ),
        DashboardModuleItem(
            title = "Optional Location Sharing & Alerts",
            description = "Toggle consent-based tour location sharing and acknowledge organizer alerts.",
            phaseLabel = "Phase 7 consent controls available • location upload pending",
        ),
    )

    RoleDashboardScaffold(
        roleTitle = "Passenger Dashboard",
        profile = profile,
        membership = membership,
        activeTour = activeTour,
        hasMultipleTours = hasMultipleTours,
        onOpenProfile = onOpenProfile,
        onSwitchTour = onSwitchTour,
        onLogout = onLogout,
    ) {
        Button(
            onClick = onOpenLiveTracking,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
            Text("Live Bus Tracking")
        }
        Button(
            onClick = onOpenLocationSharing,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
            Text("Passenger Location Sharing")
        }
        Text(
            text = "My Tour Overview",
            style = MaterialTheme.typography.titleLarge,
            color = Navy,
        )
        modules.forEach { DashboardModulePlaceholderCard(it) }
    }
}
