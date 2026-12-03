package com.yatra.app.seatplanner.data

import com.yatra.app.auth.domain.model.AuthError
import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.core.config.SupabaseConfig
import com.yatra.app.familybooking.domain.model.BookingPaymentStatus
import com.yatra.app.familybooking.domain.model.SeatAllocationStatus
import com.yatra.app.seatplanner.domain.SeatPlannerEngine
import com.yatra.app.seatplanner.domain.model.BusLayout
import com.yatra.app.seatplanner.domain.model.BusSeat
import com.yatra.app.seatplanner.domain.model.BusSeatPlan
import com.yatra.app.seatplanner.domain.model.SeatAssignment
import com.yatra.app.seatplanner.domain.model.SeatAuditAction
import com.yatra.app.seatplanner.domain.model.SeatAuditLogEntry
import com.yatra.app.seatplanner.domain.model.SeatLayoutType
import com.yatra.app.seatplanner.domain.model.UnassignedPassenger
import com.yatra.app.seatplanner.domain.repository.SeatPlannerRepository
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

class SupabaseSeatPlannerRepository(
    private val config: SupabaseConfig,
) : SeatPlannerRepository {

    override suspend fun fetchBusSeatPlans(
        session: AuthSession,
        tourId: String,
    ): AuthResult<List<BusSeatPlan>> {
        if (tourId.isBlank()) return AuthResult.Failure(AuthError.Validation("Select a tour first."))
        val busesResult = getArray(
            session,
            "/rest/v1/buses?tour_id=eq.${encode(tourId)}&select=id,tour_id,bus_number,bus_name,layout_type,total_seats,driver_name&order=bus_number.asc",
        )
        val busesJson = when (busesResult) {
            is AuthResult.Success -> busesResult.data
            is AuthResult.Failure -> return busesResult
            is AuthResult.RequiresVerification -> return busesResult
        }

        val seatsResult = getArray(
            session,
            "/rest/v1/seats?tour_id=eq.${encode(tourId)}&select=id,bus_id,tour_id,seat_label,row_number,seat_column,status,block_reason," +
                "seat_assignments(id,seat_id,booking_id,booking_passenger_id,passenger_name,family_id,family_name,payment_status)&order=row_number.asc,seat_column.asc",
        )
        val seatsJson = when (seatsResult) {
            is AuthResult.Success -> seatsResult.data
            is AuthResult.Failure -> return seatsResult
            is AuthResult.RequiresVerification -> return seatsResult
        }

        val unassignedResult = getArray(
            session,
            "/rest/v1/booking_passengers?tour_id=eq.${encode(tourId)}&select=id,booking_id,passenger_name,bookings(family_id,payment_status,families(family_name))",
        )
        val unassignedJson = when (unassignedResult) {
            is AuthResult.Success -> unassignedResult.data
            is AuthResult.Failure -> JSONArray()
            is AuthResult.RequiresVerification -> JSONArray()
        }

        val logsResult = getArray(
            session,
            "/rest/v1/audit_logs?tour_id=eq.${encode(tourId)}&entity_type=in.(seat_assignment,seat)&select=id,tour_id,entity_id,action,actor_id,old_data,new_data,created_at&order=created_at.desc&limit=25",
        )
        val logsJson = when (logsResult) {
            is AuthResult.Success -> logsResult.data
            is AuthResult.Failure -> JSONArray()
            is AuthResult.RequiresVerification -> JSONArray()
        }

        return try {
            val buses = parseBuses(busesJson)
            val assignedPassengerIds = mutableSetOf<String>()
            val seatsByBus = parseSeats(seatsJson, buses.associateBy { it.id }, assignedPassengerIds)
            val unassigned = parseUnassigned(unassignedJson, assignedPassengerIds)
            val logs = parseAuditLogs(logsJson, tourId)

            val plans = buses.map { bus ->
                val busSeats = seatsByBus[bus.id].orEmpty().ifEmpty { SeatPlannerEngine.generateSeats(bus) }
                BusSeatPlan(
                    bus = bus,
                    seats = busSeats,
                    unassignedPassengers = unassigned,
                    auditLogs = logs.filter { it.busId == bus.id || it.busId.isBlank() },
                )
            }
            AuthResult.Success(plans)
        } catch (ex: JSONException) {
            AuthResult.Failure(AuthError.Unknown("Invalid seat planner response from Supabase."))
        }
    }

    override suspend fun assignSeat(
        session: AuthSession,
        tourId: String,
        busId: String,
        seatId: String,
        bookingPassengerId: String,
    ): AuthResult<BusSeatPlan> {
        val body = JSONObject()
            .put("p_tour_id", tourId)
            .put("p_bus_id", busId)
            .put("p_target_seat_id", seatId)
            .put("p_booking_passenger_id", bookingPassengerId)
        return callRpcAndReload(session, tourId, busId, "/rest/v1/rpc/assign_or_reassign_seat", body)
    }

    override suspend fun bulkAssignFamilySeats(
        session: AuthSession,
        tourId: String,
        busId: String,
        seatIds: List<String>,
        bookingPassengerIds: List<String>,
    ): AuthResult<BusSeatPlan> {
        val body = JSONObject()
            .put("p_tour_id", tourId)
            .put("p_bus_id", busId)
            .put("p_seat_ids", JSONArray(seatIds))
            .put("p_booking_passenger_ids", JSONArray(bookingPassengerIds))
        return callRpcAndReload(session, tourId, busId, "/rest/v1/rpc/bulk_assign_family_seats", body)
    }

    override suspend fun reassignOrSwapSeat(
        session: AuthSession,
        tourId: String,
        busId: String,
        fromSeatId: String,
        toSeatId: String,
    ): AuthResult<BusSeatPlan> {
        val body = JSONObject()
            .put("p_tour_id", tourId)
            .put("p_bus_id", busId)
            .put("p_source_seat_id", fromSeatId)
            .put("p_target_seat_id", toSeatId)
        return callRpcAndReload(session, tourId, busId, "/rest/v1/rpc/assign_or_reassign_seat", body)
    }

    override suspend fun setSeatBlocked(
        session: AuthSession,
        tourId: String,
        busId: String,
        seatId: String,
        blocked: Boolean,
        reason: String?,
    ): AuthResult<BusSeatPlan> {
        val body = JSONObject()
            .put("p_tour_id", tourId)
            .put("p_bus_id", busId)
            .put("p_seat_id", seatId)
            .put("p_blocked", blocked)
            .put("p_reason", reason ?: JSONObject.NULL)
        return callRpcAndReload(session, tourId, busId, "/rest/v1/rpc/set_seat_blocked", body)
    }

    private suspend fun callRpcAndReload(
        session: AuthSession,
        tourId: String,
        busId: String,
        path: String,
        body: JSONObject,
    ): AuthResult<BusSeatPlan> {
        when (val rpc = request(session, "POST", path, body.toString())) {
            is AuthResult.Success -> Unit
            is AuthResult.Failure -> return rpc
            is AuthResult.RequiresVerification -> return rpc
        }
        return when (val plansResult = fetchBusSeatPlans(session, tourId)) {
            is AuthResult.Success -> {
                val matching = plansResult.data.firstOrNull { it.bus.id == busId }
                if (matching != null) {
                    AuthResult.Success(matching)
                } else {
                    AuthResult.Failure(AuthError.Unknown("Updated bus layout not found."))
                }
            }
            is AuthResult.Failure -> plansResult
            is AuthResult.RequiresVerification -> plansResult
        }
    }

    private fun parseBuses(array: JSONArray): List<BusLayout> {
        val result = mutableListOf<BusLayout>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            result.add(
                BusLayout(
                    id = obj.optString("id"),
                    tourId = obj.optString("tour_id"),
                    busNumber = obj.optString("bus_number").ifBlank { "BUS-${i + 1}" },
                    busName = obj.optString("bus_name").ifBlank { "Tour Coach" },
                    layoutType = SeatLayoutType.fromWireValue(obj.optString("layout_type")),
                    totalSeats = obj.optInt("total_seats", 56).coerceAtLeast(1),
                    driverName = obj.optString("driver_name").ifBlank { null },
                ),
            )
        }
        return result
    }

    private fun parseSeats(
        array: JSONArray,
        busesById: Map<String, BusLayout>,
        assignedPassengerIds: MutableSet<String>,
    ): Map<String, List<BusSeat>> {
        val grouped = mutableMapOf<String, MutableList<BusSeat>>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val busId = obj.optString("bus_id")
            val bus = busesById[busId] ?: continue
            val col = obj.optInt("seat_column", 0)
            val status = SeatAllocationStatus.fromWireValue(obj.optString("status"))
                ?: SeatAllocationStatus.AVAILABLE
            val assignArr = obj.optJSONArray("seat_assignments")
            val assignObj = assignArr?.optJSONObject(0)
            val assignment = if (assignObj != null) {
                val passengerId = assignObj.optString("booking_passenger_id")
                if (passengerId.isNotBlank()) assignedPassengerIds.add(passengerId)
                val payStatus = BookingPaymentStatus.fromWireValue(assignObj.optString("payment_status"))
                    ?: BookingPaymentStatus.PENDING
                SeatAssignment(
                    id = assignObj.optString("id"),
                    seatId = obj.optString("id"),
                    seatLabel = obj.optString("seat_label"),
                    bookingId = assignObj.optString("booking_id"),
                    bookingPassengerId = passengerId,
                    passengerName = assignObj.optString("passenger_name"),
                    familyId = assignObj.optString("family_id").ifBlank { null },
                    familyName = assignObj.optString("family_name").ifBlank { null },
                    paymentStatus = payStatus,
                )
            } else {
                null
            }
            val seat = BusSeat(
                id = obj.optString("id"),
                busId = busId,
                tourId = obj.optString("tour_id"),
                seatLabel = obj.optString("seat_label"),
                rowNumber = obj.optInt("row_number", 1),
                seatColumn = col,
                position = SeatPlannerEngine.positionFor(bus.layoutType, col),
                allocationStatus = status,
                blockReason = obj.optString("block_reason").ifBlank { null },
                assignment = assignment,
            )
            grouped.getOrPut(busId) { mutableListOf() }.add(seat)
        }
        return grouped
    }

    private fun parseUnassigned(
        array: JSONArray,
        assignedPassengerIds: Set<String>,
    ): List<UnassignedPassenger> {
        val result = mutableListOf<UnassignedPassenger>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val passengerId = obj.optString("id")
            if (passengerId in assignedPassengerIds) continue
            val bookingObj = obj.optJSONObject("bookings")
            val familyObj = bookingObj?.optJSONObject("families")
            val payStatus = BookingPaymentStatus.fromWireValue(bookingObj?.optString("payment_status"))
                ?: BookingPaymentStatus.PENDING
            result.add(
                UnassignedPassenger(
                    bookingPassengerId = passengerId,
                    bookingId = obj.optString("booking_id"),
                    passengerName = obj.optString("passenger_name").ifBlank { "Passenger" },
                    familyId = bookingObj?.optString("family_id")?.ifBlank { null },
                    familyName = familyObj?.optString("family_name")?.ifBlank { null },
                    paymentStatus = payStatus,
                ),
            )
        }
        return result
    }

    private fun parseAuditLogs(array: JSONArray, tourId: String): List<SeatAuditLogEntry> {
        val result = mutableListOf<SeatAuditLogEntry>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val newData = obj.optJSONObject("new_data")
            val oldData = obj.optJSONObject("old_data")
            val action = SeatAuditAction.fromWireValue(obj.optString("action"))
            val passengerName = newData?.optString("passenger_name")?.ifBlank { null }
                ?: oldData?.optString("passenger_name")?.ifBlank { null }
            val oldSeat = oldData?.optString("seat_label")?.ifBlank { null }
            val newSeat = newData?.optString("seat_label")?.ifBlank { null }
            val busId = newData?.optString("bus_id").orEmpty()
                .ifBlank { oldData?.optString("bus_id").orEmpty() }
            result.add(
                SeatAuditLogEntry(
                    id = obj.optString("id"),
                    tourId = tourId,
                    busId = busId,
                    action = action,
                    actorUserId = obj.optString("actor_id"),
                    summary = buildString {
                        append(action.displayLabel)
                        if (passengerName != null) append(" • $passengerName")
                        if (oldSeat != null && newSeat != null && oldSeat != newSeat) {
                            append(" ($oldSeat -> $newSeat)")
                        } else if (newSeat != null) {
                            append(" ($newSeat)")
                        }
                    },
                    oldSeatLabel = oldSeat,
                    newSeatLabel = newSeat,
                    passengerName = passengerName,
                    createdAt = obj.optString("created_at"),
                ),
            )
        }
        return result
    }

    private suspend fun getArray(session: AuthSession, path: String): AuthResult<JSONArray> =
        when (val res = request(session, "GET", path)) {
            is AuthResult.Success -> try {
                AuthResult.Success(JSONArray(res.data))
            } catch (ex: JSONException) {
                AuthResult.Failure(AuthError.Unknown("Unexpected JSON format from Supabase."))
            }
            is AuthResult.Failure -> res
            is AuthResult.RequiresVerification -> res
        }

    private suspend fun request(
        session: AuthSession,
        method: String,
        path: String,
        body: String? = null,
    ): AuthResult<String> {
        if (session.isExpired()) {
            return AuthResult.Failure(AuthError.SessionExpired("Your session has expired. Please sign in again."))
        }
        if (!config.isConfigured) {
            return AuthResult.Failure(
                AuthError.BackendNotConfigured(
                    "Supabase is not configured. Configure SUPABASE_URL and SUPABASE_ANON_KEY to enable live seat planning.",
                ),
            )
        }
        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val url = URL("${config.url}$path")
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    setRequestProperty("apikey", config.anonKey)
                    setRequestProperty("Authorization", "Bearer ${session.accessToken}")
                    setRequestProperty("Content-Type", "application/json")
                    if (body != null) {
                        doOutput = true
                        outputStream.bufferedWriter(StandardCharsets.UTF_8).use { it.write(body) }
                    }
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val raw = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
                when {
                    code in 200..299 -> AuthResult.Success(raw)
                    code == 401 -> AuthResult.Failure(AuthError.SessionExpired("Your session has expired. Please sign in again."))
                    code == 403 -> AuthResult.Failure(AuthError.AccountRestricted("You are not authorized to manage seats on this tour."))
                    else -> {
                        val msg = runCatching { JSONObject(raw).optString("message") }.getOrNull()
                            ?.takeIf { it.isNotBlank() }
                            ?: "Seat planner request failed ($code)."
                        AuthResult.Failure(AuthError.Unknown(msg))
                    }
                }
            } catch (ex: IOException) {
                AuthResult.Failure(AuthError.Network(ex.message ?: "Unable to connect to Supabase."))
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())
}
