package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.media.DeviceFolderAutoSaveManager
import com.example.data.media.WatchedMediaFolder
import com.example.data.prayer.PrayerLocation
import com.example.data.prayer.PrayerLocationSearchService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.workshopDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "workshop_prefs"
)

class PreferencesManager(private val context: Context) {
    private val keyDisplayName = stringPreferencesKey("display_name")
    private val keyThemeMode = stringPreferencesKey("theme_mode")
    private val keyAppLanguage = stringPreferencesKey("app_language")
    private val keyDriveGridView = booleanPreferencesKey("drive_grid_view")
    private val keyNotesGridView = booleanPreferencesKey("notes_grid_view")
    private val keySeeded = booleanPreferencesKey("workspace_seeded")
    private val keyGoogleEmail = stringPreferencesKey("google_email")
    private val keyGoogleName = stringPreferencesKey("google_name")
    private val keyAutoSyncEnabled = booleanPreferencesKey("google_drive_auto_sync")
    private val keyLastSyncAt = longPreferencesKey("google_drive_last_sync_at")
    private val keyDriveRootFolderId = stringPreferencesKey("google_drive_root_folder_id")
    private val keyDriveNotesFolderId = stringPreferencesKey("google_drive_notes_folder_id")
    private val keyDriveDriveFolderId = stringPreferencesKey("google_drive_drive_folder_id")
    private val keyDriveScansFolderId = stringPreferencesKey("google_drive_scans_folder_id")
    private val keyDriveManifestFileId = stringPreferencesKey("google_drive_manifest_file_id")
    private val keyLastRestoredEmail = stringPreferencesKey("google_last_restored_email")
    private val keyMp3WifiOnly = booleanPreferencesKey("mp3_wifi_only")
    private val keyWorldClockIds = stringPreferencesKey("world_clock_ids")
    private val keyWatchedMediaFolders = stringPreferencesKey("watched_media_folders_json")
    private val keyAutoSavedMediaKeys = stringSetPreferencesKey("auto_saved_media_keys")
    private val keyPrayerUseAutoLocation = booleanPreferencesKey("prayer_use_auto_location")
    private val keyPrayerManualLocation = stringPreferencesKey("prayer_manual_location_json")
    private val keyPrayerLastAutoLocation = stringPreferencesKey("prayer_last_auto_location_json")
    private val keyPrayerIsHanafiAsr = booleanPreferencesKey("prayer_is_hanafi_asr")
    private val keyPrayerCalculationMethod = stringPreferencesKey("prayer_calculation_method")

    val displayName: Flow<String> = context.workshopDataStore.data.map { prefs ->
        prefs[keyDisplayName] ?: "Mehbub"
    }

    val themeMode: Flow<String> = context.workshopDataStore.data.map { prefs ->
        prefs[keyThemeMode] ?: "LIGHT"
    }

    val appLanguage: Flow<String> = context.workshopDataStore.data.map { prefs ->
        prefs[keyAppLanguage] ?: "en"
    }

    val driveGridView: Flow<Boolean> = context.workshopDataStore.data.map { prefs ->
        prefs[keyDriveGridView] ?: false
    }

    val notesGridView: Flow<Boolean> = context.workshopDataStore.data.map { prefs ->
        prefs[keyNotesGridView] ?: true
    }

    val isSeeded: Flow<Boolean> = context.workshopDataStore.data.map { prefs ->
        prefs[keySeeded] ?: false
    }

    val googleEmail: Flow<String?> = context.workshopDataStore.data.map { prefs ->
        prefs[keyGoogleEmail]?.takeIf { it.isNotBlank() }
    }

    val googleName: Flow<String?> = context.workshopDataStore.data.map { prefs ->
        prefs[keyGoogleName]?.takeIf { it.isNotBlank() }
    }

    val autoSyncEnabled: Flow<Boolean> = context.workshopDataStore.data.map { prefs ->
        prefs[keyAutoSyncEnabled] ?: true
    }

    val lastSyncAt: Flow<Long?> = context.workshopDataStore.data.map { prefs ->
        prefs[keyLastSyncAt]?.takeIf { it > 0L }
    }

    val driveRootFolderId: Flow<String?> = context.workshopDataStore.data.map { prefs ->
        prefs[keyDriveRootFolderId]?.takeIf { it.isNotBlank() }
    }

    val driveNotesFolderId: Flow<String?> = context.workshopDataStore.data.map { prefs ->
        prefs[keyDriveNotesFolderId]?.takeIf { it.isNotBlank() }
    }

    val driveDriveFolderId: Flow<String?> = context.workshopDataStore.data.map { prefs ->
        prefs[keyDriveDriveFolderId]?.takeIf { it.isNotBlank() }
    }

    val driveScansFolderId: Flow<String?> = context.workshopDataStore.data.map { prefs ->
        prefs[keyDriveScansFolderId]?.takeIf { it.isNotBlank() }
    }

    val driveManifestFileId: Flow<String?> = context.workshopDataStore.data.map { prefs ->
        prefs[keyDriveManifestFileId]?.takeIf { it.isNotBlank() }
    }

    val lastRestoredEmail: Flow<String?> = context.workshopDataStore.data.map { prefs ->
        prefs[keyLastRestoredEmail]?.takeIf { it.isNotBlank() }
    }

    val mp3WifiOnly: Flow<Boolean> = context.workshopDataStore.data.map { prefs ->
        prefs[keyMp3WifiOnly] ?: true
    }

    val worldClockIds: Flow<List<String>> = context.workshopDataStore.data.map { prefs ->
        val raw = prefs[keyWorldClockIds]
        if (raw.isNullOrBlank()) {
            listOf("bd", "sa", "gb", "us", "my")
        } else {
            raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(5)
        }
    }

