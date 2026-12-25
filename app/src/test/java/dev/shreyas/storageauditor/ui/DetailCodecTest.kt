package dev.shreyas.storageauditor.ui

import dev.shreyas.storageauditor.clean.SuggestionKind
import dev.shreyas.storageauditor.model.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DetailCodecTest {
    private val allScreens: List<DetailScreen> = listOf(
        DetailScreen.CategoryDetail(Category.VIDEO),
        DetailScreen.FolderDetail("/storage/emulated/0/DCIM/Camera & Rolls/100% #1"),
        DetailScreen.FolderDetail("/storage/emulated/0/Uñïcode/写真"),
        DetailScreen.Basket,
        DetailScreen.Settings,
        DetailScreen.Suggestion(SuggestionKind.THUMBNAIL_CACHES),
        DetailScreen.Duplicates,
        DetailScreen.SimilarPhotos,
        DetailScreen.BlurryPhotos,
        DetailScreen.WhatsApp,
        DetailScreen.PeriodArchive,
        DetailScreen.Job(null),
        DetailScreen.Job(1760000000000L),
        DetailScreen.CompressPhotos,
        DetailScreen.CompressAudio,
        DetailScreen.CompressVideos,
        DetailScreen.Archives,
        DetailScreen.ArchiveDetail("/storage/emulated/0/StorageAuditor/Trunk 2026 (2).zip"),
        DetailScreen.AppCaches,
    )

    @Test fun `every detail screen survives encode and decode`() {
        allScreens.forEach { screen ->
            val encoded = DetailCodec.encode(screen)
            assertEquals(screen, DetailCodec.decode(encoded))
        }
    }

    @Test fun `the whole stack round-trips in order`() {
        val stack = listOf(DetailScreen.CategoryDetail(Category.IMAGE), DetailScreen.Duplicates, DetailScreen.Job(42L))
        val restored = stack.map(DetailCodec::encode).mapNotNull(DetailCodec::decode)
        assertEquals(stack, restored)
    }

    @Test fun `unknown or corrupt entries decode to null instead of crashing`() {
        assertNull(DetailCodec.decode(""))
        assertNull(DetailCodec.decode("mystery"))
        assertNull(DetailCodec.decode("category:NOPE"))
        assertNull(DetailCodec.decode("suggestion:NOPE"))
        assertNull(DetailCodec.decode("job:not-a-number"))
        assertNull(DetailCodec.decode("folder:"))
        assertNull(DetailCodec.decode("folder:%E0%A4%A"))
    }
}
