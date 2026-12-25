package dev.shreyas.storageauditor.scan

import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.model.ProtectedKind
import dev.shreyas.storageauditor.model.Source
import dev.shreyas.storageauditor.model.SubSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class ClassifierTest {
    private val utc: ZoneId = ZoneId.of("UTC")
    private val march15 = Instant.parse("2026-03-15T10:40:00Z").toEpochMilli()
    private val jan01 = Instant.parse("2026-01-01T00:00:00Z").toEpochMilli()

    private fun classify(path: String, name: String = path.substringAfterLast('/'), t: Long = march15) =
        Classifier.classify(path, name, t, utc)

    @Test fun `extensions map to categories and compressibility`() {
        val photo = classify("photo.JPG")
        assertEquals(Category.IMAGE, photo.category)
        assertEquals("jpg", photo.ext)
        assertFalse(photo.compressible)
        assertTrue(classify("notes.txt").compressible)
        assertEquals(Category.DOCUMENT, classify("notes.txt").category)
        assertTrue(classify("doc.pdf").compressible)
        assertFalse(classify("doc.docx").compressible)
        assertTrue(classify("data.csv").compressible)
        assertEquals(Category.VIDEO, classify("clip.MP4").category)
        assertEquals(Category.AUDIO, classify("song.mp3").category)
        assertTrue(classify("rec.wav").compressible)
        assertEquals(Category.APK, classify("app.apk").category)
        assertEquals(Category.ARCHIVE, classify("pack.zip").category)
        assertEquals(Category.OTHER, classify("weird.xyz").category)
        assertEquals("", classify("noext").ext)
        assertEquals(Category.OTHER, classify("noext").category)
    }

    @Test fun `month is computed in given zone`() {
        assertEquals(202603, classify("a.jpg", t = march15).month)
        assertEquals(202601, classify("a.jpg", t = jan01).month)
    }

    @Test fun `whatsapp regular folders classify to sources`() {
        val base = "Android/media/com.whatsapp/WhatsApp/Media"
        assertEquals(Source.WHATSAPP_IMAGE, classify("$base/WhatsApp Images/IMG-1.jpg").source)
        assertEquals(SubSource.NONE, classify("$base/WhatsApp Images/IMG-1.jpg").subSource)
        val sent = classify("$base/WhatsApp Images/Sent/IMG-2.jpg")
        assertEquals(Source.WHATSAPP_IMAGE, sent.source)
        assertEquals(SubSource.SENT, sent.subSource)
        assertEquals(Source.WHATSAPP_VIDEO, classify("$base/WhatsApp Video/VID-1.mp4").source)
        assertEquals(Source.WHATSAPP_VOICE, classify("$base/WhatsApp Voice Notes/PTT-1.opus").source)
        assertEquals(Source.WHATSAPP_DOC, classify("$base/WhatsApp Documents/doc.pdf").source)
        assertEquals(Source.WHATSAPP_STICKER, classify("$base/WhatsApp Stickers/s.webp").source)
    }

    @Test fun `whatsapp hidden folders classify`() {
        val base = "Android/media/com.whatsapp/WhatsApp/Media"
        val status = classify("$base/.Statuses/x.jpg")
        assertEquals(Source.WHATSAPP_STATUS, status.source)
        assertEquals(SubSource.STATUSES, status.subSource)
        val thumbs = classify("$base/.Thumbnails/t.jpg")
        assertEquals(Source.WHATSAPP_OTHER, thumbs.source)
        assertEquals(SubSource.THUMBNAILS, thumbs.subSource)
    }

    @Test fun `whatsapp business and legacy paths classify`() {
        assertEquals(
            Source.WHATSAPP_IMAGE,
            classify("Android/media/com.whatsapp.w4b/WhatsApp Business/Media/WhatsApp Images/p.jpg").source,
        )
        assertEquals(
            Source.WHATSAPP_IMAGE,
            classify("WhatsApp/Media/WhatsApp Images/old.jpg").source,
        )
        assertEquals(
            SubSource.SENT,
            classify("WhatsApp/Media/WhatsApp Images/Sent/old2.jpg").subSource,
        )
    }

    @Test fun `whatsapp backup databases are protected`() {
        val db = classify("Android/media/com.whatsapp/WhatsApp/Databases/msgstore-2026-01-01.1.db.crypt14")
        assertEquals(Source.WHATSAPP_BACKUP, db.source)
        assertEquals(SubSource.BACKUP, db.subSource)
        assertEquals(ProtectedKind.WHATSAPP_BACKUP, db.protectedKind)
        val rootDb = classify("msgstore.db.crypt15")
        assertEquals(ProtectedKind.WHATSAPP_BACKUP, rootDb.protectedKind)
        assertEquals(Source.WHATSAPP_BACKUP, rootDb.source)
        assertEquals(
            ProtectedKind.WHATSAPP_BACKUP,
            classify("Android/media/com.whatsapp.w4b/WhatsApp Business/Databases/msgstore.db.crypt14").protectedKind,
        )
    }

    @Test fun `unrelated crypt files are not mistaken for backups`() {
        assertEquals(ProtectedKind.NONE, classify("Download/notes.crypt").protectedKind)
        assertEquals(ProtectedKind.NONE, classify("Download/msgstore_notes.txt").protectedKind)
        assertEquals(ProtectedKind.NONE, classify("Documents/msgstore-guide.crypt.txt").protectedKind)
    }

    @Test fun `non whatsapp lookalikes stay other`() {
        val download = classify("Download/WhatsApp Images/x.jpg")
        assertEquals(Source.OTHER, download.source)
        assertEquals(SubSource.NONE, download.subSource)
        assertEquals(Source.OTHER, classify("WhatsApp/Media2/x.jpg").source)
        assertEquals(ProtectedKind.NONE, classify("Download/photo.jpg").protectedKind)
    }
}
