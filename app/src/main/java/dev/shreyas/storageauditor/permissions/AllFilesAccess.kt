package dev.shreyas.storageauditor.permissions

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.os.Environment
import android.provider.Settings

object AllFilesAccess {
    fun isGranted(context: Context): Boolean = Environment.isExternalStorageManager()

    fun manageAllFilesIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            "package:${context.packageName}".toUri(),
        )

    fun allFilesListIntent(): Intent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)

    fun appDetailsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${context.packageName}".toUri(),
        )
}
