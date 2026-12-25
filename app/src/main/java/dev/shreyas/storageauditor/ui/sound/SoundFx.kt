package dev.shreyas.storageauditor.ui.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import dev.shreyas.storageauditor.data.AppPreferences
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

enum class Sfx { SELECT, DESELECT, CONFIRM, TRASH, DONE, ERROR }

/**
 * Tiny synthesized "Calm Grove" sound pack — no audio assets ship with the app; a few short
 * soft tones are generated once into the cache directory and played by SoundPool.
 * Sounds respect the Settings toggle and the phone's silent / vibrate ringer mode.
 */
object SoundFx {
    private const val SAMPLE_RATE = 44100

    private data class Tone(val freq: Float, val durationMs: Int, val gain: Float, val gapMs: Int = 0)

    private val specs: Map<Sfx, List<Tone>> = mapOf(
        Sfx.SELECT to listOf(Tone(760f, 34, 0.32f)),
        Sfx.DESELECT to listOf(Tone(470f, 36, 0.28f)),
        Sfx.CONFIRM to listOf(Tone(620f, 70, 0.32f), Tone(930f, 120, 0.32f, gapMs = 12)),
        Sfx.TRASH to listOf(Tone(250f, 70, 0.38f), Tone(165f, 110, 0.38f, gapMs = 10)),
        Sfx.DONE to listOf(
            Tone(660f, 80, 0.30f),
            Tone(880f, 80, 0.30f, gapMs = 24),
            Tone(1320f, 170, 0.28f, gapMs = 24),
        ),
        Sfx.ERROR to listOf(Tone(330f, 70, 0.36f), Tone(260f, 110, 0.36f, gapMs = 30)),
    )

    @Volatile
    private var ready = false
    @Volatile
    private var pool: SoundPool? = null
    private val ids = HashMap<Sfx, Int>()

    fun play(context: Context, sfx: Sfx) {
        val app = context.applicationContext
        if (!AppPreferences(app).soundFeedback) return
        val audio = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audio != null && (audio.ringerMode == AudioManager.RINGER_MODE_SILENT || audio.ringerMode == AudioManager.RINGER_MODE_VIBRATE)) return
        val soundPool = ensureLoaded(app) ?: return
        val id = synchronized(ids) { ids[sfx] } ?: return
        runCatching { soundPool.play(id, 0.55f, 0.55f, 1, 0, 1f) }
    }

    @Synchronized
    private fun ensureLoaded(context: Context): SoundPool? {
        if (ready) return pool
        val soundPool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
        val dir = File(context.cacheDir, "sfx").apply { mkdirs() }
        for ((sfx, tones) in specs) {
            val file = File(dir, "${sfx.name.lowercase()}.wav")
            runCatching {
                if (!file.exists() || file.length() < 44L) writeWav(file, tones)
                val id = soundPool.load(file.absolutePath, 1)
                if (id != 0) synchronized(ids) { ids[sfx] = id }
            }
        }
        pool = soundPool
        ready = true
        return soundPool
    }

    private fun writeWav(file: File, tones: List<Tone>) {
        val samples = ArrayList<Short>(SAMPLE_RATE)
        for (tone in tones) {
            val count = SAMPLE_RATE * tone.durationMs / 1000
            val attack = (SAMPLE_RATE * 0.004).toInt().coerceAtLeast(1)
            for (i in 0 until count) {
                val t = i.toDouble() / count
                val envelope = min(1.0, i.toDouble() / attack) * exp(-4.2 * t)
                val phase = 2.0 * PI * tone.freq * i / SAMPLE_RATE
                val wave = sin(phase) + 0.20 * sin(2.0 * phase)
                samples.add((wave * envelope * tone.gain * 32000.0).toInt().coerceIn(-32767, 32767).toShort())
            }
            val gap = SAMPLE_RATE * tone.gapMs / 1000
            repeat(gap) { samples.add(0) }
        }
        val dataBytes = samples.size * 2
        val out = java.io.ByteArrayOutputStream(44 + dataBytes)
        fun ascii(text: String) { out.write(text.toByteArray(Charsets.US_ASCII)) }
        fun le32(value: Int) {
            out.write(value and 0xFF); out.write((value shr 8) and 0xFF)
            out.write((value shr 16) and 0xFF); out.write((value shr 24) and 0xFF)
        }
        fun le16(value: Int) { out.write(value and 0xFF); out.write((value shr 8) and 0xFF) }
        ascii("RIFF"); le32(36 + dataBytes); ascii("WAVE")
        ascii("fmt "); le32(16); le16(1); le16(1); le32(SAMPLE_RATE); le32(SAMPLE_RATE * 2); le16(2); le16(16)
        ascii("data"); le32(dataBytes)
        for (sample in samples) { le16(sample.toInt() and 0xFFFF) }
        FileOutputStream(file).use { it.write(out.toByteArray()) }
    }
}
