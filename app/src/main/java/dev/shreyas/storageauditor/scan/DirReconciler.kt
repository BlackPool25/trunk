package dev.shreyas.storageauditor.scan

import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.model.ProtectedKind
import dev.shreyas.storageauditor.model.Source
import dev.shreyas.storageauditor.model.SubSource

data class ExistingFile(
    val id: Long,
    val name: String,
    val size: Long,
    val alloc: Long,
    val mtimeMs: Long,
    val ctimeMs: Long,
    val inode: Long,
    val category: Category,
    val source: Source,
    val subSource: SubSource,
    val compressible: Boolean,
    val protectedKind: ProtectedKind,
    val month: Int,
)

data class FolderRef(val id: Long, val name: String)

data class FileUpdate(val id: Long, val scanned: ScannedFile)

data class DirDiff(
    val inserts: List<ScannedFile>,
    val updates: List<FileUpdate>,
    val deleteFileIds: List<Long>,
    val insertSubdirs: List<String>,
    val deleteSubdirIds: List<Long>,
)

object DirReconciler {
    private val EMPTY = DirDiff(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())

    fun diff(
        existingFiles: List<ExistingFile>,
        existingSubdirs: List<FolderRef>,
        snapshot: DirSnapshot,
    ): DirDiff {
        if (snapshot.readError) return EMPTY

        val unresolved = snapshot.unresolvedNames
        val existingFilesByName = existingFiles.associateBy { it.name }
        val scannedNames = HashSet<String>(snapshot.files.size)
        val inserts = ArrayList<ScannedFile>()
        val updates = ArrayList<FileUpdate>()

        for (scanned in snapshot.files) {
            scannedNames.add(scanned.entry.name)
            val existing = existingFilesByName[scanned.entry.name]
            if (existing == null) {
                inserts.add(scanned)
            } else if (changed(existing, scanned)) {
                updates.add(FileUpdate(existing.id, scanned))
            }
        }
        val deleteFileIds = existingFiles
            .filter { it.name !in scannedNames && it.name !in unresolved }
            .map { it.id }

        val existingSubdirsByName = existingSubdirs.associateBy { it.name }
        val scannedSubdirs = snapshot.subdirs.toHashSet()
        val insertSubdirs = snapshot.subdirs.filter { it !in existingSubdirsByName }
        val deleteSubdirIds = existingSubdirs
            .filter { it.name !in scannedSubdirs && it.name !in unresolved }
            .map { it.id }

        return DirDiff(inserts, updates, deleteFileIds, insertSubdirs, deleteSubdirIds)
    }

    private fun changed(existing: ExistingFile, scanned: ScannedFile): Boolean {
        val entry = scanned.entry
        val fileClass = scanned.fileClass
        return existing.size != entry.size ||
            existing.alloc != entry.alloc ||
            existing.mtimeMs != entry.mtimeMs ||
            existing.ctimeMs != entry.ctimeMs ||
            existing.inode != entry.inode ||
            existing.category != fileClass.category ||
            existing.source != fileClass.source ||
            existing.subSource != fileClass.subSource ||
            existing.compressible != fileClass.compressible ||
            existing.protectedKind != fileClass.protectedKind ||
            existing.month != fileClass.month
    }
}
