package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "starred_files")
data class StarredFileEntity(
    @PrimaryKey val path: String,
    val name: String,
    val isDirectory: Boolean,
    val mimeType: String,
    val sizeBytes: Long,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recent_files")
data class RecentFileEntity(
    @PrimaryKey val path: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val category: String,
    val openedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlist_tracks")
data class PlaylistTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val filePath: String,
    val title: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "transfer_history")
data class TransferHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val filePath: String,
    val sizeBytes: Long,
    val direction: String, // "SENT" or "RECEIVED"
    val peerName: String,
    val status: String, // "COMPLETED", "FAILED", "CANCELLED"
    val sha256: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "vault_items")
data class VaultItemEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val originalPath: String,
    val encryptedFileName: String,
    val mimeType: String,
    val category: String, // "IMAGE", "VIDEO", "DOCUMENT", "AUDIO", "OTHER"
    val originalSizeBytes: Long,
    val ivBase64: String,
    val sha256Hex: String,
    val importedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "media_resume")
data class MediaResumeEntity(
    @PrimaryKey val path: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long = System.currentTimeMillis()
)
