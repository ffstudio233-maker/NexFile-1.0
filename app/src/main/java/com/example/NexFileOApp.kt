package com.example

import android.app.Application
import com.example.database.NexFileODatabase
import com.example.media.AudioPlaybackManager
import com.example.migration.MetadataMigrationManager
import com.example.preferences.PreferencesManager
import com.example.security.CryptoSecurityManager
import com.example.sharing.NearbyShareManager
import com.example.storage.StorageEngine

class NexFileOApp : Application() {
    lateinit var database: NexFileODatabase
        private set
    lateinit var preferences: PreferencesManager
        private set
    lateinit var storageEngine: StorageEngine
        private set
    lateinit var securityManager: CryptoSecurityManager
        private set
    lateinit var nearbyManager: NearbyShareManager
        private set
    lateinit var audioManager: AudioPlaybackManager
        private set
    lateinit var migrationManager: MetadataMigrationManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = NexFileODatabase.getInstance(this)
        preferences = PreferencesManager(this)
        storageEngine = StorageEngine(this)
        securityManager = CryptoSecurityManager(this, storageEngine, database.vaultDao())
        nearbyManager = NearbyShareManager(this, storageEngine, database.transferHistoryDao())
        audioManager = AudioPlaybackManager(this)
        migrationManager = MetadataMigrationManager(this, database, preferences, storageEngine)
    }
}
