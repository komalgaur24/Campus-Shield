package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingIncidentDao {
    @Query("SELECT * FROM pending_incidents ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<PendingIncidentDraftEntity>>

    @Query("SELECT * FROM pending_incidents WHERE syncStatus != 'DRAFT'")
    suspend fun getPendingQueue(): List<PendingIncidentDraftEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: PendingIncidentDraftEntity)

    @Query("DELETE FROM pending_incidents WHERE localId = :localId")
    suspend fun deleteById(localId: String)
}

@Dao
interface LocalAlarmDao {
    @Query("SELECT * FROM local_alarms WHERE userId = :userId ORDER BY hour ASC, minute ASC")
    fun observeByUser(userId: String): Flow<List<LocalAlarmEntity>>

    @Query("SELECT * FROM local_alarms WHERE alarmId = :alarmId LIMIT 1")
    suspend fun getById(alarmId: String): LocalAlarmEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(alarm: LocalAlarmEntity)

    @Query("DELETE FROM local_alarms WHERE alarmId = :alarmId")
    suspend fun deleteById(alarmId: String)
}

@Dao
interface LocalLandmarkDao {
    @Query("SELECT * FROM local_landmarks ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<LocalLandmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(landmark: LocalLandmarkEntity)

    @Query("DELETE FROM local_landmarks WHERE landmarkId = :landmarkId")
    suspend fun deleteById(landmarkId: String)
}

@Dao
interface LocalRouteDao {
    @Query("SELECT * FROM local_routes WHERE ownerId = :ownerId ORDER BY updatedAtMs DESC")
    fun observeByUser(ownerId: String): Flow<List<LocalRouteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(route: LocalRouteEntity)

    @Query("DELETE FROM local_routes WHERE routeId = :routeId")
    suspend fun deleteById(routeId: String)
}
