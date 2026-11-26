package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CampusDataset
import com.example.data.model.Incident
import com.example.data.model.IncidentStatus
import com.example.data.model.TimelineEvent
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.reports.PdfReportGenerator
import com.example.ui.theme.EmptyStateView
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SafetyGreen
import com.example.ui.theme.SafetyRed
import com.example.ui.theme.SeverityBadge
import com.example.ui.theme.StatusChip
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IncidentDetailScreen(
    incident: Incident?,
    timeline: List<TimelineEvent>,
    userProfile: UserProfile?,
    onBack: () -> Unit,
    onOfficialAction: (
        incident: Incident,
        newStatus: IncidentStatus,
        assignedDepartment: String,
        remarks: String,
        responderNotes: String
    ) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val role = UserRole.fromLabel(userProfile?.role)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(incident?.incidentCode ?: "Incident Record") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (incident != null) {
                        IconButton(
                            onClick = {
                                PdfReportGenerator.generateIncidentReportPdf(context, incident)
                                    .onSuccess { file ->
                                        PdfReportGenerator.sharePdfFile(context, file, "Incident ${incident.incidentCode}")
                                    }
                                    .onFailure { err ->
                                        onMessage(err.localizedMessage ?: "Failed to generate PDF.")
                                    }
                            },
                            modifier = Modifier.testTag("export_incident_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Export incident PDF")
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (incident == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    icon = Icons.Default.VerifiedUser,
                    title = "Incident Not Found",
                    message = "This incident record may still be synchronizing."
                )
            }
            return@Scaffold
        }

        val departments = listOf(
            "Campus Security",
            "Medical Response Team",
            "Facilities & Electrical",
            "Cybersecurity & IT",
            "Fire & Emergency Safety"
        )
        var selectedDept by remember(incident.id) {
            mutableStateOf(
                incident.assignedDepartment.ifBlank {
                    incident.agent2Department.ifBlank { "Campus Security" }
                }
            )
        }
        var remarks by remember(incident.id) { mutableStateOf(incident.verificationRemarks) }
        var responderNotes by remember(incident.id) { mutableStateOf(incident.responderNotes) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Core Header Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusChip(incident.status)
                        SeverityBadge(incident.severity)
                    }
                    Text(incident.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${incident.category} • Reported by ${incident.reporterName} (${incident.reporterRole})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(incident.description, style = MaterialTheme.typography.bodyMedium)
                }
            }

            // Location Intelligence & Nearest Facilities
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Location Intelligence", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Building: ${incident.building.ifBlank { "Campus" }} | ${incident.floor} ${incident.room}".trim(),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (incident.zone.isNotBlank() || incident.landmark.isNotBlank()) {
                        Text(
                            text = "Zone: ${incident.zone} • Landmark: ${incident.landmark.ifBlank { "N/A" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = buildString {
                            append("Source: ${incident.locationSource}")
                            if (incident.latitude != null && incident.longitude != null) {
                                append(" | %.5f, %.5f".format(incident.latitude, incident.longitude))
                            }
                            if (incident.accuracyMeters != null) {
                                append(" (±${incident.accuracyMeters.toInt()}m)")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Nearest Medical: ${incident.nearestMedical.ifBlank { "Medical Centre" }}", style = MaterialTheme.typography.bodySmall)
                    Text("Nearest Security: ${incident.nearestSecurity.ifBlank { "Security Office" }}", style = MaterialTheme.typography.bodySmall)
                    Text("Nearest Exit: ${incident.nearestExit.ifBlank { "Main Exit" }} | Assembly: ${incident.nearestAssembly.ifBlank { "Central Quad" }}", style = MaterialTheme.typography.bodySmall)
                }
            }

            // Precautionary Guidance Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.HealthAndSafety, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Precautionary Guidance", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = CampusDataset.precautionaryGuidanceFor(incident.category),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Evidence Integrity Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Evidence Integrity", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Attachments: ${incident.evidenceCount} | ${incident.evidenceSummary.ifBlank { "No media attached" }}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (incident.evidenceHash.isNotBlank()) {
                        Text(
                            text = "SHA-256 Digest: ${incident.evidenceHash}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Three-Agent AI Assessment Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("3-Agent AI Assessment", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Agent 1 (${incident.agent1Status}): ${incident.agent1Category.ifBlank { incident.category }} • ${incident.agent1Severity.ifBlank { incident.severity }} (${(incident.agent1Confidence * 100).toInt()}%)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (incident.agent1Summary.isNotBlank()) {
                        Text(incident.agent1Summary, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        text = "Agent 2 (${incident.agent2Status}) — Recommended: ${incident.agent2Department.ifBlank { "Campus Security" }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    if (incident.agent2ActionsText.isNotBlank()) {
                        Text(incident.agent2ActionsText, style = MaterialTheme.typography.bodySmall)
                    }
                    if (incident.agent3NotificationTitle.isNotBlank()) {
                        Text(
                            text = "Agent 3 Alert: ${incident.agent3NotificationTitle}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(incident.agent3NotificationBody, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Official Verification & Response Controls (Only for Official roles)
            if (role.isOfficial) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Official Verification & Dispatch", style = MaterialTheme.typography.titleMedium)
                        }
                        Text("Assign Department", style = MaterialTheme.typography.labelMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            departments.forEach { dept ->
                                FilterChip(
                                    selected = selectedDept == dept,
                                    onClick = { selectedDept = dept },
                                    label = { Text(dept) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = remarks,
                            onValueChange = { remarks = it },
                            label = { Text("Verification Remarks") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = responderNotes,
                            onValueChange = { responderNotes = it },
                            label = { Text("Responder Field Notes") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    onOfficialAction(
                                        incident,
                                        IncidentStatus.VERIFIED,
                                        selectedDept,
                                        remarks.ifBlank { "Verified by ${userProfile?.role ?: "Official"} and dispatched to $selectedDept." },
                                        responderNotes
                                    )
                                },
                                modifier = Modifier.testTag("verify_incident_button")
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Verify & Notify")
                            }
                            OutlinedButton(
                                onClick = {
                                    onOfficialAction(incident, IncidentStatus.IN_PROGRESS, selectedDept, remarks, responderNotes)
                                }
                            ) { Text("In Progress") }
                            OutlinedButton(
                                onClick = {
                                    onOfficialAction(
                                        incident,
                                        IncidentStatus.RESOLVED,
                                        selectedDept,
                                        remarks.ifBlank { "Incident resolved." },
                                        responderNotes
                                    )
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = SafetyGreen)
                            ) { Text("Resolve") }
                            OutlinedButton(
                                onClick = {
                                    onOfficialAction(
                                        incident,
                                        IncidentStatus.ESCALATED,
                                        selectedDept,
                                        remarks.ifBlank { "Escalated for immediate command attention." },
                                        responderNotes
                                    )
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = SafetyRed)
                            ) { Text("Escalate") }
                            OutlinedButton(
                                onClick = {
                                    onOfficialAction(
                                        incident,
                                        IncidentStatus.NEEDS_MORE_INFORMATION,
                                        selectedDept,
                                        remarks.ifBlank { "Additional details requested from reporter." },
                                        responderNotes
                                    )
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = SafetyAmber)
                            ) { Text("Request Info") }
                            OutlinedButton(
                                onClick = {
                                    onOfficialAction(
                                        incident,
                                        IncidentStatus.REJECTED,
                                        selectedDept,
                                        remarks.ifBlank { "Closed / Invalid report." },
                                        responderNotes
                                    )
                                }
                            ) { Text("Reject") }
                        }
                    }
                }
            }

            // Live Audit Timeline
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Synchronized Response Timeline", style = MaterialTheme.typography.titleMedium)
                    if (timeline.isEmpty()) {
                        Text(
                            "Timeline events synchronize in real time as officials act.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        timeline.forEach { ev ->
                            val tStr = ev.createdAt?.toDate()?.let {
                                SimpleDateFormat("MMM d, HH:mm:ss", Locale.US).format(it)
                            } ?: "Just now"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 5.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${ev.action.replace('_', ' ')} • ${ev.actorName} (${ev.actorRole})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = ev.details,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = tStr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
