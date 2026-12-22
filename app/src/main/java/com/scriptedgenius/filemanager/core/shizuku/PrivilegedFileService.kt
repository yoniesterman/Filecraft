package com.scriptedgenius.filemanager.core.shizuku

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.system.exitProcess

/**
 * Runs inside Shizuku's privileged UserService process (UID 2000 / shell).
 * Standard java.io.File calls here can access /storage/emulated/0/Android/data and obb.
 */
class PrivilegedFileService : IPrivilegedFileService.Stub() {

    override fun listFiles(path: String, showHidden: Boolean): List<PrivilegedFileItem> {
        return try {
            val dir = File(path)
            if (!dir.exists() || !dir.isDirectory) return emptyList()
            val children = dir.listFiles() ?: return emptyList()
            children
                .asSequence()
                .filter { showHidden || !it.name.startsWith(".") }
                .map { child ->
                    val isDir = child.isDirectory
                    PrivilegedFileItem(
                        path = child.absolutePath,
                        name = child.name.ifEmpty { child.absolutePath },
                        isDirectory = isDir,
                        sizeBytes = if (isDir) 0L else runCatching { child.length() }.getOrDefault(0L),
                        lastModified = runCatching { child.lastModified() }.getOrDefault(0L)
                    )
                }
                .toList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    override fun copyFile(srcPath: String, destPath: String): Boolean {
        return try {
            val src = File(srcPath)
            val dest = File(destPath)
            if (!src.exists()) return false
            if (src.isDirectory && isDescendant(dest, src)) return false
            copyRecursively(src, dest)
        } catch (_: Throwable) {
            false
        }
    }

    override fun moveFile(srcPath: String, destPath: String): Boolean {
        return try {
            val src = File(srcPath)
            val dest = File(destPath)
            if (!src.exists()) return false
            if (src.absolutePath == dest.absolutePath) return true
            if (src.isDirectory && isDescendant(dest, src)) return false

            dest.parentFile?.let { if (!it.exists()) it.mkdirs() }
            if (runCatching { src.renameTo(dest) }.getOrDefault(false)) {
                return true
            }
            val copied = copyRecursively(src, dest)
            copied && deleteDirOrFile(src)
        } catch (_: Throwable) {
            false
        }
    }

    override fun renameFile(path: String, newName: String): Boolean {
        return try {
            val trimmed = newName.trim()
            if (trimmed.isEmpty() || trimmed.contains('/') || trimmed.contains('\\') || trimmed == "." || trimmed == "..") {
                return false
            }
            val src = File(path)
            val parent = src.parentFile ?: return false
            if (!src.exists()) return false
            val target = File(parent, trimmed)
            if (target.absolutePath == src.absolutePath) return true
            if (target.exists() && !target.absolutePath.equals(src.absolutePath, ignoreCase = true)) {
                return false
            }
            src.renameTo(target)
        } catch (_: Throwable) {
            false
        }
    }

    override fun deleteRecursive(path: String): Boolean {
        return try {
            val target = File(path)
            if (!target.exists()) return true
            deleteDirOrFile(target)
        } catch (_: Throwable) {
            false
        }
    }

    override fun mkdirs(path: String): Boolean {
        return try {
            val dir = File(path)
            if (dir.exists()) dir.isDirectory else dir.mkdirs()
        } catch (_: Throwable) {
            false
        }
    }

    override fun exists(path: String): Boolean {
        return try {
            File(path).exists()
        } catch (_: Throwable) {
            false
        }
    }

    override fun destroy() {
        exitProcess(0)
    }

    private fun copyRecursively(source: File, target: File): Boolean {
        return try {
            if (source.isDirectory) {
                if (!target.exists() && !target.mkdirs()) return false
                target.setReadable(true, false)
                target.setExecutable(true, false)
                val children = source.listFiles() ?: return true
                for (child in children) {
                    if (!copyRecursively(child, File(target, child.name))) return false
                }
                true
            } else {
                target.parentFile?.let { parent ->
                    if (!parent.exists()) parent.mkdirs()
                    parent.setReadable(true, false)
                    parent.setExecutable(true, false)
                }
                val buffer = ByteArray(64 * 1024)
                BufferedInputStream(FileInputStream(source)).use { input ->
                    BufferedOutputStream(FileOutputStream(target)).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                        }
                    }
                }
                target.setReadable(true, false)
                runCatching { target.setLastModified(source.lastModified()) }
                true
            }
        } catch (_: Throwable) {
            if (!source.isDirectory && target.exists()) runCatching { target.delete() }
            false
        }
    }

    private fun deleteDirOrFile(file: File): Boolean {
        if (file.isDirectory) {
            file.listFiles()?.forEach { child ->
                if (!deleteDirOrFile(child)) return false
            }
        }
        return file.delete()
    }

    private fun isDescendant(possibleChild: File, parent: File): Boolean {
        val p = runCatching { parent.canonicalPath }.getOrDefault(parent.absolutePath)
        val c = runCatching { possibleChild.canonicalPath }.getOrDefault(possibleChild.absolutePath)
        return c == p || c.startsWith("$p${File.separator}")
    }
}
