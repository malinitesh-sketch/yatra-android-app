package com.yatra.app.seatplanner.presentation

import android.app.ActivityManager
import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yatra.app.familybooking.domain.model.SeatAllocationStatus
import com.yatra.app.seatplanner.domain.SeatPlannerEngine
import com.yatra.app.seatplanner.domain.model.BusSeat
import com.yatra.app.seatplanner.domain.model.BusSeatPlan
import com.yatra.app.seatplanner.domain.model.CabinCameraState
import com.yatra.app.seatplanner.domain.model.SeatVisualState
import com.yatra.app.ui.theme.Blocked
import com.yatra.app.ui.theme.BlockedContainer
import com.yatra.app.ui.theme.Navy
import com.yatra.app.ui.theme.Orange
import com.yatra.app.ui.theme.SkyBlue
import com.yatra.app.ui.theme.Success
import com.yatra.app.ui.theme.SuccessContainer
import com.yatra.app.ui.theme.Surface as YatraSurface
import com.yatra.app.ui.theme.Warning
import com.yatra.app.ui.theme.WarningContainer
import com.yatra.app.ui.theme.YatraSpacing

data class SeatVisualPalette(
    val background: Color,
    val foreground: Color,
    val border: Color,
    val baseShadow: Color,
)

@Composable
fun seatVisualPalette(visualState: SeatVisualState): SeatVisualPalette = when (visualState) {
    SeatVisualState.AVAILABLE -> SeatVisualPalette(
        background = SuccessContainer,
        foreground = Success,
        border = Success.copy(alpha = 0.45f),
        baseShadow = Success.copy(alpha = 0.25f),
    )
    SeatVisualState.RESERVED -> SeatVisualPalette(
        background = WarningContainer,
        foreground = Warning,
        border = Warning.copy(alpha = 0.65f),
        baseShadow = Warning.copy(alpha = 0.28f),
    )
    SeatVisualState.OCCUPIED -> SeatVisualPalette(
        background = MaterialTheme.colorScheme.secondaryContainer,
        foreground = Navy,
        border = SkyBlue.copy(alpha = 0.6f),
        baseShadow = SkyBlue.copy(alpha = 0.28f),
    )
    SeatVisualState.BLOCKED -> SeatVisualPalette(
        background = BlockedContainer,
        foreground = Blocked,
        border = Blocked.copy(alpha = 0.55f),
        baseShadow = Blocked.copy(alpha = 0.28f),
    )
    SeatVisualState.SELECTED -> SeatVisualPalette(
        background = Orange,
        foreground = Navy,
        border = Navy,
        baseShadow = Navy.copy(alpha = 0.38f),
    )
}

fun isDeviceLowMemory(context: Context): Boolean {
    return runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        info.lowMemory || am.isLowRamDevice
    }.getOrDefault(false)
}

