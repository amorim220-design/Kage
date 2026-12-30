package com.example.game.engine

import com.example.game.model.*
import kotlin.math.abs
import kotlin.math.sign

/**
 * Manages F01 enemy encounters, combat director limits (no off-screen cheap shots,
 * staggered simultaneous attacks), E01/E02 behaviors, and Boss B01 two-phase state machine.
 */
object EnemyDirector {

    fun createF01Encounters(mode: Difficulty = Difficulty.EASY): MutableList<EnemyEntity> {
        var nextId = 100
        fun spawn(type: EnemyType, zone: ZoneId, x: Float): EnemyEntity {
            val hp = mode.lifeOf(baseLife(type))
            return EnemyEntity(
                id = nextId++,
                type = type,
                zone = zone,
                x = x,
                y = GameConstants.groundElevationAt(x),
                facingRight = false,
                hp = hp,
                maxHp = hp
            )
        }

        return mutableListOf(
            // Z01 — Sepultura: lone Ash Wanderer to practice 3-hit combo, parry & dash
            spawn(EnemyType.E01_ASH_WANDERER, ZoneId.Z01, 18.5f),

            // Z02 — Rua dos Ferreiros: 2 E01, then 1 E01 + 1 E02
            spawn(EnemyType.E01_ASH_WANDERER, ZoneId.Z02, 27.5f),
            spawn(EnemyType.E01_ASH_WANDERER, ZoneId.Z02, 31.0f),
            spawn(EnemyType.E01_ASH_WANDERER, ZoneId.Z02, 39.0f),
            spawn(EnemyType.E02_PAPER_WATCHER, ZoneId.Z02, 43.2f),

            // Z03 — Moinho das Águas: 2 E02 + 1 E01 guarding the bridge & Registro R01
            spawn(EnemyType.E02_PAPER_WATCHER, ZoneId.Z03, 54.0f),
            spawn(EnemyType.E01_ASH_WANDERER, ZoneId.Z03, 60.5f),
            spawn(EnemyType.E02_PAPER_WATCHER, ZoneId.Z03, 66.0f),

            // Z04 — Santuário do Sino: Boss B01 Guardião de Cinzas
            spawn(EnemyType.B01_ASH_GUARDIAN, ZoneId.Z04, 89.5f)
        )
    }

    /** The enemy whose fight brings each reserve in, and the least of Difficulty.reinforcements that calls it. */
    private class Reserve(val id: Int, val leader: Int, val level: Int)

    // Leaders by the order they are created in above, from 100 on. Médio doubles the enemies of the street, Difícil trebles them
    private val RESERVES = listOf(
        100 to 1, 100 to 1, 100 to 2, 101 to 1, 101 to 2, 102 to 2, 103 to 1, 103 to 2,
        104 to 2, 105 to 1, 105 to 1, 105 to 2, 106 to 1, 106 to 2, 107 to 1, 107 to 2
    ).mapIndexed { k, (leader, level) -> Reserve(120 + k, leader, level) }

    /** In a room of the phase everybody brings company, as on the street: one more each in Médio, two in Difícil. */
    private fun reserves(engine: KageGameEngine): List<Reserve> {
        if (engine.phase == null) return RESERVES
        return engine.enemies.filter { it.reinforcement == 0 && !it.type.boss && it.leads }.flatMap { e -> listOf(Reserve(100_000 + e.id * 2, e.id, 1), Reserve(100_001 + e.id * 2, e.id, 2)) }
    }

    /** Those still to come in this mode. */
    fun waiting(mode: Difficulty, enemies: List<EnemyEntity>): Int = RESERVES.count { r -> r.level <= mode.reinforcements && isDue(r, enemies) }

    private fun isDue(r: Reserve, enemies: List<EnemyEntity>) =
        enemies.none { it.id == r.id } && enemies.any { it.id == r.leader && it.deathTimer < 6f }

    /**
     * Médio and Difícil close in: once the fight with a group begins, more of them rise from the ash on both sides of Kage,
     * one after the other, until there are as many around him as the mode allows. They get up slowly, so there is time to turn.
     */
    fun bringReserves(engine: KageGameEngine) {
        val mode = engine.difficulty
        if (mode.reinforcements == 0) return
        val kage = engine.player
        if (kage.action == KageAction.DEAD) return
        val foes = engine.enemies
        if (foes.count { it.behavior != EnemyBehavior.DEAD && it.type != EnemyType.B01_ASH_GUARDIAN && abs(it.x - kage.x) < 8f } >= mode.crowd) return
        if (foes.any { it.reinforcement > 0 && it.animTimer < 0.6f }) return
        for (r in reserves(engine)) {
            if (r.level > mode.reinforcements || !isDue(r, foes)) continue
            val leader = foes.first { it.id == r.leader }
            if (abs(leader.x - kage.x) > 7f || abs(leader.y - kage.y) > 2.5f) continue
            if (leader.behavior == EnemyBehavior.IDLE && leader.hp == leader.maxHp) continue
            // On the side where there are fewer
            val right = foes.count { it.behavior != EnemyBehavior.DEAD && abs(it.x - kage.x) < 8f && it.x >= kage.x }
            val left = foes.count { it.behavior != EnemyBehavior.DEAD && abs(it.x - kage.x) < 8f && it.x < kage.x }
            val side = if (right > left) -1f else if (left > right) 1f else if (leader.x >= kage.x) -1f else 1f
            // Never over a pit or inside a wall: as far as the ground goes on that side
            val x = engine.ground.walk(kage.x, kage.x + side * (2.9f + 0.35f * (r.id % 3)), kage.floorY)
            val hp = mode.lifeOf(baseLife(EnemyType.E01_ASH_WANDERER))
            riseFromAsh(engine, EnemyEntity(
                id = r.id, type = EnemyType.E01_ASH_WANDERER, zone = leader.zone, x = x, y = engine.ground.floor(x, kage.floorY + 0.3f), facingRight = kage.x > x, hp = hp, maxHp = hp, reinforcement = r.level
            ))
            return
        }
    }

