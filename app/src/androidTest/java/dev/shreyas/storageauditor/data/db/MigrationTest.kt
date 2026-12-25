package dev.shreyas.storageauditor.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    private fun seedVersion1(name: String) {
        val db = helper.createDatabase(name, 1)
        db.execSQL(
            "INSERT INTO folders (id, parent_id, path, name, alloc, own_alloc, file_count, direct_file_count, child_dir_count, protected) " +
                "VALUES (1, NULL, '/storage/emulated/0', 'storage', 100, 100, 1, 1, 0, 0)",
        )
        db.execSQL(
            "INSERT INTO files (id, folder_id, name, path, size, alloc, mtime, ctime, inode, category, ext, source, sub_source, " +
                "compressible, protected_kind, month) VALUES (1, 1, 'a.jpg', '/storage/emulated/0/a.jpg', 100, 100, 1000, 1000, 7, " +
                "'IMAGE', 'jpg', 'OTHER', 'NONE', 0, 'NONE', 202501)",
        )
        db.execSQL("INSERT INTO hashes (file_id, algo, size, mtime, head_len) VALUES (1, 1, 100, 1000, 65536)")
        db.execSQL(
            "INSERT INTO image_signatures (file_id, size, mtime, dhash, sharpness, width, height, scan_batch) " +
                "VALUES (1, 100, 1000, 42, 1.5, 100, 100, 1)",
        )
        db.close()
    }

    @Test fun migrate1To2_rebuildsImageSignaturesAndKeepsFilesAndHashes() {
        val name = "migration-1-2.db"
        seedVersion1(name)
        val db = helper.runMigrationsAndValidate(name, 2, true, AppDatabase.MIGRATION_1_2)
        db.query("SELECT COUNT(*) FROM files").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        db.query("SELECT COUNT(*) FROM hashes").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        db.query("SELECT COUNT(*) FROM image_signatures").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        // The rebuilt table accepts the richer signature row and keeps the file foreign key.
        db.execSQL(
            "INSERT INTO image_signatures (file_id, size, mtime, dhash, phash, sharpness, global_sharpness, exposure, contrast, " +
                "quality, width, height, scan_batch) VALUES (1, 100, 1000, 42, 7, 0.6, 0.5, 0.8, 0.2, 70.5, 100, 100, 2)",
        )
        db.query("SELECT phash, quality FROM image_signatures").use { c ->
            c.moveToFirst()
            assertEquals(7L, c.getLong(0))
            assertEquals(70.5, c.getDouble(1), 0.001)
        }
        db.close()
    }
}
