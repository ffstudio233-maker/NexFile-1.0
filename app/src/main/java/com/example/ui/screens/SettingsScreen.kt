package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.models.StorageStats
import com.example.preferences.AppPreferences
import com.example.ui.components.GlassCard
import com.example.ui.components.PillTag
import com.example.ui.components.categoryIconAndTint
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.buildGlassPalette
import com.example.utils.FileUtils

@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    storageStats: StorageStats?,
    onSelectTheme: (ThemeMode) -> Unit,
    onPickCustomBackground: () -> Unit,
    onSetupAppLockPin: (String) -> Unit,
    onDisableAppLock: () -> Unit,
    onToggleAppLockAuto: (Boolean) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onToggleHtmlJs: (Boolean) -> Unit,
    onUpdateDeviceName: (String) -> Unit,
    onExportMetadata: () -> Unit,
    onImportMetadata: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showDeviceNameDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text("Settings & Themes", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Text("Global Theme Engine controlled by MainActivity", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }
        }

        // Global Theme Gallery
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp, strong = true) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = palette.accent)
                        Spacer(Modifier.width(8.dp))
                        Text("Theme Engine (6 Modes)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    }
                    ThemeMode.entries.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { mode ->
                                val preview = buildGlassPalette(mode, systemDark = true, customUri = prefs.customBackgroundUri)
                                val selected = prefs.themeMode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(82.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Brush.linearGradient(listOf(preview.bgStart, preview.bgMid, preview.bgEnd)))
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) palette.accent else preview.glassBorder,
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable {
                                            if (mode == ThemeMode.CUSTOM && prefs.customBackgroundUri == null) {
                                                onPickCustomBackground()
                                            } else {
                                                onSelectTheme(mode)
                                            }
                                        }
                                        .testTag("theme_card_${mode.key}")
                                ) {
                                    if (preview.backgroundRes != null) {
                                        Image(
                                            painter = painterResource(preview.backgroundRes),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            alpha = 0.65f,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(preview.scrimColor)
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(mode.label, style = MaterialTheme.typography.labelLarge, color = preview.textPrimary)
                                            if (selected) {
                                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Active", tint = palette.accent, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Text(mode.subtitle, style = MaterialTheme.typography.labelSmall, color = preview.textSecondary, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = onPickCustomBackground, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pick Custom Wallpaper (Photo Picker)")
                    }
                }
            }
        }

        // Storage Analysis Breakdown
        if (storageStats != null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, tint = palette.accent)
                            Spacer(Modifier.width(8.dp))
                            Text("Storage Analysis", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        }
                        val totalWs = storageStats.workspaceBytes.coerceAtLeast(1L)
                        storageStats.categories.forEach { stat ->
                            val (icon, tint) = categoryIconAndTint(stat.category)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${stat.category.label} (${stat.fileCount})", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                                        Text(FileUtils.formatBytes(stat.bytes), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { (stat.bytes.toFloat() / totalWs).coerceIn(0f, 1f) },
                                        color = tint,
                                        trackColor = palette.glassBorder.copy(alpha = 0.2f),
                                        strokeCap = StrokeCap.Round,
                                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Security & Privacy
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.accent)
                        Spacer(Modifier.width(8.dp))
                        Text("App Lock & Security", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("App Lock PIN", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                            Text(
                                if (prefs.appLockEnabled) "Enabled (PBKDF2 salted hash)" else "Not enabled",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        if (prefs.appLockEnabled) {
                            TextButton(onClick = onDisableAppLock) { Text("Disable") }
                        } else {
                            Button(onClick = { showPinSetupDialog = true }) { Text("Set PIN") }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Auto-lock on background", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        Switch(checked = prefs.appLockAutoLock, onCheckedChange = onToggleAppLockAuto)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Biometric unlock", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        }
                        Switch(checked = prefs.biometricEnabled, onCheckedChange = onToggleBiometric)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = palette.accentTertiary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("HTML Viewer JS by default", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        }
                        Switch(checked = prefs.htmlJsEnabledDefault, onCheckedChange = onToggleHtmlJs)
                    }
                }
            }
        }

        // Nearby Identity & Migration
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Devices, contentDescription = null, tint = palette.accent)
                        Spacer(Modifier.width(8.dp))
                        Text("Nearby & Data Migration", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDeviceNameDialog = true }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Nearby Device Name", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                            Text(prefs.deviceName, style = MaterialTheme.typography.bodySmall, color = palette.accent)
                        }
                        PillTag(label = "Edit", tint = palette.accent)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onExportMetadata, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export JSON")
                        }
                        OutlinedButton(onClick = onImportMetadata, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import JSON")
                        }
                    }
                    Text(
                        "Exports starred items, settings, playlists, and transfer history. Encrypted vault blobs are bound to this device's Keystore and are never exported unencrypted.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        }

        // About Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = palette.accent)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("NexFileO · Native Android Edition", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Text("Designed & Engineered for SAYEM_6T9 · Jetpack Compose + Media3 + Nearby Connections 19.5.1", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    }
                }
            }
        }
    }

    if (showPinSetupDialog) {
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinSetupDialog = false },
            title = { Text("Set App Lock PIN") },
            text = {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                    placeholder = { Text("4-digit numeric PIN") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pin.length == 4) {
                        onSetupAppLockPin(pin)
                        showPinSetupDialog = false
                    }
                }) { Text("Save PIN") }
            },
            dismissButton = { TextButton(onClick = { showPinSetupDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDeviceNameDialog) {
        var name by remember { mutableStateOf(prefs.deviceName) }
        AlertDialog(
            onDismissRequest = { showDeviceNameDialog = false },
            title = { Text("Nearby Device Name") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 32) name = it },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) onUpdateDeviceName(name)
                    showDeviceNameDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showDeviceNameDialog = false }) { Text("Cancel") } }
        )
    }
}
