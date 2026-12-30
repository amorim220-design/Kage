package com.example.game.engine

import com.example.game.model.*
import java.util.EnumSet
import kotlin.math.abs

/** What the player picked for the arena. */
data class TrainingOptions(
    val foe: EnemyType = EnemyType.E01_ASH_WANDERER,
    val count: Int = 1,
    val strikes: Boolean = false,
    val endless: Boolean = true,
    val slow: Boolean = false,
    /** Which stage of the Guardian to practise on. */
    val stage: Int = 1
)

/**
 * The arena: the closed shrine with enemies to practise on. Kage plays by the very same rules as in the stage;
 * what changes is around him. He never falls, his energy never ends, and whoever falls comes back.
 * It also makes Kage show a move, by tapping the same buttons a player would.
 */
class Training(options: TrainingOptions = TrainingOptions()) {
    var options = options
        private set

    /** Moves already seen since the arena opened. */
    val seen: MutableSet<KageAction> = EnumSet.noneOf(KageAction::class.java)
    var showing: MoveGuide? = null
        private set

    val pace: Float get() = if (options.slow) 0.3f else 1f

    /** Nobody strikes on their own. */
    val quiet: Boolean get() = !options.strikes || showing != null

    private var tap = 0
    private var wait = 0f
    private var hold = 0f
    private var answering = false
    private var rested = 0f
    private var hurtAge = 0f
    private var lastHp = GameConstants.KAGE_MAX_HP
    private var nextId = 900

    fun choose(engine: KageGameEngine, next: TrainingOptions) {
        val others = next.foe != options.foe || next.count != options.count || next.stage != options.stage || (next.foe == EnemyType.B01_ASH_GUARDIAN && next.endless != options.endless)
        options = next
        if (others) fill(engine)
    }

    // ---------------------------------------------------------------- enemies

    internal fun fill(engine: KageGameEngine) {
        engine.enemies.clear()
        engine.projectiles.clear()
        // A move is shown on one Errante, which can be lifted, thrown and parried
        if (showing != null) engine.enemies.add(foe(engine, EnemyType.E01_ASH_WANDERER, 0))
        else for (k in 0 until options.count) engine.enemies.add(foe(engine, options.foe, k))
    }

    private fun foe(engine: KageGameEngine, type: EnemyType, place: Int): EnemyEntity {
        val home = home(place, type)
        val x = clearOf(home, home, engine.player.x)
        val hp = engine.difficulty.lifeOf(EnemyDirector.baseLife(type))
        return EnemyEntity(nextId++, type, ZoneId.Z04, x, GameConstants.groundElevationAt(x), hp = hp, maxHp = hp, homeX = home).also { if (type == EnemyType.B01_ASH_GUARDIAN) stand(it) }
    }

    /** The Guardian starts in the stage that was asked for. */
    private fun stand(e: EnemyEntity) {
        e.bossPhase = options.stage
        if (options.stage == 2 && !options.endless) e.hp = e.maxHp / 2
    }

    /** With endless life the Guardian never leaves its stage: life stops just above the half that would change it. */
    internal fun floor(e: EnemyEntity): Int = if (!options.endless) 0 else if (e.type == EnemyType.B01_ASH_GUARDIAN && e.bossPhase == 1) e.maxHp / 2 + 1 else 1

    private fun home(place: Int, type: EnemyType) = CENTER + (if (type == EnemyType.E02_PAPER_WATCHER) 2.4f else 0.6f) + place * 1.6f

    /** Its place, or a step beside Kage when he is standing there. */
    private fun clearOf(home: Float, x: Float, kageX: Float): Float {
        if (abs(home - kageX) > ROOM) return home
        return kageX + if (x >= kageX) ROOM + 0.2f else -ROOM - 0.2f
    }

