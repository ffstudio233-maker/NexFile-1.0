package com.example.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.database.VaultItemEntity
import com.example.models.FileCategory
import com.example.security.CryptoSecurityManager
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.PillTag
import com.example.ui.components.categoryIconAndTint
import com.example.ui.theme.AccentDanger
import com.example.ui.theme.AccentSuccess
import com.example.ui.theme.AccentVault
import com.example.ui.theme.LocalGlassPalette
import com.example.utils.FileUtils

@Composable
fun PinLockGate(
    title: String,
    subtitle: String,
    isSetupMode: Boolean,
    biometricAvailable: Boolean,
    onSubmitPin: (String) -> Boolean,
    onSetupPin: (String) -> Unit,
    onTriggerBiometric: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    var entered by remember { mutableStateOf("") }
    var firstSetupPin by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun handleDigit(d: String) {
        if (entered.length >= 6) return
        errorText = null
        entered += d
        if (entered.length == 4) {
            if (isSetupMode) {
                if (firstSetupPin == null) {
                    firstSetupPin = entered
                    entered = ""
                } else if (firstSetupPin == entered) {
                    onSetupPin(entered)
                    entered = ""
                    firstSetupPin = null
                } else {
                    errorText = "PINs didn't match. Try again."
                    firstSetupPin = null
                    entered = ""
                }
            } else {
                val ok = onSubmitPin(entered)
                if (!ok) {
                    errorText = "Incorrect PIN. Try again."
                    entered = ""
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(AccentVault.copy(alpha = 0.2f))
                .border(1.dp, AccentVault.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = AccentVault, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = when {
                isSetupMode && firstSetupPin != null -> "Confirm 4-Digit PIN"
                isSetupMode -> "Set 4-Digit PIN"
                else -> title
            },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)

        Spacer(Modifier.height(24.dp))

        // PIN dots
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(4) { idx ->
                val filled = idx < entered.length
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (filled) palette.accent else palette.glassCard)
                        .border(1.5.dp, if (filled) palette.accent else palette.glassBorder, CircleShape)
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = errorText ?: " ",
            style = MaterialTheme.typography.bodySmall,
            color = AccentDanger
        )
        Spacer(Modifier.height(16.dp))

        // Numeric Keypad
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("BIO", "0", "DEL")
        )
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    row.forEach { key ->
                        when (key) {
                            "BIO" -> {
                                if (!isSetupMode && biometricAvailable && onTriggerBiometric != null) {
                                    Surface(
                                        onClick = onTriggerBiometric,
                                        shape = CircleShape,
                                        color = palette.accent.copy(alpha = 0.16f),
                                        modifier = Modifier.size(68.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Fingerprint, contentDescription = "Unlock with biometric", tint = palette.accent, modifier = Modifier.size(30.dp))
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.size(68.dp))
                                }
                            }
                            "DEL" -> Surface(
                                onClick = { if (entered.isNotEmpty()) entered = entered.dropLast(1) },
                                shape = CircleShape,
                                color = palette.glassCard,
                                modifier = Modifier.size(68.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Backspace", tint = palette.textPrimary)
                                }
                            }
                            else -> Surface(
                                onClick = { handleDigit(key) },
                                shape = CircleShape,
                                color = palette.glassCardStrong,
                                modifier = Modifier
                                    .size(68.dp)
                                    .border(1.dp, palette.glassBorder, CircleShape)
                                    .testTag("pin_key_$key")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(key, style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppLockFullScreen(
    securityManager: CryptoSecurityManager,
    biometricEnabled: Boolean,
    onVerifyPin: (String) -> Boolean,
    onBiometricUnlocked: () -> Unit
) {
    val activity = LocalContext.current as? FragmentActivity
    val canBio = biometricEnabled && securityManager.canUseBiometric() && activity != null
    GlassBackdrop {
        PinLockGate(
            title = "Unlock NexFileO",
            subtitle = "Protected by SAYEM_6T9 App Lock",
            isSetupMode = false,
            biometricAvailable = canBio,
            onSubmitPin = onVerifyPin,
            onSetupPin = {},
            onTriggerBiometric = if (canBio) {
                {
                    securityManager.promptBiometric(
                        activity = activity!!,
                        title = "Unlock NexFileO",
                        subtitle = "Verify your identity to continue",
                        onSuccess = onBiometricUnlocked,
                        onError = {}
                    )
                }
            } else null
        )
    }
}

@Composable
fun SafeFolderScreen(
    hasPinConfigured: Boolean,
    isUnlocked: Boolean,
    biometricEnabled: Boolean,
    securityManager: CryptoSecurityManager,
    vaultItems: List<VaultItemEntity>,
    onSetupPin: (String) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onBiometricUnlocked: () -> Unit,
    onLockNow: () -> Unit,
    onImportFiles: () -> Unit,
    onImportMedia: () -> Unit,
    onOpenVaultItem: (VaultItemEntity) -> Unit,
    onRestoreVaultItem: (VaultItemEntity) -> Unit,
    onDeleteVaultItem: (VaultItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val activity = LocalContext.current as? FragmentActivity
    val canBio = biometricEnabled && securityManager.canUseBiometric() && activity != null
    var filterCat by remember { mutableStateOf("ALL") }
    var deleteTarget by remember { mutableStateOf<VaultItemEntity?>(null) }

    if (!isUnlocked) {
        PinLockGate(
            title = "Safe Folder Vault",
            subtitle = if (!hasPinConfigured) {
                "AES-256-GCM · Android Keystore protected"
            } else {
                "Enter your vault PIN or use biometric"
            },
            isSetupMode = !hasPinConfigured,
            biometricAvailable = canBio,
            onSubmitPin = onVerifyPin,
            onSetupPin = onSetupPin,
            onTriggerBiometric = if (canBio) {
                {
                    securityManager.promptBiometric(
                        activity = activity!!,
                        title = "Unlock Safe Folder",
                        subtitle = "Access AES-256-GCM encrypted files",
                        onSuccess = onBiometricUnlocked,
                        onError = {}
                    )
                }
            } else null,
            modifier = modifier
        )
        return
    }

    val filtered = if (filterCat == "ALL") vaultItems else vaultItems.filter { it.category == filterCat }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Safe Folder", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        Spacer(Modifier.width(8.dp))
                        PillTag(label = "AES-256-GCM", tint = AccentSuccess)
                    }
                    Text("${vaultItems.size} encrypted file(s) · Hardware Keystore", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
                IconButton(onClick = onLockNow, modifier = Modifier.testTag("vault_lock_now")) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = "Lock Safe Folder now", tint = AccentVault)
                }
            }
        }

        // Security recovery notice
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = AccentVault)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Keys never leave this device's Android Keystore. Uninstalling the app or clearing app data permanently destroys encrypted vault access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }

        // Import CTAs
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onImportMedia, modifier = Modifier.weight(1f).testTag("vault_import_media")) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Media")
                }
                OutlinedButton(onClick = onImportFiles, modifier = Modifier.weight(1f).testTag("vault_import_files")) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Files")
                }
            }
        }

        // Filter Chips
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL" to "All", "IMAGES" to "Photos", "VIDEOS" to "Videos", "DOCUMENTS" to "Docs").forEach { (k, label) ->
                    FilterChip(
                        selected = filterCat == k,
                        onClick = { filterCat = k },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyGlassState(
                    icon = Icons.Rounded.Lock,
                    title = "Vault is empty",
                    subtitle = "Import photos, videos, or documents to lock them with AES-256-GCM encryption."
                )
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                val cat = runCatching { FileCategory.valueOf(item.category) }.getOrDefault(FileCategory.OTHER)
                val (icon, tint) = categoryIconAndTint(cat)
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    onClick = { onOpenVaultItem(item) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(tint.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = null, tint = tint)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.displayName, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${FileUtils.formatBytes(item.originalSizeBytes)} · Encrypted",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                        IconButton(onClick = { onRestoreVaultItem(item) }) {
                            Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Restore to workspace", tint = AccentSuccess)
                        }
                        IconButton(onClick = { deleteTarget = item }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete from vault", tint = AccentDanger)
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete encrypted file?") },
            text = { Text("Permanently remove \"${target.displayName}\" from Safe Folder?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteVaultItem(target)
                    deleteTarget = null
                }) { Text("Delete", color = AccentDanger) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }
}
