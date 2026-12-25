package dev.shreyas.storageauditor.data

import android.content.Context

/** Lightweight local preferences. Nothing here leaves the device. */
class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("trunk_prefs", Context.MODE_PRIVATE)

    var defaultOutputFolder: String
        get() = prefs.getString(KEY_OUTPUT_FOLDER, DEFAULT_OUTPUT_FOLDER) ?: DEFAULT_OUTPUT_FOLDER
        set(value) {
            prefs.edit().putString(KEY_OUTPUT_FOLDER, value).apply()
        }

    companion object {
        const val KEY_OUTPUT_FOLDER = "default_output_folder"
        const val DEFAULT_OUTPUT_FOLDER = "StorageAuditor"
        val OUTPUT_FOLDER_OPTIONS = listOf(
            "StorageAuditor",
            "StorageAuditor/Archives",
            "StorageAuditor/Compressed",
            "Download",
            "Documents",
            "Pictures",
            "Movies",
        )
    }
}
