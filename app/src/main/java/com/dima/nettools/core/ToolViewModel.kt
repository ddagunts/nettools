package com.dima.nettools.core

import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dima.nettools.AppContainer
import com.dima.nettools.R
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.core.result.Stat
import com.dima.nettools.settings.AppSettings
import com.dima.nettools.settings.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Base class for every tool screen.
 *
 * - Inputs live in [state] (SavedStateHandle), so they survive process death.
 * - On first creation, inputs are seeded from Settings, then from a favorite or history entry
 *   passed as navigation arguments (see [Tool.destination]).
 * - [running] stays true until the run has fully ended, so a new run can never overlap an old one.
 */
abstract class ToolViewModel(val tool: Tool, protected val state: SavedStateHandle) : ViewModel() {

    private val _lines = MutableStateFlow<List<LineEvent>>(emptyList())
    val lines: StateFlow<List<LineEvent>> = _lines.asStateFlow()

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val _summary = MutableStateFlow<List<Stat>>(emptyList())
    /** Headline numbers of the current/last run, shown above the raw output. */
    val summary: StateFlow<List<Stat>> = _summary.asStateFlow()

    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    /** One-off user-facing messages (string resource ids), shown as snackbars. */
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    /** The main text input (host, URL or query), if the tool has one. Enables the "recent" chips. */
    open val primaryInput: MutableStateFlow<String>? get() = null

    /** Targets this tool was recently run against, newest first. */
    val recentTargets: StateFlow<List<String>> by lazy {
        AppContainer.historyRepository.observeRecentTargets(tool)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    }

    private var job: Job? = null

    /** Bumped by every [start]; a run whose generation is stale must not touch shared state. */
    private var runGeneration = 0

    init {
        // Dispatched (not Main.immediate): this runs from the base-class constructor, and must wait
        // until the subclass has initialized its input fields.
        viewModelScope.launch(Dispatchers.Main) { initialize() }
    }

    private suspend fun initialize() {
        if (state.get<Boolean>(KEY_INITIALIZED) == true) return // restored after process death
        state[KEY_INITIALIZED] = true

        try {
            applySettings(AppContainer.settings.state.first())
        } catch (e: Exception) {
            Timber.w(e, "could not load settings")
        }

        val favoriteId = state.get<Long>(Tool.ARG_FAV) ?: -1L
        val historyId = state.get<Long>(Tool.ARG_HIST) ?: -1L
        val paramsJson = when {
            favoriteId > 0 -> AppContainer.favoritesRepository.get(favoriteId)?.paramsJson
            historyId > 0 -> AppContainer.historyRepository.get(historyId)?.paramsJson
            else -> null
        }
        if (paramsJson != null) restoreParams(ParamsCodec.decode(paramsJson))
        state.get<String>(Tool.ARG_PREFILL)?.let { restoreParams(ParamsCodec.decode(it)) }
        if (state.get<Boolean>(Tool.ARG_AUTORUN) == true) start()
    }

    /** Starts a run. Ignored while a previous run is still winding down. */
    fun start() {
        if (job?.isActive == true || !canRun()) return
        val params = captureParams()
        val target = targetLabel()
        val summary = summaryLabel()
        val generation = ++runGeneration
        _lines.value = emptyList()
        _summary.value = emptyList()
        _running.value = true
        job = viewModelScope.launch {
            try {
                // Tools do blocking network I/O (DNS lookups, sockets): never on the main thread.
                withContext(Dispatchers.IO) { execute(::emit) }
            } catch (e: CancellationException) {
                if (generation == runGeneration) emit(LineEvent.Warn("stopped"))
                throw e
            } catch (e: Exception) {
                if (generation == runGeneration) {
                    Timber.w(e, "%s failed", tool.key)
                    emit(LineEvent.Err(describeError(e)))
                }
            } finally {
                withContext(NonCancellable) {
                    // Stop → Run can start a new run while this one is still winding down; the
                    // output and running flag belong to the newest run, not to this stale one.
                    if (generation == runGeneration) {
                        try {
                            AppContainer.historyRepository.record(tool, target, summary, params, _lines.value)
                        } catch (e: Exception) {
                            Timber.w(e, "could not record history")
                        }
                        _running.value = false
                    }
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
    }

    fun clear() {
        if (_running.value) return
        _lines.value = emptyList()
        _summary.value = emptyList()
    }

    protected fun emit(line: LineEvent) {
        if (line is LineEvent.Summary) {
            _summary.value = line.stats
            return
        }
        // A bare Done only marks the end of a run; the Run/Stop button already shows that.
        if (line is LineEvent.Done && line.text.isBlank()) return
        _lines.update { current ->
            when {
                current.size < MAX_LINES -> current + line
                current.size == MAX_LINES -> current + LineEvent.Warn("output truncated at $MAX_LINES lines")
                else -> current
            }
        }
    }

    /** Replaces the output with canned events, for screenshot tests. */
    @VisibleForTesting
    internal fun showOutput(events: List<LineEvent>) {
        _lines.value = emptyList()
        _summary.value = emptyList()
        events.forEach(::emit)
    }

    protected fun message(@StringRes text: Int) {
        _messages.tryEmit(text)
    }

    protected abstract suspend fun execute(emit: (LineEvent) -> Unit)

    /** Whether the current inputs are complete enough to run. */
    open fun canRun(): Boolean = true

    /** Short label for the history list, e.g. "8.8.8.8". */
    abstract fun targetLabel(): String

    /** Command-like summary for the history list, e.g. "ping 8.8.8.8 (IPv4)". */
    open fun summaryLabel(): String = targetLabel()

    /** Seed inputs from the user's defaults. Called once, before any favorite/history params. */
    protected open fun applySettings(settings: AppSettings) {}

    /**
     * Saves a choice the user just made (IP version, resolver, record type) as the default, so
     * tools start with it next time. Only for direct user picks, never for restored favorites.
     */
    protected fun rememberChoice(save: suspend SettingsStore.() -> Unit) {
        viewModelScope.launch {
            // Finish the write even if the user leaves the screen right after picking.
            withContext(NonCancellable) {
                try {
                    AppContainer.settings.save()
                } catch (e: Exception) {
                    Timber.w(e, "could not save choice")
                }
            }
        }
    }

    /* ---------- favorites ---------- */

    /** Snapshot current inputs so they can be restored later. */
    open fun captureParams(): Map<String, String> = emptyMap()

    /** Restore inputs from a previously captured snapshot. */
    open fun restoreParams(params: Map<String, String>) {}

    /** Human-readable label shown in the Favorites list. */
    open fun favoriteLabel(): String = summaryLabel()

    fun saveAsFavorite() {
        val params = captureParams()
        val label = favoriteLabel()
        viewModelScope.launch {
            val added = try {
                AppContainer.favoritesRepository.saveIfNew(tool, label, params)
            } catch (e: Exception) {
                Timber.w(e, "could not save favorite")
                message(R.string.msg_favorite_failed)
                return@launch
            }
            message(if (added) R.string.msg_saved_favorite else R.string.msg_already_favorite)
        }
    }

    companion object {
        const val MAX_LINES = 10_000
        private const val KEY_INITIALIZED = "__initialized"
    }
}
