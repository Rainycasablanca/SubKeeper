package com.subkeeper.app.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlin.math.PI

/** One spring per role, so everything that does the same job moves the same way. The figures are those of the iOS app. */
object Motion {
    /** iOS describes a spring by how long one swing takes, Android by its stiffness. */
    fun <T> of(response: Float, damping: Float, threshold: T? = null): SpringSpec<T> {
        val swing = 2 * PI.toFloat() / response
        return spring(damping, swing * swing, threshold)
    }

    /** Whole blocks and theme changes: calm, never overshoots. */
    fun <T> calm(): SpringSpec<T> = of(0.51f, 1f)
    /** A selection sliding to its new place. */
    fun <T> selection(): SpringSpec<T> = of(0.36f, 0.87f)
    fun <T> press(): SpringSpec<T> = of(0.27f, 0.64f)
    /** Something arrives and settles with a little life. */
    fun <T> pop(): SpringSpec<T> = of(0.39f, 0.62f)
    /** Quick and smooth, for things that set off. */
    fun <T> flow(): SpringSpec<T> = of(0.43f, 0.83f)
    /** Figures rolling to a new amount. */
    fun <T> count(): SpringSpec<T> = of(0.75f, 0.9f)
    /** Travelling icons: sideways and downward ride different springs, which bends the path. */
    fun <T> flyX(): SpringSpec<T> = of(0.48f, 0.92f)
    fun <T> flyY(): SpringSpec<T> = of(0.51f, 0.78f)

    /** A card coming up out of the wallet. Slows down evenly, like anything thrown upwards. */
    const val RISE_TIME = 240
    fun <T> rise(): TweenSpec<T> = tween(RISE_TIME, easing = CubicBezierEasing(0.33f, 0.67f, 0.67f, 1f))
    /** The way back home. Unlike a spring it ends at a known moment, when the original takes over again. */
    const val HOME_TIME = 400
    fun <T> homeX(): TweenSpec<T> = tween(HOME_TIME, easing = CubicBezierEasing(0.5f, 0f, 0.5f, 1f))
    fun <T> homeY(): TweenSpec<T> = tween(HOME_TIME, easing = CubicBezierEasing(0.38f, 0f, 0.42f, 1f))

    val easeOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)
    val easeIn = CubicBezierEasing(0.42f, 0f, 1f, 1f)
}
