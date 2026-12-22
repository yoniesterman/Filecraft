package com.scriptedgenius.filemanager.core.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.scriptedgenius.filemanager.core.model.SortOption
import com.scriptedgenius.filemanager.core.model.SortOrder
import com.scriptedgenius.filemanager.core.model.StorageConstants
import com.scriptedgenius.filemanager.core.model.UserPreferencesState
import com.scriptedgenius.filemanager.core.model.ViewMode
import com.scriptedgenius.filemanager.core.model.WorkflowDefaults
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.folioDataStore: DataStore<Preferences> by preferencesDataStore(name = "folio_prefs")

class WorkflowPreferences(private val context: Context) {

    private object Keys {
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val SHOW_HIDDEN = booleanPreferencesKey("show_hidden_files")
        val PINNED_FOLDERS = stringSetPreferencesKey("pinned_folders")
        val PINNED_INITIALIZED = booleanPreferencesKey("pinned_initialized")
        val TEXT_FONT_SIZE = floatPreferencesKey("text_preview_font_size")
        val TEXT_WRAP_LINES = booleanPreferencesKey("text_preview_wrap_lines")

        // Pass 2 explicit app workflow routing defaults
        val PDF_PACKAGE = stringPreferencesKey("workflow_pdf_package")
        val DOCUMENT_PACKAGE = stringPreferencesKey("workflow_document_package")
        val EMAIL_PACKAGE = stringPreferencesKey("workflow_email_package")
        val SMS_PACKAGE = stringPreferencesKey("workflow_sms_package")
    }

    val preferencesFlow: Flow<UserPreferencesState> = context.folioDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            val initialized = prefs[Keys.PINNED_INITIALIZED] ?: false
            val defaultPinned = listOf(
                StorageConstants.DOWNLOADS_DIR,
                StorageConstants.DOCUMENTS_DIR
            )
            val pinned = if (!initialized) {
                defaultPinned
            } else {
                prefs[Keys.PINNED_FOLDERS]?.sorted() ?: emptyList()
            }

            UserPreferencesState(
                viewMode = prefs[Keys.VIEW_MODE]?.let {
                    runCatching { ViewMode.valueOf(it) }.getOrNull()
                } ?: ViewMode.LIST,
                sortOption = prefs[Keys.SORT_OPTION]?.let {
                    runCatching { SortOption.valueOf(it) }.getOrNull()
                } ?: SortOption.NAME,
                sortOrder = prefs[Keys.SORT_ORDER]?.let {
                    runCatching { SortOrder.valueOf(it) }.getOrNull()
                } ?: SortOrder.ASC,
                showHiddenFiles = prefs[Keys.SHOW_HIDDEN] ?: false,
                pinnedFolders = pinned,
                textPreviewFontSizeSp = (prefs[Keys.TEXT_FONT_SIZE] ?: 14f).coerceIn(10f, 24f),
                textWrapLines = prefs[Keys.TEXT_WRAP_LINES] ?: true,
                workflowDefaults = WorkflowDefaults(
                    pdfPackage = prefs[Keys.PDF_PACKAGE] ?: "",
                    documentPackage = prefs[Keys.DOCUMENT_PACKAGE] ?: "",
                    emailPackage = prefs[Keys.EMAIL_PACKAGE] ?: "",
                    smsPackage = prefs[Keys.SMS_PACKAGE] ?: ""
                )
            )
        }

    suspend fun ensureDefaultPinsSeeded() {
        context.folioDataStore.edit { prefs ->
            if (prefs[Keys.PINNED_INITIALIZED] != true) {
                prefs[Keys.PINNED_FOLDERS] = setOf(
                    StorageConstants.DOWNLOADS_DIR,
                    StorageConstants.DOCUMENTS_DIR
                )
                prefs[Keys.PINNED_INITIALIZED] = true
            }
        }
    }

    suspend fun setViewMode(mode: ViewMode) {
        context.folioDataStore.edit { it[Keys.VIEW_MODE] = mode.name }
    }

    suspend fun toggleViewMode() {
        context.folioDataStore.edit { prefs ->
            val current = prefs[Keys.VIEW_MODE]?.let {
                runCatching { ViewMode.valueOf(it) }.getOrNull()
            } ?: ViewMode.LIST
            prefs[Keys.VIEW_MODE] = if (current == ViewMode.LIST) ViewMode.GRID.name else ViewMode.LIST.name
        }
    }

    suspend fun setSort(option: SortOption, order: SortOrder) {
        context.folioDataStore.edit { prefs ->
            prefs[Keys.SORT_OPTION] = option.name
            prefs[Keys.SORT_ORDER] = order.name
        }
    }

    suspend fun setShowHiddenFiles(show: Boolean) {
        context.folioDataStore.edit { it[Keys.SHOW_HIDDEN] = show }
    }

    suspend fun togglePinnedFolder(path: String) {
        context.folioDataStore.edit { prefs ->
            val initialized = prefs[Keys.PINNED_INITIALIZED] ?: false
            val current = if (!initialized) {
                mutableSetOf(StorageConstants.DOWNLOADS_DIR, StorageConstants.DOCUMENTS_DIR)
            } else {
                prefs[Keys.PINNED_FOLDERS]?.toMutableSet() ?: mutableSetOf()
            }
            if (!current.remove(path)) {
                current.add(path)
            }
            prefs[Keys.PINNED_FOLDERS] = current
            prefs[Keys.PINNED_INITIALIZED] = true
        }
    }

    suspend fun setTextPreviewFontSize(sp: Float) {
        context.folioDataStore.edit { it[Keys.TEXT_FONT_SIZE] = sp.coerceIn(10f, 24f) }
    }

    suspend fun setTextWrapLines(wrap: Boolean) {
        context.folioDataStore.edit { it[Keys.TEXT_WRAP_LINES] = wrap }
    }

    suspend fun setPdfPackage(packageName: String) {
        context.folioDataStore.edit { it[Keys.PDF_PACKAGE] = packageName }
    }

    suspend fun setDocumentPackage(packageName: String) {
        context.folioDataStore.edit { it[Keys.DOCUMENT_PACKAGE] = packageName }
    }

    suspend fun setEmailPackage(packageName: String) {
        context.folioDataStore.edit { it[Keys.EMAIL_PACKAGE] = packageName }
    }

    suspend fun setSmsPackage(packageName: String) {
        context.folioDataStore.edit { it[Keys.SMS_PACKAGE] = packageName }
    }
}
