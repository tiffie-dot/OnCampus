package com.batya.oncampus.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.batya.oncampus.data.model.Signal
import com.batya.oncampus.viewmodel.SignalViewModel
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState

@Composable
fun MapScreen(
    viewModel: SignalViewModel,
    onSignalClick: (String) -> Unit
) {
    val context = LocalContext.current
    val signals by viewModel.filteredSignals.collectAsState()
    val userLocation by viewModel.userLocation.collectAsState()

    // Request location permission so MyLocation overlay actually works.
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) viewModel.updateUserLocation()
    }
    LaunchedEffect(Unit) {
        val needed = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        val anyMissing = needed.any {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (anyMissing) permissionLauncher.launch(needed)
    }

    MapScreenContent(
        signals = signals,
        userLocation = userLocation?.let { LatLng(it.latitude, it.longitude) },
        onSignalClick = onSignalClick
    )
}

@Composable
fun MapScreenContent(
    signals: List<Signal>,
    userLocation: LatLng?,
    onSignalClick: (String) -> Unit
) {
    // Default camera centred over Nairobi when no user location yet.
    val defaultPos = LatLng(-1.2921, 36.8219)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(
            userLocation ?: defaultPos,
            15f
        )
    }
    LaunchedEffect(userLocation) {
        userLocation?.let {
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(it, 15f)
            )
        }
    }

    val hasLocation = userLocation != null
    GoogleMap(
        modifier = Modifier.fillMaxSize(),
        cameraPositionState = cameraPositionState,
        properties = MapProperties(isMyLocationEnabled = hasLocation),
        uiSettings = MapUiSettings(zoomControlsEnabled = false)
    ) {
        signals.forEach { signal ->
            val lat = signal.latitude
            val lon = signal.longitude
            if (lat != null && lon != null) {
                Marker(
                    state = rememberMarkerState(position = LatLng(lat, lon)),
                    title = signal.category,
                    snippet = signal.text,
                    icon = BitmapDescriptorFactory.defaultMarker(getCategoryHue(signal.category)),
                    onClick = {
                        onSignalClick(signal.id)
                        true
                    }
                )
            }
        }
    }
}

/** Hue used to colour the map marker per signal category. */
private fun getCategoryHue(category: String): Float = when (category) {
    "General" -> BitmapDescriptorFactory.HUE_AZURE
    "Event" -> BitmapDescriptorFactory.HUE_ORANGE
    "Lost & Found" -> BitmapDescriptorFactory.HUE_YELLOW
    "Alert" -> BitmapDescriptorFactory.HUE_RED
    "Study" -> BitmapDescriptorFactory.HUE_GREEN
    "Food" -> BitmapDescriptorFactory.HUE_MAGENTA
    else -> BitmapDescriptorFactory.HUE_VIOLET
}

@Preview(showBackground = true)
@Composable
fun MapScreenPreview() {
    val mockSignals = listOf(
        Signal(
            id = "1",
            text = "Free pizza at the student center!",
            category = "Food",
            latitude = -1.2921,
            longitude = 36.8219
        ),
        Signal(
            id = "2",
            text = "Study group for CS101 in the library",
            category = "Study",
            latitude = -1.2925,
            longitude = 36.8215
        )
    )

    MapScreenContent(
        signals = mockSignals,
        userLocation = LatLng(-1.2921, 36.8219),
        onSignalClick = {}
    )
}