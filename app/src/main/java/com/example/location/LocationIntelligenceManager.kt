package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.data.model.CampusDataset
import com.example.data.model.RoutePoint
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

data class CapturedLocation(
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Double?,
    val altitudeMeters: Double?,
    val bearing: Float?,
    val source: String,
    val capturedAtMs: Long = System.currentTimeMillis()
)

object LocationIntelligenceManager {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun captureCurrentLocation(context: Context): CapturedLocation {
        if (!hasLocationPermission(context)) {
            return CapturedLocation(
                latitude = null,
                longitude = null,
                accuracyMeters = null,
                altitudeMeters = null,
                bearing = null,
                source = "Location Permission Not Granted (Manual Selection)"
            )
        }
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val loc = client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
                ?: client.lastLocation.await()
            if (loc != null) {
                val quality = if (loc.accuracy <= 15f) "High Accuracy GPS" else "Coarse/Fused GPS"
                CapturedLocation(
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    accuracyMeters = loc.accuracy.toDouble(),
                    altitudeMeters = if (loc.hasAltitude()) loc.altitude else null,
                    bearing = if (loc.hasBearing()) loc.bearing else null,
                    source = quality
                )
            } else {
                CapturedLocation(
                    latitude = null,
                    longitude = null,
                    accuracyMeters = null,
                    altitudeMeters = null,
                    bearing = null,
                    source = "GPS Unavailable (Manual Building Selection)"
                )
            }
        } catch (e: Exception) {
            CapturedLocation(
                latitude = null,
                longitude = null,
                accuracyMeters = null,
                altitudeMeters = null,
                bearing = null,
                source = "Location Lookup Unavailable"
            )
        }
    }

    fun exportRouteAndLocationJson(
        ownerName: String,
        routeName: String,
        shareCode: String,
        points: List<RoutePoint>,
        totalDistanceMeters: Double,
        activeTracking: Boolean
    ): String {
        val arr = JSONArray()
        points.forEach { pt ->
            arr.put(
                JSONObject().apply {
                    put("mapX", pt.mapX.toDouble())
                    put("mapY", pt.mapY.toDouble())
                    pt.latitude?.let { put("lat", it) }
                    pt.longitude?.let { put("lng", it) }
                    put("label", pt.label)
                    put("timestampMs", pt.timestampMs)
                }
            )
        }
        val latest = points.lastOrNull()
        return JSONObject().apply {
            put("app", "CampusShield AI")
            put("type", "campus_route_share")
            put("shareCode", shareCode)
            put("ownerName", ownerName)
            put("routeName", routeName)
            put("activeTracking", activeTracking)
            put("totalDistanceMeters", totalDistanceMeters)
            if (latest != null) {
                put("currentLocation", JSONObject().apply {
                    put("mapX", latest.mapX.toDouble())
                    put("mapY", latest.mapY.toDouble())
                    latest.latitude?.let { put("lat", it) }
                    latest.longitude?.let { put("lng", it) }
                    put("label", latest.label)
                })
            }
            put("points", arr)
        }.toString(2)
    }

    fun parsePointsJson(jsonText: String): List<RoutePoint> {
        return try {
            val trimmed = jsonText.trim()
            val array = if (trimmed.startsWith("{")) {
                val obj = JSONObject(trimmed)
                obj.optJSONArray("points") ?: JSONArray().apply {
                    obj.optJSONObject("currentLocation")?.let { put(it) }
                }
            } else {
                JSONArray(trimmed)
            }
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    add(
                        RoutePoint(
                            mapX = item.optDouble("mapX", 0.5).toFloat().coerceIn(0.05f, 0.95f),
                            mapY = item.optDouble("mapY", 0.5).toFloat().coerceIn(0.05f, 0.95f),
                            latitude = if (item.has("lat")) item.optDouble("lat") else null,
                            longitude = if (item.has("lng")) item.optDouble("lng") else null,
                            label = item.optString("label", "Checkpoint ${i + 1}"),
                            timestampMs = item.optLong("timestampMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodePointsArray(points: List<RoutePoint>): String {
        val arr = JSONArray()
        points.forEach { pt ->
            arr.put(
                JSONObject().apply {
                    put("mapX", pt.mapX.toDouble())
                    put("mapY", pt.mapY.toDouble())
                    pt.latitude?.let { put("lat", it) }
                    pt.longitude?.let { put("lng", it) }
                    put("label", pt.label)
                    put("timestampMs", pt.timestampMs)
                }
            )
        }
        return arr.toString()
    }

    fun computeRouteDistanceMeters(points: List<RoutePoint>): Double {
        if (points.size < 2) return 0.0
        var total = 0.0
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            total += if (a.latitude != null && a.longitude != null && b.latitude != null && b.longitude != null) {
                CampusDataset.haversineMeters(a.latitude, a.longitude, b.latitude, b.longitude)
            } else {
                val dx = (b.mapX - a.mapX) * 650.0
                val dy = (b.mapY - a.mapY) * 650.0
                kotlin.math.sqrt(dx * dx + dy * dy)
            }
        }
        return total
    }
}
