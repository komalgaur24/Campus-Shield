package com.example.data.firebase

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.data.model.CampusDataset
import com.example.data.model.Incident
import com.example.data.model.IncidentCategories
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File

data class Agent1Output(
    val category: String,
    val severity: String,
    val confidence: Double,
    val summary: String,
    val missingInfo: List<String>,
    val requiresHumanReview: Boolean,
    val reviewPriority: String
)

data class Agent2Output(
    val priority: String,
    val recommendedDepartment: String,
    val actions: List<String>,
    val precautionaryGuidance: String,
    val escalationRequired: Boolean
)

data class Agent3Output(
    val notificationTitle: String,
    val notificationBody: String,
    val targetDepartments: List<String>,
    val slaMinutes: Int
)

class AgentPipelineRepository {
    companion object {
        private const val TAG = "AgentPipeline"
        private const val MODEL_NAME = "gemini-3.8-flash"
    }

    private val agent1Schema = Schema.obj(
        properties = mapOf(
            "category" to Schema.enumeration(
                values = IncidentCategories.all,
                description = "Best matching incident category"
            ),
            "severity" to Schema.enumeration(
                values = listOf("Low", "Moderate", "High", "Critical"),
                description = "Incident severity level"
            ),
            "confidence" to Schema.double(description = "Classification confidence between 0.0 and 1.0"),
            "summary" to Schema.string(description = "Concise structured assessment without claiming media proves an event"),
            "missingInfo" to Schema.array(
                items = Schema.string(),
                description = "Missing or ambiguous details officials should check"
            ),
            "requiresHumanReview" to Schema.boolean(description = "Whether human verification is needed"),
            "reviewPriority" to Schema.enumeration(
                values = listOf("Standard", "Elevated", "Immediate"),
                description = "Official verification queue priority"
            )
        )
    )

    private val agent2Schema = Schema.obj(
        properties = mapOf(
            "priority" to Schema.enumeration(
                values = listOf("Low", "Moderate", "High", "Critical"),
                description = "Response priority"
            ),
            "recommendedDepartment" to Schema.string(description = "Primary response team/department"),
            "actions" to Schema.array(
                items = Schema.string(),
                description = "Prioritized step-by-step response actions aligned with safe institutional procedures"
            ),
            "precautionaryGuidance" to Schema.string(description = "Safe precautionary guidance for the reporter while awaiting verification"),
            "escalationRequired" to Schema.boolean(description = "Whether automatic escalation timer is needed")
        )
    )

    private val agent3Schema = Schema.obj(
        properties = mapOf(
            "notificationTitle" to Schema.string(description = "Concise official alert headline"),
            "notificationBody" to Schema.string(description = "Actionable dispatch summary with location and verification state"),
            "targetDepartments" to Schema.array(
                items = Schema.string(),
                description = "Departments to notify upon official verification"
            ),
            "slaMinutes" to Schema.integer(description = "Acknowledgement SLA in minutes")
        )
    )

