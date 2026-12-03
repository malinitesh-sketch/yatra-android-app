package com.yatra.app.auth.data

import com.yatra.app.auth.domain.model.AccountStatus
import com.yatra.app.auth.domain.model.AuthError
import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.auth.domain.model.AuthState
import com.yatra.app.auth.domain.model.UserProfile
import com.yatra.app.auth.domain.model.VerificationFlow
import com.yatra.app.core.config.SupabaseConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultAuthRepositoryTest {
    private val unconfiguredConfig = SupabaseConfig(url = "", anonKey = "")
    private val configuredConfig = SupabaseConfig(
        url = "https://example.supabase.co",
        anonKey = "public-anon-key-placeholder",
    )

    private class FakeAuthRemoteDataSource : AuthRemoteDataSource {
        var signOutCalledWith: String? = null
        var lastSignInPhone: String? = null
        var lastSignUpFullName: String? = null
        var lastSignUpPhone: String? = null
        var signInResult: AuthResult<AuthenticatedPayload> =
            AuthResult.Failure(AuthError.Unknown("unused"))
        var signUpResult: AuthResult<AuthenticatedPayload> =
            AuthResult.Failure(AuthError.Unknown("unused"))
        var refreshResult: AuthResult<AuthenticatedPayload> =
            AuthResult.Failure(AuthError.SessionExpired("expired"))

        override suspend fun signInWithPassword(phoneE164: String, password: String): AuthResult<AuthenticatedPayload> {
            lastSignInPhone = phoneE164
            return signInResult
        }

        override suspend fun requestOtp(phoneE164: String, createUser: Boolean): AuthResult<Unit> =
            AuthResult.Failure(AuthError.Unknown("unused"))

        override suspend fun signUp(
            fullName: String,
            phoneE164: String,
            password: String,
            avatarUri: String?,
        ): AuthResult<AuthenticatedPayload> {
            lastSignUpFullName = fullName
            lastSignUpPhone = phoneE164
            return signUpResult
        }

        override suspend fun verifyOtp(
            phoneE164: String,
            otp: String,
            flow: VerificationFlow,
        ): AuthResult<AuthenticatedPayload> = AuthResult.Failure(AuthError.Unknown("unused"))

        override suspend fun requestPasswordReset(phoneE164: String): AuthResult<Unit> =
            AuthResult.Failure(AuthError.Unknown("unused"))

        override suspend fun updatePassword(accessToken: String, newPassword: String): AuthResult<Unit> =
            AuthResult.Failure(AuthError.Unknown("unused"))

        override suspend fun fetchUser(accessToken: String): AuthResult<UserProfile> =
            AuthResult.Failure(AuthError.Unknown("unused"))

        override suspend fun refreshSession(refreshToken: String): AuthResult<AuthenticatedPayload> =
            refreshResult

        override suspend fun signOut(accessToken: String) {
            signOutCalledWith = accessToken
        }
    }

    @Test
    fun unconfiguredBackendNeverSimulatesLoginOrOtpVerification() = runBlocking {
        val storage = InMemorySessionStorage()
        val repo = DefaultAuthRepository(unconfiguredConfig, storage, FakeAuthRemoteDataSource())

        val loginResult = repo.signInWithPassword("9825041230", "Secret123")
        val otpResult = repo.verifyOtp("9825041230", "123456", VerificationFlow.LOGIN_OTP)

        assertTrue(loginResult is AuthResult.Failure && loginResult.error is AuthError.BackendNotConfigured)
        assertTrue(otpResult is AuthResult.Failure && otpResult.error is AuthError.BackendNotConfigured)
    }

    @Test
    fun restoreSessionLoadsValidSessionAndClearsExpiredSession() = runBlocking {
        val storage = InMemorySessionStorage()
        val profile = UserProfile("u1", "Priya Shah", "+919825041230", accountStatus = AccountStatus.ACTIVE)
        val validSession = AuthSession("u1", "secret-access-token", "secret-refresh", expiresAtEpochMillis = 50_000L)
        storage.save(StoredSessionRecord(validSession, profile))

        val repo = DefaultAuthRepository(
            config = unconfiguredConfig,
            sessionStorage = storage,
            remoteDataSource = FakeAuthRemoteDataSource(),
            nowProvider = { 10_000L },
        )
        repo.restoreSession()
        assertTrue(repo.authState.value is AuthState.Authenticated)

        // Now advance time past expiration
        val expiredRepo = DefaultAuthRepository(
            config = unconfiguredConfig,
            sessionStorage = storage,
            remoteDataSource = FakeAuthRemoteDataSource(),
            nowProvider = { 60_000L },
        )
        expiredRepo.restoreSession()
        assertEquals(AuthState.Unauthenticated, expiredRepo.authState.value)
        assertNull(storage.load())
    }

    @Test
    fun restoreSessionKeepsRefreshTokenWhenRefreshFailsForNetwork() = runBlocking {
        val storage = InMemorySessionStorage()
        val record = StoredSessionRecord(
            AuthSession("u1", "expired-access", "refresh-token", expiresAtEpochMillis = 50_000L),
            UserProfile("u1", "Priya Shah", "+919825041230"),
        )
        storage.save(record)
        val remote = FakeAuthRemoteDataSource().apply {
            refreshResult = AuthResult.Failure(AuthError.Network("network unavailable"))
        }
        val repo = DefaultAuthRepository(
            config = configuredConfig,
            sessionStorage = storage,
            remoteDataSource = remote,
            nowProvider = { 60_000L },
        )

        repo.restoreSession()

        assertEquals(record, storage.load())
        assertTrue(repo.authState.value is AuthState.Error)
    }

    @Test
    fun restoreSessionClearsExpiredRefreshTokenWhenServerRejectsIt() = runBlocking {
        val storage = InMemorySessionStorage()
        storage.save(
            StoredSessionRecord(
                AuthSession("u1", "expired-access", "revoked-refresh", expiresAtEpochMillis = 50_000L),
                UserProfile("u1", "Priya Shah", "+919825041230"),
            ),
        )
        val repo = DefaultAuthRepository(
            config = configuredConfig,
            sessionStorage = storage,
            remoteDataSource = FakeAuthRemoteDataSource(),
            nowProvider = { 60_000L },
        )

        repo.restoreSession()

        assertNull(storage.load())
        assertEquals(AuthState.Unauthenticated, repo.authState.value)
    }

    @Test
    fun signOutClearsStorageAndTransitionsToUnauthenticated() = runBlocking {
        val storage = InMemorySessionStorage()
        val remote = FakeAuthRemoteDataSource()
        val profile = UserProfile("u1", "Priya Shah", "+919825041230")
        val validSession = AuthSession("u1", "secret-access-token", "secret-refresh", expiresAtEpochMillis = 50_000L)
        storage.save(StoredSessionRecord(validSession, profile))

        val repo = DefaultAuthRepository(
            config = configuredConfig,
            sessionStorage = storage,
            remoteDataSource = remote,
            nowProvider = { 10_000L },
        )
        repo.restoreSession()
        assertTrue(repo.authState.value is AuthState.Authenticated)

        repo.signOut()
        assertEquals(AuthState.Unauthenticated, repo.authState.value)
        assertNull(storage.load())
        assertEquals("secret-access-token", remote.signOutCalledWith)
    }

    @Test
    fun sessionToStringRedactsTokens() {
        val session = AuthSession("u1", "super-secret-jwt", "super-secret-refresh", 12345L)
        val text = session.toString()
        assertFalse(text.contains("super-secret-jwt"))
        assertFalse(text.contains("super-secret-refresh"))
    }

    @Test
    fun registerAuthenticatesDirectlyWithoutOtpWhenRemoteReturnsSession() = runBlocking {
        val storage = InMemorySessionStorage()
        val expectedProfile = UserProfile(
            id = "u-mali",
            fullName = "Nitesh Mali",
            phoneNumber = "+919638114523",
            accountStatus = AccountStatus.ACTIVE,
        )
        val expectedSession = AuthSession(
            userId = "u-mali",
            accessToken = "signup-access-token",
            refreshToken = "signup-refresh-token",
            expiresAtEpochMillis = 90_000L,
        )
        val remote = FakeAuthRemoteDataSource().apply {
            signUpResult = AuthResult.Success(AuthenticatedPayload(expectedSession, expectedProfile))
        }
        val repo = DefaultAuthRepository(
            config = configuredConfig,
            sessionStorage = storage,
            remoteDataSource = remote,
            nowProvider = { 10_000L },
        )

        val result = repo.register(
            fullName = "  Nitesh Mali  ",
            phoneNumber = "+91 9638114523",
            password = "Password123",
            avatarUri = null,
        )

        assertTrue(result is AuthResult.Success)
        assertEquals("Nitesh Mali", remote.lastSignUpFullName)
        assertEquals("+919638114523", remote.lastSignUpPhone)
        val state = repo.authState.value
        assertTrue(state is AuthState.Authenticated)
        assertEquals("+919638114523", (state as AuthState.Authenticated).profile.phoneNumber)
        assertEquals(expectedSession, storage.load()?.session)
    }

    @Test
    fun signInWithPasswordNormalizesPhoneAndAuthenticates() = runBlocking {
        val storage = InMemorySessionStorage()
        val expectedProfile = UserProfile(
            id = "u-mali",
            fullName = "Nitesh Mali",
            phoneNumber = "+919638114523",
            accountStatus = AccountStatus.ACTIVE,
        )
        val expectedSession = AuthSession(
            userId = "u-mali",
            accessToken = "login-access-token",
            refreshToken = "login-refresh-token",
            expiresAtEpochMillis = 90_000L,
        )
        val remote = FakeAuthRemoteDataSource().apply {
            signInResult = AuthResult.Success(AuthenticatedPayload(expectedSession, expectedProfile))
        }
        val repo = DefaultAuthRepository(
            config = configuredConfig,
            sessionStorage = storage,
            remoteDataSource = remote,
            nowProvider = { 10_000L },
        )

        val result = repo.signInWithPassword("9638114523", "Password123")

        assertTrue(result is AuthResult.Success)
        assertEquals("+919638114523", remote.lastSignInPhone)
        assertTrue(repo.authState.value is AuthState.Authenticated)
        assertEquals(expectedSession, storage.load()?.session)
    }
}
