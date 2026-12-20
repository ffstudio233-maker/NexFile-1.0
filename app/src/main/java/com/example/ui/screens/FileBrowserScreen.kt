package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.database.PlaylistEntity
import com.example.models.ClipboardAction
import com.example.models.FileCategory
import com.example.models.FileItem
import com.example.models.SortDirection
import com.example.models.SortOption
import com.example.models.ViewMode
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.FileGridCard
import com.example.ui.components.FileRowItem
import com.example.ui.components.GlassCard
import com.example.ui.components.PillTag
import com.example.ui.theme.AccentDanger
import com.example.ui.theme.AccentVault
import com.example.ui.theme.LocalGlassPalette
import com.example.utils.FileUtils
import com.example.viewmodel.BrowserUiState
import java.io.File

@Composable
fun FileBrowserScreen(
    browser: BrowserUiState,
    viewMode: ViewMode,
    sortOption: SortOption,
    sortDirection: SortDirection,
    playlists: List<PlaylistEntity>,
    onNavigateDir: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onOpenItem: (FileItem) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onToggleViewMode: () -> Unit,
    onSetSort: (SortOption, SortDirection) -> Unit,
    onSetFilter: (FileCategory) -> Unit,
    onSearch: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onCreateFile: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (List<String>) -> Unit,
    onCopy: (List<String>) -> Unit,
    onCut: (List<String>) -> Unit,
    onPaste: () -> Unit,
    onClearClipboard: () -> Unit,
    onToggleStar: (FileItem) -> Unit,
    onCompress: (String) -> Unit,
    onExtract: (String) -> Unit,
    onShowProperties: (String) -> Unit,
    onDismissProperties: () -> Unit,
    onLockToVault: (String) -> Unit,
    onSendNearby: (List<String>) -> Unit,
    onImportFiles: () -> Unit,
    onOpenSafFolder: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current

    var showSortMenu by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showZipDialog by remember { mutableStateOf(false) }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileItem?>(null) }
    var deleteConfirmPaths by remember { mutableStateOf<List<String>?>(null) }
    var actionTarget by remember { mutableStateOf<FileItem?>(null) }
    var searchVisible by remember { mutableStateOf(browser.searchQuery.isNotBlank()) }

    val displayedItems = when {
        browser.searchQuery.isNotBlank() -> browser.searchResults
        browser.isSafMode -> browser.safItems
        else -> browser.items
    }
    val selectionMode = browser.selectedPaths.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        // Header bar or Multi-Select action bar
        if (selectionMode) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                strong = true
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClearSelection) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear selection", tint = palette.textPrimary)
                    }
                    Text(
                        "${browser.selectedPaths.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onSelectAll) {
                        Icon(Icons.Rounded.SelectAll, contentDescription = "Select all", tint = palette.accent)
                    }
                    IconButton(onClick = { onCopy(browser.selectedPaths.toList()) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = palette.textPrimary)
                    }
                    IconButton(onClick = { onCut(browser.selectedPaths.toList()) }) {
                        Icon(Icons.Rounded.ContentCut, contentDescription = "Cut", tint = palette.textPrimary)
                    }
                    IconButton(onClick = { showZipDialog = true }) {
                        Icon(Icons.Rounded.Archive, contentDescription = "Compress ZIP", tint = palette.textPrimary)
                    }
                    IconButton(onClick = { deleteConfirmPaths = browser.selectedPaths.toList() }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete selected", tint = AccentDanger)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (browser.breadcrumbs.size > 1 || browser.isSafMode || browser.activeCategory != null) {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Navigate up", tint = palette.textPrimary)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = browser.breadcrumbs.lastOrNull()?.first ?: "Files",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${displayedItems.size} item(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                IconButton(onClick = { searchVisible = !searchVisible }, modifier = Modifier.testTag("browser_search_toggle")) {
                    Icon(Icons.Rounded.Search, contentDescription = "Toggle search", tint = palette.textPrimary)
                }
                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort options", tint = palette.textPrimary)
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        SortOption.entries.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text("${opt.label}${if (opt == sortOption) " (${sortDirection.name})" else ""}") },
                                onClick = {
                                    val dir = if (opt == sortOption && sortDirection == SortDirection.ASC) SortDirection.DESC else SortDirection.ASC
                                    onSetSort(opt, dir)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
                IconButton(onClick = onToggleViewMode, modifier = Modifier.testTag("browser_view_toggle")) {
                    Icon(
                        if (viewMode == ViewMode.LIST) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                        contentDescription = "Toggle grid or list view",
                        tint = palette.accent
                    )
                }
            }
        }

        // Breadcrumbs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            browser.breadcrumbs.forEachIndexed { idx, (label, path) ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (idx == browser.breadcrumbs.lastIndex) palette.accent else palette.textSecondary,
                    modifier = Modifier
                        .clickable(enabled = path.isNotBlank() && !browser.isSafMode) { onNavigateDir(path) }
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                )
                if (idx < browser.breadcrumbs.lastIndex) {
                    Text("/", color = palette.textSecondary.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 2.dp))
                }
            }
        }

        // Live Search Input
        if (searchVisible) {
            OutlinedTextField(
                value = browser.searchQuery,
                onValueChange = onSearch,
                placeholder = { Text("Search file name or extension…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (browser.searchQuery.isNotBlank()) {
                        IconButton(onClick = { onSearch("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .testTag("browser_search_input")
            )
        }

        // Quick action toolbar row (New Folder, New File, Import, SAF)
        if (!selectionMode && !browser.isSafMode && browser.activeCategory == null) {
            LazyRow(
                modifier = Modifier.padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = false,
                        onClick = { showNewFolderDialog = true },
                        label = { Text("Folder") },
                        leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("btn_new_folder")
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = { showNewFileDialog = true },
                        label = { Text("New File") },
                        leadingIcon = { Icon(Icons.Rounded.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = onImportFiles,
                        label = { Text("Import") },
                        leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = onOpenSafFolder,
                        label = { Text("Device SAF") }
                    )
                }
            }
        }

        // Filter Chips
        if (browser.activeCategory == null && !browser.isSafMode) {
            LazyRow(
                modifier = Modifier.padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(FileCategory.entries) { cat ->
                    FilterChip(
                        selected = browser.filterCategory == cat,
                        onClick = { onSetFilter(cat) },
                        label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        // Audio playlists quick section when browsing Audio category
        if (browser.activeCategory == FileCategory.AUDIO) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                    if (playlists.isEmpty()) {
                        PillTag(label = "No playlists yet", tint = palette.textSecondary)
                    } else {
                        playlists.forEach { pl ->
                            PillTag(label = pl.name, tint = palette.accent)
                        }
                    }
                }
                IconButton(onClick = { showPlaylistDialog = true }) {
                    Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Create playlist", tint = palette.accent)
                }
            }
        }

        // Clipboard Paste Banner
        if (browser.clipboard != null && !browser.isSafMode && browser.activeCategory == null) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                cornerRadius = 16.dp,
                strong = true
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = palette.accent)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${browser.clipboard.paths.size} item(s) ready to ${if (browser.clipboard.action == ClipboardAction.CUT) "move" else "copy"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onClearClipboard) { Text("Cancel") }
                    Button(onClick = onPaste) { Text("Paste") }
                }
            }
        }

        // Main File List / Grid
        Box(modifier = Modifier.weight(1f)) {
            when {
                browser.isLoading -> CircularProgressIndicator(
                    color = palette.accent,
                    modifier = Modifier.align(Alignment.Center)
                )
                displayedItems.isEmpty() -> EmptyGlassState(
                    icon = Icons.Rounded.FolderOpen,
                    title = if (browser.searchQuery.isNotBlank()) "No matches found" else "Folder is empty",
                    subtitle = if (browser.searchQuery.isNotBlank()) {
                        "Try another keyword or clear your filter."
                    } else {
                        "Create a new folder or import real files from your device."
                    },
                    action = if (browser.searchQuery.isBlank() && !browser.isSafMode) {
                        {
                            OutlinedButton(onClick = onImportFiles) {
                                Text("Import Files")
                            }
                        }
                    } else null
                )
                viewMode == ViewMode.LIST -> LazyColumn(
                    contentPadding = PaddingValues(bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(displayedItems, key = { it.id }) { item ->
                        FileRowItem(
                            item = item,
                            isSelected = item.path in browser.selectedPaths,
                            selectionMode = selectionMode,
                            onClick = { onOpenItem(item) },
                            onSelectToggle = { onToggleSelect(item.path) },
                            onMoreClick = { actionTarget = item }
                        )
                    }
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(146.dp),
                    contentPadding = PaddingValues(bottom = 110.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(displayedItems, key = { it.id }) { item ->
                        FileGridCard(
                            item = item,
                            isSelected = item.path in browser.selectedPaths,
                            selectionMode = selectionMode,
                            onClick = { onOpenItem(item) },
                            onSelectToggle = { onToggleSelect(item.path) },
                            onMoreClick = { actionTarget = item }
                        )
                    }
                }
            }
        }
    }

    // Item Action Dialog
    actionTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = { Text(target.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    ActionDialogRow(if (target.isStarred) "Unstar" else "Add to Starred", if (target.isStarred) Icons.Rounded.StarOutline else Icons.Rounded.Star) {
                        onToggleStar(target); actionTarget = null
                    }
                    ActionDialogRow("Select (Multi-select)", Icons.Rounded.SelectAll) {
                        onToggleSelect(target.path); actionTarget = null
                    }
                    if (!target.isSafUri) {
                        ActionDialogRow("Rename", Icons.Rounded.DriveFileRenameOutline) {
                            renameTarget = target; actionTarget = null
                        }
                        ActionDialogRow("Copy", Icons.Rounded.ContentCopy) {
                            onCopy(listOf(target.path)); actionTarget = null
                        }
                        ActionDialogRow("Cut / Move", Icons.Rounded.ContentCut) {
                            onCut(listOf(target.path)); actionTarget = null
                        }
                        if (!target.isDirectory) {
                            ActionDialogRow("Send via Nearby Share", Icons.Rounded.Share) {
                                onSendNearby(listOf(target.path)); actionTarget = null
                            }
                            ActionDialogRow("Share with App", Icons.Rounded.Share) {
                                FileUtils.shareFiles(context, listOf(File(target.path))); actionTarget = null
                            }
                            if (target.extension.equals("zip", ignoreCase = true)) {
                                ActionDialogRow("Extract ZIP Safely", Icons.Rounded.Unarchive) {
                                    onExtract(target.path); actionTarget = null
                                }
                            } else {
                                ActionDialogRow("Encrypt into Safe Folder", Icons.Rounded.Lock, AccentVault) {
                                    onLockToVault(target.path); actionTarget = null
                                }
                            }
                        }
                        ActionDialogRow("Properties & SHA-256", Icons.Rounded.Info) {
                            onShowProperties(target.path); actionTarget = null
                        }
                        ActionDialogRow("Delete", Icons.Rounded.Delete, AccentDanger) {
                            deleteConfirmPaths = listOf(target.path); actionTarget = null
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { actionTarget = null }) { Text("Close") } }
        )
    }

    // Properties Dialog
    browser.propertiesTarget?.let { props ->
        AlertDialog(
            onDismissRequest = onDismissProperties,
            title = { Text("File Properties") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PropRow("Name", props.name)
                    PropRow("MIME Type", props.mimeType)
                    PropRow("Size", FileUtils.formatBytes(props.sizeBytes))
                    PropRow("Modified", FileUtils.formatDate(props.lastModified))
                    if (props.isDirectory) PropRow("Contents", "${props.childCount} item(s)")
                    PropRow("Access", "${if (props.isReadable) "Read" else "—"}/${if (props.isWritable) "Write" else "—"}")
                    if (!props.sha256.isNullOrBlank()) {
                        PropRow("SHA-256", props.sha256.take(24) + "…")
                    }
                    PropRow("Path", props.path.substringAfter("nexfileo_workspace", props.path))
                }
            },
            confirmButton = { TextButton(onClick = onDismissProperties) { Text("Done") } }
        )
    }

    if (showNewFolderDialog) {
        TextInputDialog(
            title = "Create Folder",
            placeholder = "Folder name",
            confirmLabel = "Create",
            onDismiss = { showNewFolderDialog = false },
            onConfirm = { name ->
                onCreateFolder(name)
                showNewFolderDialog = false
            }
        )
    }

    if (showNewFileDialog) {
        TextInputDialog(
            title = "Create Text / Code File",
            placeholder = "notes.txt, script.py, index.html…",
            confirmLabel = "Create",
            onDismiss = { showNewFileDialog = false },
            onConfirm = { name ->
                onCreateFile(name)
                showNewFileDialog = false
            }
        )
    }

    if (showZipDialog) {
        TextInputDialog(
            title = "Compress to ZIP",
            placeholder = "archive_name",
            confirmLabel = "Compress",
            onDismiss = { showZipDialog = false },
            onConfirm = { name ->
                onCompress(name)
                showZipDialog = false
            }
        )
    }

    if (showPlaylistDialog) {
        TextInputDialog(
            title = "New Audio Playlist",
            placeholder = "Favorites, Chill, Focus…",
            confirmLabel = "Create",
            onDismiss = { showPlaylistDialog = false },
            onConfirm = { name ->
                onCreatePlaylist(name)
                showPlaylistDialog = false
            }
        )
    }

    renameTarget?.let { target ->
        TextInputDialog(
            title = "Rename Item",
            placeholder = "New name",
            initialValue = target.name,
            confirmLabel = "Rename",
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                onRename(target.path, newName)
                renameTarget = null
            }
        )
    }

    deleteConfirmPaths?.let { paths ->
        AlertDialog(
            onDismissRequest = { deleteConfirmPaths = null },
            title = { Text("Delete ${paths.size} item(s)?") },
            text = { Text("This action permanently removes the selected files from NexFileO storage.") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(paths)
                    deleteConfirmPaths = null
                }) { Text("Delete", color = AccentDanger) }
            },
            dismissButton = { TextButton(onClick = { deleteConfirmPaths = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ActionDialogRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color = LocalGlassPalette.current.textPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@Composable
private fun PropRow(label: String, value: String) {
    val palette = LocalGlassPalette.current
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.accent)
        Text(value, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
    }
}

@Composable
private fun TextInputDialog(
    title: String,
    placeholder: String,
    confirmLabel: String,
    initialValue: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                placeholder = { Text(placeholder) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { if (value.isNotBlank()) onConfirm(value.trim()) }) {
                Text(confirmLabel)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
