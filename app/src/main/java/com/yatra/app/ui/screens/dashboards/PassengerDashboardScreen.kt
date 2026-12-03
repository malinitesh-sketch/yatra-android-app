package com.yatra.app.ui.screens.dashboards

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
            phaseLabel = "Planned for Phase 7",
        ),
        DashboardModuleItem(
            title = "Optional Location Sharing & Alerts",
            description = "Toggle consent-based tour location sharing and acknowledge organizer alerts.",
            phaseLabel = "Planned for Phase 7 / Phase 8",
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
        Text(
            text = "My Tour Overview",
            style = MaterialTheme.typography.titleLarge,
            color = Navy,
        )
        modules.forEach { DashboardModulePlaceholderCard(it) }
    }
}
