package com.impostor.server

import kotlinx.serialization.json.*
import com.impostor.domain.online.Rankings
import com.impostor.domain.online.Standing
import java.net.URI
import java.net.http.*
import java.time.*
import java.util.Base64
import java.math.BigInteger
import java.security.*
import java.security.spec.RSAPublicKeySpec
import java.security.cert.CertificateFactory

private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build()
internal fun fetch(url: String, token: String? = null, body: String? = null, metadata: Boolean = false): HttpResponse<String> {
    val builder = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(5))
    if (metadata) builder.header("Metadata-Flavor","Google")
    if (token != null) builder.header("Authorization","Bearer $token")
    if (body != null) builder.header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(body))
    return client.send(builder.build(),HttpResponse.BodyHandlers.ofString())
}
internal fun String.obj() = Json.parseToJsonElement(this).jsonObject
private fun JsonObject.str(k: String) = getValue(k).jsonPrimitive.content
private fun decode(s: String) = Base64.getUrlDecoder().decode(s)

internal class FirebaseIdentity(private val project: String, private val number: String, private val apps: Set<String>) {
    private val cache = mutableMapOf<Boolean,Pair<Long,Map<String,PublicKey>>>()
    @Synchronized private fun keys(check: Boolean): Map<String,PublicKey> {
        val now = System.currentTimeMillis()
        cache[check]?.takeIf { it.first > now }?.let { return it.second }
        val url = if (check) "https://firebaseappcheck.googleapis.com/v1/jwks"
            else "https://www.googleapis.com/robot/v1/metadata/x509/securetoken@system.gserviceaccount.com"
        val response = fetch(url)
        require(response.statusCode() == 200)
        val data = response.body().obj()
        val keys = if (check) data.getValue("keys").jsonArray.associate { item ->
            val k = item.jsonObject
            require(k.str("kty") == "RSA")
            k.str("kid") to KeyFactory.getInstance("RSA").generatePublic(
                RSAPublicKeySpec(BigInteger(1,decode(k.str("n"))),BigInteger(1,decode(k.str("e")))))
        } else data.mapValues {
            CertificateFactory.getInstance("X.509").generateCertificate(it.value.jsonPrimitive.content.byteInputStream()).publicKey
        }
        val age = Regex("max-age=(\\d+)").find(response.headers().firstValue("cache-control").orElse(""))?.groupValues?.get(1)?.toLongOrNull() ?: 300L
        cache[check] = now + minOf(age,3600L)*1000 to keys
        return keys
    }
    private fun subject(token: String, check: Boolean): String {
        require(token.length < 8192)
        val parts = token.split('.')
        require(parts.size == 3)
        val header = decode(parts[0]).decodeToString().obj()
        require(header.str("alg") == "RS256" && (!check || header.str("typ") == "JWT"))
        val verifier = Signature.getInstance("SHA256withRSA")
        verifier.initVerify(keys(check).getValue(header.str("kid")))
        verifier.update((parts[0]+"."+parts[1]).toByteArray())
        require(verifier.verify(decode(parts[2])))
        val claims = decode(parts[1]).decodeToString().obj()
        val now = Instant.now().epochSecond
        require(claims.str("exp").toLong() > now && claims.str("iat").toLong() <= now)
        val sub = claims.str("sub")
        require(sub.isNotBlank() && sub.length <= 128)
        if (check) {
            require(claims.str("iss") == "https://firebaseappcheck.googleapis.com/$number" && sub in apps)
            require(claims.getValue("aud").jsonArray.any { it.jsonPrimitive.content == "projects/$number" })
        } else {
            require(claims.str("iss") == "https://securetoken.google.com/$project" && claims.str("aud") == project)
            require(claims.str("auth_time").toLong() <= now)
        }
        return sub
    }
    fun verify(auth: String, attestation: String): String {
        require(auth.startsWith("Bearer "))
        subject(attestation,true)
        return MessageDigest.getInstance("SHA-256").digest(subject(auth.removePrefix("Bearer "),false).toByteArray()).toHexString()
    }
}

