package com.yatra.app.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yatra.app.auth.domain.model.AuthError
import com.yatra.app.auth.domain.model.AuthResult
import com.yatra.app.auth.domain.model.AuthSession
import com.yatra.app.auth.domain.model.AuthState
import com.yatra.app.auth.domain.repository.AuthRepository
import com.yatra.app.permissions.Permission
import com.yatra.app.permissions.PermissionEvaluator
import com.yatra.app.tourselection.domain.MembershipResolution
import com.yatra.app.tourselection.domain.MembershipResolver
import com.yatra.app.tourselection.domain.model.Tour
import com.yatra.app.tourselection.domain.model.TourMembership
import com.yatra.app.tourselection.domain.repository.TourMembershipRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class YatraSessionUiState(
    val authState: AuthState = AuthState.Loading,
    val isBackendConfigured: Boolean = false,
    val memberships: List<TourMembership> = emptyList(),
    val toursById: Map<String, Tour> = emptyMap(),
    val membershipResolution: MembershipResolution = MembershipResolution.Loading,
    val activePermissions: Set<Permission> = emptySet(),
    val joinMessage: String? = null,
    val joinError: String? = null,
    val isJoiningTour: Boolean = false,
)

class SessionViewModel(
    private val authRepository: AuthRepository,
    private val membershipRepository: TourMembershipRepository,
) : ViewModel() {

    private val _preferredTourId = MutableStateFlow<String?>(null)
    private val _memberships = MutableStateFlow<List<TourMembership>>(emptyList())
    private val _toursById = MutableStateFlow<Map<String, Tour>>(emptyMap())
    private val _membershipResolution = MutableStateFlow<MembershipResolution>(MembershipResolution.Loading)
    private val _joinStatus = MutableStateFlow(JoinUiStatus())

    val uiState: StateFlow<YatraSessionUiState> = combine(
        authRepository.authState,
        _memberships,
        _toursById,
        _membershipResolution,
        _joinStatus,
    ) { authState, memberships, toursById, resolution, joinStatus ->
        val activeMembership = (resolution as? MembershipResolution.ActiveTourSelected)?.activeMembership
        val permissions = PermissionEvaluator.effectivePermissions(activeMembership)
        YatraSessionUiState(
            authState = authState,
            isBackendConfigured = authRepository.isBackendConfigured,
            memberships = memberships,
            toursById = toursById,
            membershipResolution = resolution,
            activePermissions = permissions,
            joinMessage = joinStatus.message,
            joinError = joinStatus.error,
            isJoiningTour = joinStatus.isLoading,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = YatraSessionUiState(
            authState = authRepository.authState.value,
            isBackendConfigured = authRepository.isBackendConfigured,
        ),
    )

    private var lastLoadedUserId: String? = null

    init {
        viewModelScope.launch {
            authRepository.restoreSession()
        }
        viewModelScope.launch {
            authRepository.authState.collect { state ->
                when (state) {
                    is AuthState.Authenticated -> {
                        if (lastLoadedUserId != state.session.userId) {
                            lastLoadedUserId = state.session.userId
                            loadMemberships(state.session)
                        }
                    }
                    else -> {
                        lastLoadedUserId = null
                        _preferredTourId.value = null
                        _memberships.value = emptyList()
                        _toursById.value = emptyMap()
                        _membershipResolution.value = MembershipResolution.Loading
                        _joinStatus.value = JoinUiStatus()
                    }
                }
            }
        }
    }

    fun refreshMemberships() {
        val current = authRepository.authState.value
        if (current is AuthState.Authenticated) {
            if (current.session.isExpired()) {
                viewModelScope.launch { authRepository.handleSessionExpired() }
                return
            }
            viewModelScope.launch { loadMemberships(current.session) }
        }
    }

    fun selectTour(tourId: String) {
        _preferredTourId.value = tourId
        _membershipResolution.value = MembershipResolver.resolve(
            memberships = _memberships.value,
            toursById = _toursById.value,
            preferredTourId = tourId,
        )
    }

    fun clearActiveTourSelection() {
        _preferredTourId.value = null
        _membershipResolution.value = MembershipResolver.resolve(
            memberships = _memberships.value,
            toursById = _toursById.value,
            preferredTourId = null,
        )
    }

    fun requestJoinByInviteCode(inviteCode: String) {
        val current = authRepository.authState.value
        if (current !is AuthState.Authenticated) {
            _joinStatus.value = JoinUiStatus(error = "Please sign in before joining a tour.")
            return
        }
        viewModelScope.launch {
            _joinStatus.value = JoinUiStatus(isLoading = true)
            when (val result = membershipRepository.requestJoinByInviteCode(current.session, inviteCode)) {
                is AuthResult.Success -> {
                    _joinStatus.value = JoinUiStatus(
                        message = "Join request submitted for ${result.data.tourName}. Status: ${result.data.status.displayLabel}.",
                    )
                    loadMemberships(current.session)
                }
                is AuthResult.Failure -> {
                    if (result.error is AuthError.SessionExpired) {
                        authRepository.handleSessionExpired(result.error.message)
                    }
                    _joinStatus.value = JoinUiStatus(error = result.error.message)
                }
                is AuthResult.RequiresVerification -> Unit
            }
        }
    }

    fun clearJoinFeedback() {
        _joinStatus.value = _joinStatus.value.copy(message = null, error = null)
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.signOut()
        }
    }

    private suspend fun loadMemberships(session: AuthSession) {
        _membershipResolution.value = MembershipResolution.Loading
        when (val result = membershipRepository.fetchUserToursAndMemberships(session)) {
            is AuthResult.Success -> {
                _memberships.value = result.data.memberships
                _toursById.value = result.data.toursById
                _membershipResolution.value = MembershipResolver.resolve(
                    memberships = result.data.memberships,
                    toursById = result.data.toursById,
                    preferredTourId = _preferredTourId.value,
                )
            }
            is AuthResult.Failure -> {
                if (result.error is AuthError.SessionExpired) {
                    authRepository.handleSessionExpired(result.error.message)
                } else {
                    _membershipResolution.value = MembershipResolution.Error(result.error.message)
                }
            }
            is AuthResult.RequiresVerification -> Unit
        }
    }

    private data class JoinUiStatus(
        val isLoading: Boolean = false,
        val message: String? = null,
        val error: String? = null,
    )

    companion object {
        fun factory(
            authRepository: AuthRepository,
            membershipRepository: TourMembershipRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SessionViewModel(authRepository, membershipRepository) as T
            }
        }
    }
}
