package com.yatra.app

import com.yatra.app.roles.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YatraRouteTest {
    @Test
    fun foundationRoutesAreDefined() {
        assertEquals(YatraRoute.Welcome, YatraRoute.valueOf("Welcome"))
        assertEquals(YatraRoute.Login, YatraRoute.valueOf("Login"))
        assertEquals(YatraRoute.Register, YatraRoute.valueOf("Register"))
        assertEquals(YatraRoute.OtpVerification, YatraRoute.valueOf("OtpVerification"))
        assertEquals(YatraRoute.ForgotPassword, YatraRoute.valueOf("ForgotPassword"))
        assertEquals(YatraRoute.TourSelection, YatraRoute.valueOf("TourSelection"))
        assertEquals(YatraRoute.PendingApproval, YatraRoute.valueOf("PendingApproval"))
        assertEquals(YatraRoute.UserProfile, YatraRoute.valueOf("UserProfile"))
    }

    @Test
    fun roleDashboardMappingCoversAllFiveRoles() {
        assertEquals(YatraRoute.AdminDashboard, YatraRoute.dashboardForRole(UserRole.SUPER_ADMIN))
        assertEquals(YatraRoute.TeamDashboard, YatraRoute.dashboardForRole(UserRole.TEAM_MEMBER))
        assertEquals(YatraRoute.DriverDashboard, YatraRoute.dashboardForRole(UserRole.DRIVER))
        assertEquals(YatraRoute.PassengerDashboard, YatraRoute.dashboardForRole(UserRole.PASSENGER))
        assertEquals(YatraRoute.FamilyDashboard, YatraRoute.dashboardForRole(UserRole.FAMILY_VIEWER))
        assertTrue(YatraRoute.AdminDashboard.isProtectedRoute)
        assertTrue(YatraRoute.LiveTracking.isProtectedRoute)
        assertTrue(YatraRoute.PassengerLocationSharing.isProtectedRoute)
        assertFalse(YatraRoute.Login.isProtectedRoute)
    }
}
