package com.subkeeper.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.subkeeper.app.data.Rates
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.notify.Reminders
import com.subkeeper.app.ui.SubKeeperTheme
import com.subkeeper.app.ui.glass.OverlayHost
import com.subkeeper.app.ui.home.HomeScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // The opening begins with the very same picture, so the system's launch screen may vanish without a fade.
        installSplashScreen().setOnExitAnimationListener { it.remove() }
        enableEdgeToEdge()
        // Let content show through behind a three-button navigation bar too, as the glass bar floats above it.
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)
        SubscriptionStore.applyBrandLogos()
        setContent {
            var opens by rememberSaveable { mutableStateOf(savedInstanceState == null) }
            LaunchedEffect(Unit) { Rates.refresh() }
            SubKeeperTheme { OverlayHost { HomeScreen(opens) { opens = false } } }
        }
    }

    override fun onResume() {
        super.onResume()
        Reminders.reschedule(this)
    }
}
