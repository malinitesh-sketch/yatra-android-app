package com.yatra.app.roles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UserRoleTest {
    @Test
    fun parsesAllFiveRolesSafely() {
        assertEquals(UserRole.SUPER_ADMIN, UserRole.fromWireValue("super_admin"))
        assertEquals(UserRole.SUPER_ADMIN, UserRole.fromWireValue("SUPER_ADMIN"))
        assertEquals(UserRole.TEAM_MEMBER, UserRole.fromWireValue("team_member"))
        assertEquals(UserRole.DRIVER, UserRole.fromWireValue("driver"))
        assertEquals(UserRole.PASSENGER, UserRole.fromWireValue("passenger"))
        assertEquals(UserRole.FAMILY_VIEWER, UserRole.fromWireValue("family_viewer"))
    }

    @Test
    fun returnsNullForUnknownOrBlankRoleValues() {
        assertNull(UserRole.fromWireValue(null))
        assertNull(UserRole.fromWireValue(""))
        assertNull(UserRole.fromWireValue("   "))
        assertNull(UserRole.fromWireValue("root_admin"))
    }
}
