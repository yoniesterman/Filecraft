package com.scriptedgenius.filemanager.core.cloud

import com.scriptedgenius.filemanager.core.model.ExternalDriveProvider
import com.scriptedgenius.filemanager.core.model.StorageConstants

enum class CloudProvider(
    val displayName: String,
    val redirectPath: String,
    val accentHex: Long,
    val rootFolderId: String,
    val authEndpoint: String,
    val tokenEndpoint: String,
    val scopes: String,
    val secretKeyName: String,
    val description: String
) {
    GOOGLE_DRIVE(
        displayName = "Google Drive",
        redirectPath = "google",
        accentHex = 0xFF3B82F6,
        rootFolderId = "root",
        authEndpoint = "https://accounts.google.com/o/oauth2/v2/auth",
        tokenEndpoint = "https://oauth2.googleapis.com/token",
        scopes = "https://www.googleapis.com/auth/drive https://www.googleapis.com/auth/userinfo.email https://www.googleapis.com/auth/userinfo.profile",
        secretKeyName = "GOOGLE_DRIVE_CLIENT_ID",
        description = "Sign in to browse your full My Drive root folder across one or more Google accounts."
    ),
    DROPBOX(
        displayName = "Dropbox",
        redirectPath = "dropbox",
        accentHex = 0xFF2563EB,
        rootFolderId = "",
        authEndpoint = "https://www.dropbox.com/oauth2/authorize",
        tokenEndpoint = "https://api.dropboxapi.com/oauth2/token",
        scopes = "account_info.read files.metadata.read files.metadata.write files.content.read files.content.write",
        secretKeyName = "DROPBOX_APP_KEY",
        description = "Sign in to browse your entire Dropbox root folder, create folders, rename, download, and delete."
    ),
    ONEDRIVE(
        displayName = "OneDrive",
        redirectPath = "onedrive",
        accentHex = 0xFF0EA5E9,
        rootFolderId = "root",
        authEndpoint = "https://login.microsoftonline.com/common/oauth2/v2.0/authorize",
        tokenEndpoint = "https://login.microsoftonline.com/common/oauth2/v2.0/token",
        scopes = "Files.ReadWrite offline_access User.Read",
        secretKeyName = "ONEDRIVE_CLIENT_ID",
        description = "Sign in with a personal or work Microsoft account to browse your OneDrive root directly."
    );

    val redirectUri: String
        get() = "com.scriptedgenius.filemanager://oauth/$redirectPath"

    fun toExternalProvider(): ExternalDriveProvider = when (this) {
        GOOGLE_DRIVE -> ExternalDriveProvider.GOOGLE_DRIVE
        DROPBOX -> ExternalDriveProvider.DROPBOX
        ONEDRIVE -> ExternalDriveProvider.ONEDRIVE
    }

    companion object {
        fun fromRedirectPath(pathSegment: String?): CloudProvider? {
            val clean = pathSegment?.trim('/')?.lowercase().orEmpty()
            return entries.firstOrNull { it.redirectPath == clean }
        }

        fun fromExternalProvider(provider: ExternalDriveProvider): CloudProvider? = when (provider) {
            ExternalDriveProvider.GOOGLE_DRIVE -> GOOGLE_DRIVE
            ExternalDriveProvider.DROPBOX -> DROPBOX
            ExternalDriveProvider.ONEDRIVE -> ONEDRIVE
            else -> null
        }
    }
}

enum class CloudAuthMode {
    OAUTH_PKCE,
    DEVICE_ACCOUNT
}

data class CloudAccount(
    val id: String,
    val provider: CloudProvider,
    val label: String,
    val email: String = "",
    val displayName: String = "",
    val accessToken: String = "",
    val refreshToken: String = "",
    val expiresAtMs: Long = 0L,
    val addedAtMs: Long = System.currentTimeMillis(),
    val needsReauth: Boolean = false,
    val authMode: CloudAuthMode = CloudAuthMode.OAUTH_PKCE
) {
    val isTokenExpired: Boolean
        get() = expiresAtMs > 0L && System.currentTimeMillis() >= (expiresAtMs - 60_000L)

    val subtitle: String
        get() = email.ifBlank { displayName.ifBlank { provider.displayName } }
}

data class CloudFileItem(
    val id: String,
    val name: String,
    val path: String,
    val parentId: String,
    val mimeType: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val extension: String,
    val webUrl: String = "",
    val isGoogleWorkspaceDoc: Boolean = false,
    val exportMimeType: String = "",
    val exportExtension: String = ""
) {
    val isHidden: Boolean get() = name.startsWith(".")
    val isImage: Boolean get() = !isDirectory && (mimeType.startsWith("image/") || extension in StorageConstants.IMAGE_EXTENSIONS)
    val isVideo: Boolean get() = !isDirectory && (mimeType.startsWith("video/") || extension in StorageConstants.VIDEO_EXTENSIONS)
    val isAudio: Boolean get() = !isDirectory && (mimeType.startsWith("audio/") || extension in StorageConstants.AUDIO_EXTENSIONS)
    val isPdf: Boolean get() = !isDirectory && (mimeType == "application/pdf" || extension == "pdf")
    val isArchive: Boolean get() = !isDirectory && extension in StorageConstants.ARCHIVE_EXTENSIONS
    val isApk: Boolean get() = !isDirectory && extension in StorageConstants.APK_EXTENSIONS
    val isDocument: Boolean get() = !isDirectory && (isGoogleWorkspaceDoc || extension in StorageConstants.DOCUMENT_EXTENSIONS)
}

data class CloudFolderCrumb(
    val id: String,
    val label: String
)

sealed interface CloudListResult {
    data class Success(
        val items: List<CloudFileItem>,
        val folderId: String,
        val accountUpdated: CloudAccount? = null
    ) : CloudListResult

    data class AuthExpired(val message: String) : CloudListResult
    data class NotConfigured(val message: String) : CloudListResult
    data class Error(val message: String) : CloudListResult
}

data class PendingOAuthSession(
    val provider: CloudProvider,
    val state: String,
    val codeVerifier: String,
    val requestedLabel: String,
    val createdAtMs: Long,
    val reconnectAccountId: String? = null
)

sealed interface CloudAuthResult {
    data class Success(val account: CloudAccount, val isReconnect: Boolean) : CloudAuthResult
    data class Error(val message: String) : CloudAuthResult
}