/** Server-only adapter. Writes use document update-time preconditions, including the daily budget. */
internal class FirestoreStore(project: String) : Store {
    private val root = "projects/$project/databases/(default)/documents"
    private val base = "https://firestore.googleapis.com/v1/$root"
    private var cached = 0L to ""
    @Synchronized private fun token(): String {
        val now = Instant.now().epochSecond
        if (now >= cached.first) {
            val result = fetch("http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/token",metadata=true)
            check(result.statusCode() == 200)
            val json = result.body().obj()
            cached = now + json.str("expires_in").toLong() - 60 to json.str("access_token")
        }
        return cached.second
    }
    private fun readDoc(path: String): JsonObject? {
        val r = fetch("$base/$path",token())
        if (r.statusCode()==404) return null
        check(r.statusCode()==200)
        return r.body().obj()
    }
    private fun JsonObject.field(name: String) = getValue("fields").jsonObject.getValue(name).jsonObject.str("stringValue")
    private val verifier = StoreProof(::token)
    private fun activeUser(uid: String) = readDoc("onlineUsers/$uid")?.also {
        check("purgeAfter" !in it.getValue("fields").jsonObject)
    }

    fun deleteAccount(uid: String) {
        val user = readDoc("onlineUsers/$uid")
        if (user?.get("fields")?.jsonObject?.containsKey("purgeAfter") == true) return
        val player = user?.let { Json.decodeFromString<Account>(it.field("counters")).score?.player }
        val periods = mutableSetOf("all")
        if (player != null) {
            // Ranking parent documents can be missing even though their player rows exist.
            var page = ""
            do {
                val suffix = java.net.URLEncoder.encode(page, Charsets.UTF_8)
                val response = fetch("$base/onlineRanks?showMissing=true&pageSize=500&pageToken=$suffix", token())
                check(response.statusCode() == 200)
                val result = response.body().obj()
                result["documents"]?.jsonArray?.forEach { periods += it.jsonObject.str("name").substringAfterLast('/') }
                page = result["nextPageToken"]?.jsonPrimitive?.content.orEmpty()
            } while (page.isNotEmpty())
        }
        val query = buildJsonObject {
            putJsonObject("structuredQuery") {
                putJsonArray("from") { addJsonObject { put("collectionId", "onlinePurchases") } }
                putJsonObject("where") {
                    putJsonObject("fieldFilter") {
                        putJsonObject("field") { put("fieldPath", "owner") }
                        put("op", "EQUAL")
                        putJsonObject("value") { put("stringValue", uid) }
                    }
                }
            }
        }
        val response = fetch("$base:runQuery", token(), query.toString())
        check(response.statusCode() == 200)
        val purchases = Json.parseToJsonElement(response.body()).jsonArray.mapNotNull { it.jsonObject["document"]?.jsonObject }
        val writes = deletionWrites(root, uid, user?.str("updateTime"), player, periods, purchases, Instant.now())
        // Every session, score and purchase creation also writes the user document.
        // A concurrent write aborts this entire commit. Retry from a fresh snapshot.
        val body = buildJsonObject { put("writes", writes) }
        check(fetch("$base:commit", token(), body.toString()).statusCode() == 200)
    }

    fun verifyPurchase(uid: String, proof: String): Boolean {
        val hash = verifier.verify(proof)
        val path = "onlinePurchases/$hash"
        val user = activeUser(uid)
        val binding = readDoc(path)
        if (binding != null) return binding.field("owner") == uid
        val body = buildJsonObject {
            putJsonArray("writes") {
                add(userWrite(root, uid, user?.str("updateTime"), user?.get("fields")?.jsonObject
                    ?: buildJsonObject { putJsonObject("counters") { put("stringValue", "{}") } }))
                addJsonObject {
                    putJsonObject("update") {
                        put("name","$root/$path")
                        putJsonObject("fields") { putJsonObject("owner") { put("stringValue",uid) } }
                    }
                    putJsonObject("currentDocument") { put("exists",false) }
                }
            }
        }
        return fetch("$base:commit",token(),body.toString()).statusCode()==200
    }
    override fun rankings(period: String, cursor: String): Rankings {
        val query = buildJsonObject {
            putJsonObject("structuredQuery") {
                putJsonArray("from") { addJsonObject { put("collectionId", "players") } }
                putJsonArray("orderBy") {
                    addJsonObject {
                        putJsonObject("field") { put("fieldPath", "sort") }
                        put("direction", "ASCENDING")
                    }
                }
                if (cursor.isNotEmpty()) putJsonObject("startAt") {
                    put("before", false)
                    putJsonArray("values") { addJsonObject { put("stringValue", cursor) } }
                }
                put("limit", 26)
            }
        }
        val response = fetch("$base/onlineRanks/$period:runQuery", token(), query.toString())
        check(response.statusCode() == 200)
        val docs = Json.parseToJsonElement(response.body()).jsonArray.mapNotNull { it.jsonObject["document"]?.jsonObject }
        return Rankings(docs.take(25).map { Standing(it.field("nick"), it.field("points").toInt()) },
            if (docs.size > 25) docs[24].field("sort") else "")
    }

