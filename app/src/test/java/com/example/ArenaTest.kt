package com.example

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import com.example.game.assets.KageLook
import com.example.game.engine.KageGameEngine
import com.example.game.engine.Training
import com.example.game.engine.TrainingOptions
import com.example.game.model.*
import com.example.game.render.BodyShapes
import org.junit.Assert.*
import org.junit.Test

class ArenaTest {
    private fun arena(options: TrainingOptions = TrainingOptions(), mode: Difficulty = Difficulty.EASY): Pair<KageGameEngine, Training> {
        val engine = KageGameEngine()
        engine.chooseDifficulty(mode)
        val arena = Training(options)
        engine.startTraining(arena)
        return engine to arena
    }

    private fun KageGameEngine.run(seconds: Float, each: () -> Unit = {}) = repeat((seconds * 60f).toInt()) { stepFrame(1f / 60f); each() }

    @Test
    fun everyMoveOfTheListComesOutWhenShown() {
        for (mode in Difficulty.entries) for (slow in listOf(false, true)) for (move in MoveGuide.entries) {
            val (engine, arena) = arena(TrainingOptions(slow = slow), mode)
            engine.style = if (move == MoveGuide.AXE) KageStyle.THUNDER else KageStyle.ARMOUR
            arena.show(engine, move)
            var out = false
            engine.run(30f) { if (engine.player.action == move.action) out = true }
            assertTrue("$move in $mode, slow=$slow", out)
            assertNull("$move never ends", arena.showing)
        }
    }

    @Test
    fun theListHasEverySwordMove() {
        val listed = MoveGuide.entries.map { it.action }
        for (a in KageAction.entries) if (SwordMoves.of(a) != null) assertTrue("$a", a in listed)
        assertEquals(listed.size, listed.toSet().size)
    }

    @Test
    fun kageNeverFallsAndEnemiesNeverEnd() {
        for (foe in EnemyType.entries) {
            val (engine, _) = arena(TrainingOptions(foe = foe, count = if (foe == EnemyType.B01_ASH_GUARDIAN) 1 else 3, strikes = true), Difficulty.HARD)
            var hurt = false
            engine.run(40f) {
                if (engine.player.hp < engine.player.maxHp) hurt = true
                assertTrue(engine.player.hp > 0)
                assertEquals(ScreenMode.PLAYING, engine.screenMode)
            }
            assertTrue("$foe should strike", hurt)
        }
    }

    @Test
    fun withNormalLifeTheFallenComeBack() {
        for (foe in EnemyType.entries) {
            val (engine, _) = arena(TrainingOptions(foe = foe, endless = false))
            val e = engine.enemies[0]
            engine.damageEnemy(e, 9999, 1f, isHeavy = true)
            assertEquals(EnemyBehavior.DEAD, e.behavior)
            engine.run(5f)
            assertEquals(1, engine.enemies.size)
            assertEquals(engine.enemies[0].maxHp, engine.enemies[0].hp)
            assertTrue(engine.bossArenaLocked)
            assertEquals(ScreenMode.PLAYING, engine.screenMode)
        }
    }

    @Test
    fun enemiesToldToStandStillNeverStrike() {
        val (engine, _) = arena(TrainingOptions(count = 3), Difficulty.HARD)
        engine.run(20f) {
            if (engine.player.strikeQueue.next == null) engine.input.attackPressed = true
            assertTrue(engine.enemies.none { it.behavior == EnemyBehavior.TELEGRAPH || it.behavior == EnemyBehavior.ATTACK })
        }
        assertEquals(engine.player.maxHp, engine.player.hp)
    }

    @Test
    fun threeAttackersStayApartAndTakeTurns() {
        val (engine, _) = arena(TrainingOptions(count = 3, strikes = true))
        val struck = mutableSetOf<Int>()
        var together = 0
        engine.run(30f) {
            // Moves back and forth, as anybody would
            engine.input.moveRight = (engine.worldTime % 6f) < 0.6f
            engine.input.moveLeft = (engine.worldTime % 6f) in 3f..3.6f
            for (e in engine.enemies) if (e.behavior == EnemyBehavior.ATTACK) struck.add(e.id)
            val x = engine.enemies.map { it.x }.sorted()
            if (x[1] - x[0] < 0.4f || x[2] - x[1] < 0.4f) together++
        }
        assertTrue("only $struck struck", struck.size >= 2)
        assertTrue("together in $together of 1800 frames", together < 360)
    }

    @Test
    fun thePlayersThumbTakesOverTheShow() {
        val (engine, arena) = arena()
        arena.show(engine, MoveGuide.THUNDER)
        engine.run(0.6f)
        assertNotNull(arena.showing)
        engine.input.jumpPressed = true
        engine.stepFrame(1f / 60f)
        assertNull(arena.showing)
    }

    @Test
    fun theStageKnowsNothingOfTheArena() {
        val (engine, _) = arena()
        engine.run(2f)
        engine.resetStage(ZoneId.Z01, keepTitle = false)
        assertNull(engine.training)
        assertFalse(engine.bossArenaLocked)
        assertEquals(9, engine.enemies.size)
        engine.applyDamageToPlayer(9999, null, 1f, parryable = false)
        engine.run(2f)
        assertEquals(ScreenMode.DEFEAT, engine.screenMode)
    }

    private class Picture(val name: String) : ImageBitmap {
        override val width = 260
        override val height = 210
        override val colorSpace: ColorSpace = ColorSpaces.Srgb
        override val hasAlpha = true
        override val config = ImageBitmapConfig.Argb8888
        override fun readPixels(buffer: IntArray, startX: Int, startY: Int, width: Int, height: Int, bufferOffset: Int, stride: Int) = Unit
        override fun prepareToDraw() = Unit
    }

