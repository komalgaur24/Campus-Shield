package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class UserRole(val label: String, val defaultDepartment: String, val isOfficial: Boolean) {
    STUDENT("Student", "Student Body", false),
    FACULTY("Faculty", "Academic Faculty", true),
    SECURITY("Security", "Campus Security", true),
    MEDICAL("Medical", "Medical Response Team", true),
    MAINTENANCE("Maintenance", "Facilities & Electrical", true),
    IT_SECURITY("IT Security", "Cybersecurity & IT", true),
    ADMINISTRATOR("Administrator", "Campus Safety Administration", true);

    companion object {
        fun fromLabel(raw: String?): UserRole =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: STUDENT
    }
}

enum class IncidentSeverity(val label: String, val rank: Int) {
    LOW("Low", 1),
    MODERATE("Moderate", 2),
    HIGH("High", 3),
    CRITICAL("Critical", 4);

    companion object {
        fun fromLabel(raw: String?): IncidentSeverity =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: MODERATE
    }
}

enum class IncidentStatus(val code: String, val displayLabel: String) {
    SUBMITTED("SUBMITTED", "Submitted — Awaiting Verification"),
    UNDER_VERIFICATION("UNDER_VERIFICATION", "Under Official Verification"),
    VERIFIED("VERIFIED", "Verified by Official"),
    DEPARTMENTS_NOTIFIED("DEPARTMENTS_NOTIFIED", "Departments Notified"),
    ACKNOWLEDGED("ACKNOWLEDGED", "Acknowledged"),
    ASSIGNED("ASSIGNED", "Responder Assigned"),
    IN_PROGRESS("IN_PROGRESS", "Response In Progress"),
    RESOLVED("RESOLVED", "Resolved"),
    CLOSED("CLOSED", "Closed"),
    REJECTED("REJECTED", "Rejected"),
    DUPLICATE("DUPLICATE", "Marked Duplicate"),
    NEEDS_MORE_INFORMATION("NEEDS_MORE_INFORMATION", "Needs More Info"),
    ESCALATED("ESCALATED", "Escalated");

    companion object {
        fun fromCode(raw: String?): IncidentStatus =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: SUBMITTED
    }
}

object IncidentCategories {
    val all = listOf(
        "Medical emergency",
        "Fire or smoke",
        "Theft",
        "Physical violence",
        "Harassment",
        "Suspicious activity",
        "Electrical hazard",
        "Infrastructure damage",
        "Laboratory accident",
        "Chemical spill",
        "Natural disaster",
        "Cybersecurity incident",
        "Network or IT failure",
        "Other campus safety concern"
    )
}

object AlarmTypes {
    val all = listOf(
        "Safety Check-In",
        "Shift Alert",
        "Curfew Reminder",
        "Emergency Drill",
        "Custom"
    )
}

data class AlarmToneOption(
    val id: String,
    val label: String,
    val description: String
)

