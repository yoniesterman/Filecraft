package com.scriptedgenius.filemanager.core.util

import android.webkit.MimeTypeMap
import java.io.File
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val sizeDf = DecimalFormat("#,##0.#")
    private val dateShortFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    private val dateTimeFormat = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        val tb = gb * 1024.0
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < mb -> "${sizeDf.format(bytes / kb)} KB"
            bytes < gb -> "${sizeDf.format(bytes / mb)} MB"
            bytes < tb -> "${sizeDf.format(bytes / gb)} GB"
            else -> "${sizeDf.format(bytes / tb)} TB"
        }
    }

    fun formatRelativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (timestampMs <= 0L) return "Unknown"
        val diff = abs(nowMs - timestampMs)
        val minute = 60_000L
        val hour = 60 * minute
        val day = 24 * hour
        return when {
            diff < minute -> "Just now"
            diff < hour -> "${diff / minute}m ago"
            diff < day -> "${diff / hour}h ago"
            diff < 2 * day -> "Yesterday"
            diff < 7 * day -> "${diff / day}d ago"
            else -> dateShortFormat.format(Date(timestampMs))
        }
    }

    fun formatDateTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return "Unknown"
        return dateTimeFormat.format(Date(timestampMs))
    }

    fun folderDisplayName(path: String, internalRoot: String): String {
        return when {
            path == internalRoot -> "Internal Storage"
            else -> File(path).name.ifBlank { path }
        }
    }

    fun isValidFileName(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed == "." || trimmed == "..") return false
        val invalidChars = charArrayOf('/', '\\', ':', '*', '?', '"', '<', '>', '|', '\u0000')
        return invalidChars.none { trimmed.contains(it) }
    }

    fun buildDuplicateKey(name: String, sizeBytes: Long): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        val base = if (ext.isNotEmpty()) name.substringBeforeLast('.') else name
        // Strip common duplicate suffixes like " (1)", " (2)", " - copy", "_copy"
        val normalized = base
            .lowercase()
            .replace(Regex("""\s*\(\d+\)\s*$"""), "")
            .replace(Regex("""[\s_-]*copy(\s*\d+)?\s*$"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return "$sizeBytes|$normalized|$ext"
    }

    fun buildFtsPrefixQuery(rawQuery: String): String {
        val tokens = rawQuery
            .trim()
            .replace(Regex("""[^\p{L}\p{N}_.\-\s]"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() }
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(" ") { token ->
            val escaped = token.replace("\"", "")
            "${escaped}*"
        }
    }
}

object MimeHelper {
    private val customMimeMap = mapOf(
        "md" to "text/markdown",
        "markdown" to "text/markdown",
        "mdown" to "text/markdown",
        "txt" to "text/plain",
        "log" to "text/plain",
        "csv" to "text/csv",
        "json" to "application/json",
        "xml" to "application/xml",
        "kt" to "text/plain",
        "java" to "text/plain",
        "py" to "text/plain",
        "js" to "text/javascript",
        "ts" to "text/plain",
        "yaml" to "text/plain",
        "yml" to "text/plain",
        "ini" to "text/plain",
        "conf" to "text/plain",
        "sh" to "text/plain",
        "sql" to "text/plain",
        "pdf" to "application/pdf",
        "doc" to "application/msword",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "rtf" to "application/rtf",
        "xls" to "application/vnd.ms-excel",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "ppt" to "application/vnd.ms-powerpoint",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "apk" to "application/vnd.android.package-archive",
        "zip" to "application/zip",
        "7z" to "application/x-7z-compressed",
        "tar" to "application/x-tar",
        "gz" to "application/gzip",
        "webp" to "image/webp",
        "heic" to "image/heic",
        "heif" to "image/heif",
        "avif" to "image/avif",
        "opus" to "audio/opus",
        "flac" to "audio/flac",
        "mkv" to "video/x-matroska"
    )

    fun detectMimeType(fileName: String, extension: String = fileName.substringAfterLast('.', "").lowercase()): String {
        if (extension.isBlank()) return "application/octet-stream"
        customMimeMap[extension]?.let { return it }
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: "application/octet-stream"
    }

    fun resolveCommonMimeType(mimeTypes: List<String>): String {
        if (mimeTypes.isEmpty()) return "*/*"
        val unique = mimeTypes.distinct()
        if (unique.size == 1) return unique.first()
        val prefixes = unique.map { it.substringBefore('/') }.distinct()
        return if (prefixes.size == 1) "${prefixes.first()}/*" else "*/*"
    }
}
