package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.models.ViewerRoute
import com.example.ui.components.GlassBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.screens.AppLockFullScreen
import com.example.ui.screens.FileBrowserScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.NearbyShareScreen
import com.example.ui.screens.SafeFolderScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.NexFileOTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.viewers.AudioPlayerOverlay
import com.example.ui.viewers.CodeEditorOverlay
import com.example.ui.viewers.HtmlViewerOverlay
import com.example.ui.viewers.ImageViewerOverlay
import com.example.ui.viewers.PdfViewerOverlay
import com.example.ui.viewers.VideoPlayerOverlay
import com.example.utils.FileUtils
import com.example.viewmodel.NexFileOViewModel
import java.io.File

private enum class TopTab(val label: String, val icon: ImageVector, val testTag: String) {
    HOME("Home", Icons.Rounded.Home, "nav_home"),
    FILES("Files", Icons.Rounded.Folder, "nav_files"),
    SHARE("Share", Icons.Rounded.SwapHoriz, "nav_share"),
    VAULT("Vault", Icons.Rounded.Lock, "nav_vault"),
    SETTINGS("Settings", Icons.Rounded.Settings, "nav_settings")
}

class MainActivity : FragmentActivity() {

    private var viewModelRef: NexFileOViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as NexFileOApp