object AlarmTones {
    val builtIn = listOf(
        AlarmToneOption("shield_pulse", "Shield Pulse", "Crisp dual-tone digital pulse"),
        AlarmToneOption("amber_chime", "Amber Chime", "Warm escalating check-in chime"),
        AlarmToneOption("campus_siren", "Campus Siren", "High-attention emergency cadence"),
        AlarmToneOption("calm_beacon", "Calm Beacon", "Gentle periodic reminder tone"),
        AlarmToneOption("system_default", "Device Default Alarm", "Uses Android system alarm sound")
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val role: String = UserRole.STUDENT.label,
    val department: String = UserRole.STUDENT.defaultDepartment,
    val campusId: String = "",
    val bio: String = "",
    val avatarColorHex: String = "#00D4FF",
    val avatarIcon: String = "shield",
    val accountVerified: Boolean = true,
    val themeMode: String = "system",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserPrivateInfo(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val recoveryEmail: String = "",
    val phone: String = "",
    val verificationCode: String = "",
    val recoveryRequestedAt: Timestamp? = null,
    val notifyIncidents: Boolean = true,
    val notifyAlarms: Boolean = true,
    val sharePreciseGps: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SafetyAlarm(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val hour: Long = 21L,
    val minute: Long = 0L,
    val enabled: Boolean = true,
    val repeatDays: List<String> = emptyList(),
    val soundId: String = "shield_pulse",
    val soundLabel: String = "Shield Pulse",
    val soundUri: String? = null,
    val vibrate: Boolean = true,
    val alarmType: String = "Safety Check-In",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Incident(
    @DocumentId val id: String = "",
    val incidentCode: String = "",
    val reporterId: String = "",
    val reporterName: String = "",
    val reporterRole: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "",
    val severity: String = "Moderate",
    val status: String = "SUBMITTED",
    val visibility: String = "campus",
    val building: String = "",
    val floor: String = "",
    val room: String = "",
    val zone: String = "",
    val landmark: String = "",
    val indoor: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Double? = null,
    val locationSource: String = "Manual Selection",
    val nearestMedical: String = "",
    val nearestExit: String = "",
    val nearestSecurity: String = "",
    val nearestAssembly: String = "",
    val evidenceCount: Long = 0L,
    val evidenceSummary: String = "",
    val evidenceHash: String = "",
    val agent1Category: String = "",
    val agent1Severity: String = "",
    val agent1Confidence: Double = 0.0,
    val agent1Summary: String = "",
    val agent1Status: String = "Pending",
    val agent2Priority: String = "",
    val agent2Department: String = "",
    val agent2ActionsText: String = "",
    val agent2Status: String = "Pending",
    val agent3NotificationTitle: String = "",
    val agent3NotificationBody: String = "",
    val agent3Status: String = "Pending",
    val assignedDepartment: String = "",
    val verifiedByUid: String = "",
    val verifiedByName: String = "",
    val verifiedByRole: String = "",
    val verificationRemarks: String = "",
    val acknowledgedByName: String = "",
    val responderNotes: String = "",
    @get:PropertyName("isDemo")
    @PropertyName("isDemo")
    val isDemo: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TimelineEvent(
    @DocumentId val id: String = "",
    val incidentId: String = "",
    val reporterId: String = "",
    val visibility: String = "campus",
    val actorId: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val action: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LandmarkTag(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val name: String = "",
    val category: String = "Safe Zone",
    val building: String = "",
    val floor: String = "",
    val notes: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val mapX: Double = 0.5,
    val mapY: Double = 0.5,
    val visibility: String = "campus",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedRoute(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val routeName: String = "",
    val shareCode: String = "",
    val visibility: String = "shared",
    val pointsJson: String = "[]",
    val totalDistanceMeters: Double = 0.0,
    val activeTracking: Boolean = false,
    val lastLat: Double? = null,
    val lastLng: Double? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class RoutePoint(
    val mapX: Float,
    val mapY: Float,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val label: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

@Keep
@IgnoreExtraProperties
data class CampusNotification(
    @DocumentId val id: String = "",
    val incidentId: String = "",
    val incidentCode: String = "",
    val senderId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "",
    val severity: String = "Moderate",
    val targetRole: String = "ALL",
    val visibility: String = "campus",
    val acknowledgedByIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class EvidenceAttachment(
    val id: String,
    val filename: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256Hash: String,
    val localPath: String,
    val isVideo: Boolean,
    val description: String = "",
    val capturedAtMs: Long = System.currentTimeMillis()
)

data class CampusBuilding(
    val id: String,
    val name: String,
    val shortCode: String,
    val zone: String,
    val mapX: Float,
    val mapY: Float,
    val widthFactor: Float,
    val heightFactor: Float,
    val height3D: Float,
    val latitude: Double,
    val longitude: Double,
    val floors: List<String>,
    val rooms: List<String>,
    val facilities: List<String>,
    val exits: List<String>,
    val assemblyPoint: String
)

data class EmergencyResource(
    val id: String,
    val name: String,
    val type: String, // Medical, Security, FireExit, Assembly
    val mapX: Float,
    val mapY: Float,
    val latitude: Double,
    val longitude: Double,
    val buildingName: String
)

data class NearestCampusFacilities(
    val nearestMedical: String,
    val nearestSecurity: String,
    val nearestExit: String,
    val nearestAssembly: String,
    val inferredBuilding: CampusBuilding?
)

/**
 * Fictional sample university campus (Northbridge Polytechnic Campus) for demonstration,
 * interactive 2D/3D map, and location intelligence.
 */
object CampusDataset {
    val buildings = listOf(
        CampusBuilding(
            id = "BLD-ACAD",
            name = "Academic Block",
            shortCode = "ACAD",
            zone = "Central Academic Core",
            mapX = 0.30f, mapY = 0.28f, widthFactor = 0.16f, heightFactor = 0.12f, height3D = 1.2f,
            latitude = 37.4228, longitude = -122.0852,
            floors = listOf("Ground Floor", "1st Floor", "2nd Floor", "3rd Floor"),
            rooms = listOf("Main Corridor", "Lecture Hall A1", "Seminar Room 204", "Dean Office"),
            facilities = listOf("AED Defibrillator", "First Aid Box", "Emergency Intercom"),
            exits = listOf("North Courtyard Exit", "East Atrium Exit"),
            assemblyPoint = "Central Quad Assembly Zone"
        ),
        CampusBuilding(
            id = "BLD-ADMIN",
            name = "Administration Block",
            shortCode = "ADMN",
            zone = "Central Academic Core",
            mapX = 0.52f, mapY = 0.22f, widthFactor = 0.14f, heightFactor = 0.10f, height3D = 1.0f,
            latitude = 37.4232, longitude = -122.0840,
            floors = listOf("Ground Floor", "1st Floor", "2nd Floor"),
            rooms = listOf("Reception Lobby", "Registrar Office", "Board Room"),
            facilities = listOf("Visitor Security Desk", "Fire Alarm Control Panel"),
            exits = listOf("Main Plaza Gate", "West Promenade Exit"),
            assemblyPoint = "Central Quad Assembly Zone"
        ),
        CampusBuilding(
            id = "BLD-LIB",
            name = "Library",
            shortCode = "LIB",
            zone = "Central Academic Core",
            mapX = 0.48f, mapY = 0.44f, widthFactor = 0.15f, heightFactor = 0.13f, height3D = 1.35f,
            latitude = 37.4221, longitude = -122.0842,
            floors = listOf("Ground Floor", "1st Floor", "2nd Floor", "Quiet Mezzanine"),
            rooms = listOf("Reading Commons", "Digital Archive", "Study Pod 3B"),
            facilities = listOf("Blue Light Intercom #4", "AED Station"),
            exits = listOf("South Glass Exit", "West Terrace Exit"),
            assemblyPoint = "Central Quad Assembly Zone"
        ),
        CampusBuilding(
            id = "BLD-CS",
            name = "Computer Science Block",
            shortCode = "CSB",
            zone = "Innovation North",
            mapX = 0.72f, mapY = 0.26f, widthFactor = 0.15f, heightFactor = 0.12f, height3D = 1.45f,
            latitude = 37.4230, longitude = -122.0828,
            floors = listOf("Ground Floor", "1st Floor", "2nd Floor", "Server Basement"),
            rooms = listOf("SOC Security Lab", "AI Systems Studio", "Data Center Cage"),
            facilities = listOf("CO2 Fire Suppression", "Cyber Incident Hotline"),
            exits = listOf("Innovation Plaza Exit", "North Service Exit"),
            assemblyPoint = "North Lawn Assembly Point"
        ),
        CampusBuilding(
            id = "BLD-ENG",
            name = "Engineering Laboratories",
            shortCode = "ENGL",
            zone = "Innovation North",
            mapX = 0.78f, mapY = 0.46f, widthFactor = 0.16f, heightFactor = 0.13f, height3D = 1.15f,
            latitude = 37.4219, longitude = -122.0823,
            floors = listOf("Ground Floor", "1st Floor", "2nd Floor"),
            rooms = listOf("Robotics Bay", "Chemical Bench 102", "High-Voltage Lab 204"),
            facilities = listOf("Eyewash & Safety Shower", "Spill Containment Kit", "Electrical Cutoff"),
            exits = listOf("North Stairwell Exit B", "Loading Bay Exit"),
            assemblyPoint = "North Lawn Assembly Point"
        ),
        CampusBuilding(
            id = "BLD-AUD",
            name = "Auditorium",
            shortCode = "AUD",
            zone = "South Commons",
            mapX = 0.24f, mapY = 0.50f, widthFactor = 0.15f, heightFactor = 0.12f, height3D = 1.1f,
            latitude = 37.4216, longitude = -122.0856,
            floors = listOf("Main Hall", "Balcony Level", "Backstage"),
            rooms = listOf("Main Stage", "AV Control Booth", "Foyer"),
            facilities = listOf("6 Emergency Push-Bar Exits", "AED Wall Unit"),
            exits = listOf("South West Foyer Doors", "Stage Rear Exit"),
            assemblyPoint = "South Amphitheater Lawn"
        ),
        CampusBuilding(
            id = "BLD-CAFE",
            name = "Cafeteria",
            shortCode = "CAFE",
            zone = "South Commons",
            mapX = 0.45f, mapY = 0.66f, widthFactor = 0.14f, heightFactor = 0.10f, height3D = 0.85f,
            latitude = 37.4209, longitude = -122.0844,
            floors = listOf("Ground Floor", "Patio Deck"),
            rooms = listOf("Dining Hall", "Kitchen Line", "Outdoor Patio"),
            facilities = listOf("Class-K Kitchen Suppression", "First Aid Station"),
            exits = listOf("Patio Double Doors", "East Walkway Exit"),
            assemblyPoint = "South Amphitheater Lawn"
        ),
        CampusBuilding(
            id = "BLD-HOSTEL",
            name = "Hostel",
            shortCode = "HST",
            zone = "Residential East",
            mapX = 0.76f, mapY = 0.74f, widthFactor = 0.16f, heightFactor = 0.13f, height3D = 1.55f,
            latitude = 37.4204, longitude = -122.0825,
            floors = listOf("Ground Floor", "1st Floor", "2nd Floor", "3rd Floor", "4th Floor"),
            rooms = listOf("Warden Desk", "Common Lounge", "East Wing Corridor"),
            facilities = listOf("24/7 Warden Post", "Emergency Safe Room"),
            exits = listOf("Main Residence Gate", "East Garden Fire Exit"),
            assemblyPoint = "East Sports Track Assembly"
        ),
        CampusBuilding(
            id = "BLD-SPORT",
            name = "Sports Complex",
            shortCode = "SPRT",
            zone = "Residential East",
            mapX = 0.50f, mapY = 0.84f, widthFactor = 0.18f, heightFactor = 0.11f, height3D = 0.95f,
            latitude = 37.4198, longitude = -122.0840,
            floors = listOf("Arena Level", "Upper Track"),
            rooms = listOf("Indoor Court", "Fitness Studio", "First Aid Bay"),
            facilities = listOf("Sports Trauma Kit", "AED Unit"),
            exits = listOf("South Stadium Gate", "Trackside Exit"),
            assemblyPoint = "East Sports Track Assembly"
        ),
        CampusBuilding(
            id = "BLD-MED",
            name = "Medical Centre",
            shortCode = "MED",
            zone = "West Gate",
            mapX = 0.18f, mapY = 0.74f, widthFactor = 0.13f, heightFactor = 0.11f, height3D = 0.9f,
            latitude = 37.4206, longitude = -122.0860,
            floors = listOf("Ground Floor", "Triage Wing"),
            rooms = listOf("Emergency Triage", "Ambulance Bay", "Pharmacy"),
            facilities = listOf("24/7 Paramedic Team", "Ambulance Dispatch", "Oxygen & Trauma Care"),
            exits = listOf("Ambulance Bay Entrance", "Main Clinic Door"),
            assemblyPoint = "South Amphitheater Lawn"
        ),
        CampusBuilding(
            id = "BLD-SEC",
            name = "Security Office",
            shortCode = "SEC",
            zone = "West Gate",
            mapX = 0.16f, mapY = 0.24f, widthFactor = 0.11f, heightFactor = 0.10f, height3D = 0.9f,
            latitude = 37.4231, longitude = -122.0862,
            floors = listOf("Command Ground"),
            rooms = listOf("24/7 Dispatch Center", "CCTV Operations", "Lost & Found"),
            facilities = listOf("Patrol Fleet", "Campus Siren Override", "Emergency Dispatch"),
            exits = listOf("Main Gate Guardhouse"),
            assemblyPoint = "Central Quad Assembly Zone"
        )
    )

    val resources = listOf(
        EmergencyResource("RES-MED-1", "Campus Medical Centre (24/7)", "Medical", 0.18f, 0.74f, 37.4206, -122.0860, "Medical Centre"),
        EmergencyResource("RES-SEC-1", "Security Dispatch Post Alpha", "Security", 0.16f, 0.24f, 37.4231, -122.0862, "Security Office"),
        EmergencyResource("RES-EXIT-1", "North Wing Fire Exit B", "FireExit", 0.85f, 0.43f, 37.4220, -122.0818, "Engineering Laboratories"),
        EmergencyResource("RES-EXIT-2", "South Foyer Emergency Exit", "FireExit", 0.24f, 0.56f, 37.4214, -122.0856, "Auditorium"),
        EmergencyResource("RES-ASM-1", "Central Quad Assembly Zone", "Assembly", 0.39f, 0.36f, 37.4225, -122.0847, "Library"),
        EmergencyResource("RES-ASM-2", "North Lawn Assembly Point", "Assembly", 0.72f, 0.16f, 37.4235, -122.0828, "Computer Science Block"),
        EmergencyResource("RES-ASM-3", "East Sports Track Assembly", "Assembly", 0.62f, 0.84f, 37.4198, -122.0832, "Sports Complex")
    )

    fun resolveNearestFacilities(
        buildingName: String,
        lat: Double? = null,
        lng: Double? = null
    ): NearestCampusFacilities {
        val matchedBuilding = buildings.firstOrNull { it.name.equals(buildingName, ignoreCase = true) }
            ?: if (lat != null && lng != null) {
                buildings.minByOrNull { haversineMeters(lat, lng, it.latitude, it.longitude) }
            } else {
                buildings.first()
            }

        val refLat = lat ?: matchedBuilding?.latitude ?: 37.4221
        val refLng = lng ?: matchedBuilding?.longitude ?: -122.0842

        val medDist = haversineMeters(refLat, refLng, 37.4206, -122.0860).toInt()
        val secDist = haversineMeters(refLat, refLng, 37.4231, -122.0862).toInt()

        val exitName = matchedBuilding?.exits?.firstOrNull() ?: "Main Campus Gate Exit"
        val assemblyName = matchedBuilding?.assemblyPoint ?: "Central Quad Assembly Zone"

        return NearestCampusFacilities(
            nearestMedical = "Medical Centre (${medDist}m)",
            nearestSecurity = "Security Office (${secDist}m)",
            nearestExit = exitName,
            nearestAssembly = assemblyName,
            inferredBuilding = matchedBuilding
        )
    }

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    fun precautionaryGuidanceFor(category: String): String = when {
        category.contains("Medical", ignoreCase = true) ->
            "Keep the person comfortable and still unless in immediate danger. Do not administer unprescribed medication. Wait at a visible entrance to guide paramedics."
        category.contains("Fire", ignoreCase = true) ->
            "Evacuate immediately via the nearest marked stairwell or fire exit. Never use elevators. Proceed to the designated assembly zone and stay clear of smoke."
        category.contains("Electrical", ignoreCase = true) || category.contains("Chemical", ignoreCase = true) ->
            "Maintain a safe perimeter and keep others away. Do not touch exposed wiring, panels, or unknown substances. Await qualified Maintenance or Hazmat responders."
        category.contains("Cyber", ignoreCase = true) || category.contains("Network", ignoreCase = true) ->
            "Do not power off affected terminals abruptly if volatile logs are needed; disconnect from suspicious networks and preserve screenshots for IT Security."
        category.contains("Theft", ignoreCase = true) || category.contains("Violence", ignoreCase = true) || category.contains("Suspicious", ignoreCase = true) ->
            "Prioritize personal safety and maintain a safe distance. Never confront suspects directly. Preserve the scene and wait for Campus Security."
        else ->
            "Move to a safe, well-lit location nearby. Follow official campus alerts and keep your phone reachable for verification follow-up."
    }
}
