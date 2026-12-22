package com.scriptedgenius.filemanager.core.data

import com.scriptedgenius.filemanager.core.db.TrashEntity
import com.scriptedgenius.filemanager.core.model.StorageConstants
import com.scriptedgenius.filemanager.core.util.MimeHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.UUID
import kotlin.coroutines.coroutineContext

enum class ConflictChoice {
    KEEP_BOTH,
    SKIP,
    REPLACE
}

data class ConflictResolution(
    val choice: ConflictChoice,
    val applyToAll: Boolean
)

data class ConflictPromptState(
    val fileName: String,
    val sourceSize: Long,
    val sourceModifiedMs: Long,
    val existingSize: Long,
    val existingModifiedMs: Long,
    val remainingConflicts: Int
)

object SafeFileOperations {
    const val FULL_HASH_MAX_BYTES: Long = 250L * 1024L * 1024L // 250 MB
    private const val PARTIAL_CHUNK_BYTES: Int = 1024 * 1024 // 1 MB
    const val TRASH_RETENTION_MS: Long = 30L * 24L * 60L * 60L * 1000L

    val TRASH_DIR: File
        get() = File(StorageConstants.INTERNAL_ROOT, ".ScriptedGeniusTrash")

    /**
     * Copies a single file to a sibling `.tmp` file, verifies SHA-256 (<=250 MB)
     * or byte size + first/last 1 MB partial hash (>250 MB), then atomically renames
     * `.tmp` to the final destination path. If replacing an existing file, backs up
     * the existing file until the new verified file is safely in place.
     */
    suspend fun atomicCopyFile(
        source: File,
        destination: File,
        replaceExisting: Boolean,
        onBytes: (Long, String) -> Unit
    ): Boolean {
        if (!source.exists() || !source.isFile) return false
        destination.parentFile?.let { parent ->
            if (!parent.exists() && !parent.mkdirs()) return false
        }

        val tmpFile = File(destination.parentFile, "${destination.name}.${UUID.randomUUID().toString().take(8)}.tmp")
        var backupFile: File? = null

        return try {
            val buffer = ByteArray(64 * 1024)
            BufferedInputStream(FileInputStream(source)).use { input ->
                BufferedOutputStream(FileOutputStream(tmpFile)).use { output ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        onBytes(read.toLong(), source.name)
                    }
                    output.flush()
                }
            }

            // Mandatory integrity check before committing destination
            if (!verifyIntegrity(source, tmpFile)) {
                tmpFile.delete()
                return false
            }

            if (destination.exists()) {
                if (!replaceExisting) {
                    tmpFile.delete()
                    return false
                }
                backupFile = File(destination.parentFile, "${destination.name}.${UUID.randomUUID().toString().take(6)}.bak")
                if (!destination.renameTo(backupFile)) {
                    tmpFile.delete()
                    return false
                }
            }

            val committed = tmpFile.renameTo(destination)
            if (committed) {
                runCatching { destination.setLastModified(source.lastModified()) }
                backupFile?.let { runCatching { it.delete() } }
                true
            } else {
                // Roll back backup safely
                backupFile?.let { runCatching { it.renameTo(destination) } }
                tmpFile.delete()
                false
            }
        } catch (ce: CancellationException) {
            tmpFile.delete()
            backupFile?.let { if (!destination.exists()) it.renameTo(destination) }
            throw ce
        } catch (_: Throwable) {
            tmpFile.delete()
            backupFile?.let { if (!destination.exists()) it.renameTo(destination) }
            false
        }
    }

    /**
     * Moves a file or directory safely. Uses atomic renameTo on the same filesystem;
     * falls back to verified atomicCopy + source deletion only AFTER verification succeeds.
     */
    suspend fun atomicMove(
        source: File,
        destination: File,
        replaceExisting: Boolean,
        onBytes: (Long, String) -> Unit
    ): Boolean {
        if (!source.exists()) return false
        if (source.absolutePath == destination.absolutePath) return true

        if (!source.isDirectory) {
            if (!destination.exists() && source.renameTo(destination)) {
                onBytes(destination.length(), destination.name)
                return true
            }
            val copied = atomicCopyFile(source, destination, replaceExisting, onBytes)
            return copied && source.delete()
        }

        // Directory move
        if (!destination.exists() && source.renameTo(destination)) {
            return true
        }
        val copied = atomicCopyTree(source, destination, replaceExisting, onBytes)
        return copied && deleteTreeHard(source)
    }

    suspend fun atomicCopyTree(
        source: File,
        destination: File,
        replaceExisting: Boolean,
        onBytes: (Long, String) -> Unit
    ): Boolean {
        coroutineContext.ensureActive()
        return if (source.isDirectory) {
            if (!destination.exists() && !destination.mkdirs()) return false
            val children = source.listFiles() ?: return true
            children.all { child ->
                atomicCopyTree(child, File(destination, child.name), replaceExisting, onBytes)
            }
        } else {
            atomicCopyFile(source, destination, replaceExisting, onBytes)
        }
    }

    /**
     * Moves an item into /storage/emulated/0/.ScriptedGeniusTrash/ and returns metadata
     * for Room persistence and one-tap Undo.
     */
    suspend fun moveToTrash(source: File): TrashEntity? {
        if (!source.exists()) return null
        val trashRoot = TRASH_DIR
        if (!trashRoot.exists() && !trashRoot.mkdirs()) return null

        val isDir = source.isDirectory
        val sizeBytes = computeSize(source)
        val originalPath = source.absolutePath
        val name = source.name
        val ext = if (isDir) "" else name.substringAfterLast('.', "").lowercase()
        val mime = if (isDir) "resource/folder" else MimeHelper.detectMimeType(name, ext)
        val slotName = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}_$name"
        val trashTarget = File(trashRoot, slotName)

        val moved = atomicMove(
            source = source,
            destination = trashTarget,
            replaceExisting = false,
            onBytes = { _, _ -> }
        )
        if (!moved) return null

        return TrashEntity(
            trashPath = trashTarget.absolutePath,
            originalPath = originalPath,
            name = name,
            isDirectory = isDir,
            sizeBytes = sizeBytes,
            deletedAt = System.currentTimeMillis(),
            mimeType = mime
        )
    }

    /**
     * Restores a Recycle Bin entry back to its original path (auto-renaming if occupied).
     */
    suspend fun restoreFromTrash(entry: TrashEntity): File? {
        val trashFile = File(entry.trashPath)
        if (!trashFile.exists()) return null
        val intended = File(entry.originalPath)
        val parent = intended.parentFile ?: File(StorageConstants.INTERNAL_ROOT)
        if (!parent.exists() && !parent.mkdirs()) return null

        val target = if (!intended.exists()) intended else nextAvailableFile(parent, intended.name)
        val restored = atomicMove(
            source = trashFile,
            destination = target,
            replaceExisting = false,
            onBytes = { _, _ -> }
        )
        return if (restored) target else null
    }

    fun deleteTreeHard(file: File): Boolean {
        if (file.isDirectory) {
            file.listFiles()?.forEach { child ->
                if (!deleteTreeHard(child)) return false
            }
        }
        return !file.exists() || file.delete()
    }

    fun nextAvailableFile(parentDir: File, desiredName: String): File {
        val candidate = File(parentDir, desiredName)
        if (!candidate.exists()) return candidate
        val dot = desiredName.lastIndexOf('.')
        val base = if (dot > 0) desiredName.substring(0, dot) else desiredName
        val ext = if (dot > 0) desiredName.substring(dot) else ""
        var i = 1
        while (i < 10_000) {
            val next = File(parentDir, "$base ($i)$ext")
            if (!next.exists()) return next
            i++
        }
        return File(parentDir, "${base}_${UUID.randomUUID().toString().take(6)}$ext")
    }

    fun verifyIntegrity(source: File, target: File): Boolean {
        if (!source.exists() || !target.exists()) return false
        val srcLen = source.length()
        if (srcLen != target.length()) return false
        return if (srcLen <= FULL_HASH_MAX_BYTES) {
            val h1 = computeSha256(source)
            val h2 = computeSha256(target)
            h1 != null && h1 == h2
        } else {
            val p1 = computePartialSha256(source)
            val p2 = computePartialSha256(target)
            p1 != null && p1 == p2
        }
    }

    fun computeSha256(file: File): String? {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            BufferedInputStream(FileInputStream(file)).use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }

    /**
     * Partial integrity hash for files > 250 MB: exact size + first 1 MB + last 1 MB.
     */
    fun computePartialSha256(file: File): String? {
        return runCatching {
            val length = file.length()
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(length.toString().toByteArray())
            val chunk = ByteArray(minOf(PARTIAL_CHUNK_BYTES.toLong(), length).toInt())
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(0L)
                raf.readFully(chunk)
                digest.update(chunk)
                if (length > PARTIAL_CHUNK_BYTES) {
                    val tailStart = length - chunk.size
                    raf.seek(tailStart)
                    raf.readFully(chunk)
                    digest.update(chunk)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }

    fun computeSize(file: File): Long {
        if (!file.exists()) return 0L
        if (!file.isDirectory) return file.length()
        return file.listFiles()?.sumOf { computeSize(it) } ?: 0L
    }
}
