package com.impostor.server

import java.time.Instant
import kotlinx.serialization.json.*

internal fun userWrite(root: String, uid: String, version: String?, fields: JsonObject) = buildJsonObject {
    putJsonObject("update") {
        put("name", "$root/onlineUsers/$uid")
        put("fields", fields)
    }
    putJsonObject("currentDocument") {
        if (version == null) put("exists", false) else put("updateTime", version)
    }
}

internal fun deletionWrites(
    root: String, uid: String, version: String?, player: String?, periods: Set<String>,
    purchases: List<JsonObject>, now: Instant,
) = buildJsonArray {
    require(uid.matches(Regex("[a-f0-9]{64}")))
    // Reject outstanding tokens after deletion. Enable TTL on onlineUsers.purgeAfter.
    add(userWrite(root, uid, version, buildJsonObject {
        putJsonObject("purgeAfter") { put("timestampValue", now.plusSeconds(86400).toString()) }
    }))
    addJsonObject { put("delete", "$root/onlineSessions/$uid") }
    if (player != null) {
        require(player.matches(Regex("[a-f0-9]{32}")))
        for (period in periods) {
            require(period == "all" || period.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")))
            addJsonObject { put("delete", "$root/onlineRanks/$period/players/$player") }
        }
    }
    for (purchase in purchases) {
        val name = purchase.getValue("name").jsonPrimitive.content
        require(name.substringBeforeLast('/') == "$root/onlinePurchases")
        require(purchase.getValue("fields").jsonObject.getValue("owner").jsonObject["stringValue"] == JsonPrimitive(uid))
        addJsonObject {
            put("delete", name)
            putJsonObject("currentDocument") { put("updateTime", purchase.getValue("updateTime").jsonPrimitive) }
        }
    }
}
