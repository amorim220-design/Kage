package com.example.game.model

import kotlin.math.sqrt

/**
 * Exact gameplay & parallax parameters from KAGE_01 (Section 8) & KAGE_03 (Section 2).
 * Unit system: Kage standing height = 1.75 world units.
 */
object GameConstants {
    // Reference scale
    const val KAGE_HEIGHT = 1.75f
    const val KAGE_HALF_WIDTH = 0.42f
    const val WORLD_MIN_X = 0.6f
    const val WORLD_MAX_X = 95.5f

    // Kage locomotion (KAGE_03 Section 2)
    const val RUN_SPEED = 7.5f          // units/s
    const val WALK_SPEED = 3.2f         // units/s
    const val ACCEL_TIME = 0.12f        // seconds to full speed
    const val JUMP_HEIGHT = 2.1f        // units
    const val GRAVITY = 34.0f           // units/s^2
    val JUMP_VELOCITY: Float = sqrt(2f * GRAVITY * JUMP_HEIGHT)

    // Buffers & feel (KAGE_03 Section 1 & 2)
    const val INPUT_BUFFER_SEC = 0.12f  // 120 ms
    const val COYOTE_TIME_SEC = 0.10f   // 100 ms
    const val JUMP_BUFFER_SEC = 0.12f   // 120 ms

    // Dash (KAGE_03 Section 2)
    const val DASH_DISTANCE = 3.4f      // units
    const val DASH_DURATION = 0.20f     // seconds
    const val DASH_SPEED = DASH_DISTANCE / DASH_DURATION
    const val DASH_COOLDOWN = 0.40f     // seconds
    const val DASH_INVULN = 0.12f       // seconds

    // Parry & Guard (KAGE_03 Section 2)
    const val PARRY_WINDOW = 0.14f      // 140 ms perfect parry window
    const val PARRY_HOLD_MAX = 0.42f    // total guard stance duration on tap
    const val PARRY_COOLDOWN = 0.22f
    const val PARRY_ENERGY_GAIN = 10f
    const val GUARD_DAMAGE_MULT = 0.30f // 70% mitigation on regular guard block

    // Attack input memory: two taps, kept in order
    const val STRIKE_QUEUE_SIZE = 2
    const val STRIKE_QUEUE_SEC = 0.36f
    const val DEFENSE_BUFFER_SEC = 0.15f

    // Sword moves live in SwordMoves.kt; these are the values other code also needs
    const val PHANTOM_TRAVEL = 0.15f
    const val AIR_CEILING = 3.5f             // feet never go higher than this over the street, or Kage would leave the screen
    const val BOUNCE_SPEED = 10.5f          // Kage off an enemy, after a cut downwards
    const val AIR_GIFTS_PER_ENEMY = 4       // times one enemy gives the air jump and chain back before Kage lands
    const val COMBO_KEEP_SEC = 2.8f
    const val COMBO_CHAIN_WINDOW = 0.45f
    const val PLUNGE_DAMAGE = 20
    const val PLUNGE_FALL_SPEED = -26.0f
    const val PLUNGE_IMPACT_DURATION = 0.24f
    const val PLUNGE_IMPACT_CANCEL = 0.06f
    const val PLUNGE_AOE_RADIUS = 2.65f
    const val RIPOSTE_WINDOW = 0.55f

    // Step-in: how far Kage closes the gap to the next enemy, and how fast
    const val STEP_IN_REACH = 4.6f
    const val STEP_IN_MAX_SPEED = 26.0f
    const val STEP_IN_DISTANCE = 1.25f

    // Juggle: hits an airborne enemy takes before gravity wins
    const val JUGGLE_LIMIT = 16

    /** Rhythm: hits without stopping make the blade faster and stronger. */
    val RHYTHM_HITS = intArrayOf(12, 28, 50)
    val RHYTHM_SPEED = floatArrayOf(1.0f, 1.08f, 1.16f, 1.24f)
    val RHYTHM_DAMAGE = floatArrayOf(1.0f, 1.10f, 1.20f, 1.35f)

