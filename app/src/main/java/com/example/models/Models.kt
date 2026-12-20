package com.example.models

import java.io.File

enum class FileCategory(val label: String) {
    ALL("All"),
    FOLDERS("Folders"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Docs"),
    ARCHIVES("ZIP"),
    CODE("Code"),
    OTHER("Other")
}

enum class SortOption(val label: String) {
    NAME("Name"),
    DATE("Date Modified"),
    SIZE("Size"),
    TYPE("Type")
}

enum class SortDirection {
    ASC, DESC
}

enum class ViewMode {
    LIST, GRID
}

enum class ClipboardAction {
    COPY, CUT
}

data class ClipboardState(
    val paths: List<String>,
    val action: ClipboardAction
)

data class FileItem(
    val id: String,
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val mimeType: String,
    val extension: String,
    val category: FileCategory,
    val childCount: Int = 0,
    val isStarred: Boolean = false,
    val isSafUri: Boolean = false
) {
    val file: File? get() = if (isSafUri) null else File(path)
}

data class StorageCategoryStat(
    val category: FileCategory,
    val bytes: Long,
    val fileCount: Int
)

data class StorageStats(
    val totalDeviceBytes: Long,
    val freeDeviceBytes: Long,
    val usedDeviceBytes: Long,
    val workspaceBytes: Long,
    val vaultBytes: Long,
    val categories: List<StorageCategoryStat>
) {
    val usedFraction: Float
        get() = if (totalDeviceBytes > 0L) {
            (usedDeviceBytes.toFloat() / totalDeviceBytes.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

data class AudioTrack(
    val id: String,
    val title: String,
    val artist: String,
    val path: String,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L
)

data class EqualizerPreset(
    val name: String,
    val bandOffsetsMb: List<Short>
)

data class NearbyDevice(
    val endpointId: String,
    val name: String,
    val authenticationToken: String? = null,
    val isIncomingConnection: Boolean = false,
    val isConnected: Boolean = false
)

enum class NearbyRole {
    IDLE, ADVERTISING, DISCOVERING, CONNECTING, CONNECTED, TRANSFERRING
}

data class ActiveTransfer(
    val id: String,
    val fileName: String,
    val direction: String, // "SEND" or "RECEIVE"
    val peerName: String,
    val bytesTransferred: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val status: String, // "PENDING", "ACTIVE", "COMPLETED", "FAILED", "CANCELLED"
    val error: String? = null
) {
    val progress: Float
        get() = if (totalBytes > 0L) (bytesTransferred.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    val etaSeconds: Long
        get() = if (speedBytesPerSec > 0L && totalBytes > bytesTransferred) {
            (totalBytes - bytesTransferred) / speedBytesPerSec
        } else 0L
}

sealed interface ViewerRoute {
    data class Image(val path: String, val playlist: List<String> = listOf(path)) : ViewerRoute
    data class Video(val path: String, val title: String) : ViewerRoute
    data class Audio(val path: String, val title: String) : ViewerRoute
    data class Pdf(val path: String, val title: String) : ViewerRoute
    data class Html(val path: String, val title: String) : ViewerRoute
    data class Code(val path: String, val title: String) : ViewerRoute
}

data class FileProperties(
    val name: String,
    val path: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val isDirectory: Boolean,
    val childCount: Int,
    val sha256: String?,
    val isReadable: Boolean,
    val isWritable: Boolean
)
