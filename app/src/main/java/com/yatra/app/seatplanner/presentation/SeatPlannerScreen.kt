package com.yatra.app.seatplanner.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import com.yatra.app.seatplanner.domain.model.SeatAuditLogEntry
import com.yatra.app.seatplanner.domain.model.SeatViewMode
import com.yatra.app.seatplanner.domain.model.SeatVisualState
import com.yatra.app.seatplanner.domain.model.UnassignedPassenger
import com.yatra.app.ui.components.YatraEmptyState
import com.yatra.app.ui.components.YatraErrorView
import com.yatra.app.ui.components.YatraInfoCard
import com.yatra.app.ui.components.YatraLoadingView
import com.yatra.app.ui.components.YatraOutlinedButton
import com.yatra.app.ui.components.YatraPrimaryButton
import com.yatra.app.ui.components.YatraProfileAvatar
import com.yatra.app.ui.components.YatraStatusBadge
import com.yatra.app.ui.components.YatraTextField
import com.yatra.app.ui.components.YatraTopBar
import com.yatra.app.ui.theme.Blocked
import com.yatra.app.ui.theme.BlockedContainer
import com.yatra.app.ui.theme.ErrorContainer
import com.yatra.app.ui.theme.Navy
import com.yatra.app.ui.theme.Orange
import com.yatra.app.ui.theme.SkyBlue
import com.yatra.app.ui.theme.Success
import com.yatra.app.ui.theme.SuccessContainer
import com.yatra.app.ui.theme.Surface as YatraSurface
import com.yatra.app.ui.theme.Warning
import com.yatra.app.ui.theme.WarningContainer
import com.yatra.app.ui.theme.YatraSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeatPlannerScreen(
    tourName: String,
    state: SeatPlannerUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSelectBus: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSeatTap: (BusSeat) -> Unit,
    onDismissInspector: () -> Unit,
    onStartReassign: (String) -> Unit,
    onCancelReassign: () -> Unit,
    onToggleBulkMode: () -> Unit,
    onAssignSingleSeat: (seatId: String, passenger: UnassignedPassenger) -> Unit,
    onBulkAssignFamily: (passengers: List<UnassignedPassenger>) -> Unit,
    onSetSeatBlocked: (seatId: String, blocked: Boolean, reason: String?) -> Unit,
    onSetViewMode: (SeatViewMode) -> Unit = {},
    onRotateCamera: (deltaYaw: Float, deltaPitch: Float) -> Unit = { _, _ -> },
    onZoomCamera: (deltaZoom: Float) -> Unit = {},
    onResetCamera: () -> Unit = {},
    onLowMemoryDetected: (String) -> Unit = {},
    onDismissFallbackNotice: () -> Unit = {},
) {
    var showBulkFamilyDialog by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(state.viewMode) {
        if (state.viewMode == SeatViewMode.THREE_D && isDeviceLowMemory(context)) {
            onLowMemoryDetected("Switched to 2D View automatically due to low device memory.")
        }
    }

    val activePlan = state.activePlan

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = YatraSpacing.page, vertical = YatraSpacing.small),
                verticalArrangement = Arrangement.spacedBy(YatraSpacing.medium),
            ) {
                YatraTopBar(title = "Bus Seat Allocation", onBack = onBack)

                Text(
                    text = tourName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                when {
                    state.isLoading -> YatraLoadingView("Loading 2D bus seat layout...")
                    state.errorMessage != null && state.plans.isEmpty() -> {
                        YatraInfoCard {
                            YatraErrorView(state.errorMessage, onRetry)
                        }
                    }
                    activePlan == null -> {
                        YatraInfoCard {
                            YatraEmptyState(
                                title = "No buses configured",
                                description = "Assign a bus to this tour to plan 2D seating.",
                            )
                        }
                    }
                    else -> {
                        BusSelectorRow(
                            plans = state.plans,
                            selectedBusId = activePlan.bus.id,
                            onSelectBus = onSelectBus,
                        )

                        BusSummaryBanner(plan = activePlan)

                        SeatViewModeToggle(
                            selectedMode = state.viewMode,
                            onSelectMode = onSetViewMode,
                        )

                        state.fallbackNotice?.let { notice ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(YatraSpacing.cornerMedium),
                                color = WarningContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(YatraSpacing.medium),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = notice,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Navy,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = onDismissFallbackNotice) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }

                        state.errorMessage?.let {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(YatraSpacing.cornerMedium),
                                color = ErrorContainer,
                            ) {
                                Text(
                                    text = it,
                                    modifier = Modifier.padding(YatraSpacing.medium),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }

                        state.successMessage?.let {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(YatraSpacing.cornerMedium),
                                color = SuccessContainer,
                            ) {
                                Text(
                                    text = it,
                                    modifier = Modifier.padding(YatraSpacing.medium),
                                    color = Success,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }

                        if (state.reassignSourceSeat != null) {
                            ReassignBanner(
                                sourceSeat = state.reassignSourceSeat!!,
                                onCancel = onCancelReassign,
                            )
                        }

                        if (state.canManageSeats) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(YatraSpacing.small),
                            ) {
                                OutlinedButton(
                                    onClick = onToggleBulkMode,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(YatraSpacing.cornerMedium),
                                    colors = if (state.bulkSelectionMode) {
                                        ButtonDefaults.outlinedButtonColors(
                                            containerColor = Orange.copy(alpha = 0.2f),
                                            contentColor = Navy,
                                        )
                                    } else {
                                        ButtonDefaults.outlinedButtonColors()
                                    },
                                ) {
                                    Text(
                                        if (state.bulkSelectionMode) {
                                            "Cancel Bulk (${state.selectedBulkSeatIds.size})"
                                        } else {
                                            "Bulk Family Assign"
                                        },
                                    )
                                }
                                if (state.bulkSelectionMode && state.selectedBulkSeatIds.isNotEmpty()) {
                                    Button(
                                        onClick = { showBulkFamilyDialog = true },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(YatraSpacing.cornerMedium),
                                    ) {
                                        Text("Assign Family (${state.selectedBulkSeatIds.size})")
                                    }
                                }
                            }
                        }

                        YatraTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchQueryChange,
                            label = "Search passenger or family name",
                            supportingText = if (state.searchQuery.isNotBlank()) {
                                "${state.searchMatchingSeatIds.size} matching seat(s) highlighted"
                            } else {
                                null
                            },
                        )

                        SeatLegendRow()

                        if (state.viewMode == SeatViewMode.THREE_D) {
                            BusInterior3DView(
                                plan = activePlan,
                                cameraState = state.cameraState,
                                selectedSeatIds = state.selectedSeatIds,
                                highlightedSeatIds = state.searchMatchingSeatIds,
                                onSeatTap = onSeatTap,
                                onRotateCamera = onRotateCamera,
                                onZoomCamera = onZoomCamera,
                                onResetCamera = onResetCamera,
                                onFallbackTo2D = { onSetViewMode(SeatViewMode.TWO_D) },
                            )
                        } else {
                            CoachFloorplanCard(
                                plan = activePlan,
                                selectedSeatIds = state.selectedSeatIds,
                                highlightedSeatIds = state.searchMatchingSeatIds,
                                onSeatTap = onSeatTap,
                            )
                        }

                        AuditLogSection(logs = activePlan.auditLogs)
                    }
                }
                Spacer(modifier = Modifier.height(YatraSpacing.large))
            }
        }
    }

    val inspected = state.inspectedSeat
    if (inspected != null && activePlan != null) {
        ModalBottomSheet(
            onDismissRequest = onDismissInspector,
            containerColor = YatraSurface,
        ) {
            SeatInspectorSheetContent(
                seat = inspected,
                unassignedPassengers = activePlan.unassignedPassengers,
                canManageSeats = state.canManageSeats,
                canInspectPassengerDetails = state.canInspectPassengerDetails,
                canViewPayments = state.canViewPayments,
                isSubmitting = state.isSubmitting,
                onAssignSingle = { passenger -> onAssignSingleSeat(inspected.id, passenger) },
                onStartReassign = { onStartReassign(inspected.id) },
                onSetBlocked = { blocked, reason -> onSetSeatBlocked(inspected.id, blocked, reason) },
                onClose = onDismissInspector,
            )
        }
    }

    if (showBulkFamilyDialog && activePlan != null) {
        ModalBottomSheet(
            onDismissRequest = { showBulkFamilyDialog = false },
            containerColor = YatraSurface,
        ) {
            BulkFamilyAssignSheetContent(
                selectedSeatCount = state.selectedBulkSeatIds.size,
                unassignedPassengers = activePlan.unassignedPassengers,
                onConfirmFamily = { familyPassengers ->
                    showBulkFamilyDialog = false
                    onBulkAssignFamily(familyPassengers)
                },
                onClose = { showBulkFamilyDialog = false },
            )
        }
    }
}

