package dev.shreyas.storageauditor.core

import android.os.Environment

object StorageRoots {
    fun primaryRoot(): String = Environment.getExternalStorageDirectory().absolutePath
}
