package com.scriptedgenius.filemanager.core.data

import android.os.StatFs
import com.scriptedgenius.filemanager.core.db.FileIndexDao
import com.scriptedgenius.filemanager.core.db.FileIndexEntity
import com.scriptedgenius.filemanager.core.model.CategoryStat
import com.scriptedgenius.filemanager.core.model.FileCategory
import com.scriptedgenius.filemanager.core.model.FileItem
import com.scriptedgenius.filemanager.core.model.RecommendationKind
import com.scriptedgenius.filemanager.core.model.RecommendationStat
import com.scriptedgenius.filemanager.core.model.SearchSortOption
import com.scriptedgenius.filemanager.core.model.SmartFilter
import com.scriptedgenius.filemanager.core.model.SortOption
import com.scriptedgenius.filemanager.core.model.SortOrder
import com.scriptedgenius.filemanager.core.model.StorageConstants
import com.scriptedgenius.filemanager.core.model.StorageOverview
import com.scriptedgenius.filemanager.core.shizuku.ShizukuManager
import com.scriptedgenius.filemanager.core.shizuku.ShizukuStatus
import com.scriptedgenius.filemanager.core.util.Formatters
import com.scriptedgenius.filemanager.core.util.MimeHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

data class TextFileContent(
    val text: String,
    val totalBytes: Long,
    val loadedBytes: Long,
    val isTruncated: Boolean,
    val isEditable: Boolean,
    val lineCount: Int,
    val charsetName: String = "UTF-8"
)

sealed interface DirectoryLoadResult {
    data class Success(val items: List<FileItem>, val isRestricted: Boolean = false) : DirectoryLoadResult
    data class Error(val message: String, val isRestricted: Boolean = false) : DirectoryLoadResult
}

interface FileRepository {
    fun isRestrictedPath(path: String): Boolean = StorageConstants.isRestrictedPath(path)
    suspend fun stageRestrictedFileForAccess(item: FileItem, cacheDir: File): File?

    suspend fun listDirectory(
        path: String,
        showHidden: Boolean,
        sortOption: SortOption,
        sortOrder: SortOrder
    ): DirectoryLoadResult

    suspend fun getStorageOverview(): StorageOverview
    suspend fun getSiblingImages(parentPath: String, showHidden: Boolean): List<FileItem>
    suspend fun readTextFile(path: String, cacheDir: File? = null, maxBytes: Int = 2 * 1024 * 1024): Result<TextFileContent>
    suspend fun saveTextFile(path: String, content: String): Result<Unit>
    suspend fun computeFolderSizeBytes(path: String): Long

    fun observeRecentFiles(showHidden: Boolean, limit: Int = 15): Flow<List<FileItem>>
    fun observeCategoryStats(showHidden: Boolean): Flow<List<CategoryStat>>
    fun observeRecommendationStats(showHidden: Boolean): Flow<List<RecommendationStat>>
    fun observeSmartFilter(filter: SmartFilter, showHidden: Boolean): Flow<List<FileItem>>
    fun observeCategory(category: FileCategory, showHidden: Boolean): Flow<List<FileItem>>
    fun observeRecommendation(kind: RecommendationKind, showHidden: Boolean): Flow<List<FileItem>>
    fun observeSmartSearch(
        query: String,
        activeFilters: Set<SmartFilter>,
        sortOption: SearchSortOption,
        showHidden: Boolean
    ): Flow<List<FileItem>>
}

