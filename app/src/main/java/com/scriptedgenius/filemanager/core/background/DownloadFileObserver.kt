package com.scriptedgenius.filemanager.core.background

import android.os.Build
import android.os.FileObserver
import com.scriptedgenius.filemanager.core.db.FileIndexer
import com.scriptedgenius.filemanager.core.model.StorageConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * Foreground FileObserver watching Download/ (plus subdirs), Documents/, and Pictures/.
 * Also runs an immediate priority scan on start/refresh so files downloaded while FileCraft
 * was in the background appear instantaneously in Just Downloaded and Most Recent.
 */
class DownloadFileObserver(
    private val indexer: FileIndexer
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val observers = mutableListOf<FileObserver>()

    private val eventMask = FileObserver.CREATE or
        FileObserver.CLOSE_WRITE or
        FileObserver.MOVED_TO or
        FileObserver.MOVED_FROM or
        FileObserver.DELETE or
        FileObserver.ATTRIB

    fun startWatching() {
        stopWatching()
        val baseDirs = listOf(
            File(StorageConstants.DOWNLOADS_DIR),
            File(StorageConstants.DOCUMENTS_DIR),
            File(StorageConstants.PICTURES_DIR)
        ).filter { it.exists() && it.isDirectory && it.canRead() }

        val watchedDirs = linkedSetOf<File>()
        watchedDirs.addAll(baseDirs)

        // Include subdirectories inside Download/ so nested downloads are picked up immediately
        val downloadsDir = File(StorageConstants.DOWNLOADS_DIR)
        if (downloadsDir.exists() && downloadsDir.isDirectory && downloadsDir.canRead()) {
            downloadsDir.listFiles()
                ?.filter { it.isDirectory && !it.name.startsWith(".") }
                ?.take(20)
                ?.forEach { sub ->
                    watchedDirs.add(sub)
                    sub.listFiles()
                        ?.filter { it.isDirectory && !it.name.startsWith(".") }
                        ?.take(8)
                        ?.forEach { watchedDirs.add(it) }
                }
        }

        watchedDirs.take(32).forEach { dir ->
            val observer = createObserver(dir)
            runCatching {
                observer.startWatching()
                observers.add(observer)
            }
        }

        // Catch any files downloaded while FileCraft was backgrounded or stopped
        refreshPriorityDirs()
    }

    fun refreshPriorityDirs() {
        scope.launch {
            indexer.scanPriorityFolders()
        }
    }

    fun stopWatching() {
        observers.forEach { runCatching { it.stopWatching() } }
        observers.clear()
    }

    private fun createObserver(dir: File): FileObserver {
        val handle: (Int, String?) -> Unit = { event, relativeName ->
            if (!relativeName.isNullOrBlank() && !FileIndexer.isTransientPartialFile(relativeName)) {
                val fullFile = File(dir, relativeName)
                val fullPath = fullFile.absolutePath
                scope.launch {
                    val masked = event and FileObserver.ALL_EVENTS
                    if (masked == FileObserver.DELETE || masked == FileObserver.MOVED_FROM) {
                        indexer.notifyPathDeleted(fullPath)
                    } else {
                        indexer.notifyPathCreatedOrUpdated(fullPath)
                    }
                }
            }
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            object : FileObserver(dir, eventMask) {
                override fun onEvent(event: Int, path: String?) = handle(event, path)
            }
        } else {
            @Suppress("DEPRECATION")
            object : FileObserver(dir.absolutePath, eventMask) {
                override fun onEvent(event: Int, path: String?) = handle(event, path)
            }
        }
    }
}
