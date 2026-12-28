package com.example.game.model

import kotlin.math.cos
import kotlin.math.sin

/**
 * Where each action button sits, in dp from the bottom corner of its side of the controls.
 *
 * Right: the sword is the biggest and rests under the thumb, with the three moves used most in an arc
 * around it, so the thumb only has to turn. Left: guard, flask and lightning, a little smaller, in an
 * arc above the stick or the arrows. The stick only takes touches below them, so neither can set off the other.
 */
enum class ActionButton(val size: Float, val left: Boolean, private val a: Float, private val b: Float) {
    // Right side: angle and reach from the sword
    ATTACK(112f, false, 0f, 0f),
    JUMP(82f, false, 83f, 117f),
    DASH(82f, false, 130.5f, 117f),
    HEAVY(82f, false, 178f, 117f),

    // Left side: centre from the left and from the bottom
    HEAL(48f, true, 26f, 211f),
    PARRY(56f, true, 90f, 206f),
    POWER(52f, true, 154f, 191f);

    /** Centre of the button, counted from the edge of its own side and upwards from the bottom edge. */
    val fromSide: Float get() = if (left) a else HOME - b * cos(a * DEG)

    fun fromBottom(useStick: Boolean): Float = when {
        !left -> HOME + b * sin(a * DEG)
        useStick -> b
        else -> b - ARROWS_LOWER
    }

    companion object {
        private const val DEG = 0.017453292f
        private const val HOME = 60f

        /** The arrows need less room than the stick, so the buttons over them come closer to the thumb. */
        private const val ARROWS_LOWER = 58f

        /** Size of each arrow. */
        const val ARROW = 84f

        /** Free border around each drawing that still counts as a touch on it. */
        const val SLACK = 4f

        /** How high the stick listens: up to the lowest of the buttons above it. */
        val stickTop: Float get() = entries.filter { it.left }.minOf { it.fromBottom(true) - it.size / 2f } - SLACK - 2f

        /** Small phones shrink the whole set a little, tall ones let it grow a little. */
        fun scaleFor(availableHeight: Float): Float = (availableHeight / 336f).coerceIn(0.82f, 1.08f)
    }
}
