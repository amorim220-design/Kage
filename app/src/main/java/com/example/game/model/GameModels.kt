package com.example.game.model

enum class ScreenMode {
    TITLE,
    PLAYING,
    PAUSED,
    DEFEAT,
    VICTORY
}

enum class ZoneId(val index: Int, val code: String, val displayName: String, val startX: Float) {
    Z01(0, "Z01", "Sepultura do Templo", 2.0f),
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
    PLUNGE_FALL,
    PLUNGE_IMPACT,
    DASH_STRIKE,
    PHANTOM_CUT,
    COUNTER_RIPOSTE,
    POWER_SLASH,
    PARRY_GUARD,
    PARRY_DEFLECT,
    HEAL,
    HURT,
    DEAD
}

data class InputState(
    var moveLeft: Boolean = false,
    var moveRight: Boolean = false,
    var moveUp: Boolean = false,
    var moveDown: Boolean = false,
    var jumpPressed: Boolean = false,
    var attackPressed: Boolean = false,
    var heavyPressed: Boolean = false,
    var dashPressed: Boolean = false,
    var parryHeld: Boolean = false,
    var parryPressed: Boolean = false,
    var powerPressed: Boolean = false,
    var healPressed: Boolean = false,
    var interactPressed: Boolean = false
)

data class PlayerState(
    var x: Float = 2.5f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var facingRight: Boolean = true,
    var onGround: Boolean = true,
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

enum class StrikeInput { LIGHT, HEAVY }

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
    B01_ASH_GUARDIAN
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

enum class BossAttackKind {
    SLAM,
    SWIPE,
    ASH_LINES
}

data class EnemyEntity(
    val id: Int,
    val type: EnemyType,
    val zone: ZoneId,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var facingRight: Boolean = false,
    var hp: Int,
    val maxHp: Int,
    var behavior: EnemyBehavior = EnemyBehavior.IDLE,
    var stateTimer: Float = 0f,
    var animTimer: Float = 0f,
    var attackCooldown: Float = 0.6f,
    var hasDealtHit: Boolean = false,
    var hitFlashTimer: Float = 0f,
    var damageShown: VfxEvent? = null,   // the number over its head, which adds up during a chain
    var damageSum: Int = 0,
    var damageSince: Float = 0f,
    var bossPhase: Int = 1,
    var bossAttackKind: BossAttackKind = BossAttackKind.SLAM,
    var bossComboCounter: Int = 0,
    var deathTimer: Float = 0f,
    // Reaction to being hit
    var juggleHits: Int = 0,
    var floatTimer: Float = 0f,
    var slammed: Boolean = false,
    var flinch: Float = 0f,
    var flinchDir: Float = 1f
)

enum class ProjectileKind {
    E02_ARROW,
    KAGE_LIGHTNING_WAVE,
    B01_SHOCKWAVE,
    B01_ASH_PILLAR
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
    val hitIds: MutableSet<Int> = mutableSetOf()
)

enum class VfxKind {
    ELECTRIC_SPARK,
    PARRY_RING,
    DASH_AFTERIMAGE,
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
    val parryReady: Boolean = true,
    val bossActive: Boolean = false,
    val bossHp: Int = 0,
    val bossMaxHp: Int = GameConstants.B01_MAX_HP,
    val bossPhase: Int = 1,
    val bossStaggered: Boolean = false,
    val checkpointReached: Boolean = false,
    val r01Collected: Boolean = false,
    val nearR01: Boolean = false,
    val dialogue: DialogueBanner? = null,
    val statusToast: String? = null,
    val defeatedCount: Int = 0,
    val totalEnemies: Int = 0,
    val highBrightness: Boolean = false,
    val screenMode: ScreenMode = ScreenMode.TITLE
)
