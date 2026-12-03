package com.yatra.app.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yatra.app.YatraRoute
import com.yatra.app.auth.domain.model.AuthState
import com.yatra.app.auth.domain.model.VerificationFlow
import com.yatra.app.auth.domain.repository.AuthRepository
import com.yatra.app.auth.presentation.ForgotPasswordScreen
import com.yatra.app.auth.presentation.ForgotPasswordViewModel
import com.yatra.app.auth.presentation.OtpVerificationScreen
import com.yatra.app.auth.presentation.OtpVerificationViewModel
import com.yatra.app.auth.presentation.RegisterScreen
import com.yatra.app.auth.presentation.RegisterViewModel
import com.yatra.app.auth.presentation.SessionViewModel
import com.yatra.app.core.di.AppContainer
import com.yatra.app.familybooking.domain.repository.FamilyBookingRepository
import com.yatra.app.familybooking.presentation.FamilyBookingDetailsScreen
import com.yatra.app.familybooking.presentation.FamilyBookingListScreen
import com.yatra.app.familybooking.presentation.FamilyBookingUiState
import com.yatra.app.familybooking.presentation.FamilyBookingViewModel
import com.yatra.app.permissions.PermissionEvaluator
import com.yatra.app.profile.presentation.UserProfileScreen
import com.yatra.app.roles.UserRole
import com.yatra.app.seatplanner.domain.repository.SeatPlannerRepository
import com.yatra.app.seatplanner.presentation.SeatPlannerScreen
import com.yatra.app.seatplanner.presentation.SeatPlannerUiState
import com.yatra.app.seatplanner.presentation.SeatPlannerViewModel
import com.yatra.app.tourselection.domain.MembershipResolution
import com.yatra.app.tourselection.domain.repository.TourMembershipRepository
import com.yatra.app.tourselection.presentation.AccessRestrictedScreen
import com.yatra.app.tourselection.presentation.JoinTourScreen
import com.yatra.app.tourselection.presentation.PendingApprovalScreen
import com.yatra.app.tourselection.presentation.TourSelectionScreen
import com.yatra.app.ui.auth.LoginViewModel
import com.yatra.app.ui.screens.LoginScreen
import com.yatra.app.ui.screens.WelcomeScreen
import com.yatra.app.ui.screens.YatraSplashScreen
import com.yatra.app.ui.screens.dashboards.AdminDashboardScreen
import com.yatra.app.ui.screens.dashboards.DriverDashboardScreen
import com.yatra.app.ui.screens.dashboards.FamilyDashboardScreen
import com.yatra.app.ui.screens.dashboards.PassengerDashboardScreen
import com.yatra.app.ui.screens.dashboards.TeamDashboardScreen

@Composable
fun YatraNavHost(
    route: YatraRoute,
    onNavigate: (YatraRoute) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val container = remember(context) { AppContainer(context) }
    YatraRootNavHost(
        route = route,
        onNavigate = onNavigate,
        authRepository = container.authRepository,
        membershipRepository = container.tourMembershipRepository,
        familyBookingRepository = container.familyBookingRepository,
        seatPlannerRepository = container.seatPlannerRepository,
    )
}

