package com.batya.oncampus.viewmodel

import android.app.Application
import android.location.Location
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.batya.oncampus.data.model.AccessibilitySettings
import com.batya.oncampus.data.model.Signal
import com.batya.oncampus.data.repository.LocationRepository
import com.batya.oncampus.data.repository.PreferenceRepository
import com.batya.oncampus.data.repository.SignalRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Single shared ViewModel for the signals feature.
 *
 * Campus is sourced from [PreferenceRepository.campusIdFlow]. When it changes,
 * the Firestore listener for the previous campus is cancelled and a new one is
 * started for the new campus, keeping cache + UI in sync automatically.
 */
class SignalViewModel(
    application: Application,
    private val repository: SignalRepository,
    private val locationRepository: LocationRepository,
    private val preferenceRepository: PreferenceRepository,
    private val auth: FirebaseAuth
) : AndroidViewModel(application) {

    private val appContext = application.applicationContext

    // Lazy so unit tests don't trigger TTS construction.
    private var tts: TextToSpeech? = null

    // --- State ---

    private val _signals = MutableStateFlow<List<Signal>>(emptyList())
    val signals: StateFlow<List<Signal>> = _signals.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _userLocation = MutableStateFlow<Location?>(null)
    val userLocation: StateFlow<Location?> = _userLocation.asStateFlow()

    private val _radius = MutableStateFlow(1000f)
    val radius: StateFlow<Float> = _radius.asStateFlow()

    private val _accessibilitySettings = MutableStateFlow(AccessibilitySettings())
    val accessibilitySettings: StateFlow<AccessibilitySettings> = _accessibilitySettings.asStateFlow()

    private val _campusId = MutableStateFlow("")
    val campusId: StateFlow<String> = _campusId.asStateFlow()

    private val _isPosting = MutableStateFlow(false)
    val isPosting: StateFlow<Boolean> = _isPosting.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _errorEvents = MutableSharedFlow<String>()
    val errorEvents: SharedFlow<String> = _errorEvents.asSharedFlow()

    // --- Ticker (drives expiry recomputation) ---
    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1000)
        }
    }
    val currentTime: StateFlow<Long> =
        tickerFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), System.currentTimeMillis())

    /**
     * Filtered feed: campus-scoped (already filtered upstream by Firestore query),
     * plus client-side filters for category, distance, and expiry.
     */
    val filteredSignals: StateFlow<List<Signal>> = combine(
        _signals, _selectedCategory, _userLocation, _radius, tickerFlow
    ) { signals, category, location, radius, now ->
        signals.filter { signal ->
            val notExpired = !signal.isExpiredAt(now)
            val matchesCategory = category == "All" || signal.category == category
            val matchesDistance = if (location == null || signal.latitude == null || signal.longitude == null) {
                true
            } else {
                calculateDistance(
                    location.latitude, location.longitude,
                    signal.latitude, signal.longitude
                ) <= radius
            }
            notExpired && matchesCategory && matchesDistance
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // --- Lifecycle of the per-campus listener ---
    private var remoteListenerJob: Job? = null

    init {
        signInAnonymously()
        observeCampus()        // re-subscribes signals when campus changes
        observePreferences()
        // NOTE: we deliberately do NOT call updateUserLocation() here.
        // It runs before any UI is mounted, which means before the user has
        // had a chance to grant location permission. Screens that need a
        // location (Home, Map, PostSignal) call updateUserLocation() once
        // their permission flow grants the runtime permission.
    }

    // --- Auth ---

    private fun signInAnonymously() {
        if (auth.currentUser == null) {
            auth.signInAnonymously().addOnSuccessListener { registerFcmToken() }
        } else {
            registerFcmToken()
        }
    }

    private fun registerFcmToken() {
        viewModelScope.launch {
            try {
                val token = FirebaseMessaging.getInstance().token.await()
                val userId = auth.currentUser?.uid ?: return@launch
                repository.saveFcmToken(userId, token)
            } catch (_: Exception) { /* non-fatal */ }
        }
    }

    // --- Preferences ---

    private fun observePreferences() {
        viewModelScope.launch {
            preferenceRepository.radiusFlow.collect { it?.let { _radius.value = it } }
        }
        viewModelScope.launch {
            preferenceRepository.accessibilitySettingsFlow.collect {
                _accessibilitySettings.value = it
            }
        }
    }

    /**
     * Observe the selected campus. Whenever it changes, switch the Firestore
     * listener and the local DAO subscription to the new campus.
     */
    private fun observeCampus() {
        viewModelScope.launch {
            preferenceRepository.campusIdFlow.collectLatest { campus ->
                _campusId.value = campus
                bindCampus(campus)
            }
        }
    }

    private fun bindCampus(campus: String) {
        // Cancel any previous campus listener.
        remoteListenerJob?.cancel()
        if (campus.isBlank()) {
            _signals.value = emptyList()
            return
        }
        // 1. Local cache → UI.
        viewModelScope.launch {
            repository.getSignalsForCampus(campus).collect { _signals.value = it }
        }
        // 2. Firestore → cache (keeps cache fresh).
        remoteListenerJob = viewModelScope.launch {
            try {
                repository.observeRemoteSignalsForCampus(campus).collect { /* side-effect only */ }
            } catch (e: Exception) {
                // Surface the actual reason so we can diagnose. Common causes:
                //  - Firestore database not created yet in Firebase Console
                //  - Firestore security rules denying read (production-mode default)
                //  - Device offline AND no cached signals
                android.util.Log.e("OnCampusCrash", "Firestore sync failed", e)
                val reason = e.message?.take(80) ?: e.javaClass.simpleName
                _errorEvents.emit("Sync failed: $reason")
            }
        }
    }

    fun setCategory(category: String) { _selectedCategory.value = category }

    fun setRadius(newRadius: Float) {
        _radius.value = newRadius
        viewModelScope.launch { preferenceRepository.saveRadius(newRadius) }
    }

    // --- Location ---

    fun updateUserLocation() {
        viewModelScope.launch {
            _userLocation.value = locationRepository.getCurrentLocation()
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _isRefreshing.value = true
            updateUserLocation()
            delay(700) // small delay so the spinner is visible
            _isRefreshing.value = false
        }
    }

    // --- Signals ---

    fun postSignal(
        text: String,
        category: String,
        campusId: String,
        photoUri: android.net.Uri? = null,
        onComplete: (Boolean) -> Unit
    ) {
        if (text.isBlank()) {
            onComplete(false)
            viewModelScope.launch { _errorEvents.emit("Signal text cannot be empty.") }
            return
        }
        if (campusId.isBlank()) {
            onComplete(false)
            viewModelScope.launch { _errorEvents.emit("Please select a campus first.") }
            return
        }

        val userId = auth.currentUser?.uid ?: "anonymous"
        _isPosting.value = true

        viewModelScope.launch {
            try {
                val location = locationRepository.getCurrentLocation()
                val now = System.currentTimeMillis()

                // If user attached a photo, upload first and use the resulting URL.
                val imageUrl = if (photoUri != null) {
                    try {
                        repository.uploadSignalImage(photoUri, userId)
                    } catch (e: Exception) {
                        _errorEvents.emit("Couldn't attach photo: ${e.message ?: "unknown"}. Posting without photo.")
                        ""
                    }
                } else ""

                val signal = Signal(
                    text = text.trim(),
                    category = category,
                    campusId = campusId,
                    userId = userId,
                    timestamp = now,
                    expiryTimestamp = now + Signal.DEFAULT_DURATION_MS,
                    latitude = location?.latitude,
                    longitude = location?.longitude,
                    imageUrl = imageUrl
                )
                repository.saveSignal(signal)
                onComplete(true)
            } catch (e: Exception) {
                _errorEvents.emit("Error posting signal: ${e.message ?: "unknown"}")
                onComplete(false)
            } finally {
                _isPosting.value = false
            }
        }
    }

    fun reactToSignal(signalId: String, type: String) {
        val userId = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            try {
                repository.reactToSignal(signalId, userId, type)
                triggerVibration()
            } catch (e: Exception) {
                _errorEvents.emit("Could not record reaction.")
            }
        }
    }

    fun getUserReaction(signalId: String): Flow<String?> {
        val userId = auth.currentUser?.uid ?: return flowOf(null)
        return repository.getUserReaction(signalId, userId)
    }

    fun getSignal(signalId: String): Flow<Signal?> = repository.getSignal(signalId)

    fun getDistanceTo(signal: Signal): Double? {
        val location = _userLocation.value ?: return null
        val lat = signal.latitude ?: return null
        val lon = signal.longitude ?: return null
        return calculateDistance(location.latitude, location.longitude, lat, lon)
    }

    // --- Accessibility settings + subscriptions ---

    fun updateAccessibilitySettings(settings: AccessibilitySettings) {
        _accessibilitySettings.value = settings
        viewModelScope.launch { preferenceRepository.updateAccessibilitySettings(settings) }
    }

    fun updateSubscription(category: String, isSubscribed: Boolean) {
        viewModelScope.launch {
            preferenceRepository.saveSubscription(category, isSubscribed)
            try {
                if (isSubscribed) {
                    FirebaseMessaging.getInstance().subscribeToTopic(category).await()
                } else {
                    FirebaseMessaging.getInstance().unsubscribeFromTopic(category).await()
                }
            } catch (_: Exception) { /* network failure non-fatal */ }
        }
    }

    fun isSubscribed(category: String): Flow<Boolean> =
        preferenceRepository.isSubscribedFlow(category)

    // --- Distance helper (Haversine, meters) ---

    private fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = (lat2 - lat1) * PI / 180
        val dLon = (lon2 - lon1) * PI / 180
        val a = sin(dLat / 2).pow(2) +
                cos(lat1 * PI / 180) * cos(lat2 * PI / 180) *
                sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    // --- TTS ---

    private fun initTts() {
        if (tts != null) return
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.US
                }
            }
        } catch (_: Exception) {
            // TTS might not be available in certain environments like Compose Previews
        }
    }

    fun speak(text: String) {
        if (_accessibilitySettings.value.ttsEnabled) {
            initTts()
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
        }
    }

    // --- Vibration ---

    fun triggerVibration() {
        if (!_accessibilitySettings.value.vibration) return
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Vibrator::class.java)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createOneShot(100, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(100)
        }
    }

    override fun onCleared() {
        super.onCleared()
        remoteListenerJob?.cancel()
        tts?.shutdown()
        tts = null
    }
}
