package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.data.model.CampusDataset
import com.example.data.model.EvidenceAttachment
import com.example.data.model.IncidentCategories
import com.example.location.LocationIntelligenceManager
import com.example.media.EvidenceManager
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReportIncidentScreen(
    onBack: () -> Unit,
    onSubmittedOnline: (String) -> Unit,
    onQueuedOffline: () -> Unit,
    onSaveDraft: (
        title: String,
        description: String,
        category: String,
        severity: String,
        building: String,
        floor: String,
        room: String,
        zone: String,
        landmark: String,
        indoor: Boolean,
        lat: Double?,
        lng: Double?,
        acc: Double?,
        source: String
    ) -> Unit,
    onSubmitReport: (
        title: String,
        description: String,
        category: String,
        severity: String,
        building: String,
        floor: String,
        room: String,
        zone: String,
        landmark: String,
        indoor: Boolean,
        lat: Double?,
        lng: Double?,
        acc: Double?,
        source: String,
        attachments: List<EvidenceAttachment>
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showCamera by remember { mutableStateOf(false) }

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(IncidentCategories.all.first()) }
    var selectedSeverity by remember { mutableStateOf("Moderate") }

    var selectedBuilding by remember { mutableStateOf(CampusDataset.buildings.first()) }
    var buildingDropdownExpanded by remember { mutableStateOf(false) }
    var floor by remember { mutableStateOf(CampusDataset.buildings.first().floors.first()) }
    var room by remember { mutableStateOf("") }
    var landmark by remember { mutableStateOf("") }
    var indoor by remember { mutableStateOf(true) }

    var lat by remember { mutableStateOf<Double?>(null) }
    var lng by remember { mutableStateOf<Double?>(null) }
    var accuracy by remember { mutableStateOf<Double?>(null) }
    var locationSource by remember { mutableStateOf("Tap Capture GPS or confirm building") }

    val attachments = remember { mutableStateListOf<EvidenceAttachment>() }

    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        scope.launch {
            val captured = LocationIntelligenceManager.captureCurrentLocation(context)
            lat = captured.latitude
            lng = captured.longitude
            accuracy = captured.accuracyMeters
            locationSource = captured.source
            if (captured.latitude != null && captured.longitude != null) {
                val resolved = CampusDataset.resolveNearestFacilities("", captured.latitude, captured.longitude)
                resolved.inferredBuilding?.let {
                    selectedBuilding = it
                    floor = it.floors.firstOrNull().orEmpty()
                }
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                EvidenceManager.importFromUri(context, uri).onSuccess { att ->
                    attachments.add(att)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (LocationIntelligenceManager.hasLocationPermission(context)) {
            val captured = LocationIntelligenceManager.captureCurrentLocation(context)
            lat = captured.latitude
            lng = captured.longitude
            accuracy = captured.accuracyMeters
            locationSource = captured.source
        }
    }

    if (showCamera) {
        CameraCaptureScreen(
            onCaptured = { att ->
                attachments.add(att)
                showCamera = false
            },
            onClose = { showCamera = false }
        )
        return
    }

    val nearest = remember(selectedBuilding, lat, lng) {
        CampusDataset.resolveNearestFacilities(selectedBuilding.name, lat, lng)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Report Campus Incident") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Incident Title") },
                placeholder = { Text("Brief headline (e.g., Medical assistance needed)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("incident_title_input")
            )

            Text("Category", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IncidentCategories.all.take(10).forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }

            Text("Estimated Severity", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Low", "Moderate", "High", "Critical").forEach { sev ->
                    FilterChip(
                        selected = selectedSeverity == sev,
                        onClick = { selectedSeverity = sev },
                        label = { Text(sev) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("What is happening?") },
                placeholder = { Text("Describe location details, hazards, or assistance needed...") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("incident_description_input")
            )

            // Location Intelligence Section
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Location Intelligence", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(
                            onClick = {
                                locationPermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Capture GPS")
                        }
                    }

                    Text(
                        text = buildString {
                            append("Source: $locationSource")
                            if (lat != null && lng != null) {
                                append(" | %.5f, %.5f".format(lat, lng))
                            }
                            if (accuracy != null) {
                                append(" (±${accuracy?.toInt()}m)")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    ExposedDropdownMenuBox(
                        expanded = buildingDropdownExpanded,
                        onExpandedChange = { buildingDropdownExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedBuilding.name,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Campus Building") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = buildingDropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = buildingDropdownExpanded,
                            onDismissRequest = { buildingDropdownExpanded = false }
                        ) {
                            CampusDataset.buildings.forEach { bld ->
                                DropdownMenuItem(
                                    text = { Text("${bld.name} (${bld.zone})") },
                                    onClick = {
                                        selectedBuilding = bld
                                        floor = bld.floors.firstOrNull().orEmpty()
                                        buildingDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = floor,
                            onValueChange = { floor = it },
                            label = { Text("Floor") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = room,
                            onValueChange = { room = it },
                            label = { Text("Room / Area") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = landmark,
                        onValueChange = { landmark = it },
                        label = { Text("Nearby Landmark (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Indoor Location", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = indoor, onCheckedChange = { indoor = it })
                    }

                    Text(
                        text = "Nearest: ${nearest.nearestMedical} • ${nearest.nearestSecurity} • Exit: ${nearest.nearestExit}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Evidence Capture & Attachment Section
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Photo & Video Evidence", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Originals are hashed with SHA-256 on device to track file integrity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { showCamera = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_camera_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CameraX")
                        }
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_photo_picker_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Photo Picker")
                        }
                    }

                    attachments.forEach { att ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!att.isVideo) {
                                    Image(
                                        painter = rememberAsyncImagePainter(File(att.localPath)),
                                        contentDescription = att.filename,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Videocam, contentDescription = "Video", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(att.filename, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                    Text(
                                        "SHA-256: ${att.sha256Hash.take(16)}...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { attachments.remove(att) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove attachment")
                                }
                            }
                        }
                    }
                }
            }

            // Submit & Draft Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onSaveDraft(
                            title, description, selectedCategory, selectedSeverity,
                            selectedBuilding.name, floor, room, selectedBuilding.zone, landmark,
                            indoor, lat, lng, accuracy, locationSource
                        )
                        onBack()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Draft")
                }

                Button(
                    onClick = {
                        val safeTitle = title.ifBlank { "$selectedCategory near ${selectedBuilding.name}" }
                        val safeDesc = description.ifBlank { "Urgent $selectedCategory reported at ${selectedBuilding.name} ($floor)." }
                        onSubmitReport(
                            safeTitle, safeDesc, selectedCategory, selectedSeverity,
                            selectedBuilding.name, floor, room, selectedBuilding.zone, landmark,
                            indoor, lat, lng, accuracy, locationSource, attachments.toList()
                        )
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .height(52.dp)
                        .testTag("submit_incident_button")
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Submit & Run AI")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
