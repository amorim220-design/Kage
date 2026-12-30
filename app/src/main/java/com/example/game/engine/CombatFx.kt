package com.example.game.engine

import com.example.game.model.KageAction
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Prepared light sheets, drawn by faz_efeitos.py. */
enum class FxSheet { THRUST, BURST, EMBER_BURST, BOLT, SLAM, CRACK, GLOW, EMBER_SLAM, EMBER_CRACK }

/** One light on screen. Position in world units; [size] is its width in world units. */
class FxFlash(
    val sheet: FxSheet,
    var x: Float,
    var y: Float,
    val size: Float,
    val duration: Float,
    val right: Boolean = true,
    val rotation: Float = 0f,          // degrees, before mirroring
    val squash: Float = 1f,
    val flipY: Boolean = false,
    val variant: Int = 0,
    val followKage: Boolean = false,
    val behind: Boolean = false,
    val strength: Float = 1f
) {
    var age = 0f
}

/** The ribbon a cut leaves in the air, swept around the shoulder. Angles in degrees, 0 ahead and 90 up; lengths in world units. */
class FxSwing(
    var x: Float, var y: Float, val ahead: Float, val right: Boolean,
    val from: Float, val to: Float, val tip: Float, val width: Float, val squash: Float, val tilt: Float, val duration: Float,
    /** Seconds the edge takes to cross the whole cut. */
    val sweep: Float = 0.05f,
    /** Waits this long, so the edge arrives together with the hit. */
    delay: Float = 0f,
    /** The dark, smouldering trail of an enemy, which does not travel with Kage. */
    val ash: Boolean = false
) {
    var age = -delay
}

class FxSpark(var x: Float, var y: Float, var vx: Float, var vy: Float, val life: Float, val size: Float, val warm: Boolean, val gravity: Float, val heal: Boolean = false, val stone: Boolean = false) {
    var age = 0f
}

/** A fading copy of Kage's pose, left behind by the strongest cuts. */
class FxGhost(val x: Float, val y: Float, val right: Boolean, val action: KageAction, val moveTime: Float, val duration: Float, val dash: Boolean = false) {
    var age = 0f
}

/** Lights, sparks, camera kick and sound cues of the sword. Knows nothing about Android. */
class CombatFx {
    val flashes = ArrayList<FxFlash>()
    val swings = ArrayList<FxSwing>()
    val sparks = ArrayList<FxSpark>()
    val ghosts = ArrayList<FxGhost>()
    private val cues = ArrayList<String>()

    var kickX = 0f
        private set
    var kickY = 0f
        private set
    private var kickVx = 0f
    private var kickVy = 0f
    /** The green light around Kage while he heals: where, and how much of it is left. */
    var healX = 0f
        private set
    var healY = 0f
        private set
    var healAge = 0f
        private set
    var healFor = 0f
        private set
    private var healNext = 0f
    /** How much lightning this Kage carries, as in KageStyle. At 0 the lights of the sword are plain steel. */
    var charge = 0
    var bodyTime = 0f            // the clock the bodies bend to
        private set
    var punch = 0f               // short zoom on the big hits
        private set

    fun clear() {
        flashes.clear()
        swings.clear()
        sparks.clear()
        ghosts.clear()
        cues.clear()
        healFor = 0f
        kickX = 0f; kickY = 0f; kickVx = 0f; kickVy = 0f; punch = 0f
    }

    fun flash(f: FxFlash) {
        if (charge == 0 && (f.sheet == FxSheet.BOLT || f.sheet == FxSheet.GLOW)) return
        if (flashes.size >= MAX_FLASHES) flashes.removeAt(0)
        flashes.add(f)
    }

    fun swing(s: FxSwing) {
        if (swings.size >= 12) swings.removeAt(0)
        swings.add(s)
    }

    /** A new move takes over: the cuts the old one had not made yet never happen. */
    fun dropPending() {
        swings.removeAll { it.age < 0f && !it.ash }
    }

    fun ghost(g: FxGhost) {
        if (ghosts.size >= 9) ghosts.removeAt(0)
        ghosts.add(g)
    }

    fun cue(name: String) {
        if (cues.size < 12) cues.add(if (name in SWORD) name + VOICE[charge] else name)
    }

    /** Hands over the sounds asked for since the last call. */
    inline fun drainCues(play: (String) -> Unit) {
        for (c in takeCues()) play(c)
    }

    @PublishedApi
    internal fun takeCues(): List<String> {
        if (cues.isEmpty()) return emptyList()
        return cues.toList().also { cues.clear() }
    }

    /** Sparks flying the way of the cut, plus a few warm ones from the armor. */
    fun hitSparks(x: Float, y: Float, dir: Float, count: Int, warm: Int) {
        repeat(count) { spark(x, y, dir, 1.0f, warm = false) }
        repeat(warm) { spark(x, y, dir, 1.7f, warm = true) }
    }

    fun radialSparks(x: Float, y: Float, count: Int, speed: Float) = repeat(count) {
        val a = Random.nextFloat() * 2f * PI.toFloat()
        val v = speed * (0.35f + 0.65f * Random.nextFloat())
        add(FxSpark(x, y, cos(a) * v, sin(a) * v + 2f, 0.28f + 0.35f * Random.nextFloat(), 0.20f + 0.25f * Random.nextFloat(), false, 9f))
    }

    /** Starts the green light that rises around Kage. */
    fun healing(x: Float, y: Float, seconds: Float) {
        healX = x
        healY = y
        healAge = 0f
        healFor = seconds
        healNext = 0f
    }

