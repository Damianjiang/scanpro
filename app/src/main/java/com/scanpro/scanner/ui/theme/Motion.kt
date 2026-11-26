package com.scanpro.scanner.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset
import com.scanpro.scanner.data.MotionLevel
import com.scanpro.scanner.data.SettingsStore
import kotlin.math.roundToInt

object MotionSpec {
    private val bouncy = CubicBezierEasing(0.22f, 1.35f, 0.36f, 1f)

    val level: MotionLevel get() = SettingsStore.settings.motionLevel
    val enabled: Boolean get() = level != MotionLevel.OFF
    private val scale: Float get() = level.weight * SettingsStore.settings.motionSpeed.weight

    val distance: Float get() = when (level) {
        MotionLevel.FULL -> 1f
        MotionLevel.SUBTLE -> 0.55f
        MotionLevel.OFF -> 0f
    }

    fun duration(base: Int): Int {
        if (!enabled) return 0
        return (base * scale).roundToInt().coerceAtLeast(1)
    }

    fun <T> tweenSpec(
        base: Int,
        easing: Easing = FastOutSlowInEasing,
    ): TweenSpec<T> = tween(duration(base), easing = easing)

    fun <T> bouncySpec(base: Int): TweenSpec<T> = tween(duration(base), easing = bouncy)

    fun floatSpec(base: Int = 220, bounce: Boolean = false): FiniteAnimationSpec<Float> =
        if (bounce) bouncySpec(base) else tweenSpec(base)

    fun offsetSpec(base: Int = 220): FiniteAnimationSpec<IntOffset> = tweenSpec(base)
}
