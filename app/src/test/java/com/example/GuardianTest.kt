package com.example

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import com.example.game.assets.GuardianLook
import com.example.game.engine.EnemyDirector
import com.example.game.engine.KageGameEngine
import com.example.game.engine.Training
import com.example.game.engine.TrainingOptions
import com.example.game.model.*
import com.example.game.render.BodyShapes
import org.junit.Assert.*
import org.junit.Test

/** The Guardian of Ash: its eight blows, its two stages and the drawings for all of it. */
class GuardianTest {
    private val frame = 1f / 60f

    private fun yard(stage: Int = 1, mode: Difficulty = Difficulty.EASY, strikes: Boolean = false, endless: Boolean = true): Pair<KageGameEngine, EnemyEntity> {
        val engine = KageGameEngine()
        engine.chooseDifficulty(mode)
        engine.startTraining(Training(TrainingOptions(EnemyType.B01_ASH_GUARDIAN, strikes = strikes, endless = endless, stage = stage)))
        return engine to engine.enemies[0]
    }

    private fun stageOf(kind: BossAttackKind) = if (kind.ordinal <= BossAttackKind.ROCK.ordinal) 1 else 2

    /** One blow at Kage from [away], with [each] run before every frame. */
    private fun strike(kind: BossAttackKind, away: Float, seconds: Float = 5f, each: (KageGameEngine, EnemyEntity) -> Unit = { _, _ -> }): KageGameEngine {
        val (engine, boss) = yard(stageOf(kind))
        engine.player.x = 85f
        boss.x = 85f + away
        boss.bossAttackKind = kind
        EnemyDirector.provoke(boss, engine)
        repeat((seconds * 60).toInt()) { each(engine, boss); engine.stepFrame(frame) }
        return engine
    }

    @Test
    fun everyBlowHurtsWhoStandsStill() {
        for (kind in BossAttackKind.entries) {
            var least = 100
            strike(kind, if (kind == BossAttackKind.ROCK || kind == BossAttackKind.LEAP || kind == BossAttackKind.CHARGE) 5f else 2.6f) { e, _ -> least = minOf(least, e.player.hp) }
            assertTrue("$kind did nothing", least < 100)
        }
    }

    @Test
    fun theHarmComesTogetherWithTheDrawingOfTheBlow() {
        for (kind in listOf(BossAttackKind.SLAM, BossAttackKind.SWIPE, BossAttackKind.DOUBLE)) {
            var at = -1f
            strike(kind, 2.2f) { e, boss -> if (at < 0f && e.player.hp < 100) at = kind.blow - boss.stateTimer }
            assertEquals("$kind", kind.lands, at, 0.05f)
        }
    }

    /** Kage on either side, standing or going past it at any moment of the warning: what it throws goes where it is looking. */
    @Test
    fun whatItThrowsGoesToTheSideItLooksTo() {
        for (kind in listOf(BossAttackKind.ROCK, BossAttackKind.BELL, BossAttackKind.SLAM)) for (side in listOf(-1f, 1f)) for (away in listOf(0.8f, 2.6f, 6f)) for (crosses in 0..12) {
            var before = -1
            var thrown = 0
            var frames = 0
            strike(kind, side * away, 2.4f) { e, boss ->
                e.player.hp = 100
                // Past it, 0.1 s later each time; the last one never does
                if (frames++ == crosses * 6 && crosses < 12) e.player.x = 85f + side * (2f * away)
                val now = e.projectiles.size
                if (boss.behavior == EnemyBehavior.ATTACK && now > before && before >= 0 && thrown == 0) {
                    thrown++
                    val dir = if (boss.facingRight) 1f else -1f
                    for (p in e.projectiles) assertTrue("$kind side $side away $away crosses $crosses: vx ${p.vx}, looks $dir", p.vx * dir > 0f)
                }
                before = now
            }
            assertEquals("$kind side $side away $away crosses $crosses", 1, thrown)
        }
    }

    @Test
    fun itNeverLeapsBackwards() {
        for (side in listOf(-1f, 1f)) for (crosses in 0..7) {
            var frames = 0
            var was = Float.NaN
            strike(BossAttackKind.LEAP, side * 3f, 2.2f) { e, boss ->
                e.player.hp = 100
                if (frames++ == crosses * 6) e.player.x = 85f + side * 6f
                if (boss.behavior == EnemyBehavior.ATTACK && boss.hop > 0.05f) {
                    if (!was.isNaN()) assertTrue("side $side crosses $crosses", (boss.x - was) * (if (boss.facingRight) 1f else -1f) >= -0.001f)
                    was = boss.x
                } else was = Float.NaN
            }
        }
    }

    @Test
    fun theRingIsParriedAndTheWaveIsJumped() {
        var parried = false
        strike(BossAttackKind.BELL, 4f) { e, _ ->
            if (e.projectiles.any { it.kind == ProjectileKind.B01_BELL_RING && it.x - e.player.x < 1.2f }) e.input.parryPressed = true
            if (e.player.action == KageAction.PARRY_DEFLECT) parried = true
            assertEquals(100, e.player.hp)
        }
        assertTrue(parried)
        strike(BossAttackKind.SLAM, 4.2f) { e, _ ->
            if (e.projectiles.any { it.kind == ProjectileKind.B01_SHOCKWAVE && it.x - e.player.x < 2.0f }) e.input.jumpPressed = true
            assertEquals(100, e.player.hp)
        }
    }

