package com.scriptedgenius.filemanager.core.model

enum class FileOpType(val label: String) {
    COPY("Copying"),
    MOVE("Moving"),
    RENAME("Renaming"),
    DELETE("Deleting"),
    CREATE_FOLDER("Creating folder"),
    ARCHIVE("Zipping"),
    EXTRACT("Extracting")
}

enum class ConflictPolicy {
    AUTO_RENAME,
    OVERWRITE,
    SKIP
}

data class FileOpProgress(
    val jobId: Long,
    val type: FileOpType,
    val title: String,
    val processedItems: Int,
    val totalItems: Int,
    val processedBytes: Long,
    val totalBytes: Long,
    val currentName: String,
    val isRunning: Boolean = true
) {
    val fraction: Float
        get() = when {
            totalBytes > 0L -> (processedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            totalItems > 0 -> (processedItems.toFloat() / totalItems.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
}

sealed interface FileOpEvent {
    data class Success(val message: String, val affectedPaths: List<String> = emptyList()) : FileOpEvent
    data class Partial(val message: String, val succeeded: Int, val failed: Int) : FileOpEvent
    data class Error(val message: String) : FileOpEvent
    data class Cancelled(val message: String) : FileOpEvent
}

data class IndexState(
    val isIndexing: Boolean = false,
    val scannedCount: Int = 0,
    val totalIndexedFiles: Int = 0,
    val lastIndexedAtMs: Long = 0L,
    val lastError: String? = null
)

data class ResolvedAppInfo(
    val packageName: String,
    val label: String
)

data class WorkflowDefaults(
    val pdfPackage: String = "",
    val documentPackage: String = "",
    val emailPackage: String = "",
    val smsPackage: String = ""
)

data class UserPreferencesState(
    val viewMode: ViewMode = ViewMode.LIST,
    val sortOption: SortOption = SortOption.NAME,
    val sortOrder: SortOrder = SortOrder.ASC,
    val showHiddenFiles: Boolean = false,
    val pinnedFolders: List<String> = emptyList(),
    val textPreviewFontSizeSp: Float = 14f,
    val textWrapLines: Boolean = true,
    val workflowDefaults: WorkflowDefaults = WorkflowDefaults()
)
