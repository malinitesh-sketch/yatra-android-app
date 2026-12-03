package com.yatra.app.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yatra.app.YatraRoute
import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.auth.domain.model.AuthState
import com.yatra.app.auth.domain.model.UserProfile
import com.yatra.app.auth.domain.model.VerificationFlow
import com.yatra.app.auth.domain.repository.AuthRepository
import com.yatra.app.roles.UserRole
import com.yatra.app.tourselection.domain.model.MembershipStatus
import com.yatra.app.tourselection.domain.model.Tour
import com.yatra.app.tourselection.domain.model.TourMembership
import com.yatra.app.tourselection.domain.repository.TourMembershipRepository
import com.yatra.app.tourselection.domain.repository.UserTourData
import com.yatra.app.ui.theme.YatraTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class YatraNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun getStartedNavigatesToLogin() {
        var route by mutableStateOf(YatraRoute.Welcome)
        composeRule.setContent {
            YatraTheme {
                YatraNavHost(route = route, onNavigate = { route = it })
            }
        }

        composeRule.onNodeWithText("Get Started").performClick()
        composeRule.onNodeWithText("Welcome back").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(YatraRoute.Login, route) }
    }

    @Test
    fun splashAutomaticallyOpensWelcome() {
        var route by mutableStateOf(YatraRoute.Splash)
        composeRule.setContent {
            YatraTheme {
                YatraNavHost(route = route, onNavigate = { route = it })
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            route == YatraRoute.Welcome
        }
        composeRule.onNodeWithText("Get Started").assertIsDisplayed()
    }

    @Test
    fun passengerCannotOpenAdminDashboardAndIsRoutedToPassengerDashboard() {
        val session = AuthSession("u1", "tok", "ref", System.currentTimeMillis() + 3_600_000L)
        val profile = UserProfile("u1", "Meera Patel", "+919825041230")
        val fakeAuth = FakeAuthRepository(AuthState.Authenticated(session, profile))
        val membership = TourMembership(
            id = "m1",
            userId = "u1",
            tourId = "t1",
            tourName = "Saurashtra Yatra",
            role = UserRole.PASSENGER,
            status = MembershipStatus.APPROVED,
        )
        val fakeTours = FakeMembershipRepository(
            UserTourData(
                memberships = listOf(membership),
                toursById = mapOf(
                    "t1" to Tour(
                        id = "t1",
                        name = "Saurashtra Yatra",
                        description = "3-day tour",
                        startLocation = "Karjan",
                        destination = "Bagdana",
                        startDate = "14 Dec",
                        endDate = "16 Dec",
                    ),
                ),
            ),
        )

        var route by mutableStateOf(YatraRoute.AdminDashboard)
        composeRule.setContent {
            YatraTheme {
                YatraRootNavHost(
                    route = route,
                    onNavigate = { route = it },
                    authRepository = fakeAuth,
                    membershipRepository = fakeTours,
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            route == YatraRoute.PassengerDashboard
        }
        composeRule.onNodeWithText("YATRA • Passenger Dashboard").assertIsDisplayed()
    }

    private class FakeAuthRepository(initial: AuthState) : AuthRepository {
        private val state = MutableStateFlow(initial)
        override val authState: StateFlow<AuthState> = state
        override val isBackendConfigured: Boolean = false
        override suspend fun restoreSession() = Unit
        override suspend fun signInWithPassword(phoneNumber: String, password: String): AuthResult<AuthSession> =
            throw UnsupportedOperationException()
        override suspend fun requestLoginOtp(phoneNumber: String): AuthResult<Unit> =
            throw UnsupportedOperationException()
        override suspend fun register(fullName: String, phoneNumber: String, password: String, avatarUri: String?): AuthResult<Unit> =
            throw UnsupportedOperationException()
        override suspend fun verifyOtp(phoneNumber: String, otp: String, flow: VerificationFlow): AuthResult<AuthSession> =
            throw UnsupportedOperationException()
        override suspend fun resendOtp(phoneNumber: String, flow: VerificationFlow): AuthResult<Unit> =
            throw UnsupportedOperationException()
        override suspend fun requestPasswordReset(phoneNumber: String): AuthResult<Unit> =
            throw UnsupportedOperationException()
        override suspend fun completePasswordReset(phoneNumber: String, otp: String, newPassword: String): AuthResult<Unit> =
            throw UnsupportedOperationException()
        override suspend fun refreshUserProfile(): AuthResult<UserProfile> =
            throw UnsupportedOperationException()
        override suspend fun signOut() {
            state.value = AuthState.Unauthenticated
        }
        override suspend fun handleSessionExpired(reason: String) {
            state.value = AuthState.Error(reason)
        }
    }

    private class FakeMembershipRepository(private val data: UserTourData) : TourMembershipRepository {
        override suspend fun fetchUserToursAndMemberships(session: AuthSession): AuthResult<UserTourData> =
            AuthResult.Success(data)
        override suspend fun requestJoinByInviteCode(session: AuthSession, inviteCode: String): AuthResult<TourMembership> =
            throw UnsupportedOperationException()
    }
}
