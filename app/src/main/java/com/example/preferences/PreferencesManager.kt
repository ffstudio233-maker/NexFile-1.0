package com.example.preferences

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.models.SortDirection
import com.example.models.SortOption
import com.example.models.ViewMode
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nexDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexfileo_prefs")

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.DEFAULT,
    val customBackgroundUri: String? = null,
    val viewMode: ViewMode = ViewMode.LIST,
    val sortOption: SortOption = SortOption.NAME,
    val sortDirection: SortDirection = SortDirection.ASC,
    val appLockEnabled: Boolean = false,
    val appLockAutoLock: Boolean = true,
    val appLockPinHash: String? = null,
    val appLockPinSalt: String? = null,
    val vaultPinHash: String? = null,
    val vaultPinSalt: String? = null,
    val biometricEnabled: Boolean = true,
    val htmlJsEnabledDefault: Boolean = false,
    val deviceName: String = Build.MODEL.ifBlank { "NexFileO Device" },
    val mountedSafTreeUri: String? = null
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CUSTOM_BG_URI = stringPreferencesKey("custom_bg_uri")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val SORT_DIRECTION = stringPreferencesKey("sort_direction")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_AUTO = booleanPreferencesKey("app_lock_auto")
        val APP_LOCK_HASH = stringPreferencesKey("app_lock_hash")
        val APP_LOCK_SALT = stringPreferencesKey("app_lock_salt")
        val VAULT_HASH = stringPreferencesKey("vault_hash")
        val VAULT_SALT = stringPreferencesKey("vault_salt")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val HTML_JS_DEFAULT = booleanPreferencesKey("html_js_default")
        val DEVICE_NAME = stringPreferencesKey("device_name")
        val MOUNTED_SAF_URI = stringPreferencesKey("mounted_saf_uri")
    }

    val preferencesFlow: Flow<AppPreferences> = context.nexDataStore.data.map { prefs ->
        AppPreferences(
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            customBackgroundUri = prefs[Keys.CUSTOM_BG_URI],
            viewMode = if (prefs[Keys.VIEW_MODE] == "GRID") ViewMode.GRID else ViewMode.LIST,
            sortOption = runCatching {
                SortOption.valueOf(prefs[Keys.SORT_OPTION] ?: SortOption.NAME.name)
            }.getOrDefault(SortOption.NAME),
            sortDirection = if (prefs[Keys.SORT_DIRECTION] == "DESC") SortDirection.DESC else SortDirection.ASC,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            appLockAutoLock = prefs[Keys.APP_LOCK_AUTO] ?: true,
            appLockPinHash = prefs[Keys.APP_LOCK_HASH],
            appLockPinSalt = prefs[Keys.APP_LOCK_SALT],
            vaultPinHash = prefs[Keys.VAULT_HASH],
            vaultPinSalt = prefs[Keys.VAULT_SALT],
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: true,
            htmlJsEnabledDefault = prefs[Keys.HTML_JS_DEFAULT] ?: false,
            deviceName = prefs[Keys.DEVICE_NAME] ?: Build.MODEL.ifBlank { "NexFileO Device" },
            mountedSafTreeUri = prefs[Keys.MOUNTED_SAF_URI]
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.nexDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setCustomBackgroundUri(uri: String?) {
        context.nexDataStore.edit {
            if (uri == null) it.remove(Keys.CUSTOM_BG_URI) else it[Keys.CUSTOM_BG_URI] = uri
        }
    }

    suspend fun setViewMode(mode: ViewMode) {
        context.nexDataStore.edit { it[Keys.VIEW_MODE] = mode.name }
    }

    suspend fun setSort(option: SortOption, direction: SortDirection) {
        context.nexDataStore.edit {
            it[Keys.SORT_OPTION] = option.name
            it[Keys.SORT_DIRECTION] = direction.name
        }
    }

    suspend fun setAppLockPin(hash: String, salt: String) {
        context.nexDataStore.edit {
            it[Keys.APP_LOCK_HASH] = hash
            it[Keys.APP_LOCK_SALT] = salt
            it[Keys.APP_LOCK_ENABLED] = true
        }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.nexDataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setAppLockAuto(enabled: Boolean) {
        context.nexDataStore.edit { it[Keys.APP_LOCK_AUTO] = enabled }
    }

    suspend fun setVaultPin(hash: String, salt: String) {
        context.nexDataStore.edit {
            it[Keys.VAULT_HASH] = hash
            it[Keys.VAULT_SALT] = salt
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.nexDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setHtmlJsEnabledDefault(enabled: Boolean) {
        context.nexDataStore.edit { it[Keys.HTML_JS_DEFAULT] = enabled }
    }

    suspend fun setDeviceName(name: String) {
        context.nexDataStore.edit { it[Keys.DEVICE_NAME] = name.trim().take(32).ifBlank { "NexFileO Device" } }
    }

    suspend fun setMountedSafTreeUri(uri: String?) {
        context.nexDataStore.edit {
            if (uri == null) it.remove(Keys.MOUNTED_SAF_URI) else it[Keys.MOUNTED_SAF_URI] = uri
        }
    }
}
