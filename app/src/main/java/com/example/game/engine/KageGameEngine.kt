package com.example.game.engine

import com.example.game.model.*
import kotlin.math.abs
import kotlin.math.sign

/**
 * Core real-time 2D action simulation for KAGE — O Último Trovão (F01 Prototype).
 * Runs at display refresh rate via Compose withFrameNanos, measures real FPS,
 * and implements exact KAGE_03 Section 2 movement, combo, dash, parry, and boss rules.
 */
class KageGameEngine {

    val player = PlayerState()
    val input = InputState()
    val enemies = mutableListOf<EnemyEntity>()
    val projectiles = mutableListOf<ProjectileEntity>()
    val vfxList = mutableListOf<VfxEvent>()
    val fx = CombatFx()

    // Brief slow motion after the last enemy falls to a strong cut
    private var slowScale = 1f
    private var slowTimer = 0f
    private var victoryTimer = 0f
    /** The last blow has landed and the Guardian is coming apart. */
    val won: Boolean get() = victoryTimer > 0f

    var screenMode: ScreenMode = ScreenMode.TITLE
    var cameraX: Float = 6.0f
    /** Height of the picture over the street. The street itself never leaves 0. */
    var cameraY: Float = 0f
    var cameraShake: Float = 0f
    var hitstopTimer: Float = 0f
    var worldTime: Float = 0f
    var currentZone: ZoneId = ZoneId.Z01

    var bossArenaLocked: Boolean = false
    var checkpointReached: Boolean = false
    var checkpointLitAt = -99f           // when its lantern caught fire, for the picture
        private set
    var r01Collected: Boolean = false
    var highBrightness: Boolean = false
    var difficulty: Difficulty = Difficulty.EASY
        private set

    /** The arena, while it is open. Without it nothing here differs from the stage. */
    var training: Training? = null
        private set

    /** The phase, while it is being played: rooms, saving and scenes. The arena and the plain street do without. */
    var phase: Phase? = null
        private set
    var ground: Ground = Ground.STREET
        private set
    var scene: ScenePlayer? = null
        private set
    val talking: Boolean get() = dialogueBanner != null

    /** The normal Kage carries no lightning until the Guardian falls; then he has the wave. */
    val power: KagePower get() = if (style.power == KagePower.NONE && phase?.hasPower == true) KagePower.WAVE else style.power

    /** Which Kage is fighting: his strength, his pace and what the lightning button does. */
    var style: KageStyle = KageStyle.NORMAL
        set(value) {
            field = value
            fx.charge = value.charge
        }

    private var dialogueBanner: DialogueBanner? = null
    private var statusToast: String? = null
    private var statusToastTimer: Float = 0f
    private var nextProjectileId: Int = 1

    // Triggered narrative beats so they play once per run
    private var playedZ01Beat = false
    private var playedZ02Beat = false
    private var playedZ03Beat = false
    private var playedBossBeat = false

    // Real measured FPS telemetry
    private var fpsAccumSec: Float = 0f
    private var fpsFrameCount: Int = 0
    var measuredFps: Int = 60
        private set

    // Camera viewport width in world units (dynamically updated from canvas aspect ratio)
    var viewportWorldWidth: Float = 16.0f
    private var lastGhostX = 0f

    init {
        resetStage(ZoneId.Z01, keepTitle = true)
    }

    fun resetStage(startZone: ZoneId = ZoneId.Z01, keepTitle: Boolean = false) {
        training = null
        phase = null
        scene = null
        ground = Ground.STREET
        cameraY = 0f
        enemies.clear()
        enemies.addAll(EnemyDirector.createF01Encounters(difficulty))
        projectiles.clear()
        vfxList.clear()
        clearCombatFeel()

        val spawnX = startZone.startX
        resetPlayerAt(spawnX)
        currentZone = startZone
        cameraX = (spawnX + 3.0f).coerceIn(viewportWorldWidth * 0.5f, GameConstants.WORLD_MAX_X - viewportWorldWidth * 0.5f)
        bossArenaLocked = false
        checkpointReached = startZone == ZoneId.Z04
        checkpointLitAt = -99f
        r01Collected = false
        hitstopTimer = 0f
        cameraShake = 0f

        playedZ01Beat = startZone.index > 0
        playedZ02Beat = startZone.index > 1
        playedZ03Beat = startZone.index > 2
        playedBossBeat = false
        bossSeenAt = -100f

        // If starting directly at a later zone, mark earlier zone enemies defeated for clean flow
        for (e in enemies) {
            if (e.zone.index < startZone.index) {
                e.hp = 0
                e.behavior = EnemyBehavior.DEAD
                e.deathTimer = 10f
            }
        }

        screenMode = if (keepTitle) ScreenMode.TITLE else ScreenMode.PLAYING
        if (!keepTitle) {
            if (difficulty != Difficulty.EASY) showToast("MODO ${difficulty.title}", 3f)
            when (startZone) {
                ZoneId.Z01 -> {
                    playedZ01Beat = true
                    showDialogue("Nami", "“Você voltou. O mundo não.” — Siga para leste e encontre Mei.", 5.5f)
                }
                ZoneId.Z02 -> {
                    playedZ02Beat = true
                    showDialogue("Taro", "“A ponte caiu. A ferreira ainda está viva.”", 4.5f)
                }
                ZoneId.Z03 -> {
                    playedZ03Beat = true
                    showDialogue("Kage", "O moinho das águas... o registro da evacuação deve estar por aqui.", 4.5f)
                }
                ZoneId.Z04 -> {
                    showToast("CHECKPOINT ATIVADO", 3.5f)
                }
            }
        }
    }

    // ---------------------------------------------------------------- the phase

    /** From the start, or from where it was saved. */
    fun startPhase(level: Level, keeper: SaveKeeper, saved: SavedGame? = null, from: String? = null) {
        resetStage(ZoneId.Z01, keepTitle = false)
        saved?.let { chooseDifficulty(it.difficulty) }
        dialogueBanner = null
        val p = Phase(level, keeper)
        phase = p
        if (from != null) p.jumpTo(this, from) else p.begin(this, saved)
    }

    /** Kage arrives in a room. */
    internal fun settle(phase: Phase, x: Float, y: Float, whole: Boolean) {
        ground = phase.ground
        enemies.clear()
        projectiles.clear()
        vfxList.clear()
        bossArenaLocked = false
        playedBossBeat = false
        val p = player
        val right = p.facingRight
        val vx = p.vx
        clearCombatFeel()
        hitstopTimer = 0f
        cameraShake = 0f
        val kept = listOf(p.hp.toFloat(), p.energy, p.healCharges.toFloat())
        resetPlayerAt(x)
        p.y = y
        p.floorY = y
        if (whole) p.healCharges = phase.flasks
        else {
            p.hp = kept[0].toInt()
            p.energy = kept[1]
            p.healCharges = kept[2].toInt()
            p.facingRight = right
            p.vx = vx
        }
        currentZone = phase.room.zone
        r01Collected = phase.flags.contains("r01")
        checkpointReached = phase.flags.any { it.startsWith(Phase.LANTERN) }
        lookAt = y
        frameRoom(1f)
        if (screenMode != ScreenMode.TITLE) screenMode = ScreenMode.PLAYING
    }

    /** Back on solid ground after a fall. */
    internal fun putDown(x: Float, y: Float) {
        val p = player
        p.x = x
        p.y = y
        p.vx = 0f
        p.vy = 0f
        p.action = KageAction.IDLE
        p.onGround = true
        lookAt = y
        frameRoom(1f)
    }

    /** Hands busy for a moment. */
    internal fun act(what: KageAction, seconds: Float) {
        player.action = what
        player.actionTimer = seconds
        player.vx = 0f
        player.strikeQueue.clear()
    }

    internal fun watch(s: ScenePlayer) {
        scene = s
        dialogueBanner = null
        screenMode = ScreenMode.SCENE
    }

    /** The player asks for the next line, or to skip it all. */
    fun nextLine() { scene?.next() }
    fun skipScene() { scene?.skip() }

    internal fun phaseOver() { screenMode = ScreenMode.VICTORY }

    /** Opens the arena in the closed shrine, with nobody but the enemies to practise on. */
    fun startTraining(arena: Training = Training()) {
        resetStage(ZoneId.Z04, keepTitle = false)
        dialogueBanner = null
        statusToast = null
        playedBossBeat = true
        bossArenaLocked = true
        training = arena
        arena.fill(this)
        standReady(Training.CENTER - 2.0f)
        cameraX = Training.CENTER
    }