@Composable
private fun BusSelectorRow(
    plans: List<BusSeatPlan>,
    selectedBusId: String,
    onSelectBus: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(YatraSpacing.small),
    ) {
        plans.forEach { plan ->
            val selected = plan.bus.id == selectedBusId
            OutlinedButton(
                onClick = { onSelectBus(plan.bus.id) },
                shape = RoundedCornerShape(YatraSpacing.cornerMedium),
                colors = if (selected) {
                    ButtonDefaults.outlinedButtonColors(
                        containerColor = Navy,
                        contentColor = YatraSurface,
                    )
                } else {
                    ButtonDefaults.outlinedButtonColors(
                        containerColor = YatraSurface,
                        contentColor = Navy,
                    )
                },
            ) {
                Text("${plan.bus.busNumber} (${plan.bus.layoutType.wireValue})")
            }
        }
    }
}

@Composable
private fun BusSummaryBanner(plan: BusSeatPlan) {
    val bookedCount = plan.seats.count {
        it.allocationStatus == SeatAllocationStatus.OCCUPIED ||
            it.allocationStatus == SeatAllocationStatus.RESERVED
    }
    val reservedCount = plan.seats.count { it.allocationStatus == SeatAllocationStatus.RESERVED }
    YatraInfoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${plan.bus.busName} • ${plan.bus.busNumber}",
                    style = MaterialTheme.typography.titleMedium,
                    color = Navy,
                )
                Text(
                    text = "${plan.bus.layoutType.displayLabel} • ${plan.bus.totalSeats} Seats",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            YatraStatusBadge(
                label = "$bookedCount/${plan.bus.totalSeats} Booked",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = Navy,
            )
        }
        if (reservedCount > 0) {
            Spacer(modifier = Modifier.height(YatraSpacing.small))
            Text(
                text = "$reservedCount seat(s) reserved with pending/partial dues (protected from auto-release).",
                style = MaterialTheme.typography.bodySmall,
                color = Warning,
            )
        }
    }
}

