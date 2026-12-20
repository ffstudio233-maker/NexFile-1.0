package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.NexFileOApp
import com.example.database.MediaResumeEntity
import com.example.database.PlaylistEntity
import com.example.database.PlaylistTrackEntity
import com.example.database.RecentFileEntity
import com.example.database.StarredFileEntity
import com.example.database.TransferHistoryEntity
import com.example.database.VaultItemEntity
import com.example.media.AudioPlaybackState
import com.example.models.ClipboardAction
import com.example.models.ClipboardState
import com.example.models.FileCategory
import com.example.models.FileItem
import com.example.models.FileProperties
import com.example.models.SortDirection
import com.example.models.SortOption
import com.example.models.StorageStats
import com.example.models.ViewMode
import com.example.models.ViewerRoute
import com.example.preferences.AppPreferences
import com.example.sharing.NearbyUiState
import com.example.ui.theme.ThemeMode
import com.example.utils.FileUtils
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class BrowserUiState(
    val currentPath: String,
    val breadcrumbs: List<Pair<String, String>>,
    val activeCategory: FileCategory? = null,
    val items: List<FileItem> = emptyList(),
    val safItems: List<FileItem> = emptyList(),
    val isSafMode: Boolean = false,
    val isLoading: Boolean = false,
    val filterCategory: FileCategory = FileCategory.ALL,
    val selectedPaths: Set<String> = emptySet(),
    val clipboard: ClipboardState? = null,
    val searchQuery: String = "",
    val searchResults: List<FileItem> = emptyList(),
    val isSearching: Boolean = false,
    val propertiesTarget: FileProperties? = null
)

