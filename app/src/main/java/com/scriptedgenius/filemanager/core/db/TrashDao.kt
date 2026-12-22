package com.scriptedgenius.filemanager.core.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TrashDao {

    @Query("SELECT * FROM trash_bin ORDER BY deletedAt DESC")
    fun observeAll(): Flow<List<TrashEntity>>

    @Query("SELECT COUNT(*) FROM trash_bin")
    fun observeCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM trash_bin")
    fun observeTotalBytes(): Flow<Long>

    @Query("SELECT * FROM trash_bin WHERE deletedAt < :cutoffMs")
    suspend fun getOlderThan(cutoffMs: Long): List<TrashEntity>

    @Query("SELECT * FROM trash_bin")
    suspend fun getAllSnapshot(): List<TrashEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: TrashEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<TrashEntity>)

    @Query("DELETE FROM trash_bin WHERE trashPath = :trashPath")
    suspend fun deleteByPath(trashPath: String)

    @Query("DELETE FROM trash_bin WHERE trashPath IN (:paths)")
    suspend fun deleteByPaths(paths: List<String>)

    @Query("DELETE FROM trash_bin")
    suspend fun clearAll()
}