@Composable
private fun ReassignBanner(
    sourceSeat: BusSeat,
    onCancel: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(YatraSpacing.cornerMedium),
        color = WarningContainer,
    ) {
        Row(
            modifier = Modifier.padding(YatraSpacing.medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Reassigning ${sourceSeat.assignment?.passengerName ?: sourceSeat.seatLabel} from ${sourceSeat.seatLabel}. Tap an Available seat to move or an Occupied seat to swap.",
                style = MaterialTheme.typography.bodyMedium,
                color = Navy,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onCancel) {
                Text("Cancel")
            }
        }
    }
}

@Composable
private fun SeatLegendRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(YatraSpacing.medium),
    ) {
        LegendDot("Available", Success)
        LegendDot("Reserved", Warning)
        LegendDot("Occupied", SkyBlue)
        LegendDot("Blocked", Blocked)
        LegendDot("Selected", Orange)
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(color = color, shape = RoundedCornerShape(3.dp)),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CoachFloorplanCard(
    plan: BusSeatPlan,
    selectedSeatIds: Set<String>,
    highlightedSeatIds: Set<String>,
    onSeatTap: (BusSeat) -> Unit,
) {
    val rows = plan.seats.groupBy { it.rowNumber }.toSortedMap()
    val leftCols = plan.bus.layoutType.leftColumns

    YatraInfoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(YatraSpacing.cornerSmall),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    text = "Entrance Door",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = RoundedCornerShape(YatraSpacing.cornerSmall),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(
                    text = plan.bus.driverName?.let { "Driver • $it" } ?: "Driver Cabin",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = Navy,
                )
            }
        }

        Spacer(modifier = Modifier.height(YatraSpacing.medium))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(YatraSpacing.medium))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { (_, rowSeats) ->
                val sorted = rowSeats.sortedBy { it.seatColumn }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    sorted.forEachIndexed { index, seat ->
                        if (index == leftCols) {
                            Box(
                                modifier = Modifier.width(18.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "•",
                                    color = MaterialTheme.colorScheme.outline,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                        SeatTile(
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

@Composable
private fun SeatViewModeToggle(
    selectedMode: SeatViewMode,
    onSelectMode: (SeatViewMode) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(YatraSpacing.cornerMedium),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SeatViewMode.entries.forEach { mode ->
                val selected = mode == selectedMode
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelectMode(mode) }
                        .semantics { contentDescription = "Switch to ${mode.displayLabel}" },
                    shape = RoundedCornerShape(YatraSpacing.cornerSmall),
                    color = if (selected) Navy else Color.Transparent,
                ) {
                    Text(
                        text = mode.displayLabel,
                        modifier = Modifier.padding(vertical = 10.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) YatraSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SeatTile(
    seat: BusSeat,
    visualState: SeatVisualState,
    isSearchMatch: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = seatVisualPalette(visualState)

    val finalBorder = if (isSearchMatch) {
        BorderStroke(2.5.dp, Navy)
    } else {
        BorderStroke(if (visualState == SeatVisualState.SELECTED) 2.dp else 1.dp, palette.border)
    }

    val subLabel = when {
        seat.assignment != null -> seat.assignment.initials
        seat.allocationStatus == SeatAllocationStatus.BLOCKED -> "BLK"
        else -> "Free"
    }

    Surface(
        modifier = modifier
            .height(54.dp)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "Seat ${seat.seatLabel} ${visualState.displayLabel} ${seat.assignment?.passengerName.orEmpty()}"
            },
        shape = RoundedCornerShape(YatraSpacing.cornerSmall),
        color = palette.background,
        border = finalBorder,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = seat.seatLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = palette.foreground,
                maxLines = 1,
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SeatInspectorSheetContent(
    seat: BusSeat,
    unassignedPassengers: List<UnassignedPassenger>,
    canManageSeats: Boolean,
    canInspectPassengerDetails: Boolean,
    canViewPayments: Boolean,
    isSubmitting: Boolean,
    onAssignSingle: (UnassignedPassenger) -> Unit,
    onStartReassign: () -> Unit,
    onSetBlocked: (blocked: Boolean, reason: String?) -> Unit,
    onClose: () -> Unit,
) {
    var blockReason by rememberSaveable(seat.id) { mutableStateOf(seat.blockReason ?: "Staff Reserve") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = YatraSpacing.page, vertical = YatraSpacing.medium)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(YatraSpacing.medium),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                YatraProfileAvatar(
                    initials = seat.assignment?.initials ?: seat.seatLabel,
                    contentDescription = "Seat ${seat.seatLabel}",
                )
                Spacer(modifier = Modifier.width(YatraSpacing.medium))
                Column {
                    Text(
                        text = "Seat ${seat.seatLabel} • ${seat.position.displayLabel}",
                        style = MaterialTheme.typography.titleLarge,
                        color = Navy,
                    )
                    Text(
                        text = if (canInspectPassengerDetails) {
                            seat.assignment?.passengerName ?: seat.allocationStatus.displayLabel
                        } else {
                            seat.allocationStatus.displayLabel
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            YatraStatusBadge(
                label = seat.allocationStatus.displayLabel,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = Navy,
            )
        }

        val assignment = seat.assignment
        if (assignment != null && canInspectPassengerDetails) {
            YatraInfoCard {
                Text(
                    text = "Passenger & Family Details",
                    style = MaterialTheme.typography.titleMedium,
                    color = Navy,
                )
                Spacer(modifier = Modifier.height(YatraSpacing.xSmall))
                Text("Passenger: ${assignment.passengerName}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Family Group: ${assignment.familyName ?: "Individual"}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (canViewPayments) {
                    Text(
                        "Payment Status: ${assignment.paymentStatus.displayLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (assignment.paymentStatus.name == "PAID") Success else Warning,
                    )
                }
            }
        } else if (seat.allocationStatus == SeatAllocationStatus.BLOCKED) {
            YatraInfoCard {
                Text(
                    text = "Block Reason: ${seat.blockReason ?: "Staff Reserve"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Blocked,
                )
            }
        }

        if (canManageSeats) {
            when (seat.allocationStatus) {
                SeatAllocationStatus.AVAILABLE -> {
                    Text(
                        text = "Assign Passenger to ${seat.seatLabel}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Navy,
                    )
                    if (unassignedPassengers.isEmpty()) {
                        Text(
                            text = "No unassigned passengers available for this tour.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        unassignedPassengers.forEach { passenger ->
                            YatraInfoCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(passenger.passengerName, style = MaterialTheme.typography.titleMedium, color = Navy)
                                        Text(
                                            "${passenger.familyName ?: "Individual"} • ${passenger.paymentStatus.displayLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Button(
                                        onClick = { onAssignSingle(passenger) },
                                        enabled = !isSubmitting,
                                    ) {
                                        Text("Assign")
                                    }
                                }
                            }
                        }
                    }

                    YatraTextField(
                        value = blockReason,
                        onValueChange = { blockReason = it },
                        label = "Block reason (if blocking seat)",
                    )
                    YatraOutlinedButton(
                        text = "Block Seat ${seat.seatLabel}",
                        onClick = { onSetBlocked(true, blockReason) },
                    )
                }

                SeatAllocationStatus.RESERVED,
                SeatAllocationStatus.OCCUPIED,
                -> {
                    YatraPrimaryButton(
                        text = "Reassign or Swap Seat",
                        onClick = onStartReassign,
                        loading = isSubmitting,
                    )
                }

                SeatAllocationStatus.BLOCKED -> {
                    YatraPrimaryButton(
                        text = "Unblock Seat ${seat.seatLabel}",
                        onClick = { onSetBlocked(false, null) },
                        loading = isSubmitting,
                    )
                }
            }
        }

        TextButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.End),
        ) {
            Text("Close")
        }
        Spacer(modifier = Modifier.height(YatraSpacing.large))
    }
}

@Composable
private fun BulkFamilyAssignSheetContent(
    selectedSeatCount: Int,
    unassignedPassengers: List<UnassignedPassenger>,
    onConfirmFamily: (List<UnassignedPassenger>) -> Unit,
    onClose: () -> Unit,
) {
    val grouped = unassignedPassengers.groupBy { it.familyId ?: it.bookingId }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = YatraSpacing.page, vertical = YatraSpacing.medium)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(YatraSpacing.medium),
    ) {
        Text(
            text = "Bulk Assign Family ($selectedSeatCount seats selected)",
            style = MaterialTheme.typography.titleLarge,
            color = Navy,
        )
        if (grouped.isEmpty()) {
            YatraEmptyState(
                title = "No unassigned families",
                description = "All booked passengers already have seats assigned.",
            )
        } else {
            grouped.values.forEach { familyMembers ->
                val familyName = familyMembers.firstNotNullOfOrNull { it.familyName } ?: "Family Group"
                val canAssignExact = familyMembers.size == selectedSeatCount
                YatraInfoCard {
                    Text(familyName, style = MaterialTheme.typography.titleMedium, color = Navy)
                    Text(
                        "${familyMembers.size} unassigned passenger(s): ${familyMembers.joinToString { it.passengerName }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(YatraSpacing.small))
                    Button(
                        onClick = { onConfirmFamily(familyMembers) },
                        enabled = canAssignExact,
                    ) {
                        Text(
                            if (canAssignExact) {
                                "Assign $selectedSeatCount Seats to $familyName"
                            } else {
                                "Select ${familyMembers.size} seats first"
                            },
                        )
                    }
                }
            }
        }
        TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) {
            Text("Close")
        }
        Spacer(modifier = Modifier.height(YatraSpacing.large))
    }
}

@Composable
private fun AuditLogSection(logs: List<SeatAuditLogEntry>) {
    Text(
        text = "Seat Assignment & Swap Audit Trail",
        style = MaterialTheme.typography.titleMedium,
        color = Navy,
    )
    if (logs.isEmpty()) {
        YatraInfoCard {
            Text(
                text = "No seat reassignment audit events recorded yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        logs.take(10).forEach { entry ->
            YatraInfoCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = entry.action.displayLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = SkyBlue,
                    )
                    Text(
                        text = entry.createdAt,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(YatraSpacing.xSmall))
                Text(
                    text = entry.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Navy,
                )
            }
        }
    }
}
