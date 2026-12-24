package com.subkeeper.app.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/** Short taps you feel in the hand, one kind per occasion. Older phones get the closest one they know. */
class Haptics(private val view: View) {
    private fun play(kind: Int) { view.performHapticFeedback(kind) }

    /** A selection moves on by one. */
    fun tick() = play(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK)
    /** Many in a row, like the clicks of a wheel, or something light that lands. */
    fun softTick() = play(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else if (Build.VERSION.SDK_INT >= 27) HapticFeedbackConstants.TEXT_HANDLE_MOVE else HapticFeedbackConstants.CLOCK_TICK)
    /** Something sets off. */
    fun bump() = play(HapticFeedbackConstants.CONTEXT_CLICK)
    /** A long press took hold. */
    fun hold() = play(HapticFeedbackConstants.LONG_PRESS)
    fun confirm() = play(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
    fun toggle(on: Boolean) = play(
        if (Build.VERSION.SDK_INT >= 34) (if (on) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF) else HapticFeedbackConstants.VIRTUAL_KEY,
    )
}

@Composable
fun rememberHaptics(): Haptics { val view = LocalView.current; return remember(view) { Haptics(view) } }
