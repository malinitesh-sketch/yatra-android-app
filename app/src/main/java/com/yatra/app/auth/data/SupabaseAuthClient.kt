package com.yatra.app.auth.data

import com.yatra.app.auth.domain.model.AccountStatus
import com.yatra.app.auth.domain.model.AuthError
import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.auth.domain.model.UserProfile
import com.yatra.app.auth.domain.model.VerificationFlow
import com.yatra.app.auth.domain.validation.AuthValidators
import com.yatra.app.core.config.SupabaseConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class AuthenticatedPayload(
    val session: AuthSession,
    val profile: UserProfile,
)

/**
 * Remote authentication gateway targeting Supabase GoTrue Auth REST endpoints.
 * Only executes network calls when [SupabaseConfig.isConfigured] is true.
 */
interface AuthRemoteDataSource {
    suspend fun signInWithPassword(phoneE164: String, password: String): AuthResult<AuthenticatedPayload>
    suspend fun requestOtp(phoneE164: String, createUser: Boolean): AuthResult<Unit>
    suspend fun signUp(
        fullName: String,
        phoneE164: String,
        password: String,
        avatarUri: String?,
    ): AuthResult<AuthenticatedPayload>

    suspend fun verifyOtp(
        phoneE164: String,
        otp: String,
        flow: VerificationFlow,
    ): AuthResult<AuthenticatedPayload>

    suspend fun requestPasswordReset(phoneE164: String): AuthResult<Unit>
    suspend fun updatePassword(accessToken: String, newPassword: String): AuthResult<Unit>
    suspend fun fetchUser(accessToken: String): AuthResult<UserProfile>
    suspend fun refreshSession(refreshToken: String): AuthResult<AuthenticatedPayload>
    suspend fun signOut(accessToken: String)
}

