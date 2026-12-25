package dev.shreyas.storageauditor.scan

import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.model.EntryKind
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

class ScanWalker(
    private val statProvider: StatProvider,
    root: String,
    private val workers: Int = defaultWorkers(),
    private val excluded: (relativePath: String) -> Boolean = { SafePaths.isExcludedRelative(it) },
) {
    private val normalizedRoot: String = SafePaths.normalize(root)

    fun snapshots(): Flow<DirSnapshot> = channelFlow {
        // Unbounded: directory paths are short strings, and workers must never block enqueueing
        // children while they are the only consumers of the same queue.
        val work = Channel<String>(capacity = Channel.UNLIMITED)
        val pending = AtomicInteger(1)
        work.trySend(normalizedRoot)
        repeat(workers.coerceAtLeast(1)) {
            launch {
                for (dirPath in work) {
                    val snapshot = scanDirectory(dirPath)
                    send(snapshot)
                    for (sub in snapshot.subdirs) {
                        val childPath = if (dirPath == "/") "/$sub" else "$dirPath/$sub"
                        pending.incrementAndGet()
                        work.trySend(childPath)
                    }
                    if (pending.decrementAndGet() == 0) work.close()
                }
            }
        }
    }

    private fun scanDirectory(dirPath: String): DirSnapshot {
        val relativeDir = if (dirPath == normalizedRoot) "" else SafePaths.relativeTo(dirPath, normalizedRoot)
        val name = if (relativeDir.isEmpty()) {
            normalizedRoot.substringAfterLast('/').ifEmpty { normalizedRoot }
        } else {
            relativeDir.substringAfterLast('/')
        }
        val parentPath = if (relativeDir.isEmpty()) null else dirPath.substringBeforeLast('/').ifEmpty { "/" }
        val names = statProvider.list(dirPath)
            ?: return DirSnapshot(dirPath, parentPath, name, emptyList(), emptyList(), readError = true)

        val files = ArrayList<ScannedFile>(names.size)
        val subdirs = ArrayList<String>()
        val unresolved = HashSet<String>()
        for (childName in names) {
            val childPath = if (dirPath == "/") "/$childName" else "$dirPath/$childName"
            val relativeChild = if (relativeDir.isEmpty()) childName else "$relativeDir/$childName"
            val stat = statProvider.lstat(childPath)
            if (stat == null) {
                unresolved.add(childName)
                continue
            }
            if (stat.isSymlink) continue
            if (stat.isDir) {
                if (!excluded(relativeChild)) subdirs.add(childName)
            } else if (stat.isRegularFile) {
                val entry = DirEntry(
                    name = childName,
                    kind = EntryKind.FILE,
                    size = stat.size,
                    alloc = stat.alloc,
                    mtimeMs = stat.mtimeMs,
                    ctimeMs = stat.ctimeMs,
                    inode = stat.inode,
                    nlink = stat.nlink,
                )
                files.add(ScannedFile(entry, Classifier.classify(relativeChild, childName, stat.mtimeMs)))
            }
        }
        return DirSnapshot(dirPath, parentPath, name, files, subdirs, unresolvedNames = unresolved)
    }

    companion object {
        fun defaultWorkers(): Int = minOf(8, maxOf(3, Runtime.getRuntime().availableProcessors()))
    }
}
