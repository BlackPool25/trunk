package dev.shreyas.storageauditor.archive

/** Pure helpers for safe, collision-free ZIP entry names. */
object ArchiveNames {
    /** Strips absolute prefixes, empty segments and "." / ".." so entries can't escape extraction folders. */
    fun sanitizeEntry(relativePath: String): String {
        val parts = relativePath.split('/', '\\').filter { it.isNotEmpty() && it != "." && it != ".." }
        return parts.joinToString("/").ifEmpty { "file" }
    }

    /** Returns [entryName] when unused, otherwise adds " (2)", " (3)"… before the extension. */
    fun uniqueEntry(used: MutableSet<String>, entryName: String): String {
        if (used.add(entryName)) return entryName
        var suffix = 2
        var candidate = withSuffix(entryName, suffix)
        while (!used.add(candidate)) {
            suffix++
            candidate = withSuffix(entryName, suffix)
        }
        return candidate
    }

    private fun withSuffix(entryName: String, suffix: Int): String {
        val slash = entryName.lastIndexOf('/')
        val dir = if (slash >= 0) entryName.substring(0, slash + 1) else ""
        val file = if (slash >= 0) entryName.substring(slash + 1) else entryName
        val dot = file.lastIndexOf('.')
        return if (dot > 0) {
            "$dir${file.substring(0, dot)} ($suffix)${file.substring(dot)}"
        } else {
            "$dir$file ($suffix)"
        }
    }
}
