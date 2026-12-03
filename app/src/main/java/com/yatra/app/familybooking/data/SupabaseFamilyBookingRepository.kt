package com.yatra.app.familybooking.data

import com.yatra.app.auth.domain.model.AuthError
import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.core.config.SupabaseConfig
import com.yatra.app.familybooking.domain.FamilyBookingMath
import com.yatra.app.familybooking.domain.model.BookingPayment
import com.yatra.app.familybooking.domain.model.BookingPassenger
import com.yatra.app.familybooking.domain.model.BookingPaymentStatus
import com.yatra.app.familybooking.domain.model.FamilyBooking
import com.yatra.app.familybooking.domain.model.PaymentMethod
import com.yatra.app.familybooking.domain.model.RecordPaymentCommand
import com.yatra.app.familybooking.domain.model.SeatAllocationStatus
import com.yatra.app.familybooking.domain.repository.FamilyBookingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.math.BigDecimal

class SupabaseFamilyBookingRepository(
    private val config: SupabaseConfig,
) : FamilyBookingRepository {
    override suspend fun fetchBookings(
        session: AuthSession,
        tourId: String,
    ): AuthResult<List<FamilyBooking>> {
        if (tourId.isBlank()) return AuthResult.Failure(AuthError.Validation("Select a tour first."))
        val query = "/rest/v1/bookings?tour_id=eq.${encode(tourId)}&select=$bookingSelect&order=created_at.desc"
        return when (val response = request(session, "GET", query)) {
            is AuthResult.Success -> parseBookings(response.data)
            is AuthResult.Failure -> response
            is AuthResult.RequiresVerification -> response
        }
    }

    override suspend fun fetchBooking(
        session: AuthSession,
        bookingId: String,
        tourId: String,
    ): AuthResult<FamilyBooking> {
        if (bookingId.isBlank() || tourId.isBlank()) {
            return AuthResult.Failure(AuthError.Validation("The selected booking is invalid."))
        }
        val query = "/rest/v1/bookings?id=eq.${encode(bookingId)}" +
            "&tour_id=eq.${encode(tourId)}&select=$bookingSelect&limit=1"
        return when (val response = request(session, "GET", query)) {
            is AuthResult.Success -> {
                try {
                    val bookings = parseBookingArray(JSONArray(response.data))
                    bookings.firstOrNull()?.let { AuthResult.Success(it) }
                        ?: AuthResult.Failure(AuthError.AccountRestricted("This booking is unavailable for the selected tour."))
                } catch (exception: JSONException) {
                    AuthResult.Failure(AuthError.Unknown("The booking response from Supabase was invalid."))
                } catch (exception: NumberFormatException) {
                    AuthResult.Failure(AuthError.Unknown("The booking response contains an invalid amount."))
                } catch (exception: IllegalArgumentException) {
                    AuthResult.Failure(AuthError.Unknown("The booking response contains inconsistent financial data."))
                }
            }
            is AuthResult.Failure -> response
            is AuthResult.RequiresVerification -> response
        }
    }

    override suspend fun recordPayment(
        session: AuthSession,
        command: RecordPaymentCommand,
    ): AuthResult<FamilyBooking> {
        if (command.amount.signum() <= 0) {
            return AuthResult.Failure(AuthError.Validation("Payment amount must be greater than zero."))
        }
        if (command.bookingId.isBlank() || command.tourId.isBlank()) {
            return AuthResult.Failure(AuthError.Validation("The selected booking is invalid."))
        }
        val payload = JSONObject()
            .put("booking_id", command.bookingId)
            .put("tour_id", command.tourId)
            .put("amount", command.amount.setScale(2))
            .put("payment_method", command.method.name)
            .put("paid_at", command.paidAt)
            .put("recorded_by", session.userId)
            .put("reference_note", command.referenceNote?.takeIf(String::isNotBlank) ?: JSONObject.NULL)

        when (val response = request(session, "POST", "/rest/v1/payments", payload)) {
            is AuthResult.Success -> Unit
            is AuthResult.Failure -> return response
            is AuthResult.RequiresVerification -> return response
        }
        return fetchBooking(session, command.bookingId, command.tourId)
    }

    private suspend fun parseBookings(raw: String): AuthResult<List<FamilyBooking>> =
        try {
            AuthResult.Success(parseBookingArray(JSONArray(raw)))
        } catch (exception: JSONException) {
            AuthResult.Failure(AuthError.Unknown("The family booking response from Supabase was invalid."))
        } catch (exception: NumberFormatException) {
            AuthResult.Failure(AuthError.Unknown("The family booking response contains an invalid amount."))
        } catch (exception: IllegalArgumentException) {
            AuthResult.Failure(AuthError.Unknown("The family booking response contains inconsistent financial data."))
        }

    private fun parseBookingArray(array: JSONArray): List<FamilyBooking> =
        buildList {
            for (index in 0 until array.length()) {
                val row = array.optJSONObject(index) ?: continue
                add(parseBooking(row))
            }
        }

    private fun parseBooking(row: JSONObject): FamilyBooking {
        val family = row.optJSONObject("families") ?: JSONObject()
        val passengersJson = row.optJSONArray("booking_passengers") ?: JSONArray()
        val paymentsJson = row.optJSONArray("payments") ?: JSONArray()
        val passengers = buildList {
            for (index in 0 until passengersJson.length()) {
                val passenger = passengersJson.optJSONObject(index) ?: continue
                add(
                    BookingPassenger(
                        id = passenger.optString("id"),
                        passengerUserId = passenger.optNullableString("passenger_user_id"),
                        name = passenger.optString("passenger_name"),
                        seatLabel = passenger.optNullableString("seat_label"),
                    ),
                )
            }
        }
        val payments = buildList {
            for (index in 0 until paymentsJson.length()) {
                val payment = paymentsJson.optJSONObject(index) ?: continue
                add(
                    BookingPayment(
                        id = payment.optString("id"),
                        amount = payment.amount("amount"),
                        method = PaymentMethod.fromWireValue(payment.optString("payment_method"))
                            ?: throw JSONException("Invalid payment method"),
                        paidAt = payment.optString("paid_at"),
                        referenceNote = payment.optNullableString("reference_note"),
                        recordedBy = payment.optString("recorded_by"),
                    ),
                )
            }
        }
        val seatCount = row.optInt("seat_count")
        val pricePerSeat = row.amount("price_per_seat")
        val approvedExtras = row.amount("approved_extras")
        val discountAmount = row.amount("discount_amount")
        val paid = row.amount("paid_amount")
        val storedTotal = row.amount("total_amount")
        val storedBalance = row.amount("remaining_balance")
        val paymentStatus = BookingPaymentStatus.fromWireValue(row.optString("payment_status"))
            ?: throw JSONException("Invalid booking payment status")
        val seatAllocationStatus = SeatAllocationStatus.fromWireValue(row.optString("seat_allocation_status"))
            ?: throw JSONException("Invalid seat allocation status")
        val financials = FamilyBookingMath.calculate(
            seatCount = seatCount,
            pricePerSeat = pricePerSeat,
            approvedExtras = approvedExtras,
            discountAmount = discountAmount,
            paidAmount = paid,
        )
        if (financials.totalAmount != storedTotal ||
            financials.remainingBalance != storedBalance ||
            financials.paymentStatus != paymentStatus
        ) {
            throw JSONException("Inconsistent booking financial rollup")
        }
        return FamilyBooking(
            id = row.optString("id"),
            tourId = row.optString("tour_id"),
            familyCode = family.optString("family_code"),
            familyName = family.optString("family_name"),
            bookingCode = row.optString("booking_code"),
            seatCount = seatCount,
            pricePerSeat = pricePerSeat,
            approvedExtras = approvedExtras,
            discountAmount = discountAmount,
            totalAmount = financials.totalAmount,
            paidAmount = paid,
            remainingBalance = financials.remainingBalance,
            paymentStatus = financials.paymentStatus,
            seatAllocationStatus = seatAllocationStatus,
            passengers = passengers,
            payments = payments.sortedByDescending { it.paidAt },
        )
    }

    private suspend fun request(
        session: AuthSession,
        method: String,
        path: String,
        body: JSONObject? = null,
    ): AuthResult<String> {
        if (session.isExpired()) {
            return AuthResult.Failure(AuthError.SessionExpired("Your session has expired. Please sign in again."))
        }
        if (!config.isConfigured) {
            return AuthResult.Failure(
                AuthError.BackendNotConfigured("Supabase is not configured. Family bookings require a backend connection."),
            )
        }
        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL("${config.url}$path").openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    setRequestProperty("apikey", config.anonKey)
                    setRequestProperty("Authorization", "Bearer ${session.accessToken}")
                    setRequestProperty("Accept", "application/json")
                    if (body != null) {
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json")
                        setRequestProperty("Prefer", "return=minimal")
                        outputStream.bufferedWriter(StandardCharsets.UTF_8).use { it.write(body.toString()) }
                    }
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
                when {
                    code == HttpURLConnection.HTTP_UNAUTHORIZED ->
                        AuthResult.Failure(AuthError.SessionExpired("Your session has expired. Please sign in again."))
                    code == HttpURLConnection.HTTP_FORBIDDEN ->
                        AuthResult.Failure(AuthError.AccountRestricted("You are not authorized to manage this tour's bookings or payments."))
                    code !in 200..299 ->
                        AuthResult.Failure(AuthError.Unknown("Supabase rejected the booking request ($code)."))
                    else -> AuthResult.Success(response)
                }
            } catch (exception: IOException) {
                AuthResult.Failure(AuthError.Network(exception.message ?: "Unable to connect to Supabase."))
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun JSONObject.amount(key: String): BigDecimal =
        optString(key).toBigDecimalOrNull()
            ?: throw JSONException("Missing or invalid amount field: $key")

    private fun JSONObject.optNullableString(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf(String::isNotBlank)

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    private companion object {
        const val bookingSelect =
            "id,tour_id,booking_code,seat_count,price_per_seat,approved_extras,discount_amount," +
                "total_amount,paid_amount,remaining_balance,payment_status,seat_allocation_status," +
                "families(family_code,family_name)," +
                "booking_passengers(id,passenger_user_id,passenger_name,seat_label)," +
                "payments(id,amount,payment_method,paid_at,reference_note,recorded_by)"
    }
}
