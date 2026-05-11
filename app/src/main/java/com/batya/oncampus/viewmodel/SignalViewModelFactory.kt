package com.batya.oncampus.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.batya.oncampus.data.repository.LocationRepository
import com.batya.oncampus.data.repository.PreferenceRepository
import com.batya.oncampus.data.repository.SignalRepository
import com.google.firebase.auth.FirebaseAuth

class SignalViewModelFactory(
    private val application: Application,
    private val repository: SignalRepository,
    private val locationRepository: LocationRepository,
    private val preferenceRepository: PreferenceRepository,
    private val auth: FirebaseAuth
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SignalViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SignalViewModel(
                application,
                repository,
                locationRepository,
                preferenceRepository,
                auth
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
