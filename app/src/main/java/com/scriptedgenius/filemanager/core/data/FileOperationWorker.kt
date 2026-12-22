package com.scriptedgenius.filemanager.core.data

import com.scriptedgenius.filemanager.core.db.FileIndexer
import com.scriptedgenius.filemanager.core.db.TrashDao
import com.scriptedgenius.filemanager.core.db.TrashEntity
import com.scriptedgenius.filemanager.core.model.FileOpEvent
import com.scriptedgenius.filemanager.core.model.FileOpProgress
import com.scriptedgenius.filemanager.core.model.FileOpType
import com.scriptedgenius.filemanager.core.model.StorageConstants
import com.scriptedgenius.filemanager.core.shizuku.ShizukuManager
import com.scriptedgenius.filemanager.core.util.Formatters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.coroutines.coroutineContext

data class UndoTrashPayload(
    val message: String,
    val entries: List<TrashEntity>
)

class FileOperationWorker(
    private val indexer: FileIndexer,
    private val trashDao: TrashDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobCounter = AtomicLong(0L)
    private var activeJob: Job? = null

    private val _progress = MutableStateFlow<FileOpProgress?>(null)
    val progress: StateFlow<FileOpProgress?> = _progress.asStateFlow()

    private val _events = MutableSharedFlow<FileOpEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<FileOpEvent> = _events.asSharedFlow()

    private val _undoTrashEvents = MutableSharedFlow<UndoTrashPayload>(extraBufferCapacity = 8)
    val undoTrashEvents: SharedFlow<UndoTrashPayload> = _undoTrashEvents.asSharedFlow()

    private val _conflictPrompt = MutableStateFlow<ConflictPromptState?>(null)
    val conflictPrompt: StateFlow<ConflictPromptState?> = _conflictPrompt.asStateFlow()

    private var pendingConflictDeferred: CompletableDeferred<ConflictResolution>? = null

    fun respondToConflict(choice: ConflictChoice, applyToAll: Boolean) {
        pendingConflictDeferred?.complete(ConflictResolution(choice, applyToAll))
        pendingConflictDeferred = null
        _conflictPrompt.value = null
    }

    fun cancelActiveOperation() {
        pendingConflictDeferred?.cancel()
        pendingConflictDeferred = null
        _conflictPrompt.value = null
        activeJob?.cancel()
    }

    private suspend fun askConflictResolution(
        source: File,
        existing: File,
        remainingConflicts: Int
    ): ConflictResolution {
        val deferred = CompletableDeferred<ConflictResolution>()
        pendingConflictDeferred = deferred
        _conflictPrompt.value = ConflictPromptState(
            fileName = source.name,
            sourceSize = source.length(),
            sourceModifiedMs = source.lastModified(),
            existingSize = existing.length(),
            existingModifiedMs = existing.lastModified(),
            remainingConflicts = remainingConflicts
        )
        return try {
            deferred.await()
        } finally {
            if (pendingConflictDeferred === deferred) pendingConflictDeferred = null
            _conflictPrompt.value = null
        }
    }

    fun copyFiles(
        sourcePaths: List<String>,
        destinationDirPath: String,
        onComplete: () -> Unit = {}
    ) {
        if (sourcePaths.isEmpty()) return
        launchOp(FileOpType.COPY, "Copying ${sourcePaths.size} item(s)") { jobId ->
            val destRestricted = StorageConstants.isRestrictedPath(destinationDirPath)
            val anyRestricted = destRestricted || sourcePaths.any { StorageConstants.isRestrictedPath(it) }
            if (anyRestricted) {
                executeShizukuBatch(jobId, FileOpType.COPY, sourcePaths, destinationDirPath, isMove = false)
                onComplete()
                return@launchOp
            }

            val destDir = File(destinationDirPath)
            if (!destDir.exists() || !destDir.isDirectory) {
                _events.emit(FileOpEvent.Error("Destination folder does not exist."))
                return@launchOp
            }

            val totalBytes = sourcePaths.sumOf { SafeFileOperations.computeSize(File(it)) }
            var copiedBytes = 0L
            var succeeded = 0
            var skipped = 0
            var failed = 0
            var globalChoice: ConflictChoice? = null
            val affected = mutableListOf<String>()

            sourcePaths.forEachIndexed { index, srcPath ->
                coroutineContext.ensureActive()
                val src = File(srcPath)
                if (!src.exists() || (src.isDirectory && isDescendant(destDir, src))) {
                    failed++
                    return@forEachIndexed
                }

                val candidate = File(destDir, src.name)
                var replaceExisting = false
                val target: File = if (candidate.exists()) {
                    val choice = globalChoice ?: run {
                        val remaining = sourcePaths.drop(index + 1).count { File(destDir, File(it).name).exists() }
                        val res = askConflictResolution(src, candidate, remaining)
                        if (res.applyToAll) globalChoice = res.choice
                        res.choice
                    }
                    when (choice) {
                        ConflictChoice.SKIP -> {
                            skipped++
                            return@forEachIndexed
                        }
                        ConflictChoice.KEEP_BOTH -> SafeFileOperations.nextAvailableFile(destDir, src.name)
                        ConflictChoice.REPLACE -> {
                            replaceExisting = true
                            candidate
                        }
                    }
                } else {
                    candidate
                }

                val ok = SafeFileOperations.atomicCopyTree(src, target, replaceExisting) { delta, name ->
                    copiedBytes += delta
                    _progress.value = FileOpProgress(
                        jobId = jobId,
                        type = FileOpType.COPY,
                        title = "Verifying & copying ${index + 1}/${sourcePaths.size}",
                        processedItems = index,
                        totalItems = sourcePaths.size,
                        processedBytes = copiedBytes,
                        totalBytes = totalBytes,
                        currentName = name
                    )
                }

                if (ok) {
                    succeeded++
                    affected.add(target.absolutePath)
                    indexer.notifyPathCreatedOrUpdated(target.absolutePath)
                } else {
                    failed++
                }
            }

            emitBatchOutcome("Copied", succeeded, failed, skipped, affected)
            onComplete()
        }
    }

    fun moveFiles(
        sourcePaths: List<String>,
        destinationDirPath: String,
        onComplete: () -> Unit = {}
    ) {
        if (sourcePaths.isEmpty()) return
        launchOp(FileOpType.MOVE, "Moving ${sourcePaths.size} item(s)") { jobId ->
            val destRestricted = StorageConstants.isRestrictedPath(destinationDirPath)
            val anyRestricted = destRestricted || sourcePaths.any { StorageConstants.isRestrictedPath(it) }
            if (anyRestricted) {
                executeShizukuBatch(jobId, FileOpType.MOVE, sourcePaths, destinationDirPath, isMove = true)
                onComplete()
                return@launchOp
            }

            val destDir = File(destinationDirPath)
            if (!destDir.exists() || !destDir.isDirectory) {
                _events.emit(FileOpEvent.Error("Destination folder does not exist."))
                return@launchOp
            }

            val totalBytes = sourcePaths.sumOf { SafeFileOperations.computeSize(File(it)) }
            var processedBytes = 0L
            var succeeded = 0
            var skipped = 0
            var failed = 0
            var globalChoice: ConflictChoice? = null
            val affected = mutableListOf<String>()

            sourcePaths.forEachIndexed { index, srcPath ->
                coroutineContext.ensureActive()
                val src = File(srcPath)
                if (!src.exists()) {
                    failed++
                    return@forEachIndexed
                }
                if (src.parentFile?.absolutePath == destDir.absolutePath) {
                    succeeded++
                    affected.add(src.absolutePath)
                    return@forEachIndexed
                }
                if (src.isDirectory && isDescendant(destDir, src)) {
                    failed++
                    return@forEachIndexed
                }

                val candidate = File(destDir, src.name)
                var replaceExisting = false
                val target: File = if (candidate.exists()) {
                    val choice = globalChoice ?: run {
                        val remaining = sourcePaths.drop(index + 1).count { File(destDir, File(it).name).exists() }
                        val res = askConflictResolution(src, candidate, remaining)
                        if (res.applyToAll) globalChoice = res.choice
                        res.choice
                    }
                    when (choice) {
                        ConflictChoice.SKIP -> {
                            skipped++
                            return@forEachIndexed
                        }
                        ConflictChoice.KEEP_BOTH -> SafeFileOperations.nextAvailableFile(destDir, src.name)
                        ConflictChoice.REPLACE -> {
                            replaceExisting = true
                            candidate
                        }
                    }
                } else {
                    candidate
                }

                _progress.value = FileOpProgress(
                    jobId = jobId,
                    type = FileOpType.MOVE,
                    title = "Moving ${index + 1}/${sourcePaths.size}",
                    processedItems = index,
                    totalItems = sourcePaths.size,
                    processedBytes = processedBytes,
                    totalBytes = totalBytes,
                    currentName = src.name
                )

                val ok = SafeFileOperations.atomicMove(src, target, replaceExisting) { delta, name ->
                    processedBytes += delta
                    _progress.value = FileOpProgress(
                        jobId = jobId,
                        type = FileOpType.MOVE,
                        title = "Verifying & moving ${index + 1}/${sourcePaths.size}",
                        processedItems = index,
                        totalItems = sourcePaths.size,
                        processedBytes = processedBytes,
                        totalBytes = totalBytes,
                        currentName = name
                    )
                }

                if (ok) {
                    succeeded++
                    affected.add(target.absolutePath)
                    indexer.notifyPathRenamed(src.absolutePath, target.absolutePath)
                } else {
                    failed++
                }
            }

            emitBatchOutcome("Moved", succeeded, failed, skipped, affected)
            onComplete()
        }
    }

    /**
     * Soft-deletes non-restricted items into the local Recycle Bin (.ScriptedGeniusTrash/)
     * with Room metadata and emits a one-tap Undo payload. Restricted Shizuku paths
     * delete directly via UserService.
     */
    fun deleteFiles(
        paths: List<String>,
        permanent: Boolean = false,
        onComplete: () -> Unit = {}
    ) {
        if (paths.isEmpty()) return
        launchOp(FileOpType.DELETE, if (permanent) "Deleting permanently" else "Moving to Recycle Bin") { jobId ->
            var succeeded = 0
            var failed = 0
            val removed = mutableListOf<String>()
            val trashedEntries = mutableListOf<TrashEntity>()

            paths.forEachIndexed { index, path ->
                coroutineContext.ensureActive()
                val file = File(path)
                _progress.value = FileOpProgress(
                    jobId = jobId,
                    type = FileOpType.DELETE,
                    title = "${if (permanent) "Deleting" else "Trashing"} ${index + 1}/${paths.size}",
                    processedItems = index,
                    totalItems = paths.size,
                    processedBytes = 0L,
                    totalBytes = 0L,
                    currentName = file.name
                )

                if (StorageConstants.isRestrictedPath(path)) {
                    if (ShizukuManager.isReady() && ShizukuManager.deleteRecursive(path)) {
                        succeeded++
                        removed.add(path)
                    } else {
                        failed++
                    }
                    return@forEachIndexed
                }

                if (!file.exists()) {
                    indexer.notifyPathDeleted(path)
                    succeeded++
                    removed.add(path)
                    return@forEachIndexed
                }

                if (permanent) {
                    if (SafeFileOperations.deleteTreeHard(file)) {
                        indexer.notifyPathDeleted(path)
                        succeeded++
                        removed.add(path)
                    } else {
                        failed++
                    }
                } else {
                    val entry = SafeFileOperations.moveToTrash(file)
                    if (entry != null) {
                        trashDao.insert(entry)
                        indexer.notifyPathDeleted(path)
                        trashedEntries.add(entry)
                        succeeded++
                        removed.add(path)
                    } else {
                        failed++
                    }
                }
            }

            if (!permanent && trashedEntries.isNotEmpty()) {
                _undoTrashEvents.emit(
                    UndoTrashPayload(
                        message = "Moved ${trashedEntries.size} item${if (trashedEntries.size == 1) "" else "s"} to Recycle Bin",
                        entries = trashedEntries
                    )
                )
            } else {
                emitBatchOutcome("Deleted", succeeded, failed, 0, removed)
            }
            onComplete()
        }
    }

    fun restoreFromTrash(entries: List<TrashEntity>, onComplete: () -> Unit = {}) {
        if (entries.isEmpty()) return
        launchOp(FileOpType.MOVE, "Restoring ${entries.size} item(s)") {
            var restored = 0
            entries.forEach { entry ->
                val target = SafeFileOperations.restoreFromTrash(entry)
                if (target != null) {
                    trashDao.deleteByPath(entry.trashPath)
                    indexer.notifyPathCreatedOrUpdated(target.absolutePath)
                    restored++
                }
            }
            if (restored > 0) {
                _events.emit(FileOpEvent.Success("Restored $restored item${if (restored == 1) "" else "s"}"))
            } else {
                _events.emit(FileOpEvent.Error("Could not restore selected items."))
            }
            onComplete()
        }
    }

    fun deleteTrashPermanently(entries: List<TrashEntity>) {
        if (entries.isEmpty()) return
        launchOp(FileOpType.DELETE, "Emptying ${entries.size} item(s)") {
            val removedKeys = mutableListOf<String>()
            entries.forEach { entry ->
                if (SafeFileOperations.deleteTreeHard(File(entry.trashPath))) {
                    removedKeys.add(entry.trashPath)
                }
            }
            if (removedKeys.isNotEmpty()) {
                trashDao.deleteByPaths(removedKeys)
                _events.emit(FileOpEvent.Success("Permanently deleted ${removedKeys.size} item(s)"))
            } else {
                _events.emit(FileOpEvent.Error("Failed to delete items from Recycle Bin."))
            }
        }
    }

    fun emptyTrash() {
        launchOp(FileOpType.DELETE, "Emptying Recycle Bin") {
            val all = trashDao.getAllSnapshot()
            all.forEach { SafeFileOperations.deleteTreeHard(File(it.trashPath)) }
            SafeFileOperations.deleteTreeHard(SafeFileOperations.TRASH_DIR)
            trashDao.clearAll()
            _events.emit(FileOpEvent.Success("Recycle Bin emptied"))
        }
    }

    fun renameFile(path: String, newName: String, onComplete: (String?) -> Unit = {}) {
        val trimmed = newName.trim()
        if (!Formatters.isValidFileName(trimmed)) {
            scope.launch { _events.emit(FileOpEvent.Error("Name contains invalid characters.")) }
            return
        }

        launchOp(FileOpType.RENAME, "Renaming item") {
            if (StorageConstants.isRestrictedPath(path)) {
                if (!ShizukuManager.isReady()) {
                    _events.emit(FileOpEvent.Error("Shizuku must be connected to rename this item."))
                    onComplete(null)
                    return@launchOp
                }
                if (ShizukuManager.renameFile(path, trimmed)) {
                    val newPath = "${File(path).parent}/$trimmed"
                    _events.emit(FileOpEvent.Success("Renamed to \"$trimmed\"", listOf(newPath)))
                    onComplete(newPath)
                } else {
                    _events.emit(FileOpEvent.Error("Could not rename item."))
                    onComplete(null)
                }
                return@launchOp
            }

            val src = File(path)
            val parent = src.parentFile ?: run {
                _events.emit(FileOpEvent.Error("Cannot rename root directory."))
                onComplete(null)
                return@launchOp
            }
            val target = File(parent, trimmed)
            if (target.exists() && !target.absolutePath.equals(src.absolutePath, ignoreCase = true)) {
                _events.emit(FileOpEvent.Error("An item named \"$trimmed\" already exists."))
                onComplete(null)
                return@launchOp
            }

            val ok = runCatching { src.renameTo(target) }.getOrDefault(false)
            if (ok) {
                indexer.notifyPathRenamed(src.absolutePath, target.absolutePath)
                _events.emit(FileOpEvent.Success("Renamed to \"$trimmed\"", listOf(target.absolutePath)))
                onComplete(target.absolutePath)
            } else {
                _events.emit(FileOpEvent.Error("Could not rename \"${src.name}\"."))
                onComplete(null)
            }
        }
    }

    fun createFolder(parentDirPath: String, folderName: String, onComplete: (String?) -> Unit = {}) {
        val trimmed = folderName.trim()
        if (!Formatters.isValidFileName(trimmed)) {
            scope.launch { _events.emit(FileOpEvent.Error("Folder name contains invalid characters.")) }
            return
        }

        launchOp(FileOpType.CREATE_FOLDER, "Creating folder") {
            if (StorageConstants.isRestrictedPath(parentDirPath)) {
                if (!ShizukuManager.isReady()) {
                    _events.emit(FileOpEvent.Error("Shizuku must be connected to create folders here."))
                    onComplete(null)
                    return@launchOp
                }
                val newPath = "$parentDirPath/$trimmed"
                if (ShizukuManager.mkdirs(newPath)) {
                    _events.emit(FileOpEvent.Success("Created \"$trimmed\"", listOf(newPath)))
                    onComplete(newPath)
                } else {
                    _events.emit(FileOpEvent.Error("Failed to create folder \"$trimmed\"."))
                    onComplete(null)
                }
                return@launchOp
            }

            val newDir = File(parentDirPath, trimmed)
            if (newDir.exists()) {
                _events.emit(FileOpEvent.Error("Folder \"$trimmed\" already exists."))
                onComplete(null)
                return@launchOp
            }
            if (runCatching { newDir.mkdirs() }.getOrDefault(false)) {
                indexer.notifyPathCreatedOrUpdated(newDir.absolutePath)
                _events.emit(FileOpEvent.Success("Created \"$trimmed\"", listOf(newDir.absolutePath)))
                onComplete(newDir.absolutePath)
            } else {
                _events.emit(FileOpEvent.Error("Failed to create folder \"$trimmed\"."))
                onComplete(null)
            }
        }
    }

    fun archiveToZip(
        sourcePaths: List<String>,
        destinationDirPath: String,
        archiveName: String,
        onComplete: (String?) -> Unit = {}
    ) {
        if (sourcePaths.isEmpty()) return
        val safeName = if (archiveName.endsWith(".zip", ignoreCase = true)) archiveName.trim() else "${archiveName.trim()}.zip"
        if (!Formatters.isValidFileName(safeName)) {
            scope.launch { _events.emit(FileOpEvent.Error("Invalid archive name.")) }
            return
        }

        launchOp(FileOpType.ARCHIVE, "Creating $safeName") { jobId ->
            val destDir = File(destinationDirPath)
            val zipTarget = SafeFileOperations.nextAvailableFile(destDir, safeName)
            val totalBytes = sourcePaths.sumOf { SafeFileOperations.computeSize(File(it)) }
            var processedBytes = 0L
            val buffer = ByteArray(64 * 1024)

            val ok = runCatching {
                ZipOutputStream(BufferedOutputStream(FileOutputStream(zipTarget))).use { zos ->
                    sourcePaths.forEachIndexed { index, path ->
                        coroutineContext.ensureActive()
                        val src = File(path)
                        if (src.exists()) {
                            writeToZip(src, src.name, zos, buffer) { delta, name ->
                                processedBytes += delta
                                _progress.value = FileOpProgress(
                                    jobId = jobId,
                                    type = FileOpType.ARCHIVE,
                                    title = "Zipping ${index + 1}/${sourcePaths.size}",
                                    processedItems = index,
                                    totalItems = sourcePaths.size,
                                    processedBytes = processedBytes,
                                    totalBytes = totalBytes,
                                    currentName = name
                                )
                            }
                        }
                    }
                }
            }.isSuccess

            if (ok) {
                indexer.notifyPathCreatedOrUpdated(zipTarget.absolutePath)
                _events.emit(FileOpEvent.Success("Saved ${zipTarget.name}", listOf(zipTarget.absolutePath)))
                onComplete(zipTarget.absolutePath)
            } else {
                zipTarget.delete()
                _events.emit(FileOpEvent.Error("Failed to create archive."))
                onComplete(null)
            }
        }
    }

    /**
     * Extracts a standard ZIP archive into [destinationDirPath]/[folderName] with strict
     * Zip Slip canonical path traversal protection.
     */
    fun extractZip(
        zipPath: String,
        destinationDirPath: String,
        targetFolderName: String,
        overrideZipFile: File? = null,
        onComplete: (String?) -> Unit = {}
    ) {
        val cleanFolder = targetFolderName.trim().ifBlank {
            File(zipPath).nameWithoutExtension.ifBlank { "extracted" }
        }
        if (!Formatters.isValidFileName(cleanFolder)) {
            scope.launch { _events.emit(FileOpEvent.Error("Extraction folder name contains invalid characters.")) }
            return
        }

        launchOp(FileOpType.EXTRACT, "Extracting ${File(zipPath).name}") { jobId ->
            val zipFile = overrideZipFile ?: File(zipPath)
            if (!zipFile.exists() || !zipFile.isFile) {
                _events.emit(FileOpEvent.Error("ZIP archive could not be found."))
                onComplete(null)
                return@launchOp
            }

            val parentDir = File(destinationDirPath)
            if (!parentDir.exists() && !parentDir.mkdirs()) {
                _events.emit(FileOpEvent.Error("Destination folder cannot be created."))
                onComplete(null)
                return@launchOp
            }

            val outDir = SafeFileOperations.nextAvailableFile(parentDir, cleanFolder)
            if (!outDir.mkdirs()) {
                _events.emit(FileOpEvent.Error("Could not create folder \"${outDir.name}\"."))
                onComplete(null)
                return@launchOp
            }

            val canonicalOutDir = runCatching { outDir.canonicalPath }.getOrDefault(outDir.absolutePath)
            val totalEntriesAndBytes = runCatching {
                ZipFile(zipFile).use { zf ->
                    var count = 0
                    var bytes = 0L
                    val entries = zf.entries()
                    while (entries.hasMoreElements()) {
                        val e = entries.nextElement()
                        count++
                        if (e.size > 0L) bytes += e.size
                    }
                    count to bytes
                }
            }.getOrDefault(0 to 0L)

            val totalEntries = totalEntriesAndBytes.first
            val totalBytes = totalEntriesAndBytes.second
            var processedEntries = 0
            var processedBytes = 0L
            val buffer = ByteArray(64 * 1024)

            val extractResult = runCatching {
                ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val entry = zis.nextEntry ?: break
                        val outFile = File(outDir, entry.name)
                        val canonicalTarget = outFile.canonicalPath
                        // Zip Slip protection: reject any entry escaping target directory
                        if (canonicalTarget != canonicalOutDir && !canonicalTarget.startsWith("$canonicalOutDir${File.separator}")) {
                            throw SecurityException("Blocked unsafe path in ZIP: ${entry.name}")
                        }

                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.let { p -> if (!p.exists()) p.mkdirs() }
                            BufferedOutputStream(FileOutputStream(outFile)).use { output ->
                                while (true) {
                                    coroutineContext.ensureActive()
                                    val read = zis.read(buffer)
                                    if (read <= 0) break
                                    output.write(buffer, 0, read)
                                    processedBytes += read.toLong()
                                    _progress.value = FileOpProgress(
                                        jobId = jobId,
                                        type = FileOpType.EXTRACT,
                                        title = "Extracting ${processedEntries + 1}/${totalEntries.coerceAtLeast(1)}",
                                        processedItems = processedEntries,
                                        totalItems = totalEntries.coerceAtLeast(1),
                                        processedBytes = processedBytes,
                                        totalBytes = totalBytes,
                                        currentName = outFile.name
                                    )
                                }
                                output.flush()
                            }
                            if (entry.time > 0L) {
                                runCatching { outFile.setLastModified(entry.time) }
                            }
                        }
                        processedEntries++
                        zis.closeEntry()
                    }
                }
            }

            if (extractResult.isSuccess) {
                indexer.notifyPathCreatedOrUpdated(outDir.absolutePath)
                _events.emit(
                    FileOpEvent.Success(
                        "Extracted $processedEntries item${if (processedEntries == 1) "" else "s"} to \"${outDir.name}\"",
                        listOf(outDir.absolutePath)
                    )
                )
                onComplete(outDir.absolutePath)
            } else {
                SafeFileOperations.deleteTreeHard(outDir)
                val reason = extractResult.exceptionOrNull()?.message ?: "Failed to extract ZIP archive."
                _events.emit(FileOpEvent.Error(reason))
                onComplete(null)
            }
        }
    }

    /**
     * Two-phase collision-safe batch rename:
     * 1) For standard paths, moves conflicting items to temporary UUID siblings first
     *    so swapping/shifting names (e.g. photo_1 -> photo_2, photo_2 -> photo_1) never clobbers data.
     * 2) Renames all staged items to their final target names and updates the local index.
     */
    fun batchRename(
        operations: List<Pair<String, String>>,
        onComplete: (Int, Int) -> Unit = { _, _ -> }
    ) {
        if (operations.isEmpty()) return
        launchOp(FileOpType.RENAME, "Batch renaming ${operations.size} item(s)") { jobId ->
            val validOps = operations.mapNotNull { (srcPath, rawNewName) ->
                val trimmed = rawNewName.trim()
                val src = File(srcPath)
                if (!Formatters.isValidFileName(trimmed) || src.name == trimmed) null
                else srcPath to trimmed
            }

            if (validOps.isEmpty()) {
                _events.emit(FileOpEvent.Success("No filenames needed changing."))
                onComplete(0, 0)
                return@launchOp
            }

            var succeeded = 0
            var failed = 0
            val affected = mutableListOf<String>()

            // Restricted Shizuku items rename individually via UserService
            val restrictedOps = validOps.filter { StorageConstants.isRestrictedPath(it.first) }
            val normalOps = validOps.filterNot { StorageConstants.isRestrictedPath(it.first) }

            restrictedOps.forEachIndexed { idx, (srcPath, newName) ->
                coroutineContext.ensureActive()
                _progress.value = FileOpProgress(
                    jobId = jobId,
                    type = FileOpType.RENAME,
                    title = "Renaming ${idx + 1}/${validOps.size}",
                    processedItems = idx,
                    totalItems = validOps.size,
                    processedBytes = 0L,
                    totalBytes = 0L,
                    currentName = newName
                )
                if (ShizukuManager.isReady() && ShizukuManager.renameFile(srcPath, newName)) {
                    succeeded++
                    affected.add("${File(srcPath).parent}/$newName")
                } else {
                    failed++
                }
            }

            if (normalOps.isNotEmpty()) {
                data class RenamePlan(
                    val original: File,
                    val temp: File,
                    val target: File,
                    var movedToTemp: Boolean = false
                )

                val token = UUID.randomUUID().toString().take(8)
                val plans = normalOps.mapIndexed { idx, (srcPath, newName) ->
                    val orig = File(srcPath)
                    val parent = orig.parentFile ?: File(StorageConstants.INTERNAL_ROOT)
                    RenamePlan(
                        original = orig,
                        temp = File(parent, ".folio_ren_${token}_$idx"),
                        target = File(parent, newName)
                    )
                }

                val sourcePathsSet = plans.map { it.original.absolutePath }.toSet()
                val conflictOutsideBatch = plans.any { plan ->
                    plan.target.exists() && plan.target.absolutePath !in sourcePathsSet
                }
                if (conflictOutsideBatch) {
                    _events.emit(FileOpEvent.Error("One or more target names already exist in the folder."))
                    onComplete(succeeded, failed + plans.size)
                    return@launchOp
                }

                // Phase 1: move all sources to unique temp siblings
                val staged = mutableListOf<RenamePlan>()
                for ((idx, plan) in plans.withIndex()) {
                    coroutineContext.ensureActive()
                    if (!plan.original.exists()) {
                        failed++
                        continue
                    }
                    if (runCatching { plan.original.renameTo(plan.temp) }.getOrDefault(false)) {
                        plan.movedToTemp = true
                        staged.add(plan)
                    } else {
                        failed++
                    }
                    _progress.value = FileOpProgress(
                        jobId = jobId,
                        type = FileOpType.RENAME,
                        title = "Preparing rename ${idx + 1}/${plans.size}",
                        processedItems = idx,
                        totalItems = plans.size * 2,
                        processedBytes = 0L,
                        totalBytes = 0L,
                        currentName = plan.original.name
                    )
                }

                // Phase 2: move staged temps to final destination names (rollback individual failures)
                for ((idx, plan) in staged.withIndex()) {
                    coroutineContext.ensureActive()
                    if (runCatching { plan.temp.renameTo(plan.target) }.getOrDefault(false)) {
                        succeeded++
                        affected.add(plan.target.absolutePath)
                        indexer.notifyPathRenamed(plan.original.absolutePath, plan.target.absolutePath)
                    } else {
                        runCatching { plan.temp.renameTo(plan.original) }
                        failed++
                    }
                    _progress.value = FileOpProgress(
                        jobId = jobId,
                        type = FileOpType.RENAME,
                        title = "Renaming ${idx + 1}/${staged.size}",
                        processedItems = plans.size + idx,
                        totalItems = plans.size * 2,
                        processedBytes = 0L,
                        totalBytes = 0L,
                        currentName = plan.target.name
                    )
                }
            }

            emitBatchOutcome("Renamed", succeeded, failed, 0, affected)
            onComplete(succeeded, failed)
        }
    }

    private suspend fun executeShizukuBatch(
        jobId: Long,
        opType: FileOpType,
        sourcePaths: List<String>,
        destinationDirPath: String,
        isMove: Boolean
    ) {
        if (!ShizukuManager.isReady()) {
            _events.emit(FileOpEvent.Error("Shizuku must be connected for Android/data or obb operations."))
            return
        }
        val destRestricted = StorageConstants.isRestrictedPath(destinationDirPath)
        var succeeded = 0
        var failed = 0
        val affected = mutableListOf<String>()

        sourcePaths.forEachIndexed { index, srcPath ->
            coroutineContext.ensureActive()
            val name = File(srcPath).name
            val targetPath = "$destinationDirPath/$name"
            _progress.value = FileOpProgress(
                jobId = jobId,
                type = opType,
                title = "${opType.label} ${index + 1}/${sourcePaths.size}",
                processedItems = index,
                totalItems = sourcePaths.size,
                processedBytes = 0L,
                totalBytes = 0L,
                currentName = name
            )
            val ok = if (isMove) ShizukuManager.moveFile(srcPath, targetPath)
            else ShizukuManager.copyFile(srcPath, targetPath)
            if (ok) {
                succeeded++
                affected.add(targetPath)
                if (isMove && !StorageConstants.isRestrictedPath(srcPath)) indexer.notifyPathDeleted(srcPath)
                if (!destRestricted) indexer.notifyPathCreatedOrUpdated(targetPath)
            } else {
                failed++
            }
        }
        emitBatchOutcome(if (isMove) "Moved" else "Copied", succeeded, failed, 0, affected)
    }

    private fun launchOp(type: FileOpType, title: String, block: suspend (Long) -> Unit) {
        activeJob?.cancel()
        val jobId = jobCounter.incrementAndGet()
        activeJob = scope.launch {
            _progress.value = FileOpProgress(jobId, type, title, 0, 1, 0L, 0L, "")
            try {
                block(jobId)
            } catch (_: CancellationException) {
                _events.emit(FileOpEvent.Cancelled("${type.label} cancelled"))
            } catch (t: Throwable) {
                _events.emit(FileOpEvent.Error(t.message ?: "${type.label} failed"))
            } finally {
                if (_progress.value?.jobId == jobId) _progress.value = null
            }
        }
    }

    private suspend fun emitBatchOutcome(
        verb: String,
        succeeded: Int,
        failed: Int,
        skipped: Int,
        affected: List<String>
    ) {
        val skipSuffix = if (skipped > 0) " ($skipped skipped)" else ""
        when {
            failed == 0 -> _events.emit(
                FileOpEvent.Success("$verb $succeeded item${if (succeeded == 1) "" else "s"}$skipSuffix", affected)
            )
            succeeded > 0 -> _events.emit(
                FileOpEvent.Partial("$verb $succeeded, failed $failed$skipSuffix", succeeded, failed)
            )
            else -> _events.emit(FileOpEvent.Error("Operation failed for $failed item(s)."))
        }
    }

    private suspend fun writeToZip(
        file: File,
        entryName: String,
        zos: ZipOutputStream,
        buffer: ByteArray,
        onBytes: (Long, String) -> Unit
    ) {
        coroutineContext.ensureActive()
        if (file.isDirectory) {
            val dirEntry = if (entryName.endsWith('/')) entryName else "$entryName/"
            zos.putNextEntry(ZipEntry(dirEntry))
            zos.closeEntry()
            file.listFiles()?.forEach { child ->
                writeToZip(child, "$dirEntry${child.name}", zos, buffer, onBytes)
            }
        } else {
            zos.putNextEntry(ZipEntry(entryName))
            BufferedInputStream(FileInputStream(file)).use { input ->
                while (true) {
                    coroutineContext.ensureActive()
                    val read = input.read(buffer)
                    if (read <= 0) break
                    zos.write(buffer, 0, read)
                    onBytes(read.toLong(), file.name)
                }
            }
            zos.closeEntry()
        }
    }

    private fun isDescendant(possibleChild: File, parent: File): Boolean {
        val p = runCatching { parent.canonicalPath }.getOrDefault(parent.absolutePath)
        val c = runCatching { possibleChild.canonicalPath }.getOrDefault(possibleChild.absolutePath)
        return c == p || c.startsWith("$p${File.separator}")
    }
}