    @Test
    fun theLeapComesBackToTheGround() {
        var highest = 0f
        val engine = strike(BossAttackKind.LEAP, 5f) { _, boss -> highest = maxOf(highest, boss.hop) }
        val boss = engine.enemies[0]
        assertTrue(highest > 1f)
        assertEquals(0f, boss.hop, 0f)
        assertEquals(GameConstants.groundElevationAt(boss.x), boss.y, 0.01f)
        // Parried or brought to its knees up there, it still comes down
        val (second, foe) = yard()
        foe.bossAttackKind = BossAttackKind.LEAP
        EnemyDirector.provoke(foe, second)
        repeat(70) { second.stepFrame(frame) }
        assertTrue(foe.hop > 0.5f)
        foe.behavior = EnemyBehavior.STAGGER
        foe.stateTimer = 1f
        repeat(50) { second.stepFrame(frame) }
        assertEquals(0f, foe.hop, 0f)
    }

    @Test
    fun theSecondStageHasItsOwnBlowsAndEveryBlowComesOut() {
        for (stage in 1..2) for (mode in Difficulty.entries) {
            val (engine, boss) = yard(stage, mode, strikes = true)
            val seen = HashSet<BossAttackKind>()
            repeat(60 * 60) { i ->
                // Near for a while, then far
                val apart = if ((i / 480) % 2 == 0) 2.2f else 6.5f
                engine.player.x = if (boss.x > 85f) boss.x - apart else boss.x + apart
                engine.stepFrame(frame)
                if (boss.behavior == EnemyBehavior.ATTACK) seen.add(boss.bossAttackKind)
                assertEquals(stage, boss.bossPhase)
            }
            assertEquals("$stage in $mode", BossAttackKind.entries.filter { stageOf(it) == stage }.toSet(), seen)
        }
    }

    @Test
    fun halfItsLifeGoneTheBellBurstsEvenStandingStill() {
        val (engine, boss) = yard(endless = false)
        engine.damageEnemy(boss, boss.maxHp / 2 + 1, 1f, isHeavy = true)
        engine.stepFrame(frame)
        assertEquals(2, boss.bossPhase)
        assertTrue(boss.turning > 0f)
        val hp = boss.hp
        engine.damageEnemy(boss, 100, 1f, isHeavy = true)
        assertEquals(hp - 25, boss.hp)
        repeat(150) { engine.stepFrame(frame) }
        assertTrue(boss.turning <= 0f)
        // With life that never ends it stays in the stage that was picked
        val (other, foe) = yard()
        other.damageEnemy(foe, 99999, 1f, isHeavy = true)
        repeat(10) { other.stepFrame(frame) }
        assertEquals(1, foe.bossPhase)
    }

    private class Picture(val name: String) : ImageBitmap {
        override val width = 300
        override val height = 500
        override val colorSpace: ColorSpace = ColorSpaces.Srgb
        override val hasAlpha = true
        override val config = ImageBitmapConfig.Argb8888
        override fun readPixels(buffer: IntArray, startX: Int, startY: Int, width: Int, height: Int, bufferOffset: Int, stride: Int) = Unit
        override fun prepareToDraw() = Unit
    }

    @Test
    fun everyDrawingItAsksForIsInTheApp() {
        val folder = java.io.File("src/main/assets/guardiao")
        val names = folder.list().orEmpty().filter { it.endsWith(".webp") }.map { it.removeSuffix(".webp") }
        val measured = java.io.File(folder, "medidas.txt").readLines().map { it.substringBefore(' ') }.toSet()
        val missing = HashSet<String>()
        val used = HashSet<String>()
        val pictures = object : HashMap<String, ImageBitmap>() {
            override fun get(key: String): ImageBitmap? = super.get(key).also { if (it == null) missing.add(key) else used.add(key) }
        }
        for (n in names) pictures[n] = Picture(n)
        val look = GuardianLook(pictures, BodyShapes.read("", emptyMap()), Picture("pedra"), Picture("anel"))
        for (kind in BossAttackKind.entries) strike(kind, 4f, 6f) { _, boss -> look.of(boss) }
        for (stage in 1..2) {
            val (engine, boss) = yard(stage, Difficulty.HARD, strikes = true, endless = false)
            repeat(60 * 30) { i ->
                if (i % 200 == 0) { boss.reactStrong = true; boss.reactAge = 0f }
                engine.stepFrame(frame)
                look.of(boss)
            }
            engine.damageEnemy(boss, boss.maxHp / 2 + 1, 1f, isHeavy = true)
            repeat(180) { engine.stepFrame(frame); look.of(boss) }
            engine.damageEnemy(boss, 9999, 1f, isHeavy = true)
            repeat(200) { engine.stepFrame(frame); look.of(boss) }
        }
        assertEquals(emptySet<String>(), missing)
        assertTrue("not measured: ${used - measured}", measured.containsAll(used))
    }
}
