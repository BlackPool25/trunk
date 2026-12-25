package dev.shreyas.storageauditor.clean

/**
 * Pure rules for default Trash selections (kept free of Android classes so they are unit tested).
 * The recent-file guard keeps files changed recently out of pre-selected deletions.
 */
object PhotoPicks {
    fun isRecent(mtime: Long, cutoff: Long): Boolean = cutoff > 0L && mtime > 0L && mtime >= cutoff

    /**
     * Copies in a duplicate/similar group that should be kept by default because they changed
     * inside the recent-guard window. The keeper is never included.
     */
    fun defaultKeepExtras(files: List<Pair<Long, Long>>, keeperId: Long, cutoff: Long): Set<Long> {
        if (cutoff <= 0L) return emptySet()
        return files.filter { (id, mtime) -> id != keeperId && isRecent(mtime, cutoff) }.map { it.first }.toSet()
    }
}
