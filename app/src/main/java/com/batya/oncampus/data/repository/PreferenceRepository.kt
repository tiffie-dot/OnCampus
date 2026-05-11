package com.batya.oncampus.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.batya.oncampus.data.model.AccessibilitySettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * Single source of truth for all user-level preferences:
 *  - Accessibility toggles (TTS, vibration, big buttons, high contrast)
 *  - Search radius
 *  - Notification subscriptions per category
 *  - Selected campus
 *  - Onboarding completion flag
 */
class PreferenceRepository(private val context: Context) {

    companion object {
        private val RADIUS_KEY = floatPreferencesKey("last_used_radius")
        private val HIGH_CONTRAST_KEY = booleanPreferencesKey("high_contrast")
        private val BIG_BUTTONS_KEY = booleanPreferencesKey("big_buttons")
        private val VIBRATION_KEY = booleanPreferencesKey("vibration")
        private val TTS_KEY = booleanPreferencesKey("tts_enabled")
        private val CAMPUS_ID_KEY = stringPreferencesKey("campus_id")
        private val ONBOARDING_DONE_KEY = booleanPreferencesKey("onboarding_done")
        private val STUDENT_ID_KEY = stringPreferencesKey("student_id")
        private fun categoryKey(category: String) = booleanPreferencesKey("sub_$category")
    }

    // --- Radius ---

    val radiusFlow: Flow<Float?> = context.dataStore.data
        .map { it[RADIUS_KEY] }

    suspend fun saveRadius(radius: Float) {
        context.dataStore.edit { it[RADIUS_KEY] = radius }
    }

    // --- Accessibility ---

    val accessibilitySettingsFlow: Flow<AccessibilitySettings> = context.dataStore.data
        .map { prefs ->
            AccessibilitySettings(
                highContrast = prefs[HIGH_CONTRAST_KEY] ?: false,
                bigButtons = prefs[BIG_BUTTONS_KEY] ?: false,
                vibration = prefs[VIBRATION_KEY] ?: true,
                ttsEnabled = prefs[TTS_KEY] ?: false
            )
        }

    suspend fun updateAccessibilitySettings(settings: AccessibilitySettings) {
        context.dataStore.edit { prefs ->
            prefs[HIGH_CONTRAST_KEY] = settings.highContrast
            prefs[BIG_BUTTONS_KEY] = settings.bigButtons
            prefs[VIBRATION_KEY] = settings.vibration
            prefs[TTS_KEY] = settings.ttsEnabled
        }
    }

    // --- Notification subscriptions per category ---

    fun isSubscribedFlow(category: String): Flow<Boolean> = context.dataStore.data
        .map { it[categoryKey(category)] ?: true } // default subscribed

    suspend fun saveSubscription(category: String, isSubscribed: Boolean) {
        context.dataStore.edit { it[categoryKey(category)] = isSubscribed }
    }

    // --- Campus selection ---

    /** Emits empty string when no campus selected. */
    val campusIdFlow: Flow<String> = context.dataStore.data
        .map { it[CAMPUS_ID_KEY] ?: "" }

    suspend fun saveCampusId(campusId: String) {
        context.dataStore.edit { it[CAMPUS_ID_KEY] = campusId }
    }

    // --- Onboarding completion ---

    val onboardingCompletedFlow: Flow<Boolean> = context.dataStore.data
        .map { it[ONBOARDING_DONE_KEY] ?: false }

    suspend fun setOnboardingCompleted() {
        context.dataStore.edit { it[ONBOARDING_DONE_KEY] = true }
    }

    // --- Logged-in student ID (enables auto-login on relaunch) ---

    /** Empty string when no student is signed in. */
    val currentStudentIdFlow: Flow<String> = context.dataStore.data
        .map { it[STUDENT_ID_KEY] ?: "" }

    suspend fun saveStudentId(studentId: String) {
        context.dataStore.edit { it[STUDENT_ID_KEY] = studentId }
    }

    suspend fun clearStudentId() {
        context.dataStore.edit { it.remove(STUDENT_ID_KEY) }
    }
}
