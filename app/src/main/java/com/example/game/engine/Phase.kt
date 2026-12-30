package com.example.game.engine

import com.example.game.model.*
import kotlin.math.abs

/**
 * The phase being played: which room Kage is in, what has happened so far, the fights that close the way,
 * what can be used or broken, the lanterns that save, and the scenes. All of it comes from the [Level] file.
 */
class Phase(val level: Level, private val keeper: SaveKeeper) {
    /** Everything that has happened: levers pulled, walls broken, fights won, things found. */
    val flags = HashSet<String>()
    var room: Room = level.first
        private set
    lateinit var state: RoomState
        private set
    lateinit var ground: Ground
        private set

    /** When each thing was used, broken or opened, by the clock of the world. For the pictures. */
    val since = HashMap<String, Float>()
    var seconds = 0f
        private set
    var falls = 0
        private set
    /** How long each room took, all visits together. */
    val roomSeconds = LinkedHashMap<String, Float>()

    // The fight that is on, and which wave
    var fight: Encounter? = null
        private set
    private var wave = 0
    private var keepSoon = false
    private var waveWait = 0f
    private val waveIds = HashSet<Int>()

    /** 1 is black. Goes up before a change of room and down after it. */
    var fade = 1f
        private set
    private var leaving: (() -> Unit)? = null

    /** Whether the pictures of a room are there to be shown. Until they are, everything waits in the dark. */
    var shown: (Room) -> Boolean = { true }
    val waiting: Boolean get() = !shown(room)
    private var safeX = 0f
    private var safeY = 0f

    /** What the use button does here, or null. */
    var prompt: String? = null
        private set
    private var usable: Thing? = null
    private var doorway: Exit? = null
    private var hintAt = -99f
    private var nextFoe = FIRST_OF_WAVE

    val hasPower: Boolean get() = POWER in flags
    val flasks: Int get() = GameConstants.HEAL_MAX_CHARGES + flags.count { it.startsWith(FLASK) }
    val lock: ClosedFloatingPointRange<Float>? get() = fight?.takeIf { it.closes }?.let { it.from..it.to }

    // ---------------------------------------------------------------- coming and going

    fun begin(engine: KageGameEngine, saved: SavedGame?) {
        flags.clear()
        saved?.let { flags.addAll(it.flags) }
        seconds = saved?.seconds ?: 0f
        falls = saved?.falls ?: 0
        val start = saved?.let { s -> level.rooms.firstOrNull { it.id == s.room } } ?: level.first
        enter(engine, start, saved?.x ?: start.startX, saved?.y ?: start.startY, fresh = true)
    }

    /** Down and back at the last lantern, with everything as it was then. */
    fun again(engine: KageGameEngine) {
        val back = keeper.load()
        val played = seconds
        val fell = falls + 1
        begin(engine, back)
        seconds = played
        falls = fell
    }

    fun jumpTo(engine: KageGameEngine, id: String) {
        flags.clear()
        // Whoever starts further on has already done what came before
        for (r in level.rooms) {
            if (r.id == id) break
            r.encounters.forEach { flags.add(it.id) }
            r.things.filter { it.gives.isNotEmpty() && !it.gives.startsWith(FLASK) }.forEach { flags.add(it.gives) }
            if (r.lantern != null) flags.add(LANTERN + r.id)
            for (scene in r.exits.map { it.scene } + r.scene) if (scene.isNotEmpty()) {
                flags.add(SCENE + scene)
                flags.addAll(level.scenes[scene]?.gives.orEmpty())
            }
        }
        val r = level.room(id)
        enter(engine, r, r.startX, r.startY, fresh = true)
    }

    private fun enter(engine: KageGameEngine, next: Room, x: Float, y: Float?, fresh: Boolean) {
        val changed = !fresh || !::state.isInitialized || next !== room
        room = next
        state = RoomState(next, flags)
        ground = if (next.street) ShrineGround(next.minX, next.maxX) else RoomGround(next, state)
        fight = null
        waveIds.clear()
        prompt = null
        usable = null
        doorway = null
        leaving = null
        fade = 1f
        engine.settle(this, x, y ?: ground.floor(x, 500f, 0f), whole = fresh)
        safeX = engine.player.x
        safeY = engine.player.y
        next.foes.forEachIndexed { k, f ->
            if (key(k) !in flags) engine.enemies.add(newFoe(engine, f, 100 + k))
        }
        // Every new room is a place to go on from. The lanterns also give life and flasks back
        if (changed && !fresh) keep(engine, engine.player.x)
        val scene = next.scene
        if (scene.isNotEmpty() && SCENE + scene !in flags) play(engine, scene)
        else if (changed && next.name.isNotEmpty()) engine.showToast(next.name.uppercase(), 2.6f)
    }

