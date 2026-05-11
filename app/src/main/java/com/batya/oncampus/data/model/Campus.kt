package com.batya.oncampus.data.model

import com.google.firebase.firestore.DocumentId

/**
 * A campus that students can sign in to.
 *
 * Stored in Firestore at `/campuses/{id}` and managed via the admin screen.
 * `latitude` / `longitude` come from a Google Places lookup or manual entry.
 * `idFormat` is an optional regex enforced on the login screen — empty means
 * the default `\d{6,10}` applies.
 */
data class Campus(
    @DocumentId
    val id: String = "",
    val name: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val address: String = "",
    val idFormat: String = ""
)
