package com.example.apptemplate.domain.match

import kotlin.test.*

class ScoringTest {
    private fun events(vararg actions: ScoringAction) = actions.mapIndexed { index, action ->
        ScoringEvent("event-$index", index.toLong() + 1, action)
    }

    @Test fun targetsValidateAndBestOfCannotOverflow() {
        assertEquals(null, MatchFormat.OpenEnded.winsRequired)
        assertEquals(3, MatchFormat.RaceTo(3).winsRequired)
        assertEquals(3, MatchFormat.BestOf(5).winsRequired)
        assertEquals(1, MatchFormat.BestOf(1).winsRequired)
        assertEquals(1_073_741_824, MatchFormat.BestOf(Int.MAX_VALUE).winsRequired)
        listOf(0, -1).forEach { assertFailsWith<IllegalArgumentException> { MatchFormat.RaceTo(it) } }
        listOf(0, -1, 2, 4).forEach { assertFailsWith<IllegalArgumentException> { MatchFormat.BestOf(it) } }
    }

    @Test fun foulsNeverAwardRacksAndVoidsDoNotAwardWins() {
        val score = ScoreReducer.reduce(MatchFormat.OpenEnded, events(
            ScoringAction.FoulRecorded(Side.First), ScoringAction.FoulRecorded(Side.Second),
            ScoringAction.RackVoided,
        ))
        assertEquals(MatchScore(firstFouls = 1, secondFouls = 1, voidedRacks = 1), score)
        assertNull(score.targetWinner(MatchFormat.OpenEnded))
    }

    @Test fun openEndedScoresCanRemainTiedWithoutDeclaringAWinner() {
        val score = ScoreReducer.reduce(MatchFormat.OpenEnded, events(
            ScoringAction.RackWon(Side.First), ScoringAction.RackWon(Side.Second),
        ))
        assertEquals(MatchScore(firstRacks = 1, secondRacks = 1), score)
        assertNull(score.targetWinner(MatchFormat.OpenEnded))
    }

    @Test fun raceAndBestOfStopAtTheWinningThreshold() {
        listOf(MatchFormat.RaceTo(2), MatchFormat.BestOf(3)).forEach { format ->
            val log = events(ScoringAction.RackWon(Side.Second), ScoringAction.RackWon(Side.Second))
            assertEquals(Side.Second, ScoreReducer.reduce(format, log).targetWinner(format))
            listOf(ScoringAction.RackWon(Side.First), ScoringAction.FoulRecorded(Side.First), ScoringAction.RackVoided).forEach {
                assertFailsWith<IllegalArgumentException> {
                    ScoreReducer.reduce(format, log + ScoringEvent("extra", 3, it))
                }
            }
        }
    }

    @Test fun undoReopensAReachedTargetWithoutDeletingHistory() {
        val log = events(ScoringAction.RackWon(Side.First), ScoringAction.UndoLast, ScoringAction.RackWon(Side.Second))
        assertEquals(MatchScore(secondRacks = 1), ScoreReducer.reduce(MatchFormat.RaceTo(1), log))
        assertEquals(3, log.size)
    }

    @Test fun repeatedUndoRemovesPreviousActiveActionsNotPreviousUndoMarkers() {
        val log = events(ScoringAction.FoulRecorded(Side.First), ScoringAction.RackVoided,
            ScoringAction.UndoLast, ScoringAction.UndoLast)
        assertEquals(MatchScore(), ScoreReducer.reduce(MatchFormat.OpenEnded, log))
        assertFailsWith<IllegalArgumentException> {
            ScoreReducer.reduce(MatchFormat.OpenEnded, log + ScoringEvent("empty-undo", 5, ScoringAction.UndoLast))
        }
    }

    @Test fun replayIsDeterministicAndMalformedOrderingOrDuplicateIdsAreRejected() {
        val log = events(ScoringAction.RackWon(Side.First), ScoringAction.FoulRecorded(Side.Second))
        assertEquals(ScoreReducer.reduce(MatchFormat.OpenEnded, log), ScoreReducer.reduce(MatchFormat.OpenEnded, log.toList()))
        listOf(log.reversed(), listOf(log[0], log[1].copy(id = log[0].id)), listOf(log[0].copy(sequence = 2))).forEach {
            assertFailsWith<IllegalArgumentException> { ScoreReducer.reduce(MatchFormat.OpenEnded, it) }
        }
        assertFailsWith<IllegalArgumentException> { ScoringEvent("", 1, ScoringAction.RackVoided) }
        assertFailsWith<IllegalArgumentException> { ScoringEvent("id", 0, ScoringAction.RackVoided) }
    }

    private fun definition(first: List<MatchPlayer>, second: List<MatchPlayer>) = MatchDefinition(
        "match", "device", PoolGame.EightBall, MatchFormat.OpenEnded, ScoringMode.Quick, first, second,
    )

    @Test fun onlySinglesAndFixedDoublesWithDistinctPlayersAreAccepted() {
        val players = (1..4).map { MatchPlayer("$it", "Player $it") }
        definition(players.take(1), players.drop(1).take(1))
        definition(players.take(2), players.drop(2))
        listOf(
            emptyList<MatchPlayer>() to emptyList(),
            players.take(1) to players.drop(1).take(2),
            players.take(3) to players.take(3),
            players.take(1) to players.take(1),
        ).forEach { (first, second) ->
            assertFailsWith<IllegalArgumentException> { definition(first, second) }
        }
        assertFailsWith<IllegalArgumentException> { MatchPlayer("id", " ") }
        assertFailsWith<IllegalArgumentException> { MatchPlayer(" ", "Player") }
        assertFailsWith<IllegalArgumentException> { definition(players.take(1), players.drop(1).take(1)).copy(recorderDeviceId = "") }
    }
}
