package com.yatra.app.familybooking.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yatra.app.familybooking.domain.model.FamilyBooking
import com.yatra.app.familybooking.domain.model.PaymentMethod
import com.yatra.app.ui.components.YatraEmptyState
import com.yatra.app.ui.components.YatraErrorView
import com.yatra.app.ui.components.YatraInfoCard
import com.yatra.app.ui.components.YatraLoadingView
import com.yatra.app.ui.components.YatraPrimaryButton
import com.yatra.app.ui.components.YatraStatusBadge
import com.yatra.app.ui.components.YatraTopBar
import com.yatra.app.ui.theme.Background
import com.yatra.app.ui.theme.BlockedContainer
import com.yatra.app.ui.theme.Navy
import com.yatra.app.ui.theme.SuccessContainer
import com.yatra.app.ui.theme.WarningContainer
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

@Composable
fun FamilyBookingListScreen(
    tourName: String,
    state: FamilyBookingUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSelectBooking: (String) -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = Background) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            YatraTopBar(title = "Family Bookings", onBack = onBack)
            Text(tourName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (state.isLoading) {
                YatraLoadingView("Loading family bookings...")
            } else if (state.errorMessage != null && state.bookings.isEmpty()) {
                YatraErrorView(state.errorMessage, onRetry)
            } else if (state.bookings.isEmpty()) {
                YatraInfoCard {
                    YatraEmptyState(
                        title = "No family bookings yet",
                        description = "Bookings for this tour will appear here when they are created.",
                    )
                }
            } else {
                state.errorMessage?.let { YatraErrorView(it, onRetry) }
                state.bookings.forEach { booking ->
                    BookingListCard(booking = booking, onClick = { onSelectBooking(booking.id) })
                }
            }
        }
    }
}

@Composable
private fun BookingListCard(
    booking: FamilyBooking,
    onClick: () -> Unit,
) {
    YatraInfoCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Open booking ${booking.bookingCode} for ${booking.familyName}" },
    ) {
        Text(
            text = "${booking.familyCode} • ${booking.familyName}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Navy,
        )
        Text("Booking ${booking.bookingCode} • ${booking.seatCount} seats")
        Text("Total ${formatInr(booking.totalAmount)}  •  Balance ${formatInr(booking.remainingBalance)}")
        StatusBadges(booking)
    }
}

