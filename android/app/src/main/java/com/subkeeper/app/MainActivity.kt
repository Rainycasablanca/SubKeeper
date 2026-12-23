package com.subkeeper.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.subkeeper.app.data.Rates
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.notify.Reminders
import com.subkeeper.app.ui.SplashOverlay
import com.subkeeper.app.ui.SubKeeperRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        // Let content show through behind a three-button navigation bar too, as the glass bar floats above it.
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)
        SubscriptionStore.applyBrandLogos()
        setContent {
            var showsSplash by rememberSaveable { mutableStateOf(savedInstanceState == null) }
            LaunchedEffect(Unit) { Rates.refresh() }
            Box {
                SubKeeperRoot()
                if (showsSplash) SplashOverlay { showsSplash = false }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Reminders.reschedule(this)
    }
}