class NexFileOViewModel(private val app: NexFileOApp) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = app.preferences.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppPreferences())

    val starredFiles: StateFlow<List<StarredFileEntity>> = app.database.starredDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentFiles: StateFlow<List<RecentFileEntity>> = app.database.recentDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistEntity>> = app.database.playlistDao().observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transferHistory: StateFlow<List<TransferHistoryEntity>> = app.database.transferHistoryDao().observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultItems: StateFlow<List<VaultItemEntity>> = app.database.vaultDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val nearbyState: StateFlow<NearbyUiState> = app.nearbyManager.state
    val audioState: StateFlow<AudioPlaybackState> = app.audioManager.state

    private val _storageStats = MutableStateFlow<StorageStats?>(null)
    val storageStats: StateFlow<StorageStats?> = _storageStats.asStateFlow()

    private val _browser = MutableStateFlow(
        BrowserUiState(
            currentPath = app.storageEngine.workspaceRoot.absolutePath,
            breadcrumbs = listOf("Internal Storage" to app.storageEngine.workspaceRoot.absolutePath)
        )
    )
    val browser: StateFlow<BrowserUiState> = _browser.asStateFlow()

    private val _activeViewer = MutableStateFlow<ViewerRoute?>(null)
    val activeViewer: StateFlow<ViewerRoute?> = _activeViewer.asStateFlow()

    private val _appUnlocked = MutableStateFlow(false)
    val appUnlocked: StateFlow<Boolean> = _appUnlocked.asStateFlow()

    private val _vaultUnlocked = MutableStateFlow(false)
    val vaultUnlocked: StateFlow<Boolean> = _vaultUnlocked.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val rootPath: String get() = app.storageEngine.workspaceRoot.absolutePath
    val audioManager get() = app.audioManager
    val nearbyManager get() = app.nearbyManager
    val securityManager get() = app.securityManager

    init {
        refreshStorage()
        refreshDirectory()
        viewModelScope.launch {
            combine(starredFiles, preferences) { stars, prefs ->
                stars.map { it.path }.toSet() to (prefs.sortOption to prefs.sortDirection)
            }.collect {
                if (_browser.value.activeCategory != null) {
                    loadCategory(_browser.value.activeCategory!!)
                } else if (!_browser.value.isSafMode) {
                    refreshDirectory()
                }
            }
        }
    }

    fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }

    // --- Theme & Preferences ---
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        app.preferences.setThemeMode(mode)
    }

    fun setCustomBackground(uri: Uri?) = viewModelScope.launch {
        app.preferences.setCustomBackgroundUri(uri?.toString())
        if (uri != null) app.preferences.setThemeMode(ThemeMode.CUSTOM)
    }

    fun toggleViewMode() = viewModelScope.launch {
        val next = if (preferences.value.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST
        app.preferences.setViewMode(next)
    }

    fun setSort(option: SortOption, direction: SortDirection) = viewModelScope.launch {
        app.preferences.setSort(option, direction)
    }

    fun setDeviceName(name: String) = viewModelScope.launch {
        app.preferences.setDeviceName(name)
        emitMessage("Nearby device name updated")
    }

    fun setHtmlJsDefault(enabled: Boolean) = viewModelScope.launch {
        app.preferences.setHtmlJsEnabledDefault(enabled)
    }

    fun setBiometricEnabled(enabled: Boolean) = viewModelScope.launch {
        app.preferences.setBiometricEnabled(enabled)
    }

    // --- Storage & Directory Browsing ---
    fun refreshStorage() = viewModelScope.launch {
        _storageStats.value = app.storageEngine.computeStorageStats()
    }

    fun navigateToDirectory(path: String) {
        val target = File(path)
        if (!FileUtils.isConfinedTo(app.storageEngine.workspaceRoot, target) || !target.isDirectory) return
        _browser.update {
            it.copy(
                currentPath = path,
                activeCategory = null,
                isSafMode = false,
                selectedPaths = emptySet(),
                breadcrumbs = buildBreadcrumbs(path)
            )
        }
        refreshDirectory()
    }

    fun navigateUp(): Boolean {
        val st = _browser.value
        if (st.selectedPaths.isNotEmpty()) {
            clearSelection()
            return true
        }
        if (st.isSafMode) {
            navigateToDirectory(rootPath)
            return true
        }
        if (st.activeCategory != null) {
            navigateToDirectory(rootPath)
            return true
        }
        if (st.currentPath != rootPath) {
            val parent = File(st.currentPath).parentFile
            if (parent != null && FileUtils.isConfinedTo(app.storageEngine.workspaceRoot, parent)) {
                navigateToDirectory(parent.absolutePath)
                return true
            }
        }
        return false
    }

    fun openCategory(category: FileCategory) {
        _browser.update {
            it.copy(
                activeCategory = category,
                isSafMode = false,
                selectedPaths = emptySet(),
                breadcrumbs = listOf("Internal Storage" to rootPath, category.label to "")
            )
        }
        loadCategory(category)
    }

    fun openSpecialFolder(name: String) {
        val dir = when (name.lowercase()) {
            "downloads" -> app.storageEngine.downloadsDir
            "images" -> app.storageEngine.imagesDir
            "videos" -> app.storageEngine.videosDir
            "audio" -> app.storageEngine.audioDir
            "documents" -> app.storageEngine.documentsDir
            "archives" -> app.storageEngine.archivesDir
            "received" -> app.storageEngine.receivedDir
            "code" -> app.storageEngine.codeDir
            else -> app.storageEngine.workspaceRoot
        }
        navigateToDirectory(dir.absolutePath)
    }

    fun refreshDirectory() = viewModelScope.launch {
        val st = _browser.value
        if (st.activeCategory != null) {
            loadCategory(st.activeCategory)
            return@launch
        }
        _browser.update { it.copy(isLoading = true) }
        val stars = starredFiles.value.map { it.path }.toSet()
        val prefs = preferences.value
        val items = app.storageEngine.listDirectory(
            dirPath = st.currentPath,
            starredPaths = stars,
            sortOption = prefs.sortOption,
            sortDirection = prefs.sortDirection,
            filterCategory = st.filterCategory
        )
        _browser.update { it.copy(items = items, isLoading = false) }
    }

    private fun loadCategory(category: FileCategory) = viewModelScope.launch {
        _browser.update { it.copy(isLoading = true) }
        val stars = starredFiles.value.map { it.path }.toSet()
        val prefs = preferences.value
        val items = app.storageEngine.listByCategory(
            category = category,
            starredPaths = stars,
            sortOption = prefs.sortOption,
            sortDirection = prefs.sortDirection
        )
        _browser.update { it.copy(items = items, isLoading = false) }
    }

    fun setFilterCategory(category: FileCategory) {
        _browser.update { it.copy(filterCategory = category) }
        refreshDirectory()
    }

    fun openSafTree(treeUri: Uri) = viewModelScope.launch {
        app.preferences.setMountedSafTreeUri(treeUri.toString())
        _browser.update {
            it.copy(
                isSafMode = true,
                activeCategory = null,
                isLoading = true,
                breadcrumbs = listOf("Device Folder (SAF)" to treeUri.toString())
            )
        }
        val items = app.storageEngine.listSafTree(treeUri)
        _browser.update { it.copy(safItems = items, isLoading = false) }
    }

    fun search(query: String) = viewModelScope.launch {
        _browser.update { it.copy(searchQuery = query, isSearching = query.isNotBlank()) }
        if (query.isBlank()) {
            _browser.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return@launch
        }
        val stars = starredFiles.value.map { it.path }.toSet()
        val results = app.storageEngine.search(query, _browser.value.filterCategory, stars)
        _browser.update { it.copy(searchResults = results, isSearching = false) }
    }

    // --- Selection & File Operations ---
    fun toggleSelection(path: String) {
        _browser.update { st ->
            val next = if (path in st.selectedPaths) st.selectedPaths - path else st.selectedPaths + path
            st.copy(selectedPaths = next)
        }
    }

    fun selectAll() {
        _browser.update { st ->
            val all = if (st.isSafMode) st.safItems.map { it.path } else st.items.map { it.path }
            st.copy(selectedPaths = all.toSet())
        }
    }

    fun clearSelection() {
        _browser.update { it.copy(selectedPaths = emptySet()) }
    }

    fun createFolder(name: String) = viewModelScope.launch {
        val parent = _browser.value.currentPath
        app.storageEngine.createFolder(parent, name)
            .onSuccess {
                emitMessage("Created folder \"${it.name}\"")
                refreshDirectory()
                refreshStorage()
            }
            .onFailure { emitMessage(it.message ?: "Failed to create folder") }
    }

    fun createFile(name: String, content: String = "") = viewModelScope.launch {
        val parent = _browser.value.currentPath
        app.storageEngine.createTextFile(parent, name, content)
            .onSuccess {
                emitMessage("Created \"${it.name}\"")
                refreshDirectory()
                refreshStorage()
            }
            .onFailure { emitMessage(it.message ?: "Failed to create file") }
    }

    fun renameItem(path: String, newName: String) = viewModelScope.launch {
        app.storageEngine.rename(path, newName)
            .onSuccess {
                emitMessage("Renamed to \"${it.name}\"")
                clearSelection()
                refreshDirectory()
            }
            .onFailure { emitMessage(it.message ?: "Rename failed") }
    }

    fun deleteItems(paths: List<String>) = viewModelScope.launch {
        app.storageEngine.deletePaths(paths)
            .onSuccess { count ->
                paths.forEach {
                    app.database.starredDao().deleteByPath(it)
                    app.database.recentDao().deleteByPath(it)
                }
                emitMessage("Deleted $count item(s)")
                clearSelection()
                refreshDirectory()
                refreshStorage()
            }
            .onFailure { emitMessage(it.message ?: "Delete failed") }
    }

    fun setClipboard(paths: List<String>, action: ClipboardAction) {
        _browser.update { it.copy(clipboard = ClipboardState(paths, action), selectedPaths = emptySet()) }
        val verb = if (action == ClipboardAction.COPY) "copied" else "cut"
        emitMessage("${paths.size} item(s) $verb — open target folder and tap Paste")
    }

    fun clearClipboard() {
        _browser.update { it.copy(clipboard = null) }
    }

    fun pasteClipboard() = viewModelScope.launch {
        val clip = _browser.value.clipboard ?: return@launch
        val dest = _browser.value.currentPath
        val isMove = clip.action == ClipboardAction.CUT
        app.storageEngine.copyOrMove(clip.paths, dest, isMove)
            .onSuccess { count ->
                emitMessage("${if (isMove) "Moved" else "Copied"} $count item(s)")
                if (isMove) clearClipboard()
                refreshDirectory()
                refreshStorage()
            }
            .onFailure { emitMessage(it.message ?: "Operation failed; originals preserved") }
    }

    fun importUris(uris: List<Uri>, toCurrentDir: Boolean = false) = viewModelScope.launch {
        val target = if (toCurrentDir && !_browser.value.isSafMode && _browser.value.activeCategory == null) {
            File(_browser.value.currentPath)
        } else null
        var ok = 0
        uris.forEach { uri ->
            if (app.storageEngine.importUri(uri, target).isSuccess) ok++
        }
        if (ok > 0) {
            emitMessage("Imported $ok file(s) into NexFileO")
            refreshDirectory()
            refreshStorage()
        } else {
            emitMessage("Could not import selected file(s)")
        }
    }

    fun importAndQueueForNearby(uris: List<Uri>) = viewModelScope.launch {
        val queued = mutableListOf<String>()
        uris.forEach { uri ->
            app.storageEngine.importUri(uri, null).onSuccess { file ->
                queued.add(file.absolutePath)
            }
        }
        if (queued.isNotEmpty()) {
            app.nearbyManager.addSendPaths(queued)
            emitMessage("Queued ${queued.size} file(s) for Nearby Share")
            refreshDirectory()
            refreshStorage()
        } else {
            emitMessage("Could not read selected file(s)")
        }
    }

    fun compressSelection(archiveName: String) = viewModelScope.launch {
        val paths = _browser.value.selectedPaths.toList()
        if (paths.isEmpty()) return@launch
        app.storageEngine.compressToZip(paths, archiveName, _browser.value.currentPath)
            .onSuccess {
                emitMessage("Created ${it.name}")
                clearSelection()
                refreshDirectory()
                refreshStorage()
            }
            .onFailure { emitMessage(it.message ?: "ZIP creation failed") }
    }

    fun extractArchive(zipPath: String) = viewModelScope.launch {
        app.storageEngine.extractZip(zipPath)
            .onSuccess {
                emitMessage("Extracted to ${it.name}/")
                refreshDirectory()
                refreshStorage()
            }
            .onFailure { emitMessage(it.message ?: "Extraction blocked or failed") }
    }

    fun showProperties(path: String) = viewModelScope.launch {
        _browser.update { it.copy(propertiesTarget = app.storageEngine.getFileProperties(path)) }
    }

    fun dismissProperties() {
        _browser.update { it.copy(propertiesTarget = null) }
    }

    // --- Starred / Favorites ---
    fun toggleStar(item: FileItem) = viewModelScope.launch {
        if (app.database.starredDao().isStarred(item.path)) {
            app.database.starredDao().deleteByPath(item.path)
            emitMessage("Removed from Starred")
        } else {
            app.database.starredDao().upsert(
                StarredFileEntity(
                    path = item.path,
                    name = item.name,
                    isDirectory = item.isDirectory,
                    mimeType = item.mimeType,
                    sizeBytes = item.sizeBytes
                )
            )
            emitMessage("Added to Starred")
        }
    }

    fun removeStar(path: String) = viewModelScope.launch {
        app.database.starredDao().deleteByPath(path)
    }

    // --- Opening Files & Viewers ---
    fun openFileItem(item: FileItem) {
        if (item.isDirectory && !item.isSafUri) {
            navigateToDirectory(item.path)
            return
        }
        if (item.isSafUri) {
            emitMessage("SAF item: import to workspace to edit or view offline")
            return
        }
        viewModelScope.launch {
            app.database.recentDao().upsert(
                RecentFileEntity(
                    path = item.path,
                    name = item.name,
                    mimeType = item.mimeType,
                    sizeBytes = item.sizeBytes,
                    category = item.category.name
                )
            )
        }
        val ext = item.extension.lowercase()
        when {
            item.category == FileCategory.IMAGES -> {
                val siblings = _browser.value.items
                    .filter { !it.isDirectory && it.category == FileCategory.IMAGES }
                    .map { it.path }
                    .ifEmpty { listOf(item.path) }
                _activeViewer.value = ViewerRoute.Image(item.path, siblings)
            }
            item.category == FileCategory.VIDEOS -> {
                _activeViewer.value = ViewerRoute.Video(item.path, item.name)
            }
            item.category == FileCategory.AUDIO -> {
                _activeViewer.value = ViewerRoute.Audio(item.path, item.name)
            }
            ext == "pdf" -> {
                _activeViewer.value = ViewerRoute.Pdf(item.path, item.name)
            }
            ext == "html" || ext == "htm" -> {
                _activeViewer.value = ViewerRoute.Html(item.path, item.name)
            }
            ext == "zip" -> {
                extractArchive(item.path)
            }
            item.category == FileCategory.CODE || item.mimeType.startsWith("text/") -> {
                _activeViewer.value = ViewerRoute.Code(item.path, item.name)
            }
            else -> {
                FileUtils.openExternal(app, File(item.path))
            }
        }
    }

    fun openRecent(recent: RecentFileEntity) {
        val f = File(recent.path)
        if (!f.exists()) {
            emitMessage("File no longer exists on disk")
            return
        }
        val ext = f.extension
        val cat = FileUtils.detectCategory(f.name, false)
        openFileItem(
            FileItem(
                id = f.absolutePath,
                name = f.name,
                path = f.absolutePath,
                isDirectory = false,
                sizeBytes = f.length(),
                lastModified = f.lastModified(),
                mimeType = FileUtils.detectMimeType(f.name),
                extension = ext,
                category = cat
            )
        )
    }

    fun openViewer(route: ViewerRoute) {
        _activeViewer.value = route
    }

    fun closeViewer() {
        _activeViewer.value = null
    }

    suspend fun getVideoResumeMs(path: String): Long =
        app.database.mediaResumeDao().get(path)?.positionMs ?: 0L

    fun saveVideoResume(path: String, positionMs: Long, durationMs: Long) = viewModelScope.launch {
        app.database.mediaResumeDao().upsert(MediaResumeEntity(path, positionMs, durationMs))
    }

    // --- Playlists ---
    fun createPlaylist(name: String) = viewModelScope.launch {
        val clean = name.trim().take(50)
        if (clean.isEmpty()) return@launch
        app.database.playlistDao().insertPlaylist(PlaylistEntity(name = clean))
        emitMessage("Playlist \"$clean\" created")
    }

    fun deletePlaylist(id: Long) = viewModelScope.launch {
        app.database.playlistDao().deleteTracksForPlaylist(id)
        app.database.playlistDao().deletePlaylist(id)
    }

    fun observePlaylistTracks(playlistId: Long) = app.database.playlistDao().observeTracks(playlistId)

    fun addTrackToPlaylist(playlistId: Long, filePath: String, title: String) = viewModelScope.launch {
        app.database.playlistDao().insertTrack(
            PlaylistTrackEntity(playlistId = playlistId, filePath = filePath, title = title)
        )
        emitMessage("Added to playlist")
    }

    // --- App Lock & Safe Folder Vault ---
    fun setupAppLockPin(pin: String) = viewModelScope.launch {
        val (hash, salt) = app.securityManager.hashPin(pin)
        app.preferences.setAppLockPin(hash, salt)
        _appUnlocked.value = true
        emitMessage("App Lock PIN configured")
    }

    fun disableAppLock() = viewModelScope.launch {
        app.preferences.setAppLockEnabled(false)
        _appUnlocked.value = true
        emitMessage("App Lock turned off")
    }

    fun setAppLockAuto(enabled: Boolean) = viewModelScope.launch {
        app.preferences.setAppLockAuto(enabled)
    }

    fun verifyAppLockPin(pin: String): Boolean {
        val prefs = preferences.value
        val ok = app.securityManager.verifyPin(pin, prefs.appLockPinHash, prefs.appLockPinSalt)
        if (ok) _appUnlocked.value = true
        return ok
    }

    fun markAppUnlocked() {
        _appUnlocked.value = true
    }

    fun lockAppIfEnabled() {
        val prefs = preferences.value
        if (prefs.appLockEnabled && prefs.appLockAutoLock && prefs.appLockPinHash != null) {
            _appUnlocked.value = false
        }
    }

    fun setupVaultPin(pin: String) = viewModelScope.launch {
        val (hash, salt) = app.securityManager.hashPin(pin)
        app.preferences.setVaultPin(hash, salt)
        _vaultUnlocked.value = true
        emitMessage("Safe Folder encrypted & unlocked")
    }

    fun verifyVaultPin(pin: String): Boolean {
        val prefs = preferences.value
        val ok = app.securityManager.verifyPin(pin, prefs.vaultPinHash, prefs.vaultPinSalt)
        if (ok) _vaultUnlocked.value = true
        return ok
    }

    fun markVaultUnlocked() {
        _vaultUnlocked.value = true
    }

    fun lockVault() {
        _vaultUnlocked.value = false
    }

    fun importFileToVault(path: String, deleteOriginal: Boolean) = viewModelScope.launch {
        app.securityManager.importFileToVault(File(path), deleteOriginal)
            .onSuccess {
                emitMessage("Encrypted & locked \"${it.displayName}\"")
                refreshDirectory()
                refreshStorage()
            }
            .onFailure { emitMessage(it.message ?: "Vault encryption failed") }
    }

    fun importUrisToVault(uris: List<Uri>) = viewModelScope.launch {
        var ok = 0
        uris.forEach { uri ->
            if (app.securityManager.importUriToVault(uri).isSuccess) ok++
        }
        if (ok > 0) {
            emitMessage("Encrypted $ok item(s) into Safe Folder")
            refreshStorage()
        } else {
            emitMessage("Could not import item(s) to Safe Folder")
        }
    }

    fun restoreVaultItem(item: VaultItemEntity) = viewModelScope.launch {
        app.securityManager.restoreVaultItem(item)
            .onSuccess {
                emitMessage("Restored \"${it.name}\"")
                refreshDirectory()
                refreshStorage()
            }
            .onFailure { emitMessage(it.message ?: "Restore failed") }
    }

    fun deleteVaultItem(item: VaultItemEntity) = viewModelScope.launch {
        app.securityManager.deleteVaultItem(item)
        emitMessage("Removed from Safe Folder")
        refreshStorage()
    }

    fun openVaultItem(item: VaultItemEntity) = viewModelScope.launch {
        val previewDir = File(app.cacheDir, "vault_preview").apply { mkdirs() }
        val previewFile = File(previewDir, FileUtils.sanitizeFileName(item.displayName))
        app.securityManager.decryptVaultItemToFile(item, previewFile)
            .onSuccess { f ->
                val ext = f.extension.lowercase()
                val cat = FileUtils.detectCategory(f.name, false)
                when {
                    cat == FileCategory.IMAGES -> _activeViewer.value = ViewerRoute.Image(f.absolutePath)
                    cat == FileCategory.VIDEOS -> _activeViewer.value = ViewerRoute.Video(f.absolutePath, item.displayName)
                    cat == FileCategory.AUDIO -> _activeViewer.value = ViewerRoute.Audio(f.absolutePath, item.displayName)
                    ext == "pdf" -> _activeViewer.value = ViewerRoute.Pdf(f.absolutePath, item.displayName)
                    ext == "html" || ext == "htm" -> _activeViewer.value = ViewerRoute.Html(f.absolutePath, item.displayName)
                    else -> _activeViewer.value = ViewerRoute.Code(f.absolutePath, item.displayName)
                }
            }
            .onFailure { emitMessage(it.message ?: "Could not decrypt file") }
    }

    // --- Transfer History & Migration ---
    fun clearTransferHistory() = viewModelScope.launch {
        app.database.transferHistoryDao().clearAll()
        emitMessage("Transfer history cleared")
    }

    fun exportMetadata() = viewModelScope.launch {
        app.migrationManager.exportMetadataJson()
            .onSuccess { file ->
                emitMessage("Exported metadata JSON (${file.name})")
                FileUtils.shareFiles(app, listOf(file))
            }
            .onFailure { emitMessage(it.message ?: "Export failed") }
    }

    fun importMetadata(uri: Uri) = viewModelScope.launch {
        app.migrationManager.importMetadataFromUri(uri)
            .onSuccess { emitMessage(it) }
            .onFailure { emitMessage(it.message ?: "Import failed") }
    }

    private fun buildBreadcrumbs(path: String): List<Pair<String, String>> {
        if (path == rootPath) return listOf("Internal Storage" to rootPath)
        val rel = path.removePrefix(rootPath).trimStart(File.separatorChar)
        val parts = rel.split(File.separatorChar).filter { it.isNotBlank() }
        val crumbs = mutableListOf("Internal Storage" to rootPath)
        var acc = rootPath
        for (p in parts) {
            acc = "$acc${File.separator}$p"
            crumbs += p to acc
        }
        return crumbs
    }

    companion object {
        fun factory(app: NexFileOApp): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return NexFileOViewModel(app) as T
            }
        }
    }
}
