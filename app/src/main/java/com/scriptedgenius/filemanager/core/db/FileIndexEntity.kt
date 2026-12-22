package com.scriptedgenius.filemanager.core.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "file_index",
    indices = [
        Index(value = ["parentPath"]),
        Index(value = ["extension"]),
        Index(value = ["lastModified"]),
        Index(value = ["sizeBytes"]),
        Index(value = ["isInDownloads"])
    ]
)
data class FileIndexEntity(
    @PrimaryKey
    val path: String,
    val name: String,
    val parentPath: String,
    val extension: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val isDirectory: Boolean,
    val mimeType: String,
    val isInDownloads: Boolean
)
