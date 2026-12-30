package com.example.game.assets

import androidx.compose.ui.graphics.ImageBitmap
import com.example.game.model.BossAttackKind
import com.example.game.model.EnemyBehavior
import com.example.game.model.EnemyEntity
import com.example.game.model.GameConstants
import com.example.game.render.BodyShapes
import kotlin.math.abs

/**
 * The drawings of the Guardian of Ash, in assets/guardiao, made ready by ferramentas/faz_guardiao.py: one name for each of
 * its movements and the number of the drawing in it. They look right, with the middle of the body in the middle of their width.
 *
 * What shows is decided by what it is doing and for how long, so the drawing of the blow is on screen when the blow lands.
 */
class GuardianLook(private val drawings: Map<String, ImageBitmap>, val shapes: BodyShapes, val rock: ImageBitmap, val ring: ImageBitmap) {

    /** A drawing, and whether it is one step of an even movement, which goes on without the body being bent into it. */
    private var smooth = false
    val flows: Boolean get() = smooth

    private fun at(name: String, n: Int): ImageBitmap = drawings[KEYS.getOrPut(name) { Array(13) { "${name}_%02d".format(java.util.Locale.ROOT, it) } }[n]] ?: drawings.values.first()

    fun of(e: EnemyEntity): ImageBitmap {
        smooth = false
        val second = e.bossPhase == 2
        return when (e.behavior) {
            EnemyBehavior.DEAD -> {
                smooth = true
                at("morte", FALL.at(e.deathTimer / GameConstants.B01_FALL))
            }
            EnemyBehavior.STAGGER -> if (second) dazed(e) else reeling(e)
            EnemyBehavior.TELEGRAPH -> ready(e)
            EnemyBehavior.ATTACK -> blow(e)
            EnemyBehavior.RECOVER -> when {
                e.turning > 0f -> at("vira", TURN.at(1f - e.turning / GameConstants.B01_TURNING))
                else -> after(e)
            }
            EnemyBehavior.APPROACH -> struck(e) ?: walk(e)
            else -> struck(e) ?: rest(e)
        }
    }

    private fun rest(e: EnemyEntity): ImageBitmap {
        smooth = true
        if (e.bossPhase == 1) return at("parado", 1 + (e.animTimer * 9f).toInt() % 12)
        // Breathing smoke, forth and back
        val k = (e.animTimer * 5f).toInt() % 6
        return at("vira", 9 + if (k > 3) 6 - k else k)
    }

    /** The feet follow the ground, whatever the speed. */
    private fun walk(e: EnemyEntity): ImageBitmap {
        if (e.since < 0.05f) return rest(e)
        smooth = true
        val gone = (if (e.facingRight) e.x else -e.x) + 1000f
        return at(if (e.bossPhase == 1) "andar" else "andar2", 1 + (gone / STEP).toInt() % 12)
    }

    /** It takes most cuts without stopping; only a strong one makes it rock back, and never in the middle of a blow. */
    private fun struck(e: EnemyEntity): ImageBitmap? {
        if (e.bossPhase != 1 || !e.reactStrong || e.reactAge > 0.42f) return null
        return at("apanha", STRUCK.at(e.reactAge / 0.42f))
    }

    private fun reeling(e: EnemyEntity): ImageBitmap {
        val q = e.since / (e.since + e.stateTimer).coerceAtLeast(0.01f)
        return when {
            e.since < 0.30f -> at("apanha", REEL_IN.at(e.since / 0.30f))
            q < 0.68f -> at("apanha", REEL[(e.since * 4.5f).toInt() % REEL.size])
            else -> at("apanha", REEL_OUT.at((q - 0.68f) / 0.32f))
        }
    }

    /** Down on its fists, out of breath. */
    private fun dazed(e: EnemyEntity): ImageBitmap {
        val q = e.since / (e.since + e.stateTimer).coerceAtLeast(0.01f)
        return when {
            e.since < 0.22f && e.bossAttackKind == BossAttackKind.DOUBLE -> at("duplo", 9)
            q < 0.80f -> at("investida", DAZED[(e.since * 4f).toInt() % DAZED.size])
            q < 0.92f -> at("investida", 1)
            else -> at("duplo", 11)
        }
    }

    private fun ready(e: EnemyEntity): ImageBitmap {
        val q = 1f - (e.stateTimer / e.warnTime).coerceIn(0f, 1f)
        return when (e.bossAttackKind) {
            BossAttackKind.SLAM -> at("soco", SLAM_UP.at(q))
            BossAttackKind.SWIPE -> at("varredura", SWIPE_UP.at(q))
            BossAttackKind.LEAP -> at("salto", 2)
            BossAttackKind.BELL -> at("sino", BELL_UP.at(q))
            BossAttackKind.ROCK -> at("pedra", ROCK_UP.at(q))
            BossAttackKind.DOUBLE -> at("duplo", DOUBLE_UP.at(q))
            BossAttackKind.CHARGE -> at("investida", CHARGE_UP.at(q))
            BossAttackKind.EMBERS -> at("brasas", EMBERS_UP.at(q))
        }
    }

    private fun blow(e: EnemyEntity): ImageBitmap {
        val t = e.bossAttackKind.blow - e.stateTimer
        return when (e.bossAttackKind) {
            BossAttackKind.SLAM -> at("soco", SLAM.at(t))
            BossAttackKind.SWIPE -> at("varredura", SWIPE.at(t))
            BossAttackKind.LEAP -> at("salto", LEAP.at(t))
            BossAttackKind.BELL -> at("sino", BELL.at(t))
            BossAttackKind.ROCK -> at("pedra", ROCK.at(t))
            BossAttackKind.DOUBLE -> at("duplo", DOUBLE.at(t))
            BossAttackKind.EMBERS -> at("brasas", EMBERS.at(t))
            BossAttackKind.CHARGE -> at("investida", GALLOP[(abs(e.x + 1000f) / 0.95f).toInt().let { if (e.facingRight) it else 100000 - it } % GALLOP.size])
        }
    }

