package com.subkeeper.app

import android.app.Application
import com.subkeeper.app.data.Rates
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.data.Templates
import com.subkeeper.app.notify.Reminders

class SubKeeperApplication : Application() {
    private var loaded = false

    override fun onCreate() {
        super.onCreate()
        ensureLoaded()
    }

    fun ensureLoaded() {
        if (loaded) return
        loaded = true
        Settings.init(this)
        Templates.init(this)
        Rates.init(this)
        SubscriptionStore.init(this) { Reminders.reschedule(this) }
        Reminders.ensureChannel(this)
    }
}
