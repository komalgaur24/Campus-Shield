package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pending_incidents")
data class PendingIncidentDraftEntity(
    @PrimaryKey val localId: String,
    val title: String,
    val description: String,
    val category: String,
    val severity: String,
    val building: String,
    val floor: String,
    val room: String,
    val zone: String,
    val landmark: String,
    val indoor: Boolean,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Double?,
    val locationSource: String,
    val evidenceJson: String,
    val evidenceCount: Int,
    val evidenceHash: String,
    val syncStatus: String = "PENDING_SYNC", // DRAFT, PENDING_SYNC, FAILED
    val lastError: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_alarms")
data class LocalAlarmEntity(
    @PrimaryKey val alarmId: String,
    val userId: String,
    val title: String,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean,
    val repeatDaysCsv: String,
    val soundId: String,
    val soundLabel: String,
    val soundUri: String?,
    val vibrate: Boolean,
    val alarmType: String,
    val note: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_landmarks")
data class LocalLandmarkEntity(
    @PrimaryKey val landmarkId: String,
    val ownerId: String,
    val ownerName: String,
    val name: String,
    val category: String,
    val building: String,
    val floor: String,
    val notes: String,
    val latitude: Double?,
    val longitude: Double?,
    val mapX: Double,
    val mapY: Double,
    val synced: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_routes")
data class LocalRouteEntity(
    @PrimaryKey val routeId: String,
    val ownerId: String,
    val ownerName: String,
    val routeName: String,
    val shareCode: String,
    val pointsJson: String,
    val totalDistanceMeters: Double,
    val activeTracking: Boolean,
    val lastLat: Double?,
    val lastLng: Double?,
    val updatedAtMs: Long = System.currentTimeMillis()
)
