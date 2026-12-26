package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        NoteEntity::class,
        DriveFolderEntity::class,
        DriveItemEntity::class,
        ScanFolderEntity::class,
        ScanDocumentEntity::class,
        SyncQueueEntity::class,
    ],
    version = 6,
    exportSchema = false,
)
abstract class WorkshopDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun driveFolderDao(): DriveFolderDao
    abstract fun driveItemDao(): DriveItemDao
    abstract fun scanFolderDao(): ScanFolderDao
    abstract fun scanDocumentDao(): ScanDocumentDao
    abstract fun syncQueueDao(): SyncQueueDao

    companion object {
        @Volatile
        private var INSTANCE: WorkshopDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE drive_folders ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE drive_folders ADD COLUMN googleDriveFileId TEXT")
                db.execSQL("ALTER TABLE drive_folders ADD COLUMN syncedAt INTEGER")
                db.execSQL("ALTER TABLE drive_folders ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE drive_items ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE scan_documents ADD COLUMN pdfPath TEXT")
                db.execSQL("ALTER TABLE scan_documents ADD COLUMN pdfSizeBytes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE scan_documents ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE scan_documents ADD COLUMN googleDriveFileId TEXT")
                db.execSQL("ALTER TABLE scan_documents ADD COLUMN syncedAt INTEGER")
                db.execSQL("ALTER TABLE scan_documents ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_queue` (
                        `syncKey` TEXT NOT NULL,
                        `itemType` TEXT NOT NULL,
                        `localId` INTEGER NOT NULL,
                        `syncUuid` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `retryCount` INTEGER NOT NULL,
                        `nextRetryAt` INTEGER NOT NULL,
                        `lastError` TEXT,
                        `enqueuedAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`syncKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN isChecklist INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE notes ADD COLUMN folderId INTEGER")
                db.execSQL("ALTER TABLE notes ADD COLUMN isTrashed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE notes ADD COLUMN trashedAt INTEGER")
                db.execSQL("ALTER TABLE drive_folders ADD COLUMN isTrashed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE drive_folders ADD COLUMN trashedAt INTEGER")
                db.execSQL("ALTER TABLE drive_items ADD COLUMN isTrashed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE drive_items ADD COLUMN trashedAt INTEGER")
                db.execSQL("ALTER TABLE scan_documents ADD COLUMN isTrashed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE scan_documents ADD COLUMN trashedAt INTEGER")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN photoPaths TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING'")
                db.execSQL(
                    "UPDATE notes SET syncStatus = 'SYNCED' WHERE googleDriveFileId IS NOT NULL AND updatedAt <= COALESCE(syncedAt, 0)"
                )
                db.execSQL("ALTER TABLE drive_folders ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING'")
                db.execSQL(
                    "UPDATE drive_folders SET syncStatus = 'SYNCED' WHERE googleDriveFileId IS NOT NULL AND updatedAt <= COALESCE(syncedAt, 0)"
                )
                db.execSQL("ALTER TABLE drive_items ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING'")
                db.execSQL(
                    "UPDATE drive_items SET syncStatus = 'SYNCED' WHERE googleDriveFileId IS NOT NULL AND updatedAt <= COALESCE(syncedAt, 0)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `scan_folders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `parentId` INTEGER,
                        `colorKey` TEXT NOT NULL,
                        `syncUuid` TEXT NOT NULL,
                        `isTrashed` INTEGER NOT NULL,
                        `trashedAt` INTEGER,
                        `googleDriveFileId` TEXT,
                        `syncedAt` INTEGER,
                        `syncStatus` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `scan_documents_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `pdfPath` TEXT NOT NULL,
                        `pdfSizeBytes` INTEGER NOT NULL,
                        `filterMode` TEXT NOT NULL,
                        `pageCount` INTEGER NOT NULL,
                        `folderId` INTEGER,
                        `detectedTitle` TEXT NOT NULL,
                        `isTrashed` INTEGER NOT NULL,
                        `trashedAt` INTEGER,
                        `syncUuid` TEXT NOT NULL,
                        `googleDriveFileId` TEXT,
                        `syncedAt` INTEGER,
                        `syncStatus` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    INSERT INTO `scan_documents_new` (
                        `id`, `title`, `pdfPath`, `pdfSizeBytes`, `filterMode`, `pageCount`,
                        `folderId`, `detectedTitle`, `isTrashed`, `trashedAt`, `syncUuid`,
                        `googleDriveFileId`, `syncedAt`, `syncStatus`, `createdAt`, `updatedAt`
                    )
                    SELECT
                        `id`,
                        CASE WHEN lower(`title`) LIKE '%.pdf' THEN `title` ELSE `title` || '.pdf' END,
                        COALESCE(`pdfPath`, ''),
                        CASE WHEN `pdfSizeBytes` > 0 THEN `pdfSizeBytes` ELSE `sizeBytes` END,
                        `filterMode`,
                        `pageCount`,
                        NULL,
                        '',
                        `isTrashed`,
                        `trashedAt`,
                        `syncUuid`,
                        `googleDriveFileId`,
                        `syncedAt`,
                        CASE WHEN `googleDriveFileId` IS NOT NULL AND `updatedAt` <= COALESCE(`syncedAt`, 0) THEN 'SYNCED' ELSE 'PENDING' END,
                        `createdAt`,
                        `updatedAt`
                    FROM `scan_documents`
                    WHERE COALESCE(`pdfPath`, '') != ''
                    """.trimIndent()
                )

                db.execSQL("DROP TABLE `scan_documents`")
                db.execSQL("ALTER TABLE `scan_documents_new` RENAME TO `scan_documents`")
            }
        }

        fun getInstance(context: Context): WorkshopDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WorkshopDatabase::class.java,
                    "mehbub_kormoshala.db",
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
