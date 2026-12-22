package com.impostor.server

import com.impostor.domain.SubscriptionPlan
import kotlinx.serialization.json.*
import java.security.*
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Instant
import java.util.Base64

private const val bundle = "com.rafal.impostorparty"
private fun digest(value: String) = MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).toHexString()
private fun JsonObject.value(name: String) = getValue(name).jsonPrimitive.content

/** Server to server verification. Never persist or log a proof or the store response. */
internal class StoreProof(private val bearer: () -> String) {
    fun verify(proof: String): String {
        require(proof.length in 16..12000)
        return when {
            proof.startsWith("play:") -> play(proof.removePrefix("play:"))
            proof.startsWith("ios:") -> apple(proof.removePrefix("ios:"))
            else -> error("Unsupported store")
        }
    }

    private fun play(token: String): String {
        require(token.matches(Regex("[a-zA-Z0-9._~-]+")))
        val account = requireNotNull(System.getenv("PLAY_VERIFIER_EMAIL"))
        require(account.matches(Regex("[a-z0-9-]+@[a-z0-9-]+[.]iam[.]gserviceaccount[.]com")))
        val access = fetch("https://iamcredentials.googleapis.com/v1/projects/-/serviceAccounts/$account:generateAccessToken",
            bearer(),"""{"scope":["https://www.googleapis.com/auth/androidpublisher"],"lifetime":"300s"}""")
        check(access.statusCode()==200)
        val result = fetch("https://androidpublisher.googleapis.com/androidpublisher/v3/applications/$bundle/purchases/subscriptionsv2/tokens/$token",
            access.body().obj().value("accessToken"))
        check(result.statusCode()==200)
        val sub = result.body().obj()
        check("testPurchase" !in sub && sub.value("subscriptionState") in
            setOf("SUBSCRIPTION_STATE_ACTIVE","SUBSCRIPTION_STATE_CANCELED"))
        check(sub.getValue("lineItems").jsonArray.any {
            val item = it.jsonObject
            SubscriptionPlan.fromProductId(item.value("productId")) != null &&
                Instant.parse(item.value("expiryTime")).isAfter(Instant.now())
        })
        return digest("play:"+token)
    }

    private fun appleAccess(): String {
        val now = Instant.now().epochSecond
        fun encode(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        val head = buildJsonObject {
            put("alg","ES256"); put("kid",requireNotNull(System.getenv("APPLE_KEY_ID"))); put("typ","JWT")
        }
        val claim = buildJsonObject {
            put("iss",requireNotNull(System.getenv("APPLE_ISSUER_ID"))); put("iat",now); put("exp",now+300)
            put("aud","appstoreconnect-v1"); put("bid",bundle)
        }
        val input = encode(head.toString().toByteArray())+"."+encode(claim.toString().toByteArray())
        val key = Base64.getDecoder().decode(requireNotNull(System.getenv("APPLE_PRIVATE_KEY_DER_BASE64")))
        val signer = Signature.getInstance("SHA256withECDSAinP1363Format")
        signer.initSign(KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(key)))
        signer.update(input.toByteArray())
        return input+"."+encode(signer.sign())
    }

    private fun apple(jws: String): String {
        val parts = jws.split('.')
        require(parts.size==3)
        val decoder = Base64.getUrlDecoder()
        val header = decoder.decode(parts[0]).decodeToString().obj()
        require(header.value("alg") == "ES256")
        val factory = java.security.cert.CertificateFactory.getInstance("X.509")
        fun certificate(bytes: ByteArray) = factory.generateCertificate(bytes.inputStream()) as java.security.cert.X509Certificate
        val root = certificate(Base64.getDecoder().decode(requireNotNull(System.getenv("APPLE_ROOT_DER_BASE64"))))
        val chain = header.getValue("x5c").jsonArray.map { certificate(Base64.getDecoder().decode(it.jsonPrimitive.content)) }
        require(chain.size==3 && chain.last()==root)
        require(chain[0].getExtensionValue("1.2.840.113635.100.6.11.1") != null)
        require(chain[1].getExtensionValue("1.2.840.113635.100.6.2.1") != null)
        val params = java.security.cert.PKIXParameters(setOf(java.security.cert.TrustAnchor(root,null)))
        java.security.cert.CertPathValidator.getInstance("PKIX").validate(factory.generateCertPath(chain.take(2)),params)
        val verifier = Signature.getInstance("SHA256withECDSAinP1363Format")
        verifier.initVerify(chain.first().publicKey)
        verifier.update((parts[0]+"."+parts[1]).toByteArray())
        check(verifier.verify(decoder.decode(parts[2])))
        val transaction = decoder.decode(parts[1]).decodeToString().obj()
        check(transaction.value("bundleId")==bundle && transaction.value("environment")=="Production")
        check(SubscriptionPlan.fromProductId(transaction.value("productId")) != null)
        check("revocationDate" !in transaction && transaction.value("expiresDate").toLong()>System.currentTimeMillis())
        val original = transaction.value("originalTransactionId")
        require(original.matches(Regex("[0-9]{1,30}")))
        val result = fetch("https://api.storekit.apple.com/inApps/v1/subscriptions/$original?status=1",appleAccess())
        check(result.statusCode()==200)
        val sub = result.body().obj()
        check(sub.value("bundleId")==bundle && sub.value("environment")=="Production")
        check(sub.getValue("data").jsonArray.any { group ->
            group.jsonObject.getValue("lastTransactions").jsonArray.any {
                val item=it.jsonObject
                item.value("originalTransactionId")==original && item.value("status")=="1"
            }
        })
        return digest("ios:"+original)
    }
}
