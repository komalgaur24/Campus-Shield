package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Incident
import com.example.reports.PdfReportGenerator
import com.example.ui.theme.EmptyStateView
import com.example.ui.theme.MinimalMetricCard
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SafetyGreen
import com.example.ui.theme.SafetyOrange
import com.example.ui.theme.SafetyRed
import com.example.ui.theme.SectionHeader
import com.example.ui.viewmodel.UiState

@Composable
fun AnalyticsDashboardScreen(
    incidentsState: UiState<List<Incident>>,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val incidents = (incidentsState as? UiState.Success)?.data ?: emptyList()

    val total = incidents.size
    val verified = incidents.count { it.verifiedByUid.isNotBlank() }
    val resolved = incidents.count { it.status == "RESOLVED" || it.status == "CLOSED" }
    val pending = incidents.count { it.status == "SUBMITTED" || it.status == "UNDER_VERIFICATION" }
    val criticalHigh = incidents.count { it.severity == "Critical" || it.severity == "High" }

    val severitySlices = listOf(
        Triple("Critical", incidents.count { it.severity == "Critical" }, SafetyRed),
        Triple("High", incidents.count { it.severity == "High" }, SafetyOrange),
        Triple("Moderate", incidents.count { it.severity == "Moderate" }, SafetyAmber),
        Triple("Low", incidents.count { it.severity == "Low" }, SafetyGreen)
    )

    val categoryCounts = incidents.groupBy { it.category.ifBlank { "Other" } }
        .mapValues { it.value.size }
        .entries
        .sortedByDescending { it.value }
        .take(6)

    val departmentCounts = incidents
        .map { it.assignedDepartment.ifBlank { it.agent2Department.ifBlank { "Awaiting Assignment" } } }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedByDescending { it.value }
        .take(5)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Analytics & Reports Dashboard",
                subtitle = "Live operational metrics, risk distribution, and PDF export"
            )
        }

        item {
            Button(
                onClick = {
                    PdfReportGenerator.generateAnalyticsSummaryPdf(context, incidents)
                        .onSuccess { file ->
                            PdfReportGenerator.sharePdfFile(context, file, "CampusShield Analytics Summary")
                        }
                        .onFailure { err ->
                            onMessage(err.localizedMessage ?: "PDF export failed.")
                        }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("export_analytics_pdf_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export Campus Analytics PDF")
            }
        }

        // KPI Row 1
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MinimalMetricCard(
                    label = "Total Reports",
                    value = total.toString(),
                    icon = Icons.Default.Analytics,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MinimalMetricCard(
                    label = "Pending Verify",
                    value = pending.toString(),
                    icon = Icons.Default.Schedule,
                    accent = SafetyAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // KPI Row 2
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MinimalMetricCard(
                    label = "Officially Verified",
                    value = verified.toString(),
                    icon = Icons.Default.VerifiedUser,
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                MinimalMetricCard(
                    label = "Resolved / Closed",
                    value = resolved.toString(),
                    icon = Icons.Default.CheckCircle,
                    accent = SafetyGreen,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (incidents.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Default.ReportProblem,
                    title = "No Analytics Data Yet",
                    message = "Submit an incident or load sample demo records from Home to populate charts and visualizations."
                )
            }
        } else {
            // 1. Severity Distribution Donut Chart
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("Severity Breakdown", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "$criticalHigh High/Critical alerts requiring priority attention",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(136.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeW = 24.dp.toPx()
                                    val diameter = size.minDimension - strokeW
                                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                                    val arcSize = Size(diameter, diameter)
                                    var startAngle = -90f
                                    val safeTotal = total.coerceAtLeast(1)
                                    severitySlices.forEach { (_, count, col) ->
                                        if (count > 0) {
                                            val sweep = (count.toFloat() / safeTotal) * 360f
                                            drawArc(
                                                color = col,
                                                startAngle = startAngle,
                                                sweepAngle = (sweep - 3f).coerceAtLeast(2f),
                                                useCenter = false,
                                                topLeft = topLeft,
                                                size = arcSize,
                                                style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                                            )
                                            startAngle += sweep
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(total.toString(), style = MaterialTheme.typography.headlineMedium)
                                    Text("Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                severitySlices.forEach { (name, count, col) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(col)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(name, style = MaterialTheme.typography.bodySmall)
                                        }
                                        Text(
                                            count.toString(),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Category Bar Chart
            item {
                val maxCat = (categoryCounts.maxOfOrNull { it.value } ?: 1).coerceAtLeast(1)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Incidents by Category", style = MaterialTheme.typography.titleMedium)
                        categoryCounts.forEach { (category, count) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(category, style = MaterialTheme.typography.bodySmall)
                                    Text(count.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                LinearProgressIndicator(
                                    progress = { count.toFloat() / maxCat.toFloat() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }
                    }
                }
            }

            // 3. Trend Curve Visualization
            item {
                val trendBuckets = incidents.reversed().takeLast(8).mapIndexed { index, inc ->
                    index to when (inc.severity) {
                        "Critical" -> 4f
                        "High" -> 3f
                        "Moderate" -> 2f
                        else -> 1f
                    }
                }
                val lineColor = MaterialTheme.colorScheme.primary
                val gridColor = MaterialTheme.colorScheme.outlineVariant
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("Recent Severity Pulse", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Chronological intensity across latest ${trendBuckets.size} reports",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                        ) {
                            val w = size.width
                            val h = size.height
                            for (i in 1..4) {
                                val y = h - (i / 4f) * (h * 0.85f)
                                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                            }
                            if (trendBuckets.size >= 2) {
                                val path = Path()
                                val stepX = w / (trendBuckets.size - 1).coerceAtLeast(1)
                                trendBuckets.forEachIndexed { idx, (_, sevVal) ->
                                    val x = idx * stepX
                                    val y = h - (sevVal / 4f) * (h * 0.82f) - 8f
                                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                    drawCircle(lineColor, radius = 5.dp.toPx(), center = Offset(x, y))
                                }
                                drawPath(path, color = lineColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                            } else if (trendBuckets.size == 1) {
                                val y = h - (trendBuckets[0].second / 4f) * (h * 0.82f)
                                drawCircle(lineColor, radius = 6.dp.toPx(), center = Offset(w / 2f, y))
                            }
                        }
                    }
                }
            }

            // 4. Department Workload
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Department Response Allocation", style = MaterialTheme.typography.titleMedium)
                        departmentCounts.forEach { (dept, count) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(dept, style = MaterialTheme.typography.bodySmall)
                                Text("$count active", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
