package com.example

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.firebase.Agent1Output
import com.example.data.firebase.AgentPipelineRepository
import com.example.data.firebase.configureAppCheck
import com.example.data.model.Incident
import com.example.data.model.IncidentSeverity
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale

/**
 * Android instrumented runner for evaluating the REAL AgentPipelineRepository.runAgent1(...)
 * on an Android device or emulator with Firebase App Check + network access.
 *
 * Run via:
 *   gradle :app:connectedDebugAndroidTest \
 *     -Pandroid.testInstrumentationRunnerArguments.class=com.example.Agent1EvaluationInstrumentedTest \
 *     -Pandroid.testInstrumentationRunnerArguments.firebase_appcheck_debug_token=<YOUR_DEBUG_TOKEN>
 */
@RunWith(AndroidJUnit4::class)
class Agent1EvaluationInstrumentedTest {

    data class EvalSample(
        val id: String,
        val title: String,
        val description: String,
        val building: String,
        val floor: String,
        val room: String,
        val locationSource: String,
        val expectedCategory: String,
        val expectedSeverity: String
    )

    data class EvalResult(
        val sample: EvalSample,
        val predictedCategory: String,
        val predictedSeverity: String,
        val confidence: Double,
        val durationMs: Long,
        val success: Boolean,
        val errorMessage: String?
    )

    @Test
    fun evaluateAgent1LiveOnDevice() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val args = InstrumentationRegistry.getArguments()
        val debugToken = args.getString("firebase_appcheck_debug_token")
        val launchIntent = if (!debugToken.isNullOrBlank()) {
            Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", debugToken)
        } else {
            null
        }
        configureAppCheck(context, launchIntent)

        val jsonText = context.assets
            .open("agent1_eval_dataset.json")
            .bufferedReader()
            .use { it.readText() }

        val root = JSONObject(jsonText)
        val catJson = root.getJSONObject("metadata").getJSONArray("categories")
        val targetCategories = buildList {
            for (i in 0 until catJson.length()) add(catJson.getString(i))
        }

        val reportsArray = root.getJSONArray("reports")
        val samples = buildList {
            for (i in 0 until reportsArray.length()) {
                val obj = reportsArray.getJSONObject(i)
                add(
                    EvalSample(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        description = obj.getString("description"),
                        building = obj.optString("building", ""),
                        floor = obj.optString("floor", ""),
                        room = obj.optString("room", ""),
                        locationSource = obj.optString("locationSource", "Unknown"),
                        expectedCategory = obj.getString("expectedCategory"),
                        expectedSeverity = obj.getString("expectedSeverity")
                    )
                )
            }
        }

        val repo = AgentPipelineRepository()
        val results = mutableListOf<EvalResult>()

        samples.forEach { sample ->
            val incident = Incident(
                incidentCode = sample.id,
                title = sample.title,
                description = sample.description,
                category = "",
                severity = "",
                building = sample.building,
                floor = sample.floor,
                room = sample.room,
                locationSource = sample.locationSource,
                evidenceCount = 0L
            )

            val startNs = System.nanoTime()
            val outcome: Result<Agent1Output> = repo.runAgent1(incident, imageFilePath = null)
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

            if (outcome.isSuccess) {
                val out = outcome.getOrThrow()
                results += EvalResult(sample, out.category, out.severity, out.confidence, elapsedMs, true, null)
            } else {
                results += EvalResult(
                    sample,
                    "ERROR",
                    "ERROR",
                    0.0,
                    elapsedMs,
                    false,
                    outcome.exceptionOrNull()?.message ?: "Unknown failure"
                )
            }
        }

        val report = formatReport(targetCategories, results)
        println(report)
        File(context.filesDir, "agent1_eval_report.txt").writeText(report)

