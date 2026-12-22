package com.impostor.server

import com.impostor.domain.online.*
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.security.SecureRandom
import java.util.concurrent.Executors
import kotlin.random.asKotlinRandom
import kotlinx.serialization.json.*

internal val supportedLocales = listOf("en", "pl", "uk", "ar", "el", "es", "it", "pt", "ro", "fr", "de", "tr")

internal fun catalog(locale: String = "pl"): Map<String,Pair<String,List<String>>> {
    val doc = requireNotNull(Session::class.java.getResourceAsStream("/prompts-$locale.json")) {
        "Missing prompts-$locale.json"
    }.bufferedReader().use { it.readText().obj() }
    val active = doc.getValue("activeCategoryIds").jsonArray.map { it.jsonPrimitive.content }
    return doc.getValue("categories").jsonArray.map { it.jsonObject }.mapNotNull { c ->
        val id = c.getValue("id").jsonPrimitive.content
        if (id !in active || id in onlineExcludedCategoryIds) return@mapNotNull null
        val words = c.getValue("prompts").jsonArray.mapNotNull { item ->
            (item as? JsonPrimitive)?.content ?: (item as? JsonObject)?.get("text")?.jsonPrimitive?.content
        }.filter { normalized(it).isNotBlank() }.distinct()
        if (words.size < 3) return@mapNotNull null
        id to (c.getValue("name").jsonPrimitive.content to words)
    }.toMap()
}

internal fun catalogs(): Map<String, Map<String, Pair<String, List<String>>>> =
    supportedLocales.associateWith(::catalog)

fun main() {
    fun env(key: String) = requireNotNull(System.getenv(key)?.takeIf { it.isNotBlank() }) { "Missing $key" }
    val project = env("GOOGLE_CLOUD_PROJECT")
    val identity = FirebaseIdentity(project,env("PROJECT_NUMBER"),env("APP_IDS").split(",").toSet())
    val store = FirestoreStore(project)
    val service = Session(store,OpenAiBotService(env("OPENAI_API_KEY")),
        SecureRandom().asKotlinRandom(),catalogs(),env("DAILY_MAX_STARTS").toInt().also { require(it > 0) },
        debugPlayer = System.getenv("ONLINE_DEBUG_PLAYER"))
    val unlockAll = System.getenv("UNLOCK_ALL_CATEGORIES") == "true"
    val server = HttpServer.create(InetSocketAddress(System.getenv("PORT")?.toInt() ?: 8080),32)
    server.executor = Executors.newFixedThreadPool(16)
    server.installGame(service,identity::verify,store::verifyPurchase,unlockAll,store::deleteAccount)
    server.start()
}

internal fun HttpServer.installGame(
    service: Session,
    authenticate: (String, String) -> String,
    verifyProof: (String, String) -> Boolean,
    unlockAllCategories: Boolean = false,
    deleteAccount: (String) -> Unit = { error("Unavailable") },
) {
    createContext("/v1/game") { exchange ->
        exchange.use { x ->
            fun sendJson(code: Int, body: String) {
                val bytes = body.toByteArray()
                x.responseHeaders.set("Cache-Control","no-store")
                x.responseHeaders.set("Content-Type","application/json")
                x.sendResponseHeaders(code,bytes.size.toLong())
                x.responseBody.write(bytes)
            }
            fun reply(code: Int, result: Reply) = sendJson(code, Json.encodeToString(result))
            if (x.requestMethod != "POST" || x.requestURI.path != "/v1/game") return@use reply(404,Reply(error="invalid"))
            val uid = runCatching { authenticate(x.requestHeaders.getFirst("Authorization").orEmpty(),
                x.requestHeaders.getFirst("X-Firebase-AppCheck").orEmpty()) }.getOrNull()
                ?: return@use reply(401,Reply(error="identity"))
            val result = try {
                val data = x.requestBody.readNBytes(4097)
                require(data.size <= 4096)
                val body = data.decodeToString().obj()
                if (body["op"] == JsonPrimitive("DELETE_ACCOUNT")) {
                    require(body.size == 1)
                    deleteAccount(uid)
                    return@use sendJson(200, """{"deleted":true}""")
                }
                val request = Json.decodeFromJsonElement<Request>(body)
                val premium = if (request.op == Op.START) {
                    if (unlockAllCategories) true else {
                        val proof = x.requestHeaders.getFirst("X-Store-Proof")
                        if (proof == null) false else {
                            if (!runCatching { verifyProof(uid,proof) }.getOrDefault(false))
                                return@use reply(200,Reply(error="category"))
                            true
                        }
                    }
                } else null
                service.handle(uid,request,premium,debugBuild = x.requestHeaders.getFirst("X-Impostor-Debug") == "1")
            } catch (_: IllegalArgumentException) { Reply(error="invalid") }
            catch (_: Exception) { Reply(error="unavailable") }
            reply(200,result)
        }
    }
}
