package com.impostor.data

import com.impostor.data.online.RemoteOnline
import com.impostor.domain.online.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.test.*

class RemoteOnlineCompatibilityTest {
    @Test fun deletionNeedsExplicitConfirmationAndNeverRetries() = runTest {
        for (response in listOf("", "{}", """{"deleted":"true"}""", """{"deleted":false}""", """{"error":"invalid"}""", """{"deleted":true}""")) {
            var calls = 0
            val remote = RemoteOnline {
                calls++
                assertEquals("""{"op":"DELETE_ACCOUNT"}""", it)
                response
            }
            assertEquals(response == """{"deleted":true}""", remote.deleteAccount())
            assertEquals(1, calls)
        }
        assertFalse(RemoteOnline { error("Offline") }.deleteAccount())
    }

    @Test fun oldServerCanStartAndRevealWithNickname() = runTest {
        val calls = mutableListOf<Request>()
        val game = Match.start("m", "cat", "word", 0, Random(5))
        val remote = RemoteOnline { body ->
            val request = Json.decodeFromString<Request>(body)
            calls += request
            val reply = when {
                "\"nickname\"" in body -> Reply(error = "invalid")
                request.op == Op.START -> Reply(game.view(0))
                request.op == Op.STEP -> Reply(game.expire(game.deadline).view(game.deadline))
                else -> Reply()
            }
            Json.encodeToString(reply)
        }
        val start = Request(Op.START, categories = setOf("places"), nickname = "Test")
        val intro = assertNotNull(remote.execute(start).view)
        assertEquals(Phase.INTRO, intro.phase)
        assertEquals(listOf(start, start.copy(nickname = "")), calls)
        assertEquals(Phase.REVEAL, remote.execute(Request(Op.STEP, id = intro.id)).view?.phase)
    }

    @Test fun noRetryForAcceptedStartOrOtherErrors() = runTest {
        val start = Request(Op.START, nickname = "Test")
        for (error in listOf(null, "limit", "category", "identity", "unavailable")) {
            var count = 0
            val remote = RemoteOnline {
                count++
                assertEquals(start, Json.decodeFromString<Request>(it))
                Json.encodeToString(Reply(error = error))
            }
            assertEquals(error, remote.execute(start).error)
            assertEquals(1, count)
        }
    }
}
