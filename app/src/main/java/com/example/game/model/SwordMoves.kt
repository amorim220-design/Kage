package com.example.game.model

/** Which prepared light effect a move leaves behind the blade. */
enum class TrailKind { NONE, FALLING, LOW, CUT_DOWN, CUT_UP, CUT_FLAT, OVERHEAD, RISING, SPIN, THRUST, AXE }

/**
 * One sword move. All times are in seconds from its start.
 *
 * @param hits      when each hit lands; the last one is the strong one
 * @param damage    damage of each hit
 * @param next      from here on, the next attack, or running away, can take over
 * @param end       end of the move when nothing takes over
 * @param reach     distance in front of Kage (or radius, when [around])
 * @param above     how far over Kage's head it still hits, and [below] his feet
 * @param active    how long the last hit stays sharp
 * @param around    hits both sides
 * @param step      forward speed when there is nobody to close in on
 * @param knock     push on the last hit
 * @param launch    lifts the enemy on the last hit
 * @param hitstop   freeze on the last hit; the others freeze a third of it
 */
class SwordMove(
    val action: KageAction,
    val name: String,
    val hits: FloatArray,
    val damage: IntArray,
    val next: Float,
    val end: Float,
    val reach: Float = 2.45f,
    val above: Float = 0.65f,
    val below: Float = 0.45f,
    val active: Float = 0.045f,
    val around: Boolean = false,
    val step: Float = 3.0f,
    val seek: Boolean = true,
    val knock: Float = 2.6f,
    val launch: Float = 0f,
    val stagger: Float = 0f,
    val hitstop: Float = 0.022f,
    val kick: Float = 0.05f,
    val energy: Float = 5f,
    val strong: Boolean = false,
    val finisher: Boolean = false,
    val air: Boolean = false,
    val trail: TrailKind = TrailKind.CUT_DOWN,
    val trailSize: Float = 1f,
    val swing: String = "corte",
    val nextLight: KageAction? = null,
    val nextHeavy: KageAction? = null,
    /** The name when there is no lightning in the blade. */
    private val plain: String = name
) {
    fun nameFor(style: KageStyle): String = if (style.charge == 0) plain else name
}

/**
 * Kage's moves and how they flow into each other. Every entry names the move that follows
 * a light tap and the one that follows a heavy tap, so there is no dead end in the list.
 */
object SwordMoves {

