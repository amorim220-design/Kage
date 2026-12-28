package com.example.game.engine

import kotlin.math.exp
import kotlin.math.floor

/**
 * The storm behind the village: when the sky lights up, how brightly, and when its thunder arrives.
 * Everything comes from the clock of the world, so there is nothing to keep or to restart.
 *
 * A strike is one swell of light, or two or three that follow each other the way real lightning flickers.
 * They are never less than half a second apart, and strikes stay well apart too: three lights in a second is
 * the most that people who are sensitive to flashes should be shown.
 */
object Storm {
    private const val EVERY = 5.6f

    /** @param swells how many times the light comes back, [gap] seconds from one to the next */
    class Strike(val at: Float, val place: Float, val power: Float, val bolt: Int, val thunderAfter: Float, val swells: Int, val gap: Float)

    fun strike(n: Int): Strike {
        val power = 0.66f + 0.34f * hash(n, 3)
        val many = hash(n, 6)
        return Strike(
            at = n * EVERY + 0.4f + 2.0f * hash(n, 1),
            place = hash(n, 2),
            power = power,
            bolt = if (hash(n, 4) < 0.70f) (hash(n, 5) * 2f).toInt() else -1, // -1: only the clouds light up
            thunderAfter = if (power > 0.80f) 0.55f + 4f * (1f - power) else -1f, // the weaker ones are too far to be heard
            swells = if (many < 0.35f) 1 else if (many < 0.80f) 2 else 3,
            gap = 0.52f + 0.14f * hash(n, 7)
        )
    }

    /** The strike that is lighting the sky at this moment, or null. */
    fun current(time: Float): Strike? {
        val s = strike(floor(time / EVERY).toInt())
        return if (time >= s.at && time < s.at + LASTS) s else null
    }

    /** 0 to 1: quick but soft rises and a long fall after the last one. */
    fun light(s: Strike, time: Float): Float {
        val t = time - s.at
        if (t < 0f || t > LASTS) return 0f
        var most = 0f
        for (k in 0 until s.swells) {
            val u = t - k * s.gap
            if (u <= 0f) break
            val rise = (u / 0.12f).coerceAtMost(1f)
            val fall = exp(-(u - 0.12f).coerceAtLeast(0f) / if (k == s.swells - 1) 0.40f else 0.20f)
            most = maxOf(most, (if (k == 1) 0.80f else 1f) * rise * rise * (3f - 2f * rise) * fall)
        }
        return s.power * most * ((LASTS - t) / 0.4f).coerceAtMost(1f)
    }

    /** How far the last swell has gone, in seconds: the bolt shows again with each one. */
    fun sinceSwell(s: Strike, time: Float): Float {
        val t = (time - s.at).coerceAtLeast(0f)
        return t - floor(t / s.gap).coerceAtMost(s.swells - 1f) * s.gap
    }

    /** Whether a thunder starts between these two instants. */
    fun thunderBetween(from: Float, to: Float): Boolean {
        for (n in floor(from / EVERY).toInt() - 1..floor(to / EVERY).toInt()) {
            val s = strike(n)
            if (s.thunderAfter < 0f) continue
            val t = s.at + s.thunderAfter
            if (t > from && t <= to) return true
        }
        return false
    }

    const val LASTS = 2.6f

    private fun hash(n: Int, salt: Int): Float {
        var h = n * 374761393 + salt * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFFFF) / 65536f
    }
}
