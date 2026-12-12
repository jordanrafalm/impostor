package com.impostor.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class DuelSnapshotStoreJvmTest {
    @Test
    fun `unsupported platform fails closed`() {
        val store = platformDuelSnapshotStore()
        assertSame(DuelSnapshotReadResult.TemporarilyUnavailable, store.read())
        assertEquals(DuelSnapshotOperationResult.Failure, store.write("private"))
        assertEquals(DuelSnapshotOperationResult.Failure, store.delete())
    }
}