    private val all = listOf(
        // ---- Light chain on the ground -------------------------------------------------
        SwordMove(
            KageAction.ATTACK_1, "CORTE", floatArrayOf(0.05f), intArrayOf(10), next = 0.12f, end = 0.26f,
            nextLight = KageAction.ATTACK_2, nextHeavy = KageAction.LAUNCHER
        ),
        SwordMove(
            KageAction.ATTACK_2, "REVÉS", floatArrayOf(0.05f), intArrayOf(11), next = 0.12f, end = 0.26f,
            trail = TrailKind.CUT_UP, nextLight = KageAction.ATTACK_3, nextHeavy = KageAction.LAUNCHER
        ),
        SwordMove(
            KageAction.ATTACK_3, "CORTE DUPLO", floatArrayOf(0.05f, 0.13f), intArrayOf(8, 9), next = 0.18f, end = 0.32f,
            hitstop = 0.030f, kick = 0.07f, trail = TrailKind.OVERHEAD,
            nextLight = KageAction.ATTACK_4, nextHeavy = KageAction.THUNDER_THRUST
        ),
        SwordMove(
            KageAction.ATTACK_4, "RAJADA", floatArrayOf(0.04f, 0.09f, 0.14f, 0.19f, 0.24f, 0.29f), intArrayOf(4, 4, 4, 4, 4, 6),
            next = 0.32f, end = 0.44f, reach = 2.7f, step = 4.2f, knock = 1.6f, kick = 0.04f, energy = 2f, trail = TrailKind.CUT_FLAT,
            nextLight = KageAction.ATTACK_5, nextHeavy = KageAction.THUNDER_FINISH
        ),
        SwordMove(
            KageAction.ATTACK_5, "VENDAVAL", floatArrayOf(0.08f, 0.19f), intArrayOf(12, 18), next = 0.28f, end = 0.46f,
            reach = 2.9f, around = true, knock = 5.5f, launch = 7.6f, hitstop = 0.060f, kick = 0.16f, energy = 7f, strong = true, finisher = true,
            trail = TrailKind.SPIN, trailSize = 1.25f, swing = "corte3",
            nextLight = KageAction.ATTACK_1, nextHeavy = KageAction.THUNDER_FINISH
        ),
        // ---- Heavy chain on the ground -------------------------------------------------
        SwordMove(
            KageAction.HEAVY_SLASH, "CORTE PESADO", floatArrayOf(0.12f), intArrayOf(25), next = 0.21f, end = 0.44f,
            reach = 2.85f, step = 4.6f, knock = 5.0f, stagger = 0.85f, hitstop = 0.050f, kick = 0.16f, energy = 8f, strong = true,
            trail = TrailKind.OVERHEAD, trailSize = 1.3f, swing = "pesado",
            nextLight = KageAction.ATTACK_3, nextHeavy = KageAction.HEAVY_2
        ),
        SwordMove(
            KageAction.HEAVY_2, "CORTE CRUZADO", floatArrayOf(0.09f, 0.17f), intArrayOf(11, 14), next = 0.24f, end = 0.42f,
            reach = 2.85f, step = 4.6f, knock = 4.2f, stagger = 0.60f, hitstop = 0.045f, kick = 0.14f, energy = 7f, strong = true,
            trail = TrailKind.CUT_UP, trailSize = 1.3f, swing = "pesado",
            nextLight = KageAction.ATTACK_4, nextHeavy = KageAction.HEAVY_3
        ),
        SwordMove(
            KageAction.HEAVY_3, "QUEBRA-CHÃO", floatArrayOf(0.15f), intArrayOf(28), next = 0.24f, end = 0.48f,
            reach = 3.1f, around = true, step = 4.0f, knock = 1.5f, launch = 10.2f, hitstop = 0.080f, kick = 0.26f, energy = 8f, strong = true, finisher = true,
            trail = TrailKind.OVERHEAD, trailSize = 1.5f, swing = "pesado",
            nextLight = KageAction.ATTACK_1, nextHeavy = KageAction.LAUNCHER
        ),
        // ---- Thunder routes out of the light chain -------------------------------------
        SwordMove(
            KageAction.THUNDER_THRUST, "ESTOCADA RELÂMPAGO", floatArrayOf(0.05f, 0.10f, 0.15f), intArrayOf(7, 7, 10), next = 0.20f, end = 0.36f,
            reach = 2.9f, step = 17f, seek = false, knock = 3.5f, hitstop = 0.036f, kick = 0.10f, energy = 4f, strong = true,
            trail = TrailKind.THRUST, trailSize = 1.2f, swing = "raio",
            nextLight = KageAction.ATTACK_4, nextHeavy = KageAction.THUNDER_FINISH, plain = "ESTOCADA"
        ),
        SwordMove(
            KageAction.THUNDER_FINISH, "FECHO DO TROVÃO", floatArrayOf(0.14f, 0.24f), intArrayOf(14, 34), next = 0.36f, end = 0.62f,
            reach = 3.9f, around = true, step = 2.0f, knock = 6.5f, launch = 9.4f, hitstop = 0.100f, kick = 0.34f, energy = 10f, strong = true, finisher = true,
            trail = TrailKind.SPIN, trailSize = 1.75f, swing = "raio",
            nextLight = KageAction.ATTACK_1, nextHeavy = KageAction.LAUNCHER, plain = "FECHO DA LÂMINA"
        ),
        SwordMove(
            KageAction.LAUNCHER, "CORTE ASCENDENTE", floatArrayOf(0.05f), intArrayOf(12), next = 0.13f, end = 0.36f,
            step = 3.6f, knock = 1.2f, launch = 10.6f, hitstop = 0.042f, kick = 0.12f, energy = 6f, strong = true,
            trail = TrailKind.RISING, trailSize = 1.15f, swing = "corte3",
            nextLight = KageAction.AIR_ATTACK_1, nextHeavy = KageAction.PLUNGE_FALL
        ),
        // ---- Air chain -----------------------------------------------------------------
        SwordMove(
            KageAction.AIR_ATTACK_1, "AÉREO", floatArrayOf(0.05f), intArrayOf(10), next = 0.12f, end = 0.24f,
            reach = 2.5f, air = true, nextLight = KageAction.AIR_ATTACK_2, nextHeavy = KageAction.PLUNGE_FALL
        ),
        SwordMove(
            KageAction.AIR_ATTACK_2, "AÉREO REVÉS", floatArrayOf(0.05f), intArrayOf(10), next = 0.12f, end = 0.24f,
            reach = 2.5f, air = true, trail = TrailKind.CUT_UP, nextLight = KageAction.AIR_ATTACK_3, nextHeavy = KageAction.PLUNGE_FALL
        ),
        SwordMove(
            KageAction.AIR_ATTACK_3, "HÉLICE", floatArrayOf(0.05f, 0.11f, 0.17f, 0.23f), intArrayOf(5, 5, 5, 7), next = 0.27f, end = 0.36f,
            reach = 2.6f, around = true, energy = 2f, kick = 0.05f, air = true, trail = TrailKind.SPIN,
            nextLight = KageAction.AIR_ATTACK_4, nextHeavy = KageAction.PLUNGE_FALL
        ),
        SwordMove(
            KageAction.AIR_ATTACK_4, "MARTELO", floatArrayOf(0.08f), intArrayOf(20), next = 0.16f, end = 0.30f,
            reach = 2.7f, knock = 2.0f, hitstop = 0.060f, kick = 0.18f, energy = 7f, strong = true, finisher = true, air = true,
            trail = TrailKind.OVERHEAD, trailSize = 1.35f, swing = "corte3",
            nextHeavy = KageAction.PLUNGE_FALL
        ),
        // ---- Up and down, on the ground and in the air ---------------------------------
        SwordMove(
            KageAction.AIR_CUT_UP, "CORTE ALTO", floatArrayOf(0.04f), intArrayOf(11), next = 0.12f, end = 0.26f,
            reach = 2.2f, above = 2.0f, knock = 0.8f, launch = 8.5f, hitstop = 0.028f, kick = 0.08f, strong = true, air = true,
            trail = TrailKind.RISING, trailSize = 1.1f, swing = "corte2",
            nextLight = KageAction.AIR_ATTACK_1, nextHeavy = KageAction.PLUNGE_FALL
        ),
        SwordMove(
            KageAction.AIR_CUT_DOWN, "CORTE BAIXO", floatArrayOf(0.04f), intArrayOf(12), next = 0.20f, end = 0.52f,
            reach = 1.25f, below = 0.35f, active = 0.46f, around = true, knock = 1.2f, hitstop = 0.030f, kick = 0.10f, strong = true, air = true,
            trail = TrailKind.FALLING, trailSize = 1.05f, swing = "corte3",
            nextLight = KageAction.AIR_ATTACK_1, nextHeavy = KageAction.PLUNGE_FALL
        ),
        SwordMove(
            KageAction.LOW_SWEEP, "RASTEIRA", floatArrayOf(0.06f), intArrayOf(11), next = 0.14f, end = 0.30f,
            reach = 2.5f, around = true, step = 2.5f, knock = 1.6f, launch = 6.0f, hitstop = 0.030f, kick = 0.08f, strong = true,
            trail = TrailKind.LOW, trailSize = 1.05f, swing = "corte3",
            nextLight = KageAction.ATTACK_3, nextHeavy = KageAction.LAUNCHER
        ),
        // ---- Out of the dash and the parry ---------------------------------------------
        SwordMove(
            KageAction.DASH_STRIKE, "ESTOCADA DASH", floatArrayOf(0.04f), intArrayOf(14), next = 0.12f, end = 0.26f,
            reach = 2.75f, step = 17f, seek = false, knock = 2.4f, hitstop = 0.034f, kick = 0.10f, energy = 6f, strong = true,
            trail = TrailKind.THRUST, swing = "corte3",
            nextLight = KageAction.ATTACK_2, nextHeavy = KageAction.LAUNCHER
        ),
        SwordMove(
            KageAction.PHANTOM_CUT, "CORTE FANTASMA", floatArrayOf(0.17f, 0.21f, 0.25f), intArrayOf(8, 8, 12), next = 0.28f, end = 0.42f,
            reach = 0f, step = 25f, seek = false, knock = 1.0f, launch = 5.5f, hitstop = 0.050f, kick = 0.16f, energy = 4f, strong = true,
            trail = TrailKind.THRUST, trailSize = 1.5f, swing = "raio",
            nextLight = KageAction.ATTACK_3, nextHeavy = KageAction.THUNDER_FINISH
        ),
        SwordMove(
            KageAction.COUNTER_RIPOSTE, "CONTRA-GOLPE!", floatArrayOf(0.05f), intArrayOf(24), next = 0.15f, end = 0.30f,
            reach = 2.95f, step = 5.4f, knock = 3.0f, stagger = 1.1f, hitstop = 0.070f, kick = 0.24f, energy = 10f, strong = true,
            trail = TrailKind.CUT_FLAT, trailSize = 1.4f, swing = "pesado",
            nextLight = KageAction.ATTACK_3, nextHeavy = KageAction.THUNDER_FINISH
        ),
        // ---- Special of the thunder Kage: whirls the axe around twice and brings it down on the ground --------
        SwordMove(
            KageAction.AXE_SLAM, "MACHADO DO TROVÃO", floatArrayOf(0.28f, 0.72f, 1.28f), intArrayOf(9, 9, 44), next = 1.58f, end = 1.95f,
            reach = 3.4f, around = true, step = 1.0f, knock = 5.0f, launch = 10.0f, stagger = 1.2f, hitstop = 0.110f, kick = 0.36f, energy = 0f, strong = true, finisher = true,
            trail = TrailKind.AXE, trailSize = 1.35f, swing = "pesado",
            nextLight = KageAction.ATTACK_1, nextHeavy = KageAction.LAUNCHER
        )
    )

    private val byAction: Array<SwordMove?> = arrayOfNulls<SwordMove>(KageAction.entries.size).also { table ->
        for (m in all) table[m.action.ordinal] = m
    }

    fun of(action: KageAction): SwordMove? = byAction[action.ordinal]
}