    private fun key(k: Int) = "x:${room.id}:$k"

    private fun newFoe(engine: KageGameEngine, f: Foe, id: Int): EnemyEntity {
        val life = engine.difficulty.lifeOf(EnemyDirector.baseLife(f.type))
        return EnemyEntity(id = id, type = f.type, zone = room.zone, x = f.x, y = ground.floor(f.x, f.y ?: 500f, 0.3f), facingRight = engine.player.x > f.x, hp = life, maxHp = life)
    }

    private fun play(engine: KageGameEngine, id: String) {
        flags.add(SCENE + id)
        val script = level.scenes[id] ?: return
        engine.watch(ScenePlayer(script))
    }

    /** The scene is over: what it gives, and where it leads. */
    fun sceneOver(engine: KageGameEngine, script: SceneScript) {
        flags.addAll(script.gives)
        if (script.to.isNotEmpty()) {
            val next = level.room(script.to)
            enter(engine, next, script.atX, null, fresh = false)
            engine.player.hp = engine.player.maxHp
            engine.player.healCharges = flasks
            keep(engine, script.atX)
        } else if (END in flags) engine.phaseOver()
        else fade = 1f
    }

    fun bossFell(engine: KageGameEngine) {
        flags.add(BOSS)
        val scene = room.exits.firstOrNull { it.scene.isNotEmpty() }?.scene
        if (scene != null) play(engine, scene)
    }

    private fun keep(engine: KageGameEngine, x: Float) = keeper.save(SavedGame(room.id, x, HashSet(flags), engine.difficulty, seconds, falls, engine.player.y))

    // ---------------------------------------------------------------- every frame

    /** Before Kage moves: the planks go, and carry whoever stands on them. */
    fun before(engine: KageGameEngine, dt: Float) {
        val p = engine.player
        seconds += dt
        roomSeconds[room.id] = (roomSeconds[room.id] ?: 0f) + dt
        val under = if (p.onGround) (ground as? RoomGround)?.plankUnder(p.x, p.y) else null
        state.update(dt, under)
        if (under != null && under.solid) {
            p.x += under.dx
            p.y = under.y
        }
    }

    fun after(engine: KageGameEngine, dt: Float) {
        val p = engine.player
        if (leaving != null) {
            fade = (fade + dt / FADE).coerceAtMost(1f)
            if (fade >= 1f) leaving!!.invoke().also { leaving = null }
            return
        }
        fade = (fade - dt / FADE).coerceAtLeast(0f)
        if (p.action == KageAction.DEAD) return
        if (p.y < room.bottom) return fell(engine)
        if (p.onGround && ground.floor(p.x - 0.8f, p.y) > p.y - 0.6f && ground.floor(p.x + 0.8f, p.y) > p.y - 0.6f && (ground as? RoomGround)?.plankUnder(p.x, p.y) == null) {
            safeX = p.x
            safeY = p.y
        }
        for (e in engine.enemies) if (e.id in 100..999 && e.behavior == EnemyBehavior.DEAD) flags.add(key(e.id - 100))
        fights(engine, dt)
        lines(engine)
        lantern(engine)
        things(engine)
        doors(engine)
    }

    private fun lines(engine: KageGameEngine) {
        val p = engine.player
        for (l in room.lines) {
            if (l.id in flags || abs(p.x - l.x) > 1.2f || (l.y != null && abs(p.y - l.y) > 2f) || !state.has(l.needs)) continue
            if (engine.talking) return
            flags.add(l.id)
            if (l.who.isEmpty()) engine.showToast(l.text, l.seconds) else engine.showDialogue(l.who, "“${l.text}”", l.seconds)
            return
        }
    }

