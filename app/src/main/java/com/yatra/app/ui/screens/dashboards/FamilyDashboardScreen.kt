package com.yatra.app.ui.screens.dashboards

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.yatra.app.auth.domain.model.UserProfile
import com.yatra.app.tourselection.domain.model.Tour
import com.yatra.app.tourselection.domain.model.TourMembership
import com.yatra.app.ui.theme.Navy

@Composable
fun FamilyDashboardScreen(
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
            title = "Live Bus Location & ETA",
            description = "Track the tour bus, current stop, next stop, and estimated arrival time.",
            phaseLabel = "Planned for Phase 7 (Read-only)",
        ),
        DashboardModuleItem(
            title = "Approved Announcements & Emergency Alerts",
            description = "Receive organizer announcements and emergency alerts relevant to your family.",
            phaseLabel = "Planned for Phase 8 (Read-only)",
        ),
        DashboardModuleItem(
            title = "Approved Tour Schedule & Photos",
            description = "View the official itinerary and shared tour gallery. Private passenger and payment records are never visible here.",
            phaseLabel = "Planned for Phase 7 / Phase 9 (Read-only)",
        ),
    )

    RoleDashboardScaffold(
        roleTitle = "Family Dashboard",
        profile = profile,
        membership = membership,
        activeTour = activeTour,
        hasMultipleTours = hasMultipleTours,
        onOpenProfile = onOpenProfile,
        onSwitchTour = onSwitchTour,
        onLogout = onLogout,
    ) {
        Text(
            text = "Read-Only Family Portal",
            style = MaterialTheme.typography.titleLarge,
            color = Navy,
        )
        modules.forEach { DashboardModulePlaceholderCard(it) }
    }
}
