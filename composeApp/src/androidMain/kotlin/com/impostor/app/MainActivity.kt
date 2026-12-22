package com.impostor.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.impostor.data.analyticsService
import com.impostor.data.initializeBundledCatalog
import com.impostor.data.initializeDuelSnapshotStore
import com.impostor.data.initializePlatformStoreBilling
import com.impostor.domain.AnalyticsEvent

class MainActivity : ComponentActivity() {
    private var notificationPermissionResult: ((Boolean) -> Unit)? = null
    private val notificationPermissionLauncher: ActivityResultLauncher<String> =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            notificationPermissionResult?.invoke(granted)
            notificationPermissionResult = null
        }

    fun requestNotificationPermission(onResult: (Boolean) -> Unit) {
        notificationPermissionResult = onResult
        notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        currentActivity = this
        initializePreferenceStore(applicationContext)
        initializeBundledCatalog(applicationContext)
        initializeDuelSnapshotStore(applicationContext)
        initializePlatformStoreBilling(this)
        reportNotificationClick(intent)
        enableEdgeToEdge()
        val online = com.impostor.data.onlineAndroid()
        setContent { ImpostorApp(online = online, debugUnlockCategories = com.rafal.impostorparty.BuildConfig.DEBUG) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        reportNotificationClick(intent)
    }

    private fun reportNotificationClick(intent: Intent?) {
        val type = intent?.getStringExtra(EXTRA_NOTIFICATION_TYPE) ?: return
        intent.removeExtra(EXTRA_NOTIFICATION_TYPE)
        analyticsService().log(AnalyticsEvent.NOTIFICATION_CLICKED, mapOf("notification_type" to type))
    }

    override fun onDestroy() {
        if (currentActivity === this) currentActivity = null
        super.onDestroy()
    }

    companion object {
        var currentActivity: MainActivity? = null
            private set
    }
}
