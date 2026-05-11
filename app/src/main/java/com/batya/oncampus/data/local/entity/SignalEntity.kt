package com.batya.oncampus.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.batya.oncampus.data.model.Signal

/**
 * Room entity that mirrors a [Signal] for offline cache.
 *
 * IMPORTANT: this MUST stay in sync with [Signal] field-by-field.
 * The `isExpired` boolean was removed because expiry is computed from
 * `expiryTimestamp` at read time, not stored.
 */
@Entity(tableName = "signals")
data class SignalEntity(
    @PrimaryKey
    val id: String,
    val text: String,
    val category: String,
    val campusId: String,
    val timestamp: Long,
    val expiryTimestamp: Long,
    val userId: String,
    val latitude: Double?,
    val longitude: Double?,
    val confirmCount: Int,
    val disputeCount: Int,
    val thankCount: Int,
    val imageUrl: String = ""
) {
    fun toDomain(): Signal = Signal(
        id = id,
        text = text,
        category = category,
        campusId = campusId,
        timestamp = timestamp,
        expiryTimestamp = expiryTimestamp,
        userId = userId,
        latitude = latitude,
        longitude = longitude,
        confirmCount = confirmCount,
        disputeCount = disputeCount,
        thankCount = thankCount,
        imageUrl = imageUrl
    )

    companion object {
        fun fromDomain(signal: Signal): SignalEntity = SignalEntity(
            id = signal.id,
            text = signal.text,
            category = signal.category,
            campusId = signal.campusId,
            timestamp = signal.timestamp,
            expiryTimestamp = signal.expiryTimestamp,
            userId = signal.userId,
            latitude = signal.latitude,
            longitude = signal.longitude,
            confirmCount = signal.confirmCount,
            disputeCount = signal.disputeCount,
            thankCount = signal.thankCount,
            imageUrl = signal.imageUrl
        )
    }
}
