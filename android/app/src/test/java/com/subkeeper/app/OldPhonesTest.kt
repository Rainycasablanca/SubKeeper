package com.subkeeper.app

import android.os.Build
import androidx.compose.ui.test.performTouchInput
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/** Phones whose system can't run shaders (Android 12), or can't even blur (older). The glass gets simpler there, but it has to work. */
class OldPhonesTest : Screens() {
    private fun everything(name: String) {
        start()
        film = name
        tap("订阅", then = 1800)
        val bar = node("日历")
        bar.performTouchInput { down(center) }; film("held", 500)
        bar.performTouchInput { up() }; pass(1500)
        tap("订阅", then = 1800)
        tap("排序", then = 700); film("menu", 1)
        tap("名称", then = 1500)
        tap("Netflix")
        film("detail", 1)
        tap("编辑")
        val switch = node("免费试用中", 1)
        switch.performTouchInput { down(center) }; film("switch", 250)
        switch.performTouchInput { up() }; pass(900)
        tap("试用结束日"); film("panel", 1)
    }

    @Test @Config(sdk = [31]) fun android12() = everything("android12")

    /** The app is told that it runs on Android 10. What it then may not use, it must not ask for. */
    @Test @Config(sdk = [31]) fun android10() {
        ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", 29)
        everything("android10")
    }
}
