package com.impostor.data

import com.impostor.domain.ClassicDuelGame
import com.impostor.domain.ClassicDuelMatch
import com.impostor.domain.ClassicDuelPhase
import com.impostor.domain.ClassicDuelPlayer
import com.impostor.domain.ClassicDuelPrompt
import com.impostor.domain.ClassicDuelSetup
import com.impostor.domain.ClassicDuelVote
import com.impostor.domain.DuelSeat
import com.impostor.domain.RandomSource
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ClassicDuelSessionCoordinatorTest {
    private val initial = ClassicDuelGame.start(
        ClassicDuelSetup(
            listOf(ClassicDuelPlayer("a", "Alice"), ClassicDuelPlayer("b", "Bob")),
            setOf("animals"),
        ),
        listOf(ClassicDuelPrompt("fox", "animals", "Animals", "private word")),
        RandomSource { 0 },
    )
    private val snapshot = ClassicDuelGame.exportSnapshot(initial)
    private val updated = ClassicDuelGame.exportSnapshot(ClassicDuelGame.revealRoleCard(initial, DuelSeat.FIRST))

    private class FakeSnapshotStore : DuelSnapshotStore {
        var value: String? = null
        var writes = 0
        var reads = 0
        var failWriteAt: Int? = null
        var failAfterWrite = false
        var unavailable = false
        var failDelete = false

        override fun read(): DuelSnapshotReadResult {
            reads++
            if (unavailable) return DuelSnapshotReadResult.TemporarilyUnavailable
            return value?.let(DuelSnapshotReadResult::Available) ?: DuelSnapshotReadResult.Empty
        }

        override fun write(snapshot: String): DuelSnapshotOperationResult {
            writes++
            if (writes == failWriteAt) {
                if (failAfterWrite) value = snapshot
                return DuelSnapshotOperationResult.Failure
            }
            value = snapshot
            return DuelSnapshotOperationResult.Success
        }

        override fun delete(): DuelSnapshotOperationResult {
            if (failDelete) return DuelSnapshotOperationResult.Failure
            value = null
            return DuelSnapshotOperationResult.Success
        }
    }

    private class FakeDurableTrialStore : DurableTrialStore {
        var memory = CachedTrialState(0, null)
        var disk = memory
        var failFlush = false
        var writes = 0
        override fun read() = memory
        override fun write(state: CachedTrialState) {
            writes++
            memory = state
        }
        override fun writeDurably(state: CachedTrialState): Boolean {
            memory = state
            if (failFlush) return false
            disk = state
            return true
        }
        fun crash() { memory = disk }
    }

    @Test
    fun `combined voting and final results persist across every transition`() = runTest {
        val store = FakeSnapshotStore()
        val coordinator = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(FakeDurableTrialStore()), StandardTestDispatcher(testScheduler))
        val prompts = listOf(ClassicDuelPrompt("fox", "animals", "Animals", "private word"))
        var match = ClassicDuelGame.start(initial.setup, prompts, RandomSource { if (it == 100) 68 else 0 })
        assertIs<ClassicDuelSessionResult.Available>(coordinator.create("combined", ClassicDuelGame.exportSnapshot(match), false))

        suspend fun step(transition: (ClassicDuelMatch) -> ClassicDuelMatch) {
            val before = ClassicDuelGame.exportSnapshot(match)
            val after = ClassicDuelGame.exportSnapshot(transition(match))
            assertIs<ClassicDuelSessionResult.Available>(coordinator.update("combined", before, after))
            val restored = assertIs<ClassicDuelSessionResult.Available>(coordinator.read()).persisted.snapshot
            assertEquals(after, restored)
            match = ClassicDuelGame.restoreSnapshot(restored)
        }

        for (seat in DuelSeat.entries) {
            step { ClassicDuelGame.revealRoleCard(it, seat) }
            step { ClassicDuelGame.hideRoleCard(it, seat) }
        }
        while (match.phase is ClassicDuelPhase.AssociationTurn) {
            val seat = (match.phase as ClassicDuelPhase.AssociationTurn).player
            step { ClassicDuelGame.completeAssociation(it, seat) }
        }
        for (seat in DuelSeat.entries) {
            step { ClassicDuelGame.revealPrivateVote(it, seat) }
            step {
                ClassicDuelGame.submitPrivateTurn(
                    it, seat, ClassicDuelVote.OPPONENT_KNOWS_WORD,
                    if (ClassicDuelGame.canGuessDuringVote(it, seat)) "private word" else null,
                )
            }
        }
        assertEquals(ClassicDuelPhase.ReadyToRevealResults, match.phase)
        step { ClassicDuelGame.finalizeTrustedRound(it) }
        assertEquals(2, ClassicDuelGame.roundResult(match).scoreBreakdown.getValue(DuelSeat.FIRST).correctWordGuess)
    }

    @Test
    fun `pending match is durably counted once before exposure and after recovery`() = runTest {
        val store = FakeSnapshotStore()
        val trial = FakeDurableTrialStore()
        val coordinator = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), StandardTestDispatcher(testScheduler))

        val result = assertIs<ClassicDuelSessionResult.Available>(coordinator.create("id-1", snapshot, true))
        assertFalse(result.persisted.trialPending)
        assertTrue(result.persisted.trialGranted)
        assertEquals(1, trial.disk.startedGames)
        assertEquals(setOf("id-1"), trial.disk.countedSessionIds)
        trial.crash()
        val reopened = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), StandardTestDispatcher(testScheduler))
        val restored = assertIs<ClassicDuelSessionResult.Available>(reopened.read()).persisted
        assertEquals(snapshot, restored.snapshot)
        assertTrue(restored.trialGranted)
        assertEquals(1, trial.disk.startedGames)
    }

    @Test
    fun `failed initial snapshot write never charges and rereads`() = runTest {
        val store = FakeSnapshotStore().apply { failWriteAt = 1 }
        val trial = FakeDurableTrialStore()
        val coordinator = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), StandardTestDispatcher(testScheduler))
        assertSame(ClassicDuelSessionResult.TemporarilyUnavailable, coordinator.create("id-2", snapshot, true))
        assertEquals(0, trial.writes)
        assertTrue(store.reads >= 2)
        assertSame(ClassicDuelSessionResult.Empty, coordinator.read())
    }

    @Test
    fun `failed trial flush never exposes and retry survives crash`() = runTest {
        val store = FakeSnapshotStore()
        val trial = FakeDurableTrialStore().apply { failFlush = true }
        val coordinator = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), StandardTestDispatcher(testScheduler))
        assertSame(ClassicDuelSessionResult.TemporarilyUnavailable, coordinator.create("id-3", snapshot, true))
        assertEquals(0, trial.disk.startedGames)
        assertTrue(decodePersistedClassicDuel(store.value!!).trialPending)
        trial.crash()
        trial.failFlush = false
        val reopened = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), StandardTestDispatcher(testScheduler))
        assertIs<ClassicDuelSessionResult.Available>(reopened.read())
        assertEquals(1, trial.disk.startedGames)
    }

    @Test
    fun `failed pending clearance after charge retries without another charge`() = runTest {
        val store = FakeSnapshotStore().apply { failWriteAt = 2 }
        val trial = FakeDurableTrialStore()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val coordinator = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), dispatcher)
        assertSame(ClassicDuelSessionResult.TemporarilyUnavailable, coordinator.create("id-4", snapshot, true))
        assertEquals(1, trial.disk.startedGames)
        trial.crash()
        val reopened = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), dispatcher)
        assertIs<ClassicDuelSessionResult.Available>(reopened.read())
        assertEquals(1, trial.disk.startedGames)
        assertEquals(1, trial.writes)
    }

    @Test
    fun `indeterminate update is not exposed until successfully rewritten`() = runTest {
        val store = FakeSnapshotStore()
        val trial = FakeDurableTrialStore()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val coordinator = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), dispatcher)
        assertIs<ClassicDuelSessionResult.Available>(coordinator.create("id-5", snapshot, false))
        store.failWriteAt = 2
        store.failAfterWrite = true
        assertSame(ClassicDuelSessionResult.TemporarilyUnavailable, coordinator.update("id-5", snapshot, updated))
        store.failWriteAt = 3
        val secondCoordinator = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), dispatcher)
        assertSame(ClassicDuelSessionResult.TemporarilyUnavailable, secondCoordinator.read())
        assertEquals(updated, assertIs<ClassicDuelSessionResult.Available>(secondCoordinator.read()).persisted.snapshot)
        assertSame(ClassicDuelSessionResult.Conflict, coordinator.update("id-5", snapshot, updated))
    }

    @Test
    fun `store without durable acknowledgement never consumes trial`() = runTest {
        var writes = 0
        val trial = object : TrialStore {
            override fun read() = CachedTrialState(0, null)
            override fun write(state: CachedTrialState) { writes++ }
        }
        val store = FakeSnapshotStore()
        val coordinator = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), StandardTestDispatcher(testScheduler))
        assertSame(ClassicDuelSessionResult.TemporarilyUnavailable, coordinator.create("id-6", snapshot, true))
        assertEquals(0, writes)
        assertTrue(decodePersistedClassicDuel(store.value!!).trialPending)
    }

    @Test
    fun `exhausted trial cannot acknowledge a new match`() = runTest {
        val store = FakeSnapshotStore()
        val trial = FakeDurableTrialStore().apply {
            memory = CachedTrialState(5, "old")
            disk = memory
        }
        val coordinator = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), StandardTestDispatcher(testScheduler))
        assertSame(ClassicDuelSessionResult.TemporarilyUnavailable, coordinator.create("new", snapshot, true))
        assertEquals(5, trial.disk.startedGames)
        assertTrue(decodePersistedClassicDuel(store.value!!).trialPending)
    }

    @Test
    fun `legacy last session is acknowledged without consuming another game`() = runTest {
        val store = FakeSnapshotStore()
        val trial = FakeDurableTrialStore().apply {
            memory = CachedTrialState(3, "legacy-id")
            disk = memory
        }
        val coordinator = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), StandardTestDispatcher(testScheduler))
        assertIs<ClassicDuelSessionResult.Available>(coordinator.create("legacy-id", snapshot, true))
        assertEquals(3, trial.disk.startedGames)
        assertEquals(0, trial.writes)
    }

    @Test
    fun `rematch preserves finished match on failed replacement and charges new ID once`() = runTest {
        val finished = finishedSnapshot()
        val old = encodePersistedClassicDuel(PersistedClassicDuel("old-id", false, finished))
        val store = FakeSnapshotStore().apply { value = old; failWriteAt = 1 }
        val trial = FakeDurableTrialStore()
        val coordinator = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), StandardTestDispatcher(testScheduler))
        assertSame(
            ClassicDuelSessionResult.TemporarilyUnavailable,
            coordinator.rematch("old-id", finished, "new-id", snapshot, true),
        )
        assertEquals(old, store.value)
        assertEquals(0, trial.disk.startedGames)
        assertIs<ClassicDuelSessionResult.Available>(
            coordinator.rematch("old-id", finished, "new-id", snapshot, true),
        )
        assertEquals("new-id", decodePersistedClassicDuel(store.value!!).matchId)
        assertEquals(1, trial.disk.startedGames)
        assertSame(ClassicDuelSessionResult.Conflict, coordinator.rematch("old-id", finished, "new-id", snapshot, true))
        assertEquals(1, trial.disk.startedGames)
    }

    @Test
    fun `rematch rejects an unfinished match and the same ID`() = runTest {
        val store = FakeSnapshotStore()
        val trial = FakeDurableTrialStore()
        val coordinator = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), StandardTestDispatcher(testScheduler))
        assertIs<ClassicDuelSessionResult.Available>(coordinator.create("old-id", snapshot, false))
        assertSame(ClassicDuelSessionResult.Conflict, coordinator.rematch("old-id", snapshot, "new-id", snapshot, true))
        val finished = finishedSnapshot()
        store.value = encodePersistedClassicDuel(PersistedClassicDuel("old-id", false, finished))
        assertSame(ClassicDuelSessionResult.Invalid, coordinator.rematch("old-id", finished, "old-id", snapshot, true))
        assertEquals(0, trial.disk.startedGames)
    }

    @Test
    fun `rematch recovery after a failed trial flush uses the new pending match`() = runTest {
        val finished = finishedSnapshot()
        val store = FakeSnapshotStore().apply {
            value = encodePersistedClassicDuel(PersistedClassicDuel("old-id", false, finished))
        }
        val trial = FakeDurableTrialStore().apply { failFlush = true }
        val dispatcher = StandardTestDispatcher(testScheduler)
        val coordinator = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), dispatcher)
        assertSame(
            ClassicDuelSessionResult.TemporarilyUnavailable,
            coordinator.rematch("old-id", finished, "new-id", snapshot, true),
        )
        val pending = decodePersistedClassicDuel(store.value!!)
        assertEquals("new-id", pending.matchId)
        assertTrue(pending.trialPending)
        trial.crash()
        trial.failFlush = false
        val recovered = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), dispatcher)
        assertEquals("new-id", assertIs<ClassicDuelSessionResult.Available>(recovered.read()).persisted.matchId)
        assertEquals(1, trial.disk.startedGames)
    }

    @Test
    fun `invalid unavailable delete failure and concurrent stale updates are explicit`() = runTest {
        val store = FakeSnapshotStore()
        val trial = FakeDurableTrialStore()
        val coordinator = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), StandardTestDispatcher(testScheduler))
        store.value = "{bad"
        assertSame(ClassicDuelSessionResult.Invalid, coordinator.read())
        store.unavailable = true
        assertSame(ClassicDuelSessionResult.TemporarilyUnavailable, coordinator.read())
        store.unavailable = false
        store.value = null
        assertIs<ClassicDuelSessionResult.Available>(coordinator.create("id-7", snapshot, false))
        val outcomes = List(2) { async { coordinator.update("id-7", snapshot, updated) } }.awaitAll()
        assertEquals(1, outcomes.count { it is ClassicDuelSessionResult.Available })
        assertEquals(1, outcomes.count { it == ClassicDuelSessionResult.Conflict })
        store.failDelete = true
        assertSame(ClassicDuelSessionResult.TemporarilyUnavailable, coordinator.delete())
        store.failDelete = false
        assertSame(ClassicDuelSessionResult.Empty, coordinator.delete())
        assertSame(ClassicDuelSessionResult.Empty, coordinator.read())
    }

    @Test
    fun `result string hides stored match`() = runTest {
        val coordinator = ClassicDuelSessionCoordinator(
            FakeSnapshotStore(), TrialRepositoryImpl(FakeDurableTrialStore()), StandardTestDispatcher(testScheduler),
        )
        val result = coordinator.create("id-8", snapshot, false)
        assertEquals("Available(<redacted>)", result.toString())
    }

    @Test
    fun `complete match survives recovery after each transition and charges rematch separately`() = runTest {
        val store = FakeSnapshotStore()
        val trial = FakeDurableTrialStore()
        val coordinator = ClassicDuelSessionCoordinator(store, TrialRepositoryImpl(trial), StandardTestDispatcher(testScheduler))
        val prompts = listOf(ClassicDuelPrompt("fox", "animals", "Animals", "private word"))
        val random = RandomSource { until -> if (until == 100 || until == 96) 68 else 0 }
        var match = ClassicDuelGame.start(initial.setup, prompts, random)
        assertIs<ClassicDuelSessionResult.Available>(coordinator.create("match", ClassicDuelGame.exportSnapshot(match), true))

        suspend fun step(transition: (ClassicDuelMatch) -> ClassicDuelMatch) {
            val before = ClassicDuelGame.exportSnapshot(match)
            val after = ClassicDuelGame.exportSnapshot(transition(match))
            assertIs<ClassicDuelSessionResult.Available>(coordinator.update("match", before, after))
            val restored = assertIs<ClassicDuelSessionResult.Available>(coordinator.read()).persisted.snapshot
            assertEquals(after, restored)
            match = ClassicDuelGame.restoreSnapshot(restored)
        }

        repeat(3) { round ->
            if (round > 0) step { ClassicDuelGame.nextRound(it, prompts, random) }
            for (seat in DuelSeat.entries) {
                step { ClassicDuelGame.revealRoleCard(it, seat) }
                step { ClassicDuelGame.hideRoleCard(it, seat) }
            }
            while (match.phase is ClassicDuelPhase.AssociationTurn) {
                val seat = (match.phase as ClassicDuelPhase.AssociationTurn).player
                step { ClassicDuelGame.completeAssociation(it, seat) }
            }
            for (seat in DuelSeat.entries) {
                step { ClassicDuelGame.revealPrivateVote(it, seat) }
                step { ClassicDuelGame.submitVote(it, seat, ClassicDuelVote.OPPONENT_KNOWS_WORD) }
            }
            step { ClassicDuelGame.continuePrivateDecision(it, DuelSeat.FIRST) }
            step { ClassicDuelGame.submitGuess(it, DuelSeat.FIRST, "private word") }
            step { ClassicDuelGame.continuePrivateDecision(it, DuelSeat.FIRST) }
            step { ClassicDuelGame.continuePrivateDecision(it, DuelSeat.SECOND) }
            step { ClassicDuelGame.completePrivatePass(it, DuelSeat.SECOND) }
            step { ClassicDuelGame.continuePrivateDecision(it, DuelSeat.SECOND) }
            step { ClassicDuelGame.revealResults(it) }
            step { ClassicDuelGame.confirmAdjudication(it, DuelSeat.FIRST) }
            step { ClassicDuelGame.confirmAdjudication(it, DuelSeat.SECOND) }
            step { ClassicDuelGame.finalizeRound(it) }
        }
        assertIs<ClassicDuelPhase.MatchFinished>(match.phase)
        assertEquals(1, trial.disk.startedGames)

        val replacement = ClassicDuelGame.rematch(match, prompts, random)
        assertIs<ClassicDuelSessionResult.Available>(
            coordinator.rematch(
                "match", ClassicDuelGame.exportSnapshot(match), "rematch",
                ClassicDuelGame.exportSnapshot(replacement), true,
            ),
        )
        assertEquals(2, trial.disk.startedGames)
        assertEquals(ClassicDuelGame.exportSnapshot(replacement), assertIs<ClassicDuelSessionResult.Available>(coordinator.read()).persisted.snapshot)
    }

    private fun finishedSnapshot(): com.impostor.domain.ClassicDuelSnapshotV1 {
        val setup = initial.setup
        val prompts = listOf(ClassicDuelPrompt("fox", "animals", "Animals", "private word"))
        val random = RandomSource { until -> if (until == 100 || until == 96) 68 else 0 }
        var match = ClassicDuelGame.start(setup, prompts, random)
        repeat(3) { round ->
            if (round > 0) match = ClassicDuelGame.nextRound(match, prompts, random)
            match = finishRound(match)
        }
        assertIs<ClassicDuelPhase.MatchFinished>(match.phase)
        return ClassicDuelGame.exportSnapshot(match)
    }

    private fun finishRound(start: ClassicDuelMatch): ClassicDuelMatch {
        var match = start
        for (seat in DuelSeat.entries) {
            match = ClassicDuelGame.revealRoleCard(match, seat)
            match = ClassicDuelGame.hideRoleCard(match, seat)
        }
        while (match.phase is ClassicDuelPhase.AssociationTurn) {
            match = ClassicDuelGame.completeAssociation(match, (match.phase as ClassicDuelPhase.AssociationTurn).player)
        }
        for (seat in DuelSeat.entries) {
            match = ClassicDuelGame.revealPrivateVote(match, seat)
            match = ClassicDuelGame.submitVote(match, seat, ClassicDuelVote.OPPONENT_KNOWS_WORD)
        }
        match = ClassicDuelGame.continuePrivateDecision(match, DuelSeat.FIRST)
        match = ClassicDuelGame.submitGuess(match, DuelSeat.FIRST, "private word")
        match = ClassicDuelGame.continuePrivateDecision(match, DuelSeat.FIRST)
        match = ClassicDuelGame.continuePrivateDecision(match, DuelSeat.SECOND)
        match = ClassicDuelGame.completePrivatePass(match, DuelSeat.SECOND)
        match = ClassicDuelGame.continuePrivateDecision(match, DuelSeat.SECOND)
        match = ClassicDuelGame.revealResults(match)
        match = ClassicDuelGame.confirmAdjudication(match, DuelSeat.FIRST)
        match = ClassicDuelGame.confirmAdjudication(match, DuelSeat.SECOND)
        return ClassicDuelGame.finalizeRound(match)
    }
}