    /** Comes up from the ground, slowly enough to be seen. */
    fun riseFromAsh(engine: KageGameEngine, e: EnemyEntity) {
        e.behavior = EnemyBehavior.HURT
        e.stateTimer = 0.62f
        e.downTimer = 0.40f
        e.attackCooldown = 0.15f
        if (e !in engine.enemies) engine.enemies.add(e)
        engine.fx.flash(FxFlash(FxSheet.EMBER_CRACK, e.x, e.y + 0.02f, 2.6f, 1.2f, behind = true))
        engine.fx.flash(FxFlash(FxSheet.EMBER_BURST, e.x, e.y + 0.5f, 2.4f, 0.30f))
        engine.fx.embers(e.x, e.y, 1.0f, 12)
        engine.fx.cue("cinza")
    }

    fun baseLife(type: EnemyType): Int = when (type) {
        EnemyType.E01_ASH_WANDERER -> GameConstants.E01_MAX_HP
        EnemyType.E02_PAPER_WATCHER -> GameConstants.E02_MAX_HP
        EnemyType.E03_COAL_BELLY -> GameConstants.E03_MAX_HP
        EnemyType.B01_ASH_GUARDIAN -> GameConstants.B01_MAX_HP
    }

    fun updateEnemies(
        dt: Float,
        engine: KageGameEngine,
        cameraHalfSpan: Float
    ) {
        val player = engine.player
        val enemies = engine.enemies

        // Combat director: count currently telegraphing/attacking regular enemies
        var activeAttackers = enemies.count {
            it.type != EnemyType.B01_ASH_GUARDIAN &&
                (it.behavior == EnemyBehavior.TELEGRAPH || it.behavior == EnemyBehavior.ATTACK)
        }

        if (engine.difficulty.surrounds) takeSides(enemies, player.x)

        for (e in enemies) {
            e.animTimer += dt
            if (e.behavior != e.sinceOf) {
                e.sinceOf = e.behavior
                e.since = 0f
            } else e.since += dt
            if (e.bossBreath > 0f) e.bossBreath -= dt
            if (e.hitFlashTimer > 0f) e.hitFlashTimer = (e.hitFlashTimer - dt).coerceAtLeast(0f)
            if (e.attackCooldown > 0f) e.attackCooldown = (e.attackCooldown - dt).coerceAtLeast(0f)

            if (e.flinch > 0f) e.flinch = (e.flinch - dt).coerceAtLeast(0f)
            if (e.floatTimer > 0f) e.floatTimer -= dt
            e.reactAge += dt
            if (e.downTimer > 0f) e.downTimer = (e.downTimer - dt).coerceAtLeast(0f)

            e.floorY = engine.ground.floor(e.x, e.y)

            if (e.behavior == EnemyBehavior.DEAD) {
                e.deathTimer += dt
                if (e.hop > 0f) {
                    e.hop = (e.hop - 14f * dt).coerceAtLeast(0f)
                    e.y = engine.ground.floor(e.x, e.y) + e.hop
                }
                if (e.type != EnemyType.B01_ASH_GUARDIAN) flyAway(e, dt, engine)
                continue
            }

            // Boss stays dormant until arena is triggered
            if (e.type == EnemyType.B01_ASH_GUARDIAN && !engine.bossArenaLocked) {
                e.facingRight = player.x > e.x
                e.y = engine.ground.floor(e.x, e.y)
                continue
            }

            val dx = player.x - e.x
            val dist = abs(dx)
            val onScreen = abs(e.x - engine.cameraX) <= (cameraHalfSpan - 0.6f) && (engine.phase == null || e.y - engine.cameraY in -1.6f..5.2f)

            // Handle hurt / stagger / airborne juggle recovery
            val groundY = engine.ground.floor(e.x, e.y)
            val isAirborne = e.type != EnemyType.B01_ASH_GUARDIAN && (e.y > groundY + 0.05f || e.vy > 0.1f)
            if (e.behavior == EnemyBehavior.HURT || e.behavior == EnemyBehavior.STAGGER || isAirborne) {
                e.stateTimer -= dt
                e.x = if (e.type.boss) (e.x + e.vx * dt).coerceIn(GameConstants.BOSS_ARENA_MIN_X + 1.0f, GameConstants.WORLD_MAX_X - 0.8f)
                else engine.ground.walk(e.x, e.x + e.vx * dt, e.y).coerceAtMost(engine.ground.maxX - 0.8f)
                e.vx *= (1f - (7f * dt).coerceAtMost(0.9f))
                if (isAirborne) {
                    e.vy -= (if (e.floatTimer > 0f) 7.0f else 28.0f) * dt
                    e.y += e.vy * dt
                    val newGround = engine.ground.floor(e.x, e.y)
                    if (e.y <= newGround) land(e, newGround, engine)
                } else {
                    // Struck in the middle of a leap, the Guardian drops
                    e.hop = (e.hop - 16f * dt).coerceAtLeast(0f)
                    e.y = engine.ground.floor(e.x, e.y) + e.hop
                }
                val standing = e.y <= engine.ground.floor(e.x, e.y) + 0.05f
                if (standing && e.downTimer <= 0f && e.behavior == EnemyBehavior.HURT && hadEnough(e, engine) && dist < 4.5f && onScreen) {
                    answer(e, dx, engine)
                } else if (e.stateTimer <= 0f && standing) {
                    e.behavior = EnemyBehavior.IDLE
                    e.vx = 0f
                    e.vy = 0f
                }
                continue
            }

            if (engine.shutOut(e)) {
                e.behavior = EnemyBehavior.IDLE
                e.y = engine.ground.floor(e.x, e.y)
                continue
            }

            if (engine.training?.holds(e, dt, player.x) == true) {
                e.y = engine.ground.floor(e.x, e.y)
                continue
            }

            when (e.type) {
                EnemyType.E01_ASH_WANDERER -> {
                    activeAttackers = updateE01(e, dt, dx, dist, onScreen, activeAttackers, engine)
                }
                EnemyType.E02_PAPER_WATCHER -> {
                    activeAttackers = updateE02(e, dt, dx, dist, onScreen, activeAttackers, engine)
                }
                EnemyType.E03_COAL_BELLY -> {
                    activeAttackers = updateE03(e, dt, dx, dist, onScreen, activeAttackers, engine)
                }
                EnemyType.B01_ASH_GUARDIAN -> {
                    updateB01(e, dt, dx, dist, engine)
                }
            }
            e.y = engine.ground.floor(e.x, e.y) + e.hop
        }
    }