    /** Small green lights leave the ground around Kage and climb over his head. */
    private fun riseHeal(d: Float) {
        if (healFor <= 0f) return
        healAge += d
        if (healAge >= healFor) {
            healFor = 0f
            return
        }
        while (healNext < healAge && healNext < healFor - 0.30f) {
            healNext += 0.017f
            add(
                FxSpark(
                    healX + (Random.nextFloat() - 0.5f) * 1.7f, healY + 0.05f + Random.nextFloat() * 0.7f,
                    (Random.nextFloat() - 0.5f) * 0.5f, 2.6f + 2.2f * Random.nextFloat(),
                    0.60f + 0.60f * Random.nextFloat(), 0.035f + 0.075f * Random.nextFloat() * Random.nextFloat(), false, -2.4f, heal = true
                )
            )
        }
    }

    /** Embers thrown ahead of an enemy's blow. */
    fun emberSpray(x: Float, y: Float, dir: Float, count: Int) = repeat(count) { spark(x, y, dir, 0.8f, warm = true) }

    /** Glowing ash rising from a fallen enemy. */
    fun embers(x: Float, y: Float, height: Float, count: Int) = repeat(count) {
        add(
            FxSpark(
                x + (Random.nextFloat() - 0.5f) * 0.9f, y + Random.nextFloat() * height,
                (Random.nextFloat() - 0.5f) * 1.6f, 0.6f + 1.9f * Random.nextFloat(),
                0.5f + 0.8f * Random.nextFloat(), 0.10f + 0.12f * Random.nextFloat(), true, -1.2f
            )
        )
    }

    /** Bits of a broken rock. */
    fun shards(x: Float, y: Float, count: Int) = repeat(count) {
        add(FxSpark(x, y, (Random.nextFloat() - 0.5f) * 11f, 3f + 6f * Random.nextFloat(), 0.45f + 0.3f * Random.nextFloat(), 0.035f + 0.05f * Random.nextFloat(), false, 24f, stone = true))
    }

    private fun spark(x: Float, y: Float, dir: Float, spread: Float, warm: Boolean) {
        val a = (Random.nextFloat() - 0.5f) * 1.9f * spread
        val v = 4f + 12f * Random.nextFloat()
        add(FxSpark(x, y, cos(a) * v * dir, sin(a) * v + 1.5f, 0.14f + 0.24f * Random.nextFloat(), 0.18f + 0.30f * Random.nextFloat(), warm, 14f))
    }

    private fun add(s: FxSpark) {
        if (sparks.size < MAX_SPARKS) sparks.add(s)
    }

    /** Pushes the camera the way of the hit; a spring brings it straight back. */
    fun kick(x: Float, y: Float) {
        kickVx = (kickVx + x * KICK_FORCE).coerceIn(-KICK_LIMIT, KICK_LIMIT)
        kickVy = (kickVy + y * KICK_FORCE).coerceIn(-KICK_LIMIT, KICK_LIMIT)
    }

    fun zoom(amount: Float) {
        punch = maxOf(punch, amount)
    }

    /** Lights tied to the blade travel along with Kage. */
    fun carry(dx: Float, dy: Float) {
        for (i in swings.indices) {
            if (swings[i].ash) continue
            swings[i].x += dx
            swings[i].y += dy
        }
        for (i in flashes.indices) {
            val f = flashes[i]
            if (f.followKage) {
                f.x += dx
                f.y += dy
            }
        }
    }

    fun update(dt: Float, frozen: Boolean, slow: Float = 1f) {
        // Two half steps keep the spring stable when a frame runs late
        repeat(2) {
            val h = dt * 0.5f
            kickVx += (-kickX * 620f - kickVx * 32f) * h
            kickVy += (-kickY * 620f - kickVy * 32f) * h
            kickX += kickVx * h
            kickY += kickVy * h
        }
        punch = (punch - dt * punch * 9f).let { if (it < 0.002f) 0f else it }
        val d = (if (frozen) dt * 0.35f else dt) * slow
        swings.removeAll { it.age += d; it.age >= it.duration }
        // Bodies hold almost still during the freeze, which is what gives the hit its weight
        bodyTime += (if (frozen) dt * 0.22f else dt) * slow
        flashes.removeAll { it.age += d; it.age >= it.duration }
        ghosts.removeAll { it.age += d; it.age >= it.duration }
        riseHeal(d)
        sparks.removeAll { s ->
            s.age += d
            s.x += s.vx * d
            s.y += s.vy * d
            s.vy -= s.gravity * d
            val drag = 1f - (3.2f * d).coerceAtMost(0.9f)
            s.vx *= drag
            s.age >= s.life
        }
    }

    /** Lightning crawling over the body of the thunder Kage, more of it while he fights. */
    fun crawl(x: Float, y: Float, right: Boolean, busy: Boolean, d: Float) {
        if (charge < 2) return
        crawlNext -= d
        if (crawlNext > 0f) return
        crawlNext = if (busy) 0.12f else 0.22f + 0.2f * Random.nextFloat()
        flash(FxFlash(
            FxSheet.BOLT, x + (Random.nextFloat() - 0.5f) * 0.7f, y + 0.35f + Random.nextFloat() * 1.2f, 0.7f + 0.5f * Random.nextFloat(), 0.12f, right,
            rotation = Random.nextFloat() * 360f, variant = Random.nextInt(4), followKage = true, behind = Random.nextInt(3) == 0, strength = 0.55f
        ))
    }

    private var crawlNext = 0f

    private companion object {
        /** Sounds that change with the weight of the sword. */
        val SWORD = setOf("corte", "corte2", "corte3", "pesado", "acerto", "forte")
        val VOICE = arrayOf("", "_a", "_t")
        const val MAX_FLASHES = 26
        const val MAX_SPARKS = 90
        const val KICK_FORCE = 26f
        const val KICK_LIMIT = 9f
    }
}
