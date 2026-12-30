package com.example.game.model

enum class ScreenMode {
    TITLE,
    PLAYING,
    SCENE,
    PAUSED,
    DEFEAT,
    VICTORY
}

enum class ZoneId(val index: Int, val code: String, val displayName: String, val startX: Float) {
    Z01(0, "Z01", "Sepultura do Templo", 5.0f),
    Z02(1, "Z02", "Rua dos Ferreiros", 24.0f),
    Z03(2, "Z03", "Moinho das Águas", 48.0f),
    Z04(3, "Z04", "Santuário do Sino", 71.0f)
}

enum class KageAction {
    IDLE,
    RUN,
    JUMP_RISE,
    JUMP_APEX,
    JUMP_FALL,
    LAND,
    DASH,
    ATTACK_1,
    ATTACK_2,
    ATTACK_3,
    ATTACK_4,
    ATTACK_5,
    HEAVY_SLASH,
    HEAVY_2,
    HEAVY_3,
    THUNDER_THRUST,
    THUNDER_FINISH,
    LAUNCHER,
    AIR_ATTACK_1,
    AIR_ATTACK_2,
    AIR_ATTACK_3,
    AIR_ATTACK_4,
    AIR_CUT_UP,
    AIR_CUT_DOWN,
    LOW_SWEEP,
    PLUNGE_FALL,
    PLUNGE_IMPACT,
    DASH_STRIKE,
    PHANTOM_CUT,
    COUNTER_RIPOSTE,
    POWER_SLASH,
    AXE_SLAM,
    PARRY_GUARD,
    PARRY_DEFLECT,
    HEAL,
    CLIMB,
    LEDGE,
    USE_LEVER,
    PICK_UP,
    HURT,
    DEAD
}

data class InputState(
    var moveLeft: Boolean = false,
    var moveRight: Boolean = false,
    /** Asked for with the use button at a ladder: he goes on by himself, up (1) or down (-1), until its end or another order. */
    var climbs: Int = 0,
    var moveUp: Boolean = false,
    var moveDown: Boolean = false,
    var stickX: Float = 0f,                  // the stick, -1 to 1 each way, up positive
    var stickY: Float = 0f,
    var jumpPressed: Boolean = false,
    var attackPressed: Boolean = false,
    var slashUpPressed: Boolean = false,     // slid up on the attack button
    var slashDownPressed: Boolean = false,
    var heavyPressed: Boolean = false,
    var dashPressed: Boolean = false,
    var parryHeld: Boolean = false,
    var parryPressed: Boolean = false,
    var powerPressed: Boolean = false,
    var healPressed: Boolean = false,
    var interactPressed: Boolean = false
) {
    /** Arrows are all or nothing. The stick walks when tilted a little and runs from the middle on. */
    val axis: Float
        get() {
            val keys = (if (moveRight) 1f else 0f) - (if (moveLeft) 1f else 0f)
            if (keys != 0f) return keys
            val tilt = kotlin.math.abs(stickX)
            if (tilt < STICK_DEAD_ZONE) return 0f
            // Pointing almost straight up or down aims a cut; it doesn't walk
            if (kotlin.math.abs(stickY) > 0.5f && tilt < 0.30f) return 0f
            val speed = if (tilt >= STICK_RUN) 1f else 0.35f + 0.45f * (tilt - STICK_DEAD_ZONE) / (STICK_RUN - STICK_DEAD_ZONE)
            return if (stickX > 0f) speed else -speed
        }

    val aimsUp: Boolean get() = moveUp || climbs > 0 || (stickY > 0.45f && stickY > kotlin.math.abs(stickX))
    val aimsDown: Boolean get() = moveDown || climbs < 0 || (stickY < -0.45f && -stickY > kotlin.math.abs(stickX))

    private companion object {
        const val STICK_DEAD_ZONE = 0.18f
        const val STICK_RUN = 0.5f
    }
}

