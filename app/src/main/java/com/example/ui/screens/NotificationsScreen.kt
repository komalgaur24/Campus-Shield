package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CampusNotification
import com.example.ui.theme.EmptyStateView
import com.example.ui.theme.SafetyGreen
import com.example.ui.theme.SeverityBadge
import com.example.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<CampusNotification>>,
    currentUserId: String,
    onBack: () -> Unit,
    onOpenIncident: (String) -> Unit,
    onAcknowledge: (CampusNotification) -> Unit
) {
    val all = (notificationsState as? UiState.Success)?.data ?: emptyList()
    var showUnreadOnly by remember { mutableStateOf(false) }

    val displayed = remember(all, showUnreadOnly, currentUserId) {
        if (showUnreadOnly) all.filter { currentUserId !in it.acknowledgedByIds } else all
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Real-Time Campus Alerts") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !showUnreadOnly,
                        onClick = { showUnreadOnly = false },
                        label = { Text("All (${all.size})") }
                    )
                    FilterChip(
                        selected = showUnreadOnly,
                        onClick = { showUnreadOnly = true },
                        label = { Text("Unread (${all.count { currentUserId !in it.acknowledgedByIds }})") }
                    )
                }
            }

            if (displayed.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Default.Notifications,
                        title = "All Caught Up",
                        message = "When any student, faculty member, or responder submits or verifies an incident, real-time alerts appear here across all connected devices."
                    )
                }
            } else {
                items(displayed, key = { it.id }) { notif ->
                    val isAck = currentUserId in notif.acknowledgedByIds
                    val timeStr = notif.createdAt?.toDate()?.let {
                        SimpleDateFormat("MMM d, HH:mm", Locale.US).format(it)
                    } ?: "Just now"

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenIncident(notif.incidentId) },
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isAck) MaterialTheme.colorScheme.outlineVariant
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${notif.incidentCode} • $timeStr",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                SeverityBadge(notif.severity)
                            }
                            Text(notif.title, style = MaterialTheme.typography.titleMedium)
                            Text(notif.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Target: ${notif.targetRole}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isAck) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.DoneAll, contentDescription = null, tint = SafetyGreen, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Acknowledged", style = MaterialTheme.typography.labelSmall, color = SafetyGreen)
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { onAcknowledge(notif) },
                                        modifier = Modifier.testTag("ack_notif_${notif.id}")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Acknowledge")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
