package dev.shreyas.storageauditor.scan

import android.content.Context
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.permissions.AllFilesAccess
import dev.shreyas.storageauditor.trash.TrashManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * App-wide index freshness: a manual Re-index, an automatic refresh when the index is stale
 * (on launch and whenever Trunk returns to the foreground), and automatic Trash expiry.
 */
object IndexRefresher {
    /** How old the last finished scan may be before opening the app refreshes it quietly. */
    const val STALE_AFTER_MS = 10 * 60 * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** Starts a full metadata scan in the background unless one is already running. */
    @Synchronized
    fun refresh(context: Context): Boolean {
        if (ScanCoordinator.scanning.value || job?.isActive == true) return false
        val app = context.applicationContext
        _error.value = null
        job = scope.launch {
            val db = AppDatabase.get(app)
            val coordinator = ScanCoordinator(
                db = db,
                statProvider = AndroidStatProvider(),
                root = StorageRoots.primaryRoot(),
                appPackage = app.packageName,
            )
            try {
                val result = coordinator.scan()
                _error.value = when {
                    result.error != null -> result.error
                    !result.complete -> "The scan didn’t finish. Try again."
                    else -> null
                }
            } catch (cancelled: CancellationException) {
                // Cancelling a scan is a user choice, not an error (History notes the incomplete scan).
                _error.value = null
                throw cancelled
            } catch (error: Exception) {
                _error.value = error.message?.takeIf { it.isNotBlank() } ?: "The scan didn’t finish. Try again."
            }
        }
        return true
    }

    /** Refreshes when the index is missing, unfinished, or older than [STALE_AFTER_MS]. */
    fun autoRefreshIfStale(context: Context) {
        val app = context.applicationContext
        if (!AllFilesAccess.isGranted(app)) return
        if (ScanCoordinator.scanning.value || job?.isActive == true) return
        scope.launch {
            val latest = runCatching { AppDatabase.get(app).scanDao().latest() }.getOrNull()
            val last = latest?.let { it.finishedAt ?: it.startedAt } ?: 0L
            val stale = latest == null || !latest.complete || System.currentTimeMillis() - last > STALE_AFTER_MS
            if (stale) refresh(app)
        }
    }

    fun cancel() {
        job?.cancel()
    }

    /** Purges expired Trash items on app start when the user left auto-purge on. */
    fun purgeExpiredIfEnabled(context: Context) {
        val app = context.applicationContext
        scope.launch {
            val prefs = AppPreferences(app)
            if (!prefs.autoPurgeExpired) return@launch
            val db = AppDatabase.get(app)
            runCatching { TrashManager(app, db).purgeExpired() }
        }
    }
}