    private fun after(e: EnemyEntity): ImageBitmap {
        val q = e.since / (e.since + e.stateTimer).coerceAtLeast(0.01f)
        return when (e.bossAttackKind) {
            BossAttackKind.SLAM -> if (q > 0.8f) rest(e) else at("soco", if (q < 0.4f) 10 else 11)
            BossAttackKind.SWIPE -> if (q > 0.8f) rest(e) else at("varredura", if (q < 0.3f) 8 else if (q < 0.55f) 9 else 10)
            BossAttackKind.LEAP -> if (q > 0.45f) rest(e) else at("salto", 10)
            BossAttackKind.BELL -> if (q > 0.5f) rest(e) else at("sino", 10)
            BossAttackKind.ROCK -> if (q > 0.7f) rest(e) else at("pedra", 11)
            BossAttackKind.DOUBLE -> if (q > 0.8f) rest(e) else at("duplo", if (q < 0.4f) 10 else 11)
            BossAttackKind.CHARGE -> if (q > 0.85f) rest(e) else at("investida", if (q < 0.35f) 10 else if (q < 0.7f) 12 else 1)
            BossAttackKind.EMBERS -> if (q > 0.6f) rest(e) else at("brasas", 11)
        }
    }

    /** Drawings one after the other, each from its moment on. */
    private class Row(private vararg val steps: Pair<Float, Int>) {
        fun at(t: Float): Int {
            var n = steps[0].second
            for (s in steps) if (t >= s.first) n = s.second
            return n
        }
    }

    companion object {
        /** World units to a pixel: the standing figure is 464 pixels tall. */
        const val UNIT = GameConstants.B01_HEIGHT / 464f
        private const val STEP = 0.27f
        private val KEYS = HashMap<String, Array<String>>()

        // Of the whole warning
        private val SLAM_UP = Row(0f to 2, 0.20f to 3, 0.42f to 4, 0.72f to 5)
        private val SWIPE_UP = Row(0f to 2, 0.38f to 3)
        private val BELL_UP = Row(0f to 2, 0.42f to 3)
        private val ROCK_UP = Row(0f to 2, 0.16f to 3, 0.44f to 4, 0.56f to 5, 0.70f to 6, 0.84f to 7)
        private val DOUBLE_UP = Row(0f to 1, 0.15f to 2, 0.38f to 3, 0.64f to 4)
        private val CHARGE_UP = Row(0f to 1, 0.66f to 2, 0.84f to 3)
        private val EMBERS_UP = Row(0f to 2, 0.38f to 3)

        // In seconds, along with BossAttackKind.lands
        private val SLAM = Row(0f to 6, 0.05f to 7, 0.09f to 8, 0.15f to 9, 0.34f to 10)
        private val SWIPE = Row(0f to 4, 0.06f to 5, 0.14f to 6, 0.23f to 7, 0.33f to 8)
        private val LEAP = Row(0f to 3, 0.18f to 4, 0.36f to 5, 0.52f to 6, 0.62f to 7, 0.71f to 8, 0.79f to 9, 0.90f to 10)
        private val BELL = Row(0f to 4, 0.10f to 5, 0.22f to 6, 0.29f to 7, 0.36f to 8, 0.44f to 9, 0.62f to 10)
        private val ROCK = Row(0f to 7, 0.05f to 9, 0.14f to 8, 0.26f to 10)
        private val DOUBLE = Row(0f to 5, 0.08f to 6, 0.15f to 7, 0.26f to 8, 0.42f to 9)
        private val EMBERS = Row(0f to 3, 0.05f to 4, 0.20f to 5, 0.34f to 6, 0.46f to 7, 0.60f to 8, 0.78f to 9, 0.95f to 10)

        private val GALLOP = intArrayOf(5, 4, 7, 6, 9, 10)
        private val DAZED = intArrayOf(10, 11, 12, 11)
        private val REEL_IN = Row(0f to 2, 0.30f to 3, 0.65f to 4)
        private val REEL = intArrayOf(5, 6, 5, 4)
        private val REEL_OUT = Row(0f to 6, 0.25f to 7, 0.5f to 8, 0.75f to 10)
        private val STRUCK = Row(0f to 2, 0.15f to 3, 0.55f to 7, 0.8f to 8)
        private val TURN = Row(0f to 1, 0.06f to 2, 0.12f to 3, 0.17f to 2, 0.22f to 3, 0.285f to 4, 0.36f to 5, 0.44f to 6, 0.52f to 7, 0.60f to 8, 0.70f to 9, 0.79f to 10, 0.87f to 11, 0.94f to 12)
        private val FALL = Row(0f to 1, 0.12f to 2, 0.20f to 3, 0.30f to 4, 0.40f to 5, 0.48f to 6, 0.55f to 7, 0.62f to 8, 0.70f to 9, 0.79f to 10, 0.88f to 11, 0.96f to 12)

        /** Where the hand that is going to strike waits, in world units ahead and up from the feet. */
        fun spotOf(kind: BossAttackKind): FloatArray = SPOTS[kind.ordinal]

        private val SPOTS = arrayOf(
            floatArrayOf(-0.62f, 4.15f), floatArrayOf(-0.50f, 3.45f), floatArrayOf(0.68f, 2.55f), floatArrayOf(-0.52f, 3.85f),
            floatArrayOf(-0.43f, 4.15f), floatArrayOf(0.15f, 4.45f), floatArrayOf(0.75f, 2.05f), floatArrayOf(0f, 3.80f)
        )
    }
}