    private fun lantern(engine: KageGameEngine) {
        val x = room.lantern ?: return
        val p = engine.player
        val lit = LANTERN + room.id
        if (lit in flags || abs(p.x - x) > 1.1f || !p.onGround || fight != null) return
        flags.add(lit)
        since[lit] = engine.worldTime
        p.hp = p.maxHp
        p.energy = p.energy.coerceAtLeast(50f)
        p.healCharges = flasks
        keep(engine, x)
        engine.fx.cue("acende")
        engine.fx.radialSparks(x, ground.floor(x, p.y) + 1.2f, 16, 5f)
        engine.showToast("PROGRESSO SALVO · VIDA E FRASCOS RESTAURADOS", 3.2f)
    }

    // ---------------------------------------------------------------- fights

    private fun fights(engine: KageGameEngine, dt: Float) {
        val p = engine.player
        val now = fight
        if (keepSoon && p.onGround) {
            keepSoon = false
            keep(engine, p.x)
        }
        if (now == null) {
            for (f in room.encounters) {
                if (f.id in flags || !state.has(f.needs) || p.x < minOf(f.startsAt, f.to) || p.x > f.to || (f.y != null && abs(p.y - f.y) > 2.2f)) continue
                fight = f
                wave = 0
                waveWait = 0.25f
                waveIds.clear()
                return
            }
            return
        }
        gather(engine, now, dt)
        if (waveIds.isNotEmpty() && engine.enemies.any { it.id in waveIds && it.behavior != EnemyBehavior.DEAD }) return
        // Whoever came along with the wave has to fall too before the way opens
        if (wave >= now.waves.size) {
            if (engine.enemies.any { it.behavior != EnemyBehavior.DEAD && it.reinforcement > 0 && abs(it.x - p.x) < 14f }) return
            flags.add(now.id)
            fight = null
            // What was won stays won: a fall further on doesn't bring this fight back
            if (p.onGround) keep(engine, p.x) else keepSoon = true
            return
        }
        waveWait -= dt
        if (waveWait > 0f) return
        waveIds.clear()
        for ((k, f) in now.waves[wave].withIndex()) {
            // On the floor where the fight is, unless the file says another
            val e = newFoe(engine, if (f.y != null) f else Foe(f.type, f.x, p.floorY + 1.2f), nextFoe++)
            waveIds.add(e.id)
            e.hunts = true
            e.leads = k == 0
            EnemyDirector.riseFromAsh(engine, e)
        }
        wave++
        waveWait = 0.8f
    }

    /** Nobody of a closed fight stays where Kage can't reach: not thrown past the barrier, not fallen to another floor. */
    private fun gather(engine: KageGameEngine, now: Encounter, dt: Float) {
        if (!now.closes) return
        val p = engine.player
        for (e in engine.enemies.toList()) {
            if (e.behavior == EnemyBehavior.DEAD || (e.id !in waveIds && e.reinforcement == 0)) continue
            val inside = e.x.coerceIn(now.from + 0.5f, now.to - 0.5f)
            if (inside != e.x && abs(inside - e.x) < 1.5f) e.x = inside
            val away = abs(e.floorY - p.floorY) > 2.4f || inside != e.x
            e.astray = if (away) e.astray + dt else 0f
            if (e.astray > 4f) {
                e.astray = 0f
                e.x = (p.x + (if (e.x > p.x) 4f else -4f)).coerceIn(now.from + 0.8f, now.to - 0.8f)
                e.y = ground.floor(e.x, p.floorY + 1.2f, 0.3f)
                e.floorY = e.y
                EnemyDirector.riseFromAsh(engine, e)
            }
        }
    }

    // ---------------------------------------------------------------- things to use and to break

