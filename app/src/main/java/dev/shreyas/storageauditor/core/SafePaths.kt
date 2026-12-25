package dev.shreyas.storageauditor.core

object SafePaths {
    val EXCLUDED_RELATIVE_PREFIXES: List<String> = listOf(
        "Android/data",
        "Android/obb",
        "Android/sandbox",
        "LOST.DIR",
        ".android_secure",
        "\$RECYCLE.BIN",
        "System Volume Information",
    )

    fun normalize(path: String): String {
        val absolute = path.startsWith("/")
        val parts = ArrayDeque<String>()
        for (segment in path.split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> {
                    if (parts.isNotEmpty() && parts.last() != "..") {
                        parts.removeLast()
                    } else if (!absolute) {
                        parts.addLast("..")
                    }
                }
                else -> parts.addLast(segment)
            }
        }
        val joined = parts.joinToString("/")
        return if (absolute) "/$joined" else joined.ifEmpty { "." }
    }

    fun isUnderRoot(path: String, root: String): Boolean {
        val normalizedPath = normalize(path)
        val normalizedRoot = normalize(root)
        if (normalizedRoot == "/") return normalizedPath.startsWith("/")
        return normalizedPath == normalizedRoot || normalizedPath.startsWith("$normalizedRoot/")
    }

    fun relativeTo(path: String, root: String): String {
        val normalizedPath = normalize(path)
        val normalizedRoot = normalize(root)
        if (normalizedRoot == "/") {
            require(normalizedPath.startsWith("/")) { "$path is not under $root" }
            return normalizedPath.removePrefix("/")
        }
        if (normalizedPath == normalizedRoot) return ""
        require(normalizedPath.startsWith("$normalizedRoot/")) { "$path is not under $root" }
        return normalizedPath.substring(normalizedRoot.length + 1)
    }

    fun isExcludedRelative(relPath: String): Boolean {
        val relative = relPath.trim('/')
        if (relative.isEmpty()) return false
        return EXCLUDED_RELATIVE_PREFIXES.any { prefix -> relative == prefix || relative.startsWith("$prefix/") }
    }

    fun isOwnAppDir(relPath: String, appPackage: String): Boolean {
        val relative = relPath.trim('/')
        val prefix = "Android/media/$appPackage"
        return relative == prefix || relative.startsWith("$prefix/")
    }
}
