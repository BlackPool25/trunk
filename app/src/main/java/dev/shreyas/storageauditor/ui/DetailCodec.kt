package dev.shreyas.storageauditor.ui

import dev.shreyas.storageauditor.clean.SuggestionKind
import dev.shreyas.storageauditor.model.Category
import java.net.URLDecoder
import java.net.URLEncoder

/** Screens pushed on top of the current tab. */
internal sealed interface DetailScreen {
    data class CategoryDetail(val category: Category) : DetailScreen
    data class FolderDetail(val path: String) : DetailScreen
    data object Basket : DetailScreen
    data object Settings : DetailScreen
    data class Suggestion(val kind: SuggestionKind) : DetailScreen
    data object Duplicates : DetailScreen
    data object SimilarPhotos : DetailScreen
    data object BlurryPhotos : DetailScreen
    data object WhatsApp : DetailScreen
    data object PeriodArchive : DetailScreen
    data class Job(val id: Long?) : DetailScreen
    data object CompressPhotos : DetailScreen
    data object CompressAudio : DetailScreen
    data object CompressVideos : DetailScreen
    data object Archives : DetailScreen
    data class ArchiveDetail(val zipPath: String) : DetailScreen
    data object AppCaches : DetailScreen
}

/** Encodes the open detail screens as short strings so the back stack survives rotation. */
internal object DetailCodec {
    fun encode(screen: DetailScreen): String = when (screen) {
        is DetailScreen.CategoryDetail -> "category:${screen.category.name}"
        is DetailScreen.FolderDetail -> "folder:${enc(screen.path)}"
        DetailScreen.Basket -> "basket"
        DetailScreen.Settings -> "settings"
        is DetailScreen.Suggestion -> "suggestion:${screen.kind.name}"
        DetailScreen.Duplicates -> "duplicates"
        DetailScreen.SimilarPhotos -> "similar"
        DetailScreen.BlurryPhotos -> "blurry"
        DetailScreen.WhatsApp -> "whatsapp"
        DetailScreen.PeriodArchive -> "period"
        is DetailScreen.Job -> if (screen.id == null) "job:-" else "job:${screen.id}"
        DetailScreen.CompressPhotos -> "compress_photos"
        DetailScreen.CompressAudio -> "compress_audio"
        DetailScreen.CompressVideos -> "compress_videos"
        DetailScreen.Archives -> "archives"
        is DetailScreen.ArchiveDetail -> "archive:${enc(screen.zipPath)}"
        DetailScreen.AppCaches -> "app_caches"
    }

    fun decode(value: String): DetailScreen? {
        val separator = value.indexOf(':')
        val tag = if (separator >= 0) value.substring(0, separator) else value
        val arg = if (separator >= 0) value.substring(separator + 1) else ""
        return when (tag) {
            "category" -> Category.entries.firstOrNull { it.name == arg }?.let(DetailScreen::CategoryDetail)
            "folder" -> dec(arg)?.takeIf { it.isNotEmpty() }?.let(DetailScreen::FolderDetail)
            "basket" -> DetailScreen.Basket
            "settings" -> DetailScreen.Settings
            "suggestion" -> SuggestionKind.entries.firstOrNull { it.name == arg }?.let(DetailScreen::Suggestion)
            "duplicates" -> DetailScreen.Duplicates
            "similar" -> DetailScreen.SimilarPhotos
            "blurry" -> DetailScreen.BlurryPhotos
            "whatsapp" -> DetailScreen.WhatsApp
            "period" -> DetailScreen.PeriodArchive
            "job" -> if (arg == "-") DetailScreen.Job(null) else arg.toLongOrNull()?.let(DetailScreen::Job)
            "compress_photos" -> DetailScreen.CompressPhotos
            "compress_audio" -> DetailScreen.CompressAudio
            "compress_videos" -> DetailScreen.CompressVideos
            "archives" -> DetailScreen.Archives
            "archive" -> dec(arg)?.takeIf { it.isNotEmpty() }?.let(DetailScreen::ArchiveDetail)
            "app_caches" -> DetailScreen.AppCaches
            else -> null
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
    private fun dec(value: String): String? = runCatching { URLDecoder.decode(value, "UTF-8") }.getOrNull()
}
