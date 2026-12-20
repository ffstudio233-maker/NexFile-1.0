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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.database.RecentFileEntity
import com.example.database.StarredFileEntity
import com.example.models.FileCategory
import com.example.models.StorageStats
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.components.PillTag
import com.example.ui.components.StorageDonutRing
import com.example.ui.components.categoryIconAndTint
import com.example.ui.theme.AccentArchives
import com.example.ui.theme.AccentAudio
import com.example.ui.theme.AccentCode
import com.example.ui.theme.AccentDocs
import com.example.ui.theme.AccentDownloads
import com.example.ui.theme.AccentImages
import com.example.ui.theme.AccentVault
import com.example.ui.theme.AccentVideos
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.ThemeMode
import com.example.utils.FileUtils

private data class CategoryTile(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun HomeDashboardScreen(
    themeMode: ThemeMode,
    storageStats: StorageStats?,
    recentFiles: List<RecentFileEntity>,
    starredFiles: List<StarredFileEntity>,
    vaultCount: Int,
    onSearchClick: () -> Unit,
    onCycleTheme: () -> Unit,
    onOpenInternalStorage: () -> Unit,
    onOpenSpecialFolder: (String) -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenShareSend: () -> Unit,
    onOpenShareReceive: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickMedia: () -> Unit,
    onImportFiles: () -> Unit,
    onOpenSafFolder: () -> Unit,
    onOpenRecent: (RecentFileEntity) -> Unit,
    onOpenStarred: (StarredFileEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current

    val categories = listOf(
        CategoryTile("Downloads", "Saved files", Icons.Rounded.Download, AccentDownloads, "cat_downloads") { onOpenSpecialFolder("downloads") },
        CategoryTile("Images", "Photos & art", Icons.Rounded.Image, AccentImages, "cat_images") { onOpenCategory(FileCategory.IMAGES) },
        CategoryTile("Videos", "Clips & movies", Icons.Rounded.VideoFile, AccentVideos, "cat_videos") { onOpenCategory(FileCategory.VIDEOS) },
        CategoryTile("Audio", "Music & EQ", Icons.Rounded.AudioFile, AccentAudio, "cat_audio") { onOpenCategory(FileCategory.AUDIO) },
        CategoryTile("Documents", "PDF & text", Icons.Rounded.Description, AccentDocs, "cat_docs") { onOpenCategory(FileCategory.DOCUMENTS) },
        CategoryTile("ZIP Archives", "Compress & unzip", Icons.Rounded.Archive, AccentArchives, "cat_zip") { onOpenCategory(FileCategory.ARCHIVES) },
        CategoryTile("Code Lab", "Edit & highlight", Icons.Rounded.Code, AccentCode, "cat_code") { onOpenCategory(FileCategory.CODE) },
        CategoryTile("Safe Folder", "$vaultCount locked", Icons.Rounded.Lock, AccentVault, "cat_vault", onOpenVault)
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, palette.glassBorder, RoundedCornerShape(14.dp))
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_nexfileo_icon),
                            contentDescription = "NexFileO icon",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "NexFileO",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            PillTag(label = "SAYEM_6T9", tint = palette.accent)
                        }
                        Text(
                            text = "Theme: ${themeMode.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
                IconButton(
                    onClick = onCycleTheme,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.glassCard)
                        .border(1.dp, palette.glassBorder, CircleShape)
                        .testTag("theme_cycle_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = "Switch theme",
                        tint = palette.accent
                    )
                }
            }
        }

        // Glass Search Bar
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_search_bar"),
                cornerRadius = 18.dp,
                onClick = onSearchClick
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search", tint = palette.accent)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Search files, folders, extensions…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Hero Storage Overview Banner
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("storage_overview_card"),
                cornerRadius = 26.dp,
                onClick = onOpenInternalStorage
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(R.drawable.img_hero_storage),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = if (palette.isDark) 0.52f else 0.18f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(178.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(178.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        palette.bgStart.copy(alpha = if (palette.isDark) 0.85f else 0.7f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "STORAGE OVERVIEW",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (storageStats != null) {
                                    "${FileUtils.formatBytes(storageStats.usedDeviceBytes)} used"
                                } else {
                                    "Analyzing…"
                                },
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (storageStats != null) {
                                    "${FileUtils.formatBytes(storageStats.freeDeviceBytes)} free of ${FileUtils.formatBytes(storageStats.totalDeviceBytes)}"
                                } else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            Spacer(Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = { storageStats?.usedFraction ?: 0.15f },
                                color = palette.accent,
                                trackColor = palette.glassBorder.copy(alpha = 0.28f),
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Workspace: ${FileUtils.formatBytes(storageStats?.workspaceBytes ?: 0L)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accentTertiary
                                )
                                Text(
                                    text = "Vault: ${FileUtils.formatBytes(storageStats?.vaultBytes ?: 0L)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentVault
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        val pct = ((storageStats?.usedFraction ?: 0f) * 100).toInt()
                        StorageDonutRing(
                            usedFraction = storageStats?.usedFraction ?: 0f,
                            categories = storageStats?.categories.orEmpty(),
                            totalLabel = "USED",
                            centerTitle = "$pct%",
                            modifier = Modifier.size(104.dp)
                        )
                    }
                }
            }
        }

        // Quick Actions Strip (Send / Receive / Pick Media / SAF)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionCard(
                    label = "Send",
                    icon = Icons.Rounded.FileUpload,
                    tint = palette.accent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_send"),
                    onClick = onOpenShareSend
                )
                QuickActionCard(
                    label = "Receive",
                    icon = Icons.Rounded.SwapHoriz,
                    tint = palette.accentTertiary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_receive"),
                    onClick = onOpenShareReceive
                )
                QuickActionCard(
                    label = "Media",
                    icon = Icons.Rounded.PhotoLibrary,
                    tint = AccentImages,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_media_picker"),
                    onClick = onPickMedia
                )
                QuickActionCard(
                    label = "Import",
                    icon = Icons.Rounded.CreateNewFolder,
                    tint = AccentDownloads,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_import"),
                    onClick = onImportFiles
                )
            }
        }

        // Internal Storage & SAF Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_internal_storage"),
                    cornerRadius = 20.dp,
                    onClick = onOpenInternalStorage
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Internal", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text("Workspace", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(12.dp))
                    }
                }
                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_saf_folder"),
                    cornerRadius = 20.dp,
                    onClick = onOpenSafFolder
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AccentDocs.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = AccentDocs, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Device SAF", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text("Pick folder", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(12.dp))
                    }
                }
            }
        }

        // Category Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Categories", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                Text(
                    text = "Themes & Tools",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    modifier = Modifier.clickable(onClick = onOpenSettings)
                )
            }
        }

        // Category Grid (4 rows x 2 columns)
        items(categories.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { tile ->
                    GlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag(tile.testTag),
                        cornerRadius = 20.dp,
                        onClick = tile.onClick
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(tile.tint.copy(alpha = 0.16f))
                                    .border(1.dp, tile.tint.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(tile.icon, contentDescription = tile.title, tint = tile.tint, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tile.title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(tile.subtitle, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Starred / Favorites
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Star, contentDescription = null, tint = AccentArchives, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Starred & Favorites", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
            }
        }

        if (starredFiles.isEmpty()) {
            item {
                EmptyGlassState(
                    icon = Icons.Rounded.Star,
                    title = "No starred files yet",
                    subtitle = "Tap the menu on any file to bookmark it here for instant access."
                )
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(starredFiles.take(10), key = { it.path }) { star ->
                        val cat = FileUtils.detectCategory(star.name, star.isDirectory)
                        val (icon, tint) = categoryIconAndTint(cat)
                        GlassCard(
                            modifier = Modifier.width(156.dp),
                            cornerRadius = 18.dp,
                            onClick = { onOpenStarred(star) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.height(8.dp))
                                Text(star.name, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (star.isDirectory) "Folder" else FileUtils.formatBytes(star.sizeBytes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Files
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Recent Activity", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
            }
        }

        if (recentFiles.isEmpty()) {
            item {
                EmptyGlassState(
                    icon = Icons.Rounded.History,
                    title = "Ready to explore",
                    subtitle = "Files you open in NexFileO appear here automatically."
                )
            }
        } else {
            items(recentFiles.take(6), key = { it.path }) { recent ->
                val cat = FileUtils.detectCategory(recent.name, false)
                val (icon, tint) = categoryIconAndTint(cat)
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    onClick = { onOpenRecent(recent) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(tint.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(recent.name, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${FileUtils.formatBytes(recent.sizeBytes)} · ${FileUtils.formatDate(recent.openedAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalGlassPalette.current
    GlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = palette.textPrimary, maxLines = 1)
        }
    }
}
