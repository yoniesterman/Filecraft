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
 * Lightweight foreground FileObserver watching Download/ and Documents/ so new files
 * appear instantaneously in Just Downloaded and Recent without a full storage rescan.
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
        FileObserver.DELETE

    fun startWatching() {
        stopWatching()
        val watchedDirs = listOf(
            File(StorageConstants.DOWNLOADS_DIR),
            File(StorageConstants.DOCUMENTS_DIR)
        ).filter { it.exists() && it.isDirectory && it.canRead() }

        watchedDirs.forEach { dir ->
            val observer = createObserver(dir)
            runCatching {
                observer.startWatching()
                observers.add(observer)
            }
        }
    }

    fun stopWatching() {
        observers.forEach { runCatching { it.stopWatching() } }
        observers.clear()
    }

    private fun createObserver(dir: File): FileObserver {
        val handle: (Int, String?) -> Unit = { event, relativeName ->
            if (!relativeName.isNullOrBlank() && !relativeName.endsWith(".tmp")) {
                val fullPath = File(dir, relativeName).absolutePath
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
