package com.impostor.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

class DuelSnapshotStoreTest {
    private class FakeStore : DuelSnapshotStore {
        var stored: String? = null
        var invalid = false
        var unavailable = false

        override fun read(): DuelSnapshotReadResult = when {
            unavailable -> DuelSnapshotReadResult.TemporarilyUnavailable
            invalid -> DuelSnapshotReadResult.Invalid
            stored == null -> DuelSnapshotReadResult.Empty
            else -> DuelSnapshotReadResult.Available(stored!!)
        }

        override fun write(snapshot: String): DuelSnapshotOperationResult {
            if (unavailable) return DuelSnapshotOperationResult.Failure
            stored = snapshot
            invalid = false
            return DuelSnapshotOperationResult.Success
        }

        override fun delete(): DuelSnapshotOperationResult {
            if (unavailable) return DuelSnapshotOperationResult.Failure
            stored = null
            invalid = false
            return DuelSnapshotOperationResult.Success
        }
    }

    @Test
    fun `opaque snapshots can be replaced and deleted`() {
        val store = FakeStore()
        assertSame(DuelSnapshotReadResult.Empty, store.read())
        assertEquals(DuelSnapshotOperationResult.Success, store.write(""))
        assertEquals("", assertIs<DuelSnapshotReadResult.Available>(store.read()).snapshot)
        assertEquals(DuelSnapshotOperationResult.Success, store.write("zażółć 🔒"))
        assertEquals("zażółć 🔒", assertIs<DuelSnapshotReadResult.Available>(store.read()).snapshot)
        assertEquals(DuelSnapshotOperationResult.Success, store.delete())
        assertSame(DuelSnapshotReadResult.Empty, store.read())
    }

    @Test
    fun `unavailable and invalid do not masquerade as empty`() {
        val store = FakeStore()
        store.write("private")
        store.invalid = true
        assertSame(DuelSnapshotReadResult.Invalid, store.read())
        store.unavailable = true
        assertSame(DuelSnapshotReadResult.TemporarilyUnavailable, store.read())
        assertEquals(DuelSnapshotOperationResult.Failure, store.write("replacement"))
        assertEquals(DuelSnapshotOperationResult.Failure, store.delete())
        store.unavailable = false
        store.invalid = false
        assertEquals("private", assertIs<DuelSnapshotReadResult.Available>(store.read()).snapshot)
    }

    @Test
    fun `available result does not stringify its secret`() {
        assertEquals("Available(<redacted>)", DuelSnapshotReadResult.Available("private").toString())
    }
}