    private fun things(engine: KageGameEngine) {
        val p = engine.player
        usable = null
        prompt = null
        for (t in room.things) {
            when (t.kind) {
                "frasco" -> if (t.gives !in flags && near(p, t, 0.9f)) {
                    flags.add(t.gives)
                    p.healCharges = (p.healCharges + 1).coerceAtMost(flasks)
                    engine.fx.cue("acende")
                    engine.fx.healing(p.x, p.y, 0.9f)
                    engine.showToast("MAIS UM FRASCO DE CURA", 3f)
                }
                "nami" -> if (t.id !in since && abs(p.x - t.x) < 3.2f && abs(p.y - (t.y ?: p.y)) < 3f && state.has(t.needs)) since[t.id] = engine.worldTime
                // Opens by itself once what it asks for has happened
                "portao" -> if (t.id !in flags && t.needs.isNotEmpty() && state.has(t.needs)) {
                    val at = since.getOrPut(t.id) { engine.fx.cue("pedra"); engine.addCameraShake(0.10f); engine.worldTime }
                    if (engine.worldTime - at > OPENING) flags.add(t.id)
                }
                "alavanca", "lanterna", "registro", "nucleo" -> if (t.gives !in flags && near(p, t, 1.15f) && state.has(t.needs) && p.onGround) usable = t
            }
        }
        doorway = room.exits.firstOrNull { it.door && abs(p.x - it.x) < 1.0f && abs(p.y - (it.y ?: p.y)) < 1.2f && p.onGround && state.has(it.needs) }
        val t = usable
        prompt = when {
            fight?.closes == true && t?.kind != "alavanca" -> null
            t != null -> when (t.kind) { "alavanca" -> "PUXAR"; "lanterna" -> "ACENDER"; else -> "PEGAR" }
            doorway != null -> "ENTRAR"
            else -> ladderHere(engine)?.let { if (it > 0) "SUBIR" else "DESCER" }
        }
    }

    /** At the foot of a ladder 1, at its head -1, elsewhere null. For whoever plays with buttons that have no up and down. */
    private fun ladderHere(engine: KageGameEngine): Int? {
        val p = engine.player
        if (!p.onGround || (p.action != KageAction.IDLE && p.action != KageAction.RUN)) return null
        val l = room.ladders.firstOrNull { abs(it.x - p.x) < 0.60f && p.y > it.y0 - 0.2f && p.y < it.y1 + 0.2f } ?: return null
        return if (p.y < l.y1 - 1f) 1 else -1
    }

    /** Where a thing stands. What can be broken stands under its own block, not on it. */
    fun footOf(t: Thing): Float = t.y ?: room.blocks.firstOrNull { it.id == t.id }?.y0 ?: ground.floor(t.x, 500f)

    private fun near(p: PlayerState, t: Thing, reach: Float) = abs(p.x - t.x) < reach && abs(p.y - footOf(t)) < 1.5f

    /** The use button. True when there was something to use. */
    fun use(engine: KageGameEngine): Boolean {
        if (prompt == null) return false
        val p = engine.player
        val t = usable
        if (t != null) {
            flags.add(t.gives)
            since[t.id] = engine.worldTime
            p.facingRight = if (t.kind == "alavanca") !t.turned else t.x >= p.x
            if (t.kind == "alavanca") {
                p.x = t.x + (if (t.turned) ARM else -ARM)
                engine.act(KageAction.USE_LEVER, LEVER)
                engine.fx.cue("bloqueio")
            } else {
                engine.act(KageAction.PICK_UP, PICK)
                engine.fx.cue("acende")
                engine.fx.radialSparks(t.x, p.y + 1.0f, 12, 4f)
            }
            if (t.text.isNotEmpty()) engine.showDialogue(t.who.ifEmpty { "Kage" }, "“${t.text}”", 6f)
            if (t.kind == "registro") {
                engine.r01Collected = true
                engine.showToast("REGISTRO R01 COLETADO", 2.8f)
                keep(engine, p.x)
            }
            return true
        }
        val d = doorway
        if (d != null) go(engine, d) else engine.input.climbs = ladderHere(engine) ?: return false
        return true
    }

    private fun doors(engine: KageGameEngine) {
        val p = engine.player
        if (fight?.closes == true || engine.bossArenaLocked) return
        for (d in room.exits) {
            if (d.door || d.to.isEmpty() || !state.has(d.needs) || (d.y != null && abs(p.y - d.y) > 2.5f)) continue
            if (if (d.right) p.x >= d.x else p.x <= d.x) return go(engine, d)
        }
    }

