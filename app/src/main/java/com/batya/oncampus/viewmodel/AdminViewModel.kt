package com.batya.oncampus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.batya.oncampus.data.model.Campus
import com.batya.oncampus.data.repository.CampusRepository
import com.batya.oncampus.data.repository.PlacesRepository
import com.google.android.libraries.places.api.model.AutocompletePrediction
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val campusRepository: CampusRepository,
    private val placesRepository: PlacesRepository?
) : ViewModel() {

    // --- Live data ---
    // Both flows have a `catch` so a Firestore error can never crash the
    // UI — it just becomes an empty list with a log entry.
    val campuses: StateFlow<List<Campus>> = campusRepository.observeCampuses()
        .catch { e ->
            android.util.Log.e("OnCampusCrash", "Campus flow failed", e)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // --- New-campus form state ---
    data class NewCampusForm(
        val nameQuery: String = "",
        val predictions: List<AutocompletePrediction> = emptyList(),
        val resolved: PlacesRepository.PlaceResult? = null,
        val idFormat: String = "",
        val isSearching: Boolean = false,
        val isSaving: Boolean = false
    )

    private val _form = MutableStateFlow(NewCampusForm())
    val form: StateFlow<NewCampusForm> = _form.asStateFlow()

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    /** Live valid-ID list for the currently-managed campus. */
    private val _managedCampusId = MutableStateFlow("")
    val managedCampusId: StateFlow<String> = _managedCampusId.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val validIds: StateFlow<List<String>> =
        _managedCampusId.flatMapLatest { campusId ->
            if (campusId.isBlank()) flowOf(emptyList())
            else campusRepository.observeValidStudentIds(campusId)
        }
            .catch { e ->
                android.util.Log.e("OnCampusCrash", "Valid IDs flow failed", e)
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun selectCampusToManage(campusId: String) {
        _managedCampusId.value = campusId
    }

    // --- Form actions ---

    fun onNameQueryChanged(query: String) {
        _form.value = _form.value.copy(nameQuery = query, resolved = null)
        if (placesRepository == null) return
        viewModelScope.launch {
            _form.value = _form.value.copy(isSearching = true)
            try {
                val preds = placesRepository.autocomplete(query)
                _form.value = _form.value.copy(predictions = preds, isSearching = false)
            } catch (e: Exception) {
                _form.value = _form.value.copy(predictions = emptyList(), isSearching = false)
                _events.emit("Places lookup failed: ${e.message?.take(80) ?: "unknown"}")
            }
        }
    }

    fun onPredictionSelected(prediction: AutocompletePrediction) {
        if (placesRepository == null) return
        viewModelScope.launch {
            _form.value = _form.value.copy(isSearching = true)
            try {
                val resolved = placesRepository.fetchPlace(prediction.placeId)
                _form.value = _form.value.copy(
                    resolved = resolved,
                    nameQuery = resolved.name,
                    predictions = emptyList(),
                    isSearching = false
                )
            } catch (e: Exception) {
                _form.value = _form.value.copy(isSearching = false)
                _events.emit("Could not load place: ${e.message?.take(80) ?: "unknown"}")
            }
        }
    }

    fun onIdFormatChanged(value: String) {
        _form.value = _form.value.copy(idFormat = value)
    }

    fun saveCampus(onDone: () -> Unit) {
        val f = _form.value
        val name = f.resolved?.name?.ifBlank { f.nameQuery } ?: f.nameQuery
        if (name.isBlank()) {
            viewModelScope.launch { _events.emit("Enter a campus name first.") }
            return
        }
        viewModelScope.launch {
            _form.value = f.copy(isSaving = true)
            try {
                campusRepository.addCampus(
                    name = name,
                    latitude = f.resolved?.latitude,
                    longitude = f.resolved?.longitude,
                    address = f.resolved?.address ?: "",
                    idFormat = f.idFormat
                )
                _form.value = NewCampusForm()
                _events.emit("Campus added.")
                onDone()
            } catch (e: Exception) {
                _form.value = _form.value.copy(isSaving = false)
                _events.emit("Couldn't save campus: ${e.message?.take(80) ?: "unknown"}")
            }
        }
    }

    fun deleteCampus(campusId: String) {
        viewModelScope.launch {
            try {
                campusRepository.deleteCampus(campusId)
                _events.emit("Campus removed.")
            } catch (e: Exception) {
                _events.emit("Couldn't delete: ${e.message?.take(80) ?: "unknown"}")
            }
        }
    }

    // --- Valid-ID management ---

    fun addValidId(studentId: String) {
        val campusId = _managedCampusId.value
        if (campusId.isBlank() || studentId.isBlank()) return
        viewModelScope.launch {
            try {
                campusRepository.addValidStudentId(campusId, studentId)
                _events.emit("Added $studentId")
            } catch (e: Exception) {
                _events.emit("Couldn't add: ${e.message?.take(80) ?: "unknown"}")
            }
        }
    }

    fun removeValidId(studentId: String) {
        val campusId = _managedCampusId.value
        if (campusId.isBlank() || studentId.isBlank()) return
        viewModelScope.launch {
            try {
                campusRepository.removeValidStudentId(campusId, studentId)
                _events.emit("Removed $studentId")
            } catch (e: Exception) {
                _events.emit("Couldn't remove: ${e.message?.take(80) ?: "unknown"}")
            }
        }
    }
}
