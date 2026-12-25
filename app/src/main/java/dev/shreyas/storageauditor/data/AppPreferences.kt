package dev.shreyas.storageauditor.data

import android.content.Context
import dev.shreyas.storageauditor.core.SafePaths
import kotlinx.coroutines.flow.MutableStateFlow

/** Lightweight local preferences. Nothing here leaves the device. */
class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("trunk_prefs", Context.MODE_PRIVATE)

    var defaultOutputFolder: String
        get() = prefs.getString(KEY_OUTPUT_FOLDER, DEFAULT_OUTPUT_FOLDER) ?: DEFAULT_OUTPUT_FOLDER
        set(value) {
            prefs.edit().putString(KEY_OUTPUT_FOLDER, value).apply()
            bump()
        }

    /** How many days a trashed item can be restored before it is purged. */
    var retentionDays: Int
        get() = prefs.getInt(KEY_RETENTION_DAYS, DEFAULT_RETENTION_DAYS)
        set(value) {
            prefs.edit().putInt(KEY_RETENTION_DAYS, value.coerceIn(MIN_RETENTION_DAYS, MAX_RETENTION_DAYS)).apply()
            bump()
        }

    var autoPurgeExpired: Boolean
        get() = prefs.getBoolean(KEY_AUTO_PURGE, true)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_PURGE, value).apply()
            bump()
        }

    /** Files changed within this many days are not pre-selected in cleanup suggestions. 0 = off. */
    var recentGuardDays: Int
        get() = prefs.getInt(KEY_RECENT_GUARD_DAYS, 3)
        set(value) {
            prefs.edit().putInt(KEY_RECENT_GUARD_DAYS, value.coerceAtLeast(0)).apply()
            bump()
        }

    /** 0 = follow system, 1 = light, 2 = dark. */
    var themeMode: Int
        get() = prefs.getInt(KEY_THEME_MODE, 0)
        set(value) {
            prefs.edit().putInt(KEY_THEME_MODE, value).apply()
            bump()
        }

    var useDynamicColors: Boolean
        get() = prefs.getBoolean(KEY_DYNAMIC_COLORS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_DYNAMIC_COLORS, value).apply()
            bump()
        }

    var soundFeedback: Boolean
        get() = prefs.getBoolean(KEY_SOUND, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SOUND, value).apply()
            bump()
        }

    /** Timestamp of the last duplicate/similar analysis run. */
    var analysisAt: Long
        get() = prefs.getLong(KEY_ANALYSIS_AT, 0L)
        set(value) {
            prefs.edit().putLong(KEY_ANALYSIS_AT, value).putInt(KEY_ANALYSIS_VERSION, ANALYSIS_VERSION).apply()
            bump()
        }

    /** Signature algorithm version; older caches are treated as stale and re-checked. */
    val analysisVersion: Int
        get() = prefs.getInt(KEY_ANALYSIS_VERSION, 0)

    /** Folders the user protected from Trash (normalized absolute paths). */
    val protectedFolders: Set<String>
        get() = prefs.getStringSet(KEY_PROTECTED, emptySet()).orEmpty()

    fun protectFolder(path: String) {
        val normalized = SafePaths.normalize(path)
        prefs.edit().putStringSet(KEY_PROTECTED, protectedFolders + normalized).apply()
        bump()
    }

    fun unprotectFolder(path: String) {
        val normalized = SafePaths.normalize(path)
        prefs.edit().putStringSet(KEY_PROTECTED, protectedFolders - normalized).apply()
        bump()
    }

    fun isProtected(path: String): Boolean {
        val normalized = SafePaths.normalize(path)
        return protectedFolders.any { folder -> normalized == folder || normalized.startsWith("$folder/") }
    }

    private fun bump() {
        changes.value = changes.value + 1
    }

    companion object {
        const val KEY_OUTPUT_FOLDER = "default_output_folder"
        const val DEFAULT_OUTPUT_FOLDER = "StorageAuditor"
        const val KEY_RETENTION_DAYS = "retention_days"
        const val DEFAULT_RETENTION_DAYS = 30
        const val MIN_RETENTION_DAYS = 1
        const val MAX_RETENTION_DAYS = 90
        const val KEY_AUTO_PURGE = "auto_purge"
        const val KEY_RECENT_GUARD_DAYS = "recent_guard_days"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_DYNAMIC_COLORS = "dynamic_colors"
        const val KEY_SOUND = "sound_feedback"
        const val KEY_ANALYSIS_AT = "analysis_at"
        const val KEY_ANALYSIS_VERSION = "analysis_version"
        const val ANALYSIS_VERSION = 2
        const val KEY_PROTECTED = "protected_folders"

        /** Bumped whenever preferences change so the theme can react immediately. */
        val changes = MutableStateFlow(0)

        val OUTPUT_FOLDER_OPTIONS = listOf(
            "StorageAuditor",
            "StorageAuditor/Archives",
            "StorageAuditor/Compressed",
            "Download",
            "Documents",
            "Pictures",
            "Movies",
        )
        val RETENTION_OPTIONS = listOf(7, 14, 30, 60)
        val RECENT_GUARD_OPTIONS = listOf(0, 3, 7, 14)
    }
}
