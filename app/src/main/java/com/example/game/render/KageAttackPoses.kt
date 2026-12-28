package com.example.game.render

import androidx.compose.ui.graphics.ImageBitmap
import com.example.game.assets.KageAssetStore
import com.example.game.model.GameConstants
import com.example.game.model.KageAction
import com.example.game.model.SwordMoves

/** Which drawing of Kage to show and how the body leans into the cut. Reused every frame. */
class KagePose {
    lateinit var sprite: ImageBitmap
    var lean = 0f          // degrees, forward is positive
    var spin = false       // turn around the waist instead of the feet
    var mirror = false     // seen from the other side, in the middle of a turn
    var shift = 0f         // forward, world units
    var lift = 0f          // up, world units

    fun set(sprite: ImageBitmap, lean: Float = 0f, shift: Float = 0f, lift: Float = 0f, mirror: Boolean = false, spin: Boolean = false) {
        this.sprite = sprite
        this.lean = lean
        this.shift = shift
        this.lift = lift
        this.mirror = mirror
        this.spin = spin
    }
}

/**
 * Poses of the sword moves, all from the drawings the app already has. The strike drawing always
 * enters on the frame of the hit, and the way out ends where the next move of the chain begins.
 *
 * Returns false when [action] is not a sword move.
 */
