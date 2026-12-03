package com.yatra.app.tourselection.domain.repository

import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.tourselection.domain.model.Tour
import com.yatra.app.tourselection.domain.model.TourMembership

data class UserTourData(
    val memberships: List<TourMembership>,
    val toursById: Map<String, Tour>,
)

interface TourMembershipRepository {
    suspend fun fetchUserToursAndMemberships(session: AuthSession): AuthResult<UserTourData>

    suspend fun requestJoinByInviteCode(
        session: AuthSession,
        inviteCode: String,
    ): AuthResult<TourMembership>
}