class LocalFileRepository(
    private val dao: FileIndexDao
) : FileRepository {

    private val sha256Cache = ConcurrentHashMap<String, String>()

    override suspend fun stageRestrictedFileForAccess(item: FileItem, cacheDir: File): File? {
        if (!isRestrictedPath(item.path)) return item.toFile()
        if (!ShizukuManager.isReady()) return null
        return ShizukuManager.stageFileToCache(item.path, cacheDir)
    }

    override suspend fun listDirectory(
        path: String,
        showHidden: Boolean,
        sortOption: SortOption,
        sortOrder: SortOrder
    ): DirectoryLoadResult = withContext(Dispatchers.IO) {
        val restricted = isRestrictedPath(path)
        if (restricted) {
            if (!ShizukuManager.isReady()) {
                return@withContext DirectoryLoadResult.Success(emptyList(), isRestricted = true)
            }
            val privilegedList = ShizukuManager.listFiles(path, showHidden)
                ?: return@withContext DirectoryLoadResult.Success(emptyList(), isRestricted = true)

            val mapped = privilegedList
                .map { pf ->
                    val ext = if (pf.isDirectory) "" else pf.name.substringAfterLast('.', "").lowercase()
                    FileItem(
                        path = pf.path,
                        name = pf.name,
                        parentPath = File(pf.path).parent ?: path,
                        isDirectory = pf.isDirectory,
                        sizeBytes = pf.sizeBytes,
                        lastModifiedMs = pf.lastModified,
                        extension = ext,
                        mimeType = if (pf.isDirectory) "resource/folder" else MimeHelper.detectMimeType(pf.name, ext),
                        isHidden = pf.name.startsWith(".")
                    )
                }
                .sortedWith(buildComparator(sortOption, sortOrder))

            return@withContext DirectoryLoadResult.Success(mapped, isRestricted = false)
        }

        val dir = File(path)
        if (!dir.exists()) {
            return@withContext DirectoryLoadResult.Error("Folder does not exist.")
        }
        if (!dir.isDirectory) {
            return@withContext DirectoryLoadResult.Error("Path is not a folder.")
        }

        val rawFiles = try {
            dir.listFiles()
        } catch (_: SecurityException) {
            null
        }

        if (rawFiles == null) {
            return@withContext if (!dir.canRead()) {
                DirectoryLoadResult.Success(emptyList(), isRestricted = true)
            } else {
                DirectoryLoadResult.Error("Unable to read folder contents.")
            }
        }

        val items = rawFiles
            .asSequence()
            .filter { showHidden || !it.name.startsWith(".") }
            .map { FileItem.fromFile(it) }
            .toList()
            .sortedWith(buildComparator(sortOption, sortOrder))

        DirectoryLoadResult.Success(items, isRestricted = false)
    }

    override suspend fun getStorageOverview(): StorageOverview = withContext(Dispatchers.IO) {
        runCatching {
            val stat = StatFs(StorageConstants.INTERNAL_ROOT)
            val total = stat.totalBytes
            val free = stat.availableBytes
            StorageOverview(
                totalBytes = total,
                usedBytes = (total - free).coerceAtLeast(0L),
                freeBytes = free
            )
        }.getOrDefault(StorageOverview())
    }

    override suspend fun getSiblingImages(
        parentPath: String,
        showHidden: Boolean
    ): List<FileItem> = withContext(Dispatchers.IO) {
        if (isRestrictedPath(parentPath)) {
            if (!ShizukuManager.isReady()) return@withContext emptyList()
            val privileged = ShizukuManager.listFiles(parentPath, showHidden) ?: return@withContext emptyList()
            return@withContext privileged
                .asSequence()
                .filter { !it.isDirectory }
                .map { pf ->
                    val ext = pf.name.substringAfterLast('.', "").lowercase()
                    FileItem(
                        path = pf.path,
                        name = pf.name,
                        parentPath = File(pf.path).parent ?: parentPath,
                        isDirectory = false,
                        sizeBytes = pf.sizeBytes,
                        lastModifiedMs = pf.lastModified,
                        extension = ext,
                        mimeType = MimeHelper.detectMimeType(pf.name, ext),
                        isHidden = pf.name.startsWith(".")
                    )
                }
                .filter { it.isImage }
                .sortedBy { it.name.lowercase() }
                .toList()
        }

        val dir = File(parentPath)
        val fromFs = runCatching {
            dir.listFiles()
                ?.asSequence()
                ?.filter { it.isFile && (showHidden || !it.name.startsWith(".")) }
                ?.map { FileItem.fromFile(it) }
                ?.filter { it.isImage }
                ?.sortedBy { it.name.lowercase() }
                ?.toList()
        }.getOrNull()

        if (!fromFs.isNullOrEmpty()) return@withContext fromFs

        dao.getSiblingFilesByExtension(
            parentPath = parentPath,
            extensions = StorageConstants.IMAGE_EXTENSIONS.toList()
        ).map { FileItem.fromEntity(it) }
    }

    override suspend fun readTextFile(
        path: String,
        cacheDir: File?,
        maxBytes: Int
    ): Result<TextFileContent> = withContext(Dispatchers.IO) {
        runCatching {
            val file = if (isRestrictedPath(path) && cacheDir != null) {
                ShizukuManager.stageFileToCache(path, cacheDir)
                    ?: error("Shizuku is required to read files in Android/data or Android/obb.")
            } else {
                File(path)
            }
            if (!file.exists() || !file.isFile) {
                error("File not found.")
            }
            val totalBytes = file.length()
            val bytesToRead = minOf(totalBytes, maxBytes.toLong()).toInt()
            val buffer = ByteArray(bytesToRead)
            RandomAccessFile(file, "r").use { raf ->
                if (bytesToRead > 0) raf.readFully(buffer)
            }
            val decoded = String(buffer, StandardCharsets.UTF_8)
            val isTruncated = totalBytes > maxBytes
            val isEditable = !isRestrictedPath(path) && !isTruncated && totalBytes <= 512L * 1024L && file.canWrite()
            val lines = if (decoded.isEmpty()) 1 else decoded.count { it == '\n' } + 1

            TextFileContent(
                text = decoded,
                totalBytes = totalBytes,
                loadedBytes = bytesToRead.toLong(),
                isTruncated = isTruncated,
                isEditable = isEditable,
                lineCount = lines
            )
        }
    }

    override suspend fun saveTextFile(
        path: String,
        content: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            if (!file.exists()) error("File no longer exists.")
            file.writeText(content, StandardCharsets.UTF_8)
        }
    }

    override suspend fun computeFolderSizeBytes(path: String): Long = withContext(Dispatchers.IO) {
        val root = File(path)
        if (!root.exists()) return@withContext 0L
        if (root.isFile) return@withContext root.length()
        var total = 0L
        val stack = ArrayDeque<File>()
        stack.addLast(root)
        var visited = 0
        while (stack.isNotEmpty() && visited < 5000) {
            val current = stack.removeLast()
            val children = try {
                current.listFiles()
            } catch (_: SecurityException) {
                null
            } ?: continue
            for (child in children) {
                visited++
                if (child.isDirectory) {
                    stack.addLast(child)
                } else {
                    total += child.length()
                }
            }
        }
        total
    }

    override fun observeRecentFiles(showHidden: Boolean, limit: Int): Flow<List<FileItem>> =
        dao.observeRecentFiles(includeHidden = showHidden, limit = limit)
            .map { list -> list.map { FileItem.fromEntity(it) } }
            .flowOn(Dispatchers.IO)

    override fun observeCategoryStats(showHidden: Boolean): Flow<List<CategoryStat>> {
        val downloads = dao.observeDownloadsStats(showHidden)
        val docs = dao.observeStatsByExtensions(StorageConstants.DOCUMENT_EXTENSIONS.toList(), showHidden)
        val images = dao.observeStatsByExtensions(StorageConstants.IMAGE_EXTENSIONS.toList(), showHidden)
        val audio = dao.observeStatsByExtensions(StorageConstants.AUDIO_EXTENSIONS.toList(), showHidden)
        val video = dao.observeStatsByExtensions(StorageConstants.VIDEO_EXTENSIONS.toList(), showHidden)
        val apks = dao.observeStatsByExtensions(StorageConstants.APK_EXTENSIONS.toList(), showHidden)

        return combine(
            listOf(downloads, docs, images, audio, video, apks)
        ) { stats ->
            val dl = stats[0]
            val doc = stats[1]
            val img = stats[2]
            val aud = stats[3]
            val vid = stats[4]
            val apk = stats[5]
            listOf(
                CategoryStat(FileCategory.DOWNLOADS, dl.itemCount, dl.totalBytes),
                CategoryStat(FileCategory.DOCUMENTS, doc.itemCount, doc.totalBytes),
                CategoryStat(FileCategory.IMAGES, img.itemCount, img.totalBytes),
                CategoryStat(FileCategory.AUDIO, aud.itemCount, aud.totalBytes),
                CategoryStat(FileCategory.VIDEO, vid.itemCount, vid.totalBytes),
                CategoryStat(FileCategory.APKS, apk.itemCount, apk.totalBytes),
                CategoryStat(FileCategory.INTERNAL_STORAGE, 0, 0L)
            )
        }.flowOn(Dispatchers.IO)
    }

    override fun observeRecommendationStats(showHidden: Boolean): Flow<List<RecommendationStat>> {
        val cutoffMonthMs = System.currentTimeMillis() - StorageConstants.MONTH_MS
        val largeFlow = dao.observeLargeFilesStats(StorageConstants.LARGE_FILE_THRESHOLD_BYTES, showHidden)
        val oldDlFlow = dao.observeOldDownloadsStats(cutoffMonthMs, showHidden)
        val apksFlow = dao.observeStatsByExtensions(StorageConstants.APK_EXTENSIONS.toList(), showHidden)
        val dupsFlow = observeDuplicateItems(showHidden).map { dups ->
            val groups = dups.groupBy { it.duplicateGroupTag }
            var reclaimable = 0L
            groups.values.forEach { items ->
                if (items.size > 1) {
                    reclaimable += items.drop(1).sumOf { it.sizeBytes }
                }
            }
            RecommendationStat(RecommendationKind.DUPLICATES, dups.size, reclaimable)
        }

        return combine(largeFlow, oldDlFlow, apksFlow, dupsFlow) { large, oldDl, apks, dups ->
            listOf(
                RecommendationStat(RecommendationKind.LARGE_FILES, large.itemCount, large.totalBytes),
                RecommendationStat(RecommendationKind.OLD_DOWNLOADS, oldDl.itemCount, oldDl.totalBytes),
                RecommendationStat(RecommendationKind.UNUSED_APKS, apks.itemCount, apks.totalBytes),
                dups
            )
        }.flowOn(Dispatchers.IO)
    }

    override fun observeSmartFilter(filter: SmartFilter, showHidden: Boolean): Flow<List<FileItem>> {
        val now = System.currentTimeMillis()
        val flow = when (filter) {
            SmartFilter.THIS_WEEK -> dao.observeModifiedSince(now - StorageConstants.WEEK_MS, showHidden)
            SmartFilter.MOST_RECENT -> dao.observeRecentFiles(showHidden, limit = 200)
            SmartFilter.JUST_DOWNLOADED -> dao.observeDownloads(showHidden)
            SmartFilter.DOCUMENTS -> dao.observeByExtensions(StorageConstants.DOCUMENT_EXTENSIONS.toList(), showHidden)
            SmartFilter.IMAGES -> dao.observeByExtensions(StorageConstants.IMAGE_EXTENSIONS.toList(), showHidden)
            SmartFilter.VIDEOS -> dao.observeByExtensions(StorageConstants.VIDEO_EXTENSIONS.toList(), showHidden)
            SmartFilter.APKS -> dao.observeByExtensions(StorageConstants.APK_EXTENSIONS.toList(), showHidden)
            SmartFilter.LARGE_FILES -> dao.observeLargeFiles(StorageConstants.LARGE_FILE_THRESHOLD_BYTES, showHidden)
        }
        return flow.map { rows -> rows.map { FileItem.fromEntity(it) } }.flowOn(Dispatchers.IO)
    }

    override fun observeCategory(category: FileCategory, showHidden: Boolean): Flow<List<FileItem>> {
        val flow = when (category) {
            FileCategory.DOWNLOADS -> dao.observeDownloads(showHidden)
            FileCategory.DOCUMENTS -> dao.observeByExtensions(StorageConstants.DOCUMENT_EXTENSIONS.toList(), showHidden)
            FileCategory.IMAGES -> dao.observeByExtensions(StorageConstants.IMAGE_EXTENSIONS.toList(), showHidden)
            FileCategory.AUDIO -> dao.observeByExtensions(StorageConstants.AUDIO_EXTENSIONS.toList(), showHidden)
            FileCategory.VIDEO -> dao.observeByExtensions(StorageConstants.VIDEO_EXTENSIONS.toList(), showHidden)
            FileCategory.APKS -> dao.observeByExtensions(StorageConstants.APK_EXTENSIONS.toList(), showHidden)
            FileCategory.INTERNAL_STORAGE -> dao.observeRecentFiles(showHidden, limit = 200)
        }
        return flow.map { rows -> rows.map { FileItem.fromEntity(it) } }.flowOn(Dispatchers.IO)
    }

    override fun observeRecommendation(kind: RecommendationKind, showHidden: Boolean): Flow<List<FileItem>> {
        return when (kind) {
            RecommendationKind.LARGE_FILES ->
                dao.observeLargeFiles(StorageConstants.LARGE_FILE_THRESHOLD_BYTES, showHidden)
                    .map { rows -> rows.map { FileItem.fromEntity(it) } }
            RecommendationKind.OLD_DOWNLOADS ->
                dao.observeOldDownloads(System.currentTimeMillis() - StorageConstants.MONTH_MS, showHidden)
                    .map { rows -> rows.map { FileItem.fromEntity(it) } }
            RecommendationKind.UNUSED_APKS ->
                dao.observeByExtensions(StorageConstants.APK_EXTENSIONS.toList(), showHidden)
                    .map { rows -> rows.map { FileItem.fromEntity(it) } }
            RecommendationKind.DUPLICATES -> observeDuplicateItems(showHidden)
        }.flowOn(Dispatchers.IO)
    }

    private fun observeDuplicateItems(showHidden: Boolean): Flow<List<FileItem>> {
        return dao.observeNonEmptyFilesForDuplicateScan(showHidden).map { entities ->
            // Step 1: Group by exact byte size (instant zero-I/O pre-filter)
            val sameSizeGroups = entities
                .groupBy { it.sizeBytes }
                .filter { (size, list) -> size > 0L && list.size >= 2 }

            // Step 2: Confirm with SHA-256 (or partial 2 MB hash for files > 250 MB)
            val confirmedGroups = mutableListOf<List<FileIndexEntity>>()
            for ((_, candidates) in sameSizeGroups) {
                val byHash = candidates.groupBy { entity ->
                    val cacheKey = "${entity.path}|${entity.lastModified}|${entity.sizeBytes}"
                    sha256Cache[cacheKey] ?: run {
                        val file = File(entity.path)
                        if (!file.exists() || !file.canRead()) return@groupBy null
                        val computed = if (entity.sizeBytes <= SafeFileOperations.FULL_HASH_MAX_BYTES) {
                            SafeFileOperations.computeSha256(file)
                        } else {
                            SafeFileOperations.computePartialSha256(file)
                        }
                        if (computed != null) sha256Cache[cacheKey] = computed
                        computed
                    }
                }
                byHash.forEach { (hash, matched) ->
                    if (hash != null && matched.size >= 2) {
                        confirmedGroups.add(matched)
                    }
                }
            }

            val result = mutableListOf<FileItem>()
            confirmedGroups
                .sortedByDescending { it.first().sizeBytes * it.size }
                .forEachIndexed { index, group ->
                    val tag = "SHA-256 #${index + 1}"
                    group.sortedBy { it.lastModified }.forEach { entity ->
                        result.add(FileItem.fromEntity(entity).copy(duplicateGroupTag = tag))
                    }
                }
            result
        }
    }

    override fun observeSmartSearch(
        query: String,
        activeFilters: Set<SmartFilter>,
        sortOption: SearchSortOption,
        showHidden: Boolean
    ): Flow<List<FileItem>> {
        val ftsQuery = Formatters.buildFtsPrefixQuery(query)
        val baseFlow: Flow<List<FileIndexEntity>> = if (ftsQuery.isNotEmpty()) {
            dao.searchFts(ftsQuery = ftsQuery, includeHidden = showHidden, limit = 400)
        } else {
            dao.observeAllFilesForSearch(includeHidden = showHidden)
        }

        val now = System.currentTimeMillis()
        val weekCutoff = now - StorageConstants.WEEK_MS
        val loweredQuery = query.trim().lowercase()

        return baseFlow.map { entities ->
            var items = entities.map { FileItem.fromEntity(it) }

            if (activeFilters.isNotEmpty()) {
                val typeFilters = activeFilters.intersect(
                    setOf(SmartFilter.DOCUMENTS, SmartFilter.IMAGES, SmartFilter.VIDEOS, SmartFilter.APKS)
                )
                items = items.filter { item ->
                    val matchesTime = if (SmartFilter.THIS_WEEK in activeFilters) {
                        item.lastModifiedMs >= weekCutoff
                    } else true

                    val matchesDownload = if (SmartFilter.JUST_DOWNLOADED in activeFilters) {
                        item.isInDownloads
                    } else true

                    val matchesLarge = if (SmartFilter.LARGE_FILES in activeFilters) {
                        item.sizeBytes >= StorageConstants.LARGE_FILE_THRESHOLD_BYTES
                    } else true

                    val matchesType = if (typeFilters.isNotEmpty()) {
                        typeFilters.any { f ->
                            when (f) {
                                SmartFilter.DOCUMENTS -> item.isDocument
                                SmartFilter.IMAGES -> item.isImage
                                SmartFilter.VIDEOS -> item.isVideo
                                SmartFilter.APKS -> item.isApk
                                else -> true
                            }
                        }
                    } else true

                    matchesTime && matchesDownload && matchesLarge && matchesType
                }
            }

            when (sortOption) {
                SearchSortOption.RELEVANCE -> {
                    if (loweredQuery.isBlank()) {
                        items.sortedByDescending { it.lastModifiedMs }
                    } else {
                        items.sortedWith(
                            compareByDescending<FileItem> { item ->
                                val n = item.name.lowercase()
                                when {
                                    n == loweredQuery -> 4
                                    n.startsWith(loweredQuery) -> 3
                                    n.contains(loweredQuery) -> 2
                                    else -> 1
                                }
                            }.thenByDescending { it.isDirectory }
                                .thenByDescending { it.lastModifiedMs }
                        )
                    }
                }
                SearchSortOption.NEWEST -> items.sortedByDescending { it.lastModifiedMs }
                SearchSortOption.LARGEST -> items.sortedByDescending { it.sizeBytes }
                SearchSortOption.NAME -> items.sortedBy { it.name.lowercase() }
            }
        }.flowOn(Dispatchers.IO)
    }

    private fun buildComparator(sortOption: SortOption, sortOrder: SortOrder): Comparator<FileItem> {
        val base = when (sortOption) {
            SortOption.NAME -> compareBy<FileItem> { it.name.lowercase() }
            SortOption.DATE -> compareBy<FileItem> { it.lastModifiedMs }
            SortOption.SIZE -> compareBy<FileItem> { it.sizeBytes }
            SortOption.TYPE -> compareBy<FileItem> { it.extension.lowercase() }.thenBy { it.name.lowercase() }
        }
        val ordered = if (sortOrder == SortOrder.ASC) base else base.reversed()
        return compareByDescending<FileItem> { it.isDirectory }.then(ordered)
    }
}
