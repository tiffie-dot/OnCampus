package com.batya.oncampus.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.batya.oncampus.data.local.entity.SignalEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SignalDao {

    /** All signals (used internally for cache sync, NOT for the UI feed). */
    @Query("SELECT * FROM signals ORDER BY timestamp DESC")
    fun getAllSignals(): Flow<List<SignalEntity>>

    /** Campus-scoped feed — what the UI should subscribe to. */
    @Query("SELECT * FROM signals WHERE campusId = :campusId ORDER BY timestamp DESC")
    fun getSignalsByCampus(campusId: String): Flow<List<SignalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSignals(signals: List<SignalEntity>)

    /** Replace cache for one campus only — never wipe other campuses. */
    @Query("DELETE FROM signals WHERE campusId = :campusId")
    suspend fun deleteByCampus(campusId: String)

    @Transaction
    suspend fun refreshSignalsForCampus(campusId: String, signals: List<SignalEntity>) {
        deleteByCampus(campusId)
        insertSignals(signals)
    }
}