class SupabaseAuthRemoteDataSource(
    private val config: SupabaseConfig,
) : AuthRemoteDataSource {

    override suspend fun signInWithPassword(
        phoneE164: String,
        password: String,
    ): AuthResult<AuthenticatedPayload> {
        if (!config.isConfigured) return notConfigured()
        val canonicalPhone = AuthValidators.toE164IndianPhone(phoneE164) ?: phoneE164
        val aliasEmail = AuthValidators.toSupabaseAuthEmail(canonicalPhone)
            ?: return AuthResult.Failure(AuthError.Validation("Enter a valid 10-digit Indian mobile number."))
        val body = JSONObject()
            .put("email", aliasEmail)
            .put("password", password)
        return postForSession("/auth/v1/token?grant_type=password", body, canonicalPhone)
    }

    override suspend fun requestOtp(phoneE164: String, createUser: Boolean): AuthResult<Unit> {
        if (!config.isConfigured) return notConfigured()
        val body = JSONObject()
            .put("phone", phoneE164)
            .put("create_user", createUser)
        return postEmpty("/auth/v1/otp", body)
    }

    override suspend fun signUp(
        fullName: String,
        phoneE164: String,
        password: String,
        avatarUri: String?,
    ): AuthResult<AuthenticatedPayload> {
        if (!config.isConfigured) return notConfigured()
        val canonicalPhone = AuthValidators.toE164IndianPhone(phoneE164) ?: phoneE164
        val aliasEmail = AuthValidators.toSupabaseAuthEmail(canonicalPhone)
            ?: return AuthResult.Failure(AuthError.Validation("Enter a valid 10-digit Indian mobile number."))
        val metadata = JSONObject()
            .put("full_name", fullName)
            .put("phone_number", canonicalPhone)
            .put("phone", canonicalPhone)
        if (!avatarUri.isNullOrBlank()) {
            metadata.put("avatar_url", avatarUri)
        }
        val body = JSONObject()
            .put("email", aliasEmail)
            .put("password", password)
            .put("data", metadata)
        return when (val response = executeJsonRequest("POST", "/auth/v1/signup", body)) {
            is HttpResult.Success -> {
                parseAuthenticatedSession(
                    json = response.json,
                    fallbackPhone = canonicalPhone,
                    requireVerifiedSessionMessage = "Account created, but email confirmation is enabled on the server. Disable 'Confirm email' in Supabase Auth settings for instant registration without OTP.",
                )
            }
            is HttpResult.Failure -> AuthResult.Failure(mapHttpError(response.code, response.message, canonicalPhone))
        }
    }

    override suspend fun verifyOtp(
        phoneE164: String,
        otp: String,
        flow: VerificationFlow,
    ): AuthResult<AuthenticatedPayload> {
        if (!config.isConfigured) return notConfigured()
        val body = JSONObject()
            .put("phone", phoneE164)
            .put("token", otp)
            .put("type", "sms")
        return postForSession("/auth/v1/verify", body, phoneE164)
    }

    override suspend fun requestPasswordReset(phoneE164: String): AuthResult<Unit> {
        if (!config.isConfigured) return notConfigured()
        // Supabase phone password recovery sends an SMS OTP to verify ownership before password update.
        val body = JSONObject()
            .put("phone", phoneE164)
            .put("create_user", false)
        return postEmpty("/auth/v1/otp", body)
    }

    override suspend fun updatePassword(accessToken: String, newPassword: String): AuthResult<Unit> {
        if (!config.isConfigured) return notConfigured()
        val body = JSONObject().put("password", newPassword)
        return when (val response = executeJsonRequest("PUT", "/auth/v1/user", body, accessToken)) {
            is HttpResult.Success -> AuthResult.Success(Unit)
            is HttpResult.Failure -> AuthResult.Failure(mapHttpError(response.code, response.message))
        }
    }

    override suspend fun fetchUser(accessToken: String): AuthResult<UserProfile> {
        if (!config.isConfigured) return notConfigured()
        return when (val response = executeJsonRequest("GET", "/auth/v1/user", null, accessToken)) {
            is HttpResult.Success -> {
                val userJson = response.json
                AuthResult.Success(parseUserProfile(userJson, fallbackPhone = ""))
            }
            is HttpResult.Failure -> AuthResult.Failure(mapHttpError(response.code, response.message))
        }
    }

    override suspend fun refreshSession(refreshToken: String): AuthResult<AuthenticatedPayload> {
        if (!config.isConfigured) return notConfigured()
        val body = JSONObject().put("refresh_token", refreshToken)
        return postForSession("/auth/v1/token?grant_type=refresh_token", body, "")
    }

    override suspend fun signOut(accessToken: String) {
        if (!config.isConfigured || accessToken.isBlank()) return
        executeJsonRequest("POST", "/auth/v1/logout", JSONObject(), accessToken)
    }

    private suspend fun postForSession(
        path: String,
        body: JSONObject,
        fallbackPhone: String,
    ): AuthResult<AuthenticatedPayload> {
        return when (val response = executeJsonRequest("POST", path, body)) {
            is HttpResult.Success -> parseAuthenticatedSession(response.json, fallbackPhone)
            is HttpResult.Failure -> AuthResult.Failure(mapHttpError(response.code, response.message, fallbackPhone))
        }
    }

    private fun parseAuthenticatedSession(
        json: JSONObject,
        fallbackPhone: String,
        requireVerifiedSessionMessage: String? = null,
    ): AuthResult<AuthenticatedPayload> {
        val sessionObj = json.optJSONObject("session") ?: json
        val accessToken = sessionObj.optString("access_token")
        if (accessToken.isBlank()) {
            if (requireVerifiedSessionMessage != null && json.has("id")) {
                return AuthResult.Failure(AuthError.UserNotVerified(fallbackPhone, requireVerifiedSessionMessage))
            }
            return AuthResult.Failure(AuthError.Unknown("Authentication response missing session token."))
        }
        val refreshToken = sessionObj.optString("refresh_token").ifBlank { null }
        val expiresInSeconds = sessionObj.optLong("expires_in", 3600L)
        val userObj = json.optJSONObject("user") ?: sessionObj.optJSONObject("user") ?: JSONObject()
        val profile = parseUserProfile(userObj, fallbackPhone, activeSessionIssued = true)
        val session = AuthSession(
            userId = profile.id,
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresAtEpochMillis = System.currentTimeMillis() + expiresInSeconds * 1000L,
        )
        return AuthResult.Success(AuthenticatedPayload(session = session, profile = profile))
    }

    private suspend fun postEmpty(path: String, body: JSONObject): AuthResult<Unit> {
        return when (val response = executeJsonRequest("POST", path, body)) {
            is HttpResult.Success -> AuthResult.Success(Unit)
            is HttpResult.Failure -> AuthResult.Failure(mapHttpError(response.code, response.message))
        }
    }

    private fun parseUserProfile(
        userObj: JSONObject,
        fallbackPhone: String,
        activeSessionIssued: Boolean = false,
    ): UserProfile {
        val metadata = userObj.optJSONObject("user_metadata") ?: JSONObject()
        val userId = userObj.optString("id").ifBlank { "unknown" }
        val aliasPhone = AuthValidators.extractPhoneFromAliasEmail(userObj.optString("email"))
        val phone = metadata.optString("phone_number")
            .ifBlank { metadata.optString("phone") }
            .ifBlank { userObj.optString("phone") }
            .ifBlank { aliasPhone.orEmpty() }
            .ifBlank { fallbackPhone }
        val fullName = metadata.optString("full_name").ifBlank { phone.ifBlank { "YATRA Member" } }
        val avatar = metadata.optString("avatar_url").ifBlank { null }
        val isVerified = activeSessionIssued ||
            userObj.optString("phone_confirmed_at").isNotBlank() ||
            userObj.optString("email_confirmed_at").isNotBlank() ||
            userObj.optString("confirmed_at").isNotBlank()
        val status = if (isVerified) AccountStatus.ACTIVE else AccountStatus.UNVERIFIED
        return UserProfile(
            id = userId,
            fullName = fullName,
            phoneNumber = phone,
            avatarUrl = avatar,
            accountStatus = status,
        )
    }

    private suspend fun executeJsonRequest(
        method: String,
        path: String,
        body: JSONObject?,
        bearerToken: String? = null,
    ): HttpResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL("${config.url}$path")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("apikey", config.anonKey)
                setRequestProperty("Content-Type", "application/json")
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
                if (body != null && method != "GET") {
                    doOutput = true
                    outputStream.bufferedWriter().use { it.write(body.toString()) }
                }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = if (raw.isNotBlank()) runCatching { JSONObject(raw) }.getOrElse { JSONObject() } else JSONObject()
            if (code in 200..299) {
                HttpResult.Success(json)
            } else {
                val msg = json.optString("msg")
                    .ifBlank { json.optString("error_description") }
                    .ifBlank { json.optString("message") }
                    .ifBlank { "Authentication request failed ($code)." }
                HttpResult.Failure(code, msg)
            }
        } catch (ex: IOException) {
            HttpResult.Failure(-1, ex.message ?: "Unable to reach authentication server.")
        } finally {
            connection?.disconnect()
        }
    }

    private fun mapHttpError(code: Int, message: String, phone: String = ""): AuthError {
        val lower = message.lowercase()
        return when {
            code == -1 -> AuthError.Network(message)
            code == 401 -> AuthError.SessionExpired("Your session has expired. Please sign in again.")
            lower.contains("not confirmed") || lower.contains("unverified") ->
                AuthError.UserNotVerified(
                    phone,
                    "Account is pending confirmation in Supabase Auth. Confirm the user or disable 'Confirm email' in Supabase settings.",
                )
            lower.contains("otp") || lower.contains("token has expired") || lower.contains("invalid token") ->
                AuthError.InvalidOtp(message)
            lower.contains("already registered") || lower.contains("already exists") ->
                AuthError.Unknown("An account with this mobile number is already registered. Please log in instead.")
            lower.contains("invalid login") || lower.contains("invalid credentials") ->
                AuthError.InvalidCredentials("Invalid mobile number or password.")
            else -> AuthError.Unknown(message)
        }
    }

    private fun notConfigured(): AuthResult.Failure = AuthResult.Failure(
        AuthError.BackendNotConfigured(
            "Supabase authentication is not configured. Add SUPABASE_URL and SUPABASE_ANON_KEY to local.properties.",
        ),
    )

    private sealed interface HttpResult {
        data class Success(val json: JSONObject) : HttpResult
        data class Failure(val code: Int, val message: String) : HttpResult
    }
}
