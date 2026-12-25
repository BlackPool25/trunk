package dev.shreyas.storageauditor.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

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
    version = 1,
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

        fun build(context: Context, name: String = "auditor.db"): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, name)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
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
