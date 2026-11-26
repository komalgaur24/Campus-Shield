package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PendingIncidentDraftEntity
import com.example.data.model.CampusNotification
import com.example.data.model.Incident
import com.example.data.model.SafetyAlarm
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.theme.DigitalShieldMark
import com.example.ui.theme.EmptyStateView
import com.example.ui.theme.MinimalMetricCard
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SafetyGreen
import com.example.ui.theme.SafetyRed
import com.example.ui.theme.SectionHeader
import com.example.ui.theme.SeverityBadge
import com.example.ui.theme.StatusChip
import com.example.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    userProfile: UserProfile?,
    incidentsState: UiState<List<Incident>>,
    notificationsState: UiState<List<CampusNotification>>,
    alarmsState: UiState<List<SafetyAlarm>>,
    pendingDrafts: List<PendingIncidentDraftEntity>,
    currentUserId: String,
    onReportIncidentClick: () -> Unit,
    onOpenIncident: (String) -> Unit,
    onOpenMap: () -> Unit,
    onOpenAlarms: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenNotifications: () -> Unit,
    onSyncPending: () -> Unit,
    onSeedDemo: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val role = UserRole.fromLabel(userProfile?.role)
    val incidents = (incidentsState as? UiState.Success)?.data ?: emptyList()
    val notifications = (notificationsState as? UiState.Success)?.data ?: emptyList()
    val alarms = (alarmsState as? UiState.Success)?.data ?: emptyList()

    val unreadCount = notifications.count { currentUserId !in it.acknowledgedByIds }
    val pendingVerificationCount = incidents.count { it.status == "SUBMITTED" || it.status == "UNDER_VERIFICATION" }
    val criticalCount = incidents.count { it.severity == "Critical" || it.severity == "High" }
    val enabledAlarmsCount = alarms.count { it.enabled }

    var activeFilter by remember { mutableStateOf("All") }
    val filters = remember(role) {
        if (role.isOfficial) listOf("All", "Pending Verify", "Critical/High", "Mine")
        else listOf("All", "Mine", "Verified", "Critical/High")
    }

    val filteredIncidents = remember(incidents, activeFilter, currentUserId) {
        when (activeFilter) {
            "Pending Verify" -> incidents.filter { it.status == "SUBMITTED" || it.status == "UNDER_VERIFICATION" }
            "Critical/High" -> incidents.filter { it.severity == "Critical" || it.severity == "High" }
            "Mine" -> incidents.filter { it.reporterId == currentUserId }
            "Verified" -> incidents.filter { it.verifiedByUid.isNotBlank() }
            else -> incidents
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    DigitalShieldMark(size = 46.dp, animate = true)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Hello, ${userProfile?.displayName?.ifBlank { "Member" } ?: "Member"}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = role.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = userProfile?.department.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("notifications_bell_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadCount > 0) {
                                Badge { Text(unreadCount.coerceAtMost(99).toString()) }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Notifications",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        // Prominent Emergency Report CTA
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report_incident_hero_card")
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onReportIncidentClick()
                    },
                shape = MaterialTheme.shapes.extraLarge,
                color = Color.Transparent,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CAMPUS SAFETY COMMAND",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Report Incident Now",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Capture live evidence, confirm indoor/GPS location, and run 3-agent AI triage.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onReportIncidentClick()
                                },
                                modifier = Modifier.testTag("report_incident_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(Icons.Default.AddAlert, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Report Incident")
                            }
                        }
                    }
                }
            }
        }

        // Offline Sync Banner if drafts/pending exist
        if (pendingDrafts.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = SafetyAmber.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, SafetyAmber.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CloudOff, contentDescription = null, tint = SafetyAmber)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${pendingDrafts.size} Offline Report(s) Saved",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Waiting to sync to campus officials.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(onClick = onSyncPending) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sync")
                        }
                    }
                }
            }
        }

        // Metrics Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MinimalMetricCard(
                    label = if (role.isOfficial) "Awaiting Verify" else "Campus Alerts",
                    value = if (role.isOfficial) pendingVerificationCount.toString() else incidents.size.toString(),
                    icon = Icons.Default.VerifiedUser,
                    accent = SafetyAmber,
                    modifier = Modifier.weight(1f)
                )
                MinimalMetricCard(
                    label = "High / Critical",
                    value = criticalCount.toString(),
                    icon = Icons.Default.ReportProblem,
                    accent = SafetyRed,
                    modifier = Modifier.weight(1f)
                )
                MinimalMetricCard(
                    label = "Active Alarms",
                    value = enabledAlarmsCount.toString(),
                    icon = Icons.Default.Alarm,
                    accent = SafetyGreen,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenAlarms() }
                )
            }
        }

        // Quick Action Pills
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    QuickActionTile("Live 3D Map", "Routes & JSON Share", Icons.Default.Map, onOpenMap)
                }
                item {
                    QuickActionTile("Safety Alarms", "Custom Tones & Schedule", Icons.Default.Alarm, onOpenAlarms)
                }
                item {
                    QuickActionTile("Analytics", "Charts & PDF Export", Icons.Default.Analytics, onOpenAnalytics)
                }
            }
        }

        // Live Synchronized Feed Header + Filters
        item {
            SectionHeader(
                title = if (role.isOfficial) "Verification & Response Feed" else "Live Campus Safety Feed",
                subtitle = "Real-time updates synchronized across connected devices",
                trailing = {
                    if (incidents.isEmpty() && incidentsState is UiState.Success) {
                        TextButton(onClick = onSeedDemo) {
                            Text("Load Demo")
                        }
                    }
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters) { filter ->
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = { Text(filter) }
                    )
                }
            }
        }

        when (incidentsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    EmptyStateView(
                        icon = Icons.Default.Shield,
                        title = "Sync Connection Issue",
                        message = incidentsState.message
                    )
                }
            }
            is UiState.Success -> {
                if (filteredIncidents.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Default.Shield,
                            title = "No Incidents in View",
                            message = "Tap 'Report Incident' above or 'Load Demo' to explore the full 3-agent safety workflow."
                        )
                    }
                } else {
                    items(filteredIncidents, key = { it.id }) { incident ->
                        IncidentFeedCard(
                            incident = incident,
                            onClick = { onOpenIncident(incident.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(168.dp)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun IncidentFeedCard(
    incident: Incident,
    onClick: () -> Unit
) {
    val timeText = remember(incident.createdAt) {
        incident.createdAt?.toDate()?.let {
            SimpleDateFormat("MMM d, HH:mm", Locale.US).format(it)
        } ?: "Just now"
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = incident.incidentCode,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (incident.isDemo) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "DEMO",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                SeverityBadge(incident.severity)
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = incident.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${incident.category} • ${incident.building.ifBlank { "Campus" }} ${incident.floor}".trim(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusChip(incident.status)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Open incident",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