fun KagePose.setAttack(action: KageAction, t: Float, a: KageAssetStore): Boolean {
    val move = SwordMoves.of(action)
    val first = move?.hits?.get(0) ?: 0f
    val drive = ((t - first) / 0.05f).coerceIn(0f, 1f)          // 0 at the hit, 1 when fully leaned in
    when (action) {
        KageAction.ATTACK_1 -> when {
            t < 0.030f -> set(a.kageAtk1[0], -5f)
            t < 0.12f -> set(a.kageAtk1[1], 3f + 4f * drive, 0.12f * drive)
            else -> set(a.kageAtk1[2], 4f, 0.08f)
        }
        KageAction.ATTACK_2 -> when {
            t < 0.030f -> set(a.kageAtk2[2], 4f)
            t < 0.12f -> set(a.kageAtk2[1], 2f, 0.14f * drive)
            else -> set(a.kageAtk2[0], -5f)
        }
        KageAction.ATTACK_3 -> when {
            t < 0.030f -> set(a.kageAtk3[0], -6f)
            t < move!!.hits[1] - 0.02f -> set(a.kageAtk3[1], 6f, 0.10f)
            t < move.hits[1] + 0.07f -> set(a.kageAtk2[1], -2f, 0.16f)
            else -> set(a.kageAtk2[2], 3f, 0.08f)
        }
        KageAction.ATTACK_4 -> {
            val hit = move!!.hits.count { t >= it - 0.012f }
            when (hit) {
                0 -> set(a.kageAtk2[0], -5f)
                1 -> set(a.kageAtk1[1], 6f, 0.10f)
                2 -> set(a.kageAtk2[2], -3f, 0.16f)
                3 -> set(a.kageAtk2[1], 7f, 0.06f)
                4 -> set(a.kageAtk3[1], 2f, 0.18f)
                5 -> set(a.kageAtk1[1], -4f, 0.10f)
                else -> set(a.kageAtk3[2], 9f, 0.20f)
            }
        }
        KageAction.ATTACK_5 -> {
            // A full turn with the blade out: near side, far side, near side
            val k = (t / 0.075f).toInt()
            if (t < 0.32f) set(a.kageAtk2[1], if (k % 2 == 0) 5f else -5f, mirror = k % 2 == 1)
            else set(a.kageAtk3[2], 6f, 0.12f)
        }
        KageAction.HEAVY_SLASH -> when {
            t < first - 0.015f -> set(a.kageAtk3[0], -11f, -0.08f, 0.05f)
            t < first + 0.09f -> set(a.kageAtk3[1], 9f, 0.22f * drive)
            else -> set(a.kageAtk3[2], 6f, 0.18f)
        }
        KageAction.HEAVY_2 -> when {
            t < first - 0.012f -> set(a.kageAtk2[2], 5f)
            t < move!!.hits[1] - 0.045f -> set(a.kageAtk2[1], -3f, 0.12f)
            t < move.hits[1] - 0.012f -> set(a.kageAtk3[0], -9f, 0.05f)
            else -> set(a.kageAtk3[1], 9f, 0.22f)
        }
        KageAction.HEAVY_3 -> when {
            t < first - 0.03f -> set(a.kageAtk3[0], -13f, 0f, 0.60f * (t / (first - 0.03f)).coerceIn(0f, 1f))
            t < first -> set(a.kageAtk3[1], 24f, 0.10f, 0.30f)
            else -> set(a.kageDash[0], 0f, 0.15f)
        }
        KageAction.THUNDER_THRUST -> set(a.kageAtk1[1], if ((t / 0.05f).toInt() % 2 == 0) 5f else 9f, 0.18f)
        KageAction.THUNDER_FINISH -> when {
            t < first - 0.02f -> set(a.kageParry[1], -4f)
            t < first + 0.03f -> set(a.kageAtk2[1], 4f, 0.10f)
            t < move!!.hits[1] - 0.012f -> set(a.kageAtk2[1], -4f, mirror = true)
            else -> set(a.kageAtk3[2], 11f, 0.28f)
        }
        KageAction.LAUNCHER -> when {
            t < 0.030f -> set(a.kageAtk3[2], 7f)
            else -> set(a.kageParry[2], -12f + 6f * (t / 0.36f), 0.05f)
        }
        KageAction.AIR_ATTACK_1 -> when {
            t < 0.030f -> set(a.kageAtk1[0], -8f, spin = true)
            else -> set(a.kageAtk1[1], 13f, 0.10f, spin = true)
        }
        KageAction.AIR_ATTACK_2 -> when {
            t < 0.030f -> set(a.kageAtk2[2], 10f, spin = true)
            t < 0.13f -> set(a.kageAtk2[1], -4f, 0.12f, spin = true)
            else -> set(a.kageAtk2[0], -12f, spin = true)
        }
        KageAction.AIR_ATTACK_3 -> set(a.kageAtk2[1], (t / 0.28f).coerceAtMost(1f) * 720f, spin = true)
        KageAction.AIR_ATTACK_4 -> when {
            t < first - 0.012f -> set(a.kageAtk3[0], -20f, 0f, 0.10f, spin = true)
            else -> set(a.kageAtk3[1], 30f, 0.12f, spin = true)
        }
        KageAction.AIR_CUT_UP -> if (t < 0.030f) set(a.kageAtk3[2], 4f, spin = true) else set(a.kageParry[2], -20f, 0.05f, spin = true)
        KageAction.AIR_CUT_DOWN -> if (t < 0.030f) set(a.kageAtk3[0], -6f, spin = true) else set(a.kageAtk3[1], 48f, spin = true)
        KageAction.LOW_SWEEP -> set(a.kageDash[0], 0f, 0.10f, mirror = t in 0.05f..0.11f)
        KageAction.PLUNGE_FALL -> set(a.kageAtk3[1], 42f, spin = true)
        KageAction.PLUNGE_IMPACT -> set(a.kageDash[0])
        KageAction.DASH_STRIKE -> if (t < 0.16f) set(a.kageAtk1[1], 8f, 0.12f) else set(a.kageAtk1[2], 5f, 0.08f)
        KageAction.PHANTOM_CUT -> if (t < GameConstants.PHANTOM_TRAVEL) set(a.kageDash[1]) else set(a.kageAtk1[2], 6f)
        KageAction.COUNTER_RIPOSTE -> when {
            t < first - 0.012f -> set(a.kageParry[2], -5f)
            t < 0.16f -> set(a.kageAtk1[1], 10f, 0.24f)
            else -> set(a.kageAtk3[2], 7f, 0.18f)
        }
        else -> return false
    }
    return true
}
