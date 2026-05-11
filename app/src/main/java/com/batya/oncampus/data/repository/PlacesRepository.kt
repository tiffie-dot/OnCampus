package com.batya.oncampus.data.repository

import android.content.Context
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.AutocompletePrediction
import com.google.android.libraries.places.api.model.AutocompleteSessionToken
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest
import com.google.android.libraries.places.api.net.PlacesClient
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Tiny wrapper over the Google Places SDK for the admin "Add Campus" flow.
 *
 * The Maps API key in `secrets.properties` must also have "Places API"
 * enabled in Google Cloud Console for this to work.
 */
class PlacesRepository(context: Context, apiKey: String) {

    private val client: PlacesClient

    init {
        if (!Places.isInitialized()) {
            Places.initialize(context.applicationContext, apiKey)
        }
        client = Places.createClient(context)
    }

    /**
     * Autocomplete predictions matching the user's typed query. Limited to
     * "establishments" (i.e. real venues, not arbitrary addresses) which
     * matches what an admin would search when adding a campus.
     */
    suspend fun autocomplete(query: String): List<AutocompletePrediction> {
        if (query.isBlank()) return emptyList()
        val token = AutocompleteSessionToken.newInstance()
        val request = FindAutocompletePredictionsRequest.builder()
            .setQuery(query)
            .setSessionToken(token)
            .build()
        return suspendCancellableCoroutine { cont ->
            client.findAutocompletePredictions(request)
                .addOnSuccessListener { cont.resume(it.autocompletePredictions ?: emptyList()) }
                .addOnFailureListener { cont.resumeWithException(it) }
        }
    }

    /** Fetch lat/long + formatted address for a place id returned by autocomplete. */
    suspend fun fetchPlace(placeId: String): PlaceResult {
        val fields = listOf(Place.Field.LAT_LNG, Place.Field.ADDRESS, Place.Field.NAME)
        val request = FetchPlaceRequest.builder(placeId, fields).build()
        return suspendCancellableCoroutine { cont ->
            client.fetchPlace(request)
                .addOnSuccessListener { resp ->
                    val place = resp.place
                    cont.resume(
                        PlaceResult(
                            name = place.name ?: "",
                            address = place.address ?: "",
                            latitude = place.latLng?.latitude,
                            longitude = place.latLng?.longitude
                        )
                    )
                }
                .addOnFailureListener { cont.resumeWithException(it) }
        }
    }

    data class PlaceResult(
        val name: String,
        val address: String,
        val latitude: Double?,
        val longitude: Double?
    )
}
