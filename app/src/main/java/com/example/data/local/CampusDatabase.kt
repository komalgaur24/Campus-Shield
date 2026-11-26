package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PendingIncidentDraftEntity::class,
        LocalAlarmEntity::class,
        LocalLandmarkEntity::class,
        LocalRouteEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CampusDatabase : RoomDatabase() {
    abstract fun pendingIncidentDao(): PendingIncidentDao
    abstract fun localAlarmDao(): LocalAlarmDao
    abstract fun localLandmarkDao(): LocalLandmarkDao
    abstract fun localRouteDao(): LocalRouteDao

    companion object {
        @Volatile
        private var INSTANCE: CampusDatabase? = null

        fun getInstance(context: Context): CampusDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CampusDatabase::class.java,
                    "campus_shield_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