    /** Strikes now, with the usual warning. */
    fun provoke(e: EnemyEntity, engine: KageGameEngine) {
        e.facingRight = engine.player.x >= e.x
        warn(e, engine)
    }

    private fun hadEnough(e: EnemyEntity, engine: KageGameEngine) = e.type != EnemyType.B01_ASH_GUARDIAN && e.cutsTaken >= engine.difficulty.patience && engine.training?.quiet != true

    /** Out of patience, it plants its feet and strikes through the combo. The warning is the same as always. */
    private fun answer(e: EnemyEntity, dx: Float, engine: KageGameEngine) {
        e.cutsTaken = 0
        e.facingRight = dx >= 0f
        e.vx = 0f
        e.vy = 0f
        warn(e, engine)
        e.answering = true
        e.warnTime = engine.difficulty.answerWarning(warningTime(e))
        e.stateTimer = e.warnTime
        engine.fx.emberSpray(e.x, e.y + 0.2f, 1f, 4)
        engine.fx.emberSpray(e.x, e.y + 0.2f, -1f, 4)
        engine.fx.cue("brasa")
    }

    /** With two or more around Kage, they never stay on the same side. */
    private fun takeSides(enemies: List<EnemyEntity>, kageX: Float) {
        var near = 0
        for (e in enemies) {
            if (e.type != EnemyType.E01_ASH_WANDERER || e.behavior == EnemyBehavior.DEAD || e.behavior == EnemyBehavior.IDLE || abs(e.x - kageX) > 7f) {
                e.side = 0
                continue
            }
            near++
            if (e.side == 0) {
                var right = 0
                for (o in enemies) if (o !== e) right += o.side
                e.side = if (right > 0) -1 else if (right < 0) 1 else if (e.x >= kageX) 1 else -1
            }
        }
        if (near == 1) for (e in enemies) if (e.side != 0) e.side = if (e.x >= kageX) 1 else -1
    }

    /** Hammered to the ground, an enemy bounces once, high enough for the next cut to catch it. */
    private fun land(e: EnemyEntity, ground: Float, engine: KageGameEngine) {
        e.y = ground
        if (e.slammed) {
            e.slammed = false
            e.vy = 8.0f
            e.stateTimer = e.stateTimer.coerceAtLeast(0.55f)
            engine.fx.flash(FxFlash(FxSheet.SLAM, e.x, ground, 3.0f, 0.28f))
            engine.fx.kick(0f, -0.9f)
            engine.fx.cue("pancada")
        } else {
            // A hard fall leaves it on the ground for a moment, and then it gets up
            if (e.vy < -6f) {
                e.downTimer = 0.34f
                e.stateTimer = e.stateTimer.coerceAtLeast(0.56f)
                engine.fx.flash(FxFlash(FxSheet.SLAM, e.x, ground, 1.7f, 0.22f, strength = 0.6f))
            }
            e.vy = 0f
            e.juggleHits = 0
        }
    }

    /** The body follows the blow that killed it, then settles as ash. */
    private fun flyAway(e: EnemyEntity, dt: Float, engine: KageGameEngine) {
        val ground = engine.ground.floor(e.x, e.y)
        if (e.y <= ground + 0.02f && e.vy <= 0f && e.vx == 0f) {
            e.y = ground
            return
        }
        e.x = engine.ground.walk(e.x, e.x + e.vx * dt, e.y)
        e.vy -= 28.0f * dt
        e.y += e.vy * dt
        val g = engine.ground.floor(e.x, e.y)
        if (e.y <= g) {
            e.y = g
            e.vy = if (e.vy < -9f) -e.vy * 0.35f else 0f
            e.vx *= 0.45f
            if (kotlin.math.abs(e.vx) < 0.4f) e.vx = 0f
            engine.fx.embers(e.x, g, 0.4f, 3)
        }
    }

    /** How long the warning of the coming attack lasts in all, before the chosen difficulty shortens it. */
    private fun warningTime(e: EnemyEntity): Float = when (e.type) {
        EnemyType.E01_ASH_WANDERER -> GameConstants.E01_TELEGRAPH
        EnemyType.E02_PAPER_WATCHER -> GameConstants.E02_TELEGRAPH
        EnemyType.E03_COAL_BELLY -> GameConstants.E03_TELEGRAPH
        EnemyType.B01_ASH_GUARDIAN -> e.bossAttackKind.warning
    }

    /** The weapon flares this long before the blow leaves: the moment to parry. */
    const val GLINT = 0.20f

    private const val PILLAR_WARNING = 0.72f       // the ground glows this long before a pillar bursts
    private const val PILLAR_WARNING_OFF = 0.73f   // and the pillar itself lasts this long

    private fun warn(e: EnemyEntity, engine: KageGameEngine) {
        e.behavior = EnemyBehavior.TELEGRAPH
        e.warnTime = engine.difficulty.warningOf(warningTime(e))
        e.stateTimer = e.warnTime
        e.hasDealtHit = false
        e.answering = false
    }

    private fun glint(e: EnemyEntity, dt: Float, engine: KageGameEngine) {
        if (e.stateTimer <= GLINT && e.stateTimer + dt > GLINT) engine.fx.cue("aviso")
    }

    /** The Guardian's fists on the ground: broken, glowing earth. Only a picture and a sound. */
    private fun poundGround(x: Float, engine: KageGameEngine, k: Float) {
        val g = engine.ground.floor(x, engine.player.y + 1f)
        engine.fx.flash(FxFlash(FxSheet.EMBER_CRACK, x, g + 0.02f, 4.4f * k, 1.6f, behind = true))
        engine.fx.flash(FxFlash(FxSheet.EMBER_SLAM, x, g, 4.6f * k, 0.34f, strength = 0.45f))   // the drawing brings its own fire
        engine.fx.embers(x, g, 0.6f, 9)
        engine.fx.emberSpray(x, g + 0.2f, 1f, 6)
        engine.fx.emberSpray(x, g + 0.2f, -1f, 6)
        engine.fx.cue("pancada")
        engine.fx.cue("coluna")
    }