data class PlayerState(
    var x: Float = 2.5f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var facingRight: Boolean = true,
    var onGround: Boolean = true,
    var floorY: Float = 0f,             // what is under the feet, however far
    var action: KageAction = KageAction.IDLE,
    var actionTimer: Float = 0f,
    var animTimer: Float = 0f,
    var hp: Int = GameConstants.KAGE_MAX_HP,
    var maxHp: Int = GameConstants.KAGE_MAX_HP,
    var energy: Float = 35f,
    var healCharges: Int = GameConstants.HEAL_MAX_CHARGES,
    var coyoteTimer: Float = 0f,
    var jumpBufferTimer: Float = 0f,
    val strikeQueue: StrikeQueue = StrikeQueue(),
    var dashBufferTimer: Float = 0f,
    var parryBufferTimer: Float = 0f,
    var powerBufferTimer: Float = 0f,
    var dashCooldown: Float = 0f,
    var parryCooldown: Float = 0f,
    var powerCooldown: Float = 0f,
    var invulnTimer: Float = 0f,
    var airComboStep: Int = 0,
    var comboResetTimer: Float = 0f,
    var riposteWindowTimer: Float = 0f,
    var attackHitIds: MutableSet<Int> = mutableSetOf(),
    // Active sword move: how long it has been running, which hit comes next, and whether it connected
    var lastMove: KageAction? = null,
    var moveTime: Float = 0f,
    var moveHitIndex: Int = 0,
    var moveConnected: Boolean = false,
    var plungeRise: Float = 0f,
    var airJumps: Int = 0,              // jumps in the air, earned by hitting
    var airHangUsed: Boolean = false,
    var airGaveBack: Boolean = false,
    // Climbing over an edge: where from and where to
    var ledgeFromX: Float = 0f,
    var ledgeFromY: Float = 0f,
    var ledgeToX: Float = 0f,
    var ledgeToY: Float = 0f,
    var climbed: Float = 0f,            // along the ladder, for the picture
    var flipTimer: Float = 0f,          // turning over after bouncing off an enemy
    val airGifts: MutableMap<Int, Int> = mutableMapOf(),   // how often each enemy gave them back since the last landing
    var lungeSpeed: Float = 0f,
    var targetId: Int = -1,
    var airRefreshUsed: Boolean = false,
    val phantomMarks: MutableList<Int> = mutableListOf(),
    var comboCount: Int = 0,
    var comboDisplayTimer: Float = 0f,
    var lastMoveName: String = "",
    var lastMoveTimer: Float = 0f,
    var outOfCombatTimer: Float = 0f
)

enum class StrikeInput { LIGHT, HEAVY, UP, DOWN }

/**
 * Remembers the last two attack taps in order, so fast tapping never loses a hit
 * and "light, then heavy" always comes out as light, then heavy.
 */
class StrikeQueue {
    private val taps = ArrayDeque<StrikeInput>()
    private var age = 0f

    val next: StrikeInput? get() = taps.firstOrNull()

    fun push(tap: StrikeInput) {
        if (taps.size >= GameConstants.STRIKE_QUEUE_SIZE) taps.removeLast()
        taps.addLast(tap)
        age = 0f
    }

    /** The finger slid after the tap: the cut still waiting takes that direction. */
    fun redirect(tap: StrikeInput) {
        if (taps.lastOrNull() == StrikeInput.LIGHT) taps.removeLast()
        push(tap)
    }

    fun take() {
        taps.removeFirstOrNull()
        age = 0f                // the next one waits its turn from here
    }

    fun clear() = taps.clear()

    fun tick(dt: Float) {
        if (taps.isEmpty()) return
        age += dt
        if (age > GameConstants.STRIKE_QUEUE_SEC) taps.clear()
    }
}

enum class EnemyType {
    E01_ASH_WANDERER,
    E02_PAPER_WATCHER,
    B01_ASH_GUARDIAN,
    E03_COAL_BELLY;                      // last, so the numbers of the others stay

