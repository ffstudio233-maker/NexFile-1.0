package com.example.storage

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.models.FileCategory
import com.example.models.FileItem
import com.example.models.FileProperties
import com.example.models.SortDirection
import com.example.models.SortOption
import com.example.models.StorageCategoryStat
import com.example.models.StorageStats
import com.example.utils.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class StorageEngine(private val context: Context) {

    val workspaceRoot: File by lazy {
        File(context.filesDir, "nexfileo_workspace").apply {
            if (!exists()) mkdirs()
        }
    }

    val downloadsDir: File get() = ensureSubDir("Downloads")
    val imagesDir: File get() = ensureSubDir("Images")
    val videosDir: File get() = ensureSubDir("Videos")
    val audioDir: File get() = ensureSubDir("Audio")
    val documentsDir: File get() = ensureSubDir("Documents")
    val archivesDir: File get() = ensureSubDir("Archives")
    val receivedDir: File get() = ensureSubDir("Received")
    val codeDir: File get() = ensureSubDir("Code")

    val vaultRoot: File by lazy {
        File(context.filesDir, "safe_vault").apply {
            if (!exists()) mkdirs()
        }
    }

    val exportRoot: File by lazy {
        File(context.filesDir, "nexfileo_exports").apply {
            if (!exists()) mkdirs()
        }
    }

    init {
        ensureDefaultStructure()
    }

    private fun ensureSubDir(name: String): File =
        File(workspaceRoot, name).apply { if (!exists()) mkdirs() }

    private fun ensureDefaultStructure() {
        val dirs = listOf(downloadsDir, imagesDir, videosDir, audioDir, documentsDir, archivesDir, receivedDir, codeDir)
        dirs.forEach { if (!it.exists()) it.mkdirs() }

        // Seed concise starter guide files once so viewers (HTML, Code, Text) are immediately testable on real files
        val readme = File(documentsDir, "NexFileO_Guide.txt")
        if (!readme.exists()) {
            readme.writeText(
                """
                NexFileO — Next-Generation File Manager
                Developer: SAYEM_6T9
                
                Key Features:
                - Play-Policy Compliant Storage (Workspace + SAF + Zero-Permission Photo Picker)
                - Global 3D Blue Glassmorphism Theme Engine (6 modes)
                - Offline Peer-to-Peer File Sharing (Google Nearby Connections API)
                - Safe Folder Vault (AES-256-GCM + Android Keystore + Biometric / PIN)
                - Media3 Audio & Video Players with EQ, Bass Boost, Sleep Timer & PiP
                - Built-in Image, PDF, Sandboxed HTML, and Syntax-Highlighted Code Viewers
                - Safe ZIP Compression & Zip-Slip-Protected Extraction
                
                Tip: Use "+ Import" or "Open Device Folder (SAF)" to browse and manage any folder on your device.
                """.trimIndent()
            )
        }

        val sampleHtml = File(documentsDir, "NexFileO_Preview.html")
        if (!sampleHtml.exists()) {
            sampleHtml.writeText(
                """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>NexFileO HTML Sandbox</title>
                  <style>
                    body { margin: 0; font-family: system-ui, sans-serif; background: linear-gradient(135deg, #040d1e, #0b2a57); color: #f0f9ff; padding: 24px; }
                    .card { background: rgba(30, 78, 140, 0.35); border: 1px solid rgba(125, 211, 252, 0.4); border-radius: 20px; padding: 20px; }
                    h1 { margin-top: 0; color: #38bdf8; font-size: 22px; }
                    p { line-height: 1.55; color: #cbd5e1; }
                    .badge { display: inline-block; padding: 4px 10px; border-radius: 99px; background: rgba(56, 189, 248, 0.2); color: #7dd3fc; font-size: 12px; }
                  </style>
                </head>
                <body>
                  <div class="card">
                    <span class="badge">SAYEM_6T9 · SANDBOXED</span>
                    <h1>NexFileO HTML Viewer</h1>
                    <p>This local HTML document renders inside a hardened WebView with JavaScript disabled by default and no unrestricted native JS bridges.</p>
                  </div>
                </body>
                </html>
                """.trimIndent()
            )
        }

        val sampleCode = File(codeDir, "NexFileO_Snippet.kt")
        if (!sampleCode.exists()) {
            sampleCode.writeText(
                """
                package com.sayem.nexfileo.demo

                // NexFileO Code Viewer & Editor sample
                data class FileSummary(
                    val name: String,
                    val bytes: Long,
                    val encrypted: Boolean = false
                )

                fun formatRatio(used: Long, total: Long): String {
                    if (total <= 0L) return "0%"
                    val pct = (used * 100.0 / total).coerceIn(0.0, 100.0)
                    return "${'$'}{pct.toInt()}% used"
                }
                """.trimIndent()
            )
        }
    }

    suspend fun listDirectory(
        dirPath: String,
        starredPaths: Set<String> = emptySet(),
        sortOption: SortOption = SortOption.NAME,
        sortDirection: SortDirection = SortDirection.ASC,
        filterCategory: FileCategory = FileCategory.ALL
    ): List<FileItem> = withContext(Dispatchers.IO) {
        val dir = File(dirPath)
        if (!dir.exists() || !dir.isDirectory || !FileUtils.isConfinedTo(workspaceRoot, dir)) {
            return@withContext emptyList()
        }
        val children = dir.listFiles()?.toList().orEmpty()
        val mapped = children.map { it.toFileItem(starredPaths.contains(it.absolutePath)) }
        filterAndSort(mapped, filterCategory, sortOption, sortDirection)
    }

    suspend fun listByCategory(
        category: FileCategory,
        starredPaths: Set<String> = emptySet(),
        sortOption: SortOption = SortOption.DATE,
        sortDirection: SortDirection = SortDirection.DESC
    ): List<FileItem> = withContext(Dispatchers.IO) {
        val collected = mutableListOf<FileItem>()
        workspaceRoot.walkTopDown().forEach { f ->
            if (f != workspaceRoot && f.isFile) {
                val cat = FileUtils.detectCategory(f.name, false)
                if (category == FileCategory.ALL || cat == category) {
                    collected.add(f.toFileItem(starredPaths.contains(f.absolutePath)))
                }
            }
        }
        filterAndSort(collected, FileCategory.ALL, sortOption, sortDirection)
    }

    suspend fun search(
        query: String,
        filterCategory: FileCategory = FileCategory.ALL,
        starredPaths: Set<String> = emptySet()
    ): List<FileItem> = withContext(Dispatchers.IO) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return@withContext emptyList()
        val results = mutableListOf<FileItem>()
        workspaceRoot.walkTopDown().forEach { f ->
            if (f != workspaceRoot && f.name.lowercase().contains(q)) {
                val item = f.toFileItem(starredPaths.contains(f.absolutePath))
                if (filterCategory == FileCategory.ALL || item.category == filterCategory) {
                    results.add(item)
                }
            }
        }
        results.sortedWith(compareByDescending<FileItem> { it.isDirectory }.thenBy { it.name.lowercase() })
    }

    private fun filterAndSort(
        items: List<FileItem>,
        filter: FileCategory,
        sort: SortOption,
        dir: SortDirection
    ): List<FileItem> {
        val filtered = when (filter) {
            FileCategory.ALL -> items
            FileCategory.FOLDERS -> items.filter { it.isDirectory }
            else -> items.filter { !it.isDirectory && it.category == filter }
        }
        val comparator: Comparator<FileItem> = when (sort) {
            SortOption.NAME -> compareBy { it.name.lowercase() }
            SortOption.DATE -> compareBy { it.lastModified }
            SortOption.SIZE -> compareBy { it.sizeBytes }
            SortOption.TYPE -> compareBy<FileItem> { it.extension.lowercase() }.thenBy { it.name.lowercase() }
        }
        val directed = if (dir == SortDirection.ASC) comparator else comparator.reversed()
        return filtered.sortedWith(compareByDescending<FileItem> { it.isDirectory }.then(directed))
    }

    suspend fun createFolder(parentPath: String, name: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val parent = File(parentPath)
            require(FileUtils.isConfinedTo(workspaceRoot, parent) && parent.isDirectory) { "Invalid folder location" }
            val safe = FileUtils.sanitizeFileName(name)
            val target = File(parent, safe)
            require(!target.exists()) { "A folder or file named \"$safe\" already exists" }
            require(target.mkdirs()) { "Unable to create folder" }
            target
        }
    }

    suspend fun createTextFile(parentPath: String, name: String, content: String = ""): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val parent = File(parentPath)
                require(FileUtils.isConfinedTo(workspaceRoot, parent) && parent.isDirectory) { "Invalid location" }
                val safe = FileUtils.sanitizeFileName(name)
                val target = File(parent, safe)
                require(!target.exists()) { "\"$safe\" already exists" }
                target.writeText(content)
                target
            }
        }

    suspend fun rename(path: String, newName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(path)
            require(FileUtils.isConfinedTo(workspaceRoot, src) && src.exists()) { "File not found" }
            val safe = FileUtils.sanitizeFileName(newName)
            val dest = File(src.parentFile!!, safe)
            require(!dest.exists()) { "\"$safe\" already exists" }
            require(src.renameTo(dest)) { "Rename failed" }
            dest
        }
    }

    suspend fun deletePaths(paths: List<String>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var count = 0
            paths.forEach { p ->
                val f = File(p)
                if (FileUtils.isConfinedTo(workspaceRoot, f) && f != workspaceRoot && f.exists()) {
                    if (f.deleteRecursively()) count++
                }
            }
            count
        }
    }

    suspend fun copyOrMove(
        sourcePaths: List<String>,
        destinationDirPath: String,
        move: Boolean
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val destDir = File(destinationDirPath)
            require(FileUtils.isConfinedTo(workspaceRoot, destDir) && destDir.isDirectory) {
                "Destination folder is invalid"
            }
            var processed = 0
            for (srcPath in sourcePaths) {
                val src = File(srcPath)
                if (!FileUtils.isConfinedTo(workspaceRoot, src) || !src.exists()) continue
                if (src.isDirectory && FileUtils.isConfinedTo(src, destDir)) {
                    throw IllegalArgumentException("Cannot ${if (move) "move" else "copy"} a folder into itself")
                }
                val target = FileUtils.uniqueTargetFile(destDir, src.name)
                if (move && src.renameTo(target)) {
                    processed++
                    continue
                }
                // Copy safely first; delete original only after full verified copy succeeds
                val copied = if (src.isDirectory) {
                    src.copyRecursively(target, overwrite = false)
                } else {
                    copyFileAtomic(src, target)
                }
                if (copied) {
                    if (move) {
                        src.deleteRecursively()
                    }
                    processed++
                } else {
                    target.deleteRecursively()
                    throw IllegalStateException("Failed copying ${src.name}; original kept intact")
                }
            }
            processed
        }
    }

    private fun copyFileAtomic(src: File, dest: File): Boolean {
        val temp = File(dest.parentFile, ".tmp_${System.nanoTime()}_${dest.name}")
        return try {
            FileInputStream(src).use { input ->
                FileOutputStream(temp).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var read = input.read(buf)
                    while (read != -1) {
                        output.write(buf, 0, read)
                        read = input.read(buf)
                    }
                    output.fd.sync()
                }
            }
            temp.renameTo(dest)
        } catch (_: Exception) {
            temp.delete()
            false
        }
    }

    suspend fun importUri(uri: Uri, destinationDir: File? = null): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val rawName = queryDisplayName(uri) ?: "imported_${System.currentTimeMillis()}"
            val safeName = FileUtils.sanitizeFileName(rawName)
            val cat = FileUtils.detectCategory(safeName, false)
            val destFolder = destinationDir ?: when (cat) {
                FileCategory.IMAGES -> imagesDir
                FileCategory.VIDEOS -> videosDir
                FileCategory.AUDIO -> audioDir
                FileCategory.ARCHIVES -> archivesDir
                FileCategory.CODE -> codeDir
                FileCategory.DOCUMENTS -> documentsDir
                else -> downloadsDir
            }
            if (!destFolder.exists()) destFolder.mkdirs()
            val target = FileUtils.uniqueTargetFile(destFolder, safeName)
            val temp = File(destFolder, ".imp_${System.nanoTime()}")
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(temp).use { output ->
                        val buf = ByteArray(16 * 1024)
                        var read = input.read(buf)
                        while (read != -1) {
                            output.write(buf, 0, read)
                            read = input.read(buf)
                        }
                    }
                } ?: error("Cannot read selected file")
                check(temp.renameTo(target)) { "Failed finalizing imported file" }
                target
            } catch (e: Exception) {
                temp.delete()
                throw e
            }
        }
    }

    fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    suspend fun listSafTree(treeUri: Uri): List<FileItem> = withContext(Dispatchers.IO) {
        runCatching {
            val docTree = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
            docTree.listFiles().mapNotNull { doc ->
                val name = doc.name ?: return@mapNotNull null
                val isDir = doc.isDirectory
                FileItem(
                    id = doc.uri.toString(),
                    name = name,
                    path = doc.uri.toString(),
                    isDirectory = isDir,
                    sizeBytes = if (isDir) 0L else doc.length(),
                    lastModified = doc.lastModified(),
                    mimeType = doc.type ?: FileUtils.detectMimeType(name, isDir),
                    extension = name.substringAfterLast('.', ""),
                    category = FileUtils.detectCategory(name, isDir),
                    isSafUri = true
                )
            }.sortedWith(compareByDescending<FileItem> { it.isDirectory }.thenBy { it.name.lowercase() })
        }.getOrDefault(emptyList())
    }

    suspend fun compressToZip(sourcePaths: List<String>, archiveName: String, targetDirPath: String? = null): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val baseName = FileUtils.sanitizeFileName(archiveName.ifBlank { "archive_${System.currentTimeMillis()}" })
                val zipName = if (baseName.lowercase().endsWith(".zip")) baseName else "$baseName.zip"
                val destDir = targetDirPath?.let { File(it) }?.takeIf { it.isDirectory && FileUtils.isConfinedTo(workspaceRoot, it) }
                    ?: archivesDir
                val outFile = FileUtils.uniqueTargetFile(destDir, zipName)
                val temp = File(destDir, ".zip_${System.nanoTime()}.tmp")
                try {
                    ZipOutputStream(BufferedOutputStream(FileOutputStream(temp))).use { zos ->
                        sourcePaths.forEach { srcPath ->
                            val src = File(srcPath)
                            if (FileUtils.isConfinedTo(workspaceRoot, src) && src.exists()) {
                                addToZip(zos, src, src.parentFile?.absolutePath ?: "")
                            }
                        }
                    }
                    check(temp.renameTo(outFile)) { "Could not finalize ZIP archive" }
                    outFile
                } catch (e: Exception) {
                    temp.delete()
                    throw e
                }
            }
        }

    private fun addToZip(zos: ZipOutputStream, file: File, basePath: String) {
        if (file.isDirectory) {
            file.listFiles()?.forEach { child -> addToZip(zos, child, basePath) }
        } else {
            val relative = file.absolutePath.removePrefix(basePath).trimStart(File.separatorChar)
            zos.putNextEntry(ZipEntry(relative))
            BufferedInputStream(FileInputStream(file)).use { bis ->
                val buf = ByteArray(16 * 1024)
                var read = bis.read(buf)
                while (read != -1) {
                    zos.write(buf, 0, read)
                    read = bis.read(buf)
                }
            }
            zos.closeEntry()
        }
    }

    /**
     * Extracts ZIP with strict Zip Slip path traversal protection and total size guard (500 MB max).
     */
    suspend fun extractZip(zipPath: String, destinationParentPath: String? = null): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val zipFile = File(zipPath)
                require(FileUtils.isConfinedTo(workspaceRoot, zipFile) && zipFile.exists()) { "ZIP file not found" }
                val parent = destinationParentPath?.let { File(it) }?.takeIf { it.isDirectory && FileUtils.isConfinedTo(workspaceRoot, it) }
                    ?: zipFile.parentFile ?: workspaceRoot
                val folderName = FileUtils.sanitizeFileName(zipFile.nameWithoutExtension)
                val destDir = FileUtils.uniqueTargetFile(parent, folderName).apply { mkdirs() }
                val maxTotalBytes = 500L * 1024L * 1024L
                var totalWritten = 0L
                var entriesCount = 0
                ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        entriesCount++
                        require(entriesCount <= 5000) { "Archive contains too many entries" }
                        val target = File(destDir, entry.name)
                        require(FileUtils.isConfinedTo(destDir, target)) {
                            "Blocked unsafe archive path: ${entry.name}"
                        }
                        if (entry.isDirectory) {
                            target.mkdirs()
                        } else {
                            target.parentFile?.mkdirs()
                            BufferedOutputStream(FileOutputStream(target)).use { bos ->
                                val buf = ByteArray(16 * 1024)
                                var read = zis.read(buf)
                                while (read != -1) {
                                    totalWritten += read
                                    require(totalWritten <= maxTotalBytes) { "Archive exceeds safe extraction limit" }
                                    bos.write(buf, 0, read)
                                    read = zis.read(buf)
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
                destDir
            }
        }

    suspend fun computeStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val statFs = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val total = statFs?.totalBytes ?: 0L
        val free = statFs?.availableBytes ?: 0L
        val used = (total - free).coerceAtLeast(0L)

        val buckets = mutableMapOf<FileCategory, Pair<Long, Int>>()
        var wsBytes = 0L
        workspaceRoot.walkTopDown().forEach { f ->
            if (f.isFile) {
                val len = f.length()
                wsBytes += len
                val cat = FileUtils.detectCategory(f.name, false)
                val prev = buckets[cat] ?: (0L to 0)
                buckets[cat] = (prev.first + len) to (prev.second + 1)
            }
        }

        val vaultBytes = vaultRoot.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val statsList = listOf(
            FileCategory.IMAGES,
            FileCategory.VIDEOS,
            FileCategory.AUDIO,
            FileCategory.DOCUMENTS,
            FileCategory.CODE,
            FileCategory.ARCHIVES,
            FileCategory.OTHER
        ).map { cat ->
            val pair = buckets[cat] ?: (0L to 0)
            StorageCategoryStat(cat, pair.first, pair.second)
        }

        StorageStats(
            totalDeviceBytes = total,
            freeDeviceBytes = free,
            usedDeviceBytes = used,
            workspaceBytes = wsBytes,
            vaultBytes = vaultBytes,
            categories = statsList
        )
    }

    suspend fun getFileProperties(path: String): FileProperties? = withContext(Dispatchers.IO) {
        val f = File(path)
        if (!f.exists()) return@withContext null
        val isDir = f.isDirectory
        val size = if (isDir) {
            f.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } else {
            f.length()
        }
        val hash = if (!isDir && size <= 100L * 1024L * 1024L) FileUtils.computeSha256(f) else null
        FileProperties(
            name = f.name,
            path = f.absolutePath,
            mimeType = FileUtils.detectMimeType(f.name, isDir),
            sizeBytes = size,
            lastModified = f.lastModified(),
            isDirectory = isDir,
            childCount = if (isDir) f.listFiles()?.size ?: 0 else 0,
            sha256 = hash,
            isReadable = f.canRead(),
            isWritable = f.canWrite()
        )
    }

    fun File.toFileItem(starred: Boolean = false): FileItem {
        val isDir = isDirectory
        val ext = if (isDir) "" else name.substringAfterLast('.', "")
        return FileItem(
            id = absolutePath,
            name = name,
            path = absolutePath,
            isDirectory = isDir,
            sizeBytes = if (isDir) 0L else length(),
            lastModified = lastModified(),
            mimeType = FileUtils.detectMimeType(name, isDir),
            extension = ext,
            category = FileUtils.detectCategory(name, isDir),
            childCount = if (isDir) listFiles()?.size ?: 0 else 0,
            isStarred = starred,
            isSafUri = false
        )
    }
}
