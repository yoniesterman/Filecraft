package com.scriptedgenius.filemanager.core.db

import android.os.Environment
import com.scriptedgenius.filemanager.core.model.IndexState
import com.scriptedgenius.filemanager.core.model.StorageConstants
import com.scriptedgenius.filemanager.core.util.MimeHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.ArrayDeque

class FileIndexer(
    private val dao: FileIndexDao,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(IndexState())
    val state: StateFlow<IndexState> = _state.asStateFlow()

    private val mutex = Mutex()
    private val priorityMutex = Mutex()
    private var activeJob: Job? = null

    init {
        scope.launch(Dispatchers.IO) {
            dao.observeTotalFileCount().collect { count ->
                _state.update { it.copy(totalIndexedFiles = count) }
            }
        }
    }

    fun scheduleIncrementalScan(force: Boolean = false) {
        if (!Environment.isExternalStorageManager()) return
        if (!force && activeJob?.isActive == true) return
        if (force) activeJob?.cancel()

        activeJob = scope.launch(Dispatchers.IO) {
            runIncrementalScan()
        }
    }

    suspend fun runIncrementalScan() {
        if (!Environment.isExternalStorageManager()) return
        mutex.withLock {
            _state.update { it.copy(isIndexing = true, scannedCount = 0, lastError = null) }
            try {
                val rootPath = StorageConstants.INTERNAL_ROOT
                val downloadsPath = StorageConstants.DOWNLOADS_DIR
                val root = File(rootPath)
                if (!root.exists() || !root.canRead()) {
                    _state.update {
                        it.copy(
                            isIndexing = false,
                            lastError = "Storage root is not readable"
                        )
                    }
                    return
                }

                val existingMap = HashMap<String, IndexMetaTuple>()
                dao.getAllSnapshotMeta().forEach { existingMap[it.path] = it }

                val seenPaths = HashSet<String>(existingMap.size + 256)
                val toUpsert = ArrayList<FileIndexEntity>(256)
                val queue = ArrayDeque<File>()
                queue.add(root)

                val restrictedPrefixes = listOf(
                    "$rootPath/Android/data",
                    "$rootPath/Android/obb"
                )

                var scanned = 0
                while (queue.isNotEmpty()) {
                    val dir = queue.removeFirst()
                    val dirPath = dir.absolutePath
                    if (restrictedPrefixes.any { dirPath.equals(it, ignoreCase = true) || dirPath.startsWith("$it/", ignoreCase = true) }) {
                        continue
                    }

                    val children = try {
                        dir.listFiles()
                    } catch (_: SecurityException) {
                        null
                    } ?: continue

                    for (child in children) {
                        val path = child.absolutePath
                        // Avoid symlink loops inside external storage
                        if (!seenPaths.add(path)) continue

                        val isDir = child.isDirectory
                        val name = child.name
                        val lastMod = runCatching { child.lastModified() }.getOrDefault(0L)
                        val size = if (isDir) 0L else runCatching { child.length() }.getOrDefault(0L)

                        val existing = existingMap[path]
                        if (existing == null || existing.lastModified != lastMod || existing.sizeBytes != size) {
                            val ext = if (isDir) "" else name.substringAfterLast('.', "").lowercase()
                            val mime = if (isDir) "resource/folder" else MimeHelper.detectMimeType(name, ext)
                            toUpsert.add(
                                FileIndexEntity(
                                    path = path,
                                    name = name,
                                    parentPath = child.parent ?: rootPath,
                                    extension = ext,
                                    sizeBytes = size,
                                    lastModified = lastMod,
                                    isDirectory = isDir,
                                    mimeType = mime,
                                    isInDownloads = StorageConstants.isInDownloadsPath(path, downloadsPath)
                                )
                            )
                        }

                        if (isDir) {
                            if (name.lowercase() !in SKIPPED_DIRS) {
                                queue.addLast(child)
                            }
                        }

                        scanned++
                        if (scanned % 250 == 0) {
                            _state.update { it.copy(scannedCount = scanned) }
                        }
                        if (toUpsert.size >= 400) {
                            dao.applyIncrementalDiff(toUpsert, emptyList())
                            toUpsert.clear()
                        }
                    }
                }

                val toDelete = existingMap.keys.filter { it !in seenPaths }
                if (toUpsert.isNotEmpty() || toDelete.isNotEmpty()) {
                    dao.applyIncrementalDiff(toUpsert, toDelete)
                }

                _state.update {
                    it.copy(
                        isIndexing = false,
                        scannedCount = scanned,
                        lastIndexedAtMs = System.currentTimeMillis(),
                        lastError = null
                    )
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                _state.update {
                    it.copy(
                        isIndexing = false,
                        lastError = t.message ?: "Indexing failed"
                    )
                }
            }
        }
    }

    suspend fun notifyPathCreatedOrUpdated(path: String) {
        runCatching {
            val file = File(path)
            if (!file.exists()) {
                notifyPathDeleted(path)
                return
            }
            val downloadsPath = StorageConstants.DOWNLOADS_DIR
            val rootPath = StorageConstants.INTERNAL_ROOT
            val entities = mutableListOf<FileIndexEntity>()
            val stack = ArrayDeque<File>()
            stack.add(file)
            while (stack.isNotEmpty()) {
                val f = stack.removeFirst()
                val isDir = f.isDirectory
                val name = f.name
                val ext = if (isDir) "" else name.substringAfterLast('.', "").lowercase()
                entities.add(
                    FileIndexEntity(
                        path = f.absolutePath,
                        name = name,
                        parentPath = f.parent ?: rootPath,
                        extension = ext,
                        sizeBytes = if (isDir) 0L else f.length(),
                        lastModified = f.lastModified(),
                        isDirectory = isDir,
                        mimeType = if (isDir) "resource/folder" else MimeHelper.detectMimeType(name, ext),
                        isInDownloads = StorageConstants.isInDownloadsPath(f.absolutePath, downloadsPath)
                    )
                )
                if (isDir) {
                    f.listFiles()?.forEach { child ->
                        if (!isTransientPartialFile(child.name)) stack.addLast(child)
                    }
                }
                if (entities.size >= 300) {
                    dao.upsertAll(entities)
                    entities.clear()
                }
            }
            if (entities.isNotEmpty()) dao.upsertAll(entities)
        }
    }

    /**
     * Fast incremental diff scoped strictly to Download/, Documents/, and Pictures/ (plus subdirs).
     * Runs on app resume / foreground so newly downloaded files appear immediately without waiting
     * for a full storage walk.
     */
    suspend fun scanPriorityFolders() {
        if (!Environment.isExternalStorageManager()) return
        if (!priorityMutex.tryLock()) return
        try {
            val rootPath = StorageConstants.INTERNAL_ROOT
            val downloadsPath = StorageConstants.DOWNLOADS_DIR
            val priorityRoots = listOf(
                downloadsPath,
                StorageConstants.DOCUMENTS_DIR,
                StorageConstants.PICTURES_DIR
            ).map { File(it) }.filter { it.exists() && it.isDirectory && it.canRead() }

            if (priorityRoots.isEmpty()) return

            val existingSnapshot = dao.getAllSnapshotMeta()
            val priorityExisting = HashMap<String, IndexMetaTuple>()
            for (meta in existingSnapshot) {
                val inPriority = priorityRoots.any { p ->
                    val rootP = p.absolutePath.trimEnd('/')
                    meta.path.equals(rootP, ignoreCase = true) ||
                        meta.path.startsWith("$rootP/", ignoreCase = true)
                }
                if (inPriority) priorityExisting[meta.path] = meta
            }

            val seenPaths = HashSet<String>(priorityExisting.size + 64)
            val toUpsert = ArrayList<FileIndexEntity>(128)
            val queue = ArrayDeque<File>()
            priorityRoots.forEach { queue.addLast(it) }

            var visited = 0
            while (queue.isNotEmpty() && visited < 4000) {
                val dir = queue.removeFirst()
                val children = try {
                    dir.listFiles()
                } catch (_: SecurityException) {
                    null
                } ?: continue

                for (child in children) {
                    val name = child.name
                    if (isTransientPartialFile(name)) continue
                    val path = child.absolutePath
                    if (!seenPaths.add(path)) continue

                    val isDir = child.isDirectory
                    val lastMod = runCatching { child.lastModified() }.getOrDefault(0L)
                    val size = if (isDir) 0L else runCatching { child.length() }.getOrDefault(0L)
                    val existing = priorityExisting[path]

                    if (existing == null || existing.lastModified != lastMod || existing.sizeBytes != size) {
                        val ext = if (isDir) "" else name.substringAfterLast('.', "").lowercase()
                        val mime = if (isDir) "resource/folder" else MimeHelper.detectMimeType(name, ext)
                        toUpsert.add(
                            FileIndexEntity(
                                path = path,
                                name = name,
                                parentPath = child.parent ?: rootPath,
                                extension = ext,
                                sizeBytes = size,
                                lastModified = lastMod,
                                isDirectory = isDir,
                                mimeType = mime,
                                isInDownloads = StorageConstants.isInDownloadsPath(path, downloadsPath)
                            )
                        )
                    }

                    if (isDir && name.lowercase() !in SKIPPED_DIRS) {
                        queue.addLast(child)
                    }
                    visited++
                }
            }

            val toDelete = priorityExisting.keys.filter { path ->
                path !in seenPaths && !runCatching { File(path).exists() }.getOrDefault(false)
            }
            if (toUpsert.isNotEmpty() || toDelete.isNotEmpty()) {
                dao.applyIncrementalDiff(toUpsert, toDelete)
            }
        } finally {
            priorityMutex.unlock()
        }
    }

    suspend fun notifyPathDeleted(path: String) {
        runCatching {
            dao.deleteTree(path = path, prefix = "$path/%")
        }
    }

    suspend fun notifyPathRenamed(oldPath: String, newPath: String) {
        notifyPathDeleted(oldPath)
        notifyPathCreatedOrUpdated(newPath)
    }

    companion object {
        private val SKIPPED_DIRS = setOf(".thumbnails", ".trash", ".trashed")
        private val PARTIAL_SUFFIXES = listOf(".tmp", ".crdownload", ".part", ".download")

        fun isTransientPartialFile(name: String): Boolean {
            val lower = name.lowercase()
            return lower.startsWith(".pending-") || PARTIAL_SUFFIXES.any { lower.endsWith(it) }
        }
    }
}