    val boss: Boolean get() = this == B01_ASH_GUARDIAN

    /** Too heavy for a light cut to move, let alone lift. */
    val heavy: Boolean get() = this == E03_COAL_BELLY
}

/** How a body takes a blow. Picked by the cut that landed, and never the same twice in a row. */
enum class HitReact {
    HEAD_BACK,      // the head snaps away, the feet stay
    CRUSHED,        // pressed down from above
    DOUBLED,        // folds over the blade
    TWISTED,        // turned around by a side cut
    ON_HANDS,       // dropped to hands and knees
    ARCHED,         // thrown up with the back bent
    TUMBLING        // turns over in the air
}

enum class EnemyBehavior {
    IDLE,
    APPROACH,
    RETREAT,
    TELEGRAPH,
    ATTACK,
    RECOVER,
    HURT,
    STAGGER,
    DEAD
}

/**
 * What the Guardian of Ash can do. The first five are its first stage, the last three the second.
 * Seconds: how long the warning lasts, how long the blow itself runs, and when in it the blow lands.
 */
enum class BossAttackKind(val warning: Float, val blow: Float, val lands: Float) {
    SLAM(0.78f, 0.48f, 0.10f),      // fist on the ground: a wave runs along it, to be jumped
    SWIPE(0.58f, 0.40f, 0.07f),
    LEAP(0.62f, 1.12f, 0.80f),      // comes down where Kage was
    BELL(0.80f, 0.78f, 0.42f),      // a ring of sound, to be parried or dashed through
    ROCK(1.10f, 0.56f, 0.14f),      // torn from the ground and thrown
    DOUBLE(0.74f, 0.62f, 0.16f),    // both burning fists: lines of ash, and then its core is open
    CHARGE(0.66f, 1.60f, 0.0f),     // runs at Kage; dazed if it meets the end of the yard
    EMBERS(0.80f, 1.10f, 0.10f)     // burning rain
}

data class EnemyEntity(
    val id: Int,
    val type: EnemyType,
    val zone: ZoneId,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var floorY: Float = y,
    var facingRight: Boolean = false,
    var hp: Int,
    var maxHp: Int,
    var behavior: EnemyBehavior = EnemyBehavior.IDLE,
    var stateTimer: Float = 0f,
    var animTimer: Float = 0f,
    var attackCooldown: Float = 0.6f,
    var warnTime: Float = 0.5f,          // how long the warning now running lasts in all
    var hasDealtHit: Boolean = false,
    var hitFlashTimer: Float = 0f,
    var react: HitReact = HitReact.HEAD_BACK,
    var reactSerial: Int = 0,            // goes up with every blow, so a new one restarts the reaction
    var reactAge: Float = 9f,
    var reactStrong: Boolean = false,
    var downTimer: Float = 0f,           // on the ground after a fall, before getting up
    var damageShown: VfxEvent? = null,   // the number over its head, which adds up during a chain
    var damageSum: Int = 0,
    var damageSince: Float = 0f,
    var bossPhase: Int = 1,
    var bossAttackKind: BossAttackKind = BossAttackKind.SLAM,
    var bossComboCounter: Int = 0,
    var deathTimer: Float = 0f,
    // What the harder modes add
    var astray: Float = 0f,              // seconds out of Kage's reach in a closed fight
    var leads: Boolean = true,           // brings the reserves of Médio and Difícil with it
    var hunts: Boolean = false,          // came for Kage: it goes to him from wherever it is
    val reinforcement: Int = 0,          // 0 for the ones that are always there
    var cutsTaken: Int = 0,              // in a row, since it last struck
    var answering: Boolean = false,      // striking back: light cuts no longer stop it
    var side: Int = 0,                   // which side of Kage it wants, 0 for any
    var bossChainLeft: Int = 0,
    var since: Float = 0f,               // how long it has been doing what it is doing
    var sinceOf: EnemyBehavior = EnemyBehavior.IDLE,
    var hop: Float = 0f,                 // height of the Guardian's leap
    var aimX: Float = 0f,                // where that leap comes down
    var fromX: Float = 0f,
    var turning: Float = 0f,             // seconds left of the change to the second stage
    var far: Float = 0f,                 // how long Kage has kept away
    var bossBreath: Float = 0f,
    // Reaction to being hit
    var juggleHits: Int = 0,
    var floatTimer: Float = 0f,
    var slammed: Boolean = false,
    var flinch: Float = 0f,
    var flinchDir: Float = 1f,
    val homeX: Float = 0f                // where it stands in the arena
)

