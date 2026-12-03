package com.yatra.app.locationtracking.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yatra.app.locationtracking.domain.LocationTrackingRules
import com.yatra.app.roles.UserRole

@Composable
fun LiveTrackingScreen(
    tourName: String,
    startLocation: String?,
    destination: String?,
    role: UserRole,
    state: LiveTrackingUiState,
    onBack: () -> Unit,
    onSelectBus: (String) -> Unit,
    onRequest3d: () -> Unit,
    onShow2d: () -> Unit,
    onSetBusSharing: (Boolean) -> Unit,
    onCallDriver: (String?) -> Unit,
) {
    val selectedBus = state.buses.firstOrNull { it.id == state.selectedBusId }
    val canControlBusSharing = role == UserRole.DRIVER
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onBack) { Text("Back") }
            Text(
                text = "Live bus tracking",
                modifier = Modifier.padding(start = 12.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(tourName, style = MaterialTheme.typography.bodyMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onShow2d) { Text("2D Map") }
            OutlinedButton(onClick = onRequest3d) { Text("3D Tilt") }
        }
        Text(
            "3D tilt and Google Maps are not configured. Showing the 2D route preview.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )

        RoutePreviewMap(
            buses = state.buses,
            selectedBusId = state.selectedBusId,
            startLocation = startLocation,
            destination = destination,
        )
        Text(
            "Route preview only — bus marker positions are illustrative until verified GPS updates arrive.",
            style = MaterialTheme.typography.bodySmall,
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.buses.forEach { bus ->
                val color = Color(bus.colorArgb)
                OutlinedButton(onClick = { onSelectBus(bus.id) }) {
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(12.dp)
                            .background(color, CircleShape),
                    )
                    Text(bus.registration)
                }
            }
        }

        selectedBus?.let { bus ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .background(Color(bus.colorArgb), CircleShape),
                        )
                        Text(
                            bus.registration,
                            modifier = Modifier.padding(start = 8.dp),
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            LocationTrackingRules.freshnessLabel(
                                bus.lastUpdatedAtEpochMillis,
                                System.currentTimeMillis(),
                            ),
                            modifier = Modifier.padding(start = 10.dp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text("Speed: ${bus.speedKph?.let { "$it km/h" } ?: "Waiting for GPS"}")
                    Text("Current place: ${bus.currentPlace ?: "Waiting for GPS"}")
                    Text("Next stop: ${bus.nextStop ?: "Route information unavailable"}")
                    Text("ETA: ${bus.eta ?: "—"}  •  Remaining: ${bus.remainingDistanceKm?.let { "$it km" } ?: "—"}")
                    Text("Driver: ${bus.driverName ?: "Driver details unavailable"}")
                    OutlinedButton(
                        onClick = { onCallDriver(bus.driverPhone) },
                        enabled = !bus.driverPhone.isNullOrBlank(),
                    ) {
                        Text("Call driver")
                    }
                    if (canControlBusSharing) {
                        val canStart = LocationTrackingRules.isWindowOpen(
                            state.trackingWindow,
                            System.currentTimeMillis(),
                        )
                        Button(
                            onClick = { onSetBusSharing(!state.busSharingEnabled) },
                            enabled = state.busSharingEnabled || canStart,
                        ) {
                            Text(if (state.busSharingEnabled) "Stop bus sharing" else "Start duty sharing")
                        }
                        if (!canStart && !state.busSharingEnabled) {
                            Text("Duty sharing is available only within the configured tour window.")
                        }
                        Text(
                            "Location upload requires device GPS permission and a configured backend.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        Text(
            "Bus locations are available to approved members of this tour. Passenger locations are separate and require that passenger's consent and approved viewers.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun RoutePreviewMap(
    buses: List<TrackingBus>,
    selectedBusId: String?,
    startLocation: String?,
    destination: String?,
) {
    val route = listOf(
        0.08f to 0.72f,
        0.26f to 0.60f,
        0.47f to 0.64f,
        0.68f to 0.37f,
        0.91f to 0.26f,
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
            .background(Color(0xFFE9F2F9), RoundedCornerShape(20.dp)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(20.dp)) {
            val path = Path()
            route.forEachIndexed { index, point ->
                val x = point.first * size.width
                val y = point.second * size.height
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = Color(0xFF2589D8),
                style = Stroke(width = 7.dp.toPx()),
            )
            route.forEachIndexed { index, point ->
                drawCircle(
                    color = if (index == route.lastIndex) Color(0xFFFF9F43) else Color.White,
                    radius = 9.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(point.first * size.width, point.second * size.height),
                )
                drawCircle(
                    color = Color(0xFF142B4A),
                    radius = 9.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(point.first * size.width, point.second * size.height),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
            buses.forEach { bus ->
                val point = pointAtProgress(route, bus.routeProgress)
                val center = androidx.compose.ui.geometry.Offset(point.first * size.width, point.second * size.height)
                val tint = Color(bus.colorArgb).copy(alpha = if (bus.id == selectedBusId) 1f else 0.78f)
                drawCircle(color = Color.White, radius = 15.dp.toPx(), center = center)
                drawCircle(color = tint, radius = 11.dp.toPx(), center = center)
                drawCircle(
                    color = Color(0xFF142B4A),
                    radius = 11.dp.toPx(),
                    center = center,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
        Text(
            startLocation?.takeIf(String::isNotBlank) ?: "START",
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 10.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "NEXT STOP",
            modifier = Modifier.align(Alignment.Center).padding(top = 12.dp),
            style = MaterialTheme.typography.labelSmall,
        )
        Text(
            destination?.takeIf(String::isNotBlank) ?: "DESTINATION",
            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

private fun pointAtProgress(points: List<Pair<Float, Float>>, progress: Float): Pair<Float, Float> {
    val scaled = progress.coerceIn(0f, 1f) * (points.size - 1)
    val index = scaled.toInt().coerceAtMost(points.lastIndex - 1)
    val fraction = scaled - index
    val start = points[index]
    val end = points[index + 1]
    return (start.first + (end.first - start.first) * fraction) to
        (start.second + (end.second - start.second) * fraction)
}
