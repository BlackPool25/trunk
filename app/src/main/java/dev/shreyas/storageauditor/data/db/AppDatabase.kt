package dev.shreyas.storageauditor.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FolderEntity::class,
        FileEntity::class,
        HashEntity::class,
        ImageSignatureEntity::class,
        TrashEntity::class,
        JobEntity::class,
        JobItemEntity::class,
        ArchiveEntity::class,
        ReclaimEntity::class,
        ScanEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun folderDao(): FolderDao
    abstract fun fileDao(): FileDao
    abstract fun scanDao(): ScanDao
    abstract fun reclaimDao(): ReclaimDao
    abstract fun trashDao(): TrashDao
    abstract fun archiveDao(): ArchiveDao
    abstract fun cleanDao(): CleanDao
    abstract fun jobDao(): JobDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /**
         * v1 → v2: richer picture signatures (pHash, exposure, contrast, composite quality).
         * Signatures are derived data, so the old table is dropped and recomputed on the next
         * Clean check; files, hashes, trash, jobs and archives are untouched.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `image_signatures`")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `image_signatures` (" +
                        "`file_id` INTEGER NOT NULL, `size` INTEGER NOT NULL, `mtime` INTEGER NOT NULL, " +
                        "`dhash` INTEGER NOT NULL, `phash` INTEGER NOT NULL, `sharpness` REAL NOT NULL, " +
                        "`global_sharpness` REAL NOT NULL, `exposure` REAL NOT NULL, `contrast` REAL NOT NULL, " +
                        "`quality` REAL NOT NULL, `width` INTEGER NOT NULL, `height` INTEGER NOT NULL, " +
                        "`scan_batch` INTEGER NOT NULL, PRIMARY KEY(`file_id`), " +
                        "FOREIGN KEY(`file_id`) REFERENCES `files`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
            }
        }

        fun build(context: Context, name: String = "auditor.db"): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, name)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .addMigrations(MIGRATION_1_2)
                .build()

        fun buildInMemory(context: Context): AppDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context).also { instance = it }
            }
    }
}
