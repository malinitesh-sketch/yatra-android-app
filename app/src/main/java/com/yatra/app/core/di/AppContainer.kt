package com.yatra.app.core.di

import android.content.Context
import com.yatra.app.auth.data.DefaultAuthRepository
import com.yatra.app.auth.data.EncryptedSessionStorage
import com.yatra.app.auth.data.SupabaseAuthRemoteDataSource
import com.yatra.app.auth.domain.repository.AuthRepository
import com.yatra.app.core.config.SupabaseConfig
import com.yatra.app.familybooking.data.SupabaseFamilyBookingRepository
import com.yatra.app.familybooking.domain.repository.FamilyBookingRepository
import com.yatra.app.seatplanner.data.SupabaseSeatPlannerRepository
import com.yatra.app.seatplanner.domain.repository.SeatPlannerRepository
import com.yatra.app.tourselection.data.DefaultTourMembershipRepository
import com.yatra.app.tourselection.domain.repository.TourMembershipRepository

/**
 * Lightweight dependency container scoped to the Application lifecycle.
 */
class AppContainer(context: Context) {
    val supabaseConfig: SupabaseConfig = SupabaseConfig.fromBuildConfig()
    private val sessionStorage = EncryptedSessionStorage(context.applicationContext)
    private val authRemoteDataSource = SupabaseAuthRemoteDataSource(supabaseConfig)

    val authRepository: AuthRepository = DefaultAuthRepository(
        config = supabaseConfig,
        sessionStorage = sessionStorage,
        remoteDataSource = authRemoteDataSource,
    )

    val tourMembershipRepository: TourMembershipRepository = DefaultTourMembershipRepository(
        config = supabaseConfig,
    )

    val familyBookingRepository: FamilyBookingRepository = SupabaseFamilyBookingRepository(
        config = supabaseConfig,
    )

    val seatPlannerRepository: SeatPlannerRepository = SupabaseSeatPlannerRepository(
        config = supabaseConfig,
    )
}
