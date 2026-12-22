package com.scriptedgenius.filemanager.core.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FileIndexEntity::class,
        FileIndexFts::class,
        TrashEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun fileIndexDao(): FileIndexDao
    abstract fun trashDao(): TrashDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `trash_bin` (
                        `trashPath` TEXT NOT NULL,
                        `originalPath` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `isDirectory` INTEGER NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `deletedAt` INTEGER NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        PRIMARY KEY(`trashPath`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_trash_bin_deletedAt` ON `trash_bin` (`deletedAt`)"
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "folio_file_index.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
