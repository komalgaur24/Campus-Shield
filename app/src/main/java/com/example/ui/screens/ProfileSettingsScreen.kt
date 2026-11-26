package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.firebase.signOutUser
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.theme.SafetyGreen
import com.example.ui.theme.SectionHeader

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSettingsScreen(
    userProfile: UserProfile?,
    privateInfo: UserPrivateInfo?,
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    onSaveProfile: (
        displayName: String,
        username: String,
        role: UserRole,
        department: String,
        campusId: String,
        bio: String,
        avatarColorHex: String,
        avatarIcon: String,
        recoveryEmail: String,
        phone: String,
        notifyIncidents: Boolean,
        notifyAlarms: Boolean,
        sharePreciseGps: Boolean
    ) -> Unit,
    onSeedDemoData: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var displayName by remember(userProfile?.userId) { mutableStateOf(userProfile?.displayName ?: "") }
    var username by remember(userProfile?.userId) { mutableStateOf(userProfile?.username ?: "") }
    var selectedRole by remember(userProfile?.userId) { mutableStateOf(UserRole.fromLabel(userProfile?.role)) }
    var department by remember(userProfile?.userId) { mutableStateOf(userProfile?.department ?: selectedRole.defaultDepartment) }
    var campusId by remember(userProfile?.userId) { mutableStateOf(userProfile?.campusId ?: "") }
    var bio by remember(userProfile?.userId) { mutableStateOf(userProfile?.bio ?: "") }
    var avatarColorHex by remember(userProfile?.userId) { mutableStateOf(userProfile?.avatarColorHex ?: "#00D4FF") }
    var avatarIcon by remember(userProfile?.userId) { mutableStateOf(userProfile?.avatarIcon ?: "shield") }

    var recoveryEmail by remember(privateInfo?.userId) { mutableStateOf(privateInfo?.recoveryEmail ?: privateInfo?.email ?: "") }
    var phone by remember(privateInfo?.userId) { mutableStateOf(privateInfo?.phone ?: "") }
    var notifyIncidents by remember(privateInfo?.userId) { mutableStateOf(privateInfo?.notifyIncidents ?: true) }
    var notifyAlarms by remember(privateInfo?.userId) { mutableStateOf(privateInfo?.notifyAlarms ?: true) }
    var sharePreciseGps by remember(privateInfo?.userId) { mutableStateOf(privateInfo?.sharePreciseGps ?: true) }

    var showRecoveryDialog by remember { mutableStateOf(false) }

    val colorChoices = listOf(
        "#00D4FF" to Color(0xFF00D4FF),
        "#14B8A6" to Color(0xFF14B8A6),
        "#8B5CF6" to Color(0xFF8B5CF6),
        "#10B981" to Color(0xFF10B981),
        "#F59E0B" to Color(0xFFF59E0B)
    )
    val iconChoices = listOf(
        "shield" to Icons.Default.Shield,
        "security" to Icons.Default.Security,
        "medical" to Icons.Default.HealthAndSafety,
        "school" to Icons.Default.School,
        "person" to Icons.Default.Person
    )

    val activeColor = colorChoices.firstOrNull { it.first == avatarColorHex }?.second ?: MaterialTheme.colorScheme.primary
    val activeIcon = iconChoices.firstOrNull { it.first == avatarIcon }?.second ?: Icons.Default.Shield

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Profile & Preferences",
                subtitle = "Personalize your role, avatar, appearance, and account recovery"
            )
        }

        // Personalized Avatar Preview Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(activeColor.copy(alpha = 0.18f))
                                .border(2.dp, activeColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(activeIcon, contentDescription = "Profile avatar", tint = activeColor, modifier = Modifier.size(30.dp))
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(displayName.ifBlank { "Campus Member" }, style = MaterialTheme.typography.titleLarge)
                            Text("@${username.ifBlank { "member" }} • ${selectedRole.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = SafetyGreen, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    if (userProfile?.accountVerified != false) "Verified Campus Account" else "Verification Pending",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SafetyGreen
                                )
                            }
                        }
                    }

                    Text("Avatar Accent", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        colorChoices.forEach { (hex, col) ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .border(
                                        width = if (avatarColorHex == hex) 3.dp else 0.dp,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        shape = CircleShape
                                    )
                                    .clickable { avatarColorHex = hex }
                            )
                        }
                    }

                    Text("Avatar Emblem", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        iconChoices.forEach { (key, ic) ->
                            FilterChip(
                                selected = avatarIcon == key,
                                onClick = { avatarIcon = key },
                                label = { Icon(ic, contentDescription = key, modifier = Modifier.size(18.dp)) }
                            )
                        }
                    }
                }
            }
        }

        // Identity & Role Switching
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Account Details & Role", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        prefix = { Text("@") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Campus Role", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        UserRole.entries.forEach { role ->
                            FilterChip(
                                selected = selectedRole == role,
                                onClick = {
                                    selectedRole = role
                                    department = role.defaultDepartment
                                },
                                label = { Text(role.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = department,
                        onValueChange = { department = it },
                        label = { Text("Department") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = campusId,
                        onValueChange = { campusId = it },
                        label = { Text("Campus ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text("Bio / Emergency Note") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Recovery, Alerts, Privacy & Theme
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Appearance & Account Recovery", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("system" to "System", "dark" to "Dark", "light" to "Light").forEach { (mode, label) ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                label = { Text(label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = recoveryEmail,
                        onValueChange = { recoveryEmail = it },
                        label = { Text("Recovery Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Emergency Phone (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Real-Time Incident Alerts", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = notifyIncidents, onCheckedChange = { notifyIncidents = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Scheduled Alarm Alerts", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = notifyAlarms, onCheckedChange = { notifyAlarms = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Attach Precise GPS on Reports", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = sharePreciseGps, onCheckedChange = { sharePreciseGps = it })
                    }

                    OutlinedButton(
                        onClick = { showRecoveryDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.LockReset, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Recovery Mail & Verification Link")
                    }
                }
            }
        }

        // Save, Seed Demo & Sign Out
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        onSaveProfile(
                            displayName,
                            username,
                            selectedRole,
                            department,
                            campusId,
                            bio,
                            avatarColorHex,
                            avatarIcon,
                            recoveryEmail,
                            phone,
                            notifyIncidents,
                            notifyAlarms,
                            sharePreciseGps
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_profile_settings_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Profile & Sync")
                }

                OutlinedButton(
                    onClick = onSeedDemoData,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("seed_demo_data_button")
                ) {
                    Icon(Icons.Default.Dataset, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Populate Sample Demo Incidents")
                }

                OutlinedButton(
                    onClick = {
                        signOutUser(credentialManager = credentialManager, scope = scope)
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }

    if (showRecoveryDialog) {
        AccountRecoveryDialog(onDismiss = { showRecoveryDialog = false })
    }
}