    /** Puts Kage on his feet at this spot, looking at the enemies and with nothing pending. */
    internal fun standReady(x: Float) {
        resetPlayerAt(x)
        clearCombatFeel()
        hitstopTimer = 0f
    }

    internal fun fallDown() {
        player.action = KageAction.DEAD
        player.actionTimer = GameConstants.FALL_DURATION
        player.vx = 0f
    }

    /** Can change at any moment: whoever is standing keeps the same share of life. */
    fun chooseDifficulty(mode: Difficulty) {
        if (mode == difficulty) return
        difficulty = mode
        for (e in enemies) {
            val share = e.hp.toFloat() / e.maxHp
            e.maxHp = mode.lifeOf(EnemyDirector.baseLife(e.type))
            if (e.hp > 0) e.hp = Math.round(e.maxHp * share).coerceAtLeast(1)
            e.cutsTaken = 0
            e.answering = false
        }
        enemies.removeAll { it.reinforcement > mode.reinforcements }
    }

    fun respawnAtCheckpoint() {
        phase?.let {
            screenMode = ScreenMode.PLAYING
            it.again(this)
            return
        }
        val targetZone = if (checkpointReached) ZoneId.Z04 else ZoneId.Z01
        val spawnX = if (checkpointReached) GameConstants.CHECKPOINT_X else ZoneId.Z01.startX
        projectiles.clear()
        vfxList.clear()
        clearCombatFeel()
        for (e in enemies) {
            e.vx = 0f
            e.vy = 0f
            e.cutsTaken = 0
            e.answering = false
            e.side = 0
            e.bossChainLeft = 0
            e.bossBreath = 0f
            e.hop = 0f
            e.turning = 0f
            e.far = 0f
        }
        if (!checkpointReached) enemies.removeAll { it.reinforcement > 0 }     // they come again with their fight
        resetPlayerAt(spawnX)
        bossArenaLocked = false
        playedBossBeat = false
        cameraShake = 0f
        hitstopTimer = 0f

        // Reset Boss B01 cleanly (KAGE_03: chefes reiniciados inteiros ao morrer)
        for (e in enemies) {
            if (e.type == EnemyType.B01_ASH_GUARDIAN) {
                e.hp = e.maxHp
                e.x = 89.5f
                e.y = GameConstants.groundElevationAt(e.x)
                e.behavior = EnemyBehavior.IDLE
                e.bossPhase = 1
                e.bossComboCounter = 0
                e.stateTimer = 0f
                e.attackCooldown = 0.6f
                e.deathTimer = 0f
            } else if (!checkpointReached) {
                e.hp = e.maxHp
                e.behavior = EnemyBehavior.IDLE
                e.stateTimer = 0f
                e.deathTimer = 0f
            }
        }
        currentZone = targetZone
        cameraX = (spawnX + 2.5f).coerceIn(viewportWorldWidth * 0.5f, GameConstants.WORLD_MAX_X - viewportWorldWidth * 0.5f)
        screenMode = ScreenMode.PLAYING
        showToast(if (checkpointReached) "RETORNANDO AO CHECKPOINT DO SANTUÁRIO" else "RECOMEÇANDO F01", 2.5f)
    }

    private fun clearCombatFeel() {
        fx.clear()
        slowScale = 1f
        slowTimer = 0f
        victoryTimer = 0f
    }

    private fun resetPlayerAt(spawnX: Float) {
        player.x = spawnX
        player.y = ground.floor(spawnX, 500f)
        player.floorY = player.y
        player.vx = 0f
        player.vy = 0f
        player.facingRight = true
        player.onGround = true
        player.action = KageAction.IDLE
        player.actionTimer = 0f
        player.animTimer = 0f
        player.hp = GameConstants.KAGE_MAX_HP
        player.energy = 35f
        player.healCharges = GameConstants.HEAL_MAX_CHARGES
        player.coyoteTimer = 0f
        player.jumpBufferTimer = 0f
        player.strikeQueue.clear()
        player.dashBufferTimer = 0f
        player.parryBufferTimer = 0f
        player.powerBufferTimer = 0f
        player.lastMove = null
        player.moveConnected = false
        player.airRefreshUsed = false
        player.airHangUsed = false
        player.airJumps = 0
        player.airGifts.clear()
        player.dashCooldown = 0f
        player.parryCooldown = 0f
        player.powerCooldown = 0f
        player.invulnTimer = 0f
        player.airComboStep = 0
        player.comboResetTimer = 0f
        player.riposteWindowTimer = 0f
        player.comboCount = 0
        player.comboDisplayTimer = 0f
        player.lastMoveName = ""
        player.lastMoveTimer = 0f
        player.attackHitIds.clear()
        clearOneShotInputs()
    }

    fun clearOneShotInputs() {
        input.jumpPressed = false
        input.attackPressed = false
        input.slashUpPressed = false
        input.slashDownPressed = false
        input.heavyPressed = false
        input.dashPressed = false
        input.parryPressed = false
        input.powerPressed = false
        input.healPressed = false
        input.interactPressed = false
    }

    fun stepFrame(rawDt: Float) {
        // Always update measured FPS accurately
        fpsAccumSec += rawDt
        fpsFrameCount++
        if (fpsAccumSec >= 0.25f) {
            measuredFps = (fpsFrameCount / fpsAccumSec).toInt().coerceIn(1, 240)
            fpsAccumSec = 0f
            fpsFrameCount = 0
        }

        if (screenMode == ScreenMode.SCENE) {
            val s = scene
            if (input.attackPressed || input.jumpPressed || input.interactPressed) s?.next()
            s?.update(rawDt.coerceIn(0.001f, 0.045f))
            clearOneShotInputs()
            if (s == null || s.over) {
                scene = null
                screenMode = ScreenMode.PLAYING
                if (s != null) phase?.sceneOver(this, s.script)
            }
            return
        }
        if (screenMode != ScreenMode.PLAYING) {
            clearOneShotInputs()
            return
        }

        if (phase?.waiting == true) {
            clearOneShotInputs()
            return
        }

        val arena = training
        val realDt = rawDt.coerceIn(0.001f, 0.045f) * (arena?.pace ?: 1f)
        if (slowTimer > 0f) {
            slowTimer -= realDt
            if (slowTimer <= 0f) slowScale = 1f
        }
        val dt = realDt * slowScale
        if (Storm.thunderBetween(worldTime, worldTime + dt)) fx.cue("trovoada")
        worldTime += dt
        arena?.before(this, realDt)
        // Taps are read before anything can return early, so a hit freeze never swallows one
        bufferInputs(realDt)
        fx.update(realDt, frozen = hitstopTimer > 0f, slow = slowScale)
        if (victoryTimer > 0f) {
            victoryTimer -= realDt
            if (victoryTimer <= 0f) phase?.bossFell(this) ?: run { screenMode = ScreenMode.VICTORY }
            if (screenMode == ScreenMode.SCENE) return clearOneShotInputs()
        }

        // Timers that advance even during micro-hitstop
        if (cameraShake > 0f) cameraShake = (cameraShake - dt * 1.4f).coerceAtLeast(0f)
        dialogueBanner?.let {
            it.remainingSec -= dt
            if (it.remainingSec <= 0f) dialogueBanner = null
        }
        if (statusToastTimer > 0f) {
            statusToastTimer -= dt
            if (statusToastTimer <= 0f) statusToast = null
        }

        if (hitstopTimer > 0f) {
            hitstopTimer = (hitstopTimer - realDt).coerceAtLeast(0f)
            for (e in enemies) {
                if (e.flinch > 0f) e.flinch = (e.flinch - realDt).coerceAtLeast(0f)
                if (e.hitFlashTimer > 0f) e.hitFlashTimer = (e.hitFlashTimer - realDt).coerceAtLeast(0f)
            }
            updateVfx(dt * 0.35f)
            clearOneShotInputs()
            return
        }

        val beforeX = player.x
        val beforeY = player.y
        updatePlayer(dt)
        fx.carry(player.x - beforeX, player.y - beforeY)
        if (player.action != KageAction.DEAD) fx.crawl(player.x, player.y, player.facingRight, SwordCombatController.isAnySwordAttack(player.action) || player.action == KageAction.DASH, dt)
        if (arena == null) EnemyDirector.bringReserves(this)
        EnemyDirector.updateEnemies(dt, this, viewportWorldWidth * 0.5f)
        updateProjectiles(dt)
        updateVfx(dt)
        if (arena != null) arena.after(this, dt)
        else phase?.let { it.after(this, dt); if (it.room.street) wakeBoss() } ?: updateZonesAndStory(dt)
        updateCamera(dt)

        clearOneShotInputs()
    }

