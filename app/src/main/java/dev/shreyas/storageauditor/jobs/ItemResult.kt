package dev.shreyas.storageauditor.jobs

sealed interface ItemResult {
    data class Done(val destPath: String, val bytesBefore: Long, val bytesAfter: Long) : ItemResult
    data class Skipped(val reason: String) : ItemResult
    data class Failed(val reason: String) : ItemResult
}
