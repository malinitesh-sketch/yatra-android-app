package com.yatra.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.yatra.app.YatraRoute
import com.yatra.app.ui.components.YatraOutlinedButton
import com.yatra.app.ui.components.YatraTopBar
import com.yatra.app.ui.theme.YatraSpacing

@Composable
fun PlaceholderScreen(
    route: YatraRoute,
    onBack: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = YatraSpacing.page),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            YatraTopBar(title = route.screenTitle(), onBack = onBack)
            Text(
                text = "${route.screenTitle()} is planned for a later phase.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            YatraOutlinedButton(
                text = "Back",
                onClick = onBack,
                modifier = Modifier.padding(top = YatraSpacing.large),
            )
        }
    }
}

private fun YatraRoute.screenTitle(): String = when (this) {
    YatraRoute.Splash -> "Splash"
    YatraRoute.Welcome -> "Welcome"
    YatraRoute.Login -> "Login"
    YatraRoute.Register -> "Create account"
    YatraRoute.OtpVerification -> "OTP verification"
    YatraRoute.ForgotPassword -> "Forgot password"
    YatraRoute.TourSelection -> "Select tour"
    YatraRoute.JoinTour -> "Join tour"
    YatraRoute.PendingApproval -> "Pending approval"
    YatraRoute.AccessRestricted -> "Access restricted"
    YatraRoute.UserProfile -> "User profile"
    YatraRoute.AdminDashboard -> "Organizer dashboard"
    YatraRoute.PassengerDashboard -> "Passenger dashboard"
    YatraRoute.DriverDashboard -> "Driver dashboard"
    YatraRoute.TeamDashboard -> "Team dashboard"
    YatraRoute.FamilyDashboard -> "Family dashboard"
    YatraRoute.FamilyBookingList -> "Family bookings"
    YatraRoute.FamilyBookingDetails -> "Family details"
    YatraRoute.BusSeatPlanner -> "2D Bus seat planner"
    YatraRoute.LiveTracking -> "Live bus tracking"
    YatraRoute.PassengerLocationSharing -> "Passenger location sharing"
}
