package com.subkeeper.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Everything that moves, a few pictures of it at a time. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class FilmsTest : Screens() {
    /** The selection lifts into a lens under a finger, follows it, stretches the bar after it and lands. */
    @Test fun lens() {
        start()
        tap("订阅", then = 1800)
        scroll()
        film = "lens"
        val bar = node("日历")
        bar.performTouchInput { down(center) }; film("press", 48, 48, 64, 240)
        bar.performTouchInput { moveBy(Offset(width * 0.25f, 0f)) }; film("drag", 32, 48)
        bar.performTouchInput { moveBy(Offset(width * 0.25f, 0f)) }; film("between", 32, 300)
        bar.performTouchInput { moveBy(Offset(width * 1.5f, 0f)) }; film("beyond", 48, 80, 400)
        bar.performTouchInput { moveBy(Offset(-width * 3f, 0f)) }; film("back", 32, 48, 400)
        bar.performTouchInput { up() }; film("release", 48, 64, 96, 160, 600)
    }

    /** A button swells and lights up under a finger, follows it a little way and swings back like a drop. */
    @Test fun buttons() {
        start()
        film = "button"
        for (name in listOf("添加订阅", "统计币种")) {
            node(name).performTouchInput { down(center) }; film("press", 64, 96, 300)
            node(name).performTouchInput { moveBy(Offset(width * 0.9f, -height * 0.5f)) }; film("pull", 250)
            node(name).performTouchInput { up() }; film("let-go", 64, 64, 96, 700)
        }
    }

    /** A button becomes its menu, and the menu goes back into it. */
    @Test fun menuGrows() {
        start()
        film = "grow"
        node("统计币种").performClick(); film("open", 32, 32, 32, 48, 64, 64, 96, 160, 400)
        node("USD  美元").performClick(); film("close", 32, 32, 48, 64, 96, 160, 500)
        tap("设置")
        node("统计币种, ").performClick(); film("row", 48, 64, 96, 500)
    }

    /** Closed before it was open, opened again before it was closed: a menu turns round where it is. Tapping twice chooses nothing. */
    @Test fun menuTurnsRound() {
        start()
        film = "turn"
        val at = node("统计币种").fetchSemanticsNode().boundsInRoot.center
        fun touch(place: Offset) = compose.onRoot().performTouchInput { down(place); advanceEventTime(30); up() }
        touch(at); film("open", 80, 60)
        touch(Offset(500f, 2000f)); film("shut", 32, 48, 64)
        touch(at); film("again", 32, 48, 64, 600)
        node("USD  美元").assertExists("A menu on its way back swallows touches.")
        touch(Offset(500f, 2000f)); film("away", 700)
        touch(at); pass(60); touch(at); film("twice", 700)
        node("USD  美元").assertExists("The second tap has chosen what came up under it.")
    }

    /** A switch turns to glass while it crosses, and so does the thumb of a segmented control. */
    @Test fun thumbs() {
        start()
        tap("iCloud+ 200GB")
        tap("编辑")
        film = "thumb"
        node("年").performTouchInput { down(center) }; film("press", 64, 96, 300)
        node("年").performTouchInput { moveBy(Offset(-width * 0.5f, 0f)) }; film("drag", 200)
        node("年").performTouchInput { up() }; film("land", 64, 128, 600)
        val switch = node("免费试用中", 1)
        switch.performTouchInput { down(center) }; film("switch", 120, 200)
        switch.performTouchInput { up() }; film("crosses", 64, 96, 96, 600)
    }

    @Test fun opening() {
        start(opens = true)
        for (time in listOf(100, 260, 420, 560, 760, 1200, 1700, 1900, 2100, 2400, 3200)) {
            pass(time - compose.mainClock.currentTime)
            shoot("opening-%04d".format(time))
        }
    }

    /** Icons on their way from page to page, and a card on its way out of the wallet and back. */
    @Test fun journeys() {
        start()
        film = "journey"
        node("日历").performClick(); film("calendar", 60, 60, 80, 100, 120)
        pass(1500)
        node("订阅").performClick(); film("subscriptions", 60, 80, 100, 120)
        pass(1800)
        node("招商银行经典版白金卡").performClick(); film("card", 120, 130, 60, 80, 100, 120, 160)
        pass(1800)
        node("返回").performClick(); film("home", 100, 100, 100, 100, 120, 160)
    }

    @Test fun calendarSwipe() {
        start()
        tap("日历")
        compose.onRoot().performTouchInput { down(Offset(width * 0.8f, height * 0.4f)); moveBy(Offset(-width * 0.1f, 0f)); moveBy(Offset(-width * 0.25f, 0f)) }
        pass(60)
        shoot("zh-30-swipe")
        compose.onRoot().performTouchInput { up() }
        pass(1500)
        shoot("zh-31-next-month")
    }

    /** Rows glide when the order changes, a sheet grows out of its button, a confirmation drops in. */
    @Test fun changes() {
        start()
        film = "change"
        tap("订阅", then = 1800)
        node("健身房月卡").performTouchInput { longClick(durationMillis = 900) }
        pass(700)
        node("暂停").performClick(); film("pause", 120, 80, 100, 160)
        pass(1500)
        tap("排序", then = 700)
        node("名称").performClick(); film("sort", 100, 80, 100, 160)
        pass(1500)
        node("添加订阅").performClick(); film("add", 60, 60, 80, 100, 160)
        pass(1000)
        tap("Disney+")
        node("添加").performClick(); film("added", 100, 100, 150, 150, 200, 250, 300, 500)
        pass(2500)
        film("rest", 10)
    }

    @Test fun addingCard() {
        start()
        tap("添加订阅")
        node("搜索服务", 0).performTextInput("运通")
        pass(900)
        shoot("card-00-search")
        tap("招商银行运通百夫长白金卡")
        node("添加").performClick()
        var frame = 1
        for (step in listOf<Long>(300, 200, 200, 300, 300, 200, 150, 200, 300, 400)) { pass(step); shoot("card-%02d".format(frame++)) }
    }
}
