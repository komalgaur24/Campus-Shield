package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.example.alarms.AlarmSoundPlayer
import com.example.data.model.AlarmTones
import com.example.data.model.AlarmTypes
import com.example.data.model.SafetyAlarm
import com.example.notifications.CampusNotificationHelper
import com.example.ui.theme.EmptyStateView
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SectionHeader
import com.example.ui.viewmodel.UiState

@Composable
fun AlarmsScreen(
    alarmsState: UiState<List<SafetyAlarm>>,
    onSaveAlarm: (
        existingId: String?,
        title: String,
        hour: Int,
        minute: Int,
        enabled: Boolean,
        repeatDays: List<String>,
        soundId: String,
        soundLabel: String,
        soundUri: String?,
        vibrate: Boolean,
        alarmType: String,
        note: String
    ) -> Unit,
    onToggleAlarm: (SafetyAlarm, Boolean) -> Unit,
    onDeleteAlarm: (String) -> Unit
) {
    val context = LocalContext.current
    val alarms = (alarmsState as? UiState.Success)?.data ?: emptyList()

    var showEditor by remember { mutableStateOf(false) }
    var editingAlarm by remember { mutableStateOf<SafetyAlarm?>(null) }
    var hasNotifPerm by remember { mutableStateOf(CampusNotificationHelper.hasNotificationPermission(context)) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
    }

    DisposableEffect(Unit) {
        onDispose { AlarmSoundPlayer.stop() }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingAlarm = null
                    showEditor = true
                },
                modifier = Modifier.testTag("add_alarm_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create safety alarm")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(
                    title = "Safety Alarms & Check-Ins",
                    subtitle = "Synchronized across your devices with custom sounds & intuitive scheduling"
                )
            }

            if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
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
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = SafetyAmber)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    "Allow notifications so scheduled safety alarms can alert you reliably.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            TextButton(onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                Text("Enable")
                            }
                        }
                    }
                }
            }

            // Quick Preset Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onSaveAlarm(
                                null, "Evening Safe Walk Check-In", 21, 30, true,
                                listOf("MON", "TUE", "WED", "THU", "FRI"),
                                "shield_pulse", "Shield Pulse", null, true,
                                "Safety Check-In", "Check in upon reaching residence"
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("+ 21:30 Check-In", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            onSaveAlarm(
                                null, "Curfew Campus Reminder", 23, 0, true,
                                listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"),
                                "amber_chime", "Amber Chime", null, true,
                                "Curfew Reminder", "Confirm safe indoor return"
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("+ 23:00 Curfew", maxLines = 1)
                    }
                }
            }

            if (alarms.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Default.Alarm,
                        title = "No Safety Alarms Scheduled",
                        message = "Tap + to schedule a check-in, curfew, or shift alarm with custom sounds."
                    )
                }
            } else {
                items(alarms, key = { it.id }) { alarm ->
                    AlarmCard(
                        alarm = alarm,
                        onToggle = { enabled -> onToggleAlarm(alarm, enabled) },
                        onPreview = { AlarmSoundPlayer.playPreview(context, alarm.soundId, alarm.soundUri) },
                        onEdit = {
                            editingAlarm = alarm
                            showEditor = true
                        },
                        onDelete = { onDeleteAlarm(alarm.id) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(68.dp)) }
        }
    }

    if (showEditor) {
        AlarmEditorDialog(
            initial = editingAlarm,
            onDismiss = {
                AlarmSoundPlayer.stop()
                showEditor = false
            },
            onSave = { title, h, m, days, soundId, soundLabel, soundUri, vibrate, type, note ->
                AlarmSoundPlayer.stop()
                onSaveAlarm(
                    editingAlarm?.id,
                    title,
                    h,
                    m,
                    true,
                    days,
                    soundId,
                    soundLabel,
                    soundUri,
                    vibrate,
                    type,
                    note
                )
                showEditor = false
            }
        )
    }
}

