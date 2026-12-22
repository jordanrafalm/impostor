package com.impostor.data.online

import com.impostor.domain.online.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

internal const val DELETE_GUEST = """{"op":"DELETE_ACCOUNT"}"""
internal const val DELETED_GUEST = """{"deleted":true}"""

class RemoteOnline(private val post: suspend (String) -> String) : OnlineSessionRepository {
    // Both ranking columns can trigger the first anonymous sign-in on a new install.
    private val session = Mutex()

    // A native transport must finish Firebase deletion before forwarding the acknowledgement.
    override suspend fun deleteAccount(): Boolean = session.withLock {
        kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
            try {
                post(DELETE_GUEST).trim() == DELETED_GUEST
            } catch (_: Exception) {
                false
            }
        }
    }

    override suspend fun execute(request: Request): Reply = session.withLock {
        val reply = exchange(request)
        // Old servers cannot represent a rematch. Never silently replace it with a new table.
        if (request.op == Op.START && request.cast && reply.error == "invalid" && reply.view == null) {
            if (request.rematch || request.flirt || request.innuendo) return@withLock reply
            return@withLock exchange(request.copy(cast = false, adult = false))
        }
        // Older servers strictly decode START and reject the new nickname field.
        // Keep the same idempotency key and category selection on the single retry.
        if (request.op == Op.START && request.nickname.isNotBlank() &&
            reply.error == "invalid" && reply.view == null) {
            exchange(request.copy(nickname = ""))
        } else reply
    }

    private suspend fun exchange(request: Request): Reply = try {
        withTimeoutOrNull(20000L) {
            Json.decodeFromString<Reply>(post(Json.encodeToString(request)))
        } ?: Reply(error = "unavailable")
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (_: Exception) {
        Reply(error = "unavailable")
    }
}
