package com.example.apptemplate.domain.match

import kotlinx.coroutines.flow.Flow

enum class MatchStatus { Active, Paused, Finished, Abandoned }

data class SavedMatch(
    val definition: MatchDefinition,
    val events: List<ScoringEvent>,
    val status: MatchStatus,
    val revision: Long,
    val createdAt: String,
) {
    val score: MatchScore get() = ScoreReducer.reduce(definition.format, events)
    val isClosed: Boolean get() = status == MatchStatus.Finished || status == MatchStatus.Abandoned
    val canUndo: Boolean get() = events.count { it.action != ScoringAction.UndoLast } > events.count { it.action == ScoringAction.UndoLast }
}

/** Local guest history, never implicitly imported into an account. Mutations reject stale screens. */
interface MatchRepository {
    fun observeMatches(): Flow<List<SavedMatch>>
    suspend fun create(definition: MatchDefinition): SavedMatch
    suspend fun record(id: String, expectedRevision: Long, action: ScoringAction): SavedMatch
    suspend fun setStatus(id: String, expectedRevision: Long, status: MatchStatus): SavedMatch
}
