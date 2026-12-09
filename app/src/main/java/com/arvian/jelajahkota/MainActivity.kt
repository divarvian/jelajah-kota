package com.arvian.jelajahkota

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.core.common.notification.PlanReminderWorker
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTab
import com.arvian.jelajahkota.navigation.JelajahKotaAppRoot
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    @Volatile
    private var isAppBootstrapReady: Boolean = false
    private val pendingDeepLinkTab = MutableStateFlow<JelajahKotaTab?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { !isAppBootstrapReady }

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDeepLinkIntent(intent)

        val container = (application as JelajahKotaApp).container

        setContent {
            val appSettings by container.preferencesRepository
                .observeAppSettings()
                .collectAsStateWithLifecycle(initialValue = null)
            val deepLinkTab by pendingDeepLinkTab.collectAsStateWithLifecycle()

            LaunchedEffect(appSettings?.darkModeEnabled) {
                val darkModeEnabled = appSettings?.darkModeEnabled ?: return@LaunchedEffect
                if (darkModeEnabled) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    )
                }
            }

            val resolvedSettings = appSettings ?: return@setContent
            JelajahKotaAppRoot(
                container = container,
                appSettings = resolvedSettings,
                deepLinkTab = deepLinkTab,
                onDeepLinkConsumed = { pendingDeepLinkTab.value = null },
                onBootstrapReady = { isAppBootstrapReady = true }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val tabName = intent?.getStringExtra(PlanReminderWorker.EXTRA_OPEN_TAB) ?: return
        val targetTab = JelajahKotaTab.entries.firstOrNull { it.name.equals(tabName, ignoreCase = true) }
        if (targetTab != null) {
            pendingDeepLinkTab.value = targetTab
            intent.removeExtra(PlanReminderWorker.EXTRA_OPEN_TAB)
            intent.removeExtra(PlanReminderWorker.EXTRA_PLAN_ID)
        }
    }
}
