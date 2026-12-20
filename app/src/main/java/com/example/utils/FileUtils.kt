package com.example.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.models.FileCategory
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FileUtils {
    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")
    private val videoExts = setOf("mp4", "mkv", "webm", "mov", "avi", "3gp", "m4v")
    private val audioExts = setOf("mp3", "wav", "m4a", "aac", "ogg", "flac", "opus")
    private val docExts = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "rtf")
    private val archiveExts = setOf("zip", "tar", "gz", "7z", "rar")
    private val codeExts = setOf(
        "txt", "md", "kt", "kts", "java", "xml", "html", "htm", "css",
        "js", "ts", "json", "py", "c", "cpp", "h", "sh", "gradle", "yml", "yaml", "properties", "sql", "log"
    )

    fun detectCategory(name: String, isDirectory: Boolean): FileCategory {
        if (isDirectory) return FileCategory.FOLDERS
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        return when {
            ext in imageExts -> FileCategory.IMAGES
            ext in videoExts -> FileCategory.VIDEOS
            ext in audioExts -> FileCategory.AUDIO
            ext in docExts -> FileCategory.DOCUMENTS
            ext in archiveExts -> FileCategory.ARCHIVES
            ext in codeExts -> FileCategory.CODE
            else -> FileCategory.OTHER
        }
    }

    fun detectMimeType(name: String, isDirectory: Boolean = false): String {
        if (isDirectory) return "vnd.android.document/directory"
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "kt", "kts" -> "text/x-kotlin"
            "java" -> "text/x-java-source"
            "py" -> "text/x-python"
            "json" -> "application/json"
            "xml" -> "text/xml"
            "html", "htm" -> "text/html"
            "css" -> "text/css"
            "js" -> "application/javascript"
            "md", "txt", "log", "properties", "sql", "sh" -> "text/plain"
            "pdf" -> "application/pdf"
            "zip" -> "application/zip"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var idx = 0
        while (value >= 1024.0 && idx < units.lastIndex) {
            value /= 1024.0
            idx++
        }
        return if (idx == 0) "${bytes} B" else "${DecimalFormat("#,##0.#").format(value)} ${units[idx]}"
    }

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "Unknown"
        val sdf = SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault())
        return sdf.format(Date(millis))
    }

    fun formatDuration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    /**
     * Sanitizes untrusted filenames (from Nearby transfers, imports, or user input)
     * removing path separators, null bytes, and reserved traversal tokens.
     */
    fun sanitizeFileName(raw: String, fallback: String = "file_${System.currentTimeMillis()}"): String {
        val base = raw
            .replace('\\', '/')
            .substringAfterLast('/')
            .replace(Regex("[\\u0000-\\u001F<>:\"|?*]"), "_")
            .trim()
            .trimStart('.')
        if (base.isBlank() || base == "." || base == "..") return fallback
        return base.take(180)
    }

    /**
     * Ensures the resolved target file stays strictly inside baseDir to block path traversal.
     */
    fun isConfinedTo(baseDir: File, target: File): Boolean {
        return try {
            val baseCanonical = baseDir.canonicalFile.path
            val targetCanonical = target.canonicalFile.path
            targetCanonical == baseCanonical || targetCanonical.startsWith(baseCanonical + File.separator)
        } catch (_: Exception) {
            false
        }
    }

    fun computeSha256(file: File): String? = runCatching {
        if (!file.exists() || !file.isFile) return null
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buffer = ByteArray(8192)
            var read = fis.read(buffer)
            while (read != -1) {
                digest.update(buffer, 0, read)
                read = fis.read(buffer)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    fun uniqueTargetFile(parent: File, desiredName: String): File {
        val safeName = sanitizeFileName(desiredName)
        var candidate = File(parent, safeName)
        if (!candidate.exists()) return candidate
        val dotIdx = safeName.lastIndexOf('.')
        val stem = if (dotIdx > 0) safeName.substring(0, dotIdx) else safeName
        val ext = if (dotIdx > 0) safeName.substring(dotIdx) else ""
        var counter = 1
        while (candidate.exists() && counter < 1000) {
            candidate = File(parent, "${stem}_($counter)$ext")
            counter++
        }
        return candidate
    }

    fun buildShareUri(context: Context, file: File): Uri? = runCatching {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()

    fun shareFiles(context: Context, files: List<File>) {
        if (files.isEmpty()) return
        val uris = ArrayList(files.mapNotNull { buildShareUri(context, it) })
        if (uris.isEmpty()) return
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = detectMimeType(files.first().name)
                putExtra(Intent.EXTRA_STREAM, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        context.startActivity(Intent.createChooser(intent, "Share via NexFileO"))
    }

    fun openExternal(context: Context, file: File) {
        val uri = buildShareUri(context, file) ?: return
        val mime = detectMimeType(file.name)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Open with")) }
    }

    fun detectEncoding(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return "UTF-8 (BOM)"
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return "UTF-16LE"
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return "UTF-16BE"
        }
        var isAscii = true
        for (b in bytes) {
            if (b.toInt() and 0x80 != 0) {
                isAscii = false
                break
            }
        }
        return if (isAscii) "ASCII / UTF-8" else runCatching {
            Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes))
            "UTF-8"
        }.getOrDefault("ISO-8859-1")
    }
}
