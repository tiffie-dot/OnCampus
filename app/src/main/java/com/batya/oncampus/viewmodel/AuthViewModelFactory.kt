package com.batya.oncampus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.batya.oncampus.data.repository.AuthRepository
import com.batya.oncampus.data.repository.PreferenceRepository

class AuthViewModelFactory(
    private val authRepository: AuthRepository,
    private val preferenceRepository: PreferenceRepository
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AuthViewModel(authRepository, preferenceRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