    fun rhythmLevel(combo: Int): Int = RHYTHM_HITS.count { combo >= it }

    // Power P01: Corte Relâmpago (KAGE_01 Section 6)
    const val P01_ENERGY_COST = 15f
    const val P01_DAMAGE = 22
    const val P01_COOLDOWN = 0.75f
    const val P01_DURATION = 0.32f
    const val P01_PROJECTILE_SPEED = 16.5f

    // Ladders and edges
    const val CLIMB_SPEED = 3.3f
    const val LEDGE_REACH = 1.95f        // how high over the feet an edge can still be grabbed
    const val LEDGE_TIME = 0.42f

    // Vitality & Healing (KAGE_01 Section 6 / KAGE_03 Section 2)
    const val KAGE_MAX_HP = 100
    const val KAGE_MAX_ENERGY = 100f
    const val ENERGY_PASSIVE_CAP = 25f
    const val ENERGY_PASSIVE_RATE = 4.5f
    // The axe of the thunder Kage answers the lightning button in place of the wave
    const val AXE_ENERGY_COST = 30f
    const val AXE_COOLDOWN = 1.0f

    const val HEAL_AMOUNT = 35
    const val HEAL_MAX_CHARGES = 3
    const val HEAL_DURATION = 0.75f

    // Hitstop & feedback (sword hits carry their own value in SwordMoves.kt)
    const val HITSTOP_PARRY = 0.075f
    const val KAGE_HURT_INVULN = 0.55f
    const val FALL_DURATION = 0.9f

    // Enemy stats (KAGE_03 Section 2)
    const val E01_MAX_HP = 90           // was 35: three cuts ended every fight before a combo could grow
    const val E01_DAMAGE = 8
    const val E01_SPEED = 3.1f
    const val E01_TELEGRAPH = 0.38f
    const val E01_ATTACK_DUR = 0.22f
    const val E01_RECOVER = 0.52f

    const val E02_MAX_HP = 60           // was 25
    const val E02_DAMAGE = 7
    const val E02_SPEED = 2.4f
    const val E02_TELEGRAPH = 0.52f
    const val E02_RECOVER = 0.85f
    const val E02_ARROW_SPEED = 11.5f

    // E03 Barrigudo de Carvão: slow and heavy. Its iron belly turns light cuts; the back does not
    const val E03_MAX_HP = 190
    const val E03_DAMAGE = 16
    const val E03_SPEED = 1.55f
    const val E03_TELEGRAPH = 0.86f
    const val E03_ATTACK_DUR = 0.30f
    const val E03_RECOVER = 1.15f
    const val E03_TURN = 0.75f           // it takes this long to turn around
    const val E03_BELLY = 0.45f          // what a light cut on the belly is worth
    const val E03_HEIGHT = 2.35f

    // Boss B01 — Guardião de Cinzas (KAGE_03 Section 2)
    const val B01_MAX_HP = 1200         // was 350; long enough for each stage to show all of its blows
    const val B01_PHASE2_THRESHOLD = 600
    const val B01_SPEED = 2.3f
    const val B01_SLAM_DAMAGE = 18
    const val B01_SWIPE_DAMAGE = 14
    const val B01_WAVE_DAMAGE = 12
    const val B01_ASH_LINE_DAMAGE = 13
    const val B01_LEAP_DAMAGE = 17
    const val B01_RING_DAMAGE = 11
    const val B01_ROCK_DAMAGE = 13
    const val B01_CHARGE_DAMAGE = 16
    const val B01_EMBER_DAMAGE = 9
    const val B01_TURNING = 1.9f         // the change to the second stage
    const val B01_FALL = 3.0f            // the body coming apart
    const val B01_HEIGHT = 3.9f          // KAGE_02 asks for a colossus of about twice Kage and a half; this leaves room for the raised fists
    const val B01_STAGGER_DURATION = 1.65f