enum class ProjectileKind {
    E02_ARROW,
    KAGE_LIGHTNING_WAVE,
    B01_SHOCKWAVE,
    B01_ASH_PILLAR,
    B01_BELL_RING,
    B01_ROCK,
    B01_EMBER
}

data class ProjectileEntity(
    val id: Int,
    val kind: ProjectileKind,
    var x: Float,
    var y: Float,
    var vx: Float,
    val damage: Int,
    val fromPlayer: Boolean,
    var life: Float,
    val maxLife: Float,
    var radius: Float = 0.45f,
    var active: Boolean = true,
    var triggered: Boolean = false,
    val warn: Float = 0f,                // time of warning before it can hurt
    var vy: Float = 0f,                  // of what is thrown in an arc
    val hitIds: MutableSet<Int> = mutableSetOf()
)

enum class VfxKind {
    ELECTRIC_SPARK,
    PARRY_RING,
    HIT_BLOOM,
    HEAL_PULSE,
    SHOCK_RING,
    FLOAT_TEXT
}

data class VfxEvent(
    val kind: VfxKind,
    var x: Float,
    var y: Float,
    val facingRight: Boolean = true,
    var age: Float = 0f,
    val duration: Float = 0.30f,
    var text: String = "",
    var colorArgb: Long = 0xFF5DE7FFL
)

data class DialogueBanner(
    val speaker: String,
    val text: String,
    var remainingSec: Float
)

data class HudSnapshot(
    val hp: Int = GameConstants.KAGE_MAX_HP,
    val maxHp: Int = GameConstants.KAGE_MAX_HP,
    val energy: Float = 35f,
    val maxEnergy: Float = GameConstants.KAGE_MAX_ENERGY,
    val healCharges: Int = GameConstants.HEAL_MAX_CHARGES,
    val fps: Int = 60,
    val zone: ZoneId = ZoneId.Z01,
    val comboCount: Int = 0,
    val lastMoveName: String = "",
    val isAirborne: Boolean = false,
    val canLauncher: Boolean = false,
    val canRiposte: Boolean = false,
    val dashReady: Boolean = true,
    val powerReady: Boolean = true,
    val hasPower: Boolean = false,
    val parryReady: Boolean = true,
    val bossActive: Boolean = false,
    val bossHp: Int = 0,
    val bossMaxHp: Int = GameConstants.B01_MAX_HP,
    val bossPhase: Int = 1,
    val bossStaggered: Boolean = false,
    val checkpointReached: Boolean = false,
    val r01Collected: Boolean = false,
    val nearR01: Boolean = false,
    val prompt: String? = null,          // what the use button does here
    val roomName: String = "",
    val roomId: String = "",
    val flasks: Int = GameConstants.HEAL_MAX_CHARGES,
    val inPhase: Boolean = false,
    val playedSeconds: Float = 0f,
    val falls: Int = 0,
    val dialogue: DialogueBanner? = null,
    val statusToast: String? = null,
    val defeatedCount: Int = 0,
    val totalEnemies: Int = 0,
    val highBrightness: Boolean = false,
    val difficulty: Difficulty = Difficulty.EASY,
    val movesSeen: Int = 0,              // in the arena
    val showing: String? = null,
    val training: Boolean = false,
    val screenMode: ScreenMode = ScreenMode.TITLE
)
