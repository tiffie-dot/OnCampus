package com.batya.oncampus.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

/**
 * Auth + user-profile flow for OnCampus.
 *
 * The app uses **anonymous Firebase Auth under the hood** so existing pieces
 * (FCM, Storage uploads, Firestore security rules) keep working — every device
 * has a stable UID. On top of that, the *user-facing* identity is a student ID
 * + PIN combination, persisted in Firestore.
 *
 * Collections:
 *   /validStudentIds/{campusId}/ids/{studentId}
 *     - exists if the student ID has been pre-approved by the campus admin
 *
 *   /studentProfiles/{campusId}_{studentId}
 *     - pinHash : SHA-256 of the user's PIN (we never store plaintext)
 *     - uid     : the anonymous Firebase UID this profile was created with
 *     - createdAt : server timestamp
 *
 * Honest framing for defense: "Real student-ID validation requires integration
 * with the university's records API. For this prototype the admin pre-loads a
 * list of valid IDs into Firestore (Decision 1b)."
 */
class AuthRepository(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {

    /** True when an anonymous Firebase user already exists on this device. */
    fun isFirebaseSignedIn(): Boolean = auth.currentUser != null

    /** Ensure we have an anonymous Firebase user so writes pass security rules. */
    suspend fun ensureAnonymousAuth() {
        if (auth.currentUser == null) auth.signInAnonymously().await()
    }

    /**
     * Format check for a student ID against the rule the admin chose for the
     * given campus. This runs BEFORE we hit Firestore so obvious typos fail fast.
     *
     * Default rule (if a campus has no `idFormat` field): 6–10 digits.
     */
    suspend fun validateFormat(campusId: String, studentId: String): Boolean {
        if (studentId.isBlank()) return false
        val rule = try {
            firestore.collection("campuses").document(campusId).get().await()
                .getString("idFormat") ?: ""
        } catch (_: Exception) {
            ""
        }
        val pattern = if (rule.isBlank()) DEFAULT_ID_FORMAT else rule
        return Regex(pattern).matches(studentId.trim())
    }

    /** Is the given student ID present in the campus's pre-approved list? */
    suspend fun isIdPreApproved(campusId: String, studentId: String): Boolean {
        if (campusId.isBlank() || studentId.isBlank()) return false
        return try {
            firestore.collection("validStudentIds")
                .document(campusId)
                .collection("ids")
                .document(studentId.trim())
                .get()
                .await()
                .exists()
        } catch (_: Exception) {
            false
        }
    }

    /** True if this student ID already has a profile (i.e. user has registered before). */
    suspend fun profileExists(campusId: String, studentId: String): Boolean {
        return try {
            firestore.collection("studentProfiles")
                .document(profileKey(campusId, studentId))
                .get()
                .await()
                .exists()
        } catch (_: Exception) {
            false
        }
    }

    /**
     * First-time registration: store the (hashed) PIN against this student ID,
     * linked to the device's anonymous Firebase UID.
     */
    suspend fun register(campusId: String, studentId: String, pin: String) {
        ensureAnonymousAuth()
        val uid = auth.currentUser?.uid ?: error("Anonymous auth did not yield a UID")

        firestore.collection("studentProfiles")
            .document(profileKey(campusId, studentId))
            .set(
                mapOf(
                    "campusId" to campusId,
                    "studentId" to studentId.trim(),
                    "uid" to uid,
                    "pinHash" to sha256(pin),
                    "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                )
            )
            .await()
    }

    /**
     * Sign in an existing student: compares the PIN hash. Returns true if it
     * matches, false otherwise. Does NOT lock the account after failures —
     * that's a hardening step for production.
     */
    suspend fun signIn(campusId: String, studentId: String, pin: String): Boolean {
        ensureAnonymousAuth()
        return try {
            val doc = firestore.collection("studentProfiles")
                .document(profileKey(campusId, studentId))
                .get()
                .await()
            val storedHash = doc.getString("pinHash") ?: return false
            storedHash == sha256(pin)
        } catch (_: Exception) {
            false
        }
    }

    /** Forget the current student profile from this device (called from Settings). */
    suspend fun signOut() {
        // We do NOT sign out the anonymous Firebase user — that would force a
        // new UID. We just clear the local "current student" pointer (handled
        // in PreferenceRepository by the caller).
    }

    // --- helpers ---

    private fun profileKey(campusId: String, studentId: String): String =
        "${campusId}_${studentId.trim()}"

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        /** Fallback ID format if a campus doesn't define its own. */
        const val DEFAULT_ID_FORMAT = "\\d{6,10}"
    }
}
