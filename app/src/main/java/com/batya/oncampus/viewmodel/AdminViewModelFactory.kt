package com.batya.oncampus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.batya.oncampus.data.repository.CampusRepository
import com.batya.oncampus.data.repository.PlacesRepository

class AdminViewModelFactory(
    private val campusRepository: CampusRepository,
    private val placesRepository: PlacesRepository?
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AdminViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AdminViewModel(campusRepository, placesRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
