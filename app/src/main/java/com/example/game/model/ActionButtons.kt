package com.example.game.model

import kotlin.math.cos
import kotlin.math.sin

/**
 * Where each action button sits, in dp from the bottom right corner of the controls.
 * The sword is the biggest and rests under the right thumb; what is used most goes in the first arc
 * around it and the rest in the gaps of a second arc, so the thumb only has to turn.
 */
enum class ActionButton(val size: Float, private val angle: Float, private val reach: Float) {
    ATTACK(104f, 0f, 0f),
    JUMP(74f, 82f, 105f),
    DASH(74f, 130f, 105f),
    HEAVY(74f, 178f, 105f),
    PARRY(60f, 106f, 162f),
    HEAL(54f, 130f, 182f),
    POWER(60f, 154f, 162f);

    /** Centre of the button, counted leftwards from the right edge and upwards from the bottom edge. */
    val fromRight: Float get() = HOME - reach * cos(angle * DEG)
    val fromBottom: Float get() = HOME + reach * sin(angle * DEG)

    companion object {
        private const val DEG = 0.017453292f
        private const val HOME = 56f

        /** Free border around each drawing that still counts as a touch on it. */
        const val SLACK = 4f

        /** Small phones shrink the whole set a little, tall ones let it grow a little. */
        fun scaleFor(availableHeight: Float): Float = (availableHeight / 336f).coerceIn(0.82f, 1.08f)
    }
}
