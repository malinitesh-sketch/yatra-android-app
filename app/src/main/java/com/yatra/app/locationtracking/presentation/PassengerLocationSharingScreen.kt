package com.yatra.app.locationtracking.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun PassengerLocationSharingScreen(
    tourName: String,
    state: LiveTrackingUiState,
    canStartSharing: Boolean,
    onBack: () -> Unit,
    onStartSharing: () -> Unit,
    onStopSharing: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        OutlinedButton(onClick = onBack) { Text("Back") }
        Text("Passenger location sharing", style = MaterialTheme.typography.headlineSmall)
        Text("Tour: $tourName", style = MaterialTheme.typography.titleMedium)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.large,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Your choice, your control", style = MaterialTheme.typography.titleMedium)
                Text("Sharing is off unless you explicitly start it. You can stop sharing at any time.")
                Text("When enabled, your location is intended to update at battery-conscious intervals (about once per minute while moving).")
                Text("Only approved tour organizers/team members and family viewers you explicitly approve can view your location. Family access is never automatic.")
                Text("Sharing ends automatically when the tour tracking window closes.")
                Text("Your passenger marker is distinct from bus locations.")
            }
        }
        Text(
            if (state.passengerSharingEnabled) "Sharing consent: ON" else "Sharing consent: OFF",
            style = MaterialTheme.typography.titleMedium,
        )
        if (state.passengerSharingEnabled) {
            Button(onClick = onStopSharing, modifier = Modifier.fillMaxWidth()) {
                Text("Stop Sharing")
            }
        } else {
            Button(
                onClick = onStartSharing,
                enabled = canStartSharing,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Start Sharing")
            }
        }
        if (!canStartSharing && !state.passengerSharingEnabled) {
            Text(
                "Sharing is available only during the configured tour tracking window.",
                color = MaterialTheme.colorScheme.error,
            )
        }
        Text(
            "GPS upload is not active in this build until device location permission and the Supabase location service are configured.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}