    private fun standing(period: String, score: Score, points: Int) = buildJsonObject {
        putJsonObject("update") {
            put("name", "$root/onlineRanks/$period/players/${score.player}")
            putJsonObject("fields") {
                putJsonObject("nick") { put("stringValue", score.nickname) }
                putJsonObject("points") { put("stringValue", points.toString()) }
                // A unique single-field ordering also serves as the exclusive page cursor.
                val order = (Int.MAX_VALUE - points).toString().padStart(10, '0')
                putJsonObject("sort") { put("stringValue", "$order-${score.player}") }
            }
        }
    }

    override fun read(uid: String, now: Long): Snapshot {
        val date = Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).toLocalDate().toString()
        val user = activeUser(uid)
        val doc = readDoc("onlineSessions/$uid")
        val budget = readDoc("onlineBudget/$date")
        val counters = user?.let { Json.decodeFromString<Account>(it.field("counters")) } ?: Account()
        val current = doc?.let { Json.decodeFromString<Account>(it.field("state")) } ?: counters
        // Every session update also updates the counter document. Refuse mixed snapshots.
        check(doc == null || current.lastKey == counters.lastKey)
        return Snapshot(current,current.premium,user?.str("updateTime"),
            budget?.field("count")?.toInt() ?: 0,budget?.str("updateTime"),date,doc?.str("updateTime"))
    }
    override fun save(uid: String, before: Snapshot, after: Account, reserve: Boolean): Boolean {
        fun write(path: String, version: String?, key: String, value: String) = buildJsonObject {
            putJsonObject("update") {
                put("name","$root/$path")
                putJsonObject("fields") {
                    putJsonObject(key) { put("stringValue",value) }
                    if (key == "state") putJsonObject("purgeAfter") {
                        put("timestampValue",Instant.ofEpochMilli(after.expires).toString())
                    }
                }
            }
            putJsonObject("currentDocument") {
                if (version == null) put("exists",false) else put("updateTime",version)
            }
        }
        val body = buildJsonObject {
            putJsonArray("writes") {
                val counters = Account(free=after.free,day=after.day,month=after.month,daily=after.daily,
                    monthly=after.monthly,score=after.score,lastKey=after.lastKey,startKey=after.startKey)
                add(write("onlineUsers/$uid",before.version,"counters",Json.encodeToString(counters)))
                add(write("onlineSessions/$uid",before.sessionVersion,"state",Json.encodeToString(after)))
                after.score?.takeIf { it != before.account.score }?.let {
                    add(standing("all", it, it.total))
                    add(standing(it.week, it, it.weekly))
                }
                if (reserve) add(write("onlineBudget/"+before.budgetDate,before.budgetVersion,"count",(before.budget+1).toString()))
            }
        }
        val result = fetch("$base:commit",token(),body.toString())
        if (result.statusCode() in listOf(409,412)) return false
        check(result.statusCode() == 200)
        return true
    }
    override fun reportError(report: ErrorReport): Boolean {
        val id = java.util.UUID.randomUUID().toString().replace("-", "")
        val purgeAfter = Instant.ofEpochMilli(report.reportedAt).plusSeconds(30L * 24 * 3600).toString()
        val body = buildJsonObject {
            putJsonArray("writes") {
                addJsonObject {
                    putJsonObject("update") {
                        put("name", "$root/onlineErrors/$id")
                        putJsonObject("fields") {
                            putJsonObject("matchId") { put("stringValue", report.matchId) }
                            putJsonObject("abortCode") { put("stringValue", report.abortCode) }
                            putJsonObject("phase") { put("stringValue", report.phase) }
                            putJsonObject("revision") { put("integerValue", report.revision.toString()) }
                            putJsonObject("calls") { put("integerValue", report.calls.toString()) }
                            putJsonObject("retries") { put("integerValue", report.retries.toString()) }
                            putJsonObject("locale") { put("stringValue", report.locale) }
                            putJsonObject("cast") { put("booleanValue", report.cast) }
                            putJsonObject("clientInfo") { put("stringValue", report.clientInfo) }
                            putJsonObject("reportedAt") { put("timestampValue", Instant.ofEpochMilli(report.reportedAt).toString()) }
                            putJsonObject("purgeAfter") { put("timestampValue", purgeAfter) }
                        }
                    }
                    putJsonObject("currentDocument") { put("exists", false) }
                }
            }
        }
        return runCatching { fetch("$base:commit", token(), body.toString()).statusCode() == 200 }.getOrDefault(false)
    }
}
