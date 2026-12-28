package com.scriptedgenius.filemanager.core.model

import android.os.Environment
import com.scriptedgenius.filemanager.core.db.FileIndexEntity
import com.scriptedgenius.filemanager.core.util.MimeHelper
import java.io.File

object StorageConstants {
    val INTERNAL_ROOT: String
        get() = Environment.getExternalStorageDirectory().absolutePath.ifBlank { "/storage/emulated/0" }

    val DOWNLOADS_DIR: String
        get() = "$INTERNAL_ROOT/Download"

    val DOCUMENTS_DIR: String
        get() = "$INTERNAL_ROOT/Documents"

    val PICTURES_DIR: String
        get() = "$INTERNAL_ROOT/Pictures"

    fun isInDownloadsPath(path: String, downloadsRoot: String = DOWNLOADS_DIR): Boolean {
        val normPath = path.trimEnd('/')
        val normDl = downloadsRoot.trimEnd('/')
        return normPath.equals(normDl, ignoreCase = true) ||
            normPath.startsWith("$normDl/", ignoreCase = true)
    }

    val ANDROID_DATA_DIR: String
        get() = "$INTERNAL_ROOT/Android/data"

    val ANDROID_OBB_DIR: String
        get() = "$INTERNAL_ROOT/Android/obb"

    fun isRestrictedPath(path: String): Boolean {
        val normalized = path.trimEnd('/')
        val data = ANDROID_DATA_DIR.trimEnd('/')
        val obb = ANDROID_OBB_DIR.trimEnd('/')
        return normalized.equals(data, ignoreCase = true) ||
            normalized.startsWith("$data/", ignoreCase = true) ||
            normalized.equals(obb, ignoreCase = true) ||
            normalized.startsWith("$obb/", ignoreCase = true)
    }

    const val LARGE_FILE_THRESHOLD_BYTES: Long = 50L * 1024L * 1024L // 50 MB
    const val WEEK_MS: Long = 7L * 24L * 60L * 60L * 1000L
    const val MONTH_MS: Long = 30L * 24L * 60L * 60L * 1000L

    val DOCUMENT_EXTENSIONS = setOf("pdf", "doc", "docx", "txt", "md", "rtf", "csv", "xlsx", "xls", "ppt", "pptx")
    val WORD_DOCUMENT_EXTENSIONS = setOf("doc", "docx", "txt", "md", "rtf")
    val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif")
    val AUDIO_EXTENSIONS = setOf("mp3", "wav", "m4a", "flac", "ogg", "aac", "opus", "wma")
    val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v")
    val APK_EXTENSIONS = setOf("apk", "apks", "xapk")
    val ARCHIVE_EXTENSIONS = setOf("zip", "tar", "gz", "7z", "rar")
    val MARKDOWN_EXTENSIONS = setOf("md", "markdown", "mdown")
    val TEXT_EXTENSIONS = setOf(
        "txt", "log", "json", "xml", "csv", "ini", "conf", "cfg", "properties",
        "yaml", "yml", "kt", "java", "py", "js", "ts", "html", "htm", "css",
        "sh", "bat", "gradle", "kts", "sql", "c", "cpp", "h", "rs", "go", "rtf"
    )
}