    private fun bufferInputs(dt: Float) {
        val p = player
        p.strikeQueue.tick(dt)
        if (input.attackPressed) p.strikeQueue.push(
            if (input.aimsUp) StrikeInput.UP else if (input.aimsDown) StrikeInput.DOWN else StrikeInput.LIGHT
        )
        if (input.slashUpPressed) p.strikeQueue.redirect(StrikeInput.UP)
        if (input.slashDownPressed) p.strikeQueue.redirect(StrikeInput.DOWN)
        if (input.heavyPressed) p.strikeQueue.push(StrikeInput.HEAVY)

        fun keep(pressed: Boolean, timer: Float, hold: Float) = if (pressed) hold else (timer - dt).coerceAtLeast(0f)
        p.jumpBufferTimer = keep(input.jumpPressed, p.jumpBufferTimer, GameConstants.JUMP_BUFFER_SEC)
        p.dashBufferTimer = keep(input.dashPressed, p.dashBufferTimer, GameConstants.DEFENSE_BUFFER_SEC)
        p.parryBufferTimer = keep(input.parryPressed, p.parryBufferTimer, GameConstants.DEFENSE_BUFFER_SEC)
        p.powerBufferTimer = keep(input.powerPressed, p.powerBufferTimer, GameConstants.DEFENSE_BUFFER_SEC)
    }

    /** Freezes the fight for an instant; several hits in the same frame count once. */
    fun freeze(seconds: Float) {
        hitstopTimer = maxOf(hitstopTimer, seconds)
    }

    private var bossSeenAt = -100f

    /** The great moments of the Guardian: it wakes up, its bell bursts, it falls. The picture closes in on them. */
    fun bossScene(): Boolean {
        val boss = enemies.firstOrNull { it.type == EnemyType.B01_ASH_GUARDIAN } ?: return false
        return worldTime - bossSeenAt in 0f..BOSS_SEEN || boss.turning > 0f || (boss.behavior == EnemyBehavior.DEAD && boss.deathTimer < GameConstants.B01_FALL)
    }

    fun slowMotion(scale: Float, seconds: Float) {
        slowScale = scale
        slowTimer = seconds
    }

    /** The guardian sleeps until its arena closes, so the blade doesn't go looking for it. */
    fun canBeHit(e: EnemyEntity): Boolean = (e.type != EnemyType.B01_ASH_GUARDIAN || bossArenaLocked) && !shutOut(e)

    /** On the other side of the barrier of a closed fight, where neither can reach the other: it waits. */
    fun shutOut(e: EnemyEntity): Boolean {
        val lock = phase?.lock ?: return false
        return e.id < Phase.FIRST_OF_WAVE && (e.x < lock.start - 0.2f || e.x > lock.endInclusive + 0.2f)
    }

    /** Someone has seen Kage and is coming, or the way is closed: for the music. */
    val inFight: Boolean get() = phase?.fight != null || enemies.any { it.behavior != EnemyBehavior.DEAD && it.behavior != EnemyBehavior.IDLE && canBeHit(it) && abs(it.x - player.x) < 11f }

    fun nobodyLeftNearby(): Boolean = enemies.none { it.behavior != EnemyBehavior.DEAD && canBeHit(it) && abs(it.x - player.x) < 10f }

