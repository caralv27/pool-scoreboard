package com.example.apptemplate.data.match

import com.example.apptemplate.database.LocalDatabase
import com.example.apptemplate.database.LocalDatabaseFactory
import com.example.apptemplate.domain.match.*
import com.powersync.DatabaseDriverFactory
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.*

internal expect fun testDriver(): DatabaseDriverFactory
internal expect fun deleteFixture(fileName: String)

class LocalMatchRepositoryTest {
    private fun definition(id: String = "match-1", game: PoolGame = PoolGame.EightBall, format: MatchFormat = MatchFormat.RaceTo(2)) = MatchDefinition(
        id, "placeholder", game, format, ScoringMode.Quick, listOf(MatchPlayer("player-1", "Álex")), listOf(MatchPlayer("player-2", "Sam")),
    )

    private suspend fun fixture(block: suspend (LocalDatabaseFactory, String, LocalDatabase, LocalMatchRepository) -> Unit) {
        val fileName = "m1-test-${Random.nextLong().toULong()}.db"
        val factory = LocalDatabaseFactory(testDriver())
        val store = factory.open(guestMatchSchema, fileName)
        try { withContext(Dispatchers.Default) { withTimeout(20_000) { block(factory, fileName, store, LocalMatchRepository(store)) } } }
        finally { store.close(); deleteFixture(fileName) }
    }

    @Test fun completeMatchPersistsExactHistoryAcrossReopen() = runTest {
        fixture { factory, fileName, store, repo ->
            val original = repo.create(definition())
            var match = repo.record(original.definition.id, 0, ScoringAction.RackWon(Side.First))
            match = repo.record(match.definition.id, match.revision, ScoringAction.FoulRecorded(Side.Second))
            match = repo.record(match.definition.id, match.revision, ScoringAction.RackWon(Side.Second))
            match = repo.record(match.definition.id, match.revision, ScoringAction.UndoLast)
            match = repo.setStatus(match.definition.id, match.revision, MatchStatus.Paused)
            assertEquals(MatchScore(firstRacks = 1, secondFouls = 1), match.score)
            store.close()
            val reopened = factory.open(guestMatchSchema, fileName)
            try {
                val nextRepo = LocalMatchRepository(reopened)
                assertEquals(match, nextRepo.observeMatches().first().single())
                match = nextRepo.setStatus(match.definition.id, match.revision, MatchStatus.Active)
                match = nextRepo.record(match.definition.id, match.revision, ScoringAction.RackWon(Side.First))
                match = nextRepo.setStatus(match.definition.id, match.revision, MatchStatus.Finished)
                assertEquals(MatchStatus.Finished, match.status)
                assertEquals(5, match.events.size)
                assertEquals(MatchScore(firstRacks = 2, secondFouls = 1), match.score)
                assertEquals(match, nextRepo.observeMatches().first().single())
                assertNull(reopened.database.getNextCrudTransaction())
                assertFalse(reopened.database.currentStatus.connected)
            } finally { reopened.close() }
        }
    }

    @Test fun invalidAndStaleActionsRollBackWithoutAppending() = runTest {
        fixture { _, _, _, repo ->
            val initial = repo.create(definition(format = MatchFormat.RaceTo(1)))
            assertFails { repo.record(initial.definition.id, 0, ScoringAction.UndoLast) }
            assertFails { repo.setStatus(initial.definition.id, 0, MatchStatus.Finished) }
            val won = repo.record(initial.definition.id, 0, ScoringAction.RackWon(Side.First))
            assertFails { repo.record(won.definition.id, 0, ScoringAction.FoulRecorded(Side.First)) }
            assertFails { repo.record(won.definition.id, 1, ScoringAction.RackWon(Side.Second)) }
            assertEquals(won, repo.observeMatches().first().single())
            val undone = repo.record(won.definition.id, 1, ScoringAction.UndoLast)
            assertEquals(MatchScore(), undone.score)
            assertFalse(undone.canUndo)
        }
    }

    @Test fun pausedAndClosedMatchesRejectScoringAndClosedResultsStayImmutable() = runTest {
        fixture { _, _, _, repo ->
            var match = repo.create(definition(format = MatchFormat.OpenEnded))
            match = repo.setStatus(match.definition.id, match.revision, MatchStatus.Paused)
            assertFails { repo.record(match.definition.id, match.revision, ScoringAction.RackWon(Side.First)) }
            match = repo.setStatus(match.definition.id, match.revision, MatchStatus.Finished)
            assertFails { repo.setStatus(match.definition.id, match.revision, MatchStatus.Active) }
            assertFails { repo.record(match.definition.id, match.revision, ScoringAction.RackWon(Side.Second)) }
            assertEquals(match, repo.observeMatches().first().single())
        }
    }

    @Test fun oneOngoingMatchAndStableRecorderAcrossHistory() = runTest {
        fixture { _, _, _, repo ->
            val first = repo.create(definition())
            assertFails { repo.create(definition("duplicate")) }
            repo.setStatus(first.definition.id, 0, MatchStatus.Abandoned)
            val second = repo.create(definition("match-2"))
            assertEquals(first.definition.recorderDeviceId, second.definition.recorderDeviceId)
            assertNotEquals("placeholder", second.definition.recorderDeviceId)
            assertEquals(2, repo.observeMatches().first().size)
        }
    }

    @Test fun concurrentCommandsWithTheSameRevisionAcceptExactlyOne() = runTest {
        fixture { _, _, _, repo ->
            val match = repo.create(definition())
            val accepted = coroutineScope {
                listOf(Side.First, Side.Second).map { side -> async { runCatching { repo.record(match.definition.id, 0, ScoringAction.RackWon(side)) }.isSuccess } }.awaitAll()
            }
            assertEquals(1, accepted.count { it })
            val saved = repo.observeMatches().first().single()
            assertEquals(1, saved.events.size)
            assertEquals(1L, saved.revision)
        }
    }

    @Test fun observerSeesConsistentRevisionAndEvents() = runTest {
        fixture { _, _, _, repo ->
            val match = repo.create(definition())
            coroutineScope {
                val ready = CompletableDeferred<Unit>()
                val changed = async {
                    repo.observeMatches().first { matches ->
                        val current = matches.single()
                        if (current.revision == 0L) ready.complete(Unit)
                        if (current.revision == 1L) { assertEquals(1, current.events.size); true } else false
                    }
                }
                ready.await()
                repo.record(match.definition.id, 0, ScoringAction.FoulRecorded(Side.Second))
                assertEquals(1, changed.await().single().score.secondFouls)
            }
        }
    }

    @Test fun allGamesAndFormatsRoundTripAndBestOfStopsAtTarget() = runTest {
        fixture { _, _, _, repo ->
            PoolGame.entries.forEachIndexed { index, game ->
                val format = when (index) { 0 -> MatchFormat.OpenEnded; 1 -> MatchFormat.RaceTo(1); else -> MatchFormat.BestOf(3) }
                var match = repo.create(definition("match-$index", game, format))
                match = repo.record(match.definition.id, match.revision, ScoringAction.RackVoided)
                repeat(format.winsRequired ?: 1) { match = repo.record(match.definition.id, match.revision, ScoringAction.RackWon(Side.Second)) }
                match = repo.setStatus(match.definition.id, match.revision, MatchStatus.Finished)
                assertEquals(match, repo.observeMatches().first().first { it.definition.id == match.definition.id })
                assertEquals(1, match.score.voidedRacks)
            }
        }
    }
}