    /** An enemy told to stand still walks back to its place and waits there. True while it is held. */
    internal fun holds(e: EnemyEntity, dt: Float, kageX: Float): Boolean {
        if (!quiet) return false
        // Standing still, it still changes when its life says so
        if (e.type == EnemyType.B01_ASH_GUARDIAN && (e.turning > 0f || (e.bossPhase == 1 && e.hp <= e.maxHp / 2))) return false
        if (e.behavior == EnemyBehavior.TELEGRAPH || e.behavior == EnemyBehavior.ATTACK || e.behavior == EnemyBehavior.RECOVER) return false
        val away = clearOf(e.homeX, e.x, kageX) - e.x
        if (abs(away) > 0.2f && e.reactAge > 0.9f) {
            e.behavior = EnemyBehavior.APPROACH
            e.facingRight = away > 0f
            e.x += (if (away > 0f) 1f else -1f) * minOf(abs(away), 2.4f * dt)
        } else {
            e.behavior = EnemyBehavior.IDLE
            e.facingRight = kageX >= e.x
        }
        return true
    }

    // ---------------------------------------------------------------- showing a move

    fun show(engine: KageGameEngine, move: MoveGuide) {
        showing = move
        tap = 0
        wait = 0.45f
        hold = 0f
        answering = false
        rested = 0f
        fill(engine)
        val e = engine.enemies[0]
        e.x = e.homeX
        e.y = GameConstants.groundElevationAt(e.x)
        engine.standReady(e.homeX - (if ('!' in move.taps) 1.6f else 2.1f))
        if (move == MoveGuide.HEAL) engine.player.hp = 40
        lastHp = engine.player.hp
        hurtAge = 0f
    }

    private fun stopShowing(engine: KageGameEngine) {
        showing = null
        // Only what the show was holding down: the player may be holding a side already
        if (hold > 0f) release(engine.input)
        hold = 0f
        // The Errante of the show stays on when it is what the player had asked for
        if (options.foe != EnemyType.E01_ASH_WANDERER || options.count != 1) fill(engine)
    }

    private fun release(input: InputState) {
        input.moveLeft = false
        input.moveRight = false
    }

    /** Before the frame reads the buttons. */
    internal fun before(engine: KageGameEngine, dt: Float) {
        val move = showing ?: return
        val p = engine.player
        val input = engine.input
        // The player's own thumb takes over at once
        if (input.attackPressed || input.heavyPressed || input.jumpPressed || input.dashPressed || input.parryPressed || input.powerPressed ||
            input.healPressed || input.stickX != 0f || (hold <= 0f && (input.moveLeft || input.moveRight))) return stopShowing(engine)
        if (hold > 0f) {
            hold -= dt
            if (hold > 0f) return
            release(input)
        }
        if (answering) {
            // The parry goes in the moment the blow comes out, as it has to
            val e = engine.enemies.firstOrNull() ?: return
            if (e.behavior != EnemyBehavior.ATTACK) return
            answering = false
            wait = 0f
        }
        wait -= dt
        // A tap waits for its turn in the chain, so a slow blow never swallows the next one
        val blow = SwordMoves.of(p.action)
        if (wait > 0f || p.strikeQueue.next != null || (blow != null && tap < move.taps.length && p.moveTime < blow.next - 0.08f)) return
        if (tap >= move.taps.length) {
            val still = p.onGround && (p.action == KageAction.IDLE || p.action == KageAction.RUN)
            rested = if (still) rested + dt else 0f
            if (rested > 0.55f) stopShowing(engine)
            return
        }
        wait = TAP_EVERY
        when (move.taps[tap++]) {
            'L' -> input.attackPressed = true
            'H' -> input.heavyPressed = true
            'U' -> input.slashUpPressed = true
            'V' -> input.slashDownPressed = true
            'J' -> input.jumpPressed = true
            'D' -> input.dashPressed = true
            'P' -> input.parryPressed = true
            'T' -> input.powerPressed = true
            'C' -> input.healPressed = true
            'X' -> engine.fallDown()
            '>' -> { input.moveRight = true; hold = RUN_FOR }
            '<' -> { input.moveLeft = true; hold = RUN_FOR }
            '!' -> { engine.enemies.firstOrNull()?.let { EnemyDirector.provoke(it, engine) }; answering = true }
        }
    }