    /** Kage stands, or jumps, on the same floor as this one. */
    private fun level(e: EnemyEntity, engine: KageGameEngine) = abs(engine.player.floorY - e.floorY) < 1.8f

    /**
     * Barrigudo de Carvão. It comes slowly and turns slowly, and brings both fists down with all its weight.
     * Its belly is iron; whoever goes past it finds the back, and after the blow it needs a while to straighten up.
     */
    private fun updateE03(e: EnemyEntity, dt: Float, dx: Float, dist: Float, onScreen: Boolean, activeAttackers: Int, engine: KageGameEngine): Int {
        var attackers = activeAttackers
        val mode = engine.difficulty
        val behind = (dx >= 0f) != e.facingRight && dist > 0.35f
        if (behind && (e.behavior == EnemyBehavior.APPROACH || e.behavior == EnemyBehavior.IDLE)) {
            e.far += dt
            if (e.far > mode.pause(GameConstants.E03_TURN).coerceAtLeast(0.3f)) {
                e.far = 0f
                e.facingRight = dx >= 0f
            }
        } else e.far = 0f
        val dir = if (e.facingRight) 1f else -1f
        when (e.behavior) {
            EnemyBehavior.IDLE -> if ((dist < 9.5f && onScreen) || e.hunts) e.behavior = EnemyBehavior.APPROACH
            EnemyBehavior.APPROACH -> {
                if (dist > 13f && !e.hunts) e.behavior = EnemyBehavior.IDLE
                else if (!behind && dist <= 2.35f && e.attackCooldown <= 0f && attackers < mode.attackersAtOnce && onScreen && level(e, engine)) {
                    warn(e, engine)
                    attackers++
                } else if (!behind && dist > 1.7f) {
                    val before = e.x
                    e.x = engine.ground.walk(e.x, e.x + dir * mode.speed(GameConstants.E03_SPEED) * dt, e.y)
                    if ((e.x / 0.95f).toInt() != (before / 0.95f).toInt() && onScreen) engine.fx.cue("passo")
                }
            }
            EnemyBehavior.TELEGRAPH -> {
                e.stateTimer -= dt
                glint(e, dt, engine)
                if (e.stateTimer <= 0f) {
                    e.behavior = EnemyBehavior.ATTACK
                    e.stateTimer = GameConstants.E03_ATTACK_DUR
                    e.hasDealtHit = false
                    engine.fx.cue("garra")
                }
            }
            EnemyBehavior.ATTACK -> {
                e.stateTimer -= dt
                e.x = engine.ground.walk(e.x, e.x + dir * 2.2f * dt, e.y)
                if (!e.hasDealtHit && e.stateTimer <= GameConstants.E03_ATTACK_DUR * 0.62f) {
                    e.hasDealtHit = true
                    val at = e.x + dir * 1.45f
                    engine.addCameraShake(0.20f)
                    poundGround(at, engine, 0.62f)
                    if (abs(engine.player.x - at) <= 1.35f && engine.player.y - e.y in -0.8f..1.1f)
                        engine.applyDamageToPlayer(mode.damage(GameConstants.E03_DAMAGE), e, dir, parryable = true)
                }
                if (e.stateTimer <= 0f && e.behavior == EnemyBehavior.ATTACK) {
                    e.behavior = EnemyBehavior.RECOVER
                    e.answering = false
                    e.cutsTaken = 0
                    e.stateTimer = mode.opening(GameConstants.E03_RECOVER)
                    e.attackCooldown = e.stateTimer + mode.pause(0.7f)
                }
            }
            EnemyBehavior.RECOVER -> {
                e.stateTimer -= dt
                if (e.stateTimer <= 0f) e.behavior = EnemyBehavior.APPROACH
            }
            else -> Unit
        }
        return attackers
    }

    private fun updateE01(
        e: EnemyEntity,
        dt: Float,
        dx: Float,
        dist: Float,
        onScreen: Boolean,
        activeAttackers: Int,
        engine: KageGameEngine
    ): Int {
        var attackers = activeAttackers
        val mode = engine.difficulty
        when (e.behavior) {
            EnemyBehavior.IDLE -> {
                if ((dist < 11.5f && onScreen) || e.hunts) {
                    e.behavior = EnemyBehavior.APPROACH
                }
            }
            EnemyBehavior.APPROACH -> {
                e.facingRight = dx >= 0f
                if (dist > 14f && !e.hunts) {
                    e.behavior = EnemyBehavior.IDLE
                } else if (e.side != 0 && dist < 7f && (if (dx >= 0f) -1 else 1) != e.side) {
                    // Goes past Kage to the other side, quick and low
                    e.facingRight = e.side > 0
                    e.x = engine.ground.walk(e.x, e.x + e.side * mode.speed(GameConstants.E01_SPEED) * 1.75f * dt, e.y)
                    if (e.x <= engine.ground.minX + 0.5f || e.x >= engine.ground.maxX - 1f) e.side = -e.side
                } else if (dist <= 1.95f && e.attackCooldown <= 0f && attackers < mode.attackersAtOnce && onScreen && level(e, engine)) {
                    warn(e, engine)
                    attackers++
                } else if (dist > 1.55f) {
                    val dir = if (dx >= 0f) 1f else -1f
                    e.x = engine.ground.walk(e.x, e.x + dir * mode.speed(GameConstants.E01_SPEED) * dt, e.y)
                }
            }
            EnemyBehavior.TELEGRAPH -> {
                e.stateTimer -= dt
                glint(e, dt, engine)
                if (e.stateTimer <= 0f) {
                    e.behavior = EnemyBehavior.ATTACK
                    e.stateTimer = GameConstants.E01_ATTACK_DUR
                    e.hasDealtHit = false
                    engine.fx.swing(FxSwing(e.x, e.y + 1.05f, 0.30f, e.facingRight, 116f, -44f, 1.52f, 0.95f, 1f, 0f, 0.30f, sweep = 0.075f, ash = true))
                    engine.fx.emberSpray(e.x + (if (e.facingRight) 1.2f else -1.2f), e.y + 0.8f, if (e.facingRight) 1f else -1f, 5)
                    engine.fx.cue("golpe_errante")
                }
            }
            EnemyBehavior.ATTACK -> {
                e.stateTimer -= dt
                val lungeDir = if (e.facingRight) 1f else -1f
                e.x = engine.ground.walk(e.x, e.x + lungeDir * 2.8f * dt, e.y)

                if (!e.hasDealtHit && e.stateTimer <= GameConstants.E01_ATTACK_DUR * 0.72f) {
                    val strikeX = e.x + lungeDir * 1.15f
                    if (abs(engine.player.x - strikeX) <= 1.25f && abs(engine.player.y - e.y) <= 1.35f) {
                        e.hasDealtHit = true
                        engine.applyDamageToPlayer(
                            damage = mode.damage(GameConstants.E01_DAMAGE),
                            attacker = e,
                            knockDir = lungeDir,
                            parryable = true
                        )
                    }
                }
                if (e.stateTimer <= 0f) {
                    e.behavior = EnemyBehavior.RECOVER
                    e.answering = false
                    e.cutsTaken = 0
                    e.stateTimer = mode.pause(GameConstants.E01_RECOVER)
                    e.attackCooldown = mode.pause(0.85f)
                }
            }
            EnemyBehavior.RECOVER -> {
                e.stateTimer -= dt
                if (e.stateTimer <= 0f) {
                    e.behavior = EnemyBehavior.APPROACH
                }
            }
            else -> Unit
        }
        return attackers
    }