data class FileItem(
    val path: String,
    val name: String,
    val parentPath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val extension: String,
    val mimeType: String,
    val isHidden: Boolean = name.startsWith("."),
    val childCount: Int? = null,
    val duplicateGroupTag: String? = null
) {
    val isImage: Boolean get() = !isDirectory && extension in StorageConstants.IMAGE_EXTENSIONS
    val isVideo: Boolean get() = !isDirectory && extension in StorageConstants.VIDEO_EXTENSIONS
    val isAudio: Boolean get() = !isDirectory && extension in StorageConstants.AUDIO_EXTENSIONS
    val isPdf: Boolean get() = !isDirectory && extension == "pdf"
    val isApk: Boolean get() = !isDirectory && extension in StorageConstants.APK_EXTENSIONS
    val isArchive: Boolean get() = !isDirectory && extension in StorageConstants.ARCHIVE_EXTENSIONS
    val isZip: Boolean get() = !isDirectory && extension == "zip"
    val isMarkdown: Boolean get() = !isDirectory && extension in StorageConstants.MARKDOWN_EXTENSIONS
    val isPlainText: Boolean get() = !isDirectory && extension in StorageConstants.TEXT_EXTENSIONS
    val isDocument: Boolean get() = !isDirectory && extension in StorageConstants.DOCUMENT_EXTENSIONS
    val isWordDocument: Boolean get() = !isDirectory && extension in StorageConstants.WORD_DOCUMENT_EXTENSIONS
    val isInDownloads: Boolean
        get() = StorageConstants.isInDownloadsPath(path)

    fun toFile(): File = File(path)

    companion object {
        fun fromFile(file: File): FileItem {
            val isDir = file.isDirectory
            val name = file.name.ifEmpty { file.absolutePath }
            val ext = if (isDir) "" else name.substringAfterLast('.', "").lowercase()
            val mime = if (isDir) "resource/folder" else MimeHelper.detectMimeType(name, ext)
            val count = if (isDir) {
                try {
                    file.list()?.size
                } catch (_: SecurityException) {
                    null
                }
            } else null

            return FileItem(
                path = file.absolutePath,
                name = name,
                parentPath = file.parent ?: StorageConstants.INTERNAL_ROOT,
                isDirectory = isDir,
                sizeBytes = if (isDir) 0L else runCatching { file.length() }.getOrDefault(0L),
                lastModifiedMs = runCatching { file.lastModified() }.getOrDefault(0L),
                extension = ext,
                mimeType = mime,
                isHidden = name.startsWith("."),
                childCount = count
            )
        }

        fun fromEntity(entity: FileIndexEntity): FileItem = FileItem(
            path = entity.path,
            name = entity.name,
            parentPath = entity.parentPath,
            isDirectory = entity.isDirectory,
            sizeBytes = entity.sizeBytes,
            lastModifiedMs = entity.lastModified,
            extension = entity.extension,
            mimeType = entity.mimeType,
            isHidden = entity.name.startsWith(".")
        )
    }
}

data class CategoryStat(
    val category: FileCategory,
    val count: Int = 0,
    val totalBytes: Long = 0L
)

data class RecommendationStat(
    val kind: RecommendationKind,
    val count: Int = 0,
    val reclaimableBytes: Long = 0L
)

data class StorageOverview(
    val totalBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val freeBytes: Long = 0L
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

enum class FileCategory(val label: String) {
    DOWNLOADS("Downloads"),
    DOCUMENTS("Documents"),
    IMAGES("Images"),
    AUDIO("Audio"),
    VIDEO("Video"),
    APKS("APKs"),
    INTERNAL_STORAGE("Internal")
}

enum class SmartFilter(val label: String) {
    THIS_WEEK("This Week"),
    MOST_RECENT("Most Recent"),
    JUST_DOWNLOADED("Just Downloaded"),
    DOCUMENTS("Documents"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    APKS("APKs"),
    LARGE_FILES("Large (>50 MB)")
}

enum class RecommendationKind(val title: String, val subtitle: String) {
    LARGE_FILES("Large Files", "Files larger than 50 MB"),
    OLD_DOWNLOADS("Old Downloads", "In Download/ over 30 days"),
    UNUSED_APKS("Installer APKs", "APK packages in storage"),
    DUPLICATES("Potential Duplicates", "Same size & matching name")
}

enum class SortOption(val label: String) {
    NAME("Name"),
    DATE("Date"),
    SIZE("Size"),
    TYPE("Type")
}

enum class SearchSortOption(val label: String) {
    RELEVANCE("Relevance"),
    DATE("Date"),
    SIZE("Size"),
    TYPE("Type"),
    NAME("Name")
}

enum class SortOrder {
    ASC, DESC
}

fun buildFileItemComparator(sortOption: SortOption, sortOrder: SortOrder): Comparator<FileItem> {
    val base = when (sortOption) {
        SortOption.NAME -> compareBy<FileItem> { it.name.lowercase() }
        SortOption.DATE -> compareBy<FileItem> { it.lastModifiedMs }.thenBy { it.name.lowercase() }
        SortOption.SIZE -> compareBy<FileItem> { it.sizeBytes }.thenBy { it.name.lowercase() }
        SortOption.TYPE -> compareBy<FileItem> { it.extension.lowercase() }.thenBy { it.name.lowercase() }
    }
    val ordered = if (sortOrder == SortOrder.ASC) base else base.reversed()
    return compareByDescending<FileItem> { it.isDirectory }.then(ordered)
}

fun sortFileItems(
    items: List<FileItem>,
    sortOption: SortOption,
    sortOrder: SortOrder
): List<FileItem> = items.sortedWith(buildFileItemComparator(sortOption, sortOrder))

enum class ViewMode {
    LIST, GRID
}

enum class ClipboardMode {
    COPY, MOVE
}

data class ClipboardState(
    val paths: List<String> = emptyList(),
    val mode: ClipboardMode = ClipboardMode.COPY
) {
    val isEmpty: Boolean get() = paths.isEmpty()
    val count: Int get() = paths.size
}
