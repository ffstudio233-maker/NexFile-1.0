package com.example.migration

import android.content.Context
import android.net.Uri
import com.example.database.NexFileODatabase
import com.example.database.PlaylistEntity
import com.example.database.PlaylistTrackEntity
import com.example.database.StarredFileEntity
import com.example.database.TransferHistoryEntity
import com.example.preferences.PreferencesManager
import com.example.storage.StorageEngine
import com.example.ui.theme.ThemeMode
import com.example.utils.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Safe metadata migration / backup utility.
 * Exports and imports only compatible user metadata (starred list, playlists, settings, transfer history).
 * Never claims old encrypted vault files can be decrypted without original keys.
 */
class MetadataMigrationManager(
    private val context: Context,
    private val db: NexFileODatabase,
    private val prefs: PreferencesManager,
    private val storageEngine: StorageEngine
) {
    suspend fun exportMetadataJson(): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val currentPrefs = prefs.preferencesFlow.first()
            val starred = db.starredDao().getAll()
            val playlists = db.playlistDao().getAllPlaylists()
            val tracks = db.playlistDao().getAllTracks()
            val history = db.transferHistoryDao().getAll()

            val root = JSONObject().apply {
                put("app", "NexFileO")
                put("schemaVersion", 1)
                put("exportedAt", System.currentTimeMillis())
                put("settings", JSONObject().apply {
                    put("themeMode", currentPrefs.themeMode.key)
                    put("deviceName", currentPrefs.deviceName)
                    put("htmlJsEnabledDefault", currentPrefs.htmlJsEnabledDefault)
                })
                put("starred", JSONArray().apply {
                    starred.forEach { s ->
                        put(JSONObject().apply {
                            put("path", s.path)
                            put("name", s.name)
                            put("isDirectory", s.isDirectory)
                            put("mimeType", s.mimeType)
                            put("sizeBytes", s.sizeBytes)
                            put("addedAt", s.addedAt)
                        })
                    }
                })
                put("playlists", JSONArray().apply {
                    playlists.forEach { p ->
                        val pTracks = tracks.filter { it.playlistId == p.id }
                        put(JSONObject().apply {
                            put("name", p.name)
                            put("tracks", JSONArray().apply {
                                pTracks.forEach { t ->
                                    put(JSONObject().apply {
                                        put("filePath", t.filePath)
                                        put("title", t.title)
                                    })
                                }
                            })
                        })
                    }
                })
                put("transferHistory", JSONArray().apply {
                    history.forEach { h ->
                        put(JSONObject().apply {
                            put("fileName", h.fileName)
                            put("filePath", h.filePath)
                            put("sizeBytes", h.sizeBytes)
                            put("direction", h.direction)
                            put("peerName", h.peerName)
                            put("status", h.status)
                            put("sha256", h.sha256 ?: "")
                            put("timestamp", h.timestamp)
                        })
                    }
                })
            }

            if (!storageEngine.exportRoot.exists()) storageEngine.exportRoot.mkdirs()
            val outFile = File(storageEngine.exportRoot, "nexfileo_metadata_${System.currentTimeMillis()}.json")
            outFile.writeText(root.toString(2))
            outFile
        }
    }

    suspend fun importMetadataFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Could not read selected JSON file")
            require(text.length <= 5 * 1024 * 1024) { "Metadata file exceeds 5 MB limit" }
            val root = JSONObject(text)
            var importedCount = 0

            root.optJSONObject("settings")?.let { s ->
                val theme = ThemeMode.fromKey(s.optString("themeMode", "default"))
                prefs.setThemeMode(theme)
                val deviceName = s.optString("deviceName", "")
                if (deviceName.isNotBlank()) prefs.setDeviceName(deviceName)
                prefs.setHtmlJsEnabledDefault(s.optBoolean("htmlJsEnabledDefault", false))
                importedCount++
            }

            root.optJSONArray("starred")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val name = FileUtils.sanitizeFileName(obj.optString("name", "item"))
                    val path = obj.optString("path", "")
                    if (path.isNotBlank()) {
                        db.starredDao().upsert(
                            StarredFileEntity(
                                path = path,
                                name = name,
                                isDirectory = obj.optBoolean("isDirectory", false),
                                mimeType = obj.optString("mimeType", "application/octet-stream"),
                                sizeBytes = obj.optLong("sizeBytes", 0L),
                                addedAt = obj.optLong("addedAt", System.currentTimeMillis())
                            )
                        )
                        importedCount++
                    }
                }
            }

            root.optJSONArray("playlists")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val pObj = arr.getJSONObject(i)
                    val pName = pObj.optString("name", "Imported Playlist").take(60)
                    val newId = db.playlistDao().insertPlaylist(PlaylistEntity(name = pName))
                    val tracks = pObj.optJSONArray("tracks")
                    if (tracks != null) {
                        for (j in 0 until tracks.length()) {
                            val tObj = tracks.getJSONObject(j)
                            val fp = tObj.optString("filePath", "")
                            if (fp.isNotBlank()) {
                                db.playlistDao().insertTrack(
                                    PlaylistTrackEntity(
                                        playlistId = newId,
                                        filePath = fp,
                                        title = tObj.optString("title", "Track")
                                    )
                                )
                                importedCount++
                            }
                        }
                    }
                }
            }

            root.optJSONArray("transferHistory")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val h = arr.getJSONObject(i)
                    db.transferHistoryDao().insert(
                        TransferHistoryEntity(
                            fileName = FileUtils.sanitizeFileName(h.optString("fileName", "file")),
                            filePath = h.optString("filePath", ""),
                            sizeBytes = h.optLong("sizeBytes", 0L),
                            direction = h.optString("direction", "RECEIVED"),
                            peerName = h.optString("peerName", "Unknown").take(40),
                            status = h.optString("status", "COMPLETED"),
                            sha256 = h.optString("sha256").ifBlank { null },
                            timestamp = h.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                    importedCount++
                }
            }

            "Imported $importedCount records (old encrypted vault files require their original device key)."
        }
    }
}
