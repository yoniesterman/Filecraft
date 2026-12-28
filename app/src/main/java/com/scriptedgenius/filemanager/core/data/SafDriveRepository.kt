package com.scriptedgenius.filemanager.core.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.scriptedgenius.filemanager.core.model.SafDocumentItem
import com.scriptedgenius.filemanager.core.model.SafLoadResult
import com.scriptedgenius.filemanager.core.model.StorageConstants
import com.scriptedgenius.filemanager.core.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class SafDriveRepository(private val context: Context) {

    private val resolver get() = context.contentResolver

    /**
     * Attempts to persist read+write permission for a picked SAF tree URI.
     * Falls back to read-only if the provider refuses write persistence.
     * Returns Pair(grantedRead, grantedWrite).
     */
    fun takePersistablePermission(treeUri: Uri, grantFlags: Int): Pair<Boolean, Boolean> {
        val canTakeWrite = (grantFlags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION) != 0
        val desired = if (canTakeWrite) {
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        } else {
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        return try {
            resolver.takePersistableUriPermission(treeUri, desired)
            true to canTakeWrite
        } catch (_: SecurityException) {
            try {
                resolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                true to false
            } catch (_: SecurityException) {
                false to false
            }
        }
    }

    fun releasePersistablePermission(treeUriString: String) {
        val uri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return
        runCatching {
            resolver.releasePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }

    fun checkPersistedAccess(treeUriString: String): Pair<Boolean, Boolean> {
        val uri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return false to false
        val match = resolver.persistedUriPermissions.firstOrNull { it.uri == uri } ?: return false to false
        return match.isReadPermission to match.isWritePermission
    }

    suspend fun resolveRootInfo(treeUri: Uri): Pair<String, String> = withContext(Dispatchers.IO) {
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val name = runCatching {
            resolver.query(docUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.takeIf { it.isNotBlank() }
                } else null
            }
        }.getOrNull() ?: docId.substringAfterLast(':').substringAfterLast('/').ifBlank { "External Drive" }
        docId to name
    }

    suspend fun listChildren(
        treeUriString: String,
        parentDocumentId: String? = null,
        showHidden: Boolean = false
    ): SafLoadResult = withContext(Dispatchers.IO) {
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull()
            ?: return@withContext SafLoadResult.Error("Invalid drive URI.")

        val (hasRead, hasWrite) = checkPersistedAccess(treeUriString)
        if (!hasRead) {
            return@withContext SafLoadResult.AccessRevoked(
                "Permission for this drive has expired or been revoked. Reconnect to continue browsing."
            )
        }

        val resolvedParentId = try {
            parentDocumentId ?: DocumentsContract.getTreeDocumentId(treeUri)
        } catch (ex: Exception) {
            return@withContext SafLoadResult.Error(ex.message ?: "Unable to resolve drive root.")
        }

        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, resolvedParentId)
        val canCreateChild = if (hasWrite) {
            runCatching {
                resolver.query(
                    parentDocUri,
                    arrayOf(DocumentsContract.Document.COLUMN_FLAGS),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val flags = cursor.getInt(0)
                        (flags and DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE) != 0
                    } else false
                } ?: false
            }.getOrDefault(false)
        } else false

        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, resolvedParentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_FLAGS
        )

        val items = mutableListOf<SafDocumentItem>()
        try {
            val cursor = resolver.query(childrenUri, projection, null, null, null)
                ?: return@withContext SafLoadResult.Error("The provider returned no folder data.")
            cursor.use { c ->
                val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                val flagIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_FLAGS)

                while (c.moveToNext()) {
                    val docId = if (idIdx >= 0) c.getString(idIdx).orEmpty() else continue
                    val displayName = if (nameIdx >= 0 && !c.isNull(nameIdx)) {
                        c.getString(nameIdx).orEmpty()
                    } else {
                        docId.substringAfterLast('/')
                    }
                    if (!showHidden && displayName.startsWith(".")) continue
                    val mime = if (mimeIdx >= 0 && !c.isNull(mimeIdx)) {
                        c.getString(mimeIdx).orEmpty()
                    } else "application/octet-stream"
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val size = if (!isDir && sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx) else 0L
                    val modified = if (modIdx >= 0 && !c.isNull(modIdx)) c.getLong(modIdx) else 0L
                    val flags = if (flagIdx >= 0 && !c.isNull(flagIdx)) c.getInt(flagIdx) else 0
                    val ext = if (isDir) "" else displayName.substringAfterLast('.', "").lowercase()
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                    items.add(
                        SafDocumentItem(
                            documentId = docId,
                            uri = docUri.toString(),
                            name = displayName,
                            mimeType = mime,
                            isDirectory = isDir,
                            sizeBytes = size,
                            lastModifiedMs = modified,
                            flags = flags,
                            extension = ext
                        )
                    )
                }
            }
            SafLoadResult.Success(
                items = items,
                parentDocumentId = resolvedParentId,
                canCreateChild = canCreateChild,
                isWritable = hasWrite
            )
        } catch (_: SecurityException) {
            SafLoadResult.AccessRevoked("Access to this folder was revoked by the provider.")
        } catch (ex: Exception) {
            SafLoadResult.Error(ex.message ?: "Failed to read folder contents.")
        }
    }

    suspend fun createFolder(
        treeUriString: String,
        parentDocumentId: String,
        folderName: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanName = folderName.trim()
        if (!Formatters.isValidFileName(cleanName)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid folder name."))
        }
        runCatching {
            val treeUri = Uri.parse(treeUriString)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocumentId)
            val created = DocumentsContract.createDocument(
                resolver,
                parentDocUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                cleanName
            )
            if (created == null) {
                throw IllegalStateException("This provider refused to create the folder.")
            }
        }
    }

    suspend fun renameDocument(
        treeUriString: String,
        documentId: String,
        newName: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanName = newName.trim()
        if (!Formatters.isValidFileName(cleanName)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid name."))
        }
        runCatching {
            val treeUri = Uri.parse(treeUriString)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
            val renamed = DocumentsContract.renameDocument(resolver, docUri, cleanName)
            if (renamed == null) {
                throw IllegalStateException("This provider refused to rename the item.")
            }
        }
    }

    suspend fun deleteDocument(
        treeUriString: String,
        documentId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val treeUri = Uri.parse(treeUriString)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
            val deleted = DocumentsContract.deleteDocument(resolver, docUri)
            if (!deleted) {
                throw IllegalStateException("This provider refused to delete the item.")
            }
        }
    }

    suspend fun copyToLocalDownloads(
        documentUriString: String,
        displayName: String,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceUri = Uri.parse(documentUriString)
            val downloadsDir = File(StorageConstants.DOWNLOADS_DIR)
            if (!downloadsDir.exists()) downloadsDir.mkdirs()

            val target = resolveUniqueTarget(downloadsDir, displayName.ifBlank { "downloaded_file" })
            val tempFile = File(downloadsDir, "${target.name}.tmp")
            var copiedBytes = 0L

            try {
                val input = resolver.openInputStream(sourceUri)
                    ?: throw IllegalStateException("Unable to open stream for this file.")
                input.use { ins ->
                    FileOutputStream(tempFile).use { outs ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = ins.read(buffer)
                            if (read <= 0) break
                            outs.write(buffer, 0, read)
                            copiedBytes += read
                            onProgress(copiedBytes, -1L)
                        }
                        outs.fd.sync()
                    }
                }
                if (!tempFile.renameTo(target)) {
                    tempFile.copyTo(target, overwrite = true)
                    tempFile.delete()
                }
                target
            } catch (ex: Exception) {
                if (tempFile.exists()) tempFile.delete()
                throw ex
            }
        }
    }

    private fun resolveUniqueTarget(dir: File, originalName: String): File {
        var candidate = File(dir, originalName)
        if (!candidate.exists()) return candidate
        val ext = originalName.substringAfterLast('.', "")
        val base = if (ext.isNotEmpty() && originalName.contains('.')) {
            originalName.substringBeforeLast('.')
        } else originalName
        var idx = 1
        while (candidate.exists() && idx < 999) {
            val nextName = if (ext.isNotEmpty() && originalName.contains('.')) {
                "$base ($idx).$ext"
            } else {
                "$base ($idx)"
            }
            candidate = File(dir, nextName)
            idx++
        }
        return candidate
    }

    fun openDocument(doc: SafDocumentItem): Result<Unit> = runCatching {
        val uri = Uri.parse(doc.uri)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, doc.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            val chooser = Intent.createChooser(intent, "Open ${doc.name}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun openSinglePickedUri(uri: Uri): Result<Unit> = runCatching {
        val mime = resolver.getType(uri)?.takeIf { it.isNotBlank() } ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Open file").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun resolveDisplayName(uri: Uri): String {
        val queried = runCatching {
            resolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getString(0)?.takeIf { it.isNotBlank() } else null
            }
        }.getOrNull()
        val fallback = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':').orEmpty()
        val raw = (queried ?: fallback).ifBlank { "imported_file" }
        return raw.replace(Regex("[\\\\/\\u0000-\\u001F]"), "_").take(180)
    }

    suspend fun copyPickedUrisToDownloads(uris: List<Uri>): Result<Int> = withContext(Dispatchers.IO) {
        var successCount = 0
        var lastError: Throwable? = null
        for (uri in uris) {
            val name = resolveDisplayName(uri)
            val result = copyToLocalDownloads(uri.toString(), name)
            if (result.isSuccess) {
                successCount++
            } else {
                lastError = result.exceptionOrNull()
            }
        }
        if (successCount > 0) Result.success(successCount)
        else Result.failure(lastError ?: IllegalStateException("Could not import selected file(s)."))
    }

    fun resolveSizeBytes(uri: Uri): Long = runCatching {
        resolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else -1L
        } ?: -1L
    }.getOrDefault(-1L)

    fun sanitizeShareFileName(raw: String, fallback: String): String {
        val cleaned = raw
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace("..", "_")
            .replace(Regex("[\\\\/\\u0000-\\u001F:*?\"<>|]"), "_")
            .trim()
            .trimStart('.')
            .take(180)
        return cleaned.ifBlank { fallback }
    }

    suspend fun saveSharedPayload(
        payload: com.scriptedgenius.filemanager.core.model.IncomingSharePayload,
        destinationDirPath: String,
        customFileName: String? = null
    ): Result<List<File>> = withContext(Dispatchers.IO) {
        runCatching {
            val allowedRoots = listOf(
                StorageConstants.DOWNLOADS_DIR,
                StorageConstants.DOCUMENTS_DIR,
                StorageConstants.PICTURES_DIR
            )
            val resolvedDestPath = File(destinationDirPath).canonicalPath
            val safeRootMatch = allowedRoots.any { root ->
                val canonicalRoot = File(root).canonicalPath
                resolvedDestPath.equals(canonicalRoot, ignoreCase = true) ||
                    resolvedDestPath.startsWith("$canonicalRoot/", ignoreCase = true)
            }
            val targetDir = if (safeRootMatch && !StorageConstants.isRestrictedPath(resolvedDestPath)) {
                File(resolvedDestPath)
            } else {
                File(StorageConstants.DOWNLOADS_DIR)
            }
            if (!targetDir.exists()) targetDir.mkdirs()

            val savedFiles = mutableListOf<File>()
            if (payload.isTextOnly) {
                val safeName = sanitizeShareFileName(
                    customFileName ?: payload.suggestedTextFileName(),
                    payload.suggestedTextFileName()
                )
                val target = resolveUniqueTarget(targetDir, safeName)
                val tempFile = File(targetDir, "${target.name}.tmp")
                try {
                    FileOutputStream(tempFile).use { outs ->
                        outs.write(payload.sharedText.orEmpty().toByteArray(Charsets.UTF_8))
                        outs.fd.sync()
                    }
                    if (!tempFile.renameTo(target)) {
                        tempFile.copyTo(target, overwrite = true)
                        tempFile.delete()
                    }
                    savedFiles.add(target)
                } catch (ex: Exception) {
                    if (tempFile.exists()) tempFile.delete()
                    throw ex
                }
            } else {
                var lastError: Throwable? = null
                payload.items.forEachIndexed { idx, item ->
                    val desiredName = if (payload.items.size == 1 && !customFileName.isNullOrBlank()) {
                        sanitizeShareFileName(customFileName, item.displayName)
                    } else {
                        sanitizeShareFileName(item.displayName, "shared_file_${idx + 1}")
                    }
                    val target = resolveUniqueTarget(targetDir, desiredName)
                    val tempFile = File(targetDir, "${target.name}.tmp")
                    try {
                        val input = resolver.openInputStream(item.uri)
                            ?: throw IllegalStateException("Unable to read \"${item.displayName}\".")
                        input.use { ins ->
                            FileOutputStream(tempFile).use { outs ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    val read = ins.read(buffer)
                                    if (read <= 0) break
                                    outs.write(buffer, 0, read)
                                }
                                outs.fd.sync()
                            }
                        }
                        if (!tempFile.renameTo(target)) {
                            tempFile.copyTo(target, overwrite = true)
                            tempFile.delete()
                        }
                        savedFiles.add(target)
                    } catch (ex: Exception) {
                        if (tempFile.exists()) tempFile.delete()
                        lastError = ex
                    }
                }
                if (savedFiles.isEmpty()) {
                    throw (lastError ?: IllegalStateException("Could not save shared file(s)."))
                }
            }
            savedFiles
        }
    }

    fun shareDocument(doc: SafDocumentItem): Result<Unit> = runCatching {
        val uri = Uri.parse(doc.uri)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = doc.mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Share ${doc.name}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
