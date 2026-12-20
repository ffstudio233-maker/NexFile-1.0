package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.database.TransferHistoryEntity
import com.example.models.ActiveTransfer
import com.example.models.NearbyRole
import com.example.sharing.NearbyShareManager
import com.example.sharing.NearbyUiState
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.components.PillTag
import com.example.ui.theme.AccentDanger
import com.example.ui.theme.AccentSuccess
import com.example.ui.theme.AccentWarning
import com.example.ui.theme.LocalGlassPalette
import com.example.utils.FileUtils
import java.io.File

@Composable
fun NearbyShareScreen(
    deviceName: String,
    nearbyState: NearbyUiState,
    nearbyManager: NearbyShareManager,
    history: List<TransferHistoryEntity>,
    onPickFilesToSend: () -> Unit,
    onClearHistory: () -> Unit,
    initialTab: Int = 0,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    var tab by remember(initialTab) { mutableIntStateOf(initialTab) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            if (tab == 0) nearbyManager.startDiscovery() else nearbyManager.startAdvertising(deviceName)
        }
    }

    val isScanning = nearbyState.role == NearbyRole.DISCOVERING || nearbyState.role == NearbyRole.ADVERTISING
    val pulse by rememberInfiniteTransition(label = "radar").animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse"
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Nearby Share", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Text("Offline peer-to-peer transfer · Google Nearby Connections", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }
        }

        // Play Services / Error Alert Banner
        if (!nearbyState.isPlayServicesAvailable) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, strong = true) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = AccentWarning)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Google Play Services is unavailable on this device/emulator. Real Nearby discovery requires a supported Android device with Play Services.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }

        nearbyState.errorMessage?.let { err ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, strong = true) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = AccentDanger)
                        Spacer(Modifier.width(8.dp))
                        Text(err, style = MaterialTheme.typography.bodySmall, color = AccentDanger, modifier = Modifier.weight(1f))
                        IconButton(onClick = { nearbyManager.clearError() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = palette.textSecondary)
                        }
                    }
                }
            }
        }

        // Mode Tabs
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    label = { Text("Send") },
                    leadingIcon = { Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("share_tab_send")
                )
                FilterChip(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    label = { Text("Receive") },
                    leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("share_tab_receive")
                )
                FilterChip(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    label = { Text("History (${history.size})") },
                    modifier = Modifier.testTag("share_tab_history")
                )
            }
        }

        if (tab == 0 || tab == 1) {
            // Radar Visualizer Status Card
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26.dp, strong = true) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(modifier = Modifier.size(130.dp), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val c = Offset(size.width / 2f, size.height / 2f)
                                val maxR = size.minDimension / 2f
                                if (isScanning) {
                                    drawCircle(
                                        color = palette.accent.copy(alpha = (1f - pulse) * 0.6f),
                                        radius = maxR * pulse,
                                        center = c,
                                        style = Stroke(width = 3.dp.toPx())
                                    )
                                    val p2 = (pulse + 0.5f) % 1f
                                    drawCircle(
                                        color = palette.accentTertiary.copy(alpha = (1f - p2) * 0.5f),
                                        radius = maxR * p2,
                                        center = c,
                                        style = Stroke(width = 2.dp.toPx())
                                    )
                                } else {
                                    drawCircle(
                                        color = palette.glassBorder.copy(alpha = 0.35f),
                                        radius = maxR * 0.85f,
                                        center = c,
                                        style = Stroke(width = 1.5.dp.toPx())
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (nearbyState.connectedDevice != null) Icons.Rounded.CheckCircle else Icons.Rounded.Radar,
                                contentDescription = "Nearby radar",
                                tint = if (nearbyState.connectedDevice != null) AccentSuccess else palette.accent,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        PillTag(label = nearbyState.role.name, tint = if (nearbyState.connectedDevice != null) AccentSuccess else palette.accent)
                        Spacer(Modifier.height(6.dp))
                        Text(nearbyState.statusMessage, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (isScanning || nearbyState.connectedDevice != null) {
                                OutlinedButton(onClick = { nearbyManager.stopAll() }) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Stop")
                                }
                            } else {
                                Button(
                                    onClick = {
                                        if (nearbyManager.hasRequiredPermissions()) {
                                            if (tab == 0) nearbyManager.startDiscovery() else nearbyManager.startAdvertising(deviceName)
                                        } else {
                                            permissionLauncher.launch(nearbyManager.requiredPermissions())
                                        }
                                    },
                                    modifier = Modifier.testTag("nearby_start_button")
                                ) {
                                    Text(if (tab == 0) "Scan Receivers" else "Wait for Sender")
                                }
                            }
                            if (tab == 0) {
                                OutlinedButton(onClick = onPickFilesToSend) {
                                    Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pick Files")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Send tab selected files & discovered devices
        if (tab == 0) {
            if (nearbyState.selectedSendPaths.isNotEmpty()) {
                item {
                    Text("Queued to Send (${nearbyState.selectedSendPaths.size})", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                }
                items(nearbyState.selectedSendPaths, key = { it }) { path ->
                    val f = File(path)
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(f.name, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(FileUtils.formatBytes(f.length()), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            }
                            IconButton(onClick = { nearbyManager.removeSendPath(path) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove queued file", tint = palette.textSecondary)
                            }
                        }
                    }
                }
                if (nearbyState.connectedDevice != null) {
                    item {
                        Button(
                            onClick = { nearbyManager.sendSelectedFiles() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Send ${nearbyState.selectedSendPaths.size} File(s) to ${nearbyState.connectedDevice.name}")
                        }
                    }
                }
            }

            if (nearbyState.discoveredDevices.isNotEmpty()) {
                item {
                    Text("Discovered Nearby Devices", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                }
                items(nearbyState.discoveredDevices, key = { it.endpointId }) { dev ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp,
                        onClick = { nearbyManager.requestConnection(dev.endpointId, deviceName) }
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Devices, contentDescription = null, tint = palette.accent, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dev.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Text("Tap to request secure pairing", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            }
                            PillTag(label = "Connect", tint = palette.accent)
                        }
                    }
                }
            }
        }

        // Security badge on Receive tab
        if (tab == 1) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = AccentSuccess)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Files are verified with 4-digit pairing codes + SHA-256 checksums, sanitized against path traversal, saved to Received/, and APKs are never auto-executed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }

        // Active transfers
        if (nearbyState.activeTransfers.isNotEmpty() && tab != 2) {
            item {
                Text("Active Transfers", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            }
            items(nearbyState.activeTransfers, key = { it.id }) { tx ->
                ActiveTransferCard(
                    transfer = tx,
                    onCancel = { nearbyManager.cancelTransfer(tx.id) },
                    onRetry = { nearbyManager.retryTransfer(tx) }
                )
            }
        }

        // History Tab
        if (tab == 2) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Transfer History", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    if (history.isNotEmpty()) {
                        TextButton(onClick = onClearHistory) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clear")
                        }
                    }
                }
            }
            if (history.isEmpty()) {
                item {
                    EmptyGlassState(
                        icon = Icons.Rounded.Radar,
                        title = "No transfers yet",
                        subtitle = "Completed and failed Nearby transfers are logged here."
                    )
                }
            } else {
                items(history, key = { it.id }) { h ->
                    val statusTint = when (h.status) {
                        "COMPLETED" -> AccentSuccess
                        "CANCELLED" -> AccentWarning
                        else -> AccentDanger
                    }
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (h.direction == "SENT") Icons.Rounded.Upload else Icons.Rounded.Download,
                                contentDescription = h.direction,
                                tint = palette.accent
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(h.fileName, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${h.direction} · ${h.peerName} · ${FileUtils.formatBytes(h.sizeBytes)} · ${FileUtils.formatDate(h.timestamp)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            PillTag(label = h.status, tint = statusTint)
                        }
                    }
                }
            }
        }
    }

    // Pairing verification dialog
    nearbyState.pendingConnection?.let { peer ->
        AlertDialog(
            onDismissRequest = { nearbyManager.rejectConnection(peer.endpointId) },
            title = { Text("Verify Secure Pairing") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (peer.isIncomingConnection) "${peer.name} wants to connect and transfer files."
                        else "Connecting to ${peer.name}. Confirm this code matches on both devices:"
                    )
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, strong = true) {
                        Text(
                            text = peer.authenticationToken ?: "----",
                            style = MaterialTheme.typography.displayMedium,
                            color = palette.accent,
                            modifier = Modifier
                                .padding(16.dp)
                                .align(Alignment.Center)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { nearbyManager.acceptConnection(peer.endpointId) }) {
                    Text("Accept")
                }
            },
            dismissButton = {
                TextButton(onClick = { nearbyManager.rejectConnection(peer.endpointId) }) {
                    Text("Reject", color = AccentDanger)
                }
            }
        )
    }
}

@Composable
private fun ActiveTransferCard(
    transfer: ActiveTransfer,
    onCancel: () -> Unit,
    onRetry: () -> Unit
) {
    val palette = LocalGlassPalette.current
    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, strong = true) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(transfer.fileName, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${transfer.direction} · ${transfer.peerName} · ${FileUtils.formatBytes(transfer.bytesTransferred)} / ${FileUtils.formatBytes(transfer.totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                if (transfer.status == "ACTIVE" || transfer.status == "PENDING") {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Rounded.Cancel, contentDescription = "Cancel transfer", tint = AccentDanger)
                    }
                } else if (transfer.status == "FAILED") {
                    IconButton(onClick = onRetry) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Retry transfer", tint = palette.accent)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { transfer.progress },
                color = palette.accent,
                trackColor = palette.glassBorder.copy(alpha = 0.25f),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${FileUtils.formatBytes(transfer.speedBytesPerSec)}/s", style = MaterialTheme.typography.labelSmall, color = palette.accent)
                val eta = if (transfer.etaSeconds > 0L) "ETA ${transfer.etaSeconds}s" else transfer.status
                Text(eta, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            }
        }
    }
}