    private fun updateE02(
        e: EnemyEntity,
        dt: Float,
        dx: Float,
        dist: Float,
        onScreen: Boolean,
        activeAttackers: Int,
        engine: KageGameEngine
    ): Int {
        var attackers = activeAttackers
        val mode = engine.difficulty
        when (e.behavior) {
            EnemyBehavior.IDLE -> {
                if ((dist < 13.5f && onScreen) || e.hunts) {
                    e.behavior = EnemyBehavior.APPROACH
                }
            }
            EnemyBehavior.APPROACH -> {
                e.facingRight = dx >= 0f
                if (!onScreen) {
                    if (e.hunts) e.x = engine.ground.walk(e.x, e.x + (if (dx >= 0f) 1f else -1f) * mode.speed(GameConstants.E02_SPEED) * dt, e.y)
                    // Never shoot off-screen (KAGE_01/03 rule)
                    return attackers
                }
                if (dist < 3.4f && e.attackCooldown > 0.2f) {
                    // Step back slightly to keep archer spacing
                    val awayDir = if (dx >= 0f) -1f else 1f
                    e.x = engine.ground.walk(e.x, e.x + awayDir * mode.speed(GameConstants.E02_SPEED) * dt, e.y)
                } else if (dist > 9.5f) {
                    val dir = if (dx >= 0f) 1f else -1f
                    e.x = engine.ground.walk(e.x, e.x + dir * mode.speed(GameConstants.E02_SPEED) * dt, e.y)
                } else if (e.attackCooldown <= 0f && attackers < mode.attackersAtOnce) {
                    warn(e, engine)
                    attackers++
                }
            }
            EnemyBehavior.TELEGRAPH -> {
                e.facingRight = dx >= 0f
                e.stateTimer -= dt
                glint(e, dt, engine)
                if (e.stateTimer <= 0f) {
                    e.behavior = EnemyBehavior.ATTACK
                    e.stateTimer = 0.28f
                    val dir = if (e.facingRight) 1f else -1f
                    engine.fx.flash(FxFlash(FxSheet.EMBER_BURST, e.x + dir * 0.95f, e.y + 1.14f, 1.1f, 0.16f, e.facingRight))
                    engine.fx.emberSpray(e.x + dir * 0.9f, e.y + 1.14f, dir, 4)
                    engine.fx.cue("flecha")
                    // On the street everybody is at the same height; from a roof the arrow comes down to Kage
                    val speed = mode.speed(GameConstants.E02_ARROW_SPEED)
                    val drop = (engine.player.y + 0.85f) - (e.y + 1.12f)
                    val slope = if (engine.phase == null || abs(drop) < 0.9f) 0f else (drop / dist.coerceAtLeast(1.5f)).coerceIn(-1.1f, 0.9f)
                    engine.spawnProjectile(
                        kind = ProjectileKind.E02_ARROW,
                        x = e.x + dir * 0.9f,
                        y = e.y + 1.12f,
                        vx = dir * speed / kotlin.math.sqrt(1f + slope * slope),
                        vy = slope * speed / kotlin.math.sqrt(1f + slope * slope),
                        damage = mode.damage(GameConstants.E02_DAMAGE),
                        fromPlayer = false,
                        life = 1.6f,
                        radius = 0.42f
                    )
                }
            }
            EnemyBehavior.ATTACK -> {
                e.stateTimer -= dt
                if (e.stateTimer <= 0f) {
                    e.behavior = EnemyBehavior.RECOVER
                    e.answering = false
                    e.cutsTaken = 0
                    e.stateTimer = mode.pause(GameConstants.E02_RECOVER)
                    e.attackCooldown = mode.pause(1.25f)
                }
            }
            EnemyBehavior.RECOVER -> {
                e.stateTimer -= dt
                if (e.stateTimer <= 0f) {
                    e.behavior = EnemyBehavior.APPROACH
                }
            }
            else -> Unit
        }
        return attackers
    }

    // What it does in turn, near Kage and when he keeps away
    private val NEAR_1 = arrayOf(BossAttackKind.SLAM, BossAttackKind.SWIPE, BossAttackKind.BELL, BossAttackKind.SLAM, BossAttackKind.LEAP, BossAttackKind.SWIPE)
    private val FAR_1 = arrayOf(BossAttackKind.ROCK, BossAttackKind.LEAP, BossAttackKind.BELL)
    private val NEAR_2 = arrayOf(BossAttackKind.CHARGE, BossAttackKind.DOUBLE, BossAttackKind.EMBERS, BossAttackKind.DOUBLE)
    private val FAR_2 = arrayOf(BossAttackKind.CHARGE, BossAttackKind.EMBERS, BossAttackKind.EMBERS, BossAttackKind.CHARGE)