@Composable
private fun AlarmCard(
    alarm: SafetyAlarm,
    onToggle: (Boolean) -> Unit,
    onPreview: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val timeText = "%02d:%02d".format(alarm.hour, alarm.minute)
    val daysText = if (alarm.repeatDays.isEmpty()) "One-time" else alarm.repeatDays.joinToString(" • ")

    Surface(
        onClick = onEdit,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (alarm.enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.displayMedium,
                        color = if (alarm.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = alarm.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Switch(
                    checked = alarm.enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("alarm_switch_${alarm.id}")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${alarm.alarmType} • $daysText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Sound: ${alarm.soundLabel}${if (alarm.vibrate) " • Vibrate" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row {
                    IconButton(onClick = onPreview) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Preview alarm tone", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete alarm", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlarmEditorDialog(
    initial: SafetyAlarm?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        hour: Int,
        minute: Int,
        repeatDays: List<String>,
        soundId: String,
        soundLabel: String,
        soundUri: String?,
        vibrate: Boolean,
        alarmType: String,
        note: String
    ) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(initial?.title ?: "Safety Check-In") }
    var hour by remember { mutableIntStateOf((initial?.hour ?: 21L).toInt()) }
    var minute by remember { mutableIntStateOf((initial?.minute ?: 0L).toInt()) }
    val allDays = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
    val selectedDays = remember {
        mutableStateListOf<String>().apply {
            addAll(initial?.repeatDays ?: listOf("MON", "TUE", "WED", "THU", "FRI"))
        }
    }
    var selectedType by remember { mutableStateOf(initial?.alarmType ?: AlarmTypes.all.first()) }
    var soundId by remember { mutableStateOf(initial?.soundId ?: AlarmTones.builtIn.first().id) }
    var soundLabel by remember { mutableStateOf(initial?.soundLabel ?: AlarmTones.builtIn.first().label) }
    var soundUri by remember { mutableStateOf(initial?.soundUri) }
    var vibrate by remember { mutableStateOf(initial?.vibrate ?: true) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var isPreviewing by remember { mutableStateOf(false) }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (pickedUri != null) {
                val ringtone = RingtoneManager.getRingtone(context, pickedUri)
                soundId = "custom_device_tone"
                soundLabel = ringtone?.getTitle(context) ?: "Custom Device Sound"
                soundUri = pickedUri.toString()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Schedule Safety Alarm" else "Edit Safety Alarm") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Alarm Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Intuitive Time Stepper
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            TextButton(onClick = { hour = (hour + 1) % 24 }) { Text("+1h") }
                            Text("%02d".format(hour), style = MaterialTheme.typography.displayMedium)
                            TextButton(onClick = { hour = (hour + 23) % 24 }) { Text("-1h") }
                        }
                        Text(":", style = MaterialTheme.typography.displayMedium)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            TextButton(onClick = { minute = (minute + 5) % 60 }) { Text("+5m") }
                            Text("%02d".format(minute), style = MaterialTheme.typography.displayMedium)
                            TextButton(onClick = { minute = (minute + 55) % 60 }) { Text("-5m") }
                        }
                    }
                }

                Text("Alarm Type", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AlarmTypes.all.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            label = { Text(t) }
                        )
                    }
                }

                Text("Repeat Days", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    allDays.forEach { d ->
                        val active = d in selectedDays
                        FilterChip(
                            selected = active,
                            onClick = {
                                if (active) selectedDays.remove(d) else selectedDays.add(d)
                            },
                            label = { Text(d) }
                        )
                    }
                }

                Text("Alarm Sound", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AlarmTones.builtIn.forEach { tone ->
                        FilterChip(
                            selected = soundId == tone.id,
                            onClick = {
                                soundId = tone.id
                                soundLabel = tone.label
                                soundUri = null
                            },
                            label = { Text(tone.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val pickerIntent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Custom Alarm Sound")
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            }
                            runCatching { ringtonePickerLauncher.launch(pickerIntent) }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Custom Sound", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            if (isPreviewing) {
                                AlarmSoundPlayer.stop()
                                isPreviewing = false
                            } else {
                                AlarmSoundPlayer.playPreview(context, soundId, soundUri)
                                isPreviewing = true
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            if (isPreviewing) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isPreviewing) "Stop" else "Preview")
                    }
                }

                Text(
                    text = "Selected Sound: $soundLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Vibrate on Trigger", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = vibrate, onCheckedChange = { vibrate = it })
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Reminder Note (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(title, hour, minute, selectedDays.toList(), soundId, soundLabel, soundUri, vibrate, selectedType, note)
                },
                modifier = Modifier.testTag("save_alarm_button")
            ) {
                Text("Save Alarm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