    // Parallax factors (KAGE_01 Section 8)
    const val PARALLAX_L00 = 0.05f
    const val PARALLAX_L01 = 0.18f
    const val PARALLAX_L02 = 0.35f
    const val PARALLAX_L03 = 0.65f
    const val PARALLAX_L04 = 1.00f
    const val PARALLAX_L05 = 1.12f

    // Zone boundaries in world units
    const val Z01_END = 22f
    const val Z02_END = 46f
    const val Z03_END = 70f
    const val CHECKPOINT_X = 71.5f
    const val BOSS_ARENA_TRIGGER_X = 77.5f
    const val BOSS_ARENA_MIN_X = 75.5f
    const val BOSS_ARENA_MAX_X = 95.0f
    const val R01_WORLD_X = 57.5f

    // Ground tile width in world units (1280x720 L04 tile mapped cleanly to 16 world units wide)
    const val L04_TILE_WIDTH = 16.0f

    // Sampled walkable top surface normalized Y (0..1) from real F01-L04 artwork (32 bins)
    val L04_SURFACE_SAMPLES = floatArrayOf(
        0.4528f, 0.4514f, 0.4611f, 0.4694f, 0.4722f, 0.4694f, 0.4542f, 0.4458f,
        0.4306f, 0.4153f, 0.4194f, 0.4153f, 0.4250f, 0.4306f, 0.4472f, 0.4778f,
        0.4958f, 0.5083f, 0.5139f, 0.5194f, 0.5153f, 0.5167f, 0.5125f, 0.4972f,
        0.4597f, 0.4306f, 0.4250f, 0.4208f, 0.4222f, 0.4194f, 0.4208f, 0.4208f
    )

    /**
     * Returns terrain elevation offset in world units (positive = higher ground)
     * matching the mirrored seamless L04 ground strip!
     */
    fun groundElevationAt(worldX: Float): Float {
        // Flatten gently inside the Boss Arena sanctuary (x >= 75.5) for clean boss combat readability
        val rawNormY = sampleL04NormY(worldX)
        val flatNormY = 0.455f
        val arenaBlend = ((worldX - 73.5f) / 3.0f).coerceIn(0f, 1f)
        val effectiveNormY = rawNormY * (1f - arenaBlend) + flatNormY * arenaBlend
        // Convert normalized image Y delta into world elevation (1 tile height = 9 world units)
        return (0.465f - effectiveNormY) * 9.0f
    }

    /** Whether the drawing of the path has earth and weeds at this place, and not steps, slabs or the bridge. */
    fun grassAt(worldX: Float): Boolean {
        val tile = (worldX / L04_TILE_WIDTH).coerceAtLeast(0f)
        val f = (tile - tile.toInt()).let { if (tile.toInt() % 2 == 1) 1f - it else it }
        return f < 0.20f || f in 0.44f..0.57f || f in 0.745f..0.77f || f > 0.87f
    }

    fun sampleL04NormY(worldX: Float): Float {
        val tileFloat = (worldX / L04_TILE_WIDTH).coerceAtLeast(0f)
        val tileIndex = tileFloat.toInt()
        var frac = tileFloat - tileIndex
        if (tileIndex % 2 == 1) {
            frac = 1f - frac // Mirror odd tiles for 100% seamless continuous terrain height!
        }
        val pos = (frac * (L04_SURFACE_SAMPLES.size - 1)).coerceIn(0f, (L04_SURFACE_SAMPLES.size - 1).toFloat())
        val idx0 = pos.toInt()
        val idx1 = (idx0 + 1).coerceAtMost(L04_SURFACE_SAMPLES.size - 1)
        val t = pos - idx0
        return L04_SURFACE_SAMPLES[idx0] * (1f - t) + L04_SURFACE_SAMPLES[idx1] * t
    }
}
