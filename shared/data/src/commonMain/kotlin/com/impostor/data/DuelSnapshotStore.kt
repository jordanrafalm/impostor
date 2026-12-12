package com.impostor.data

/**
 * Stores one opaque snapshot. Operations perform synchronous platform I/O.
 * Callers must serialize match transitions and commit the next transition only
 * after a successful write. A failure can be indeterminate: re-read before retrying,
 * because a write or delete may have completed before an error was reported.
 */
interface DuelSnapshotStore {
    fun read(): DuelSnapshotReadResult
    fun write(snapshot: String): DuelSnapshotOperationResult
    fun delete(): DuelSnapshotOperationResult
}

sealed interface DuelSnapshotReadResult {
    data object Empty : DuelSnapshotReadResult
    class Available(val snapshot: String) : DuelSnapshotReadResult {
        override fun toString(): String = "Available(<redacted>)"
    }
    data object Invalid : DuelSnapshotReadResult
    data object TemporarilyUnavailable : DuelSnapshotReadResult
}

enum class DuelSnapshotOperationResult { Success, Failure }

/** Returns a fail-closed store if the platform or its bridge is not initialized. */
expect fun platformDuelSnapshotStore(): DuelSnapshotStore