    private fun updatePlayer(dt: Float) {
        val p = player
        phase?.before(this, dt)
        noteFloor(ground.floor(p.x, p.y))
        p.animTimer += dt
        p.outOfCombatTimer += dt

        // Cooldowns & buffers
        if (p.dashCooldown > 0f) p.dashCooldown = (p.dashCooldown - dt).coerceAtLeast(0f)
        if (p.parryCooldown > 0f) p.parryCooldown = (p.parryCooldown - dt).coerceAtLeast(0f)
        if (p.powerCooldown > 0f) p.powerCooldown = (p.powerCooldown - dt).coerceAtLeast(0f)
        if (p.invulnTimer > 0f) p.invulnTimer = (p.invulnTimer - dt).coerceAtLeast(0f)
        if (p.flipTimer > 0f) p.flipTimer = if (p.onGround) 0f else (p.flipTimer - dt).coerceAtLeast(0f)
        if (p.comboResetTimer > 0f) {
            p.comboResetTimer -= dt
            if (p.comboResetTimer <= 0f) p.lastMove = null
        }
        if (p.comboDisplayTimer > 0f) {
            p.comboDisplayTimer -= dt
            if (p.comboDisplayTimer <= 0f) p.comboCount = 0
        }
        if (p.riposteWindowTimer > 0f) {
            p.riposteWindowTimer = (p.riposteWindowTimer - dt).coerceAtLeast(0f)
        }
        if (p.lastMoveTimer > 0f) {
            p.lastMoveTimer -= dt
            if (p.lastMoveTimer <= 0f) p.lastMoveName = ""
        }

        // Passive energy regen out of combat up to 25 (KAGE_01 Section 6)
        if (p.outOfCombatTimer > 2.5f && p.energy < GameConstants.ENERGY_PASSIVE_CAP) {
            p.energy = (p.energy + GameConstants.ENERGY_PASSIVE_RATE * dt).coerceAtMost(GameConstants.ENERGY_PASSIVE_CAP)
        }

        if (p.onGround) p.coyoteTimer = GameConstants.COYOTE_TIME_SEC
        else if (p.coyoteTimer > 0f) p.coyoteTimer = (p.coyoteTimer - dt).coerceAtLeast(0f)

        if (input.interactPressed && p.action != KageAction.DEAD && p.onGround && phase?.use(this) == true) return
        // Interact with R01 collectible
        if (phase == null && input.interactPressed && !r01Collected && abs(p.x - GameConstants.R01_WORLD_X) < 1.8f) {
            r01Collected = true
            showDialogue("Registro R01", "“Evacuamos a margem. O sino é o último aviso.”", 6.0f)
            showToast("REGISTRO R01 COLETADO", 2.8f)
        }

        // Dead state
        if (p.action == KageAction.DEAD) {
            p.actionTimer -= dt
            if (p.actionTimer <= 0f) {
                if (training == null) screenMode = ScreenMode.DEFEAT else p.action = KageAction.IDLE
            }
            return
        }

        val moveAxis = input.axis

        if (climbs(moveAxis, dt)) return

        // Cancelable checks: Dash & Parry can cancel attack recovery (KAGE_01 Section 6)
        val canCancelIntoDefense = p.action != KageAction.HURT && p.action != KageAction.DASH && p.action != KageAction.PARRY_DEFLECT

        if (p.dashBufferTimer > 0f && p.dashCooldown <= 0f && canCancelIntoDefense) {
            if (moveAxis != 0f) p.facingRight = moveAxis > 0f
            p.dashBufferTimer = 0f
            // A dash in the middle of an air chain starts the chain over; hitting earns the next one
            if (!p.onGround && p.moveConnected && !p.airRefreshUsed) {
                p.airComboStep = 0
                p.airRefreshUsed = true
            }
            if (SwordCombatController.isAnySwordAttack(p.action)) p.comboResetTimer = maxOf(p.comboResetTimer, GameConstants.COMBO_CHAIN_WINDOW)
            p.action = KageAction.DASH
            p.actionTimer = GameConstants.DASH_DURATION
            p.dashCooldown = GameConstants.DASH_COOLDOWN
            p.invulnTimer = GameConstants.DASH_INVULN
            p.vy = 0f
            p.vx = (if (p.facingRight) 1f else -1f) * GameConstants.DASH_SPEED
            fx.ghost(FxGhost(p.x, p.y, p.facingRight, KageAction.DASH, 0f, 0.62f, dash = true))
            lastGhostX = p.x
            p.strikeQueue.clear()
            return
        }

        if (p.parryBufferTimer > 0f && p.parryCooldown <= 0f && canCancelIntoDefense) {
            if (moveAxis != 0f) p.facingRight = moveAxis > 0f
            p.parryBufferTimer = 0f
            p.strikeQueue.clear()
            p.action = KageAction.PARRY_GUARD
            p.actionTimer = GameConstants.PARRY_HOLD_MAX
            p.parryCooldown = GameConstants.PARRY_COOLDOWN
            p.vx *= 0.25f
            return
        }

        val isFreeToAct = p.action == KageAction.IDLE || p.action == KageAction.RUN ||
            p.action == KageAction.JUMP_RISE || p.action == KageAction.JUMP_APEX ||
            p.action == KageAction.JUMP_FALL || p.action == KageAction.LAND

        // Heal action
        if (input.healPressed && isFreeToAct && p.onGround && p.healCharges > 0 && p.hp < p.maxHp) {
            p.action = KageAction.HEAL
            p.actionTimer = GameConstants.HEAL_DURATION
            p.vx = 0f
            p.healCharges--
            p.hp = (p.hp + GameConstants.HEAL_AMOUNT).coerceAtMost(p.maxHp)
            fx.healing(p.x, p.y, GameConstants.HEAL_DURATION + 0.35f)
            spawnVfx(VfxKind.FLOAT_TEXT, p.x, p.y + 2.0f, true, 0.75f, text = "+${GameConstants.HEAL_AMOUNT} HP", colorArgb = 0xFF5AE0A8L)
            return
        }

        // The thunder Kage takes the axe out instead, with both feet on the ground
        if (power == KagePower.AXE && p.onGround && p.powerBufferTimer > 0f && (isFreeToAct || SwordCombatController.isAnySwordAttack(p.action)) && p.action != KageAction.AXE_SLAM &&
            p.powerCooldown <= 0f && p.energy >= GameConstants.AXE_ENERGY_COST
        ) {
            p.powerBufferTimer = 0f
            p.energy -= GameConstants.AXE_ENERGY_COST
            p.powerCooldown = GameConstants.AXE_COOLDOWN + SwordMoves.of(KageAction.AXE_SLAM)!!.end
            SwordCombatController.startAxe(this, sign(moveAxis))
            return
        }

        // Power P01: Corte Relâmpago
        if (power != KagePower.NONE && p.powerBufferTimer > 0f && p.action != KageAction.AXE_SLAM && (isFreeToAct || SwordCombatController.isAnySwordAttack(p.action)) && p.powerCooldown <= 0f && p.energy >= GameConstants.P01_ENERGY_COST) {
            if (moveAxis != 0f) p.facingRight = moveAxis > 0f
            p.powerBufferTimer = 0f
            p.energy -= GameConstants.P01_ENERGY_COST
            p.powerCooldown = GameConstants.P01_COOLDOWN
            p.action = KageAction.POWER_SLASH
            p.actionTimer = GameConstants.P01_DURATION
            p.comboResetTimer = GameConstants.P01_DURATION + GameConstants.COMBO_CHAIN_WINDOW   // the chain goes on after it
            if (!p.onGround) p.vy = p.vy.coerceAtLeast(1.5f)
            p.animTimer = 0f
            p.vx = (if (p.facingRight) 1f else -1f) * 3.2f
            p.lastMoveName = "CORTE RELÂMPAGO"
            p.lastMoveTimer = 1.35f
            p.outOfCombatTimer = 0f
            val dir = if (p.facingRight) 1f else -1f
            spawnProjectile(
                kind = ProjectileKind.KAGE_LIGHTNING_WAVE,
                x = p.x + dir * 1.05f,
                y = p.y + 0.95f,
                vx = dir * GameConstants.P01_PROJECTILE_SPEED,
                damage = style.damage(GameConstants.P01_DAMAGE.toFloat()).toInt(),
                fromPlayer = true,
                life = 0.52f,
                radius = 0.85f
            )
            spawnVfx(VfxKind.ELECTRIC_SPARK, p.x + dir * 1.1f, p.y + 1.0f, p.facingRight, 0.28f, colorArgb = 0xFF5DE7FFL)
            fx.cue("raio")
            fx.kick(-dir * 0.8f, 0f)
            return
        }

        // A sword move past its cut gives way to the jump and to running, with no dead time
        if (SwordCombatController.isAnySwordAttack(p.action) && p.onGround) {
            val open = SwordCombatController.canLeaveMove(p)
            // The jump cuts any move short, but a big finisher only once its last hit is out
            val finisher = SwordMoves.of(p.action)?.finisher == true
            if (p.jumpBufferTimer > 0f && (open || !finisher)) {
                p.action = KageAction.IDLE
                p.lastMove = null
                p.coyoteTimer = GameConstants.COYOTE_TIME_SEC
            }
            else if (open && moveAxis != 0f && p.strikeQueue.next == null) p.action = KageAction.RUN
        }

        // The jump in the air: only there after hitting somebody in the air
        if (p.jumpBufferTimer > 0f && !p.onGround && p.coyoteTimer <= 0f && p.airJumps > 0 &&
            (isFreeToAct || (SwordCombatController.isAnySwordAttack(p.action) && p.action != KageAction.PLUNGE_FALL))
        ) {
            p.jumpBufferTimer = 0f
            p.airJumps = 0
            p.flipTimer = 0f
            p.vy = SwordCombatController.riseFor(p, GameConstants.JUMP_VELOCITY)
            p.airComboStep = 0
            p.airHangUsed = false
            p.action = KageAction.JUMP_RISE
            p.animTimer = 0f
            fx.flash(FxFlash(FxSheet.GLOW, p.x, p.y + 0.1f, 2.2f, 0.18f, behind = true))
            fx.radialSparks(p.x, p.y + 0.1f, 6, 6f)
            fx.cue("corte2")
        }

        // Down and jump on a plank: through it
        if (p.jumpBufferTimer > 0f && p.onGround && input.aimsDown && isFreeToAct) (ground as? RoomGround)?.plankUnder(p.x, p.y)?.let {
            phase!!.state.dropThrough(it)
            p.jumpBufferTimer = 0f
            p.coyoteTimer = 0f
            p.onGround = false
            p.vy = -2f
            p.action = KageAction.JUMP_FALL
        }

        // Expanded Katana Combo & Technique Dispatcher
        SwordCombatController.tryStartSwordMove(this, sign(moveAxis))

        // Execute current state physics
        when {
            p.action == KageAction.DASH -> {
                p.actionTimer -= dt
                val dir = if (p.facingRight) 1f else -1f
                p.vx = dir * GameConstants.DASH_SPEED
                p.vy = 0f
                if (abs(p.x - lastGhostX) >= GHOST_EVERY) {
                    fx.ghost(FxGhost(p.x, p.y, p.facingRight, KageAction.DASH, GameConstants.DASH_DURATION - p.actionTimer, 0.40f, dash = true))
                    lastGhostX = p.x
                }
                if (p.actionTimer <= 0f) {
                    p.action = if (p.onGround) KageAction.IDLE else KageAction.JUMP_FALL
                    p.vx *= 0.4f
                }
            }
            p.action == KageAction.PARRY_GUARD -> {
                p.actionTimer -= dt
                p.vx *= (1f - (12f * dt).coerceAtMost(0.9f))
                if (p.actionTimer <= 0f && !input.parryHeld) {
                    p.action = KageAction.IDLE
                } else if (!input.parryHeld && p.actionTimer < GameConstants.PARRY_HOLD_MAX - GameConstants.PARRY_WINDOW - 0.08f) {
                    p.action = KageAction.IDLE
                }
            }
            p.action == KageAction.PARRY_DEFLECT -> {
                p.actionTimer -= dt
                p.vx *= (1f - (10f * dt).coerceAtMost(0.9f))
                if (p.actionTimer <= 0f) p.action = KageAction.IDLE
            }
            p.action == KageAction.HEAL || p.action == KageAction.POWER_SLASH -> {
                p.actionTimer -= dt
                p.vx *= (1f - (10f * dt).coerceAtMost(0.9f))
                if (p.actionTimer <= 0f) p.action = if (p.onGround) KageAction.IDLE else KageAction.JUMP_FALL
            }
            p.action == KageAction.USE_LEVER || p.action == KageAction.PICK_UP -> {
                p.actionTimer -= dt
                p.vx = 0f
                if (p.actionTimer <= 0f) p.action = KageAction.IDLE
            }
            p.action == KageAction.HURT -> {
                p.actionTimer -= dt
                p.vx *= (1f - (8f * dt).coerceAtMost(0.9f))
                if (p.actionTimer <= 0f) p.action = if (p.onGround) KageAction.IDLE else KageAction.JUMP_FALL
            }
            SwordCombatController.isAnySwordAttack(p.action) -> {
                SwordCombatController.updateActiveSwordAction(this, dt)
            }
            else -> {
                // Standard locomotion (0.12s ramp to 7.5 u/s)
                val targetVx = moveAxis * GameConstants.RUN_SPEED
                val accel = GameConstants.RUN_SPEED / GameConstants.ACCEL_TIME
                p.vx = moveTowards(p.vx, targetVx, accel * dt)
                if (moveAxis != 0f) p.facingRight = moveAxis > 0f
                // Walking with the stick: the steps slow down with the speed
                if (abs(moveAxis) in 0.01f..0.99f) p.animTimer -= dt * (1f - abs(moveAxis))

                // Jump with coyote time & jump buffer
                if (p.jumpBufferTimer > 0f && p.coyoteTimer > 0f) {
                    p.vy = GameConstants.JUMP_VELOCITY
                    p.onGround = false
                    p.coyoteTimer = 0f
                    p.jumpBufferTimer = 0f
                    p.airComboStep = 0
                    p.action = KageAction.JUMP_RISE
                    p.animTimer = 0f
                }

                if (p.onGround) {
                    if (p.action == KageAction.LAND) {
                        p.actionTimer -= dt
                        if (p.actionTimer <= 0f || abs(moveAxis) > 0.1f) {
                            p.action = if (abs(p.vx) > 0.6f) KageAction.RUN else KageAction.IDLE
                        }
                    } else {
                        p.action = if (abs(p.vx) > 0.6f) KageAction.RUN else KageAction.IDLE
                    }
                } else {
                    p.action = when {
                        p.vy > 2.4f -> KageAction.JUMP_RISE
                        p.vy > -2.4f -> KageAction.JUMP_APEX
                        else -> KageAction.JUMP_FALL
                    }
                }
            }
        }

        // Integrate horizontal & vertical physics with L04 ground contour
        val lock = phase?.lock
        val minX = if (bossArenaLocked) GameConstants.BOSS_ARENA_MIN_X else lock?.start ?: ground.minX
        val maxX = if (bossArenaLocked) GameConstants.BOSS_ARENA_MAX_X else lock?.endInclusive ?: ground.maxX
        val goal = p.x + p.vx * dt
        val reached = ground.slide(p.x, goal, p.y, GameConstants.KAGE_HALF_WIDTH * 0.72f, GameConstants.KAGE_HEIGHT * 0.94f)
        val walled = abs(reached - goal) > 0.0005f
        if (walled && moveAxis != 0f && !p.onGround && isFreeToAct && grabs(sign(moveAxis))) return
        if (walled) p.vx = 0f
        p.x = reached.coerceIn(minX, maxX)

        val suspendGravity = p.action == KageAction.DASH || SwordCombatController.ignoresGravity(p)
        if (!suspendGravity) {
            val gravMult = if (SwordCombatController.isAirAttack(p.action)) 0.35f else 1.0f
            p.vy -= GameConstants.GRAVITY * gravMult * dt
        }
        val stood = p.y
        p.y += p.vy * dt
        if (p.vy > 0f && p.y + GameConstants.KAGE_HEIGHT * 0.94f > ground.ceiling(p.x, stood)) {
            p.y = stood
            p.vy = 0f
        }

        // On the way up a plank lets Kage through; on the way down it holds him from where he was
        val groundY = ground.floor(p.x, stood, if (p.onGround) Ground.STEP else 0.08f)
        noteFloor(groundY)
        if (p.y <= groundY) {
            val wasPlunging = p.action == KageAction.PLUNGE_FALL
            val wasAirborne = !p.onGround && p.vy < -5.0f
            p.y = groundY
            p.vy = 0f
            p.onGround = true
            p.airComboStep = 0
            p.airRefreshUsed = false
            p.airHangUsed = false
            p.airJumps = 0
            p.airGifts.clear()
            if (wasPlunging) {
                SwordCombatController.triggerPlungeGroundImpact(this)
            } else if (wasAirborne && isFreeToAct) {
                p.action = KageAction.LAND
                p.actionTimer = 0.09f
            }
        } else {
            // Smooth slope hugging when running down slopes (step threshold 0.25u from KAGE_03)
            if (p.onGround && p.vy <= 0f && (p.y - groundY) <= 0.30f) {
                p.y = groundY
            } else {
                p.onGround = false
            }
        }
    }


