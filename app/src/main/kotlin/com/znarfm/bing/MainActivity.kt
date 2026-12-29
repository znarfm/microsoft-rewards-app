package com.znarfm.bing

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.znarfm.bing.notifications.NotificationHelper
import com.znarfm.bing.ui.AppUiState
import com.znarfm.bing.ui.SearchState
import com.znarfm.bing.ui.SearchViewModel
import com.znarfm.bing.ui.screens.LoginScreen
import com.znarfm.bing.ui.screens.SearchScreen
import com.znarfm.bing.ui.theme.AppThemeMode
import com.znarfm.bing.ui.theme.MicrosoftRewardsTheme
import com.znarfm.bing.ui.theme.isDarkTheme
import com.znarfm.bing.ui.theme.resolveWindowBackgroundArgb
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: SearchViewModel by viewModels()
    private var receiverRegistered = false
    private var pendingStartShortcut = false
    private var proximityWakeLock: PowerManager.WakeLock? = null
    private var lastKeepScreenOn: Boolean? = null
    private var lastDimScreen: Boolean? = null
    private var lastProximityActive: Boolean? = null
    private var lastAmoledOverlay: Boolean? = null
    private var lastChromeThemeMode: AppThemeMode? = null
    private var lastChromeSystemDark: Boolean? = null

    private val notificationActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            when (intent?.action) {
                NotificationHelper.STOP_SEARCH_ACTION -> {
                    NotificationHelper.cancelPromotedSearchProgress(context)
                    viewModel.cancelSearch()
                }

                NotificationHelper.DISMISS_PROGRESS_ACTION -> {
                    NotificationHelper.dismissedByUser = true
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyThemeChrome(viewModel.uiState.value.themeMode)
        NotificationHelper.ensureChannels(this)
        registerNotificationReceiver()

        if (isStartSearchShortcut(intent)) {
            pendingStartShortcut = true
        }

        // Observe state across CREATED..RESUMED so screen-on flags, brightness, and
        // proximity wakelock are still cleaned up when a search ends while stopped/screen-off.
        lifecycleScope.launch {
            viewModel.uiState.collect { uiState ->
                applyWindowAndWakeLockState(uiState)
            }
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(uiState.isLoggedIn, pendingStartShortcut) {
                if (pendingStartShortcut && uiState.isLoggedIn) {
                    pendingStartShortcut = false
                    viewModel.startSearch()
                }
            }

            MicrosoftRewardsTheme(themeMode = uiState.themeMode) {
                if (!uiState.isLoggedIn) {
                    LoginScreen(
                        themeMode = uiState.themeMode,
                        webViewDarkMode = uiState.webViewDarkMode,
                        onLoggedIn = { viewModel.setLoggedIn(true) }
                    )
                } else {
                    SearchScreen(
                        uiState = uiState,
                        viewModel = viewModel,
                        onExitApp = { finishAndRemoveTask() }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegroundChanged(true)
        val state = viewModel.uiState.value
        val isSearching = state.searchState is SearchState.InProgress
        if (isSearching && state.proximityScreenOff) {
            updateProximityWakeLock(true)
        }
    }

    override fun onStop() {
        viewModel.onAppForegroundChanged(false)
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isInteractive = powerManager?.isInteractive != false
        if (SearchViewModel.shouldReleaseProximityOnStop(isInteractive)) {
            updateProximityWakeLock(false, waitForNoProximity = false)
        }
        super.onStop()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyThemeChrome(viewModel.uiState.value.themeMode)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (isStartSearchShortcut(intent)) {
            if (viewModel.uiState.value.isLoggedIn) {
                viewModel.startSearch()
            } else {
                pendingStartShortcut = true
            }
        }
    }

    override fun onDestroy() {
        updateProximityWakeLock(false, waitForNoProximity = false)
        if (receiverRegistered) {
            try {
                unregisterReceiver(notificationActionReceiver)
            } catch (_: Throwable) {
            }
            receiverRegistered = false
        }
        super.onDestroy()
    }

    private fun applyThemeChrome(themeMode: AppThemeMode) {
        val systemDark =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        if (themeMode == lastChromeThemeMode && systemDark == lastChromeSystemDark) return
        lastChromeThemeMode = themeMode
        lastChromeSystemDark = systemDark

        window.setBackgroundDrawable(ColorDrawable(resolveWindowBackgroundArgb(themeMode, systemDark)))
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        val useDark = isDarkTheme(themeMode, systemDark)
        insetsController.isAppearanceLightStatusBars = !useDark
        insetsController.isAppearanceLightNavigationBars = !useDark
    }

    private fun applyWindowAndWakeLockState(uiState: AppUiState) {
        applyThemeChrome(uiState.themeMode)
        val isSearching = uiState.searchState is SearchState.InProgress
        val keepScreenOnActive = isSearching && uiState.keepScreenOn
        val dimScreenActive = isSearching && uiState.dimScreenDuringSearch
        val proximityActive = isSearching && uiState.proximityScreenOff
        val amoledOverlayActive = isSearching &&
            uiState.themeMode == AppThemeMode.AMOLED &&
            uiState.amoledOverlay &&
            !uiState.overlayDismissed

        if (keepScreenOnActive != lastKeepScreenOn) {
            lastKeepScreenOn = keepScreenOnActive
            if (keepScreenOnActive) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        if (dimScreenActive != lastDimScreen) {
            lastDimScreen = dimScreenActive
            val lp = window.attributes
            lp.screenBrightness = SearchViewModel.computeWindowBrightness(
                isSearching = isSearching,
                dimScreen = uiState.dimScreenDuringSearch
            )
            window.attributes = lp
        }

        if (proximityActive != lastProximityActive) {
            lastProximityActive = proximityActive
            if (!proximityActive) {
                updateProximityWakeLock(false)
            } else if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                updateProximityWakeLock(true)
            }
        }

        if (amoledOverlayActive != lastAmoledOverlay) {
            lastAmoledOverlay = amoledOverlayActive
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (amoledOverlayActive) {
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    private fun updateProximityWakeLock(enable: Boolean, waitForNoProximity: Boolean = true) {
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        if (enable) {
            if (!powerManager.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
                return
            }
            if (proximityWakeLock == null) {
                proximityWakeLock = powerManager.newWakeLock(
                    PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
                    "MicrosoftRewards:ProximityWakeLock"
                ).apply {
                    setReferenceCounted(false)
                }
            }
            proximityWakeLock?.let { wl ->
                if (!wl.isHeld) {
                    try {
                        wl.acquire(30 * 60 * 1000L)
                    } catch (_: Throwable) {
                    }
                }
            }
        } else {
            proximityWakeLock?.let { wl ->
                if (wl.isHeld) {
                    try {
                        if (waitForNoProximity) {
                            wl.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
                        } else {
                            wl.release()
                        }
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }

    private fun registerNotificationReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(NotificationHelper.STOP_SEARCH_ACTION)
            addAction(NotificationHelper.DISMISS_PROGRESS_ACTION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(notificationActionReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(notificationActionReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun isStartSearchShortcut(intent: Intent?): Boolean {
        if (intent == null) return false
        return intent.action == "com.znarfm.bing.START_SEARCH" ||
            intent.getStringExtra("shortcut_action") == "start_search"
    }
}
