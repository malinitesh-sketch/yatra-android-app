package com.yatra.app.tourselection.data

import com.yatra.app.auth.domain.model.AuthError
import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.auth.domain.validation.AuthValidators
import com.yatra.app.core.config.SupabaseConfig
import com.yatra.app.tourselection.domain.model.Tour
import com.yatra.app.tourselection.domain.model.TourMembership
import com.yatra.app.tourselection.domain.repository.TourMembershipRepository
import com.yatra.app.tourselection.domain.repository.UserTourData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class DefaultTourMembershipRepository(
    private val config: SupabaseConfig,
) : TourMembershipRepository {

    override suspend fun fetchUserToursAndMemberships(
        session: AuthSession,
    ): AuthResult<UserTourData> {
        if (session.isExpired()) {
            return AuthResult.Failure(AuthError.SessionExpired("Session expired. Please sign in again."))
        }
        if (!config.isConfigured) {
            return AuthResult.Failure(
                AuthError.BackendNotConfigured(
                    "Supabase is not configured. Tour memberships require an active backend connection.",
                ),
            )
        }
        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val query = "/rest/v1/tour_memberships?user_id=eq.${session.userId}" +
                    "&select=id,user_id,tour_id,role,status,assigned_permissions,can_record_payments,can_manage_seats,assigned_bus_number,joined_at,status_reason," +
                    "tours(id,name,description,start_location,destination,start_date,end_date,status,bus_count,passenger_count)"
                val url = URL("${config.url}$query")
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    setRequestProperty("apikey", config.anonKey)
                    setRequestProperty("Authorization", "Bearer ${session.accessToken}")
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code == 401) {
                    return@withContext AuthResult.Failure(
                        AuthError.SessionExpired("Your session has expired. Please sign in again."),
                    )
                }
                if (code !in 200..299) {
                    return@withContext AuthResult.Failure(
                        AuthError.Network("Unable to load tour memberships ($code)."),
                    )
                }

                val array = JSONArray(raw)
                val memberships = mutableListOf<TourMembership>()
                val toursById = mutableMapOf<String, Tour>()

                for (i in 0 until array.length()) {
                    val row = array.optJSONObject(i) ?: continue
                    val tourObj = row.optJSONObject("tours")
                    val tourId = row.optString("tour_id")
                    val tourName = tourObj?.optString("name").orEmpty().ifBlank { "YATRA Tour" }

                    if (tourObj != null && tourId.isNotBlank()) {
                        toursById[tourId] = TourMembershipParser.parseTour(
                            id = tourObj.optString("id").ifBlank { tourId },
                            name = tourName,
                            description = tourObj.optString("description"),
                            startLocation = tourObj.optString("start_location"),
                            destination = tourObj.optString("destination"),
                            startDate = tourObj.optString("start_date"),
                            endDate = tourObj.optString("end_date"),
                            rawStatus = tourObj.optString("status"),
                            busCount = tourObj.optInt("bus_count", 1),
                            passengerCount = tourObj.optInt("passenger_count", 0),
                        )
                    }

                    val permArray = row.optJSONArray("assigned_permissions")
                    val rawPermissions = buildList {
                        if (permArray != null) {
                            for (p in 0 until permArray.length()) {
                                add(permArray.optString(p))
                            }
                        }
                    }

                    val parsed = TourMembershipParser.parseMembership(
                        id = row.optString("id"),
                        userId = row.optString("user_id"),
                        tourId = tourId,
                        tourName = tourName,
                        rawRole = row.optString("role"),
                        rawStatus = row.optString("status"),
                        rawPermissions = rawPermissions,
                        canRecordPayments = row.optBoolean("can_record_payments", false),
                        canManageSeats = row.optBoolean("can_manage_seats", false),
                        assignedBusNumber = row.optString("assigned_bus_number").ifBlank { null },
                        joinedAt = row.optString("joined_at").ifBlank { null },
                        statusReason = row.optString("status_reason").ifBlank { null },
                    )
                    if (parsed != null) {
                        memberships.add(parsed)
                    }
                }

                AuthResult.Success(UserTourData(memberships = memberships, toursById = toursById))
            } catch (ex: IOException) {
                AuthResult.Failure(AuthError.Network(ex.message ?: "Unable to fetch tour memberships."))
            } finally {
                connection?.disconnect()
            }
        }
    }

    override suspend fun requestJoinByInviteCode(
        session: AuthSession,
        inviteCode: String,
    ): AuthResult<TourMembership> {
        val codeError = AuthValidators.validateInviteCode(inviteCode)
        if (codeError != null) {
            return AuthResult.Failure(AuthError.Validation(codeError))
        }
        if (session.isExpired()) {
            return AuthResult.Failure(AuthError.SessionExpired("Session expired. Please sign in again."))
        }
        if (!config.isConfigured) {
            return AuthResult.Failure(
                AuthError.BackendNotConfigured(
                    "Supabase is not configured. Joining a tour via invite code requires backend verification.",
                ),
            )
        }
        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val url = URL("${config.url}/rest/v1/rpc/join_tour_by_invite")
                val payload = JSONObject().put("invite_code", inviteCode.trim().uppercase())
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    doOutput = true
                    setRequestProperty("apikey", config.anonKey)
                    setRequestProperty("Authorization", "Bearer ${session.accessToken}")
                    setRequestProperty("Content-Type", "application/json")
                    outputStream.bufferedWriter().use { it.write(payload.toString()) }
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code == 401) {
                    return@withContext AuthResult.Failure(
                        AuthError.SessionExpired("Your session has expired. Please sign in again."),
                    )
                }
                if (code !in 200..299) {
                    return@withContext AuthResult.Failure(
                        AuthError.Unknown("Invite request could not be processed ($code)."),
                    )
                }
                val json = JSONObject(raw)
                val parsed = TourMembershipParser.parseMembership(
                    id = json.optString("id"),
                    userId = json.optString("user_id").ifBlank { session.userId },
                    tourId = json.optString("tour_id"),
                    tourName = json.optString("tour_name").ifBlank { "YATRA Tour" },
                    rawRole = json.optString("role"),
                    rawStatus = json.optString("status"),
                ) ?: return@withContext AuthResult.Failure(
                    AuthError.Unknown("Received invalid membership response from server."),
                )
                AuthResult.Success(parsed)
            } catch (ex: IOException) {
                AuthResult.Failure(AuthError.Network(ex.message ?: "Unable to submit invite code."))
            } finally {
                connection?.disconnect()
            }
        }
    }
}
