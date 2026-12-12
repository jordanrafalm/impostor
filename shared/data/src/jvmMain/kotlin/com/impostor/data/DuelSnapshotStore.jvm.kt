package com.impostor.data

actual fun platformDuelSnapshotStore(): DuelSnapshotStore = UnavailableDuelSnapshotStore

private object UnavailableDuelSnapshotStore : DuelSnapshotStore {
    override fun read() = DuelSnapshotReadResult.TemporarilyUnavailable
    override fun write(snapshot: String) = DuelSnapshotOperationResult.Failure
    override fun delete() = DuelSnapshotOperationResult.Failure
}