        setContent {
            val vm: NexFileOViewModel = viewModel(factory = NexFileOViewModel.factory(app))
            viewModelRef = vm
            val prefs by vm.preferences.collectAsStateWithLifecycle()

            // MainActivity is the single global Theme Controller for every screen, dialog, and viewer.
            NexFileOTheme(
                themeMode = prefs.themeMode,
                customBackgroundUri = prefs.customBackgroundUri
            ) {
                NexFileORoot(vm = vm)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModelRef?.lockAppIfEnabled()
    }
}

@Composable
private fun NexFileORoot(vm: NexFileOViewModel) {
    val context = LocalContext.current
    val palette = LocalGlassPalette.current

    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val storageStats by vm.storageStats.collectAsStateWithLifecycle()
    val recentFiles by vm.recentFiles.collectAsStateWithLifecycle()
    val starredFiles by vm.starredFiles.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val transferHistory by vm.transferHistory.collectAsStateWithLifecycle()
    val vaultItems by vm.vaultItems.collectAsStateWithLifecycle()
    val nearbyState by vm.nearbyState.collectAsStateWithLifecycle()
    val audioState by vm.audioState.collectAsStateWithLifecycle()
    val browser by vm.browser.collectAsStateWithLifecycle()
    val activeViewer by vm.activeViewer.collectAsStateWithLifecycle()
    val appUnlocked by vm.appUnlocked.collectAsStateWithLifecycle()
    val vaultUnlocked by vm.vaultUnlocked.collectAsStateWithLifecycle()

    var currentTabOrdinal by rememberSaveable { mutableIntStateOf(0) }
    var shareInitialTab by rememberSaveable { mutableIntStateOf(0) }
    val currentTab = TopTab.entries.getOrElse(currentTabOrdinal) { TopTab.HOME }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.messages.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    // Zero-permission Photo Picker for importing photos/videos
    val mediaPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) vm.importUris(uris)
    }

    val vaultMediaPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) vm.importUrisToVault(uris)
    }

    // Zero-permission Photo Picker for custom theme wallpaper
    val bgPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            vm.setCustomBackground(uri)
        }
    }

    // SAF Multi-document importers
    val fileImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) vm.importUris(uris, toCurrentDir = currentTab == TopTab.FILES)
    }

    val vaultFileImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) vm.importUrisToVault(uris)
    }

    val sendPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            vm.importAndQueueForNearby(uris)
        }
    }

    // SAF Folder Tree picker for device storage browsing
    val safTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            vm.openSafTree(uri)
            currentTabOrdinal = TopTab.FILES.ordinal
        }
    }

    // Metadata JSON import launcher
    val metadataImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importMetadata(uri)
    }

    // Global App Lock gate
    val needsAppLock = prefs.appLockEnabled && prefs.appLockPinHash != null && !appUnlocked
    if (needsAppLock) {
        AppLockFullScreen(
            securityManager = vm.securityManager,
            biometricEnabled = prefs.biometricEnabled,
            onVerifyPin = { vm.verifyAppLockPin(it) },
            onBiometricUnlocked = { vm.markAppUnlocked() }
        )
        return
    }

    // Back handling for nested navigation & tabs
    BackHandler(enabled = activeViewer == null && currentTab != TopTab.HOME) {
        if (currentTab == TopTab.FILES && vm.navigateUp()) return@BackHandler
        currentTabOrdinal = TopTab.HOME.ordinal
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBackdrop {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 840.dp

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.padding(bottom = if (useRail) 12.dp else 88.dp)
                        ) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = palette.glassCardStrong,
                                contentColor = palette.textPrimary,
                                actionColor = palette.accent,
                                shape = RoundedCornerShape(16.dp)
                            )
                        }
                    },
                    bottomBar = {
                        if (!useRail) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                AnimatedVisibility(visible = audioState.currentTrack != null) {
                                    MiniAudioBar(
                                        title = audioState.currentTrack?.title.orEmpty(),
                                        isPlaying = audioState.isPlaying,
                                        onToggle = { vm.audioManager.togglePlayPause() },
                                        onOpen = {
                                            val t = audioState.currentTrack
                                            if (t != null) vm.openViewer(ViewerRoute.Audio(t.path, t.title))
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                                NavigationBar(
                                    containerColor = palette.navBarSurface,
                                    tonalElevation = 0.dp,
                                    windowInsets = WindowInsets.navigationBars,
                                    modifier = Modifier.border(
                                        width = 0.5.dp,
                                        color = palette.glassBorder.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                                    )
                                ) {
                                    TopTab.entries.forEach { tab ->
                                        NavigationBarItem(
                                            selected = currentTab == tab,
                                            onClick = { currentTabOrdinal = tab.ordinal },
                                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = palette.accent,
                                                selectedTextColor = palette.accent,
                                                indicatorColor = palette.accent.copy(alpha = 0.16f),
                                                unselectedIconColor = palette.textSecondary,
                                                unselectedTextColor = palette.textSecondary
                                            ),
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = palette.navBarSurface,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                TopTab.entries.forEach { tab ->
                                    NavigationRailItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTabOrdinal = tab.ordinal },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "tab_content",
                            modifier = Modifier.weight(1f)
                        ) { tab ->
                            when (tab) {
                                TopTab.HOME -> HomeDashboardScreen(
                                    themeMode = prefs.themeMode,
                                    storageStats = storageStats,
                                    recentFiles = recentFiles,
                                    starredFiles = starredFiles,
                                    vaultCount = vaultItems.size,
                                    onSearchClick = {
                                        currentTabOrdinal = TopTab.FILES.ordinal
                                    },
                                    onCycleTheme = {
                                        val list = ThemeMode.entries.filter { it != ThemeMode.CUSTOM || prefs.customBackgroundUri != null }
                                        val next = list[(list.indexOf(prefs.themeMode) + 1) % list.size]
                                        vm.setThemeMode(next)
                                        vm.emitMessage("Theme: ${next.label}")
                                    },
                                    onOpenInternalStorage = {
                                        vm.navigateToDirectory(vm.rootPath)
                                        currentTabOrdinal = TopTab.FILES.ordinal
                                    },
                                    onOpenSpecialFolder = { name ->
                                        vm.openSpecialFolder(name)
                                        currentTabOrdinal = TopTab.FILES.ordinal
                                    },
                                    onOpenCategory = { cat ->
                                        vm.openCategory(cat)
                                        currentTabOrdinal = TopTab.FILES.ordinal
                                    },
                                    onOpenShareSend = {
                                        shareInitialTab = 0
                                        currentTabOrdinal = TopTab.SHARE.ordinal
                                    },
                                    onOpenShareReceive = {
                                        shareInitialTab = 1
                                        currentTabOrdinal = TopTab.SHARE.ordinal
                                    },
                                    onOpenVault = {
                                        currentTabOrdinal = TopTab.VAULT.ordinal
                                    },
                                    onOpenSettings = {
                                        currentTabOrdinal = TopTab.SETTINGS.ordinal
                                    },
                                    onPickMedia = {
                                        mediaPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                        )
                                    },
                                    onImportFiles = { fileImportLauncher.launch(arrayOf("*/*")) },
                                    onOpenSafFolder = { safTreeLauncher.launch(null) },
                                    onOpenRecent = { vm.openRecent(it) },
                                    onOpenStarred = { star ->
                                        val f = File(star.path)
                                        if (f.exists()) {
                                            if (f.isDirectory) {
                                                vm.navigateToDirectory(f.absolutePath)
                                                currentTabOrdinal = TopTab.FILES.ordinal
                                            } else {
                                                vm.openFileItem(
                                                    com.example.models.FileItem(
                                                        id = f.absolutePath,
                                                        name = f.name,
                                                        path = f.absolutePath,
                                                        isDirectory = false,
                                                        sizeBytes = f.length(),
                                                        lastModified = f.lastModified(),
                                                        mimeType = FileUtils.detectMimeType(f.name),
                                                        extension = f.extension,
                                                        category = FileUtils.detectCategory(f.name, false),
                                                        isStarred = true
                                                    )
                                                )
                                            }
                                        } else {
                                            vm.emitMessage("Starred item no longer exists")
                                        }
                                    }
                                )
                                TopTab.FILES -> FileBrowserScreen(
                                    browser = browser,
                                    viewMode = prefs.viewMode,
                                    sortOption = prefs.sortOption,
                                    sortDirection = prefs.sortDirection,
                                    playlists = playlists,
                                    onNavigateDir = { vm.navigateToDirectory(it) },
                                    onNavigateUp = { vm.navigateUp() },
                                    onOpenItem = { vm.openFileItem(it) },
                                    onToggleSelect = { vm.toggleSelection(it) },
                                    onSelectAll = { vm.selectAll() },
                                    onClearSelection = { vm.clearSelection() },
                                    onToggleViewMode = { vm.toggleViewMode() },
                                    onSetSort = { o, d -> vm.setSort(o, d) },
                                    onSetFilter = { vm.setFilterCategory(it) },
                                    onSearch = { vm.search(it) },
                                    onCreateFolder = { vm.createFolder(it) },
                                    onCreateFile = { vm.createFile(it) },
                                    onRename = { p, n -> vm.renameItem(p, n) },
                                    onDelete = { vm.deleteItems(it) },
                                    onCopy = { vm.setClipboard(it, com.example.models.ClipboardAction.COPY) },
                                    onCut = { vm.setClipboard(it, com.example.models.ClipboardAction.CUT) },
                                    onPaste = { vm.pasteClipboard() },
                                    onClearClipboard = { vm.clearClipboard() },
                                    onToggleStar = { vm.toggleStar(it) },
                                    onCompress = { vm.compressSelection(it) },
                                    onExtract = { vm.extractArchive(it) },
                                    onShowProperties = { vm.showProperties(it) },
                                    onDismissProperties = { vm.dismissProperties() },
                                    onLockToVault = { vm.importFileToVault(it, deleteOriginal = true) },
                                    onSendNearby = { paths ->
                                        vm.nearbyManager.addSendPaths(paths)
                                        shareInitialTab = 0
                                        currentTabOrdinal = TopTab.SHARE.ordinal
                                    },
                                    onImportFiles = { fileImportLauncher.launch(arrayOf("*/*")) },
                                    onOpenSafFolder = { safTreeLauncher.launch(null) },
                                    onCreatePlaylist = { vm.createPlaylist(it) }
                                )
                                TopTab.SHARE -> NearbyShareScreen(
                                    deviceName = prefs.deviceName,
                                    nearbyState = nearbyState,
                                    nearbyManager = vm.nearbyManager,
                                    history = transferHistory,
                                    onPickFilesToSend = { sendPickerLauncher.launch(arrayOf("*/*")) },
                                    onClearHistory = { vm.clearTransferHistory() },
                                    initialTab = shareInitialTab
                                )
                                TopTab.VAULT -> SafeFolderScreen(
                                    hasPinConfigured = prefs.vaultPinHash != null,
                                    isUnlocked = vaultUnlocked,
                                    biometricEnabled = prefs.biometricEnabled,
                                    securityManager = vm.securityManager,
                                    vaultItems = vaultItems,
                                    onSetupPin = { vm.setupVaultPin(it) },
                                    onVerifyPin = { vm.verifyVaultPin(it) },
                                    onBiometricUnlocked = { vm.markVaultUnlocked() },
                                    onLockNow = { vm.lockVault() },
                                    onImportFiles = { vaultFileImportLauncher.launch(arrayOf("*/*")) },
                                    onImportMedia = {
                                        vaultMediaPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                        )
                                    },
                                    onOpenVaultItem = { vm.openVaultItem(it) },
                                    onRestoreVaultItem = { vm.restoreVaultItem(it) },
                                    onDeleteVaultItem = { vm.deleteVaultItem(it) }
                                )
                                TopTab.SETTINGS -> SettingsScreen(
                                    prefs = prefs,
                                    storageStats = storageStats,
                                    onSelectTheme = { vm.setThemeMode(it) },
                                    onPickCustomBackground = {
                                        bgPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    onSetupAppLockPin = { vm.setupAppLockPin(it) },
                                    onDisableAppLock = { vm.disableAppLock() },
                                    onToggleAppLockAuto = { vm.setAppLockAuto(it) },
                                    onToggleBiometric = { vm.setBiometricEnabled(it) },
                                    onToggleHtmlJs = { vm.setHtmlJsDefault(it) },
                                    onUpdateDeviceName = { vm.setDeviceName(it) },
                                    onExportMetadata = { vm.exportMetadata() },
                                    onImportMetadata = { metadataImportLauncher.launch(arrayOf("application/json", "text/*")) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fullscreen Viewer / Player Overlays
        activeViewer?.let { route ->
            when (route) {
                is ViewerRoute.Image -> ImageViewerOverlay(
                    initialPath = route.path,
                    playlist = route.playlist,
                    onClose = { vm.closeViewer() },
                    onDelete = { vm.deleteItems(listOf(it)) },
                    onInspect = { vm.showProperties(it) }
                )
                is ViewerRoute.Video -> VideoPlayerOverlay(
                    path = route.path,
                    title = route.title,
                    onClose = { vm.closeViewer() },
                    loadResumeMs = { vm.getVideoResumeMs(route.path) },
                    onSaveResume = { pos, dur -> vm.saveVideoResume(route.path, pos, dur) }
                )
                is ViewerRoute.Audio -> AudioPlayerOverlay(
                    initialPath = route.path,
                    initialTitle = route.title,
                    audioManager = vm.audioManager,
                    state = audioState,
                    playlists = playlists,
                    onAddToPlaylist = { pid, fp, t -> vm.addTrackToPlaylist(pid, fp, t) },
                    onClose = { vm.closeViewer() }
                )
                is ViewerRoute.Pdf -> PdfViewerOverlay(
                    path = route.path,
                    title = route.title,
                    onClose = { vm.closeViewer() }
                )
                is ViewerRoute.Html -> HtmlViewerOverlay(
                    path = route.path,
                    title = route.title,
                    defaultJsEnabled = prefs.htmlJsEnabledDefault,
                    onClose = { vm.closeViewer() }
                )
                is ViewerRoute.Code -> CodeEditorOverlay(
                    path = route.path,
                    title = route.title,
                    onMessage = { vm.emitMessage(it) },
                    onClose = { vm.closeViewer() }
                )
            }
        }
    }
}

@Composable
private fun MiniAudioBar(
    title: String,
    isPlaying: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        strong = true,
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onToggle) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause audio" else "Play audio",
                    tint = palette.accent
                )
            }
        }
    }
}
