package com.batya.oncampus.data.repository

import android.net.Uri
import com.batya.oncampus.data.local.dao.SignalDao
import com.batya.oncampus.data.local.entity.SignalEntity
import com.batya.oncampus.data.model.Signal
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Single-source-of-truth repository for [Signal]s.
 *
 * UI subscribes to the local [SignalDao] (offline-first), and a Firestore
 * listener kept alive by [observeRemoteSignalsForCampus] writes incoming
 * server data into the cache. UI does NOT consume Firestore directly.
 */
class SignalRepository(
    private val firestore: FirebaseFirestore,
    private val signalDao: SignalDao
) {
    // Storage is initialized lazily on first use so the repo can be
    // constructed even on projects where Firebase Storage hasn't been
    // enabled yet. Image uploads will fail with a clean error in that case,
    // but the rest of the app keeps working.
    private val storage: FirebaseStorage by lazy { FirebaseStorage.getInstance() }

    private val signalCollection = firestore.collection("signals")

    /**
     * The campus-scoped feed for the UI. Reads from Room.
     * Call [observeRemoteSignalsForCampus] separately to keep the cache fresh.
     */
    fun getSignalsForCampus(campusId: String): Flow<List<Signal>> =
        signalDao.getSignalsByCampus(campusId)
            .map { entities -> entities.map { it.toDomain() } }

    /**
     * Listen to Firestore for the given campus and write changes into Room.
     * Returns a Flow whose lifecycle controls the snapshot listener; collect
     * it from a coroutine scope (typically [viewModelScope]) so it auto-cancels.
     */
    fun observeRemoteSignalsForCampus(campusId: String): Flow<List<Signal>> = callbackFlow {
        if (campusId.isBlank()) {
            // No campus selected — emit empty and don't open a Firestore listener.
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val subscription = signalCollection
            .whereEqualTo("campusId", campusId)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.e("OnCampusCrash", "Signals snapshot error", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val signals = snapshot.documents.mapNotNull { doc ->
                        try {
                            doc.toObject(Signal::class.java)?.copy(id = doc.id)
                        } catch (e: Exception) {
                            android.util.Log.w("OnCampusCrash", "Bad signal doc ${doc.id}: ${e.message}")
                            null
                        }
                    }
                    trySend(signals)
                }
            }
        awaitClose { subscription.remove() }
    }.onEach { signals ->
        // Side effect: refresh local cache for this campus.
        signalDao.refreshSignalsForCampus(
            campusId,
            signals.map { SignalEntity.fromDomain(it) }
        )
    }

    suspend fun saveSignal(signal: Signal) {
        require(signal.campusId.isNotBlank()) { "campusId is required to save a signal" }
        require(signal.text.isNotBlank()) { "Signal text cannot be blank" }
        signalCollection.add(signal).await()
    }

    /**
     * Uploads a local image [Uri] to Firebase Storage under signals/{userId}/{uuid}.jpg
     * and returns the public download URL. Throws on failure so the caller can decide
     * how to surface the error.
     */
    suspend fun uploadSignalImage(localUri: Uri, userId: String): String {
        val safeUser = userId.ifBlank { "anonymous" }
        val ref = storage.reference
            .child("signals/$safeUser/${UUID.randomUUID()}.jpg")
        ref.putFile(localUri).await()
        return ref.downloadUrl.await().toString()
    }

    suspend fun saveFcmToken(userId: String, token: String) {
        firestore.collection("users").document(userId)
            .collection("fcmTokens").document(token)
            .set(mapOf("lastUpdated" to FieldValue.serverTimestamp()))
            .await()
    }

    /**
     * Toggles a reaction. If the user already has [reactionType] on this signal,
     * remove it; otherwise switch (decrementing any old reaction count first).
     *
     * Uses `set(merge)` instead of `update` so that documents missing a
     * `confirmCount` / `disputeCount` / `thankCount` field don't fail.
     */
    suspend fun reactToSignal(signalId: String, userId: String, reactionType: String) {
        val reactionRef = signalCollection.document(signalId)
            .collection("reactions").document(userId)
        val signalRef = signalCollection.document(signalId)

        firestore.runTransaction { transaction ->
            val reactionDoc = transaction.get(reactionRef)
            val oldReaction = reactionDoc.getString("type")

            when {
                oldReaction == reactionType -> {
                    // Same reaction tapped twice → remove it.
                    transaction.delete(reactionRef)
                    transaction.set(
                        signalRef,
                        mapOf("${reactionType}Count" to FieldValue.increment(-1)),
                        com.google.firebase.firestore.SetOptions.merge()
                    )
                }
                else -> {
                    // If user had a different reaction, decrement it.
                    if (oldReaction != null) {
                        transaction.set(
                            signalRef,
                            mapOf("${oldReaction}Count" to FieldValue.increment(-1)),
                            com.google.firebase.firestore.SetOptions.merge()
                        )
                    }
                    // Set new reaction and increment its count.
                    transaction.set(reactionRef, mapOf("type" to reactionType))
                    transaction.set(
                        signalRef,
                        mapOf("${reactionType}Count" to FieldValue.increment(1)),
                        com.google.firebase.firestore.SetOptions.merge()
                    )
                }
            }
        }.await()
    }

    fun getUserReaction(signalId: String, userId: String): Flow<String?> = callbackFlow {
        val subscription = signalCollection.document(signalId)
            .collection("reactions").document(userId)
            .addSnapshotListener { snapshot, _ ->
                trySend(snapshot?.getString("type"))
            }
        awaitClose { subscription.remove() }
    }

    fun getSignal(signalId: String): Flow<Signal?> = callbackFlow {
        val subscription = signalCollection.document(signalId)
            .addSnapshotListener { snapshot, _ ->
                trySend(snapshot?.toObject(Signal::class.java))
            }
        awaitClose { subscription.remove() }
    }
}
