package com.example.apptemplate.feature.match.presentation

import com.example.apptemplate.domain.match.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import kotlin.test.*

private class FakeMatches : MatchRepository {
    val matches = MutableStateFlow<List<SavedMatch>>(emptyList())
    var createCount = 0
    var saveFailure = false
    var loadFailure = false
    var gate: CompletableDeferred<Unit>? = null
    override fun observeMatches(): Flow<List<SavedMatch>> = flow {
        if (loadFailure) error("unreadable")
        emitAll(matches)
    }
    override suspend fun create(definition: MatchDefinition): SavedMatch {
        createCount++
        gate?.await()
        if (saveFailure) error("disk full")
        return SavedMatch(definition, emptyList(), MatchStatus.Active, 0, "2026-12-24T00:00:00Z").also { matches.value = listOf(it) }
    }
    override suspend fun record(id: String, expectedRevision: Long, action: ScoringAction): SavedMatch {
        if (saveFailure) error("disk full")
        val match = matches.value.single { it.definition.id == id }
        require(match.revision == expectedRevision)
        return match.copy(events = match.events + ScoringEvent("event-${match.revision}", match.events.size.toLong() + 1, action), revision = match.revision + 1)
            .also { it.score; matches.value = listOf(it) }
    }
    override suspend fun setStatus(id: String, expectedRevision: Long, status: MatchStatus): SavedMatch {
        val match = matches.value.single { it.definition.id == id }
        return match.copy(status = status, revision = match.revision + 1).also { matches.value = listOf(it) }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MatchViewModelTest {
    @BeforeTest fun setup() { Dispatchers.setMain(StandardTestDispatcher()) }
    @AfterTest fun teardown() { Dispatchers.resetMain() }

    @Test fun invalidSetupNeverWritesAndValidSetupTrimsGuestNames() = runTest {
        val repo = FakeMatches()
        val vm = MatchViewModel(repo)
        runCurrent()
        vm.showSetup()
        vm.start(" ", "Sam", PoolGame.EightBall, "race", "5")
        assertEquals(MatchError.Setup, vm.state.value.error)
        vm.start("Alex", "Sam", PoolGame.EightBall, "best", "4")
        assertEquals(0, repo.createCount)
        vm.start("  Álex ", " Sam ", PoolGame.NineBall, "best", "3")
        runCurrent()
        val match = requireNotNull(vm.state.value.selected)
        assertEquals("Álex", match.definition.firstPlayers.single().displayName)
        assertEquals(MatchFormat.BestOf(3), match.definition.format)
        assertFalse(vm.state.value.creating)
    }

    @Test fun repeatedTapsWhileSavingDoNotCreateDuplicateMatches() = runTest {
        val repo = FakeMatches().apply { gate = CompletableDeferred() }
        val vm = MatchViewModel(repo)
        runCurrent()
        vm.start("Alex", "Sam", PoolGame.EightBall, "open", "")
        vm.start("Alex", "Sam", PoolGame.EightBall, "open", "")
        runCurrent()
        assertTrue(vm.state.value.busy)
        assertEquals(1, repo.createCount)
        repo.gate?.complete(Unit)
        runCurrent()
        assertFalse(vm.state.value.busy)
        assertEquals(1, vm.state.value.matches.size)
    }

    @Test fun failedWriteDoesNotOptimisticallyChangeScoreAndCanBeRetried() = runTest {
        val repo = FakeMatches()
        val vm = MatchViewModel(repo)
        runCurrent()
        vm.start("Alex", "Sam", PoolGame.TenBall, "race", "2")
        runCurrent()
        repo.saveFailure = true
        vm.record(ScoringAction.RackWon(Side.First))
        runCurrent()
        assertEquals(MatchError.Save, vm.state.value.error)
        assertEquals(0, vm.state.value.selected?.score?.firstRacks)
        repo.saveFailure = false
        vm.record(ScoringAction.RackWon(Side.First))
        runCurrent()
        assertEquals(1, vm.state.value.selected?.score?.firstRacks)
        assertNull(vm.state.value.error)
    }

    @Test fun reloadRecoversFromReadFailureWithoutOverwritingHistory() = runTest {
        val repo = FakeMatches().apply { loadFailure = true }
        val vm = MatchViewModel(repo)
        runCurrent()
        assertEquals(MatchError.Load, vm.state.value.error)
        vm.start("Alex", "Sam", PoolGame.EightBall, "open", "")
        runCurrent()
        assertEquals(0, repo.createCount)
        repo.loadFailure = false
        vm.reload()
        runCurrent()
        assertNull(vm.state.value.error)
        assertFalse(vm.state.value.loading)
    }

    @Test fun reconstructedScreenFindsOngoingMatchAndLocalHistory() = runTest {
        val repo = FakeMatches()
        val first = MatchViewModel(repo)
        runCurrent()
        first.start("Alex", "Sam", PoolGame.HouseRules, "open", "")
        runCurrent()
        first.record(ScoringAction.FoulRecorded(Side.Second))
        runCurrent()
        first.status(MatchStatus.Paused)
        runCurrent()
        val reconstructed = MatchViewModel(repo)
        runCurrent()
        val ongoing = requireNotNull(reconstructed.state.value.ongoing)
        reconstructed.select(ongoing.definition.id)
        assertEquals(1, reconstructed.state.value.selected?.score?.secondFouls)
        reconstructed.status(MatchStatus.Finished)
        runCurrent()
        reconstructed.showHistory()
        assertNull(reconstructed.state.value.ongoing)
        assertTrue(reconstructed.state.value.matches.single().isClosed)
    }
}
