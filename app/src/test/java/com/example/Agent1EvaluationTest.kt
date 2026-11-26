package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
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
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale

/**
 * Sends every report in src/test/resources/agent1_eval_dataset.json through the REAL
 * AgentPipelineRepository.runAgent1(...) implementation (no copied logic, no mocks) and
 * prints full classification & severity evaluation metrics.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Agent1EvaluationTest {

    data class EvalSample(
        val id: String,
        val title: String,
        val description: String,
        val building: String,
        val floor: String,
        val room: String,
        val locationSource: String,
        val expectedCategory: String,
        val expectedSeverity: String,
        val tags: List<String>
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
    fun evaluateAgent1OnHandLabelledDataset() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val debugToken = System.getenv("FIREBASE_APPCHECK_DEBUG_TOKEN")
            ?: System.getProperty("firebase.appcheck.debug.token")
        val launchIntent = if (!debugToken.isNullOrBlank()) {
            Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", debugToken)
        } else {
            null
        }
        configureAppCheck(context, launchIntent)

        val jsonText = javaClass.classLoader!!
            .getResourceAsStream("agent1_eval_dataset.json")
            ?.bufferedReader()
            ?.use { it.readText() }
            ?: error("Could not load agent1_eval_dataset.json from test resources")

        val root = JSONObject(jsonText)
        val targetCategoriesJson = root.getJSONObject("metadata").getJSONArray("categories")
        val targetCategories = buildList {
            for (i in 0 until targetCategoriesJson.length()) {
                add(targetCategoriesJson.getString(i))
            }
        }

        val reportsArray = root.getJSONArray("reports")
        val samples = buildList {
            for (i in 0 until reportsArray.length()) {
                val obj = reportsArray.getJSONObject(i)
                val tagsArr = obj.optJSONArray("tags")
                val tags = buildList {
                    if (tagsArr != null) {
                        for (t in 0 until tagsArr.length()) add(tagsArr.getString(t))
                    }
                }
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
                        expectedSeverity = obj.getString("expectedSeverity"),
                        tags = tags
                    )
                )
            }
        }

        val repo = AgentPipelineRepository()
        val results = mutableListOf<EvalResult>()

        samples.forEach { sample ->
            // Leave category and severity blank so expected labels are NOT leaked into Agent 1's prompt.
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
                results += EvalResult(
                    sample = sample,
                    predictedCategory = out.category,
                    predictedSeverity = out.severity,
                    confidence = out.confidence,
                    durationMs = elapsedMs,
                    success = true,
                    errorMessage = null
                )
            } else {
                results += EvalResult(
                    sample = sample,
                    predictedCategory = "ERROR",
                    predictedSeverity = "ERROR",
                    confidence = 0.0,
                    durationMs = elapsedMs,
                    success = false,
                    errorMessage = outcome.exceptionOrNull()?.message ?: "Unknown failure"
                )
            }
        }

        val report = formatReport(targetCategories, results)
        println(report)
        File("build/reports/agent1_eval_report.txt").apply {
            parentFile?.mkdirs()
            writeText(report)
        }

        val successCount = results.count { it.success }
        if (successCount == 0) {
            val firstError = results.firstOrNull()?.errorMessage ?: "Unknown error"
            fail("Agent 1 live evaluation failed on all ${results.size} reports. First error: $firstError")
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

        if (succeeded.isEmpty()) {
            sb.appendLine("No predictions succeeded; metrics NOT COMPUTED.")
            return sb.toString()
        }

        // Confusion matrix: rows = expected targetCategories, cols = targetCategories + OTHER_OR_ERROR
        val extraCats = succeeded.map { it.predictedCategory }.filter { it !in targetCategories }.distinct()
        val colCategories = targetCategories + extraCats
        val matrix = Array(targetCategories.size) { IntArray(colCategories.size) }
        results.forEach { r ->
            val rowIdx = targetCategories.indexOf(r.sample.expectedCategory)
            val colIdx = colCategories.indexOf(r.predictedCategory)
            if (rowIdx >= 0 && colIdx >= 0) {
                matrix[rowIdx][colIdx]++
            }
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
        sb.appendLine("Overall Category Accuracy: ${String.format(Locale.US, "%.3f", overallAcc)} (${results.count { it.predictedCategory == it.sample.expectedCategory }}/$total)")
        sb.appendLine("Macro F1 (7 categories): ${String.format(Locale.US, "%.3f", macroF1)}")
        sb.appendLine()

        // Severity metrics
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
        val sevAcc = sevExact.toDouble() / succeeded.size
        sb.appendLine("=== SEVERITY EVALUATION (on ${succeeded.size} completed predictions) ===")
        sb.appendLine("Severity Accuracy: ${String.format(Locale.US, "%.3f", sevAcc)} ($sevExact/${succeeded.size})")
        sb.appendLine("Under-triage count (predicted LOWER than expected): $underTriage")
        sb.appendLine("Over-triage count (predicted HIGHER than expected): $overTriage")
        sb.appendLine()

        // Worst 5 failures: rank by critical under-triage + category mismatch + severity gap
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
        val avgMs = times.average()
        val maxMs = times.maxOrNull() ?: 0L
        sb.appendLine("=== LATENCY ===")
        sb.appendLine("Average processing time per report: ${String.format(Locale.US, "%.1f", avgMs)} ms")
        sb.appendLine("Max processing time per report: $maxMs ms")
        return sb.toString()
    }
}
