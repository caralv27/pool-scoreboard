package com.example.apptemplate.domain.match

sealed interface ScoringAction {
    data class RackWon(val side: Side) : ScoringAction
    data class FoulRecorded(val side: Side) : ScoringAction
    data object RackVoided : ScoringAction
    data object UndoLast : ScoringAction
}

/** Sequence is recorder-assigned, contiguous, and independent of device-clock timestamps. */
data class ScoringEvent(val id: String, val sequence: Long, val action: ScoringAction) {
    init {
        require(id.isNotBlank()) { "Event ID is required" }
        require(sequence > 0) { "Event sequence must be positive" }
    }
}

data class MatchScore(
    val firstRacks: Int = 0,
    val secondRacks: Int = 0,
    val firstFouls: Int = 0,
    val secondFouls: Int = 0,
    val voidedRacks: Int = 0,
) {
    fun targetWinner(format: MatchFormat): Side? {
        val target = format.winsRequired ?: return null
        return when {
            firstRacks >= target -> Side.First
            secondRacks >= target -> Side.Second
            else -> null
        }
    }
}

/** Rebuilds draft scores from manual decisions. No rulebook penalties or shared-result status. */
object ScoreReducer {
    fun reduce(format: MatchFormat, events: List<ScoringEvent>): MatchScore {
        val seen = mutableSetOf<String>()
        val activeScores = mutableListOf(MatchScore())
        events.forEachIndexed { index, event ->
            require(event.sequence == index.toLong() + 1) { "Events must be contiguous and ordered" }
            require(seen.add(event.id)) { "Duplicate event ID" }
            val score = activeScores.last()
            if (event.action == ScoringAction.UndoLast) {
                require(activeScores.size > 1) { "Nothing to undo" }
                activeScores.removeAt(activeScores.lastIndex)
            } else {
                require(score.targetWinner(format) == null) { "Match target already reached; undo before correcting" }
                activeScores += when (val action = event.action) {
                    is ScoringAction.RackWon -> when (action.side) {
                        Side.First -> score.copy(firstRacks = score.firstRacks + 1)
                        Side.Second -> score.copy(secondRacks = score.secondRacks + 1)
                    }
                    is ScoringAction.FoulRecorded -> when (action.side) {
                        Side.First -> score.copy(firstFouls = score.firstFouls + 1)
                        Side.Second -> score.copy(secondFouls = score.secondFouls + 1)
                    }
                    ScoringAction.RackVoided -> score.copy(voidedRacks = score.voidedRacks + 1)
                    ScoringAction.UndoLast -> error("Handled above")
                }
            }
        }
        return activeScores.last()
    }
}
