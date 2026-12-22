package com.impostor.server

import java.time.Instant
import kotlinx.serialization.json.*
import kotlin.test.*

class AccountDeletionTest {
    private val uid = "a".repeat(64)
    private val player = "b".repeat(32)
    private fun purchase(owner: String) =
        """{"name":"root/onlinePurchases/hash","fields":{"owner":{"stringValue":"$owner"}},"updateTime":"version"}""".obj()

    @Test fun deletesAllPeriodsAndOnlyOwnedPurchasesWithVersionChecks() {
        val writes = deletionWrites("root", uid, "current", player, setOf("all","2026-12-14","2026-12-21"),
            listOf(purchase(uid)), Instant.EPOCH).map { it.jsonObject }
        assertEquals("current", writes.first().getValue("currentDocument").jsonObject.getValue("updateTime").jsonPrimitive.content)
        assertEquals("""{"purgeAfter":{"timestampValue":"1970-01-02T00:00:00Z"}}""",
            writes.first().getValue("update").jsonObject.getValue("fields").toString())
        assertEquals(listOf("root/onlineSessions/$uid", "root/onlineRanks/all/players/$player",
            "root/onlineRanks/2026-12-14/players/$player", "root/onlineRanks/2026-12-21/players/$player",
            "root/onlinePurchases/hash"), writes.drop(1).map { it.getValue("delete").jsonPrimitive.content })
        assertEquals("""{"updateTime":"version"}""", writes.last()["currentDocument"].toString())
        assertFailsWith<IllegalArgumentException> {
            deletionWrites("root", uid, null, null, emptySet(), listOf(purchase("other")), Instant.EPOCH)
        }
    }

    @Test fun guestWithoutMatchesHasNoRankingWrites() {
        val writes = deletionWrites("root", uid, null, null, setOf("all"), emptyList(), Instant.EPOCH)
        assertEquals(2, writes.size)
        assertEquals("""{"exists":false}""", writes.first().jsonObject["currentDocument"].toString())
    }
}