@Composable
fun FamilyBookingDetailsScreen(
    state: FamilyBookingUiState,
    canRecordPayments: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRecordPayment: (String, String, PaymentMethod, String) -> Unit,
) {
    val booking = state.selectedBooking
    var showPaymentDialog by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.successMessage) {
        if (state.successMessage != null) showPaymentDialog = false
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Background) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            YatraTopBar(title = "Family Details", onBack = onBack)
            if (booking == null) {
                if (state.isLoading) YatraLoadingView("Loading booking details...")
                else YatraErrorView(state.errorMessage ?: "Select a family booking to view its details.", onRetry)
                return@Column
            }

            Text(
                text = "${booking.familyCode} • ${booking.familyName}",
                style = MaterialTheme.typography.headlineSmall,
                color = Navy,
            )
            Text("Booking ${booking.bookingCode} • ${booking.seatCount} seats")
            StatusBadges(booking)
            BreakdownCard(booking)
            PassengerCard(booking)
            PaymentHistoryCard(booking)

            state.successMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
            state.errorMessage?.let { YatraErrorView(it) }
            if (canRecordPayments) {
                YatraPrimaryButton(
                    text = "Record Cash Payment",
                    onClick = {
                        showPaymentDialog = true
                    },
                    enabled = booking.remainingBalance > BigDecimal.ZERO && !state.isRecordingPayment,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            state.isRecordingPayment.let { isSaving ->
                if (isSaving) Text("Saving payment...", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (showPaymentDialog && booking != null) {
        RecordPaymentDialog(
            remainingBalance = booking.remainingBalance,
            isSaving = state.isRecordingPayment,
            errorMessage = state.errorMessage,
            onDismiss = {
                showPaymentDialog = false
            },
            onSubmit = onRecordPayment,
        )
    }
}

@Composable
private fun StatusBadges(booking: FamilyBooking) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Payment status", style = MaterialTheme.typography.labelMedium)
            YatraStatusBadge(
                label = booking.paymentStatus.displayLabel,
                containerColor = when (booking.paymentStatus) {
                    com.yatra.app.familybooking.domain.model.BookingPaymentStatus.PAID -> SuccessContainer
                    com.yatra.app.familybooking.domain.model.BookingPaymentStatus.PARTIAL -> WarningContainer
                    com.yatra.app.familybooking.domain.model.BookingPaymentStatus.PENDING -> BlockedContainer
                },
                contentColor = Navy,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Seat allocation", style = MaterialTheme.typography.labelMedium)
            YatraStatusBadge(
                label = booking.seatAllocationStatus.displayLabel,
                containerColor = seatStatusColor(booking),
                contentColor = Navy,
            )
        }
    }
}

@Composable
private fun BreakdownCard(booking: FamilyBooking) {
    YatraInfoCard {
        Text("Receipt summary (INR)", style = MaterialTheme.typography.titleMedium, color = Navy)
        BreakdownLine("${booking.seatCount} seats × ${formatInr(booking.pricePerSeat)}", formatInr(booking.pricePerSeat.multiply(BigDecimal.valueOf(booking.seatCount.toLong()))))
        BreakdownLine("Approved extras", formatInr(booking.approvedExtras))
        BreakdownLine("Discount", "−${formatInr(booking.discountAmount)}")
        BreakdownLine("Total amount", formatInr(booking.totalAmount), emphasized = true)
        BreakdownLine("Paid", formatInr(booking.paidAmount))
        BreakdownLine("Remaining balance", formatInr(booking.remainingBalance), emphasized = true)
    }
}

@Composable
private fun PassengerCard(booking: FamilyBooking) {
    YatraInfoCard {
        Text("Passengers", style = MaterialTheme.typography.titleMedium, color = Navy)
        if (booking.passengers.isEmpty()) {
            Text("Passenger names are not available.")
        } else {
            booking.passengers.forEach { passenger ->
                Text(
                    text = listOfNotNull(passenger.name, passenger.seatLabel).joinToString(" • "),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun PaymentHistoryCard(booking: FamilyBooking) {
    YatraInfoCard {
        Text("Payment history", style = MaterialTheme.typography.titleMedium, color = Navy)
        if (booking.payments.isEmpty()) {
            Text("No payments recorded.")
        } else {
            booking.payments.forEach { payment ->
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatInr(payment.amount), fontWeight = FontWeight.SemiBold)
                        Text(payment.method.displayLabel)
                    }
                    Text(payment.paidAt, style = MaterialTheme.typography.bodySmall)
                    Text("Recorded by: ${payment.recordedBy}", style = MaterialTheme.typography.bodySmall)
                    payment.referenceNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
private fun BreakdownLine(
    label: String,
    value: String,
    emphasized: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal,
        )
        Text(
            value,
            modifier = Modifier.padding(start = 8.dp),
            fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun RecordPaymentDialog(
    remainingBalance: BigDecimal,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmit: (String, String, PaymentMethod, String) -> Unit,
) {
    var amount by rememberSaveable { mutableStateOf("") }
    var paidAt by rememberSaveable { mutableStateOf(FamilyBookingViewModel.todayDate()) }
    var referenceNote by rememberSaveable { mutableStateOf("") }
    var selectedMethod by rememberSaveable { mutableStateOf(PaymentMethod.CASH) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record manual payment") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Remaining balance: ${formatInr(remainingBalance)}")
                Text(
                    "Manual/offline entry only. Bank transfer and UPI are verification tags, not checkout options.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = paidAt,
                    onValueChange = { paidAt = it },
                    label = { Text("Payment date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Payment method", style = MaterialTheme.typography.labelLarge)
                PaymentMethod.entries.forEach { method ->
                    if (method == selectedMethod) {
                        Button(onClick = { selectedMethod = method }, modifier = Modifier.fillMaxWidth()) {
                            Text(method.displayLabel)
                        }
                    } else {
                        OutlinedButton(onClick = { selectedMethod = method }, modifier = Modifier.fillMaxWidth()) {
                            Text(method.displayLabel)
                        }
                    }
                }
                OutlinedTextField(
                    value = referenceNote,
                    onValueChange = { referenceNote = it.take(200) },
                    label = { Text("Receipt / reference note (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(amount, paidAt, selectedMethod, referenceNote) },
                enabled = !isSaving,
            ) {
                Text(if (isSaving) "Saving..." else "Record payment")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel") }
        },
    )
}

private fun seatStatusColor(booking: FamilyBooking): Color =
    when (booking.seatAllocationStatus) {
        com.yatra.app.familybooking.domain.model.SeatAllocationStatus.OCCUPIED -> SuccessContainer
        com.yatra.app.familybooking.domain.model.SeatAllocationStatus.RESERVED -> WarningContainer
        com.yatra.app.familybooking.domain.model.SeatAllocationStatus.AVAILABLE,
        com.yatra.app.familybooking.domain.model.SeatAllocationStatus.BLOCKED,
        -> BlockedContainer
    }

private fun formatInr(amount: BigDecimal): String =
    NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN")).format(amount)