    /** Over a pit, the height is still counted from the last floor. */
    private fun noteFloor(y: Float) {
        if (y > Ground.PIT) player.floorY = y
    }

    /** The ladder and the edge of a wall. True while they hold Kage. */
    private fun climbs(axis: Float, dt: Float): Boolean {
        val p = player
        val here = phase ?: return false
        if (p.action == KageAction.LEDGE) {
            p.actionTimer -= dt
            val t = (1f - p.actionTimer / GameConstants.LEDGE_TIME).coerceIn(0f, 1f)
            // Up first, then over
            val up = (t / 0.72f).coerceAtMost(1f)
            val over = ((t - 0.5f) / 0.5f).coerceAtLeast(0f)
            p.y = p.ledgeFromY + (p.ledgeToY - p.ledgeFromY) * up * up * (3f - 2f * up)
            p.x = p.ledgeFromX + (p.ledgeToX - p.ledgeFromX) * over * over * (3f - 2f * over)
            p.vx = 0f
            p.vy = 0f
            if (t >= 1f) {
                p.onGround = true
                p.floorY = p.y
                p.action = KageAction.IDLE
            }
            return true
        }
        // The use button started the climb: any order of the thumb or of the sword takes over
        if (input.climbs != 0 && (axis != 0f || p.action != KageAction.CLIMB && !p.onGround || p.jumpBufferTimer > 0f)) input.climbs = 0
        val ladder = here.room.ladders.firstOrNull { abs(it.x - p.x) < 0.62f && p.y in (it.y0 - 0.15f)..(it.y1 + 0.15f) }
        if (p.action != KageAction.CLIMB) {
            val free = p.action == KageAction.IDLE || p.action == KageAction.RUN || p.action == KageAction.JUMP_RISE || p.action == KageAction.JUMP_APEX || p.action == KageAction.JUMP_FALL || p.action == KageAction.LAND
            if (ladder == null || !free) {
                input.climbs = 0
                return false
            }
            val goesUp = input.aimsUp && p.y < ladder.y1 - 0.3f
            val goesDown = input.aimsDown && p.onGround && p.y > ladder.y0 + 0.6f && p.jumpBufferTimer <= 0f
            if (!goesUp && !goesDown) return false
            p.action = KageAction.CLIMB
            p.onGround = false
            p.climbed = 0f
            p.jumpBufferTimer = 0f
            p.strikeQueue.clear()
            if (goesDown) p.y -= 0.2f
        }
        if (ladder == null) {
            p.action = KageAction.JUMP_FALL
            return false
        }
        p.vx = 0f
        p.vy = 0f
        p.x = moveTowards(p.x, ladder.x, 6f * dt)
        p.coyoteTimer = 0f
        val way = (if (input.aimsUp) 1f else 0f) - (if (input.aimsDown) 1f else 0f)
        // The key that climbs is also a jump on a keyboard: only a jump to the side lets go
        if (p.jumpBufferTimer > 0f && way == 0f) {
            p.jumpBufferTimer = 0f
            p.action = KageAction.JUMP_RISE
            p.vy = GameConstants.JUMP_VELOCITY * 0.72f
            if (axis != 0f) {
                p.facingRight = axis > 0f
                p.vx = sign(axis) * GameConstants.RUN_SPEED * 0.7f
            }
            return false
        }
        p.y += way * GameConstants.CLIMB_SPEED * dt
        p.climbed += way * GameConstants.CLIMB_SPEED * dt
        // Climbing, a floor just above is not under his feet
        noteFloor(ground.floor(p.x, p.y, 0f))
        if (p.y >= ladder.y1) {
            input.climbs = 0
            p.y = ladder.y1
            p.onGround = true
            p.action = KageAction.IDLE
        } else if (p.y <= ladder.y0 || (way < 0f && p.y <= p.floorY)) {
            input.climbs = 0
            p.y = maxOf(ladder.y0, p.floorY)
            p.onGround = true
            p.action = KageAction.IDLE
        }
        return true
    }

