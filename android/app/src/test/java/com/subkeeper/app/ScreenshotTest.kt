package com.subkeeper.app

import android.view.WindowInsets
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import com.github.takahirom.roborazzi.captureRoboImage
import com.subkeeper.app.data.SampleData
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.Subscription
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.ui.Artwork
import com.subkeeper.app.ui.SubKeeperTheme
import com.subkeeper.app.ui.glass.OverlayHost
import com.subkeeper.app.ui.home.HomeScreen
import com.subkeeper.app.util.AppLanguage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders every page with sample data. Run `./gradlew recordRoborazziDebug`; images land in app/build/outputs/roborazzi. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun start(language: AppLanguage = AppLanguage.ZH_HANS, list: List<Subscription> = SampleData.make(), opens: Boolean = false) {
        Artwork.loadsAtOnce = true
        Settings.updateLanguage(language)
        SubscriptionStore.replaceAll(list)
        compose.mainClock.autoAdvance = false
        compose.setContent { SubKeeperTheme { OverlayHost { HomeScreen(opens) { } } } }
        // A real phone has a clock and a gesture bar.
        val density = compose.activity.resources.displayMetrics.density
        val insets = WindowInsets.Builder()
            .setInsets(WindowInsets.Type.statusBars(), android.graphics.Insets.of(0, (36 * density).toInt(), 0, 0))
            .setInsets(WindowInsets.Type.navigationBars(), android.graphics.Insets.of(0, 0, 0, (16 * density).toInt())).build()
        compose.runOnUiThread { compose.activity.window.decorView.dispatchApplyWindowInsets(insets) }
        if (!opens) pass(2600)
    }

    private fun pass(ms: Long) { compose.mainClock.advanceTimeBy(ms); compose.waitForIdle() }
    private fun shoot(name: String) = compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    private fun node(label: String, index: Int = 0) = compose.onAllNodes(hasContentDescription(label, substring = true) or hasText(label))[index]
    private fun tap(label: String, index: Int = 0, then: Long = 1600) {
        node(label, index).performClick()
        pass(then)
    }

    private fun replace(list: List<Subscription>) { compose.runOnUiThread { SubscriptionStore.replaceAll(list) }; compose.waitForIdle(); pass(2500) }
    private fun scroll() { compose.onRoot().performTouchInput { swipeUp(height * 0.75f, height * 0.12f, 300) }; pass(1500) }

    private fun pages(prefix: String, calendar: String, subscriptions: String) {
        shoot("$prefix-1-overview")
        tap(calendar)
        shoot("$prefix-2-calendar")
        tap(subscriptions)
        shoot("$prefix-3-subscriptions")
        scroll()
        shoot("$prefix-4-subscriptions-bottom")
    }

    @Test fun chinese() { start(); pages("zh", "日历", "订阅") }
    @Test fun english() { start(AppLanguage.ENGLISH); pages("en", "Calendar", "Subscriptions") }
    @Test @Config(qualifiers = "+night") fun dark() { start(); pages("dark", "日历", "订阅") }

    /** The narrowest phones around, among them most Galaxy S. */
    @Test @Config(qualifiers = "w360dp-h780dp-xxhdpi") fun narrow() { start(); pages("s", "日历", "订阅"); }

    @Test fun details() {
        start()
        tap("iCloud+ 200GB")
        shoot("zh-5-detail")
        tap("返回")
        tap("订阅", then = 1800)
        tap("招商银行经典版白金卡", then = 2200)
        shoot("zh-6-card")
        scroll()
        shoot("zh-7-card-bottom")
        tap("编辑")
        shoot("zh-8-edit")
    }

    @Test @Config(qualifiers = "+night") fun darkDetails() {
        start()
        tap("订阅", then = 1800)
        tap("American Express Platinum", then = 2200)
        shoot("dark-6-card")
        tap("返回")
        tap("添加订阅")
        shoot("dark-9-add")
    }

    @Test fun adding() {
        start()
        tap("添加订阅")
        shoot("zh-9-add")
        // The chip is far to the right.
        val row = node("影音娱乐", 1).fetchSemanticsNode().boundsInRoot.center
        repeat(3) { compose.onRoot().performTouchInput { swipe(Offset(width * 0.9f, row.y), Offset(width * 0.1f, row.y), 200) }; pass(900) }
        tap("信用卡年费")
        shoot("zh-10-add-cards")
        tap("招商银行经典版白金卡", 0)
        shoot("zh-11-new-card")
        scroll()
        shoot("zh-12-new-card-bottom")
    }

    @Test fun settings() {
        start()
        tap("设置")
        shoot("zh-13-settings")
        scroll()
        shoot("zh-14-settings-bottom")
    }

    @Test fun settingsPages() {
        start()
        tap("设置")
        tap("汇率换算")
        shoot("zh-15-converter")
        tap("返回")
        tap("主题色")
        shoot("zh-16-theme")
        tap("自定义颜色")
        shoot("zh-17-color")
    }

    @Test fun pickers() {
        start()
        tap("设置")
        tap("提醒时间, ")
        shoot("zh-18-time")
        tap("完成", 1)
        tap("完成")
        tap("iCloud+ 200GB")
        tap("编辑")
        scroll()
        shoot("zh-19-edit-bottom")
        tap("图标")
        shoot("zh-20-icons")
    }

    @Test fun datePicker() {
        start()
        tap("iCloud+ 200GB")
        tap("编辑")
        tap("首次扣费日")
        shoot("zh-21-date")
    }

    @Test fun menus() {
        start()
        tap("统计币种")
        shoot("zh-22-menu")
        compose.onRoot().performClick()
        pass(200); pass(400)
        tap("订阅", then = 1800)
        node("健身房月卡").performTouchInput { longClick(durationMillis = 900) }
        pass(800)
        shoot("zh-23-lifted")
        tap("删除")
        shoot("zh-24-question")
    }

    @Test fun few() {
        start(list = SampleData.make().take(1))
        shoot("zh-25-one")
        replace(SampleData.make().take(2))
        shoot("zh-26-two")
        replace(emptyList())
        shoot("zh-27-empty")
    }

    @Test fun search() {
        start()
        tap("订阅", then = 1800)
        tap("搜索")
        node("搜索订阅").performTextInput("音乐")
        pass(1200)
        shoot("zh-28-search")
    }

    /** The glass droplet only exists while a finger drags the bar. */
    @Test fun droplet() {
        start()
        scroll()
        val bar = node("日历")
        bar.performTouchInput { down(Offset(width * -0.5f, height / 2f)) }
        pass(300)
        bar.performTouchInput { moveTo(Offset(width * 0.5f, height / 2f)) }
        pass(500)
        shoot("zh-29-droplet")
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
        var frame = 0
        fun film(name: String, vararg steps: Long) { for (step in steps) { pass(step); shoot("journey-%02d-$name".format(frame++)) } }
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
        var frame = 0
        fun film(name: String, vararg steps: Long) { for (step in steps) { pass(step); shoot("change-%02d-$name".format(frame++)) } }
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
