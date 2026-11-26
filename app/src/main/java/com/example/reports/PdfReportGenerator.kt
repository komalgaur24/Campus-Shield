package com.example.reports

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.Incident
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {

    fun generateIncidentReportPdf(context: Context, incident: Incident): Result<File> {
        return try {
            val dir = File(context.filesDir, "reports").apply { if (!exists()) mkdirs() }
            val outFile = File(dir, "CampusShield_${incident.incidentCode.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.pdf")

            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 20f
                isFakeBoldText = true
            }
            val headerPaint = Paint().apply {
                color = Color.rgb(2, 132, 199)
                textSize = 13f
                isFakeBoldText = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(51, 65, 85)
                textSize = 11f
            }

            var y = 52f
            canvas.drawText("CampusShield AI — Official Incident Report", 40f, y, titlePaint)
            y += 24f
            val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(
                incident.createdAt?.toDate() ?: Date()
            )
            canvas.drawText("Incident ID: ${incident.incidentCode}   |   Created: $dateStr", 40f, y, bodyPaint)
            y += 26f

            fun drawSection(heading: String, lines: List<String>) {
                canvas.drawText(heading, 40f, y, headerPaint)
                y += 18f
                lines.forEach { rawLine ->
                    rawLine.chunked(82).forEach { chunk ->
                        if (y < 790f) {
                            canvas.drawText(chunk, 44f, y, bodyPaint)
                            y += 15f
                        }
                    }
                }
                y += 12f
            }

            drawSection(
                "1. Incident Overview",
                listOf(
                    "Title: ${incident.title}",
                    "Category: ${incident.category} | Severity: ${incident.severity}",
                    "Current Status: ${incident.status}",
                    "Reporter: ${incident.reporterName} (${incident.reporterRole})",
                    "Description: ${incident.description}"
                )
            )

            drawSection(
                "2. Location Intelligence",
                listOf(
                    "Building: ${incident.building.ifBlank { "Unspecified" }} | Floor: ${incident.floor} | Room: ${incident.room}",
                    "Zone: ${incident.zone} | Landmark: ${incident.landmark}",
                    "Source: ${incident.locationSource} | GPS: ${incident.latitude ?: "N/A"}, ${incident.longitude ?: "N/A"}",
                    "Nearest Medical: ${incident.nearestMedical}",
                    "Nearest Security: ${incident.nearestSecurity}",
                    "Nearest Exit: ${incident.nearestExit} | Assembly: ${incident.nearestAssembly}"
                )
            )

            drawSection(
                "3. Evidence Integrity",
                listOf(
                    "Attachments Count: ${incident.evidenceCount}",
                    "Summary: ${incident.evidenceSummary.ifBlank { "None attached" }}",
                    "SHA-256 Digest: ${incident.evidenceHash.ifBlank { "N/A" }}"
                )
            )

            drawSection(
                "4. Three-Agent AI Assessment",
                listOf(
                    "Agent 1 (Detection): ${incident.agent1Category.ifBlank { incident.category }} | ${incident.agent1Severity.ifBlank { incident.severity }} (${(incident.agent1Confidence * 100).toInt()}%)",
                    "Agent 1 Notes: ${incident.agent1Summary.ifBlank { "Pending" }}",
                    "Agent 2 (Response Plan - ${incident.agent2Department}): ${incident.agent2ActionsText.ifBlank { "Pending" }}",
                    "Agent 3 (Notification): ${incident.agent3NotificationTitle} — ${incident.agent3NotificationBody}"
                )
            )

            drawSection(
                "5. Verification & Response Record",
                listOf(
                    "Verified By: ${incident.verifiedByName.ifBlank { "Awaiting Verification" }} (${incident.verifiedByRole})",
                    "Assigned Department: ${incident.assignedDepartment.ifBlank { "Pending Assignment" }}",
                    "Verification Remarks: ${incident.verificationRemarks.ifBlank { "None" }}",
                    "Responder Notes: ${incident.responderNotes.ifBlank { "None" }}"
                )
            )

            doc.finishPage(page)
            outFile.outputStream().use { doc.writeTo(it) }
            doc.close()
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun generateAnalyticsSummaryPdf(context: Context, incidents: List<Incident>): Result<File> {
        return try {
            val dir = File(context.filesDir, "reports").apply { if (!exists()) mkdirs() }
            val outFile = File(dir, "CampusShield_Analytics_Summary.pdf")
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 20f
                isFakeBoldText = true
            }
            val headerPaint = Paint().apply {
                color = Color.rgb(2, 132, 199)
                textSize = 13f
                isFakeBoldText = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(51, 65, 85)
                textSize = 11f
            }

            var y = 52f
            canvas.drawText("CampusShield AI — Campus Safety Analytics Report", 40f, y, titlePaint)
            y += 22f
            canvas.drawText("Generated: ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())}", 40f, y, bodyPaint)
            y += 26f

            val verifiedCount = incidents.count { it.verifiedByUid.isNotBlank() }
            val resolvedCount = incidents.count { it.status == "RESOLVED" || it.status == "CLOSED" }
            val criticalCount = incidents.count { it.severity == "Critical" || it.severity == "High" }

            canvas.drawText("Executive Summary", 40f, y, headerPaint); y += 18f
            canvas.drawText("Total Incidents Recorded: ${incidents.size}", 44f, y, bodyPaint); y += 16f
            canvas.drawText("Officially Verified: $verifiedCount", 44f, y, bodyPaint); y += 16f
            canvas.drawText("High / Critical Severity: $criticalCount", 44f, y, bodyPaint); y += 16f
            canvas.drawText("Resolved / Closed: $resolvedCount", 44f, y, bodyPaint); y += 26f

            canvas.drawText("Category Breakdown", 40f, y, headerPaint); y += 18f
            incidents.groupBy { it.category }.entries.sortedByDescending { it.value.size }.forEach { (cat, list) ->
                if (y < 780f) {
                    canvas.drawText("- $cat: ${list.size}", 44f, y, bodyPaint)
                    y += 15f
                }
            }
            y += 14f

            canvas.drawText("Recent Incident Log", 40f, y, headerPaint); y += 18f
            incidents.take(15).forEach { inc ->
                if (y < 800f) {
                    canvas.drawText("${inc.incidentCode} | ${inc.severity} | ${inc.status} | ${inc.title.take(45)}", 44f, y, bodyPaint)
                    y += 15f
                }
            }

            doc.finishPage(page)
            outFile.outputStream().use { doc.writeTo(it) }
            doc.close()
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun sharePdfFile(context: Context, file: File, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share PDF Report"))
    }
}