        if (results.none { it.success }) {
            fail("Agent 1 evaluation failed on all ${results.size} reports. First error: ${results.firstOrNull()?.errorMessage}")
        }
    }

    private fun formatReport(
        targetCategories: List<String>,
        results: List<EvalResult>
    ): String {
        val sb = StringBuilder()
        val total = results.size
        val succeeded = results.filter { it.success }
        val failed = results.filter { !it.success }

        sb.appendLine("=== CAMPUS SHIELD AI — AGENT 1 REAL EVALUATION REPORT ===")
        sb.appendLine("Total reports: $total | Succeeded: ${succeeded.size} | Failed/Blocked: ${failed.size}")
        sb.appendLine()
        sb.appendLine("ID | Expected Cat | Predicted Cat | Expected Sev | Predicted Sev | Conf | Time(ms) | Error")
        results.forEach { r ->
            sb.appendLine(
                "${r.sample.id} | ${r.sample.expectedCategory} | ${r.predictedCategory} | " +
                    "${r.sample.expectedSeverity} | ${r.predictedSeverity} | " +
                    "${String.format(Locale.US, "%.2f", r.confidence)} | ${r.durationMs} | ${r.errorMessage ?: "-"}"
            )
        }
        sb.appendLine()

        if (succeeded.isEmpty()) return sb.toString()

        val extraCats = succeeded.map { it.predictedCategory }.filter { it !in targetCategories }.distinct()
        val colCategories = targetCategories + extraCats
        val matrix = Array(targetCategories.size) { IntArray(colCategories.size) }
        results.forEach { r ->
            val rIdx = targetCategories.indexOf(r.sample.expectedCategory)
            val cIdx = colCategories.indexOf(r.predictedCategory)
            if (rIdx >= 0 && cIdx >= 0) matrix[rIdx][cIdx]++
        }

        sb.appendLine("=== CATEGORY CONFUSION MATRIX (Rows=Expected, Cols=Predicted) ===")
        sb.appendLine("Expected \\ Predicted | " + colCategories.joinToString(" | "))
        targetCategories.forEachIndexed { rIdx, cat ->
            sb.appendLine("$cat | " + matrix[rIdx].joinToString(" | "))
        }
        sb.appendLine()

        sb.appendLine("=== PER-CATEGORY PRECISION, RECALL, F1 ===")
        var f1Sum = 0.0
        targetCategories.forEach { cat ->
            val tp = succeeded.count { it.sample.expectedCategory == cat && it.predictedCategory == cat }
            val fp = succeeded.count { it.sample.expectedCategory != cat && it.predictedCategory == cat }
            val fn = results.count { it.sample.expectedCategory == cat && it.predictedCategory != cat }
            val precision = if (tp + fp == 0) 0.0 else tp.toDouble() / (tp + fp)
            val recall = if (tp + fn == 0) 0.0 else tp.toDouble() / (tp + fn)
            val f1 = if (precision + recall == 0.0) 0.0 else 2.0 * precision * recall / (precision + recall)
            f1Sum += f1
            sb.appendLine(
                "$cat: P=${String.format(Locale.US, "%.3f", precision)}, " +
                    "R=${String.format(Locale.US, "%.3f", recall)}, " +
                    "F1=${String.format(Locale.US, "%.3f", f1)} (TP=$tp, FP=$fp, FN=$fn)"
            )
        }
        val overallAcc = results.count { it.predictedCategory == it.sample.expectedCategory }.toDouble() / total
        val macroF1 = f1Sum / targetCategories.size
        sb.appendLine("Overall Category Accuracy: ${String.format(Locale.US, "%.3f", overallAcc)}")
        sb.appendLine("Macro F1 (7 categories): ${String.format(Locale.US, "%.3f", macroF1)}")
        sb.appendLine()

        var sevExact = 0
        var underTriage = 0
        var overTriage = 0
        succeeded.forEach { r ->
            val expRank = IncidentSeverity.fromLabel(r.sample.expectedSeverity).rank
            val predRank = IncidentSeverity.fromLabel(r.predictedSeverity).rank
            when {
                predRank == expRank -> sevExact++
                predRank < expRank -> underTriage++
                else -> overTriage++
            }
        }
        sb.appendLine("=== SEVERITY EVALUATION (on ${succeeded.size} completed predictions) ===")
        sb.appendLine("Severity Accuracy: ${String.format(Locale.US, "%.3f", sevExact.toDouble() / succeeded.size)} ($sevExact/${succeeded.size})")
        sb.appendLine("Under-triage count: $underTriage")
        sb.appendLine("Over-triage count: $overTriage")
        sb.appendLine()

        val failures = results.filter {
            !it.success ||
                it.predictedCategory != it.sample.expectedCategory ||
                it.predictedSeverity != it.sample.expectedSeverity
        }.sortedByDescending { r ->
            if (!r.success) 100
            else {
                val expRank = IncidentSeverity.fromLabel(r.sample.expectedSeverity).rank
                val predRank = IncidentSeverity.fromLabel(r.predictedSeverity).rank
                val underGap = (expRank - predRank).coerceAtLeast(0)
                val catPenalty = if (r.predictedCategory != r.sample.expectedCategory) 5 else 0
                val sevPenalty = kotlin.math.abs(expRank - predRank)
                underGap * 4 + catPenalty + sevPenalty
            }
        }
        sb.appendLine("=== TOP 5 WORST FAILURES ===")
        failures.take(5).forEachIndexed { idx, r ->
            sb.appendLine(
                "${idx + 1}. [${r.sample.id}] \"${r.sample.title} — ${r.sample.description}\" | " +
                    "Expected=(${r.sample.expectedCategory}, ${r.sample.expectedSeverity}) | " +
                    "Predicted=(${r.predictedCategory}, ${r.predictedSeverity}, conf=${String.format(Locale.US, "%.2f", r.confidence)})"
            )
        }
        sb.appendLine()

        val times = results.map { it.durationMs }
        sb.appendLine("=== LATENCY ===")
        sb.appendLine("Average processing time per report: ${String.format(Locale.US, "%.1f", times.average())} ms")
        sb.appendLine("Max processing time per report: ${times.maxOrNull() ?: 0L} ms")
        return sb.toString()
    }
}