    private fun go(engine: KageGameEngine, d: Exit) {
        if (leaving != null) return
        engine.player.invulnTimer = 2f
        leaving = {
            if (d.to == END) {
                flags.add(END)
                keep(engine, engine.player.x)
                if (END in level.scenes) play(engine, END) else engine.phaseOver()
            } else enter(engine, level.room(d.to), d.atX, d.atY, fresh = false)
        }
    }

    /** Into a pit or the water: a little harm, and back on the bank. */
    private fun fell(engine: KageGameEngine) {
        engine.player.invulnTimer = 2f
        engine.fx.cue("dano")
        leaving = {
            engine.putDown(safeX, safeY)
            engine.player.hp = (engine.player.hp - FALL_HARM).coerceAtLeast(1)
            fade = 1f
        }
    }

    /** A cut of the sword, or the wave of lightning, against what can be broken. */
    fun strike(engine: KageGameEngine, x: Float, y: Float, dir: Float, reach: Float, strong: Boolean, lightning: Boolean = false) {
        for (t in room.things) {
            if (t.id in flags || t.kind !in BREAKABLE) continue
            val ty = footOf(t)
            val gap = (t.x - x) * dir
            if (gap < -0.8f || gap > reach + 0.5f * t.wide.coerceAtLeast(0.8f) || y > ty + t.tall + 0.6f || y + 1.8f < ty) continue
            val breaks = when (t.kind) { "caixa" -> true; "raizes" -> lightning; else -> strong || lightning }
            engine.fx.shards(t.x - dir * 0.3f, ty + 0.8f, if (breaks) 12 else 3)
            if (!breaks) {
                engine.fx.cue("bloqueio")
                if (engine.worldTime - hintAt > 4f) {
                    hintAt = engine.worldTime
                    engine.showToast(if (t.kind == "raizes") "SÓ O CORTE RELÂMPAGO ABRE ESTA PASSAGEM" else "SÓ UM GOLPE PESADO QUEBRA ISTO", 2.4f)
                }
                continue
            }
            flags.add(t.id)
            since[t.id] = engine.worldTime
            engine.fx.cue("pancada")
            engine.fx.flash(FxFlash(FxSheet.SLAM, t.x, ty, 2.6f, 0.28f, strength = 0.7f))
            engine.addCameraShake(if (t.kind == "caixa") 0.06f else 0.18f)
            if (t.kind == "caixa" && engine.player.hp < engine.player.maxHp) {
                engine.player.hp = (engine.player.hp + CRATE_LIFE).coerceAtMost(engine.player.maxHp)
                engine.spawnVfx(VfxKind.FLOAT_TEXT, t.x, ty + 1.4f, true, 0.7f, "+$CRATE_LIFE HP", 0xFF5AE0A8L)
            }
        }
    }

    companion object {
        const val FIRST_OF_WAVE = 1000
        const val POWER = "poder"
        const val BOSS = "chefe"
        const val END = "fim"
        const val LANTERN = "salvo:"
        const val SCENE = "cena:"
        const val FLASK = "frasco:"
        const val OPENING = 1.4f
        const val LEVER = 0.85f
        const val PICK = 0.75f
        /** From the middle of Kage to the foot of the lever, in the drawing where he pulls it. */
        private const val ARM = 0.88f
        private const val FADE = 0.30f
        private const val FALL_HARM = 12
        private const val CRATE_LIFE = 8
        val BREAKABLE = setOf("caixa", "barricada", "raizes")
    }
}

/** A scene that is running. It goes on when the player asks. */
class ScenePlayer(val script: SceneScript) {
    var shot = 0
        private set
    var line = 0
        private set
    /** Seconds in this shot, and since this line came up. */
    var clock = 0f
        private set
    var lineClock = 0f
        private set
    var over = script.shots.isEmpty()
        private set
    val now: SceneScript.Shot get() = script.shots[shot.coerceAtMost(script.shots.lastIndex)]
    val said: SceneScript.Said? get() = now.lines.getOrNull(line)

    fun update(dt: Float) {
        clock += dt
        lineClock += dt
        // A shot without words goes by on its own
        if (now.lines.isEmpty() && clock > 3.2f) next()
    }

    fun next() {
        lineClock = 0f
        if (line + 1 < now.lines.size) line++
        else if (shot + 1 < script.shots.size) { shot++; line = 0; clock = 0f }
        else over = true
    }

    fun skip() { over = true }
}
