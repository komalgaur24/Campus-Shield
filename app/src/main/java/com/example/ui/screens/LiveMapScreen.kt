package com.example.ui.screens

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CampusBuilding
import com.example.data.model.CampusDataset
import com.example.data.model.Incident
import com.example.data.model.LandmarkTag
import com.example.data.model.SharedRoute
import com.example.location.LocationIntelligenceManager
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.SafetyGreen
import com.example.ui.theme.SafetyRed
import com.example.ui.theme.SectionHeader
import com.example.ui.theme.severityColor
import com.example.ui.viewmodel.RouteTrackingState
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.launch
import kotlin.math.hypot

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveMapScreen(
    incidentsState: UiState<List<Incident>>,
    landmarksState: UiState<List<LandmarkTag>>,
    sharedRoutesState: UiState<List<SharedRoute>>,
    routeState: RouteTrackingState,
    ownerName: String,
    onAddLandmark: (
        name: String,
        category: String,
        building: String,
        floor: String,
        notes: String,
        mapX: Float,
        mapY: Float,
        lat: Double?,
        lng: Double?
    ) -> Unit,
    onToggleRouteTracking: (String) -> Unit,
    onAppendRouteCheckpoint: (Float, Float, Double?, Double?, String) -> Unit,
    onClearRoute: () -> Unit,
    onSyncRouteToCloud: () -> Unit,
    onImportFriendJson: (String) -> Unit,
    onLoadCloudRoute: (SharedRoute) -> Unit,
    onOpenIncident: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val textMeasurer = rememberTextMeasurer()

    val incidents = (incidentsState as? UiState.Success)?.data ?: emptyList()
    val landmarks = (landmarksState as? UiState.Success)?.data ?: emptyList()
    val sharedRoutes = (sharedRoutesState as? UiState.Success)?.data ?: emptyList()

    var is3DMode by remember { mutableStateOf(true) }
    var isExpandedMap by remember { mutableStateOf(false) }
    var tagPlacementMode by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }

    var selectedBuilding by remember { mutableStateOf<CampusBuilding?>(CampusDataset.buildings.first()) }
    var pendingTapCoords by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var showAddLandmarkDialog by remember { mutableStateOf(false) }
    var showJsonShareDialog by remember { mutableStateOf(false) }
    var showImportJsonDialog by remember { mutableStateOf(false) }
    var routeNameInput by remember { mutableStateOf(routeState.routeName) }

    val pulseTransition = rememberInfiniteTransition(label = "beacon")
    val pulseRadius by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    val gpsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        scope.launch {
            val captured = LocationIntelligenceManager.captureCurrentLocation(context)
            val targetBuilding = if (captured.latitude != null && captured.longitude != null) {
                CampusDataset.resolveNearestFacilities("", captured.latitude, captured.longitude).inferredBuilding
            } else null
            val mx = targetBuilding?.mapX ?: (0.48f + (routeState.points.size * 0.03f) % 0.2f)
            val my = targetBuilding?.mapY ?: (0.44f + (routeState.points.size * 0.02f) % 0.2f)
            onAppendRouteCheckpoint(
                mx,
                my,
                captured.latitude ?: targetBuilding?.latitude,
                captured.longitude ?: targetBuilding?.longitude,
                targetBuilding?.name ?: "GPS Point ${routeState.points.size + 1}"
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Live Campus Map & Routes",
                subtitle = "2D/3D spatial view • Landmark tagging • JSON route sharing",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { is3DMode = !is3DMode },
                            modifier = Modifier.testTag("toggle_3d_map_button")
                        ) {
                            Icon(Icons.Default.Layers, contentDescription = "Toggle 2D or 3D view", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(
                            onClick = { isExpandedMap = !isExpandedMap },
                            modifier = Modifier.testTag("expand_map_button")
                        ) {
                            Icon(
                                if (isExpandedMap) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = "Expand live map"
                            )
                        }
                    }
                }
            )
        }

        // Mode & Zoom Controls
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = is3DMode,
                    onClick = { is3DMode = !is3DMode },
                    label = { Text(if (is3DMode) "3D Isometric" else "2D Blueprint") }
                )
                FilterChip(
                    selected = tagPlacementMode,
                    onClick = { tagPlacementMode = !tagPlacementMode },
                    leadingIcon = { Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (tagPlacementMode) "Tap Map to Tag" else "Tag Landmark") }
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { zoom = (zoom - 0.25f).coerceIn(0.8f, 3.0f) }) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out")
                }
                IconButton(onClick = { zoom = (zoom + 0.25f).coerceIn(0.8f, 3.0f) }) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in")
                }
            }
        }

        // Interactive Campus Map Canvas
        item {
            val mapHeight = if (isExpandedMap) 500.dp else 330.dp
            val primaryColor = MaterialTheme.colorScheme.primary
            val secondaryColor = MaterialTheme.colorScheme.secondary
            val gridLineColor = MaterialTheme.colorScheme.outlineVariant
            val bgCanvasColor = MaterialTheme.colorScheme.surface
            val textColor = MaterialTheme.colorScheme.onSurface

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(mapHeight),
                shape = MaterialTheme.shapes.extraLarge,
                color = bgCanvasColor,
                border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.35f))
            ) {
                Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { canvasSize = it }
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoomChange, _ ->
                                    zoom = (zoom * zoomChange).coerceIn(0.8f, 3.0f)
                                    panOffset += pan
                                }
                            }
                            .pointerInput(tagPlacementMode, routeState.isTracking, zoom, panOffset) {
                                detectTapGestures { tap ->
                                    val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                                    val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                                    val nx = ((tap.x - w / 2f - panOffset.x) / zoom + w / 2f) / w
                                    val ny = ((tap.y - h / 2f - panOffset.y) / zoom + h / 2f) / h
                                    val cx = nx.coerceIn(0.05f, 0.95f)
                                    val cy = ny.coerceIn(0.05f, 0.95f)

                                    if (tagPlacementMode) {
                                        pendingTapCoords = cx to cy
                                        showAddLandmarkDialog = true
                                        tagPlacementMode = false
                                    } else if (routeState.isTracking) {
                                        val nearestBld = CampusDataset.buildings.minByOrNull {
                                            hypot(it.mapX - cx, it.mapY - cy)
                                        }
                                        val nearLabel = if (nearestBld != null && hypot(nearestBld.mapX - cx, nearestBld.mapY - cy) < 0.1f) {
                                            "Near ${nearestBld.shortCode}"
                                        } else {
                                            "Checkpoint ${routeState.points.size + 1}"
                                        }
                                        onAppendRouteCheckpoint(cx, cy, nearestBld?.latitude, nearestBld?.longitude, nearLabel)
                                    } else {
                                        val tappedBld = CampusDataset.buildings.minByOrNull {
                                            hypot(it.mapX - cx, it.mapY - cy)
                                        }
                                        if (tappedBld != null && hypot(tappedBld.mapX - cx, tappedBld.mapY - cy) < 0.12f) {
                                            selectedBuilding = tappedBld
                                        }
                                    }
                                }
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        fun toScreen(nx: Float, ny: Float): Offset {
                            val sx = ((nx * w) - w / 2f) * zoom + w / 2f + panOffset.x
                            val sy = ((ny * h) - h / 2f) * zoom + h / 2f + panOffset.y
                            return Offset(sx, sy)
                        }

                        // Blueprint Grid
                        val step = 40.dp.toPx() * zoom
                        var gx = (panOffset.x % step)
                        while (gx < w) {
                            drawLine(gridLineColor.copy(alpha = 0.35f), Offset(gx, 0f), Offset(gx, h), 1f)
                            gx += step
                        }
                        var gy = (panOffset.y % step)
                        while (gy < h) {
                            drawLine(gridLineColor.copy(alpha = 0.35f), Offset(0f, gy), Offset(w, gy), 1f)
                            gy += step
                        }

                        // Campus Walkways
                        val quadCenter = toScreen(0.48f, 0.44f)
                        CampusDataset.buildings.forEach { b ->
                            drawLine(
                                color = gridLineColor.copy(alpha = 0.6f),
                                start = quadCenter,
                                end = toScreen(b.mapX, b.mapY),
                                strokeWidth = 2f * zoom,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            )
                        }

                        // Buildings (2D or 3D Isometric Extrusion)
                        CampusDataset.buildings.forEach { b ->
                            val center = toScreen(b.mapX, b.mapY)
                            val bw = b.widthFactor * w * zoom
                            val bh = b.heightFactor * h * zoom
                            val isSelected = selectedBuilding?.id == b.id
                            val topLeft = Offset(center.x - bw / 2f, center.y - bh / 2f)

                            if (is3DMode) {
                                val depth = 12.dp.toPx() * b.height3D * zoom
                                val sidePath = Path().apply {
                                    moveTo(topLeft.x, topLeft.y + bh)
                                    lineTo(topLeft.x + bw, topLeft.y + bh)
                                    lineTo(topLeft.x + bw + depth * 0.55f, topLeft.y + bh - depth * 0.55f)
                                    lineTo(topLeft.x + bw + depth * 0.55f, topLeft.y - depth * 0.55f)
                                    lineTo(topLeft.x + bw, topLeft.y)
                                    lineTo(topLeft.x + bw, topLeft.y + bh)
                                    close()
                                }
                                drawPath(sidePath, color = primaryColor.copy(alpha = if (isSelected) 0.35f else 0.14f))
                            }

                            drawRoundRect(
                                color = if (isSelected) primaryColor.copy(alpha = 0.26f) else secondaryColor.copy(alpha = 0.14f),
                                topLeft = topLeft,
                                size = Size(bw, bh),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                            )
                            drawRoundRect(
                                color = if (isSelected) primaryColor else gridLineColor,
                                topLeft = topLeft,
                                size = Size(bw, bh),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                                style = Stroke(width = if (isSelected) 2.5.dp.toPx() else 1.dp.toPx())
                            )

                            drawLabelCentered(textMeasurer, b.shortCode, center, textColor)
                        }

                        // Emergency Resources (Medical, Security, Exits, Assembly)
                        CampusDataset.resources.forEach { res ->
                            val pt = toScreen(res.mapX, res.mapY)
                            val col = when (res.type) {
                                "Medical" -> SafetyRed
                                "Security" -> primaryColor
                                "FireExit" -> SafetyAmber
                                else -> SafetyGreen
                            }
                            drawCircle(color = col.copy(alpha = 0.25f), radius = 8.dp.toPx(), center = pt)
                            drawCircle(color = col, radius = 4.dp.toPx(), center = pt)
                        }

                        // Detailed User Landmarks
                        landmarks.forEach { lm ->
                            val pt = toScreen(lm.mapX.toFloat(), lm.mapY.toFloat())
                            drawCircle(color = Color(0xFF8B5CF6), radius = 6.dp.toPx(), center = pt)
                            drawCircle(color = Color.White, radius = 2.5.dp.toPx(), center = pt)
                        }

                        // Friend / Imported Route Overlay
                        if (routeState.importedFriendPoints.isNotEmpty()) {
                            val friendPath = Path()
                            routeState.importedFriendPoints.forEachIndexed { idx, p ->
                                val scr = toScreen(p.mapX, p.mapY)
                                if (idx == 0) friendPath.moveTo(scr.x, scr.y) else friendPath.lineTo(scr.x, scr.y)
                                drawCircle(SafetyAmber, radius = 4.5.dp.toPx(), center = scr)
                            }
                            if (routeState.importedFriendPoints.size >= 2) {
                                drawPath(
                                    friendPath,
                                    color = SafetyAmber,
                                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f))
                                )
                            }
                        }

                        // User Active Route Path
                        if (routeState.points.isNotEmpty()) {
                            val myPath = Path()
                            routeState.points.forEachIndexed { idx, p ->
                                val scr = toScreen(p.mapX, p.mapY)
                                if (idx == 0) myPath.moveTo(scr.x, scr.y) else myPath.lineTo(scr.x, scr.y)
                                drawCircle(primaryColor, radius = 5.dp.toPx(), center = scr)
                            }
                            if (routeState.points.size >= 2) {
                                drawPath(myPath, color = primaryColor, style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round))
                            }
                        }

                        // Live Incident Severity Beacons
                        incidents.filter { it.status != "RESOLVED" && it.status != "CLOSED" }.forEach { inc ->
                            val bld = CampusDataset.buildings.firstOrNull { it.name.equals(inc.building, ignoreCase = true) }
                            val mx = bld?.mapX ?: 0.5f
                            val my = bld?.mapY ?: 0.5f
                            val scr = toScreen(mx, my)
                            val col = severityColor(inc.severity)
                            drawCircle(color = col.copy(alpha = 0.22f), radius = 10.dp.toPx() * pulseRadius, center = scr)
                            drawCircle(color = col, radius = 6.dp.toPx(), center = scr)
                        }
                    }

                    // Legend Overlay
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = if (tagPlacementMode) "Tap anywhere on map to place Landmark"
                            else if (routeState.isTracking) "Tracking Active: Tap map to drop waypoints"
                            else "Pinch to zoom • Drag to pan • Tap building",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Selected Building Inspector
        selectedBuilding?.let { b ->
            val bIncidents = incidents.filter { it.building.equals(b.name, ignoreCase = true) }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${b.name} (${b.shortCode})", style = MaterialTheme.typography.titleMedium)
                            Text(b.zone, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Text("Facilities: ${b.facilities.joinToString(" • ")}", style = MaterialTheme.typography.bodySmall)
                        Text("Exits: ${b.exits.joinToString(" • ")} | Assembly: ${b.assemblyPoint}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (bIncidents.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            bIncidents.take(2).forEach { inc ->
                                TextButton(onClick = { onOpenIncident(inc.id) }) {
                                    Text("${inc.incidentCode}: ${inc.title} (${inc.severity})")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Route Tracking & JSON Location Share Panel
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Live Route Tracking & Friend Share", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${routeState.points.size} checkpoints • ${routeState.totalDistanceMeters.toInt()}m • Code ${routeState.shareCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (routeState.points.isNotEmpty()) {
                            IconButton(onClick = onClearRoute) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear tracked route")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = routeNameInput,
                        onValueChange = { routeNameInput = it },
                        label = { Text("Route Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onToggleRouteTracking(routeNameInput) },
                            modifier = Modifier.testTag("toggle_route_tracking_button")
                        ) {
                            Icon(Icons.Default.DirectionsWalk, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (routeState.isTracking) "Pause Tracking" else "Start Route")
                        }
                        OutlinedButton(
                            onClick = {
                                gpsLauncher.launch(
                                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                )
                            }
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("+ GPS Point")
                        }
                        OutlinedButton(
                            onClick = {
                                onSyncRouteToCloud()
                                showJsonShareDialog = true
                            },
                            modifier = Modifier.testTag("share_route_json_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share JSON")
                        }
                        OutlinedButton(
                            onClick = { showImportJsonDialog = true },
                            modifier = Modifier.testTag("import_route_json_button")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import Friend")
                        }
                    }

                    if (!routeState.importedFriendRouteName.isNullOrBlank()) {
                        Text(
                            text = "Overlaying: ${routeState.importedFriendRouteName} (${routeState.importedFriendPoints.size} points)",
                            style = MaterialTheme.typography.labelMedium,
                            color = SafetyAmber
                        )
                    }
                }
            }
        }

        // Cloud Shared Friend Routes
        if (sharedRoutes.isNotEmpty()) {
            item {
                Text("Shared Campus Routes", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(sharedRoutes, key = { it.id }) { rt ->
                        Surface(
                            onClick = { onLoadCloudRoute(rt) },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(rt.routeName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${rt.ownerName} • ${rt.totalDistanceMeters.toInt()}m",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Tagged Campus Landmarks List
        item {
            Text("Detailed Landmarks (${landmarks.size})", style = MaterialTheme.typography.titleSmall)
        }
        items(landmarks.take(10), key = { it.id }) { lm ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(lm.name, style = MaterialTheme.typography.titleSmall)
                        Text(lm.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                    Text(
                        "${lm.building} ${lm.floor} • Tagged by ${lm.ownerName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (lm.notes.isNotBlank()) {
                        Text(lm.notes, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    if (showAddLandmarkDialog) {
        val coords = pendingTapCoords ?: (0.5f to 0.5f)
        AddLandmarkDialog(
            mapX = coords.first,
            mapY = coords.second,
            onDismiss = { showAddLandmarkDialog = false },
            onSave = { name, cat, building, floor, notes ->
                val b = CampusDataset.buildings.firstOrNull { it.name == building }
                onAddLandmark(name, cat, building, floor, notes, coords.first, coords.second, b?.latitude, b?.longitude)
                showAddLandmarkDialog = false
            }
        )
    }

    if (showJsonShareDialog) {
        val jsonPayload = remember(routeState, ownerName) {
            LocationIntelligenceManager.exportRouteAndLocationJson(
                ownerName = ownerName,
                routeName = routeState.routeName,
                shareCode = routeState.shareCode,
                points = routeState.points,
                totalDistanceMeters = routeState.totalDistanceMeters,
                activeTracking = routeState.isTracking
            )
        }
        AlertDialog(
            onDismissRequest = { showJsonShareDialog = false },
            title = { Text("JSON Location & Route Share") },
            text = {
                OutlinedTextField(
                    value = jsonPayload,
                    onValueChange = {},
                    readOnly = true,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_TEXT, jsonPayload)
                            putExtra(Intent.EXTRA_SUBJECT, "CampusShield Route: ${routeState.routeName}")
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share Route JSON"))
                        showJsonShareDialog = false
                    }
                ) { Text("Share with Friend") }
            },
            dismissButton = {
                TextButton(onClick = { showJsonShareDialog = false }) { Text("Close") }
            }
        )
    }

    if (showImportJsonDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportJsonDialog = false },
            title = { Text("Import Friend JSON Route") },
            text = {
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = { jsonInput = it },
                    label = { Text("Paste Friend's Route JSON") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportFriendJson(jsonInput)
                        showImportJsonDialog = false
                    }
                ) { Text("Load on Map") }
            },
            dismissButton = {
                TextButton(onClick = { showImportJsonDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLabelCentered(
    measurer: TextMeasurer,
    text: String,
    center: Offset,
    color: Color
) {
    val result = measurer.measure(
        text = text,
        style = TextStyle(color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    )
    drawText(
        textLayoutResult = result,
        topLeft = Offset(center.x - result.size.width / 2f, center.y - result.size.height / 2f)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddLandmarkDialog(
    mapX: Float,
    mapY: Float,
    onDismiss: () -> Unit,
    onSave: (name: String, category: String, building: String, floor: String, notes: String) -> Unit
) {
    val nearestBld = remember(mapX, mapY) {
        CampusDataset.buildings.minByOrNull { hypot(it.mapX - mapX, it.mapY - mapY) }
            ?: CampusDataset.buildings.first()
    }
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Safe Zone") }
    var floor by remember { mutableStateOf(nearestBld.floors.firstOrNull().orEmpty()) }
    var notes by remember { mutableStateOf("") }
    val categories = listOf("Safe Zone", "AED / Medical", "Emergency Exit", "Meeting Point", "CCTV / Security")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tag Campus Landmark") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Coordinates: (%.2f, %.2f) near ${nearestBld.name}".format(mapX, mapY),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Landmark Name") },
                    placeholder = { Text("e.g., East Gate Blue Phone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = floor,
                    onValueChange = { floor = it },
                    label = { Text("Floor / Level") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Detailed Notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.ifBlank { "$category Pin" }, category, nearestBld.name, floor, notes) },
                modifier = Modifier.testTag("save_landmark_button")
            ) { Text("Save Landmark") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