    private const val LEAP_LEAVES = 0.12f
    private const val LEAP_HEIGHT = 1.75f
    private const val CHARGE_SPEED = 10.5f
    const val ROCK_GRAVITY = 13f
    private const val ROCK_CHOSEN = 0.30f                      // of the warning that is left
    private const val ROCK_NEAREST = 1.6f

    private fun updateB01(e: EnemyEntity, dt: Float, dx: Float, dist: Float, engine: KageGameEngine) {
        val mode = engine.difficulty
        val minX = GameConstants.BOSS_ARENA_MIN_X + 1.2f
        val maxX = GameConstants.BOSS_ARENA_MAX_X - 1.2f
        // Half its life gone, the bell bursts. A leap comes down first
        if (e.bossPhase == 1 && e.hp <= e.maxHp / 2 && e.hop <= 0f) {
            e.bossPhase = 2
            e.behavior = EnemyBehavior.RECOVER
            e.turning = GameConstants.B01_TURNING
            e.stateTimer = e.turning
            e.attackCooldown = e.turning + 0.4f
            e.bossComboCounter = 0
            e.bossChainLeft = 0
            engine.triggerBossPhase2Effects(e)
            return
        }
        if (e.turning > 0f) {
            val before = e.turning
            e.turning -= dt
            val burst = GameConstants.B01_TURNING - 0.55f
            if (before > burst && e.turning <= burst) burstBell(e, engine)
        }

        when (e.behavior) {
            EnemyBehavior.IDLE -> {
                e.facingRight = dx >= 0f
                e.behavior = EnemyBehavior.APPROACH
            }
            EnemyBehavior.APPROACH -> {
                e.facingRight = dx >= 0f
                e.far = if (dist > 4.6f) e.far + dt else 0f
                val near = dist <= (if (e.bossPhase == 2) 3.2f else 2.85f)
                if (e.attackCooldown <= 0f && (near || e.far > 0.55f)) {
                    val list = if (e.bossPhase == 1) (if (near) NEAR_1 else FAR_1) else if (near) NEAR_2 else FAR_2
                    e.bossAttackKind = list[e.bossComboCounter++ % list.size]     // a parried blow is not tried again right away
                    e.far = 0f
                    e.bossChainLeft = if (links(e.bossAttackKind)) mode.bossChain - 1 else 0
                    warn(e, engine)
                } else if (dist > 2.1f) {
                    val speed = mode.speed(if (e.bossPhase == 2) GameConstants.B01_SPEED * 1.18f else GameConstants.B01_SPEED)
                    e.x = (e.x + sign(dx) * speed * dt).coerceIn(minX, maxX)
                }
            }
            EnemyBehavior.TELEGRAPH -> {
                e.stateTimer -= dt
                // Bent over the rock it still turns to Kage; with the rock over its head it has chosen its side
                if (e.bossAttackKind == BossAttackKind.ROCK && e.stateTimer > e.warnTime * ROCK_CHOSEN && abs(dx) > 0.4f) e.facingRight = dx >= 0f
                glint(e, dt, engine)
                if (e.bossAttackKind == BossAttackKind.ROCK && e.stateTimer + dt > e.warnTime * 0.55f && e.stateTimer <= e.warnTime * 0.55f) {
                    // The rock comes off the ground
                    val at = e.x + (if (e.facingRight) 1f else -1f) * 0.8f
                    engine.fx.emberSpray(at, e.y + 0.2f, if (e.facingRight) 1f else -1f, 5)
                    engine.fx.cue("pedra")
                }
                if (e.stateTimer <= 0f) startBlow(e, dt, minX, maxX, engine)
            }
            EnemyBehavior.ATTACK -> {
                val was = e.bossAttackKind.blow - e.stateTimer
                e.stateTimer -= dt
                val t = e.bossAttackKind.blow - e.stateTimer
                val dir = if (e.facingRight) 1f else -1f
                when (e.bossAttackKind) {
                    BossAttackKind.LEAP -> leap(e, t, engine)
                    BossAttackKind.CHARGE -> charge(e, dt, dir, dx, minX, maxX, engine)
                    else -> Unit
                }
                // A parry or the end of the yard may have stopped it
                if (e.behavior != EnemyBehavior.ATTACK) {
                    e.hop = 0f
                    return
                }
                val lands = e.bossAttackKind.lands
                if (was < lands && t >= lands) {
                    landBlow(e, dir, minX, maxX, engine)
                    if (e.behavior != EnemyBehavior.ATTACK) {
                        e.hop = 0f
                        return
                    }
                }
                if (e.stateTimer <= 0f) endBlow(e, dx, engine)
            }
            EnemyBehavior.RECOVER -> {
                e.stateTimer -= dt
                if (e.stateTimer <= 0f) e.behavior = EnemyBehavior.APPROACH
            }
            else -> Unit
        }
    }

    /** The blows that the harder modes tie one to another. */
    private fun links(kind: BossAttackKind) = kind == BossAttackKind.SLAM || kind == BossAttackKind.SWIPE || kind == BossAttackKind.CHARGE

