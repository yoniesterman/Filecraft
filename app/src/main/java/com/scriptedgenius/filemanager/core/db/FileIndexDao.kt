package com.scriptedgenius.filemanager.core.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class CategoryStatRow(
    val itemCount: Int,
    val totalBytes: Long
)

data class DuplicateGroupKey(
    val sizeBytes: Long,
    val normalizedName: String,
    val matchCount: Int
)

@Dao
interface FileIndexDao {

    @Query("SELECT path, lastModified, sizeBytes FROM file_index")
    suspend fun getAllSnapshotMeta(): List<IndexMetaTuple>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<FileIndexEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: FileIndexEntity)

    @Query("DELETE FROM file_index WHERE path IN (:paths)")
    suspend fun deleteByPaths(paths: List<String>)

    @Query("DELETE FROM file_index WHERE path = :path OR path LIKE :prefix")
    suspend fun deleteTree(path: String, prefix: String)

    @Query("DELETE FROM file_index")
    suspend fun clearAll()

    @Transaction
    suspend fun applyIncrementalDiff(
        toUpsert: List<FileIndexEntity>,
        toDelete: List<String>
    ) {
        if (toDelete.isNotEmpty()) {
            toDelete.chunked(500).forEach { chunk ->
                deleteByPaths(chunk)
            }
        }
        if (toUpsert.isNotEmpty()) {
            toUpsert.chunked(500).forEach { chunk ->
                upsertAll(chunk)
            }
        }
    }

    @Query("SELECT COUNT(*) FROM file_index WHERE isDirectory = 0")
    fun observeTotalFileCount(): Flow<Int>

    @Query(
        """
        SELECT f.* FROM file_index f
        INNER JOIN file_index_fts fts ON f.rowid = fts.rowid
        WHERE file_index_fts MATCH :ftsQuery
          AND (:includeHidden = 1 OR f.name NOT LIKE '.%')
        ORDER BY f.isDirectory DESC, f.lastModified DESC
        LIMIT :limit
        """
    )
    fun searchFts(
        ftsQuery: String,
        includeHidden: Boolean,
        limit: Int = 300
    ): Flow<List<FileIndexEntity>>

    @Query(
        """
        SELECT * FROM file_index
        WHERE (:includeHidden = 1 OR name NOT LIKE '.%')
          AND isDirectory = 0
        ORDER BY lastModified DESC
        LIMIT :limit
        """
    )
    fun observeRecentFiles(
        includeHidden: Boolean,
        limit: Int = 15
    ): Flow<List<FileIndexEntity>>

    @Query(
        """
        SELECT * FROM file_index
        WHERE (:includeHidden = 1 OR name NOT LIKE '.%')
          AND isDirectory = 0
          AND lastModified >= :sinceMs
        ORDER BY lastModified DESC
        LIMIT 300
        """
    )
    fun observeModifiedSince(
        sinceMs: Long,
        includeHidden: Boolean
    ): Flow<List<FileIndexEntity>>

    @Query(
        """
        SELECT * FROM file_index
        WHERE (:includeHidden = 1 OR name NOT LIKE '.%')
          AND isDirectory = 0
          AND isInDownloads = 1
        ORDER BY lastModified DESC
        LIMIT 500
        """
    )
    fun observeDownloads(includeHidden: Boolean): Flow<List<FileIndexEntity>>

    @Query(
        """
        SELECT * FROM file_index
        WHERE (:includeHidden = 1 OR name NOT LIKE '.%')
          AND isDirectory = 0
          AND extension IN (:extensions)
        ORDER BY lastModified DESC
        LIMIT 1000
        """
    )
    fun observeByExtensions(
        extensions: List<String>,
        includeHidden: Boolean
    ): Flow<List<FileIndexEntity>>

    @Query(
        """
        SELECT * FROM file_index
        WHERE (:includeHidden = 1 OR name NOT LIKE '.%')
          AND isDirectory = 0
          AND sizeBytes >= :minBytes
        ORDER BY sizeBytes DESC
        LIMIT 500
        """
    )
    fun observeLargeFiles(
        minBytes: Long,
        includeHidden: Boolean
    ): Flow<List<FileIndexEntity>>

    @Query(
        """
        SELECT * FROM file_index
        WHERE (:includeHidden = 1 OR name NOT LIKE '.%')
          AND isDirectory = 0
          AND isInDownloads = 1
          AND lastModified < :olderThanMs
        ORDER BY lastModified ASC
        LIMIT 500
        """
    )
    fun observeOldDownloads(
        olderThanMs: Long,
        includeHidden: Boolean
    ): Flow<List<FileIndexEntity>>

    @Query(
        """
        SELECT * FROM file_index
        WHERE (:includeHidden = 1 OR name NOT LIKE '.%')
          AND isDirectory = 0
          AND sizeBytes > 0
        ORDER BY sizeBytes DESC
        LIMIT 4000
        """
    )
    fun observeNonEmptyFilesForDuplicateScan(includeHidden: Boolean): Flow<List<FileIndexEntity>>

    @Query(
        """
        SELECT COUNT(*) AS itemCount, COALESCE(SUM(sizeBytes), 0) AS totalBytes
        FROM file_index
        WHERE (:includeHidden = 1 OR name NOT LIKE '.%')
          AND isDirectory = 0
          AND extension IN (:extensions)
        """
    )
    fun observeStatsByExtensions(
        extensions: List<String>,
        includeHidden: Boolean
    ): Flow<CategoryStatRow>

    @Query(
        """
        SELECT COUNT(*) AS itemCount, COALESCE(SUM(sizeBytes), 0) AS totalBytes
        FROM file_index
        WHERE (:includeHidden = 1 OR name NOT LIKE '.%')
          AND isDirectory = 0
          AND isInDownloads = 1
        """
    )
    fun observeDownloadsStats(includeHidden: Boolean): Flow<CategoryStatRow>

    @Query(
        """
        SELECT COUNT(*) AS itemCount, COALESCE(SUM(sizeBytes), 0) AS totalBytes
        FROM file_index
        WHERE (:includeHidden = 1 OR name NOT LIKE '.%')
          AND isDirectory = 0
          AND sizeBytes >= :minBytes
        """
    )
    fun observeLargeFilesStats(
        minBytes: Long,
        includeHidden: Boolean
    ): Flow<CategoryStatRow>

    @Query(
        """
        SELECT COUNT(*) AS itemCount, COALESCE(SUM(sizeBytes), 0) AS totalBytes
        FROM file_index
        WHERE (:includeHidden = 1 OR name NOT LIKE '.%')
          AND isDirectory = 0
          AND isInDownloads = 1
          AND lastModified < :olderThanMs
        """
    )
    fun observeOldDownloadsStats(
        olderThanMs: Long,
        includeHidden: Boolean
    ): Flow<CategoryStatRow>

    @Query(
        """
        SELECT * FROM file_index
        WHERE (:includeHidden = 1 OR name NOT LIKE '.%')
          AND isDirectory = 0
        ORDER BY lastModified DESC
        LIMIT 2000
        """
    )
    fun observeAllFilesForSearch(includeHidden: Boolean): Flow<List<FileIndexEntity>>

    @Query(
        """
        SELECT * FROM file_index
        WHERE parentPath = :parentPath
          AND isDirectory = 0
          AND extension IN (:extensions)
        ORDER BY name ASC
        """
    )
    suspend fun getSiblingFilesByExtension(
        parentPath: String,
        extensions: List<String>
    ): List<FileIndexEntity>
}

data class IndexMetaTuple(
    val path: String,
    val lastModified: Long,
    val sizeBytes: Long
)
