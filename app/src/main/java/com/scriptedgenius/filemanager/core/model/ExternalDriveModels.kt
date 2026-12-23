package com.scriptedgenius.filemanager.core.model

import android.net.Uri
import android.provider.DocumentsContract

enum class ExternalDriveProvider(
    val label: String,
    val accentHex: Long,
    val defaultName: String,
    val helperHint: String
) {
    GOOGLE_DRIVE(
        label = "Google Drive",
        accentHex = 0xFF1A73E8,
        defaultName = "Google Drive",
        helperHint = "Add one or more Google Drive accounts or folders exposed by Android's document picker."
    ),
    DROPBOX(
        label = "Dropbox",
        accentHex = 0xFF0061FF,
        defaultName = "Dropbox",
        helperHint = "Select your Dropbox account or folder when Dropbox provides document tree access."
    ),
    ONEDRIVE(
        label = "OneDrive",
        accentHex = 0xFF0078D4,
        defaultName = "OneDrive",
        helperHint = "Select your OneDrive account or folder when OneDrive provides document tree access."
    ),
    USB_SD(
        label = "USB / SD Card",
        accentHex = 0xFF0F766E,
        defaultName = "External Drive",
        helperHint = "Choose the root folder of a connected SD card or USB OTG flash drive."
    ),
    CLOUD_OTHER(
        label = "Cloud / NAS",
        accentHex = 0xFF6D28D9,
        defaultName = "Cloud Drive",
        helperHint = "Supports Nextcloud, OwnCloud, Box, Proton Drive, WebDAV, SMB, or SFTP document providers."
    ),
    OTHER(
        label = "Other Folder",
        accentHex = 0xFF475569,
        defaultName = "Mounted Folder",
        helperHint = "Attach any folder exposed through Android's Storage Access Framework."
    );

    companion object {
        fun detectFromUri(treeUri: Uri): ExternalDriveProvider {
            val authority = treeUri.authority?.lowercase().orEmpty()
            return when {
                authority.contains("com.google.android.apps.docs") || authority.contains("gdrive") -> GOOGLE_DRIVE
                authority.contains("dropbox") -> DROPBOX
                authority.contains("skydrive") || authority.contains("onedrive") || authority.contains("microsoft") -> ONEDRIVE
                authority == "com.android.externalstorage.documents" -> USB_SD
                authority.contains("nextcloud") ||
                    authority.contains("owncloud") ||
                    authority.contains("box") ||
                    authority.contains("proton") ||
                    authority.contains("pcloud") ||
                    authority.contains("mega") ||
                    authority.contains("webdav") ||
                    authority.contains("smb") ||
                    authority.contains("sftp") ||
                    authority.contains("rclone") ||
                    authority.contains("roundsync") ||
                    authority.contains("materialfiles") -> CLOUD_OTHER
                else -> OTHER
            }
        }
    }
}

data class ExternalDriveEntry(
    val id: String,
    val label: String,
    val provider: ExternalDriveProvider,
    val treeUri: String,
    val authority: String,
    val addedAtMs: Long,
    val canWrite: Boolean = true,
    val isAccessible: Boolean = true
)

data class SafDocumentItem(
    val documentId: String,
    val uri: String,
    val name: String,
    val mimeType: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val flags: Int,
    val extension: String
) {
    val isHidden: Boolean get() = name.startsWith(".")
    val canDelete: Boolean get() = (flags and DocumentsContract.Document.FLAG_SUPPORTS_DELETE) != 0
    val canRename: Boolean get() = (flags and DocumentsContract.Document.FLAG_SUPPORTS_RENAME) != 0
    val canCreateChild: Boolean
        get() = isDirectory && (flags and DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE) != 0

    val isImage: Boolean get() = !isDirectory && (mimeType.startsWith("image/") || extension in StorageConstants.IMAGE_EXTENSIONS)
    val isVideo: Boolean get() = !isDirectory && (mimeType.startsWith("video/") || extension in StorageConstants.VIDEO_EXTENSIONS)
    val isAudio: Boolean get() = !isDirectory && (mimeType.startsWith("audio/") || extension in StorageConstants.AUDIO_EXTENSIONS)
    val isPdf: Boolean get() = !isDirectory && (mimeType == "application/pdf" || extension == "pdf")
    val isApk: Boolean get() = !isDirectory && extension in StorageConstants.APK_EXTENSIONS
    val isArchive: Boolean get() = !isDirectory && extension in StorageConstants.ARCHIVE_EXTENSIONS
    val isMarkdown: Boolean get() = !isDirectory && extension in StorageConstants.MARKDOWN_EXTENSIONS
    val isPlainText: Boolean get() = !isDirectory && (mimeType.startsWith("text/") || extension in StorageConstants.TEXT_EXTENSIONS)
    val isDocument: Boolean get() = !isDirectory && extension in StorageConstants.DOCUMENT_EXTENSIONS
}

data class SafFolderCrumb(
    val documentId: String,
    val label: String
)

sealed interface SafLoadResult {
    data class Success(
        val items: List<SafDocumentItem>,
        val parentDocumentId: String,
        val canCreateChild: Boolean,
        val isWritable: Boolean
    ) : SafLoadResult

    data class AccessRevoked(val message: String) : SafLoadResult
    data class Error(val message: String) : SafLoadResult
}
