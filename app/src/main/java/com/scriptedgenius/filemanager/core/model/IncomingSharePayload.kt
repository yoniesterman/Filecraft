package com.scriptedgenius.filemanager.core.model

import android.net.Uri

data class IncomingShareItem(
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long = -1L
)

data class IncomingSharePayload(
    val items: List<IncomingShareItem> = emptyList(),
    val sharedText: String? = null,
    val sharedSubject: String? = null
) {
    val isEmpty: Boolean get() = items.isEmpty() && sharedText.isNullOrBlank()
    val hasFiles: Boolean get() = items.isNotEmpty()
    val isSingleFile: Boolean get() = items.size == 1 && sharedText.isNullOrBlank()
    val isTextOnly: Boolean get() = items.isEmpty() && !sharedText.isNullOrBlank()

    fun suggestedTextFileName(): String {
        val raw = sharedSubject
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.replace(Regex("[^A-Za-z0-9._ -]"), "_")
            ?.take(60)
            ?.trim('_', ' ')
            .orEmpty()
        return if (raw.isNotBlank()) {
            if (raw.lowercase().endsWith(".txt")) raw else "$raw.txt"
        } else {
            val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US)
                .format(java.util.Date())
            "shared_note_$stamp.txt"
        }
    }
}
