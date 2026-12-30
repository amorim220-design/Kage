package com.example

import com.example.game.assets.RoomArt
import com.example.game.engine.KageGameEngine
import com.example.game.engine.Phase
import com.example.game.model.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** The first phase as the file describes it, and the rules its rooms add. */
class PhaseTest {
    private val assets = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
    private val level = Level.read(File(assets, "fases/fase-1.json").readText())

    private fun play(room: String? = null, mode: Difficulty = Difficulty.EASY, keeper: SaveKeeper = MemoryKeeper()): KageGameEngine {
        val e = KageGameEngine()
        e.chooseDifficulty(mode)
        e.startPhase(level, keeper, from = room)
        while (e.scene != null) { e.skipScene(); e.stepFrame(STEP) }
        repeat(30) { e.stepFrame(STEP) }
        return e
    }

    private fun KageGameEngine.run(seconds: Float, each: (KageGameEngine) -> Unit = {}) = repeat((seconds / STEP).toInt()) { each(this); stepFrame(STEP) }

    @Test
    fun `every door leads to a room that exists and every picture is there`() {
        val ids = level.rooms.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        for (r in level.rooms) {
            for (x in r.exits) if (x.to.isNotEmpty() && x.to != Phase.END) assertTrue("${r.id} -> ${x.to}", x.to in ids)
            for (n in RoomArt.namesFor(r)) assertTrue("${r.id}: $n", File(assets, "$n.webp").exists())
            assertTrue("musica de ${r.id}", r.music.isEmpty() || File(assets, "musica/${r.music}.ogg").exists())
        }
        for (s in level.scenes.values) {
            for (q in s.shots) assertTrue(q.picture, File(assets, "${q.picture}.webp").exists())
            assertTrue(s.music, s.music.isEmpty() || File(assets, "musica/${s.music}.ogg").exists())
        }
    }

    @Test
    fun `whatever is asked for can be had`() {
        val given = level.rooms.flatMap { r -> r.things.map { it.gives } + r.things.map { it.id } + r.encounters.map { it.id } + r.lines.map { it.id } }.toSet() + level.scenes.values.flatMap { it.gives } + Phase.BOSS
        for (r in level.rooms) {
            val asked = r.things.flatMap { it.needs } + r.exits.flatMap { it.needs } + r.encounters.flatMap { it.needs } + r.planks.flatMap { it.needs } + r.lines.flatMap { it.needs }
            for (a in asked) assertTrue("${r.id} pede $a", a.removePrefix("!") in given)
        }
    }

    @Test
    fun `the saved game says the same after being written and read`() {
        val a = SavedGame("moinho", 12.5f, setOf("a.b", "x:rua:2"), Difficulty.HARD, 812.25f, 3, 9f)
        val b = SavedGame.read(a.write())!!
        assertEquals(listOf(a.room, a.x, a.y, a.flags, a.difficulty, a.seconds, a.falls), listOf(b.room, b.x, b.y, b.flags, b.difficulty, b.seconds, b.falls))
        assertNull(SavedGame.read(null))
        assertNull(SavedGame.read("qualquer coisa"))
        assertNull(SavedGame.read("kage1|moinho|12|HARD|1|1|"))
    }

    @Test
    fun `a new room is a place to go on from`() {
        val keeper = MemoryKeeper()
        val e = play("cripta", keeper = keeper)
        assertNull(keeper.load())
        e.player.x = 72.5f
        e.player.y = 1.6f
        e.run(2.5f) { it.input.moveRight = true }
        assertEquals("patio", e.phase!!.room.id)
        assertEquals("patio", keeper.load()!!.room)
        e.input.moveRight = false
        val again = KageGameEngine()
        again.startPhase(level, keeper, keeper.load())
        assertEquals("patio", again.phase!!.room.id)
        assertTrue("sem repetir a abertura", again.scene == null)
    }

    @Test
    fun `the use button climbs a ladder up and down`() {
        val e = play("telhados")
        val ladder = e.phase!!.room.ladders.first()
        e.enemies.clear()
        e.player.x = ladder.x
        e.player.y = ladder.y1
        e.run(0.2f)
        assertEquals("DESCER", e.phase!!.prompt)
        e.input.interactPressed = true
        e.run(3f)
        assertTrue("no chão: ${e.player.y}", e.player.y < ladder.y0 + 0.5f && e.player.onGround)
        assertEquals("SUBIR", e.phase!!.prompt)
        e.input.interactPressed = true
        e.run(3f)
        assertEquals(ladder.y1, e.player.y, 0.05f)
        assertEquals(0, e.input.climbs)
    }

    @Test
    fun `nobody of a closed fight stays out of reach`() {
        val e = play("rua")
        val f = e.phase!!.room.encounters.first { it.closes }
        e.enemies.clear()
        e.player.x = f.startsAt + 0.3f
        e.player.y = e.ground.floor(e.player.x, 3f)
        e.run(2f) { it.player.invulnTimer = 2f }
        assertNotNull(e.phase!!.fight)
        val lost = e.enemies.first { it.behavior != EnemyBehavior.DEAD }
        lost.x = f.to + 9f
        e.run(5f) { it.player.invulnTimer = 2f }
        assertTrue("${lost.x} entre ${f.from} e ${f.to}", lost.x in f.from..f.to)
    }

    @Test
    fun `the way that only lightning opens needs the prize of the Guardian`() {
        assertFalse(play("cripta").phase!!.hasPower)
        val e = play("floresta")
        assertTrue(e.phase!!.hasPower)
        assertEquals(KagePower.WAVE, e.power)
    }

    @Test
    fun `reserves come with the leader of a wave only`() {
        val e = play("rua", Difficulty.HARD)
        val f = e.phase!!.room.encounters.first { it.closes }
        e.enemies.clear()
        e.player.x = f.startsAt + 0.3f
        e.player.y = e.ground.floor(e.player.x, 3f)
        var most = 0
        e.run(10f) { it.player.invulnTimer = 2f; it.player.hp = 100; most = maxOf(most, it.enemies.count { x -> x.behavior != EnemyBehavior.DEAD }) }
        assertTrue("$most de uma vez", most in f.waves.first().size..f.waves.first().size + 2)
    }

    private companion object { const val STEP = 1f / 60f }
}
