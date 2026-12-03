package com.dima.nettools.core

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dima.nettools.AppContainer
import com.dima.nettools.core.result.LineEvent
import com.dima.nettools.history.FavoritesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

abstract class ToolViewModel(val toolName: String) : ViewModel() {

    private val _lines = MutableStateFlow<List<LineEvent>>(emptyList())
    val lines: StateFlow<List<LineEvent>> = _lines.asStateFlow()

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private var job: Job? = null

    init {
        // Apply a pending favorite if it targets this tool.
        val pending = AppContainer.pendingFavorite.value
        if (pending != null && pending.tool == toolName) {
            runCatching { restoreParams(FavoritesRepository.parseParams(pending.paramsJson)) }
            AppContainer.pendingFavorite.value = null
        }
    }

    fun run(target: String, summary: String = target) {
        if (_running.value) return
        _lines.value = emptyList()
        _running.value = true
        job = viewModelScope.launch(Dispatchers.IO) {
            try {
                execute { emit(it) }
            } catch (e: Exception) {
                emit(LineEvent.Err("error: ${e.message ?: e.javaClass.simpleName}"))
            } finally {
                _running.value = false
                val snapshot = _lines.value
                runCatching {
                    AppContainer.historyRepository.record(toolName, target, summary, snapshot)
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        _running.value = false
    }

    fun clear() {
        if (_running.value) return
        _lines.value = emptyList()
    }

    protected fun emit(line: LineEvent) {
        _lines.update { it + line }
    }

    protected abstract suspend fun execute(emit: (LineEvent) -> Unit)

    /* ---------- favorites ---------- */

    /** Snapshot current inputs so they can be restored later. Tools with no meaningful inputs return empty. */
    open fun captureParams(): Map<String, String> = emptyMap()

    /** Restore inputs from a previously captured snapshot. */
    open fun restoreParams(params: Map<String, String>) {}

    /** Human-readable label shown in Favorites list. Override for tool-specific defaults. */
    open fun favoriteLabel(): String = toolName

    fun saveAsFavorite() {
        val params = captureParams()
        val label = favoriteLabel()
        viewModelScope.launch(Dispatchers.IO) {
            AppContainer.favoritesRepository.save(toolName, label, params)
        }
    }
}
