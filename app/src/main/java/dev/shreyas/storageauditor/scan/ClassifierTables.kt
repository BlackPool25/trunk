package dev.shreyas.storageauditor.scan

import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.model.Source

internal object ClassifierTables {
    val EXTENSIONS: Map<String, Category> = buildMap {
        listOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp", "avif", "dng").forEach { put(it, Category.IMAGE) }
        listOf("mp4", "mkv", "mov", "webm", "3gp", "m4v", "avi").forEach { put(it, Category.VIDEO) }
        listOf("mp3", "aac", "m4a", "ogg", "opus", "wav", "flac", "amr").forEach { put(it, Category.AUDIO) }
        listOf(
            "pdf", "txt", "md", "csv", "json", "xml", "log", "html", "htm", "svg", "rtf",
            "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "epub",
        ).forEach { put(it, Category.DOCUMENT) }
        listOf("apk", "xapk", "apks").forEach { put(it, Category.APK) }
        listOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz").forEach { put(it, Category.ARCHIVE) }
    }

    val COMPRESSIBLE: Set<String> = setOf(
        "txt", "md", "csv", "json", "xml", "log", "html", "htm", "svg", "rtf", "pdf", "wav",
    )

    val WHATSAPP_FOLDERS: Map<String, Source> = mapOf(
        "WhatsApp Images" to Source.WHATSAPP_IMAGE,
        "WhatsApp Video" to Source.WHATSAPP_VIDEO,
        "WhatsApp Voice Notes" to Source.WHATSAPP_VOICE,
        "WhatsApp Audio" to Source.WHATSAPP_AUDIO,
        "WhatsApp Documents" to Source.WHATSAPP_DOC,
        "WhatsApp Stickers" to Source.WHATSAPP_STICKER,
        "WhatsApp Animated Gifs" to Source.WHATSAPP_GIF,
    )
}
