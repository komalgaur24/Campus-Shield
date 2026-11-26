package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Incident
import com.example.ui.theme.DigitalShieldMark
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SafetyGreen
import com.example.ui.theme.SafetyRed
import com.example.ui.viewmodel.AgentPipelineUiState
import com.example.ui.viewmodel.AgentStepStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiProcessingScreen(
    incident: Incident?,
    agentState: AgentPipelineUiState,
    onRetry: (Incident) -> Unit,
    onViewIncidentDetail: (String) -> Unit,
    onBackHome: () -> Unit
) {
    val activeIncidentId = incident?.id ?: agentState.incidentId
    val activeCode = incident?.incidentCode?.ifBlank { agentState.incidentCode } ?: agentState.incidentCode

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("3-Agent AI Coordination") },
                navigationIcon = {
                    IconButton(onClick = onBackHome) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to dashboard")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DigitalShieldMark(
                        size = 54.dp,
                        animate = !agentState.isFinished
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeCode.isNotBlank()) "Report $activeCode" else "Incident Submitted",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Status: SUBMITTED — Awaiting Official Verification",
                            style = MaterialTheme.typography.labelMedium,
                            color = SafetyAmber,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "AI agents prepare structured classification, action plans, and dispatch drafts for human review.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Agent 1 Card
            AgentStepCard(
                stepNumber = 1,
                title = "Agent 1 — Detection & Classification",
                subtitle = "Analyzes description, media, location metadata, and flags missing information.",
                status = agentState.agent1Status,
                error = agentState.agent1Error,
                details = agentState.agent1Output?.let { out ->
                    buildList {
                        add("Category: ${out.category}")
                        add("Severity: ${out.severity} (${(out.confidence * 100).toInt()}% confidence)")
                        add("Queue Priority: ${out.reviewPriority}")
                        add("Assessment: ${out.summary}")
                        if (out.missingInfo.isNotEmpty()) {
                            add("Check Items: ${out.missingInfo.joinToString(", ")}")
                        }
                    }
                } ?: emptyList()
            )

            // Agent 2 Card
            AgentStepCard(
                stepNumber = 2,
                title = "Agent 2 — Response Planning",
                subtitle = "Selects nearest facilities, assigns recommended response team, and stages safety guidance.",
                status = agentState.agent2Status,
                error = agentState.agent2Error,
                details = agentState.agent2Output?.let { out ->
                    buildList {
                        add("Priority: ${out.priority} | Team: ${out.recommendedDepartment}")
                        out.actions.forEachIndexed { i, act -> add("${i + 1}. $act") }
                        add("Precaution: ${out.precautionaryGuidance}")
                    }
                } ?: emptyList()
            )

            // Agent 3 Card
            AgentStepCard(
                stepNumber = 3,
                title = "Agent 3 — Communication & Coordination",
                subtitle = "Stages multi-department alert payloads and SLA windows pending official verification.",
                status = agentState.agent3Status,
                error = agentState.agent3Error,
                details = agentState.agent3Output?.let { out ->
                    buildList {
                        add("Headline: ${out.notificationTitle}")
                        add("Target Teams: ${out.targetDepartments.joinToString(", ")}")
                        add("Acknowledgement SLA: ${out.slaMinutes} min")
                        add("Briefing: ${out.notificationBody}")
                    }
                } ?: emptyList()
            )

            // Human Verification Guarantee Notice
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Human-in-the-Loop Policy: AI triage never auto-verifies incidents. Authorized campus officials verify and dispatch responders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            val hasFailure = agentState.agent1Status == AgentStepStatus.FAILED ||
                agentState.agent2Status == AgentStepStatus.FAILED ||
                agentState.agent3Status == AgentStepStatus.FAILED

            AnimatedVisibility(visible = hasFailure && incident != null) {
                OutlinedButton(
                    onClick = { incident?.let(onRetry) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("retry_ai_pipeline_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Retry 3-Agent Pipeline")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onBackHome,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Text("Dashboard")
                }
                Button(
                    onClick = {
                        if (activeIncidentId.isNotBlank()) onViewIncidentDetail(activeIncidentId)
                        else onBackHome()
                    },
                    enabled = activeIncidentId.isNotBlank(),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(52.dp)
                        .testTag("open_incident_detail_button")
                ) {
                    Text("View Full Record")
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AgentStepCard(
    stepNumber: Int,
    title: String,
    subtitle: String,
    status: AgentStepStatus,
    error: String?,
    details: List<String>
) {
    val accent = when (status) {
        AgentStepStatus.COMPLETED -> SafetyGreen
        AgentStepStatus.PROCESSING -> MaterialTheme.colorScheme.primary
        AgentStepStatus.FAILED -> SafetyRed
        AgentStepStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (status == AgentStepStatus.PROCESSING || status == AgentStepStatus.COMPLETED) {
                accent.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    when (status) {
                        AgentStepStatus.PROCESSING -> CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = accent,
                            strokeWidth = 2.4.dp
                        )
                        AgentStepStatus.COMPLETED -> Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Completed",
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                        AgentStepStatus.FAILED -> Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = "Failed",
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                        AgentStepStatus.PENDING -> Icon(
                            imageVector = if (stepNumber == 1) Icons.Default.Psychology else Icons.Default.HourglassTop,
                            contentDescription = "Pending",
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Text(
                    text = status.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }

            if (!error.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = SafetyRed
                )
            }

            if (details.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        details.forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