    /** Against a wall in the air: takes hold of its edge when it is within reach, and pulls himself up. */
    private fun grabs(dir: Float): Boolean {
        val p = player
        val top = ground.edge(p.x + dir * 0.55f, p.y)
        if (top - p.y !in 0.30f..GameConstants.LEDGE_REACH) return false
        val x = p.x + dir * 0.62f
        if (ground.ceiling(x, top) < top + GameConstants.KAGE_HEIGHT) return false
        p.action = KageAction.LEDGE
        p.actionTimer = GameConstants.LEDGE_TIME
        p.facingRight = dir > 0f
        p.ledgeFromX = p.x
        p.ledgeFromY = p.y
        p.ledgeToX = x
        p.ledgeToY = top
        p.vx = 0f
        p.vy = 0f
        p.jumpBufferTimer = 0f
        return true
    }

    /** From Difícil on, an enemy that has had enough goes through with its blow, unless something heavier than the light chain lands. */
    fun standsFirm(e: EnemyEntity, breaks: Boolean): Boolean =
        !breaks && e.answering && (e.behavior == EnemyBehavior.TELEGRAPH || e.behavior == EnemyBehavior.ATTACK)

    fun damageEnemy(e: EnemyEntity, damage: Int, knockDir: Float, isHeavy: Boolean, breaks: Boolean = isHeavy) {
        if (e.behavior == EnemyBehavior.DEAD) return
        // While its bell bursts the Guardian is made of fire: the blade does little
        @Suppress("NAME_SHADOWING") val damage = if (e.turning > 0f) (damage * 0.25f).toInt().coerceAtLeast(1) else damage
        e.hp = (e.hp - damage).coerceAtLeast(training?.floor(e) ?: 0)
        e.hitFlashTimer = 0.045f
        showDamage(e, damage, if (isHeavy) 0xFF5DE7FFL else 0xFFEDF2FAL)

        if (e.hp <= 0) {
            e.behavior = EnemyBehavior.DEAD
            e.deathTimer = 0f
            e.vx = 0f
            e.vy = 0f
            if (e.type == EnemyType.B01_ASH_GUARDIAN) {
                bossArenaLocked = training != null
                hitstopTimer = 0.12f
                for (q in projectiles) q.active = false   // its own list may be the one being gone through right now
                if (training == null) player.invulnTimer = 9f
                fx.embers(e.x, e.y, 2.8f, 40)
                fx.cue("final")
                fx.zoom(0.06f)
                slowMotion(0.30f, 0.7f)
                addCameraShake(0.35f)
                fx.flash(FxFlash(FxSheet.EMBER_BURST, e.x, e.y + 2.4f, 4.6f, 0.34f))
                if (training == null) victoryTimer = GameConstants.B01_FALL + 0.9f     // lets the body come apart before the screen comes in
            }
            return
        }

        // Regular enemies get interrupted into hitstun; Boss only flinches if already staggered
        if (e.type != EnemyType.B01_ASH_GUARDIAN && !standsFirm(e, breaks) && (!e.type.heavy || breaks)) {
            e.behavior = EnemyBehavior.HURT
            e.stateTimer = if (isHeavy) 0.34f else 0.22f
            e.vx = knockDir * if (isHeavy) 5.5f else 3.2f
        }
    }

    /** Quick hits add up in one number instead of piling several on top of each other. */
    private fun showDamage(e: EnemyEntity, damage: Int, color: Long) {
        val y = e.y + (if (e.type == EnemyType.B01_ASH_GUARDIAN) 2.0f else if (e.type.heavy) 1.55f else 1.05f) + 1.15f + (e.id % 3) * 0.30f
        val shown = e.damageShown
        if (shown != null && shown.age < 0.32f && worldTime - e.damageSince < 1.0f) {
            e.damageSum += damage
            shown.text = "-${e.damageSum}"
            shown.colorArgb = color
            shown.age = 0f
            shown.x = e.x
            shown.y = maxOf(y, shown.y - 0.1f)
            return
        }
        e.damageSum = damage
        e.damageSince = worldTime
        val fresh = VfxEvent(VfxKind.FLOAT_TEXT, e.x, y, true, 0f, 0.65f, "-$damage", color)
        e.damageShown = fresh
        vfxList.add(fresh)
    }

    fun applyDamageToPlayer(
        damage: Int,
        attacker: EnemyEntity?,
        knockDir: Float,
        parryable: Boolean
    ): Boolean {
        val p = player
        if (p.action == KageAction.DEAD || p.invulnTimer > 0f) return false
        @Suppress("NAME_SHADOWING") val damage = Math.round(damage * style.harm)

        // Check Perfect Parry (within first 140ms of PARRY_GUARD!)
        if (p.action == KageAction.PARRY_GUARD) {
            val elapsed = GameConstants.PARRY_HOLD_MAX - p.actionTimer
            if (parryable && elapsed <= GameConstants.PARRY_WINDOW) {
                // PERFECT PARRY! Opens Counter-Riposte window (0.55s)
                p.action = KageAction.PARRY_DEFLECT
                p.actionTimer = 0.24f
                p.invulnTimer = 0.35f
                p.riposteWindowTimer = GameConstants.RIPOSTE_WINDOW
                p.energy = (p.energy + GameConstants.PARRY_ENERGY_GAIN).coerceAtMost(GameConstants.KAGE_MAX_ENERGY)
                p.outOfCombatTimer = 0f
                hitstopTimer = GameConstants.HITSTOP_PARRY
                p.strikeQueue.clear()
                fx.cue("aparo")
                fx.radialSparks(p.x + (if (p.facingRight) 0.7f else -0.7f), p.y + 1.1f, 14, 9f)
                addCameraShake(0.20f)
                spawnVfx(VfxKind.PARRY_RING, p.x + (if (p.facingRight) 0.7f else -0.7f), p.y + 1.05f, p.facingRight, 0.36f, colorArgb = 0xFF5DE7FFL)
                spawnVfx(VfxKind.FLOAT_TEXT, p.x, p.y + 2.2f, true, 0.85f, text = "APARO PERFEITO!", colorArgb = 0xFF5DE7FFL)

                if (attacker != null && attacker.behavior != EnemyBehavior.DEAD) {
                    attacker.behavior = EnemyBehavior.STAGGER
                    attacker.stateTimer = if (attacker.type == EnemyType.B01_ASH_GUARDIAN) 1.35f else 1.15f
                    attacker.vx = -knockDir * 3.5f
                }
                return true // Signals reflected/parried!
            } else {
                // Standard Guard Block (70% damage reduction)
                val reduced = (damage * GameConstants.GUARD_DAMAGE_MULT).toInt().coerceAtLeast(1)
                p.hp = (p.hp - reduced).coerceAtLeast(1)
                p.vx = knockDir * 3.0f
                p.invulnTimer = 0.25f
                p.outOfCombatTimer = 0f
                fx.cue("bloqueio")
                spawnVfx(VfxKind.FLOAT_TEXT, p.x, p.y + 2.0f, true, 0.65f, text = "BLOQUEIO -$reduced", colorArgb = 0xFFEDB965L)
                return false
            }
        }

        // Unblocked hit
        p.hp = (p.hp - damage).coerceAtLeast(if (training == null) 0 else 1)
        p.invulnTimer = GameConstants.KAGE_HURT_INVULN
        p.strikeQueue.clear()
        fx.cue("dano")
        p.outOfCombatTimer = 0f
        p.comboCount = 0
        addCameraShake(0.22f)
        fx.flash(FxFlash(FxSheet.EMBER_BURST, p.x - knockDir * 0.25f, p.y + 1.05f, 1.7f, 0.20f, knockDir > 0f))
        fx.emberSpray(p.x, p.y + 1.05f, knockDir, 12)
        if (attacker?.type == EnemyType.B01_ASH_GUARDIAN) fx.cue("pancada")
        spawnVfx(VfxKind.FLOAT_TEXT, p.x, p.y + 2.0f, true, 0.7f, text = "-$damage", colorArgb = 0xFFE05A5AL)

        if (p.hp <= 0) {
            p.action = KageAction.DEAD
            p.actionTimer = GameConstants.FALL_DURATION
            p.vx = knockDir * 2.5f
        } else {
            p.action = KageAction.HURT
            p.actionTimer = 0.24f
            p.vx = knockDir * 4.5f
        }
        return false
    }

    fun triggerBossPhase2Effects(boss: EnemyEntity) {
        addCameraShake(0.15f)
        showDialogue("Guardião de Cinzas", "O sino se parte em brasas. ETAPA II: desvie da investida e saia das marcas no chão!", 4.5f)
    }

