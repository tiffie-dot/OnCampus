package com.batya.oncampus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.batya.oncampus.data.repository.PreferenceRepository
import com.batya.oncampus.ui.Route
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * Splash screen.
 *
 * Routing rules:
 *   - First-time user (no onboarding flag)        → ONBOARDING
 *   - Onboarded but no campus selected            → CAMPUS
 *   - Onboarded + campus selected                 → HOME
 */
@Composable
fun SplashScreen(
    navController: NavController,
    prefs: PreferenceRepository
) {
    LaunchedEffect(Unit) {
        // Show the brand for ~1.2 s.
        delay(1_200)

        val onboarded = prefs.onboardingCompletedFlow.first()
        val campusId = prefs.campusIdFlow.first()
        val studentId = prefs.currentStudentIdFlow.first()

        val destination = when {
            !onboarded -> Route.ONBOARDING
            campusId.isBlank() -> Route.CAMPUS
            studentId.isBlank() -> Route.LOGIN
            else -> Route.HOME
        }

        navController.navigate(destination) {
            popUpTo(Route.SPLASH) { inclusive = true }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CastConnected,
                    contentDescription = "OnCampus logo",
                    modifier = Modifier.size(96.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "OnCampus",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "See your campus before you walk into it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
