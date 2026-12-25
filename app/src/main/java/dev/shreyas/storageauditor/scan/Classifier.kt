package dev.shreyas.storageauditor.scan

import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.model.ProtectedKind
import dev.shreyas.storageauditor.model.Source
import dev.shreyas.storageauditor.model.SubSource
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

data class FileClass(
    val category: Category,
    val ext: String,
    val source: Source,
    val subSource: SubSource,
    val compressible: Boolean,
    val protectedKind: ProtectedKind,
    val month: Int,
)

object Classifier {
    private val MSGSTORE_BACKUP = Regex("^msgstore(-\\d{4}-\\d{2}-\\d{2}\\.\\d+)?\\.db\\.crypt\\d*$")
    private val WHATSAPP_MEDIA_ROOT = Regex("^Android/media/(com\\.whatsapp(?:\\.w4b)?)/(?:WhatsApp|WhatsApp Business)/Media/(.*)$")
    private val LEGACY_ROOTS = listOf("WhatsApp/Media/", "WhatsApp Business/Media/")

    fun classify(
        relativePath: String,
        name: String,
        mtimeMs: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): FileClass {
        val dot = name.lastIndexOf('.')
        val ext = if (dot > 0 && dot < name.length - 1) name.substring(dot + 1).lowercase(Locale.ROOT) else ""
        val category = ClassifierTables.EXTENSIONS[ext] ?: Category.OTHER
        val compressible = ext in ClassifierTables.COMPRESSIBLE
        val month = Instant.ofEpochMilli(mtimeMs).atZone(zone).let { it.year * 100 + it.monthValue }
        val relative = relativePath.trim('/')

        val isBackup = isWhatsAppBackup(relative, name)
        var source = Source.OTHER
        var subSource = SubSource.NONE
        var protectedKind = ProtectedKind.NONE

        if (isBackup) {
            source = Source.WHATSAPP_BACKUP
            subSource = SubSource.BACKUP
            protectedKind = ProtectedKind.WHATSAPP_BACKUP
        } else {
            val afterMedia = whatsAppMediaTail(relative)
            if (afterMedia != null) {
                val segments = afterMedia.split('/')
                when (val first = segments.firstOrNull().orEmpty()) {
                    ".Statuses" -> {
                        source = Source.WHATSAPP_STATUS
                        subSource = SubSource.STATUSES
                    }
                    ".Thumbnails" -> {
                        source = Source.WHATSAPP_OTHER
                        subSource = SubSource.THUMBNAILS
                    }
                    else -> {
                        source = ClassifierTables.WHATSAPP_FOLDERS[first] ?: Source.WHATSAPP_OTHER
                        if (segments.size > 1 && segments[1] == "Sent") subSource = SubSource.SENT
                    }
                }
            }
        }
        return FileClass(category, ext, source, subSource, compressible, protectedKind, month)
    }

    private fun isWhatsAppBackup(relative: String, name: String): Boolean {
        val wrapped = "/$relative/"
        val inDatabases = wrapped.contains("/WhatsApp/Databases/") || wrapped.contains("/WhatsApp Business/Databases/")
        val msgstoreCrypt = MSGSTORE_BACKUP.matches(name)
        return inDatabases || msgstoreCrypt
    }

    private fun whatsAppMediaTail(relative: String): String? {
        val match = WHATSAPP_MEDIA_ROOT.find(relative) ?: return legacyTail(relative)
        return match.groupValues[2]
    }

    private fun legacyTail(relative: String): String? {
        for (root in LEGACY_ROOTS) {
            if (relative.startsWith(root)) return relative.removePrefix(root)
        }
        return null
    }
}