    fun spawnProjectile(
        kind: ProjectileKind,
        x: Float,
        y: Float,
        vx: Float,
        damage: Int,
        fromPlayer: Boolean,
        life: Float,
        radius: Float,
        warn: Float = 0f,
        vy: Float = 0f
    ) {
        projectiles.add(
            ProjectileEntity(
                id = nextProjectileId++,
                kind = kind,
                x = x,
                y = y,
                vx = vx,
                damage = damage,
                fromPlayer = fromPlayer,
                life = life,
                maxLife = life,
                radius = radius,
                warn = warn,
                vy = vy
            )
        )
    }

    private fun updateProjectiles(dt: Float) {
        // An arrow sent back is added once the list has been gone through, never in the middle of it
        var returned: ProjectileEntity? = null
        val iter = projectiles.iterator()
        while (iter.hasNext()) {
            val proj = iter.next()
            proj.life -= dt
            if (proj.life <= 0f || !proj.active) {
                iter.remove()
                continue
            }

            proj.x += proj.vx * dt
            if (proj.kind == ProjectileKind.B01_SHOCKWAVE) {
                proj.y = ground.floor(proj.x, proj.y) + 0.32f
            }
            // An arrow shot from above or below keeps its line until something stops it
            if (proj.kind == ProjectileKind.E02_ARROW && phase != null) {
                proj.y += proj.vy * dt
                if (ground.floor(proj.x, proj.y + 0.3f) > proj.y + 0.05f || ground.slide(proj.x - proj.vx * dt, proj.x, proj.y - 0.4f, 0.05f, 0.5f) != proj.x) {
                    fx.emberSpray(proj.x, proj.y, if (proj.vx > 0f) -1f else 1f, 3)
                    iter.remove()
                    continue
                }
            }

            if (proj.kind == ProjectileKind.B01_ROCK) {
                proj.vy -= EnemyDirector.ROCK_GRAVITY * dt
                proj.y += proj.vy * dt
                val g = ground.floor(proj.x, proj.y)
                if (proj.y <= g + 0.25f) {
                    breakRock(proj.x, g + 0.2f)
                    addCameraShake(0.12f)
                    if (abs(player.x - proj.x) <= 0.95f && player.y - g <= 0.9f) applyDamageToPlayer(proj.damage, null, if (proj.vx >= 0f) 1f else -1f, parryable = false)
                    iter.remove()
                    continue
                }
            }

            if (proj.kind == ProjectileKind.B01_EMBER) {
                // Its shadow glows on the ground until it falls there
                val elapsed = proj.maxLife - proj.life
                if (elapsed >= proj.warn && !proj.triggered) {
                    proj.triggered = true
                    fx.flash(FxFlash(FxSheet.EMBER_SLAM, proj.x, proj.y, 1.9f, 0.30f))
                    fx.emberSpray(proj.x, proj.y + 0.2f, 1f, 2)
                    fx.emberSpray(proj.x, proj.y + 0.2f, -1f, 2)
                    fx.cue("brasa")
                    if (abs(player.x - proj.x) <= proj.radius + GameConstants.KAGE_HALF_WIDTH * 0.5f && player.y - proj.y <= 1.6f) applyDamageToPlayer(proj.damage, null, if (player.x >= proj.x) 1f else -1f, parryable = false)
                }
                continue
            }

            if (proj.kind == ProjectileKind.B01_ASH_PILLAR) {
                // First the ground glows; then it erupts
                val elapsed = proj.maxLife - proj.life
                if (elapsed >= proj.warn && elapsed - dt < proj.warn) {
                    fx.cue("coluna")
                    fx.embers(proj.x, proj.y, 1.6f, 7)
                    fx.emberSpray(proj.x, proj.y + 0.3f, 1f, 4)
                    fx.emberSpray(proj.x, proj.y + 0.3f, -1f, 4)
                }
                if (elapsed in proj.warn..(proj.warn + 0.46f) && !proj.triggered) {
                    if (abs(player.x - proj.x) <= proj.radius && abs(player.y - proj.y) <= 2.4f) {
                        proj.triggered = true
                        applyDamageToPlayer(proj.damage, null, if (player.x >= proj.x) 1f else -1f, parryable = false)
                    }
                }
                continue
            }

            if (proj.fromPlayer) {
                phase?.strike(this, proj.x, proj.y - 0.9f, if (proj.vx >= 0f) 1f else -1f, 0.6f, strong = true, lightning = proj.kind == ProjectileKind.KAGE_LIGHTNING_WAVE)
                for (e in enemies) {
                    if (e.behavior == EnemyBehavior.DEAD || proj.hitIds.contains(e.id)) continue
                    val eh = if (e.type == EnemyType.B01_ASH_GUARDIAN) 3.7f else 1.75f
                    val ew = if (e.type == EnemyType.B01_ASH_GUARDIAN) 1.2f else 0.55f
                    if (abs(e.x - proj.x) <= (proj.radius + ew) && proj.y in (e.y - 0.3f)..(e.y + eh + 0.3f)) {
                        proj.hitIds.add(e.id)
                        val push = if (proj.vx >= 0f) 1f else -1f
                        damageEnemy(e, proj.damage, push, isHeavy = true)
                        SwordCombatController.projectileHit(this, e, push)
                        player.comboCount++
                        player.comboDisplayTimer = 2.6f
                    }
                }
            } else {
                // Enemy projectile vs Kage
                val kageCenterY = player.y + GameConstants.KAGE_HEIGHT * 0.52f
                val verticalHit = if (proj.kind == ProjectileKind.B01_SHOCKWAVE) {
                    // Low shockwave can be jumped cleanly!
                    player.y <= proj.y + 0.42f
                } else if (proj.kind == ProjectileKind.B01_BELL_RING) {
                    true                                        // taller than any jump
                } else {
                    abs(kageCenterY - proj.y) <= 0.92f
                }

                if (abs(player.x - proj.x) <= (proj.radius + GameConstants.KAGE_HALF_WIDTH) && verticalHit) {
                    val knockDir = if (proj.vx >= 0f) 1f else -1f
                    val parried = applyDamageToPlayer(proj.damage, null, knockDir, parryable = proj.kind == ProjectileKind.E02_ARROW || proj.kind == ProjectileKind.B01_BELL_RING || proj.kind == ProjectileKind.B01_ROCK)
                    if (parried && proj.kind == ProjectileKind.E02_ARROW) {
                        // Reflect arrow right back!
                        proj.vx = -proj.vx * 1.35f
                        proj.life = 1.2f
                        proj.hitIds.clear()
                        returned = ProjectileEntity(
                            id = nextProjectileId++,
                            kind = ProjectileKind.KAGE_LIGHTNING_WAVE,
                            x = proj.x,
                            y = proj.y,
                            vx = proj.vx,
                            damage = 18,
                            fromPlayer = true,
                            life = 1.0f,
                            maxLife = 1.0f,
                            radius = 0.6f
                        )
                        proj.active = false
                    } else {
                        if (proj.kind == ProjectileKind.B01_ROCK) breakRock(proj.x, proj.y)
                        // Whoever dashes through the ring is through it
                        proj.active = proj.kind == ProjectileKind.B01_BELL_RING && !parried && player.invulnTimer > 0f && player.action == KageAction.DASH
                    }
                }
            }
        }
        returned?.let { projectiles.add(it) }
    }

    private fun breakRock(x: Float, y: Float) {
        fx.flash(FxFlash(FxSheet.EMBER_BURST, x, y + 0.2f, 1.9f, 0.20f, behind = true))
        fx.flash(FxFlash(FxSheet.SLAM, x, ground.floor(x, y), 2.2f, 0.26f, strength = 0.7f))
        fx.shards(x, y + 0.2f, 9)
        fx.cue("pedra")
    }

