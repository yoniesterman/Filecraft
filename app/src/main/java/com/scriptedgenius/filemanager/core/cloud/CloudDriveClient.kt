package com.scriptedgenius.filemanager.core.cloud

import android.net.Uri
import com.scriptedgenius.filemanager.core.model.StorageConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

/**
 * Direct HTTPS REST API client for browsing and managing root folders on
 * Google Drive (v3), Dropbox (API v2), and OneDrive (Microsoft Graph v1.0).
 */
class CloudDriveClient(
    private val oauthManager: CloudOAuthManager
) {
    suspend fun listChildren(
        account: CloudAccount,
        folderId: String,
        showHidden: Boolean
    ): CloudListResult = withContext(Dispatchers.IO) {
        if (account.authMode != CloudAuthMode.DEVICE_ACCOUNT && !oauthManager.isProviderConfigured(account.provider)) {
            return@withContext CloudListResult.NotConfigured(oauthManager.missingConfigMessage(account.provider))
        }
        val effectiveFolder = folderId.ifEmpty { account.provider.rootFolderId }
        val result = executeWithAutoRefresh(account) { active ->
            when (active.provider) {
                CloudProvider.GOOGLE_DRIVE -> listGoogleDrive(active.accessToken, effectiveFolder, showHidden)
                CloudProvider.DROPBOX -> listDropbox(active.accessToken, effectiveFolder, showHidden)
                CloudProvider.ONEDRIVE -> listOneDrive(active.accessToken, effectiveFolder, showHidden)
            }
        }
        result.fold(
            onSuccess = { (items, updatedAccount) ->
                val sorted = items.sortedWith(
                    compareByDescending<CloudFileItem> { it.isDirectory }
                        .thenBy { it.name.lowercase() }
                )
                CloudListResult.Success(
                    items = sorted,
                    folderId = effectiveFolder,
                    accountUpdated = updatedAccount.takeIf { it != account }
                )
            },
            onFailure = { err ->
                if (err is CloudOAuthManager.AuthRequiredException) {
                    CloudListResult.AuthExpired(err.message ?: "Session expired. Please sign in again.")
                } else {
                    CloudListResult.Error(err.message ?: "Could not load folder contents.")
                }
            }
        )
    }

    suspend fun createFolder(
        account: CloudAccount,
        parentId: String,
        folderName: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanName = sanitizeName(folderName)
        if (cleanName.isBlank()) return@withContext Result.failure(IllegalArgumentException("Enter a valid folder name."))
        executeWithAutoRefresh(account) { active ->
            when (active.provider) {
                CloudProvider.GOOGLE_DRIVE -> {
                    val body = JSONObject()
                        .put("name", cleanName)
                        .put("mimeType", GOOGLE_FOLDER_MIME)
                        .put("parents", JSONArray().put(parentId.ifBlank { "root" }))
                    sendJsonRequest(
                        urlString = "https://www.googleapis.com/drive/v3/files",
                        method = "POST",
                        accessToken = active.accessToken,
                        body = body.toString()
                    )
                }
                CloudProvider.DROPBOX -> {
                    val targetPath = joinDropboxPath(parentId, cleanName)
                    val body = JSONObject().put("path", targetPath).put("autorename", true)
                    sendJsonRequest(
                        urlString = "https://api.dropboxapi.com/2/files/create_folder_v2",
                        method = "POST",
                        accessToken = active.accessToken,
                        body = body.toString()
                    )
                }
                CloudProvider.ONEDRIVE -> {
                    val endpoint = if (parentId.isBlank() || parentId == "root") {
                        "https://graph.microsoft.com/v1.0/me/drive/root/children"
                    } else {
                        "https://graph.microsoft.com/v1.0/me/drive/items/${Uri.encode(parentId)}/children"
                    }
                    val body = JSONObject()
                        .put("name", cleanName)
                        .put("folder", JSONObject())
                        .put("@microsoft.graph.conflictBehavior", "rename")
                    sendJsonRequest(
                        urlString = endpoint,
                        method = "POST",
                        accessToken = active.accessToken,
                        body = body.toString()
                    )
                }
            }
            Unit
        }.map { Unit }
    }

    suspend fun renameItem(
        account: CloudAccount,
        item: CloudFileItem,
        newName: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanName = sanitizeName(newName)
        if (cleanName.isBlank()) return@withContext Result.failure(IllegalArgumentException("Enter a valid name."))
        executeWithAutoRefresh(account) { active ->
            when (active.provider) {
                CloudProvider.GOOGLE_DRIVE -> {
                    val body = JSONObject().put("name", cleanName)
                    sendJsonRequest(
                        urlString = "https://www.googleapis.com/drive/v3/files/${Uri.encode(item.id)}",
                        method = "PATCH",
                        accessToken = active.accessToken,
                        body = body.toString()
                    )
                }
                CloudProvider.DROPBOX -> {
                    val parentDir = item.path.substringBeforeLast('/', missingDelimiterValue = "")
                    val toPath = joinDropboxPath(parentDir, cleanName)
                    val body = JSONObject()
                        .put("from_path", item.path)
                        .put("to_path", toPath)
                        .put("autorename", true)
                    sendJsonRequest(
                        urlString = "https://api.dropboxapi.com/2/files/move_v2",
                        method = "POST",
                        accessToken = active.accessToken,
                        body = body.toString()
                    )
                }
                CloudProvider.ONEDRIVE -> {
                    val body = JSONObject().put("name", cleanName)
                    sendJsonRequest(
                        urlString = "https://graph.microsoft.com/v1.0/me/drive/items/${Uri.encode(item.id)}",
                        method = "PATCH",
                        accessToken = active.accessToken,
                        body = body.toString()
                    )
                }
            }
            Unit
        }.map { Unit }
    }

    suspend fun deleteItem(
        account: CloudAccount,
        item: CloudFileItem
    ): Result<Unit> = withContext(Dispatchers.IO) {
        executeWithAutoRefresh(account) { active ->
            when (active.provider) {
                CloudProvider.GOOGLE_DRIVE -> {
                    // Move to Google Drive Trash instead of permanent obliteration
                    val body = JSONObject().put("trashed", true)
                    sendJsonRequest(
                        urlString = "https://www.googleapis.com/drive/v3/files/${Uri.encode(item.id)}",
                        method = "PATCH",
                        accessToken = active.accessToken,
                        body = body.toString()
                    )
                }
                CloudProvider.DROPBOX -> {
                    val body = JSONObject().put("path", item.path)
                    sendJsonRequest(
                        urlString = "https://api.dropboxapi.com/2/files/delete_v2",
                        method = "POST",
                        accessToken = active.accessToken,
                        body = body.toString()
                    )
                }
                CloudProvider.ONEDRIVE -> {
                    val conn = openAllowedHttps("https://graph.microsoft.com/v1.0/me/drive/items/${Uri.encode(item.id)}", "DELETE")
                    conn.setRequestProperty("Authorization", "Bearer ${active.accessToken}")
                    val code = conn.responseCode
                    conn.disconnect()
                    checkHttpSuccess(code, "Could not delete item.")
                }
            }
            Unit
        }.map { Unit }
    }

    suspend fun downloadToDownloads(
        account: CloudAccount,
        item: CloudFileItem
    ): Result<File> = withContext(Dispatchers.IO) {
        if (item.isDirectory) {
            return@withContext Result.failure(IllegalArgumentException("Folders cannot be downloaded directly."))
        }
        val baseFileName = sanitizeFileName(
            if (item.isGoogleWorkspaceDoc && item.exportExtension.isNotBlank() && !item.name.endsWith(".${item.exportExtension}", true)) {
                "${item.name}.${item.exportExtension}"
            } else {
                item.name
            }
        )
        val downloadsDir = File(StorageConstants.DOWNLOADS_DIR).apply { mkdirs() }
        val finalFile = uniqueDestinationFile(downloadsDir, baseFileName)
        val tempFile = File(downloadsDir, "${finalFile.name}.tmp")

        val downloadResult = executeWithAutoRefresh(account) { active ->
            when (active.provider) {
                CloudProvider.GOOGLE_DRIVE -> {
                    val url = if (item.isGoogleWorkspaceDoc && item.exportMimeType.isNotBlank()) {
                        "https://www.googleapis.com/drive/v3/files/${Uri.encode(item.id)}/export?mimeType=${Uri.encode(item.exportMimeType)}"
                    } else {
                        "https://www.googleapis.com/drive/v3/files/${Uri.encode(item.id)}?alt=media"
                    }
                    streamDownload(url, "GET", active.accessToken, emptyMap(), tempFile)
                }
                CloudProvider.DROPBOX -> {
                    val apiArg = JSONObject().put("path", item.path).toString()
                    streamDownload(
                        urlString = "https://content.dropboxapi.com/2/files/download",
                        method = "POST",
                        accessToken = active.accessToken,
                        extraHeaders = mapOf("Dropbox-API-Arg" to apiArg),
                        destTemp = tempFile
                    )
                }
                CloudProvider.ONEDRIVE -> {
                    streamDownload(
                        urlString = "https://graph.microsoft.com/v1.0/me/drive/items/${Uri.encode(item.id)}/content",
                        method = "GET",
                        accessToken = active.accessToken,
                        extraHeaders = emptyMap(),
                        destTemp = tempFile
                    )
                }
            }
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = false)
                tempFile.delete()
            }
            finalFile
        }

        if (downloadResult.isFailure && tempFile.exists()) {
            tempFile.delete()
        }
        downloadResult.map { it.first }
    }

    private suspend fun <T> executeWithAutoRefresh(
        account: CloudAccount,
        block: (CloudAccount) -> T
    ): Result<Pair<T, CloudAccount>> {
        var active = oauthManager.refreshTokenIfNeeded(account).getOrElse { return Result.failure(it) }
        return try {
            Result.success(block(active) to active)
        } catch (authEx: UnauthorizedException) {
            active = oauthManager.refreshTokenIfNeeded(active, force = true)
                .getOrElse { return Result.failure(it) }
            try {
                Result.success(block(active) to active)
            } catch (retryEx: Exception) {
                if (retryEx is UnauthorizedException) {
                    Result.failure(CloudOAuthManager.AuthRequiredException("${account.label} session expired. Please sign in again."))
                } else {
                    Result.failure(retryEx)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun listGoogleDrive(accessToken: String, folderId: String, showHidden: Boolean): List<CloudFileItem> {
        val items = mutableListOf<CloudFileItem>()
        var pageToken: String? = null
        val escapedParent = folderId.replace("'", "\\'")
        val query = "'$escapedParent' in parents and trashed = false"
        var pages = 0

        do {
            val uriBuilder = Uri.parse("https://www.googleapis.com/drive/v3/files").buildUpon()
                .appendQueryParameter("q", query)
                .appendQueryParameter("pageSize", "100")
                .appendQueryParameter("orderBy", "folder,name_natural")
                .appendQueryParameter("fields", "nextPageToken,files(id,name,mimeType,size,modifiedTime,webViewLink,parents)")
                .appendQueryParameter("supportsAllDrives", "true")
                .appendQueryParameter("includeItemsFromAllDrives", "true")
            if (!pageToken.isNullOrBlank()) {
                uriBuilder.appendQueryParameter("pageToken", pageToken)
            }

            val json = sendJsonRequest(uriBuilder.build().toString(), "GET", accessToken, null)
            val files = json.optJSONArray("files") ?: JSONArray()
            for (i in 0 until files.length()) {
                val obj = files.optJSONObject(i) ?: continue
                val name = obj.optString("name").ifBlank { continue }
                if (!showHidden && name.startsWith(".")) continue
                val mime = obj.optString("mimeType")
                val isDir = mime == GOOGLE_FOLDER_MIME
                val (isWorkspace, exportMime, exportExt) = googleExportInfo(mime)
                val ext = if (isDir) "" else name.substringAfterLast('.', "").lowercase()
                val modifiedMs = parseIsoTimestamp(obj.optString("modifiedTime"))
                items.add(
                    CloudFileItem(
                        id = obj.getString("id"),
                        name = name,
                        path = obj.getString("id"),
                        parentId = folderId,
                        mimeType = mime,
                        isDirectory = isDir,
                        sizeBytes = obj.optString("size").toLongOrNull() ?: 0L,
                        lastModifiedMs = modifiedMs,
                        extension = ext,
                        webUrl = obj.optString("webViewLink"),
                        isGoogleWorkspaceDoc = isWorkspace,
                        exportMimeType = exportMime,
                        exportExtension = exportExt
                    )
                )
            }
            pageToken = json.optString("nextPageToken").takeIf { it.isNotBlank() }
            pages++
        } while (pageToken != null && pages < 10)
        return items
    }

    private fun listDropbox(accessToken: String, folderPath: String, showHidden: Boolean): List<CloudFileItem> {
        val items = mutableListOf<CloudFileItem>()
        val normalizedPath = if (folderPath == "/" || folderPath == "root") "" else folderPath
        var json = sendJsonRequest(
            urlString = "https://api.dropboxapi.com/2/files/list_folder",
            method = "POST",
            accessToken = accessToken,
            body = JSONObject()
                .put("path", normalizedPath)
                .put("recursive", false)
                .put("include_deleted", false)
                .put("limit", 200)
                .toString()
        )
        var pages = 0
        while (pages < 10) {
            val entries = json.optJSONArray("entries") ?: JSONArray()
            for (i in 0 until entries.length()) {
                val obj = entries.optJSONObject(i) ?: continue
                val tag = obj.optString(".tag")
                if (tag != "file" && tag != "folder") continue
                val name = obj.optString("name").ifBlank { continue }
                if (!showHidden && name.startsWith(".")) continue
                val isDir = tag == "folder"
                val pathLower = obj.optString("path_display").ifBlank { obj.optString("path_lower") }
                val ext = if (isDir) "" else name.substringAfterLast('.', "").lowercase()
                items.add(
                    CloudFileItem(
                        id = obj.optString("id").ifBlank { pathLower },
                        name = name,
                        path = pathLower,
                        parentId = normalizedPath,
                        mimeType = if (isDir) "inode/directory" else guessMimeFromExtension(ext),
                        isDirectory = isDir,
                        sizeBytes = if (isDir) 0L else obj.optLong("size", 0L),
                        lastModifiedMs = parseIsoTimestamp(obj.optString("client_modified").ifBlank { obj.optString("server_modified") }),
                        extension = ext
                    )
                )
            }
            val hasMore = json.optBoolean("has_more", false)
            val cursor = json.optString("cursor")
            if (!hasMore || cursor.isBlank()) break
            json = sendJsonRequest(
                urlString = "https://api.dropboxapi.com/2/files/list_folder/continue",
                method = "POST",
                accessToken = accessToken,
                body = JSONObject().put("cursor", cursor).toString()
            )
            pages++
        }
        return items
    }

    private fun listOneDrive(accessToken: String, folderId: String, showHidden: Boolean): List<CloudFileItem> {
        val items = mutableListOf<CloudFileItem>()
        var nextUrl: String? = if (folderId.isBlank() || folderId == "root") {
            "https://graph.microsoft.com/v1.0/me/drive/root/children?\$top=150&\$select=id,name,size,lastModifiedDateTime,folder,file,webUrl"
        } else {
            "https://graph.microsoft.com/v1.0/me/drive/items/${Uri.encode(folderId)}/children?\$top=150&\$select=id,name,size,lastModifiedDateTime,folder,file,webUrl"
        }
        var pages = 0
        while (nextUrl != null && pages < 10) {
            val json = sendJsonRequest(nextUrl, "GET", accessToken, null)
            val values = json.optJSONArray("value") ?: JSONArray()
            for (i in 0 until values.length()) {
                val obj = values.optJSONObject(i) ?: continue
                val name = obj.optString("name").ifBlank { continue }
                if (!showHidden && name.startsWith(".")) continue
                val isDir = obj.has("folder") && !obj.isNull("folder")
                val fileObj = obj.optJSONObject("file")
                val mime = if (isDir) "inode/directory" else fileObj?.optString("mimeType").orEmpty()
                val ext = if (isDir) "" else name.substringAfterLast('.', "").lowercase()
                items.add(
                    CloudFileItem(
                        id = obj.getString("id"),
                        name = name,
                        path = obj.getString("id"),
                        parentId = folderId,
                        mimeType = mime.ifBlank { guessMimeFromExtension(ext) },
                        isDirectory = isDir,
                        sizeBytes = obj.optLong("size", 0L),
                        lastModifiedMs = parseIsoTimestamp(obj.optString("lastModifiedDateTime")),
                        extension = ext,
                        webUrl = obj.optString("webUrl")
                    )
                )
            }
            nextUrl = json.optString("@odata.nextLink").takeIf { it.isNotBlank() && isAllowedHost(it) }
            pages++
        }
        return items
    }

    private fun sendJsonRequest(
        urlString: String,
        method: String,
        accessToken: String,
        body: String?
    ): JSONObject {
        val conn = openAllowedHttps(urlString, method)
        conn.setRequestProperty("Authorization", "Bearer $accessToken")
        conn.setRequestProperty("Accept", "application/json")
        if (body != null) {
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            conn.doOutput = true
            conn.outputStream.use { out -> out.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } }.orEmpty()
        conn.disconnect()
        checkHttpSuccess(code, extractApiError(text))
        return if (text.isBlank()) JSONObject() else JSONObject(text)
    }

    private fun streamDownload(
        urlString: String,
        method: String,
        accessToken: String,
        extraHeaders: Map<String, String>,
        destTemp: File
    ) {
        var currentUrl = urlString
        var currentMethod = method
        var sendAuth = true
        var redirects = 0

        while (redirects < 5) {
            val conn = openAllowedHttps(currentUrl, currentMethod)
            if (sendAuth) {
                conn.setRequestProperty("Authorization", "Bearer $accessToken")
            }
            extraHeaders.forEach { (k, v) -> if (sendAuth) conn.setRequestProperty(k, v) }
            val code = conn.responseCode
            if (code in 301..308) {
                val location = conn.getHeaderField("Location").orEmpty()
                conn.disconnect()
                if (location.isBlank() || !isAllowedHost(location)) {
                    throw IllegalStateException("Download redirected to an untrusted host.")
                }
                currentUrl = location
                currentMethod = "GET"
                // Never forward bearer tokens to pre-signed CDN redirect URLs
                sendAuth = false
                redirects++
                continue
            }
            if (code == 401) {
                conn.disconnect()
                throw UnauthorizedException()
            }
            if (code !in 200..299) {
                val errBody = conn.errorStream?.let { BufferedReader(InputStreamReader(it)).use { r -> r.readText() } }.orEmpty()
                conn.disconnect()
                throw IllegalStateException(extractApiError(errBody).ifBlank { "Download failed (HTTP $code)" })
            }
            conn.inputStream.use { input ->
                FileOutputStream(destTemp).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                    }
                    output.fd.sync()
                }
            }
            conn.disconnect()
            return
        }
        throw IllegalStateException("Too many download redirects.")
    }

    private fun checkHttpSuccess(code: Int, detail: String) {
        if (code == 401) throw UnauthorizedException()
        if (code !in 200..299) {
            throw IllegalStateException(detail.ifBlank { "Cloud request failed (HTTP $code)." })
        }
    }

    private fun extractApiError(raw: String): String {
        if (raw.isBlank()) return ""
        return runCatching {
            val obj = JSONObject(raw)
            when {
                obj.has("error_summary") -> obj.optString("error_summary")
                obj.optJSONObject("error") != null -> obj.getJSONObject("error").optString("message")
                else -> obj.optString("error_description").ifBlank { obj.optString("error") }
            }
        }.getOrDefault("")
    }

    private fun googleExportInfo(mime: String): Triple<Boolean, String, String> = when (mime) {
        "application/vnd.google-apps.document" -> Triple(true, "application/pdf", "pdf")
        "application/vnd.google-apps.spreadsheet" -> Triple(true, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xlsx")
        "application/vnd.google-apps.presentation" -> Triple(true, "application/pdf", "pdf")
        "application/vnd.google-apps.drawing" -> Triple(true, "image/png", "png")
        else -> Triple(false, "", "")
    }

    private fun parseIsoTimestamp(raw: String): Long {
        if (raw.isBlank()) return 0L
        return runCatching { Instant.parse(raw).toEpochMilli() }.getOrDefault(0L)
    }

    private fun joinDropboxPath(parent: String, name: String): String {
        val base = parent.trimEnd('/')
        return if (base.isEmpty() || base == "root") "/$name" else "$base/$name"
    }

    private fun sanitizeName(raw: String): String =
        raw.trim().replace(Regex("[\\\\/\\u0000-\\u001F]"), "").take(180)

    private fun sanitizeFileName(raw: String): String {
        val clean = sanitizeName(raw).replace("..", ".")
        return clean.ifBlank { "download" }
    }

    private fun uniqueDestinationFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val base = fileName.substringBeforeLast('.', fileName)
        val ext = fileName.substringAfterLast('.', "")
        var index = 1
        while (candidate.exists() && index < 500) {
            val renamed = if (ext.isNotEmpty() && base != fileName) "$base ($index).$ext" else "$base ($index)"
            candidate = File(dir, renamed)
            index++
        }
        return candidate
    }

    private fun guessMimeFromExtension(ext: String): String = when (ext) {
        "pdf" -> "application/pdf"
        "txt", "md", "log", "csv" -> "text/plain"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "mp4", "mkv", "mov" -> "video/*"
        "mp3", "wav", "flac", "m4a" -> "audio/*"
        "zip" -> "application/zip"
        else -> "application/octet-stream"
    }

    private fun openAllowedHttps(urlString: String, method: String): HttpURLConnection {
        require(isAllowedHost(urlString)) { "Blocked connection to an untrusted host." }
        return (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = false
            useCaches = false
        }
    }

    private fun isAllowedHost(urlString: String): Boolean {
        val url = runCatching { URL(urlString) }.getOrNull() ?: return false
        if (!url.protocol.equals("https", ignoreCase = true)) return false
        val host = url.host.lowercase()
        return host in EXACT_ALLOWED_HOSTS || ALLOWED_HOST_SUFFIXES.any { host.endsWith(it) }
    }

    private class UnauthorizedException : Exception()

    companion object {
        private const val GOOGLE_FOLDER_MIME = "application/vnd.google-apps.folder"

        private val EXACT_ALLOWED_HOSTS = setOf(
            "www.googleapis.com",
            "api.dropboxapi.com",
            "content.dropboxapi.com",
            "graph.microsoft.com"
        )

        private val ALLOWED_HOST_SUFFIXES = listOf(
            ".googleapis.com",
            ".googleusercontent.com",
            ".dropboxapi.com",
            ".dropboxusercontent.com",
            ".sharepoint.com",
            ".live.com",
            ".onedrive.com",
            ".1drv.com",
            ".microsoft.com"
        )
    }
}
