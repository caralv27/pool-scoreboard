package com.example.apptemplate.feature.match.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.apptemplate.domain.match.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

enum class MatchError { Load, Save, Setup }

data class MatchUiState(
    val loading: Boolean = true,
    val busy: Boolean = false,
    val error: MatchError? = null,
    val matches: List<SavedMatch> = emptyList(),
    val selectedId: String? = null,
    val creating: Boolean = false,
) {
    val selected: SavedMatch? get() = matches.firstOrNull { it.definition.id == selectedId }
    val ongoing: SavedMatch? get() = matches.firstOrNull { !it.isClosed }
}

@OptIn(ExperimentalUuidApi::class)
class MatchViewModel(private val repository: MatchRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(MatchUiState())
    val state = mutableState.asStateFlow()
    private var observer: Job? = null

    init { reload() }

    fun reload() {
        observer?.cancel()
        mutableState.update { it.copy(loading = true, error = null) }
        observer = viewModelScope.launch {
            try {
                repository.observeMatches().collect { matches ->
                    mutableState.update { current ->
                        val latest = matches.map { incoming ->
                            current.matches.find { it.definition.id == incoming.definition.id && it.revision > incoming.revision } ?: incoming
                        }
                        current.copy(matches = latest, loading = false, error = null)
                    }
                }
            } catch (error: CancellationException) { throw error }
            catch (_: Exception) { mutableState.update { it.copy(loading = false, error = MatchError.Load) } }
        }
    }

    fun showHistory() { if (!state.value.busy) mutableState.update { it.copy(selectedId = null, creating = false, error = null) } }
    fun showSetup() { if (!state.value.busy && state.value.ongoing == null) mutableState.update { it.copy(creating = true, selectedId = null, error = null) } }
    fun select(id: String) { if (!state.value.busy) mutableState.update { it.copy(selectedId = id, creating = false, error = null) } }

    fun start(first: String, second: String, game: PoolGame, format: String, target: String) {
        if (state.value.busy) return
        val definition = try {
            require(first.trim().length in 1..80 && second.trim().length in 1..80)
            val matchFormat = when (format) {
                "open" -> MatchFormat.OpenEnded
                "race" -> MatchFormat.RaceTo(requireNotNull(target.toIntOrNull()).also { require(it in 1..99) })
                "best" -> MatchFormat.BestOf(requireNotNull(target.toIntOrNull()).also { require(it in 1..99) })
                else -> error("Unknown format")
            }
            MatchDefinition(Uuid.random().toString(), "local", game, matchFormat, ScoringMode.Quick,
                listOf(MatchPlayer(Uuid.random().toString(), first.trim())), listOf(MatchPlayer(Uuid.random().toString(), second.trim())))
        } catch (_: IllegalArgumentException) {
            mutableState.update { it.copy(error = MatchError.Setup) }
            return
        }
        save { repository.create(definition) }
    }

    fun record(action: ScoringAction) {
        val match = state.value.selected ?: return
        save { repository.record(match.definition.id, match.revision, action) }
    }

    fun status(status: MatchStatus) {
        val match = state.value.selected ?: return
        save { repository.setStatus(match.definition.id, match.revision, status) }
    }

    private fun save(operation: suspend () -> SavedMatch) {
        if (state.value.busy || state.value.loading || state.value.error == MatchError.Load) return
        mutableState.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                val saved = operation()
                mutableState.update { current -> current.copy(
                    busy = false, creating = false, selectedId = saved.definition.id,
                    matches = (listOf(saved) + current.matches.filterNot { it.definition.id == saved.definition.id }).sortedByDescending { it.createdAt },
                ) }
            } catch (error: CancellationException) { throw error }
            catch (_: Exception) { mutableState.update { it.copy(busy = false, error = MatchError.Save) } }
        }
    }
}
