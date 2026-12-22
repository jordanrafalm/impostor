package com.impostor.data

import android.util.Log
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import com.google.android.gms.tasks.Tasks
import com.impostor.data.online.*
import kotlinx.serialization.json.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection

fun onlineAndroid(): RemoteOnline? {
    if (!ONLINE_ENDPOINT.startsWith("https://")) return null
    val attestation by lazy {
        FirebaseAppCheck.getInstance().apply {
            installAppCheckProviderFactory(onlineAppCheckProviderFactory())
        }
    }
    return RemoteOnline { body ->
        withContext(Dispatchers.IO) {
            try {
                val auth = FirebaseAuth.getInstance()
                val deleting = body == DELETE_GUEST
                if (deleting) {
                    val guest = auth.currentUser ?: return@withContext DELETED_GUEST
                    require(guest.isAnonymous)
                }
                val check = Tasks.await(attestation.getAppCheckToken(false), 8, TimeUnit.SECONDS).token
                val user = auth.currentUser ?: run {
                    check(!deleting)
                    requireNotNull(Tasks.await(auth.signInAnonymously(), 8, TimeUnit.SECONDS).user)
                }
                if (deleting) require(user.isAnonymous)
                val token = requireNotNull(Tasks.await(user.getIdToken(false),8,TimeUnit.SECONDS).token)
                val conn = URL(ONLINE_ENDPOINT).openConnection() as HttpsURLConnection
                try {
                    conn.connectTimeout = 5000
                    conn.readTimeout = 15000
                    conn.instanceFollowRedirects = false
                    conn.useCaches = false
                    conn.requestMethod = "POST"
                    conn.doOutput = true
                    if (ONLINE_DEBUG_BUILD) conn.setRequestProperty("X-Impostor-Debug", "1")
                    conn.setRequestProperty("Content-Type","application/json")
                    conn.setRequestProperty("Authorization","Bearer $token")
                    conn.setRequestProperty("X-Firebase-AppCheck",check)
                    if (Json.parseToJsonElement(body).jsonObject["op"]?.jsonPrimitive?.content == "START") {
                        currentOnlinePurchase?.let { conn.setRequestProperty("X-Store-Proof","play:$it") }
                    }
                    conn.outputStream.use { it.write(body.toByteArray()) }
                    if (conn.responseCode != 200) {
                        Log.w("ImpostorOnline", "HTTP ${conn.responseCode}")
                        error("HTTP ${conn.responseCode}")
                    }
                    val result = conn.inputStream.bufferedReader().use { it.readText() }
                    if (deleting && result.trim() == DELETED_GUEST) {
                        require(auth.currentUser?.uid == user.uid && user.isAnonymous)
                        Tasks.await(user.delete(), 20, TimeUnit.SECONDS)
                    }
                    result
                } finally { conn.disconnect() }
            } catch (e: Exception) {
                Log.w("ImpostorOnline", "Request failed: ${e::class.simpleName}")
                throw e
            }
        }
    }
}