    // ---------------------------------------------------------------- after each frame

    internal fun after(engine: KageGameEngine, dt: Float) {
        val p = engine.player
        seen.add(p.action)
        p.energy = GameConstants.KAGE_MAX_ENERGY
        p.healCharges = GameConstants.HEAL_MAX_CHARGES
        // Life comes back once nobody has touched him for a while
        hurtAge = if (p.hp < lastHp) 0f else hurtAge + dt
        if (hurtAge > 2.5f) p.hp = p.maxHp
        lastHp = p.hp

        val foes = engine.enemies
        spread(foes, p.x, dt)
        for (i in foes.indices) {
            val e = foes[i]
            val boss = e.type == EnemyType.B01_ASH_GUARDIAN
            if (e.behavior == EnemyBehavior.DEAD) {
                if (e.deathTimer > (if (boss) GameConstants.B01_FALL + 1.0f else 1.3f)) foes[i] = rise(engine, e)
                continue
            }
            e.x = e.x.coerceIn(GameConstants.BOSS_ARENA_MIN_X + 0.8f, GameConstants.BOSS_ARENA_MAX_X - 0.8f)
            if (options.endless && e.hp < e.maxHp && e.reactAge > 1.3f) {
                e.hp = e.maxHp
            }
        }
    }

    /** With several at once, whoever is behind keeps a step back, so that three never look like one. */
    private fun spread(foes: List<EnemyEntity>, kageX: Float, dt: Float) {
        for (a in foes) for (b in foes) {
            if (a === b || a.behavior == EnemyBehavior.DEAD || b.behavior == EnemyBehavior.DEAD) continue
            if (b.behavior == EnemyBehavior.HURT || b.behavior == EnemyBehavior.STAGGER || b.behavior == EnemyBehavior.ATTACK) continue
            if (abs(a.x - b.x) >= SPREAD || (a.x >= kageX) != (b.x >= kageX)) continue
            val behind = abs(b.x - kageX) - abs(a.x - kageX)
            if (behind < 0f || (behind == 0f && b.id < a.id)) continue
            b.x += (if (b.x >= kageX) 1f else -1f) * 4.5f * dt
        }
    }

    private fun rise(engine: KageGameEngine, fallen: EnemyEntity): EnemyEntity {
        val x = clearOf(fallen.homeX, fallen.homeX, engine.player.x)
        val y = GameConstants.groundElevationAt(x)
        val fx = engine.fx
        fx.flash(FxFlash(FxSheet.EMBER_CRACK, x, y + 0.02f, 2.6f, 1.2f, behind = true))
        fx.flash(FxFlash(FxSheet.EMBER_BURST, x, y + 0.5f, 2.4f, 0.30f))
        fx.embers(x, y, 1.0f, 12)
        fx.cue("cinza")
        val lying = fallen.type != EnemyType.B01_ASH_GUARDIAN
        return EnemyEntity(
            nextId++, fallen.type, ZoneId.Z04, x, y, facingRight = engine.player.x > x, hp = fallen.maxHp, maxHp = fallen.maxHp, homeX = fallen.homeX,
            behavior = if (lying) EnemyBehavior.HURT else EnemyBehavior.IDLE, stateTimer = if (lying) 0.62f else 0f, downTimer = if (lying) 0.40f else 0f
        ).also { if (!lying) stand(it) }
    }

    companion object {
        /** The middle of the closed shrine. */
        const val CENTER = 85f
        /** Between an enemy at rest and Kage. */
        private const val ROOM = 1.5f
        private const val SPREAD = 0.95f
        private const val TAP_EVERY = 0.10f
        private const val RUN_FOR = 0.75f
    }
}
