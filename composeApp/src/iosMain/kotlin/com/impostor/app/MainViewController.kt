package com.impostor.app

import androidx.compose.ui.window.ComposeUIViewController
import com.impostor.data.online.ONLINE_ENDPOINT
import com.impostor.data.online.RemoteOnline
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import platform.UIKit.UIColor
import platform.UIKit.UIRectEdgeAll
import platform.UIKit.UIViewController

interface OnlineBridge {
    fun post(body: String, completion: (String) -> Unit)
}

fun onlineEndpoint(): String = ONLINE_ENDPOINT

fun MainViewController(debugUnlockCategories: Boolean, bridge: OnlineBridge?): UIViewController {
    val prefs = platformPreferenceStore()
    if (!prefs.contains(ONLINE_PROMO_KEY)) {
        val existing = isExistingInstallation() || prefs.contains(PreferenceKeys.LAST_REPORTED_APP_LANGUAGE) ||
            prefs.contains(PreferenceKeys.DUEL_PROMO_SEEN) || prefs.contains(PreferenceKeys.DUEL_PROMO_LAUNCHES)
        val anchor = if (existing && bridge != null) currentLocalMoment().dateCode() else 0
        prefs.putString(ONLINE_PROMO_KEY, anchor.toString())
    }
    val remote = bridge?.let { transport ->
        RemoteOnline { body ->
            suspendCancellableCoroutine { continuation ->
                transport.post(body) { if (continuation.isActive) continuation.resume(it) }
            }
        }
    }
    return ComposeUIViewController { ImpostorApp(debugUnlockCategories, remote) }.apply {
	view.backgroundColor = UIColor.clearColor
	edgesForExtendedLayout = UIRectEdgeAll
	extendedLayoutIncludesOpaqueBars = true
}
}
