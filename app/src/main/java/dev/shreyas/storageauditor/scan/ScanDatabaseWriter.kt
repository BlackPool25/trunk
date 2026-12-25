package dev.shreyas.storageauditor.scan

import androidx.room.withTransaction
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.ExistingFileRow
import dev.shreyas.storageauditor.data.db.FileEntity
import dev.shreyas.storageauditor.data.db.FolderEntity

class ScanDatabaseWriter(private val db: AppDatabase) {
    data class WriteCounters(
        val filesInserted: Int = 0,
        val filesUpdated: Int = 0,
        val filesDeleted: Int = 0,
        val foldersInserted: Int = 0,
        val foldersDeleted: Int = 0,
    ) {
        operator fun plus(other: WriteCounters): WriteCounters = WriteCounters(
            filesInserted + other.filesInserted,
            filesUpdated + other.filesUpdated,
            filesDeleted + other.filesDeleted,
            foldersInserted + other.foldersInserted,
            foldersDeleted + other.foldersDeleted,
        )
    }

    suspend fun ensureRoot(rootPath: String, name: String): Long {
        val existing = db.folderDao().findByPath(rootPath)
        if (existing != null) return existing.id
        return db.folderDao().insert(FolderEntity(parentId = null, path = rootPath, name = name))
    }

    suspend fun writeBatch(
        snapshots: List<DirSnapshot>,
        folderIds: MutableMap<String, Long>,
    ): WriteCounters = db.withTransaction {
        var counters = WriteCounters()
        for (snapshot in snapshots) {
            if (snapshot.readError) continue
            val folderId = folderIds[snapshot.dirPath] ?: ensureFolder(snapshot, folderIds)
            val existingFiles = db.fileDao().existingInFolder(folderId).map { it.toExisting() }
            val existingSubdirs = db.folderDao().childrenOf(folderId).map { FolderRef(it.id, it.name) }
            val diff = DirReconciler.diff(existingFiles, existingSubdirs, snapshot)

            if (diff.inserts.isNotEmpty()) {
                val entities = diff.inserts.map { toEntity(folderId, snapshot.dirPath, it) }
                entities.chunked(INSERT_CHUNK).forEach { db.fileDao().insertAll(it) }
                counters = counters.copy(filesInserted = counters.filesInserted + entities.size)
            }
            for (update in diff.updates) {
                val entry = update.scanned.entry
                val fileClass = update.scanned.fileClass
                db.fileDao().updateFile(
                    id = update.id,
                    name = entry.name,
                    path = "${snapshot.dirPath}/${entry.name}",
                    size = entry.size,
                    alloc = entry.alloc,
                    mtime = entry.mtimeMs,
                    ctime = entry.ctimeMs,
                    inode = entry.inode,
                    category = fileClass.category,
                    ext = fileClass.ext,
                    source = fileClass.source,
                    subSource = fileClass.subSource,
                    compressible = fileClass.compressible,
                    protectedKind = fileClass.protectedKind,
                    month = fileClass.month,
                )
                counters = counters.copy(filesUpdated = counters.filesUpdated + 1)
            }
            diff.deleteFileIds.chunked(INSERT_CHUNK).forEach { ids ->
                db.fileDao().deleteByIds(ids)
                counters = counters.copy(filesDeleted = counters.filesDeleted + ids.size)
            }
            if (diff.insertSubdirs.isNotEmpty()) {
                val paths = diff.insertSubdirs.map { "${snapshot.dirPath}/$it" }
                val rows = diff.insertSubdirs.map { FolderEntity(parentId = folderId, path = "${snapshot.dirPath}/$it", name = it) }
                val ids = db.folderDao().insertAll(rows)
                ids.forEachIndexed { index, id -> folderIds[paths[index]] = id }
                counters = counters.copy(foldersInserted = counters.foldersInserted + ids.size)
            }
            for (rootId in diff.deleteSubdirIds) {
                val deletedIds = deleteFolderSubtree(rootId)
                if (deletedIds.isNotEmpty()) {
                    val deletedSet = deletedIds.toHashSet()
                    val entries = folderIds.entries.iterator()
                    while (entries.hasNext()) {
                        if (entries.next().value in deletedSet) entries.remove()
                    }
                    counters = counters.copy(foldersDeleted = counters.foldersDeleted + deletedIds.size)
                }
            }
        }
        counters
    }

    suspend fun rollup(): Int = db.withTransaction {
        val rows = db.folderDao().rollupRows()
        val direct = db.fileDao().directTotalsByFolder().associateBy { it.folderId }
        val inputs = rows.map { row ->
            val totals = direct[row.id]
            RollupCalculator.Input(row.id, row.parentId, totals?.ownAlloc ?: 0L, totals?.fileCount ?: 0)
        }
        val outputs = RollupCalculator.compute(inputs)
        var updated = 0
        for (stored in db.folderDao().statsRows()) {
            val output = outputs[stored.id] ?: continue
            val totals = direct[stored.id]
            val ownAlloc = totals?.ownAlloc ?: 0L
            val directCount = totals?.fileCount ?: 0
            val changed = stored.alloc != output.alloc ||
                stored.ownAlloc != ownAlloc ||
                stored.fileCount != output.fileCount ||
                stored.directFileCount != directCount ||
                stored.childDirCount != output.childDirCount
            if (changed) {
                db.folderDao().updateRollup(stored.id, output.alloc, ownAlloc, output.fileCount, directCount, output.childDirCount)
                updated++
            }
        }
        updated
    }

    private suspend fun ensureFolder(snapshot: DirSnapshot, folderIds: MutableMap<String, Long>): Long {
        val existing = db.folderDao().findByPath(snapshot.dirPath)
        if (existing != null) {
            folderIds[snapshot.dirPath] = existing.id
            return existing.id
        }
        val parentId = snapshot.parentPath?.let { parentPath ->
            folderIds[parentPath] ?: db.folderDao().findByPath(parentPath)?.id
        }
        val id = db.folderDao().insert(FolderEntity(parentId = parentId, path = snapshot.dirPath, name = snapshot.name))
        folderIds[snapshot.dirPath] = id
        return id
    }

    private suspend fun deleteFolderSubtree(rootId: Long): List<Long> {
        val collected = ArrayList<Long>()
        val queue = ArrayDeque<Long>()
        queue.add(rootId)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            collected.add(current)
            queue.addAll(db.folderDao().childIds(current))
        }
        for (id in collected.asReversed()) db.folderDao().deleteById(id)
        return collected
    }

    private fun toEntity(folderId: Long, dirPath: String, scanned: ScannedFile): FileEntity {
        val entry = scanned.entry
        val fileClass = scanned.fileClass
        return FileEntity(
            folderId = folderId,
            name = entry.name,
            path = "$dirPath/${entry.name}",
            size = entry.size,
            alloc = entry.alloc,
            mtime = entry.mtimeMs,
            ctime = entry.ctimeMs,
            inode = entry.inode,
            category = fileClass.category,
            ext = fileClass.ext,
            source = fileClass.source,
            subSource = fileClass.subSource,
            compressible = fileClass.compressible,
            protectedKind = fileClass.protectedKind,
            month = fileClass.month,
        )
    }

    private fun ExistingFileRow.toExisting(): ExistingFile = ExistingFile(
        id = id,
        name = name,
        size = size,
        alloc = alloc,
        mtimeMs = mtime,
        ctimeMs = ctime,
        inode = inode,
        category = category,
        source = source,
        subSource = subSource,
        compressible = compressible,
        protectedKind = protectedKind,
        month = month,
    )

    private companion object {
        const val INSERT_CHUNK = 500
    }
}
