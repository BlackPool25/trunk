package dev.shreyas.storageauditor.ui.clean

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.shreyas.storageauditor.clean.AnalysisProgress
import dev.shreyas.storageauditor.clean.AnalysisResult
import dev.shreyas.storageauditor.clean.BlurryPhoto
import dev.shreyas.storageauditor.clean.BlurLevel
import dev.shreyas.storageauditor.clean.CleanAnalyzer
import dev.shreyas.storageauditor.clean.CleanRepository
import dev.shreyas.storageauditor.clean.DuplicateGroup
import dev.shreyas.storageauditor.clean.SimilarGroup
import dev.shreyas.storageauditor.clean.SuggestionSummary
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.jobs.ActiveJob
import dev.shreyas.storageauditor.jobs.JobRunner
import dev.shreyas.storageauditor.scan.ScanCoordinator
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.sound.Sfx
import dev.shreyas.storageauditor.ui.sound.SoundFx
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CleanUiState(
    val loading: Boolean = true,
    val scanning: Boolean = false,
    val indexUpdatedAt: Long = 0,
    val suggestions: List<SuggestionSummary> = emptyList(),
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val similarGroups: List<SimilarGroup> = emptyList(),
    val blurryPhotos: List<BlurryPhoto> = emptyList(),
    val analysisAt: Long = 0,
    val analyzing: Boolean = false,
    val analysisProgress: AnalysisProgress? = null,
    val analysisMessage: String? = null,
    val archiveCount: Int = 0,
    val activeJob: ActiveJob? = null,
) {
    val duplicateFiles: Int get() = duplicateGroups.sumOf { it.files.size }
    val duplicateBytes: Long get() = duplicateGroups.sumOf { it.reclaimable }
    val similarPhotos: Int get() = similarGroups.sumOf { it.photos.size }
    val similarBytes: Long get() = similarGroups.sumOf { it.reclaimable }
    val veryBlurryPhotos: List<BlurryPhoto> get() = blurryPhotos.filter { it.blur == BlurLevel.VERY_BLURRY }
    val veryBlurryBytes: Long get() = veryBlurryPhotos.sumOf { it.file.alloc }
    val softPhotos: Int get() = blurryPhotos.count { it.blur == BlurLevel.SOFT }
    val suggestionBytes: Long get() = suggestions.sumOf { it.bytes }
    val suggestionCount: Int get() = suggestions.sumOf { it.count }
}

class CleanViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.get(application)
    private val prefs = AppPreferences(application)
    private val repository = CleanRepository(db)
    private val analyzer = CleanAnalyzer(db)
    private val root = SafePaths.normalize(StorageRoots.primaryRoot())

    private val _state = MutableStateFlow(CleanUiState())
    val state: StateFlow<CleanUiState> = _state.asStateFlow()
    private var analysisJob: Job? = null
    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            ScanCoordinator.scanning.collect { scanning -> _state.update { it.copy(scanning = scanning) } }
        }
        viewModelScope.launch {
            ScanCoordinator.dataVersion.drop(1).collect { refresh() }
        }
        viewModelScope.launch {
            JobRunner.get(application).active.collect { job -> _state.update { it.copy(activeJob = job) } }
        }
        viewModelScope.launch {
            AppPreferences.changes.collect { refresh() }
        }
        viewModelScope.launch {
            db.archiveDao().observeAll().collect { list -> _state.update { it.copy(archiveCount = list.size) } }
        }
        refresh()
    }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val suggestions = repository.suggestions(rootPath = root)
                    val duplicates = analyzer.loadDuplicateGroups()
                    val similar = analyzer.loadSimilarGroups()
                    val blurry = analyzer.loadBlurryPhotos()
                    val latest = db.scanDao().latest()
                    Loaded(suggestions, duplicates, similar, blurry, latest?.finishedAt ?: latest?.startedAt ?: 0L)
                }.getOrNull()
            }
            if (loaded == null) {
                _state.update { it.copy(loading = false) }
                return@launch
            }
            _state.update {
                it.copy(
                    loading = false,
                    suggestions = loaded.suggestions,
                    duplicateGroups = loaded.duplicates,
                    similarGroups = loaded.similar,
                    blurryPhotos = loaded.blurry,
                    indexUpdatedAt = loaded.indexUpdatedAt,
                    analysisAt = if (prefs.analysisVersion >= AppPreferences.ANALYSIS_VERSION) prefs.analysisAt else 0L,
                )
            }
        }
    }

    fun analyze() {
        if (_state.value.analyzing || analysisJob?.isActive == true) return
        _state.update { it.copy(analyzing = true, analysisMessage = null, analysisProgress = null) }
        analysisJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    analyzer.analyze { progress -> _state.update { it.copy(analysisProgress = progress) } }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    AnalysisResult(error = error.message ?: "The check didn’t finish. Try again.")
                }
            }
            prefs.analysisAt = System.currentTimeMillis()
            SoundFx.play(getApplication(), if (result.error == null) Sfx.DONE else Sfx.ERROR)
            _state.update { it.copy(analyzing = false, analysisProgress = null, analysisMessage = result.message()) }
            refresh()
        }
    }

    fun cancelAnalysis() {
        analysisJob?.cancel()
        _state.update { it.copy(analyzing = false, analysisProgress = null, analysisMessage = "Check stopped.") }
    }

    fun reindex() {
        dev.shreyas.storageauditor.scan.IndexRefresher.refresh(getApplication())
    }

    private data class Loaded(
        val suggestions: List<SuggestionSummary>,
        val duplicates: List<DuplicateGroup>,
        val similar: List<SimilarGroup>,
        val blurry: List<BlurryPhoto>,
        val indexUpdatedAt: Long,
    )
}

private fun AnalysisResult.message(): String {
    if (error != null) return error
    if (duplicateGroups == 0 && similarGroups == 0 && veryBlurryPhotos == 0) {
        return "No duplicate files, similar photos or blurry photos found."
    }
    val parts = ArrayList<String>()
    if (duplicateGroups > 0) parts.add("$duplicateGroups duplicate ${if (duplicateGroups == 1) "group" else "groups"}")
    if (similarGroups > 0) parts.add("$similarGroups similar photo ${if (similarGroups == 1) "group" else "groups"}")
    if (veryBlurryPhotos > 0) parts.add("$veryBlurryPhotos blurry ${if (veryBlurryPhotos == 1) "photo" else "photos"}")
    return "Found ${parts.joinToString(", ")} · ${ByteFormat.format(duplicateBytes + similarBytes)} could be freed."
}
