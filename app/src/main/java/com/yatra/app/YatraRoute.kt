package com.yatra.app

import com.yatra.app.roles.UserRole

enum class YatraRoute {
    Splash,
    Welcome,
    Login,
    Register,
    OtpVerification,
    ForgotPassword,
    TourSelection,
    JoinTour,
    PendingApproval,
    AccessRestricted,
    UserProfile,
    AdminDashboard,
    TeamDashboard,
    DriverDashboard,
    PassengerDashboard,
    FamilyDashboard,
    FamilyBookingList,
    FamilyBookingDetails,
    BusSeatPlanner,
    LiveTracking,
    PassengerLocationSharing;

    val isProtectedRoute: Boolean
        get() = when (this) {
            Splash,
            Welcome,
            Login,
            Register,
            OtpVerification,
            ForgotPassword,
            -> false

            TourSelection,
            JoinTour,
            PendingApproval,
            AccessRestricted,
            UserProfile,
            AdminDashboard,
            TeamDashboard,
            DriverDashboard,
            PassengerDashboard,
            FamilyDashboard,
            FamilyBookingList,
            FamilyBookingDetails,
            BusSeatPlanner,
            LiveTracking,
            PassengerLocationSharing,
            -> true
        }

    val isDashboardRoute: Boolean
        get() = when (this) {
            AdminDashboard,
            TeamDashboard,
            DriverDashboard,
            PassengerDashboard,
            FamilyDashboard,
            -> true
            else -> false
        }

    companion object {
        fun dashboardForRole(role: UserRole): YatraRoute = when (role) {
            UserRole.SUPER_ADMIN -> AdminDashboard
            UserRole.TEAM_MEMBER -> TeamDashboard
            UserRole.DRIVER -> DriverDashboard
            UserRole.PASSENGER -> PassengerDashboard
            UserRole.FAMILY_VIEWER -> FamilyDashboard
        }
    }
}
