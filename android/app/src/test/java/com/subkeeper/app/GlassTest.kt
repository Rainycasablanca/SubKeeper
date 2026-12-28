package com.subkeeper.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.subkeeper.app.ui.glass.LensMotion
import com.subkeeper.app.ui.glass.Tone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The laws of the glass: how the selection of a bar moves, and how a backdrop turns into something text can lie on. */
class GlassTest {
    private val frame = 1 / 60f
    private fun bar(selected: Int = 0) = LensMotion(LensMotion.tabs, 3, 84f, 4f, 62f, selected)

    /** Lets it run until it rests. Returns after how many seconds that was. */
    private fun LensMotion.settle(watch: () -> Unit = {}): Float {
        var time = 0f
        while (step(frame)) {
            time += frame
            watch()
            assertTrue("still moving after 3 seconds", time < 3)
        }
        return time
    }

    @Test fun `a tap lifts the lens long enough to be seen and lands on the tab`() {
        val bar = bar()
        bar.press(bar.centre(2), 31f)
        repeat(3) { bar.step(frame) }
        assertEquals(2, bar.release(true))
        var highest = 0f
        val time = bar.settle { highest = maxOf(highest, bar.rise) }
        assertTrue("rose to $highest", highest > 0.7f)
        assertTrue("took $time", time < 1.5f)
        assertEquals(bar.centre(2), bar.lensX, 0.1f)
        assertEquals(84f, bar.lensWidth, 0.1f)
        assertEquals(54f, bar.lensHeight, 0.1f)
        assertEquals(0f, bar.presence, 0.01f)
        assertEquals(1f, bar.barScaleX, 0.001f)
    }

    @Test fun `held, it stays up and the bar has swollen a little`() {
        val bar = bar(1)
        bar.press(bar.centre(1), 31f)
        repeat(60) { assertTrue(bar.step(frame)) }
        assertEquals(1f, bar.presence, 0.01f)
        assertEquals(100f, bar.lensWidth, 0.5f)
        assertEquals(70f, bar.lensHeight, 0.5f)
        assertTrue("${bar.barScaleX}", bar.barScaleX in 1.03f..1.07f)
    }

    @Test fun `a finger that leaves the bar takes it along, but not far, and the lens never leaves it`() {
        val bar = bar(1)
        bar.press(bar.centre(1), 31f)
        bar.move(2000f, 31f)
        repeat(60) { bar.step(frame) }
        assertEquals(2, bar.over)
        assertTrue("${bar.barX}", bar.barX in 1f..40f)
        assertEquals(260f - 42, bar.lensX, 1f)
        bar.move(-2000f, 31f)
        repeat(60) { bar.step(frame) }
        assertEquals(0, bar.over)
        assertTrue("${bar.barX}", bar.barX in -40f..-1f)
        assertEquals(42f, bar.lensX, 1f)
        assertEquals(0, bar.release(true))
        bar.settle()
        assertEquals(0f, bar.barX, 0.05f)
        assertEquals(bar.centre(0), bar.lensX, 0.1f)
    }

    @Test fun `let go far away it goes back to where it was`() {
        val bar = bar(0)
        bar.press(bar.centre(1), 31f)
        bar.move(bar.centre(2), 400f)
        repeat(20) { bar.step(frame) }
        assertEquals(0, bar.release(false))
        bar.settle()
        assertEquals(bar.centre(0), bar.lensX, 0.1f)
    }

    @Test fun `chosen from elsewhere it slides without being lifted`() {
        val bar = bar(0)
        bar.select(2)
        bar.settle { assertEquals(0f, bar.presence, 0f); assertEquals(54f, bar.lensHeight, 0.01f) }
        assertEquals(bar.centre(2), bar.lensX, 0.1f)
        assertFalse(bar.step(frame))
    }

    @Test fun `whatever the finger does, nothing runs away`() {
        val bar = bar(0)
        val places = listOf(10f, 250f, 40f, -60f, 300f, 128f, 5f)
        for ((i, x) in places.withIndex()) {
            if (i % 3 == 0) bar.press(x, 20f) else bar.move(x, 20f * i)
            repeat(4) {
                bar.step(if (it == 2) 0.034f else frame)
                assertTrue(bar.lensWidth in 60f..130f && bar.lensHeight in 38f..85f && bar.lensX in -20f..280f)
                assertTrue(bar.barScaleX in 0.9f..1.2f && bar.barScaleY in 0.9f..1.2f)
            }
            if (i % 3 == 2) bar.release(true)
        }
        bar.release(true)
        bar.settle()
    }

    private fun contrast(a: Color, b: Color): Float {
        val (x, y) = listOf(a.luminance() + 0.05f, b.luminance() + 0.05f).sorted()
        return y / x
    }

    private val colours = (0..5).flatMap { r -> (0..5).flatMap { g -> (0..5).map { b -> Color(r / 5f, g / 5f, b / 5f) } } }

    @Test fun `labels stay readable whatever lies behind`() {
        for (c in colours) {
            assertTrue("black on light glass over $c", contrast(Color.Black, Tone.light.over(c)) >= 4.5f)
            assertTrue("white on dark glass over $c", contrast(Color.White, Tone.dark.over(c)) >= 3f)
        }
    }

    /** The figures come from screenshots of this app on iOS 26. */
    @Test fun `tones are those of the glass on iOS`() {
        fun off(tone: Tone, page: Color, seen: Color) = tone.over(page).let { maxOf(abs(it.red - seen.red), abs(it.green - seen.green), abs(it.blue - seen.blue)) * 255 }
        fun gray(v: Int) = Color(v, v, v)
        assertTrue(off(Tone.light, gray(245), gray(251)) < 2)
        assertTrue(off(Tone.light, gray(230), gray(248)) < 2)
        assertTrue(off(Tone.light, Color(218, 116, 93), Color(255, 233, 218)) < 12)
        assertTrue(off(Tone.light, Color(205, 227, 251), Color(230, 248, 255)) < 6)
        assertTrue(off(Tone.light, Color(194, 223, 254), Color(229, 248, 255)) < 4)
        assertTrue(off(Tone.dark, gray(0), gray(19)) < 2)
        assertTrue(off(Tone.dark, gray(81), gray(55)) < 4)
        assertTrue(off(Tone.dark, Color(48, 75, 110), Color(34, 50, 72)) < 6)
    }

    @Test fun `a colour stays recognizable behind the glass`() {
        fun hue(c: Color) = FloatArray(3).also { hsv(c, it) }[0]
        for (c in listOf(Color(0xFF007AFF), Color(0xFFFF2D55), Color(0xFF30D158), Color(0xFFFF9F0A), Color(0xFFBF5AF2))) {
            for (tone in listOf(Tone.light, Tone.dark)) {
                val off = abs(hue(c) - hue(tone.over(c))).let { minOf(it, 360 - it) }
                assertTrue("$c turned by $off degrees", off < 32f)
            }
        }
    }

    private fun hsv(c: Color, out: FloatArray) {
        val most = maxOf(c.red, c.green, c.blue)
        val span = most - minOf(c.red, c.green, c.blue)
        out[0] = 60 * when (most) { c.red -> ((c.green - c.blue) / span + 6) % 6; c.green -> (c.blue - c.red) / span + 2; else -> (c.red - c.green) / span + 4 }
    }
}
