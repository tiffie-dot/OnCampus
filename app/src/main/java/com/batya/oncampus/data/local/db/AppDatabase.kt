package com.batya.oncampus.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.batya.oncampus.data.local.dao.SignalDao
import com.batya.oncampus.data.local.entity.SignalEntity

@Database(
    entities = [SignalEntity::class],
    version = 3,           // bumped: added imageUrl
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun signalDao(): SignalDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "oncampus_database"
                )
                    // Cache will be rebuilt from Firestore on next sync, so a
                    // destructive migration is acceptable for a first release.
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