    val watchedMediaFolders: Flow<List<WatchedMediaFolder>> = context.workshopDataStore.data.map { prefs ->
        DeviceFolderAutoSaveManager.decodeFoldersJson(prefs[keyWatchedMediaFolders])
    }

    val autoSavedMediaKeys: Flow<Set<String>> = context.workshopDataStore.data.map { prefs ->
        prefs[keyAutoSavedMediaKeys] ?: emptySet()
    }

    val prayerUseAutoLocation: Flow<Boolean> = context.workshopDataStore.data.map { prefs ->
        prefs[keyPrayerUseAutoLocation] ?: true
    }

    val prayerManualLocation: Flow<PrayerLocation?> = context.workshopDataStore.data.map { prefs ->
        PrayerLocationSearchService.decodeLocationJson(prefs[keyPrayerManualLocation])
    }

    val prayerLastAutoLocation: Flow<PrayerLocation?> = context.workshopDataStore.data.map { prefs ->
        PrayerLocationSearchService.decodeLocationJson(prefs[keyPrayerLastAutoLocation])
    }

    val prayerIsHanafiAsr: Flow<Boolean> = context.workshopDataStore.data.map { prefs ->
        prefs[keyPrayerIsHanafiAsr] ?: false
    }

    val prayerCalculationMethodId: Flow<String> = context.workshopDataStore.data.map { prefs ->
        prefs[keyPrayerCalculationMethod] ?: "AUTO"
    }

    suspend fun setDisplayName(name: String) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyDisplayName] = name.trim().ifEmpty { "Mehbub" }
        }
    }

    suspend fun setThemeMode(mode: String) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyThemeMode] = mode
        }
    }

    suspend fun setAppLanguage(code: String) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyAppLanguage] = code
        }
    }

    suspend fun setDriveGridView(isGrid: Boolean) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyDriveGridView] = isGrid
        }
    }

    suspend fun setNotesGridView(isGrid: Boolean) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyNotesGridView] = isGrid
        }
    }

    suspend fun markSeeded() {
        context.workshopDataStore.edit { prefs ->
            prefs[keySeeded] = true
        }
    }

    suspend fun saveGoogleAccount(email: String, name: String?) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyGoogleEmail] = email
            if (!name.isNullOrBlank()) {
                prefs[keyGoogleName] = name
                prefs[keyDisplayName] = name
            }
            prefs[keyAutoSyncEnabled] = true
        }
    }

    suspend fun clearGoogleAccount() {
        context.workshopDataStore.edit { prefs ->
            prefs.remove(keyGoogleEmail)
            prefs.remove(keyGoogleName)
            prefs.remove(keyDriveRootFolderId)
            prefs.remove(keyDriveNotesFolderId)
            prefs.remove(keyDriveDriveFolderId)
            prefs.remove(keyDriveScansFolderId)
            prefs.remove(keyDriveManifestFileId)
            prefs.remove(keyLastRestoredEmail)
        }
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyAutoSyncEnabled] = enabled
        }
    }

    suspend fun setLastSyncAt(timestamp: Long) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyLastSyncAt] = timestamp
        }
    }

    suspend fun setDriveRootFolderId(folderId: String) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyDriveRootFolderId] = folderId
        }
    }

    suspend fun setDriveNotesFolderId(folderId: String) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyDriveNotesFolderId] = folderId
        }
    }

    suspend fun setDriveDriveFolderId(folderId: String) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyDriveDriveFolderId] = folderId
        }
    }

    suspend fun setDriveScansFolderId(folderId: String) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyDriveScansFolderId] = folderId
        }
    }

    suspend fun setDriveManifestFileId(fileId: String) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyDriveManifestFileId] = fileId
        }
    }

    suspend fun setLastRestoredEmail(email: String) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyLastRestoredEmail] = email
        }
    }

    suspend fun setMp3WifiOnly(wifiOnly: Boolean) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyMp3WifiOnly] = wifiOnly
        }
    }

    suspend fun setWorldClockIds(ids: List<String>) {
        val cleaned = ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(5)
        if (cleaned.isEmpty()) return
        context.workshopDataStore.edit { prefs ->
            prefs[keyWorldClockIds] = cleaned.joinToString(",")
        }
    }

    suspend fun saveWatchedMediaFolders(folders: List<WatchedMediaFolder>) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyWatchedMediaFolders] = DeviceFolderAutoSaveManager.encodeFoldersJson(folders)
        }
    }

    suspend fun addAutoSavedMediaKeys(newKeys: Set<String>) {
        if (newKeys.isEmpty()) return
        context.workshopDataStore.edit { prefs ->
            val current = prefs[keyAutoSavedMediaKeys] ?: emptySet()
            prefs[keyAutoSavedMediaKeys] = current + newKeys
        }
    }

    suspend fun setPrayerUseAutoLocation(useAuto: Boolean) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyPrayerUseAutoLocation] = useAuto
        }
    }

    suspend fun setPrayerManualLocation(location: PrayerLocation) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyPrayerUseAutoLocation] = false
            prefs[keyPrayerManualLocation] = PrayerLocationSearchService.encodeLocationJson(
                location.copy(isAutoGps = false)
            )
        }
    }

    suspend fun setPrayerLastAutoLocation(location: PrayerLocation) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyPrayerLastAutoLocation] = PrayerLocationSearchService.encodeLocationJson(
                location.copy(isAutoGps = true)
            )
        }
    }

    suspend fun setPrayerIsHanafiAsr(isHanafi: Boolean) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyPrayerIsHanafiAsr] = isHanafi
        }
    }

    suspend fun setPrayerCalculationMethodId(methodId: String) {
        context.workshopDataStore.edit { prefs ->
            prefs[keyPrayerCalculationMethod] = methodId
        }
    }
}
