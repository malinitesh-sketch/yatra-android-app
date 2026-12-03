package com.yatra.app.tourselection.domain

import com.yatra.app.tourselection.domain.model.MembershipStatus
import com.yatra.app.tourselection.domain.model.Tour
import com.yatra.app.tourselection.domain.model.TourMembership

sealed interface MembershipResolution {
    data object Loading : MembershipResolution
    data object NoMemberships : MembershipResolution
    data class PendingApproval(
        val pendingMemberships: List<TourMembership>,
    ) : MembershipResolution

    data class AccessRestricted(
        val restrictedMemberships: List<TourMembership>,
    ) : MembershipResolution

    data class RequiresTourSelection(
        val approvedMemberships: List<TourMembership>,
        val toursById: Map<String, Tour>,
        val pendingMemberships: List<TourMembership> = emptyList(),
    ) : MembershipResolution

    data class ActiveTourSelected(
        val activeMembership: TourMembership,
        val activeTour: Tour?,
        val approvedMemberships: List<TourMembership>,
        val toursById: Map<String, Tour>,
    ) : MembershipResolution

    data class Error(val message: String) : MembershipResolution
}

/**
 * Resolves post-authentication destination from the user's tour memberships.
 *
 * Rules:
 * - Only [MembershipStatus.APPROVED] memberships grant dashboard access.
 * - If approved memberships exist:
 *   - If [preferredTourId] matches an approved membership, activate it.
 *   - Else if exactly 1 approved membership exists, auto-select it.
 *   - Else (>1 approved memberships), require explicit tour selection.
 * - If no approved memberships exist:
 *   - If any [MembershipStatus.PENDING] membership exists -> [MembershipResolution.PendingApproval].
 *   - Else if only [MembershipStatus.SUSPENDED] / [MembershipStatus.REVOKED] exist -> [MembershipResolution.AccessRestricted].
 *   - Else -> [MembershipResolution.NoMemberships] (Join Tour flow).
 */
object MembershipResolver {
    fun resolve(
        memberships: List<TourMembership>,
        toursById: Map<String, Tour> = emptyMap(),
        preferredTourId: String? = null,
    ): MembershipResolution {
        if (memberships.isEmpty()) {
            return MembershipResolution.NoMemberships
        }

        val approved = memberships.filter { it.status == MembershipStatus.APPROVED }
        val pending = memberships.filter { it.status == MembershipStatus.PENDING }
        val restricted = memberships.filter {
            it.status == MembershipStatus.SUSPENDED || it.status == MembershipStatus.REVOKED
        }

        if (approved.isNotEmpty()) {
            val preferred = preferredTourId?.let { id ->
                approved.firstOrNull { it.tourId == id }
            }
            return when {
                preferred != null -> MembershipResolution.ActiveTourSelected(
                    activeMembership = preferred,
                    activeTour = toursById[preferred.tourId],
                    approvedMemberships = approved,
                    toursById = toursById,
                )
                approved.size == 1 -> {
                    val single = approved.first()
                    MembershipResolution.ActiveTourSelected(
                        activeMembership = single,
                        activeTour = toursById[single.tourId],
                        approvedMemberships = approved,
                        toursById = toursById,
                    )
                }
                else -> MembershipResolution.RequiresTourSelection(
                    approvedMemberships = approved,
                    toursById = toursById,
                    pendingMemberships = pending,
                )
            }
        }

        if (pending.isNotEmpty()) {
            return MembershipResolution.PendingApproval(pendingMemberships = pending)
        }

        if (restricted.isNotEmpty()) {
            return MembershipResolution.AccessRestricted(restrictedMemberships = restricted)
        }

        return MembershipResolution.NoMemberships
    }
}