@Composable
fun BusInterior3DView(
    plan: BusSeatPlan,
    cameraState: CabinCameraState,
    selectedSeatIds: Set<String>,
    highlightedSeatIds: Set<String>,
    onSeatTap: (BusSeat) -> Unit,
    onRotateCamera: (deltaYaw: Float, deltaPitch: Float) -> Unit,
    onZoomCamera: (deltaZoom: Float) -> Unit,
    onResetCamera: () -> Unit,
    onFallbackTo2D: () -> Unit,
) {
    val density = LocalDensity.current.density
    val animatedPitch by animateFloatAsState(
        targetValue = cameraState.pitchDegrees,
        animationSpec = tween(durationMillis = 180),
        label = "cabinPitch",
    )
    val animatedYaw by animateFloatAsState(
        targetValue = cameraState.yawDegrees,
        animationSpec = tween(durationMillis = 180),
        label = "cabinYaw",
    )
    val animatedZoom by animateFloatAsState(
        targetValue = cameraState.zoomScale,
        animationSpec = tween(durationMillis = 180),
        label = "cabinZoom",
    )

    val rows = plan.seats.groupBy { it.rowNumber }.toSortedMap()
    val leftCols = plan.bus.layoutType.leftColumns

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(YatraSpacing.cornerLarge),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(YatraSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(YatraSpacing.medium),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "3D Perspective Cabin",
                        style = MaterialTheme.typography.titleMedium,
                        color = Navy,
                    )
                    Text(
                        text = "Pitch ${cameraState.pitchDegrees.toInt()}° • Yaw ${cameraState.yawDegrees.toInt()}° • ${(cameraState.zoomScale * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onFallbackTo2D) {
                    Text("Use 2D View")
                }
            }

            // Camera controls (rotate, zoom, tilt, reset)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CameraControlButton("Rotate L") { onRotateCamera(-6f, 0f) }
                CameraControlButton("Rotate R") { onRotateCamera(6f, 0f) }
                CameraControlButton("Zoom +") { onZoomCamera(0.08f) }
                CameraControlButton("Zoom -") { onZoomCamera(-0.08f) }
                CameraControlButton("Reset", onResetCamera)
            }

            // Perspective cabin stage with pinch-zoom & rotation gesture support
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, zoom, rotation ->
                            if (zoom != 1f) {
                                onZoomCamera((zoom - 1f) * 0.6f)
                            }
                            if (rotation != 0f) {
                                onRotateCamera(rotation * 0.5f, 0f)
                            }
                        }
                    }
                    .padding(vertical = YatraSpacing.small),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            rotationX = animatedPitch
                            rotationZ = animatedYaw
                            scaleX = animatedZoom
                            scaleY = animatedZoom
                            cameraDistance = 14f * density
                        },
                    shape = RoundedCornerShape(YatraSpacing.cornerExtraLarge),
                    color = YatraSurface,
                    border = BorderStroke(2.dp, Navy.copy(alpha = 0.28f)),
                    shadowElevation = 6.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(YatraSpacing.medium),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Front Windshield & Driver Cockpit
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(
                                topStart = YatraSpacing.cornerLarge,
                                topEnd = YatraSpacing.cornerLarge,
                                bottomStart = YatraSpacing.cornerSmall,
                                bottomEnd = YatraSpacing.cornerSmall,
                            ),
                            color = Navy,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .background(
                                            color = SkyBlue.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(999.dp),
                                        ),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Front Windshield",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = YatraSurface,
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = SkyBlue.copy(alpha = 0.25f),
                                    ) {
                                        Text(
                                            text = plan.bus.driverName?.let { "Driver • $it" } ?: "Driver Cockpit",
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = YatraSurface,
                                        )
                                    }
                                }
                            }
                        }

                        // 3D Seat Rows with Center Aisle
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            rows.forEach { (rowNumber, rowSeats) ->
                                val sorted = rowSeats.sortedBy { it.seatColumn }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    sorted.forEachIndexed { index, seat ->
                                        if (index == leftCols) {
                                            Box(
                                                modifier = Modifier
                                                    .width(26.dp)
                                                    .height(64.dp)
                                                    .background(
                                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                                        shape = RoundedCornerShape(4.dp),
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = if (rowNumber == 1) "Aisle" else "R$rowNumber",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                        Seat3DChair(
                                            seat = seat,
                                            visualState = SeatPlannerEngine.visualStateFor(seat, selectedSeatIds),
                                            isSearchMatch = seat.id in highlightedSeatIds,
                                            modifier = Modifier.weight(1f),
                                            onClick = { onSeatTap(seat) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraControlButton(
    label: String,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(YatraSpacing.cornerSmall),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = YatraSurface,
            contentColor = Navy,
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun Seat3DChair(
    seat: BusSeat,
    visualState: SeatVisualState,
    isSearchMatch: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = seatVisualPalette(visualState)
    val border = if (isSearchMatch) {
        BorderStroke(2.5.dp, Navy)
    } else {
        BorderStroke(if (visualState == SeatVisualState.SELECTED) 2.dp else 1.dp, palette.border)
    }
    val subLabel = when {
        seat.assignment != null -> seat.assignment.initials
        seat.allocationStatus == SeatAllocationStatus.BLOCKED -> "BLK"
        else -> "Free"
    }

    // 3D layered chair silhouette: cushion base lip + raised backrest card
    Box(
        modifier = modifier
            .height(66.dp)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "3D Seat ${seat.seatLabel} ${visualState.displayLabel} ${seat.assignment?.passengerName.orEmpty()}"
            },
    ) {
        // Depth shadow base representing 3D seat cushion elevation
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(58.dp)
                .background(
                    color = palette.baseShadow,
                    shape = RoundedCornerShape(YatraSpacing.cornerSmall),
                ),
        )
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(60.dp),
            shape = RoundedCornerShape(YatraSpacing.cornerSmall),
            color = palette.background,
            border = border,
            shadowElevation = if (visualState == SeatVisualState.SELECTED) 6.dp else 2.dp,
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 3.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Raised headrest bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(4.dp)
                        .background(
                            color = palette.foreground.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(999.dp),
                        ),
                )
                // Avatar / Initials badge
                Surface(
                    modifier = Modifier.size(22.dp),
                    shape = CircleShape,
                    color = YatraSurface.copy(alpha = 0.85f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = subLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.foreground,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                        )
                    }
                }
                Text(
                    text = seat.seatLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.foreground,
                    maxLines = 1,
                )
            }
        }
    }
}
