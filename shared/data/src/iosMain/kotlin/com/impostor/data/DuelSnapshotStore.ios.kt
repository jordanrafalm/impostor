package com.impostor.data

import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSUUID

private const val REQUEST = "com.impostor.duel.snapshot.request"
private const val RESPONSE = "com.impostor.duel.snapshot.response"

actual fun platformDuelSnapshotStore(): DuelSnapshotStore = IosDuelSnapshotStore()

private class IosDuelSnapshotStore : DuelSnapshotStore {
    override fun read(): DuelSnapshotReadResult {
        val response = request("read")
        return when (response?.get("status")) {
            "empty" -> DuelSnapshotReadResult.Empty
            "available" -> (response["snapshot"] as? String)?.let(DuelSnapshotReadResult::Available)
                ?: DuelSnapshotReadResult.TemporarilyUnavailable
            "invalid" -> DuelSnapshotReadResult.Invalid
            else -> DuelSnapshotReadResult.TemporarilyUnavailable
        }
    }

    override fun write(snapshot: String): DuelSnapshotOperationResult {
        try {
            snapshot.encodeToByteArray(throwOnInvalidSequence = true)
        } catch (_: Exception) {
            return DuelSnapshotOperationResult.Failure
        }
        return operationResult(request("write", snapshot))
    }

    override fun delete(): DuelSnapshotOperationResult = operationResult(request("delete"))

    private fun operationResult(response: Map<Any?, *>?): DuelSnapshotOperationResult =
        if (response?.get("status") == "success") DuelSnapshotOperationResult.Success
        else DuelSnapshotOperationResult.Failure

    // NotificationCenter delivers synchronously on the posting thread. A missing bridge
    // therefore fails closed immediately rather than suspending forever.
    private fun request(action: String, snapshot: String? = null): Map<Any?, *>? {
        val center = NSNotificationCenter.defaultCenter
        val requestId = NSUUID.UUID().UUIDString
        var response: Map<Any?, *>? = null
        val observer = center.addObserverForName(RESPONSE, null, null) { notification ->
            val values = notification?.userInfo
            if (values?.get("requestId") == requestId) response = values
        }
        try {
            val values = mutableMapOf<Any?, Any?>("requestId" to requestId, "action" to action)
            if (snapshot != null) values["snapshot"] = snapshot
            center.postNotificationName(REQUEST, null, values)
        } finally {
            center.removeObserver(observer)
        }
        return response
    }
}