    private fun startBlow(e: EnemyEntity, dt: Float, minX: Float, maxX: Float, engine: KageGameEngine) {
        val dir = if (e.facingRight) 1f else -1f
        e.behavior = EnemyBehavior.ATTACK
        e.stateTimer = e.bossAttackKind.blow
        e.hasDealtHit = false
        when (e.bossAttackKind) {
            BossAttackKind.SWIPE -> {
                // Three claws tearing the air
                for (i in 0..2) engine.fx.swing(
                    FxSwing(e.x, e.y + 1.75f - i * 0.12f, 0.35f, e.facingRight, 128f - i * 7f, -34f - i * 7f, 2.95f - i * 0.38f, 0.62f, 0.72f, 0f, 0.38f, sweep = 0.10f, delay = i * 0.012f, ash = true)
                )
                engine.fx.cue("garra")
            }
            BossAttackKind.LEAP -> {
                e.fromX = e.x
                e.aimX = engine.player.x.coerceIn(maxOf(minX, e.x - 7.5f), minOf(maxX, e.x + 7.5f))
                if (abs(e.aimX - e.x) > 0.4f) e.facingRight = e.aimX > e.x       // it never jumps backwards
                // The ground burns where it is going to come down
                val g = engine.ground.floor(e.aimX, e.y)
                engine.fx.flash(FxFlash(FxSheet.EMBER_CRACK, e.aimX, g + 0.02f, 4.2f, 0.95f, behind = true))
                engine.fx.flash(FxFlash(FxSheet.SLAM, e.x, e.y, 3.0f, 0.30f, strength = 0.6f))
                engine.fx.cue("garra")
            }
            BossAttackKind.CHARGE -> {
                engine.fx.emberSpray(e.x, e.y + 0.3f, -dir, 8)
                engine.fx.cue("garra")
            }
            else -> Unit
        }
    }

    /** Up from the ground and down on the spot it aimed at. */
    private fun leap(e: EnemyEntity, t: Float, engine: KageGameEngine) {
        val lands = BossAttackKind.LEAP.lands
        val s = ((t - LEAP_LEAVES) / (lands - LEAP_LEAVES)).coerceIn(0f, 1f)
        e.x = e.fromX + (e.aimX - e.fromX) * s * s * (3f - 2f * s)
        e.hop = LEAP_HEIGHT * 4f * s * (1f - s)
        if (s >= 1f) e.hop = 0f
    }

    /** Runs straight through, once past Kage a few steps more, and is dazed by the pillars of the yard. */
    private fun charge(e: EnemyEntity, dt: Float, dir: Float, dx: Float, minX: Float, maxX: Float, engine: KageGameEngine) {
        val speed = CHARGE_SPEED * (0.75f + 0.25f * engine.difficulty.speed(1f)) * (e.since * 6f).coerceIn(0.25f, 1f)
        val before = e.x
        e.x = (e.x + dir * speed * dt).coerceIn(minX, maxX)
        // Its feet shake the yard every couple of steps
        if ((e.x / 1.9f).toInt() != (before / 1.9f).toInt()) {
            engine.fx.flash(FxFlash(FxSheet.EMBER_SLAM, e.x, e.y, 1.9f, 0.24f, strength = 0.7f))
            engine.fx.cue("passo")
            engine.addCameraShake(0.05f)
        }
        val p = engine.player
        if (!e.hasDealtHit && abs(p.x - (e.x + dir * 0.6f)) <= 1.25f && p.y - e.y <= 1.9f) {
            e.hasDealtHit = true
            engine.applyDamageToPlayer(engine.difficulty.bossDamage(GameConstants.B01_CHARGE_DAMAGE), e, dir, parryable = true)
            if (e.behavior != EnemyBehavior.ATTACK) return
        }
        if (e.x <= minX || e.x >= maxX) {
            engine.addCameraShake(0.30f)
            engine.fx.flash(FxFlash(FxSheet.EMBER_BURST, e.x + dir * 0.9f, e.y + 1.2f, 3.4f, 0.28f))
            engine.fx.emberSpray(e.x + dir * 0.9f, e.y + 1.4f, -dir, 10)
            engine.fx.cue("pancada")
            openCore(e, engine)
        } else if (dx * dir < -2.6f) e.stateTimer = minOf(e.stateTimer, dt)
    }