@Composable
fun YatraRootNavHost(
    route: YatraRoute,
    onNavigate: (YatraRoute) -> Unit,
    authRepository: AuthRepository,
    membershipRepository: TourMembershipRepository,
    familyBookingRepository: FamilyBookingRepository? = null,
    seatPlannerRepository: SeatPlannerRepository? = null,
) {
    val sessionViewModel: SessionViewModel = viewModel(
        factory = SessionViewModel.factory(authRepository, membershipRepository),
    )
    val loginViewModel: LoginViewModel = viewModel(
        factory = LoginViewModel.factory(authRepository),
    )
    val registerViewModel: RegisterViewModel = viewModel(
        factory = RegisterViewModel.factory(authRepository),
    )
    val otpViewModel: OtpVerificationViewModel = viewModel(
        factory = OtpVerificationViewModel.factory(authRepository),
    )
    val forgotPasswordViewModel: ForgotPasswordViewModel = viewModel(
        factory = ForgotPasswordViewModel.factory(authRepository),
    )
    val familyBookingViewModel: FamilyBookingViewModel? = familyBookingRepository?.let { repository ->
        viewModel(factory = FamilyBookingViewModel.factory(repository))
    }
    val seatPlannerViewModel: SeatPlannerViewModel? = seatPlannerRepository?.let { repository ->
        viewModel(factory = SeatPlannerViewModel.factory(repository))
    }

    val sessionState by sessionViewModel.uiState.collectAsStateWithLifecycle()
    var lastAuthorizedNonProfileRoute by rememberSaveable { mutableStateOf(YatraRoute.TourSelection) }

    val guardedRoute = NavigationGuard.resolveAuthorizedRoute(
        requestedRoute = route,
        authState = sessionState.authState,
        membershipResolution = sessionState.membershipResolution,
    )

    LaunchedEffect(guardedRoute, route) {
        if (guardedRoute != route) {
            onNavigate(guardedRoute)
        }
    }

    LaunchedEffect(sessionState.authState) {
        val req = sessionState.authState as? AuthState.RequiresVerification
        if (req != null) {
            otpViewModel.setContext(req.phoneNumber, req.flow)
            if (route != YatraRoute.OtpVerification) {
                onNavigate(YatraRoute.OtpVerification)
            }
        }
    }

    if (guardedRoute.isDashboardRoute ||
        guardedRoute == YatraRoute.TourSelection ||
        guardedRoute == YatraRoute.PendingApproval ||
        guardedRoute == YatraRoute.AccessRestricted ||
        guardedRoute == YatraRoute.JoinTour
    ) {
        lastAuthorizedNonProfileRoute = guardedRoute
    }

    val openOtpFor: (String, VerificationFlow) -> Unit = { phone, flow ->
        otpViewModel.setContext(phone, flow)
        onNavigate(YatraRoute.OtpVerification)
    }

    val authenticatedSession = (sessionState.authState as? AuthState.Authenticated)?.session
    val activeMembership = (sessionState.membershipResolution as? MembershipResolution.ActiveTourSelected)
        ?.activeMembership
    LaunchedEffect(guardedRoute, authenticatedSession?.userId, activeMembership?.id) {
        if (guardedRoute == YatraRoute.FamilyBookingList ||
            guardedRoute == YatraRoute.FamilyBookingDetails
        ) {
            if (authenticatedSession != null && activeMembership != null) {
                familyBookingViewModel?.loadBookings(authenticatedSession, activeMembership)
            }
        }
        if (guardedRoute == YatraRoute.BusSeatPlanner) {
            if (authenticatedSession != null && activeMembership != null) {
                seatPlannerViewModel?.loadPlans(authenticatedSession, activeMembership)
            }
        }
    }

    BackHandler(enabled = guardedRoute != YatraRoute.Splash && guardedRoute != YatraRoute.Welcome) {
        when (guardedRoute) {
            YatraRoute.Register,
            YatraRoute.OtpVerification,
            YatraRoute.ForgotPassword,
            -> onNavigate(YatraRoute.Login)

            YatraRoute.Login -> onNavigate(YatraRoute.Welcome)
            YatraRoute.UserProfile -> onNavigate(lastAuthorizedNonProfileRoute)
            YatraRoute.FamilyBookingDetails -> onNavigate(YatraRoute.FamilyBookingList)
            YatraRoute.FamilyBookingList,
            YatraRoute.BusSeatPlanner,
            -> onNavigate(
                NavigationGuard.defaultPostAuthDestination(sessionState.membershipResolution),
            )
            YatraRoute.JoinTour -> {
                val hasMemberships = sessionState.memberships.isNotEmpty()
                if (hasMemberships) {
                    onNavigate(NavigationGuard.defaultPostAuthDestination(sessionState.membershipResolution))
                }
            }
            else -> Unit
        }
    }

    when (guardedRoute) {
        YatraRoute.Splash -> YatraSplashScreen(
            onFinished = {
                val postSplash = when (val authState = sessionState.authState) {
                    is AuthState.Authenticated ->
                        NavigationGuard.defaultPostAuthDestination(sessionState.membershipResolution)
                    is AuthState.Error -> YatraRoute.Login
                    else -> YatraRoute.Welcome
                }
                onNavigate(postSplash)
            },
        )

        YatraRoute.Welcome -> WelcomeScreen(
            onGetStarted = { onNavigate(YatraRoute.Login) },
            onLogin = { onNavigate(YatraRoute.Login) },
        )

        YatraRoute.Login -> LoginScreen(
            onBack = { onNavigate(YatraRoute.Welcome) },
            onCreateAccount = { onNavigate(YatraRoute.Register) },
            onForgotPassword = { onNavigate(YatraRoute.ForgotPassword) },
            onNavigateToOtp = openOtpFor,
            sessionErrorMessage = (sessionState.authState as? AuthState.Error)?.message,
            loginViewModel = loginViewModel,
        )

        YatraRoute.Register -> RegisterScreen(
            viewModel = registerViewModel,
            onBack = { onNavigate(YatraRoute.Login) },
            onAlreadyHaveAccount = { onNavigate(YatraRoute.Login) },
            onRequiresOtp = openOtpFor,
        )

        YatraRoute.OtpVerification -> OtpVerificationScreen(
            viewModel = otpViewModel,
            onBack = { onNavigate(YatraRoute.Login) },
            onVerified = {
                onNavigate(NavigationGuard.defaultPostAuthDestination(sessionState.membershipResolution))
            },
        )

        YatraRoute.ForgotPassword -> ForgotPasswordScreen(
            viewModel = forgotPasswordViewModel,
            onBack = { onNavigate(YatraRoute.Login) },
            onResetComplete = {
                onNavigate(NavigationGuard.defaultPostAuthDestination(sessionState.membershipResolution))
            },
        )

        YatraRoute.TourSelection -> {
            val auth = sessionState.authState as? AuthState.Authenticated
            if (auth != null) {
                TourSelectionScreen(
                    userName = auth.profile.fullName,
                    resolution = sessionState.membershipResolution,
                    onSelectTour = { tourId ->
                        sessionViewModel.selectTour(tourId)
                    },
                    onJoinTour = { onNavigate(YatraRoute.JoinTour) },
                    onOpenProfile = { onNavigate(YatraRoute.UserProfile) },
                    onRetry = sessionViewModel::refreshMemberships,
                    onLogout = {
                        sessionViewModel.logout()
                        onNavigate(YatraRoute.Login)
                    },
                )
            }
        }

        YatraRoute.JoinTour -> {
            val auth = sessionState.authState as? AuthState.Authenticated
            if (auth != null) {
                JoinTourScreen(
                    userName = auth.profile.fullName,
                    isLoading = sessionState.isJoiningTour,
                    joinMessage = sessionState.joinMessage,
                    joinError = sessionState.joinError,
                    canGoBack = sessionState.memberships.isNotEmpty(),
                    onBack = {
                        sessionViewModel.clearJoinFeedback()
                        onNavigate(NavigationGuard.defaultPostAuthDestination(sessionState.membershipResolution))
                    },
                    onSubmitInviteCode = sessionViewModel::requestJoinByInviteCode,
                    onOpenProfile = { onNavigate(YatraRoute.UserProfile) },
                    onLogout = {
                        sessionViewModel.logout()
                        onNavigate(YatraRoute.Login)
                    },
                )
            }
        }

        YatraRoute.PendingApproval -> {
            val auth = sessionState.authState as? AuthState.Authenticated
            val pendingList = when (val res = sessionState.membershipResolution) {
                is MembershipResolution.PendingApproval -> res.pendingMemberships
                is MembershipResolution.RequiresTourSelection -> res.pendingMemberships
                else -> emptyList()
            }
            if (auth != null) {
                PendingApprovalScreen(
                    userName = auth.profile.fullName,
                    pendingMemberships = pendingList,
                    onRefreshStatus = sessionViewModel::refreshMemberships,
                    onJoinAnotherTour = { onNavigate(YatraRoute.JoinTour) },
                    onOpenProfile = { onNavigate(YatraRoute.UserProfile) },
                    onLogout = {
                        sessionViewModel.logout()
                        onNavigate(YatraRoute.Login)
                    },
                )
            }
        }

        YatraRoute.AccessRestricted -> {
            val auth = sessionState.authState as? AuthState.Authenticated
            val restrictedList =
                (sessionState.membershipResolution as? MembershipResolution.AccessRestricted)
                    ?.restrictedMemberships
                    .orEmpty()
            if (auth != null) {
                AccessRestrictedScreen(
                    userName = auth.profile.fullName,
                    restrictedMemberships = restrictedList,
                    onRefreshStatus = sessionViewModel::refreshMemberships,
                    onJoinAnotherTour = { onNavigate(YatraRoute.JoinTour) },
                    onOpenProfile = { onNavigate(YatraRoute.UserProfile) },
                    onLogout = {
                        sessionViewModel.logout()
                        onNavigate(YatraRoute.Login)
                    },
                )
            }
        }

        YatraRoute.UserProfile -> {
            val auth = sessionState.authState as? AuthState.Authenticated
            if (auth != null) {
                val activeTourId =
                    (sessionState.membershipResolution as? MembershipResolution.ActiveTourSelected)
                        ?.activeMembership
                        ?.tourId
                UserProfileScreen(
                    profile = auth.profile,
                    memberships = sessionState.memberships,
                    activeTourId = activeTourId,
                    onBack = { onNavigate(lastAuthorizedNonProfileRoute) },
                    onSwitchTour = {
                        sessionViewModel.clearActiveTourSelection()
                        onNavigate(YatraRoute.TourSelection)
                    },
                    onJoinTour = { onNavigate(YatraRoute.JoinTour) },
                    onLogout = {
                        sessionViewModel.logout()
                        onNavigate(YatraRoute.Login)
                    },
                )
            }
        }

        YatraRoute.AdminDashboard,
        YatraRoute.TeamDashboard,
        YatraRoute.DriverDashboard,
        YatraRoute.PassengerDashboard,
        YatraRoute.FamilyDashboard,
        -> {
            val auth = sessionState.authState as? AuthState.Authenticated
            val active = sessionState.membershipResolution as? MembershipResolution.ActiveTourSelected
            if (auth != null && active != null) {
                val hasMultipleTours = active.approvedMemberships.size > 1
                val onOpenProfile = { onNavigate(YatraRoute.UserProfile) }
                val onSwitchTour = {
                    sessionViewModel.clearActiveTourSelection()
                    onNavigate(YatraRoute.TourSelection)
                }
                val onLogout = {
                    sessionViewModel.logout()
                    onNavigate(YatraRoute.Login)
                }

                when (active.activeMembership.role) {
                    UserRole.SUPER_ADMIN -> AdminDashboardScreen(
                        profile = auth.profile,
                        membership = active.activeMembership,
                        activeTour = active.activeTour,
                        hasMultipleTours = hasMultipleTours,
                        onOpenProfile = onOpenProfile,
                        onSwitchTour = onSwitchTour,
                        onLogout = onLogout,
                        onOpenFamilyBookings = { onNavigate(YatraRoute.FamilyBookingList) },
                        onOpenSeatPlanner = { onNavigate(YatraRoute.BusSeatPlanner) },
                    )
                    UserRole.TEAM_MEMBER -> TeamDashboardScreen(
                        profile = auth.profile,
                        membership = active.activeMembership,
                        activeTour = active.activeTour,
                        assignedPermissions = sessionState.activePermissions,
                        hasMultipleTours = hasMultipleTours,
                        onOpenProfile = onOpenProfile,
                        onSwitchTour = onSwitchTour,
                        onLogout = onLogout,
                        onOpenFamilyBookings = { onNavigate(YatraRoute.FamilyBookingList) },
                        onOpenSeatPlanner = { onNavigate(YatraRoute.BusSeatPlanner) },
                    )
                    UserRole.DRIVER -> DriverDashboardScreen(
                        profile = auth.profile,
                        membership = active.activeMembership,
                        activeTour = active.activeTour,
                        hasMultipleTours = hasMultipleTours,
                        onOpenProfile = onOpenProfile,
                        onSwitchTour = onSwitchTour,
                        onLogout = onLogout,
                    )
                    UserRole.PASSENGER -> PassengerDashboardScreen(
                        profile = auth.profile,
                        membership = active.activeMembership,
                        activeTour = active.activeTour,
                        hasMultipleTours = hasMultipleTours,
                        onOpenProfile = onOpenProfile,
                        onSwitchTour = onSwitchTour,
                        onLogout = onLogout,
                    )
                    UserRole.FAMILY_VIEWER -> FamilyDashboardScreen(
                        profile = auth.profile,
                        membership = active.activeMembership,
                        activeTour = active.activeTour,
                        hasMultipleTours = hasMultipleTours,
                        onOpenProfile = onOpenProfile,
                        onSwitchTour = onSwitchTour,
                        onLogout = onLogout,
                    )
                }
            }
        }

        YatraRoute.FamilyBookingList -> {
                val auth = authenticatedSession
                val active = sessionState.membershipResolution as? MembershipResolution.ActiveTourSelected
                val viewModel = familyBookingViewModel
                if (auth != null && active != null && viewModel != null) {
                    val state by viewModel.uiState.collectAsStateWithLifecycle()
                    FamilyBookingListScreen(
                        tourName = active.activeTour?.name ?: active.activeMembership.tourName,
                        state = state,
                        onBack = {
                            onNavigate(NavigationGuard.defaultPostAuthDestination(sessionState.membershipResolution))
                        },
                        onRetry = { viewModel.refresh(auth, active.activeMembership) },
                        onSelectBooking = { id ->
                            viewModel.selectBooking(id)
                            onNavigate(YatraRoute.FamilyBookingDetails)
                        },
                    )
                } else {
                    FamilyBookingListScreen(
                        tourName = "Selected tour",
                        state = FamilyBookingUiState(errorMessage = "Family booking service is unavailable."),
                        onBack = { onNavigate(NavigationGuard.defaultPostAuthDestination(sessionState.membershipResolution)) },
                        onRetry = {},
                        onSelectBooking = {},
                    )
                }
            }

        YatraRoute.FamilyBookingDetails -> {
                val auth = authenticatedSession
                val active = sessionState.membershipResolution as? MembershipResolution.ActiveTourSelected
                val viewModel = familyBookingViewModel
                if (auth != null && active != null && viewModel != null) {
                    val state by viewModel.uiState.collectAsStateWithLifecycle()
                    val canRecord = PermissionEvaluator.canManagePayments(
                        active.activeMembership,
                        active.activeMembership.tourId,
                    )
                    FamilyBookingDetailsScreen(
                        state = state,
                        canRecordPayments = canRecord,
                        onBack = { onNavigate(YatraRoute.FamilyBookingList) },
                        onRetry = { viewModel.refreshSelectedBooking(auth, active.activeMembership) },
                        onRecordPayment = { amount, date, method, note ->
                            val booking = state.selectedBooking
                            if (booking != null) {
                                viewModel.recordPayment(
                                    session = auth,
                                    membership = active.activeMembership,
                                    booking = booking,
                                    amountInput = amount,
                                    paidAt = date,
                                    method = method,
                                    referenceNote = note,
                                )
                            }
                        },
                    )
                } else {
                    FamilyBookingDetailsScreen(
                        state = FamilyBookingUiState(errorMessage = "Family booking service is unavailable."),
                        canRecordPayments = false,
                        onBack = { onNavigate(YatraRoute.FamilyBookingList) },
                        onRetry = {},
                        onRecordPayment = { _, _, _, _ -> },
                    )
                }
            }

        YatraRoute.BusSeatPlanner -> {
            val auth = authenticatedSession
            val active = sessionState.membershipResolution as? MembershipResolution.ActiveTourSelected
            val viewModel = seatPlannerViewModel
            val tourTitle = active?.activeTour?.name ?: active?.activeMembership?.tourName ?: "Selected tour"
            if (auth != null && active != null && viewModel != null) {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                SeatPlannerScreen(
                    tourName = tourTitle,
                    state = state,
                    onBack = {
                        onNavigate(NavigationGuard.defaultPostAuthDestination(sessionState.membershipResolution))
                    },
                    onRetry = { viewModel.refresh(auth, active.activeMembership) },
                    onSelectBus = viewModel::selectBus,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onSeatTap = { seat -> viewModel.onSeatTapped(auth, active.activeMembership, seat) },
                    onDismissInspector = viewModel::dismissInspector,
                    onStartReassign = viewModel::startReassignMode,
                    onCancelReassign = viewModel::cancelReassignMode,
                    onToggleBulkMode = viewModel::toggleBulkSelectionMode,
                    onAssignSingleSeat = { seatId, passenger ->
                        viewModel.assignSingleSeat(auth, active.activeMembership, seatId, passenger)
                    },
                    onBulkAssignFamily = { passengers ->
                        viewModel.bulkAssignFamilySeats(auth, active.activeMembership, passengers)
                    },
                    onSetSeatBlocked = { seatId, blocked, reason ->
                        viewModel.setSeatBlocked(auth, active.activeMembership, seatId, blocked, reason)
                    },
                    onSetViewMode = viewModel::setViewMode,
                    onRotateCamera = viewModel::rotateCamera,
                    onZoomCamera = viewModel::zoomCamera,
                    onResetCamera = viewModel::resetCamera,
                    onLowMemoryDetected = viewModel::triggerLowMemoryFallback,
                    onDismissFallbackNotice = viewModel::dismissFallbackNotice,
                )
            } else {
                SeatPlannerScreen(
                    tourName = tourTitle,
                    state = SeatPlannerUiState(errorMessage = "2D bus seat planner service is unavailable."),
                    onBack = {
                        onNavigate(NavigationGuard.defaultPostAuthDestination(sessionState.membershipResolution))
                    },
                    onRetry = {},
                    onSelectBus = {},
                    onSearchQueryChange = {},
                    onSeatTap = {},
                    onDismissInspector = {},
                    onStartReassign = {},
                    onCancelReassign = {},
                    onToggleBulkMode = {},
                    onAssignSingleSeat = { _, _ -> },
                    onBulkAssignFamily = {},
                    onSetSeatBlocked = { _, _, _ -> },
                )
            }
        }
    }
}
