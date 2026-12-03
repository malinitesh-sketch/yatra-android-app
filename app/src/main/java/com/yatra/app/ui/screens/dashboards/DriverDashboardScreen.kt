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
fun DriverDashboardScreen(
    profile: UserProfile,
    membership: TourMembership,
    activeTour: Tour?,
    hasMultipleTours: Boolean,
    onOpenProfile: () -> Unit,
    onSwitchTour: () -> Unit,
    onLogout: () -> Unit,
    onOpenLiveTracking: () -> Unit = {},
) {
    val modules = listOf(
        DashboardModuleItem(
            title = "Assigned Bus & Trip Controls",
            description = membership.assignedBusNumber?.let { "Assigned Bus: $it" }
                ?: "Start/end trip and inspect assigned vehicle details.",
            phaseLabel = "Planned for Phase 6 / Phase 9",
        ),
        DashboardModuleItem(
            title = "Route Stops & Navigation",
            description = "View today's route, next destination, and confirm stop arrivals.",
            phaseLabel = "Phase 7 route preview available • route data pending",
        ),
        DashboardModuleItem(
            title = "Duty Location Sharing",
            description = "Share live bus GPS updates during active tour duty.",
            phaseLabel = "Phase 7 duty controls available • GPS upload pending",
        ),
        DashboardModuleItem(
            title = "Emergency Contacts & Alerts",
            description = "Receive organizer alerts and access emergency support contacts. Financial records are hidden for drivers.",
            phaseLabel = "Planned for Phase 8",
        ),
    )

    RoleDashboardScaffold(
        roleTitle = "Driver Dashboard",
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
            Text("Duty GPS Sharing")
        }
        Text(
            text = "Driver Duty Panel",
            style = MaterialTheme.typography.titleLarge,
            color = Navy,
        )
        modules.forEach { DashboardModulePlaceholderCard(it) }
    }
}