    private fun landBlow(e: EnemyEntity, dir: Float, minX: Float, maxX: Float, engine: KageGameEngine) {
        val mode = engine.difficulty
        val p = engine.player
        e.hasDealtHit = e.bossAttackKind != BossAttackKind.CHARGE
        fun strikes(ahead: Float, reach: Float, tall: Float, damage: Int) {
            if (abs(p.x - (e.x + dir * ahead)) <= reach && abs(p.y - e.y) <= tall) {
                engine.applyDamageToPlayer(mode.bossDamage(damage), e, if (ahead == 0f) (if (p.x >= e.x) 1f else -1f) else dir, parryable = true)
            }
        }
        fun wave(side: Float, speed: Float) = engine.spawnProjectile(
            kind = ProjectileKind.B01_SHOCKWAVE, x = e.x + side * 1.4f, y = e.y + 0.35f, vx = side * speed,
            damage = mode.bossDamage(GameConstants.B01_WAVE_DAMAGE), fromPlayer = false, life = 1.65f, radius = 0.58f
        )
        when (e.bossAttackKind) {
            BossAttackKind.SLAM -> {
                engine.addCameraShake(0.28f)
                poundGround(e.x + dir * 0.95f, engine, 0.9f)
                strikes(1.35f, 1.95f, 1.4f, GameConstants.B01_SLAM_DAMAGE)
                wave(dir, 8.2f)
            }
            BossAttackKind.SWIPE -> {
                e.x = (e.x + dir * 0.9f).coerceIn(minX, maxX)
                engine.fx.emberSpray(e.x + dir * 1.6f, e.y + 1.3f, dir, 10)
                strikes(1.6f, 2.0f, 1.55f, GameConstants.B01_SWIPE_DAMAGE)
            }
            BossAttackKind.LEAP -> {
                e.hop = 0f
                e.y = engine.ground.floor(e.x, e.y)
                engine.addCameraShake(0.38f)
                poundGround(e.x + dir * 0.5f, engine, 1.15f)
                strikes(0f, 2.1f, 1.3f, GameConstants.B01_LEAP_DAMAGE)
                wave(1f, 6.6f)
                wave(-1f, 6.6f)
            }
            BossAttackKind.BELL -> engine.spawnProjectile(
                kind = ProjectileKind.B01_BELL_RING, x = e.x + dir * 0.75f, y = e.y + 2.0f, vx = dir * mode.speed(6.2f),
                damage = mode.bossDamage(GameConstants.B01_RING_DAMAGE), fromPlayer = false, life = 1.5f, radius = 0.30f
            )
            BossAttackKind.ROCK -> {
                val x = e.x + dir * 1.7f
                val y = e.y + 2.9f
                // Always to the side it throws to: whoever got past it, or is right under its arms, sees the rock go away
                val reach = ((p.x - x) * dir).coerceAtLeast(ROCK_NEAREST)
                val flight = (0.42f + reach * 0.055f).coerceIn(0.45f, 1.0f)
                val goal = engine.ground.floor(x + dir * reach, e.y) + 0.7f
                engine.spawnProjectile(
                    kind = ProjectileKind.B01_ROCK, x = x, y = y, vx = dir * reach / flight, vy = (goal - y) / flight + 0.5f * ROCK_GRAVITY * flight,
                    damage = mode.bossDamage(GameConstants.B01_ROCK_DAMAGE), fromPlayer = false, life = 2.5f, radius = 0.42f
                )
                engine.fx.cue("garra")
            }
            BossAttackKind.DOUBLE -> {
                engine.addCameraShake(0.36f)
                poundGround(e.x + dir * 0.9f, engine, 1.2f)
                strikes(1.2f, 2.0f, 1.4f, GameConstants.B01_SLAM_DAMAGE)
                // Lines of ash open slowly across the yard
                val startX = (p.x - 2.6f).coerceIn(minX + 0.8f, maxX - 5.5f)
                for (i in 0..(if (mode.surrounds) 4 else 2)) {
                    val px = (startX + (if (i > 2) 2 - i else i) * 2.7f).coerceIn(minX + 0.5f, maxX - 0.5f)
                    engine.spawnProjectile(
                        kind = ProjectileKind.B01_ASH_PILLAR, x = px, y = engine.ground.floor(px, e.y), vx = 0f,
                        damage = mode.bossDamage(GameConstants.B01_ASH_LINE_DAMAGE), fromPlayer = false,
                        life = PILLAR_WARNING_OFF + mode.warningOf(PILLAR_WARNING), radius = 0.85f, warn = mode.warningOf(PILLAR_WARNING)
                    )
                }
            }
            BossAttackKind.EMBERS -> {
                engine.addCameraShake(0.18f)
                engine.fx.flash(FxFlash(FxSheet.EMBER_BURST, e.x + dir * 0.35f, e.y + 2.5f, 4.0f, 0.32f))
                engine.fx.embers(e.x, e.y + 2f, 2.0f, 16)
                engine.fx.cue("coluna")
                // One where Kage is, the others spread to both sides, one after the other
                val n = 6 + 2 * mode.ordinal
                for (i in 0 until n) {
                    val step = ((i + 1) / 2) * 1.55f * (if (i % 2 == 0) 1f else -1f)
                    val x = (p.x + step).coerceIn(minX - 0.6f, maxX + 0.6f)
                    val wait = mode.warningOf(0.80f) + ((i * 5) % n) * 0.12f
                    engine.spawnProjectile(
                        kind = ProjectileKind.B01_EMBER, x = x, y = engine.ground.floor(x, e.y), vx = 0f,
                        damage = mode.bossDamage(GameConstants.B01_EMBER_DAMAGE), fromPlayer = false, life = wait + 0.40f, radius = 0.50f, warn = wait
                    )
                }
            }
            BossAttackKind.CHARGE -> Unit
        }
        if (e.bossAttackKind == BossAttackKind.BELL) {
            engine.addCameraShake(0.10f)
            engine.fx.cue("sino")
        }
    }

    private fun endBlow(e: EnemyEntity, dx: Float, engine: KageGameEngine) {
        val mode = engine.difficulty
        e.hop = 0f
        if (e.bossChainLeft > 0) {
            // Links another blow to this one, turning to where Kage went
            e.bossChainLeft--
            e.facingRight = dx >= 0f
            e.bossAttackKind = when (e.bossAttackKind) {
                BossAttackKind.CHARGE -> BossAttackKind.DOUBLE
                BossAttackKind.SWIPE -> BossAttackKind.SLAM
                else -> BossAttackKind.SWIPE
            }
            warn(e, engine)
            return
        }
        // The double blow always leaves its core open, and in the first stage every second attack (KAGE_01: the moment to strike back)
        if (e.bossAttackKind == BossAttackKind.DOUBLE || (e.bossPhase == 1 && e.bossComboCounter % 2 == 0)) openCore(e, engine)
        else {
            e.behavior = EnemyBehavior.RECOVER
            e.stateTimer = mode.pause(if (e.bossPhase == 2) 0.55f else 0.72f).coerceAtLeast(0.25f)
            e.attackCooldown = mode.pause(if (e.bossPhase == 2) 0.65f else 0.85f)
        }
    }

    private fun openCore(e: EnemyEntity, engine: KageGameEngine) {
        val mode = engine.difficulty
        e.behavior = EnemyBehavior.STAGGER
        e.stateTimer = mode.opening(GameConstants.B01_STAGGER_DURATION)
        e.attackCooldown = mode.pause(1.1f)
        engine.spawnVfx(VfxKind.FLOAT_TEXT, e.x, e.y + 3.2f, true, 0.95f, text = "NÚCLEO EXPOSTO!", colorArgb = 0xFFEDB965L)
    }

    /** The bell bursts on its chest: light and noise, no harm. */
    private fun burstBell(e: EnemyEntity, engine: KageGameEngine) {
        val dir = if (e.facingRight) 1f else -1f
        val x = e.x + dir * 0.35f
        engine.addCameraShake(0.38f)
        engine.fx.flash(FxFlash(FxSheet.EMBER_BURST, x, e.y + 2.6f, 5.2f, 0.36f))
        engine.fx.flash(FxFlash(FxSheet.EMBER_CRACK, e.x, e.y + 0.02f, 5.2f, 1.6f, behind = true))
        engine.fx.embers(e.x, e.y + 0.6f, 3.0f, 26)
        engine.fx.emberSpray(x, e.y + 2.6f, 1f, 10)
        engine.fx.emberSpray(x, e.y + 2.6f, -1f, 10)
        engine.fx.kick(0f, -1.4f)
        engine.fx.cue("sino")
        engine.fx.cue("coluna")
        engine.spawnVfx(VfxKind.SHOCK_RING, e.x, e.y + 2.2f, true, 0.60f, colorArgb = 0xFFFF9A3CL)
    }
}