    @Test
    fun aFolderOfDrawingsBecomesAnotherKage() {
        fun set(name: String, n: Int) = List(n) { Picture("base_${name}_$it") }
        val base = KageLook(
            "atual", "ATUAL", set("idle", 4), set("run", 8), set("jump", 6), set("atk1", 4), set("atk2", 4), set("atk3", 4), set("parry", 3), set("dash", 2),
            Picture("base_stance"), BodyShapes.read("", emptyMap())
        )
        val files = listOf("nome.txt", "medidas.txt", "idle_0.png", "run_0.png", "run_1.png", "atk1_0.png", "atk1_1.png", "launcher_0.webp", "launcher_1.webp", "launcher_2.webp", "hurt_0.png")
        val other = KageLook.read("v2", base, { files }, { Picture(it) }) {
            if (it.endsWith("nome.txt")) "Restaurada\n" else "idle_0 260 210 201 30 1 2 3 4 5 6 1 2 3 4 5 6\n"
        }
        assertEquals("RESTAURADA", other.title)
        assertEquals(2, other.run.size)
        // Fewer drawings than the pose asks for: the last one holds
        assertEquals(listOf("kage/v2/atk1_0.png", "kage/v2/atk1_1.png", "kage/v2/atk1_1.png", "kage/v2/atk1_1.png"), other.atk1.map { (it as Picture).name })
        assertSame(base.atk2, other.atk2)
        assertEquals(201f, other.shapes.of(other.idle[0]).foot, 0f)
        // Its own launcher: ready before the hit, out on it, done at the end
        val move = SwordMoves.of(KageAction.LAUNCHER)!!
        fun at(t: Float) = (other.frame(KageAction.LAUNCHER, t) as Picture).name
        assertEquals("kage/v2/launcher_0.webp", at(0f))
        assertEquals("kage/v2/launcher_1.webp", at(move.hits[0]))
        assertEquals("kage/v2/launcher_2.webp", at(move.end))
        assertNull(other.frame(KageAction.ATTACK_1, 0f))
        assertEquals("kage/v2/hurt_0.png", (other.frame(PlayerState(action = KageAction.HURT, actionTimer = 0.1f)) as Picture).name)
        assertNull(base.frame(PlayerState(action = KageAction.HURT, actionTimer = 0.1f)))
    }

    @Test
    fun oneDrawingServesSeveralMovesAndTheStarIsTheHit() {
        fun set(n: Int) = List(n) { Picture("base_$it") }
        val base = KageLook("atual", "ATUAL", set(4), set(8), set(6), set(4), set(4), set(4), set(3), set(2), Picture("base_stance"), BodyShapes.read("", emptyMap()))
        val files = listOf("poses.txt", "corte_00.webp", "corte_01.webp", "corte_02.webp", "corte_03.webp", "corte_04.webp")
        val other = KageLook.read("v3", base, { files }, { Picture(it) }) {
            "idle: corte_00\nstance: corte_04\natk1: corte_01 corte_03\nattack_1: corte_00 corte_01 corte_02 corte_03* corte_04\nattack_2: corte_00 nada_00 corte_04\n"
        }
        assertEquals(174f, other.tall, 0f)
        assertEquals("V3", other.title)
        val move = SwordMoves.of(KageAction.ATTACK_1)!!
        fun at(t: Float) = (other.frame(KageAction.ATTACK_1, t) as Picture).name
        assertEquals("kage/v3/corte_00.webp", at(0f))
        assertEquals("kage/v3/corte_02.webp", at(move.hits[0] - 0.013f))
        assertEquals("kage/v3/corte_03.webp", at(move.hits[0]))
        assertEquals("kage/v3/corte_04.webp", at(move.end))
        // The same drawing is the same picture in memory
        assertSame(other.idle[0], other.frame(KageAction.ATTACK_1, 0f))
        assertSame(other.atk1[1], other.frame(KageAction.ATTACK_1, move.hits[0]))
        assertEquals("kage/v3/corte_04.webp", (other.stance as Picture).name)
        // A name without its file is skipped, and what is not said comes from today's Kage
        assertEquals("kage/v3/corte_04.webp", (other.frame(KageAction.ATTACK_2, 1f) as Picture).name)
        assertSame(base.run, other.run)
    }

    /** The folders that go in the app: no pose missing and no name without its file. */
    @Test
    fun everyVersionInTheAppIsComplete() {
        val root = java.io.File("src/main/assets")
        val list = { path: String -> java.io.File(root, path).list().orEmpty().toList() }
        val text = { path: String -> java.io.File(root, path).readText() }
        assertEquals(setOf("normal", "armadura", "trovao"), list("kage").toSet())
        for (id in list("kage")) {
            val files = list("kage/$id").map { it.substringBefore('.') }.toSet()
            val measured = text("kage/$id/medidas.txt").lines().map { it.substringBefore(' ') }.toSet()
            for (line in text("kage/$id/poses.txt").lines().filter { ':' in it && !it.startsWith("altura") }) {
                for (name in line.substringAfter(':').trim().split(' ')) {
                    assertTrue("$id: $line", name.trimEnd('*', '~') in files && name.trimEnd('*', '~') in measured)
                }
            }
            // On its own, with nothing to borrow
            val look = KageLook.read(id, null, list, { Picture(it) }, text)
            assertTrue(look.tall > 174f)
            for (action in KageAction.entries) SwordMoves.of(action)?.let { look.frame(action, it.end) }
        }
    }
}
