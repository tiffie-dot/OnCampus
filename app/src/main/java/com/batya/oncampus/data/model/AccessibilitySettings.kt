package com.batya.oncampus.data.model

data class AccessibilitySettings(
    val highContrast: Boolean = false,
    val bigButtons: Boolean = false,
    val vibration: Boolean = true,
    val ttsEnabled: Boolean = false
)
