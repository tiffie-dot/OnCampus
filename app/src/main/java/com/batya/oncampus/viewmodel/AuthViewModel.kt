package com.batya.oncampus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.batya.oncampus.data.repository.AuthRepository
import com.batya.oncampus.data.repository.PreferenceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Drives the IdLogin screen — a single screen that handles three sub-flows
 * automatically based on what's in Firestore:
 *
 *   1. Student ID doesn't match the campus format        → format error
 *   2. Student ID is not on the campus's pre-approved list → "not recognised"
 *   3. Student ID is pre-approved AND has no profile yet  → registration (set PIN)
 *   4. Student ID is pre-approved AND has a profile       → sign-in (enter PIN)
 */
class AuthViewModel(
    private val authRepository: AuthRepository,
    private val preferenceRepository: PreferenceRepository
) : ViewModel() {

    enum class Phase { Idle, EnterId, Register, SignIn, Authenticated }

    data class UiState(
        val phase: Phase = Phase.EnterId,
        val studentId: String = "",
        val pin: String = "",
        val confirmPin: String = "",
        val campusId: String = "",
        val isBusy: Boolean = false,
        val error: String? = null
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    fun setCampusId(campusId: String) {
        _state.value = _state.value.copy(campusId = campusId)
    }

    fun setStudentId(value: String) {
        _state.value = _state.value.copy(studentId = value, error = null)
    }

    fun setPin(value: String) {
        _state.value = _state.value.copy(pin = value, error = null)
    }

    fun setConfirmPin(value: String) {
        _state.value = _state.value.copy(confirmPin = value, error = null)
    }

    /** Phase 1 → Phase 2 or 3. Validates ID and decides which path. */
    fun submitStudentId() {
        val s = _state.value
        if (s.campusId.isBlank()) {
            _state.value = s.copy(error = "Pick a campus first.")
            return
        }
        viewModelScope.launch {
            _state.value = s.copy(isBusy = true, error = null)

            if (!authRepository.validateFormat(s.campusId, s.studentId)) {
                _state.value = _state.value.copy(
                    isBusy = false,
                    error = "That doesn't look like a valid student ID for this campus."
                )
                return@launch
            }

            if (!authRepository.isIdPreApproved(s.campusId, s.studentId)) {
                _state.value = _state.value.copy(
                    isBusy = false,
                    error = "This ID isn't recognised by the campus. Ask your admin to add it."
                )
                return@launch
            }

            val alreadyRegistered = authRepository.profileExists(s.campusId, s.studentId)
            _state.value = _state.value.copy(
                isBusy = false,
                phase = if (alreadyRegistered) Phase.SignIn else Phase.Register
            )
        }
    }

    /** Phase 3 finish: register with a brand-new PIN. */
    fun completeRegistration(onDone: () -> Unit) {
        val s = _state.value
        if (s.pin.length < 4) {
            _state.value = s.copy(error = "PIN must be at least 4 digits.")
            return
        }
        if (s.pin != s.confirmPin) {
            _state.value = s.copy(error = "PINs don't match.")
            return
        }
        viewModelScope.launch {
            _state.value = s.copy(isBusy = true, error = null)
            try {
                authRepository.register(s.campusId, s.studentId, s.pin)
                preferenceRepository.saveStudentId(s.studentId)
                _state.value = _state.value.copy(isBusy = false, phase = Phase.Authenticated)
                onDone()
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isBusy = false,
                    error = "Couldn't register: ${e.message?.take(80) ?: "unknown"}"
                )
            }
        }
    }

    /** Phase 4 finish: sign in an existing student. */
    fun completeSignIn(onDone: () -> Unit) {
        val s = _state.value
        if (s.pin.isBlank()) {
            _state.value = s.copy(error = "Enter your PIN.")
            return
        }
        viewModelScope.launch {
            _state.value = s.copy(isBusy = true, error = null)
            val ok = authRepository.signIn(s.campusId, s.studentId, s.pin)
            if (ok) {
                preferenceRepository.saveStudentId(s.studentId)
                _state.value = _state.value.copy(isBusy = false, phase = Phase.Authenticated)
                onDone()
            } else {
                _state.value = _state.value.copy(
                    isBusy = false,
                    error = "Incorrect PIN."
                )
            }
        }
    }

    fun backToIdEntry() {
        _state.value = _state.value.copy(
            phase = Phase.EnterId,
            pin = "",
            confirmPin = "",
            error = null
        )
    }
}
