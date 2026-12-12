package com.impostor.data

import com.impostor.domain.ClassicDuelSnapshotV1
import com.impostor.domain.ClassicDuelPhase
import com.impostor.domain.ClassicDuelHandoffPurpose
import com.impostor.domain.DuelSeat
import com.impostor.domain.TrialRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface ClassicDuelSessionResult {
    class Available(val persisted: PersistedClassicDuel) : ClassicDuelSessionResult {
        override fun toString(): String = "Available(<redacted>)"
    }
    data object Empty : ClassicDuelSessionResult
    data object Invalid : ClassicDuelSessionResult
    data object TemporarilyUnavailable : ClassicDuelSessionResult
    data object Conflict : ClassicDuelSessionResult
}

// All instances in this process share one snapshot and one trial-accounting boundary.
private val duelSessionMutex = Mutex()
private var uncertainDuelWrite = false

/**
 * Coordinates a single persisted match. IDs must be unique and never reused.
 * The caller must display restored games behind a privacy handoff.
 *
 * A failed write or delete is indeterminate. No proposed state is returned on
 * failure; the store is reread and a later read retries any uncertain write.
 */
class ClassicDuelSessionCoordinator(
    private val store: DuelSnapshotStore,
    private val trialRepository: TrialRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun create(
        matchId: String,
        snapshot: ClassicDuelSnapshotV1,
        requiresTrial: Boolean,
    ): ClassicDuelSessionResult = locked {
        when (val current = readStored()) {
            ClassicDuelSessionResult.Empty -> Unit
            is ClassicDuelSessionResult.Available -> return@locked ClassicDuelSessionResult.Conflict
            else -> return@locked current
        }
        if (matchId.isBlank() || !snapshot.isFreshMatch()) return@locked ClassicDuelSessionResult.Invalid
        val persisted = PersistedClassicDuel(matchId, requiresTrial, snapshot)
        val encoded = encode(persisted) ?: return@locked ClassicDuelSessionResult.Invalid
        val canonical = decode(encoded) ?: return@locked ClassicDuelSessionResult.Invalid
        if (!write(encoded)) return@locked ClassicDuelSessionResult.TemporarilyUnavailable
        finishPending(canonical)
    }

    suspend fun read(): ClassicDuelSessionResult = locked {
        when (val stored = readStored()) {
            is ClassicDuelSessionResult.Available -> finishPending(stored.persisted)
            else -> stored
        }
    }

    /**
     * Compare against the last committed snapshot, rejecting stale transitions.
     * The caller derives [updated] using the domain reducer.
     */
    suspend fun update(
        matchId: String,
        expected: ClassicDuelSnapshotV1,
        updated: ClassicDuelSnapshotV1,
    ): ClassicDuelSessionResult = locked {
        val stored = when (val result = readStored()) {
            is ClassicDuelSessionResult.Available -> result.persisted
            else -> return@locked result
        }
        if (stored.trialPending) return@locked ClassicDuelSessionResult.TemporarilyUnavailable
        if (stored.matchId != matchId || stored.snapshot != expected) {
            return@locked ClassicDuelSessionResult.Conflict
        }
        val next = stored.copy(snapshot = updated)
        val encoded = encode(next) ?: return@locked ClassicDuelSessionResult.Invalid
        val canonical = decode(encoded) ?: return@locked ClassicDuelSessionResult.Invalid
        if (!write(encoded)) return@locked ClassicDuelSessionResult.TemporarilyUnavailable
        ClassicDuelSessionResult.Available(canonical)
    }

    /** Atomically replace only the expected finished match with a fresh match. */
    suspend fun rematch(
        previousMatchId: String,
        expectedFinished: ClassicDuelSnapshotV1,
        newMatchId: String,
        snapshot: ClassicDuelSnapshotV1,
        requiresTrial: Boolean,
    ): ClassicDuelSessionResult = locked {
        val previous = when (val result = readStored()) {
            is ClassicDuelSessionResult.Available -> result.persisted
            else -> return@locked result
        }
        if (previous.trialPending) return@locked ClassicDuelSessionResult.TemporarilyUnavailable
        if (previous.matchId != previousMatchId || previous.snapshot != expectedFinished) {
            return@locked ClassicDuelSessionResult.Conflict
        }
        if (expectedFinished.phase !is ClassicDuelPhase.MatchFinished) {
            return@locked ClassicDuelSessionResult.Conflict
        }
        if (newMatchId.isBlank() || newMatchId == previousMatchId ||
            snapshot.setup != expectedFinished.setup || !snapshot.isFreshMatch()
        ) return@locked ClassicDuelSessionResult.Invalid
        val replacement = PersistedClassicDuel(newMatchId, requiresTrial, snapshot)
        val encoded = encode(replacement) ?: return@locked ClassicDuelSessionResult.Invalid
        val canonical = decode(encoded) ?: return@locked ClassicDuelSessionResult.Invalid
        if (!write(encoded)) return@locked ClassicDuelSessionResult.TemporarilyUnavailable
        finishPending(canonical)
    }

    suspend fun delete(): ClassicDuelSessionResult = locked {
        try {
            if (store.delete() == DuelSnapshotOperationResult.Success) {
                uncertainDuelWrite = false
                ClassicDuelSessionResult.Empty
            } else {
                reconcileAfterFailure()
                ClassicDuelSessionResult.TemporarilyUnavailable
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            reconcileAfterFailure()
            ClassicDuelSessionResult.TemporarilyUnavailable
        }
    }

    private suspend fun finishPending(persisted: PersistedClassicDuel): ClassicDuelSessionResult {
        if (!persisted.trialPending) return ClassicDuelSessionResult.Available(persisted)
        val acknowledgement = trialRepository as? DurableTrialAcknowledgement
            ?: return ClassicDuelSessionResult.TemporarilyUnavailable
        try {
            if (!acknowledgement.supportsDurableTrialAccounting) {
                return ClassicDuelSessionResult.TemporarilyUnavailable
            }
            trialRepository.recordStartedGame(persisted.matchId)
            if (!acknowledgement.acknowledgeRecordedGame(persisted.matchId)) {
                reconcileAfterFailure()
                return ClassicDuelSessionResult.TemporarilyUnavailable
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            reconcileAfterFailure()
            return ClassicDuelSessionResult.TemporarilyUnavailable
        }
        val started = persisted.copy(trialPending = false)
        val encoded = encode(started) ?: return ClassicDuelSessionResult.Invalid
        if (!write(encoded)) return ClassicDuelSessionResult.TemporarilyUnavailable
        return ClassicDuelSessionResult.Available(started)
    }

    private fun readStored(): ClassicDuelSessionResult {
        return try {
            when (val result = store.read()) {
                DuelSnapshotReadResult.Empty -> {
                    uncertainDuelWrite = false
                    ClassicDuelSessionResult.Empty
                }
                DuelSnapshotReadResult.Invalid -> ClassicDuelSessionResult.Invalid
                DuelSnapshotReadResult.TemporarilyUnavailable -> ClassicDuelSessionResult.TemporarilyUnavailable
                is DuelSnapshotReadResult.Available -> {
                    val persisted = try {
                        decodePersistedClassicDuel(result.snapshot)
                    } catch (_: Exception) {
                        return ClassicDuelSessionResult.Invalid
                    }
                    if (uncertainDuelWrite && !write(result.snapshot)) {
                        ClassicDuelSessionResult.TemporarilyUnavailable
                    } else {
                        ClassicDuelSessionResult.Available(persisted)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ClassicDuelSessionResult.TemporarilyUnavailable
        }
    }

    private fun encode(value: PersistedClassicDuel): String? = try {
        encodePersistedClassicDuel(value)
    } catch (_: Exception) {
        null
    }

    private fun decode(value: String): PersistedClassicDuel? = try {
        decodePersistedClassicDuel(value)
    } catch (_: Exception) {
        null
    }

    private fun write(encoded: String): Boolean = try {
        if (store.write(encoded) == DuelSnapshotOperationResult.Success) {
            uncertainDuelWrite = false
            true
        } else {
            uncertainDuelWrite = true
            reconcileAfterFailure()
            false
        }
    } catch (e: CancellationException) {
        uncertainDuelWrite = true
        throw e
    } catch (_: Exception) {
        uncertainDuelWrite = true
        reconcileAfterFailure()
        false
    }

    private fun reconcileAfterFailure() {
        try {
            store.read()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Failure remains unavailable; never expose or log the returned payload.
        }
    }

    private suspend fun <T> locked(block: suspend () -> T): T =
        withContext(ioDispatcher) { duelSessionMutex.withLock { block() } }
}

private fun ClassicDuelSnapshotV1.isFreshMatch(): Boolean =
    roundNumber == 1 &&
        phase == ClassicDuelPhase.Handoff(DuelSeat.FIRST, ClassicDuelHandoffPurpose.ROLE_CARD) &&
        scores.keys == DuelSeat.entries.toSet() && scores.values.all { it == 0 } &&
        previousRoundRoles == null && result == null &&
        usedPromptIds == setOf(round.prompt.id) &&
        round.roleCardsCompleted.isEmpty() && round.associations.isEmpty() &&
        round.votes.isEmpty() && round.guesses.isEmpty() && round.privateTurnCompletedBy.isEmpty() &&
        round.guessJudgments.isEmpty() && round.associationChallenges.isEmpty() &&
        round.adjudicationConfirmedBy.isEmpty()
