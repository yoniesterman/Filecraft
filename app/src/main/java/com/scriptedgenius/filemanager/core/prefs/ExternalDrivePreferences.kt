package com.scriptedgenius.filemanager.core.prefs

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.scriptedgenius.filemanager.core.model.ExternalDriveEntry
import com.scriptedgenius.filemanager.core.model.ExternalDriveProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private val Context.externalDrivesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "filecraft_external_drives"
)

class ExternalDrivePreferences(private val context: Context) {

    private object Keys {
        val DRIVES_JSON = stringPreferencesKey("external_drives_json")
    }

    val drivesFlow: Flow<List<ExternalDriveEntry>> = context.externalDrivesDataStore.data
        .catch { ex -> if (ex is IOException) emit(emptyPreferences()) else throw ex }
        .map { prefs ->
            val raw = prefs[Keys.DRIVES_JSON].orEmpty()
            decodeDrives(raw).map { entry ->
                val (hasRead, hasWrite) = checkPersistedAccess(entry.treeUri)
                entry.copy(
                    isAccessible = hasRead,
                    canWrite = hasWrite
                )
            }
        }

    suspend fun addDrive(entry: ExternalDriveEntry) {
        context.externalDrivesDataStore.edit { prefs ->
            val current = decodeDrives(prefs[Keys.DRIVES_JSON].orEmpty()).toMutableList()
            val existingIdx = current.indexOfFirst { it.id == entry.id || it.treeUri == entry.treeUri }
            if (existingIdx >= 0) {
                current[existingIdx] = entry
            } else {
                current.add(entry)
            }
            prefs[Keys.DRIVES_JSON] = encodeDrives(current)
        }
    }

    suspend fun updateDriveMetadata(
        id: String,
        label: String,
        provider: ExternalDriveProvider
    ) {
        context.externalDrivesDataStore.edit { prefs ->
            val current = decodeDrives(prefs[Keys.DRIVES_JSON].orEmpty()).map { entry ->
                if (entry.id == id) {
                    entry.copy(label = label.trim().ifBlank { provider.defaultName }, provider = provider)
                } else {
                    entry
                }
            }
            prefs[Keys.DRIVES_JSON] = encodeDrives(current)
        }
    }

    suspend fun reconnectDrive(
        id: String,
        newTreeUri: String,
        newAuthority: String,
        canWrite: Boolean
    ) {
        context.externalDrivesDataStore.edit { prefs ->
            val current = decodeDrives(prefs[Keys.DRIVES_JSON].orEmpty()).map { entry ->
                if (entry.id == id) {
                    entry.copy(
                        treeUri = newTreeUri,
                        authority = newAuthority,
                        canWrite = canWrite,
                        isAccessible = true
                    )
                } else {
                    entry
                }
            }
            prefs[Keys.DRIVES_JSON] = encodeDrives(current)
        }
    }

    suspend fun removeDrive(id: String): ExternalDriveEntry? {
        var removed: ExternalDriveEntry? = null
        context.externalDrivesDataStore.edit { prefs ->
            val current = decodeDrives(prefs[Keys.DRIVES_JSON].orEmpty()).toMutableList()
            val idx = current.indexOfFirst { it.id == id }
            if (idx >= 0) {
                removed = current.removeAt(idx)
                prefs[Keys.DRIVES_JSON] = encodeDrives(current)
            }
        }
        return removed
    }

    private fun checkPersistedAccess(treeUriString: String): Pair<Boolean, Boolean> {
        val target = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return false to false
        val perms = context.contentResolver.persistedUriPermissions
        val match = perms.firstOrNull { it.uri == target } ?: return false to false
        return match.isReadPermission to match.isWritePermission
    }

    private fun encodeDrives(drives: List<ExternalDriveEntry>): String {
        val array = JSONArray()
        drives.forEach { entry ->
            val obj = JSONObject()
                .put("id", entry.id)
                .put("label", entry.label)
                .put("provider", entry.provider.name)
                .put("treeUri", entry.treeUri)
                .put("authority", entry.authority)
                .put("addedAtMs", entry.addedAtMs)
                .put("canWrite", entry.canWrite)
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodeDrives(raw: String): List<ExternalDriveEntry> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val uri = obj.optString("treeUri")
                    if (id.isBlank() || uri.isBlank()) continue
                    val provider = runCatching {
                        ExternalDriveProvider.valueOf(obj.optString("provider"))
                    }.getOrDefault(ExternalDriveProvider.OTHER)
                    add(
                        ExternalDriveEntry(
                            id = id,
                            label = obj.optString("label").ifBlank { provider.defaultName },
                            provider = provider,
                            treeUri = uri,
                            authority = obj.optString("authority"),
                            addedAtMs = obj.optLong("addedAtMs", 0L),
                            canWrite = obj.optBoolean("canWrite", true),
                            isAccessible = true
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        const val PERSISTABLE_RW_FLAGS =
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}