    private fun updateZonesAndStory(dt: Float) {
        val px = player.x
        currentZone = when {
            px < GameConstants.Z01_END -> ZoneId.Z01
            px < GameConstants.Z02_END -> ZoneId.Z02
            px < GameConstants.Z03_END -> ZoneId.Z03
            else -> ZoneId.Z04
        }

        if (!playedZ02Beat && currentZone == ZoneId.Z02) {
            playedZ02Beat = true
            showDialogue("Taro", "“A ponte caiu. A ferreira ainda está viva.”", 4.8f)
        }
        if (!playedZ03Beat && currentZone == ZoneId.Z03) {
            playedZ03Beat = true
            showDialogue("Nami", "Moinho das águas — procure o registro R01 junto à ponte.", 4.5f)
        }

        // Checkpoint shrine in Z04
        if (!checkpointReached && px >= GameConstants.CHECKPOINT_X) {
            checkpointReached = true
            player.hp = player.maxHp
            player.energy = player.energy.coerceAtLeast(50f)
            player.healCharges = GameConstants.HEAL_MAX_CHARGES
            checkpointLitAt = worldTime
            fx.cue("acende")
            fx.radialSparks(GameConstants.CHECKPOINT_X, GameConstants.groundElevationAt(GameConstants.CHECKPOINT_X) + 1.2f, 16, 5f)
            showToast("CHECKPOINT ATIVADO · VIDA E FRASCOS RESTAURADOS", 3.5f)
        }

        wakeBoss()
    }

    /** The arena closes as soon as Kage is well inside. */
    private fun wakeBoss() {
        val px = player.x
        val boss = enemies.firstOrNull { it.type == EnemyType.B01_ASH_GUARDIAN }
        if (boss != null && boss.behavior != EnemyBehavior.DEAD && !bossArenaLocked && px >= GameConstants.BOSS_ARENA_TRIGGER_X) {
            bossArenaLocked = true
            bossSeenAt = worldTime
            if (!playedBossBeat) {
                playedBossBeat = true
                showDialogue("Santuário do Sino", "O Guardião de Cinzas desperta! Salte a onda rasteira, apare o anel do sino e bata com o núcleo exposto.", 5.2f)
            }
        }
    }

    private fun updateCamera(dt: Float) {
        val halfW = viewportWorldWidth * 0.5f
        val targetX = if (bossArenaLocked) {
            // Wide arena framing showing both Kage and Boss B01
            val boss = enemies.firstOrNull { it.type == EnemyType.B01_ASH_GUARDIAN }
            val mid = if (boss != null) (player.x * 0.55f + boss.x * 0.45f) else if (training != null) (player.x * 0.55f + Training.CENTER * 0.45f) else 85.0f
            mid.coerceIn(GameConstants.BOSS_ARENA_MIN_X + halfW * 0.85f, GameConstants.BOSS_ARENA_MAX_X - halfW * 0.85f)
        } else {
            val lead = if (player.facingRight) 2.2f else -1.6f
            // In a closed fight the picture stays with the fight
            val lock = phase?.lock
            if (lock != null && lock.endInclusive - lock.start < viewportWorldWidth + 2f) framed((lock.start + lock.endInclusive) * 0.5f, halfW)
            else framed(player.x + lead, halfW)
        }
        val smooth = (6.5f * dt).coerceIn(0f, 1f)
        cameraX += (targetX - cameraX) * smooth
        if (phase?.room?.street == false) frameHeight((4.2f * dt).coerceIn(0f, 1f))
    }

    private fun framed(x: Float, halfW: Float): Float {
        val left = (if (phase == null) 0f else ground.minX) + halfW
        val right = ground.maxX - halfW
        return if (left > right) (left + right) * 0.5f else x.coerceIn(left, right)
    }

    /** The floor the picture is settled on. A jump doesn't move it; another floor does. */
    private var lookAt = 0f

    private fun frameHeight(smooth: Float) {
        val p = player
        val room = phase!!.room
        if (p.onGround || p.action == KageAction.CLIMB || p.action == KageAction.LEDGE) lookAt = p.y
        else if (p.y < lookAt - 0.6f) lookAt = p.y
        else if (p.y > lookAt + 3.4f) lookAt = p.y - 3.4f
        val goal = lookAt.coerceIn(room.lowest, room.highest)
        cameraY += (goal - cameraY) * smooth
    }

    private fun frameRoom(smooth: Float) {
        cameraX = framed(player.x + if (player.facingRight) 2.2f else -1.6f, viewportWorldWidth * 0.5f)
        if (phase?.room?.street == true) cameraY = 0f else frameHeight(smooth)
    }

    private fun updateVfx(dt: Float) {
        val iter = vfxList.iterator()
        while (iter.hasNext()) {
            val v = iter.next()
            v.age += dt
            if (v.kind == VfxKind.FLOAT_TEXT) {
                v.y += 1.0f * dt
            }
            if (v.age >= v.duration) {
                iter.remove()
            }
        }
    }

    fun spawnVfx(
        kind: VfxKind,
        x: Float,
        y: Float,
        facingRight: Boolean,
        duration: Float,
        text: String = "",
        colorArgb: Long = 0xFF5DE7FFL
    ) {
        vfxList.add(VfxEvent(kind, x, y, facingRight, 0f, duration, text, colorArgb))
    }

    fun addCameraShake(amount: Float) {
        cameraShake = (cameraShake + amount).coerceAtMost(0.45f)
    }

    fun showDialogue(speaker: String, text: String, durationSec: Float) {
        dialogueBanner = DialogueBanner(speaker, text, durationSec)
    }

    fun showToast(text: String, durationSec: Float) {
        statusToast = text
        statusToastTimer = durationSec
    }

    fun isInCombat(): Boolean {
        // The trees in front stay thin until the Guardian has come apart
        return won || enemies.any {
            it.behavior != EnemyBehavior.DEAD && abs(it.x - player.x) < 7.5f && (phase == null || (abs(it.y - player.y) < 4f && it.behavior != EnemyBehavior.IDLE))
        } || phase?.fight != null
    }

    fun buildHudSnapshot(): HudSnapshot {
        val boss = enemies.firstOrNull { it.type == EnemyType.B01_ASH_GUARDIAN }
        val nearR01 = phase == null && !r01Collected && abs(player.x - GameConstants.R01_WORLD_X) < 1.9f
        val defeated = enemies.count { it.behavior == EnemyBehavior.DEAD }
        val canLauncher = player.onGround &&
            (player.action == KageAction.ATTACK_1 || player.action == KageAction.ATTACK_2)
        return HudSnapshot(
            hp = player.hp,
            maxHp = player.maxHp,
            energy = player.energy,
            maxEnergy = GameConstants.KAGE_MAX_ENERGY,
            healCharges = player.healCharges,
            fps = measuredFps,
            zone = currentZone,
            comboCount = player.comboCount,
            lastMoveName = player.lastMoveName,
            isAirborne = !player.onGround,
            canLauncher = canLauncher,
            canRiposte = player.riposteWindowTimer > 0f,
            dashReady = player.dashCooldown <= 0f,
            powerReady = player.powerCooldown <= 0f && player.energy >= style.powerCost,
            hasPower = power != KagePower.NONE,
            parryReady = player.parryCooldown <= 0f,
            bossActive = bossArenaLocked && boss != null && boss.behavior != EnemyBehavior.DEAD,
            bossHp = boss?.hp ?: 0,
            bossMaxHp = boss?.maxHp ?: GameConstants.B01_MAX_HP,
            bossPhase = boss?.bossPhase ?: 1,
            bossStaggered = boss?.behavior == EnemyBehavior.STAGGER,
            checkpointReached = checkpointReached,
            r01Collected = r01Collected,
            nearR01 = nearR01,
            prompt = phase?.prompt,
            roomName = phase?.room?.name.orEmpty(),
            roomId = phase?.room?.id.orEmpty(),
            flasks = phase?.flasks ?: GameConstants.HEAL_MAX_CHARGES,
            inPhase = phase != null,
            playedSeconds = phase?.seconds ?: 0f,
            falls = phase?.falls ?: 0,
            dialogue = dialogueBanner,
            statusToast = statusToast,
            defeatedCount = defeated,
            totalEnemies = enemies.size + if (phase == null) EnemyDirector.waiting(difficulty, enemies) else 0,
            highBrightness = highBrightness,
            difficulty = difficulty,
            movesSeen = training?.let { t -> MoveGuide.of(style).count { it.action in t.seen } } ?: 0,
            showing = training?.showing?.titleFor(style),
            training = training != null,
            screenMode = screenMode
        )
    }

    private fun moveTowards(current: Float, target: Float, maxDelta: Float): Float {
        return when {
            abs(target - current) <= maxDelta -> target
            target > current -> current + maxDelta
            else -> current - maxDelta
        }
    }
}

/** World units between one ghost of the dash and the next. */
private const val BOSS_SEEN = 1.8f
private const val GHOST_EVERY = 0.95f