    private val agent1Model by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = agent1Schema
            }
        )
    }

    private val agent2Model by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = agent2Schema
            }
        )
    }

    private val agent3Model by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = agent3Schema
            }
        )
    }

    suspend fun runAgent1(incident: Incident, imageFilePath: String?): Result<Agent1Output> {
        return try {
            val bitmap: Bitmap? = imageFilePath?.let { path ->
                withContext(Dispatchers.IO) { decodeScaledBitmap(path) }
            }
            val promptText = buildString {
                appendLine("You are Agent 1 (Incident Detection & Classification) in CampusShield AI.")
                appendLine("Analyze the report objectively. Never claim an image proves an incident; note visible indicators for human review.")
                appendLine("Title: ${incident.title}")
                appendLine("Reporter category: ${incident.category}")
                appendLine("Reporter severity: ${incident.severity}")
                appendLine("Description: ${incident.description}")
                appendLine("Location: Building=${incident.building}, Floor=${incident.floor}, Room=${incident.room}, Zone=${incident.zone}, Landmark=${incident.landmark}, Indoor=${incident.indoor}")
                appendLine("GPS Accuracy: ${incident.accuracyMeters ?: "Unavailable"}m | Source: ${incident.locationSource}")
                appendLine("Attached evidence count: ${incident.evidenceCount}")
            }

            val response = withTimeout(60_000L) {
                if (bitmap != null) {
                    agent1Model.generateContent(
                        content {
                            image(bitmap)
                            text(promptText)
                        }
                    )
                } else {
                    agent1Model.generateContent(promptText)
                }
            }
            val rawJson = response.text ?: throw IllegalStateException("Agent 1 returned empty response.")
            val json = JSONObject(rawJson)
            val missingArr = json.optJSONArray("missingInfo")
            val missingList = buildList {
                if (missingArr != null) {
                    for (i in 0 until missingArr.length()) add(missingArr.optString(i))
                }
            }
            Result.success(
                Agent1Output(
                    category = json.optString("category", incident.category),
                    severity = json.optString("severity", incident.severity),
                    confidence = json.optDouble("confidence", 0.85).coerceIn(0.0, 1.0),
                    summary = json.optString("summary", incident.description),
                    missingInfo = missingList,
                    requiresHumanReview = json.optBoolean("requiresHumanReview", true),
                    reviewPriority = json.optString("reviewPriority", "Elevated")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Agent 1 timed out", e)
            Result.failure(Exception("Agent 1 timed out after 60s. Please retry.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Agent 1 failed", e)
            Result.failure(e)
        }
    }

    suspend fun runAgent2(incident: Incident, agent1: Agent1Output): Result<Agent2Output> {
        return try {
            val facilities = CampusDataset.resolveNearestFacilities(
                incident.building,
                incident.latitude,
                incident.longitude
            )
            val promptText = buildString {
                appendLine("You are Agent 2 (Response Planning) in CampusShield AI.")
                appendLine("Based on Agent 1's output and campus facilities, prepare a safe, approved action plan.")
                appendLine("Do NOT invent unsafe medical, firefighting, or hazardous material interventions; emphasize official verification.")
                appendLine("Category: ${agent1.category} | Severity: ${agent1.severity} | Summary: ${agent1.summary}")
                appendLine("Location: ${incident.building}, ${incident.floor}, ${incident.room}, ${incident.zone}")
                appendLine("Nearest Medical: ${facilities.nearestMedical}")
                appendLine("Nearest Security: ${facilities.nearestSecurity}")
                appendLine("Nearest Exit: ${facilities.nearestExit}")
                appendLine("Assembly Point: ${facilities.nearestAssembly}")
            }

            val response = withTimeout(60_000L) {
                agent2Model.generateContent(promptText)
            }
            val rawJson = response.text ?: throw IllegalStateException("Agent 2 returned empty response.")
            val json = JSONObject(rawJson)
            val actionsArr = json.optJSONArray("actions")
            val actionsList = buildList {
                if (actionsArr != null) {
                    for (i in 0 until actionsArr.length()) add(actionsArr.optString(i))
                }
            }
            Result.success(
                Agent2Output(
                    priority = json.optString("priority", agent1.severity),
                    recommendedDepartment = json.optString("recommendedDepartment", "Campus Security"),
                    actions = actionsList,
                    precautionaryGuidance = json.optString(
                        "precautionaryGuidance",
                        CampusDataset.precautionaryGuidanceFor(agent1.category)
                    ),
                    escalationRequired = json.optBoolean("escalationRequired", agent1.severity == "Critical" || agent1.severity == "High")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Agent 2 timed out", e)
            Result.failure(Exception("Agent 2 timed out after 60s.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Agent 2 failed", e)
            Result.failure(e)
        }
    }

    suspend fun runAgent3(incident: Incident, agent1: Agent1Output, agent2: Agent2Output): Result<Agent3Output> {
        return try {
            val promptText = buildString {
                appendLine("You are Agent 3 (Communication & Coordination) in CampusShield AI.")
                appendLine("Prepare concise departmental dispatch notifications for when an authorized official verifies this incident.")
                appendLine("Keep clear that current status is SUBMITTED — AWAITING OFFICIAL VERIFICATION.")
                appendLine("Incident Code: ${incident.incidentCode}")
                appendLine("Category: ${agent1.category} | Severity: ${agent1.severity}")
                appendLine("Location: ${incident.building}, ${incident.floor}, ${incident.room}")
                appendLine("Recommended Primary Dept: ${agent2.recommendedDepartment}")
                appendLine("Action Plan Summary: ${agent2.actions.joinToString("; ")}")
            }

            val response = withTimeout(60_000L) {
                agent3Model.generateContent(promptText)
            }
            val rawJson = response.text ?: throw IllegalStateException("Agent 3 returned empty response.")
            val json = JSONObject(rawJson)
            val deptsArr = json.optJSONArray("targetDepartments")
            val deptsList = buildList {
                if (deptsArr != null) {
                    for (i in 0 until deptsArr.length()) add(deptsArr.optString(i))
                }
            }
            Result.success(
                Agent3Output(
                    notificationTitle = json.optString("notificationTitle", "${agent1.severity.uppercase()} ALERT — ${incident.incidentCode}"),
                    notificationBody = json.optString("notificationBody", "${agent1.category} at ${incident.building} (${incident.floor}). Awaiting official verification."),
                    targetDepartments = deptsList.ifEmpty { listOf(agent2.recommendedDepartment, "Campus Security") },
                    slaMinutes = json.optInt("slaMinutes", if (agent1.severity == "Critical") 3 else 10)
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Agent 3 timed out", e)
            Result.failure(Exception("Agent 3 timed out after 60s.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Agent 3 failed", e)
            Result.failure(e)
        }
    }

    private fun decodeScaledBitmap(path: String): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        val maxDim = maxOf(opts.outWidth, opts.outHeight)
        var sample = 1
        while (maxDim / sample > 1024) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(path, decodeOpts)
    }
}
