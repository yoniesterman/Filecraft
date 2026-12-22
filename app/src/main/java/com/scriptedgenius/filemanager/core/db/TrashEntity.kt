package com.scriptedgenius.filemanager.core.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "trash_bin",
    indices = [
        Index(value = ["deletedAt"])
    ]
)
data class TrashEntity(
    @PrimaryKey
    val trashPath: String,
    val originalPath: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val deletedAt: Long,
    val mimeType: String
)
