package com.scriptedgenius.filemanager.core.db

import androidx.room.Entity
import androidx.room.Fts4

@Fts4(contentEntity = FileIndexEntity::class)
@Entity(tableName = "file_index_fts")
data class FileIndexFts(
    val name: String,
    val extension: String,
    val parentPath: String
)
