@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package simulador

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import com.example.game.assets.KageAssetStore
import com.example.game.engine.EnemyDirector
import com.example.game.engine.KageGameEngine
import com.example.game.engine.Training
import com.example.game.engine.TrainingOptions
import com.example.game.model.*
import com.example.game.render.KageWorldCanvas
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

/**
 * --fita=0.3:ATAQUE,0.5:+DIREITA,1.2:-DIREITA --zona=0 --x=24 --tempo=5 --tela=1600x720
 * --alvos=3 (põe lâminas paradas perto) --vida=200 --custo --arena=0..2 (tipo de inimigo) --quantos=1 --atacam --cai --lento --mostra=CUT_4,AIR_3 --versao=pasta --chefe=390 (vida do Guardião) --modo=0..2 --video=saida/a.mp4 --fotos=0.5,1.2 --pasta=saida --diario
 */
fun main(args: Array<String>) {
    val a = args.associate { val p = it.removePrefix("--").split("=", limit = 2); p[0] to (p.getOrNull(1) ?: "1") }
    a["campanha"]?.let { campanha(it.toInt()); return }
    if (a.containsKey("golpes")) { golpes(); return }
    if (a.containsKey("cerco")) { cerco(); return }
    a["passeio"]?.let { passeio(a); return }
    a["sente"]?.let { sente(it.toInt()); return }
    val (w, h) = (a["tela"] ?: "1600x720").split("x").map { it.toInt() }
    val e = KageGameEngine()
    e.viewportWorldWidth = 7.6f * w / h
    a["modo"]?.let { e.chooseDifficulty(Difficulty.entries[it.toInt()]) }
    e.resetStage(ZoneId.entries[a["zona"]?.toInt() ?: 0], keepTitle = false)
    a["x"]?.let { e.player.x = it.toFloat(); e.player.y = GameConstants.groundElevationAt(e.player.x); e.cameraX = e.player.x + 2f }
    a["fase"]?.let { sala -> e.startPhase(fase1, MemoryKeeper(), from = sala.takeIf { it != "1" }); a["x"]?.let { e.player.x = it.toFloat(); e.player.y = e.ground.floor(e.player.x, a["y"]?.toFloat() ?: 100f); e.cameraX = e.player.x + 2f; e.cameraY = if (e.phase!!.room.street) 0f else e.player.y }; if (!a.containsKey("cenas")) while (e.scene != null) { e.skipScene(); e.stepFrame(1f / 60f) } }
    a["arena"]?.let { e.startTraining(Training(TrainingOptions(EnemyType.entries[it.toInt()], a["quantos"]?.toInt() ?: 1, a.containsKey("atacam"), !a.containsKey("cai"), a.containsKey("lento"), a["etapa"]?.toInt() ?: 1))) }
    val mostra = (a["mostra"] ?: "").split(",").filter { it.isNotBlank() }.map { MoveGuide.valueOf(it) }.toMutableList()
    a["chefe"]?.let { v -> e.enemies.first { it.type == EnemyType.B01_ASH_GUARDIAN }.hp = v.toInt() }
    a["golpe"]?.let { v -> val g = e.enemies.first { it.type == EnemyType.B01_ASH_GUARDIAN }; g.bossAttackKind = BossAttackKind.valueOf(v); g.bossComboCounter = 1; g.x = e.player.x + (a["longe"]?.toFloat() ?: 2.8f); EnemyDirector.provoke(g, e) }
    a["alvos"]?.let { q -> prepara(e, q.toInt(), a["vida"]?.toInt()) }
    val fita = (a["fita"] ?: "").split(",").filter { it.isNotBlank() }.map { val p = it.split(":"); p[0].toFloat() to p[1] }.toMutableList()
    val fotos = (a["fotos"] ?: "").split(",").filter { it.isNotBlank() }.map { it.toFloat() }.toMutableList()
    val desenha = a.containsKey("video") || fotos.isNotEmpty()
    var tick by mutableLongStateOf(0L)
    e.style = KageStyle.of(a["versao"] ?: "normal")
    val cena = if (desenha) {
        val arte = runBlocking { KageAssetStore.load(android.content.Context(File("../app/src/main/assets"))) }
        var pronta = ""
        val versao = runBlocking { arte.look(a["versao"] ?: arte.kage.id) }
        ImageComposeScene(w, h, Density(2.6f)) { e.phase?.let { f -> if (pronta != f.room.id) { pronta = f.room.id; arte.rooms.prepare(f.level, f.room) } }; KageWorldCanvas(e, arte, tick, Modifier.fillMaxSize(), versao) }
    } else null
    val ff = a["video"]?.let {
        File(it).absoluteFile.parentFile.mkdirs()
        ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "bgra", "-s", "${w}x$h", "-r", "60", "-i", "-", "-c:v", "libx264", "-preset", "veryfast", "-crf", "20", "-pix_fmt", "yuv420p", it)
            .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.INHERIT).start()
    }
    val dt = 1f / 60f
    var t = 0f
    val guia = if (a.containsKey("anda")) Guia(Pessoa(a["anda"]!!.toInt())) else null
    val limite = a["tempo"]?.toFloat() ?: 5f
    var antes: Any? = null
    var chefeAntes = ""
    val robo = Robo(a["robo"]?.toInt() ?: 1)
    var maior = 0
    val pessoa = a["pessoa"]?.let { Pessoa(it.toInt(), 0.36f, 0.08f, a["distracao"]?.toFloat() ?: 0.35f) }
    val sons = StringBuilder()
    var ns = 0L
    var q = 0
    while (t < limite) {
        while (fita.isNotEmpty() && t >= fita[0].first) comanda(e, fita.removeAt(0).second)
        if (a.containsKey("robo")) robo.joga(e, t)
        pessoa?.joga(e, t)
        guia?.joga(e, t)
        if (mostra.isNotEmpty() && e.training?.showing == null) e.training!!.show(e, mostra.removeAt(0))
        e.stepFrame(dt)
        e.fx.drainCues { sons.appendLine("%.4f %s".format(java.util.Locale.ROOT, t, it)) }
        t += dt
        q++
        val p = e.player
        maior = maxOf(maior, p.comboCount)
        if (a.containsKey("robo") && q % 60 == 0) println("%.0fs x=%.1f vida=%d energia=%.0f combo=%d maior=%d mortos=%d chefe=%d %s".format(t, p.x, p.hp, p.energy, p.comboCount, maior, e.enemies.count { it.behavior == EnemyBehavior.DEAD }, e.enemies.first { it.type == EnemyType.B01_ASH_GUARDIAN }.hp, e.screenMode))
        if (a.containsKey("trilha")) println("%.3f %s x=%.4f y=%.4f vx=%.4f vy=%.4f cam=%.4f pose=%d".format(t, p.action, p.x, p.y, p.vx, p.vy, e.cameraX, (p.animTimer * 13f).toInt() % 8))
        if (a.containsKey("diario") && p.action != antes) {
            antes = p.action
            println("%.2f %-16s x=%.2f y=%.2f en=%.0f combo=%d inimigos=%s".format(t, p.action, p.x, p.y, p.energy, p.comboCount,
                e.enemies.filter { it.behavior != EnemyBehavior.DEAD && kotlin.math.abs(it.x - p.x) < 9 }.map { "${it.behavior}:${it.hp}@%.1f,%.1f".format(it.x - p.x, it.y) }))
        }
        if (a.containsKey("golpeschefe")) e.enemies.firstOrNull { it.type == EnemyType.B01_ASH_GUARDIAN }?.let { g -> val agora = if (g.behavior == EnemyBehavior.ATTACK) g.bossAttackKind.name else if (g.turning > 0f) "VIRA" else g.behavior.name; if (agora != chefeAntes) { chefeAntes = agora; println("%.2f %s hp=%d x=%.1f kage=%.1f".format(t, agora, g.hp, g.x, p.x)) } }
        val foto = fotos.isNotEmpty() && t >= fotos[0]
        if (cena != null && (ff != null || foto)) {
            tick++
            val n0 = System.nanoTime()
            val im = cena.render(System.nanoTime())
            ns += System.nanoTime() - n0
            if (a.containsKey("custo")) println("custo %.2f %.0f %s kage=%s".format(java.util.Locale.ROOT, t, (System.nanoTime() - n0) / 1e6, e.fx.flashes.joinToString(" ") { "${it.sheet}:%.1f".format(it.size) }, p.action))
            if (foto) File(a["pasta"] ?: "saida", "%05.2f.png".format(java.util.Locale.ROOT, fotos.removeAt(0))).apply { absoluteFile.parentFile.mkdirs() }.writeBytes(im.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            ff?.outputStream?.write(im.peekPixels()!!.buffer.bytes)
            im.close()
        }
    }
    a["sons"]?.let { File(it).writeText(sons.toString()) }
    ff?.let { it.outputStream.close(); it.waitFor() }
    println("quadros=$q" + if (desenha) " desenho por software=%.1f ms".format(ns / 1e6 / q) else "")
}

val fase1: Level by lazy { Level.read(File("../app/src/main/assets/fases/fase-1.json").readText()) }

/** Cada movimento da lista da arena, mostrado sozinho: chega a sair? */
fun golpes() {
    var falhas = 0
    for (lento in listOf(false, true)) for (m in Difficulty.entries) for (g in MoveGuide.entries) {
        val e = KageGameEngine(); e.chooseDifficulty(m); val arena = Training(TrainingOptions(slow = lento)); e.startTraining(arena)
        e.style = if (g == MoveGuide.AXE) KageStyle.THUNDER else KageStyle.ARMOUR
        arena.show(e, g)
        var t = 0f; var saiu = false; val ordem = ArrayList<KageAction>()
        while (arena.showing != null && t < 30f) {
            e.stepFrame(1f / 60f); e.fx.drainCues { }; t += 1f / 60f
            if (e.player.action == g.action) saiu = true
            if (ordem.lastOrNull() != e.player.action) ordem.add(e.player.action)
        }
        if (!saiu || t >= 30f) falhas++
        if (!lento && m == Difficulty.EASY || !saiu || t >= 30f) println("%-4s %-9s %-22s %.1fs  %s".format(java.util.Locale.ROOT, if (saiu) "ok" else "NAO", m, g.title, t, ordem.joinToString(" ")))
    }
    println("falhas: $falhas")
}

fun comanda(e: KageGameEngine, c: String) {
    val i = e.input
    val liga = c[0] != '-'
    when (c.trimStart('+', '-')) {
        "ESQUERDA" -> i.moveLeft = liga
        "DIREITA" -> i.moveRight = liga
        "CIMA" -> i.moveUp = liga
        "BAIXO" -> i.moveDown = liga
        "ATAQUE" -> i.attackPressed = liga
        "PESADO" -> i.heavyPressed = liga
        "SOBE" -> i.slashUpPressed = liga
        "DESCE" -> i.slashDownPressed = liga
        "PULO" -> i.jumpPressed = liga
        "DASH" -> i.dashPressed = liga
        "RAIO" -> i.powerPressed = liga
        "APARO" -> { i.parryPressed = liga; i.parryHeld = liga }
        else -> error("comando desconhecido: $c")
    }
}

/** lâminas paradas, em fila à frente do Kage, para ver o combo sem a luta atrapalhar */
fun prepara(e: KageGameEngine, n: Int, vida: Int?) {
    val base = e.enemies.first { it.type == EnemyType.E01_ASH_WANDERER }
    e.enemies.removeAll { it.type != EnemyType.B01_ASH_GUARDIAN }
    repeat(n) { k ->
        val x = e.player.x + 1.9f + k * 1.5f
        e.enemies.add(base.copy(id = 500 + k, x = x, y = GameConstants.groundElevationAt(x), hp = vida ?: base.hp, maxHp = vida ?: base.maxHp, attackCooldown = 99f, behavior = EnemyBehavior.IDLE))
    }
}

/** Joga sozinho: corre até o inimigo mais perto, solta rotas de combo e às vezes apara. */
class Robo(semente: Int) {
    private val r = kotlin.random.Random(semente)
    private val rotas = listOf("LLLLLL", "LLHLLLL", "LLLHH", "LLLLH", "HHHHLL", "LHLLH", "LLLLLHLLLL", "LLLLDLLLH")
    private var rota = ""
    private var proximo = 0f
    fun joga(e: KageGameEngine, t: Float) {
        val i = e.input; val p = e.player
        i.moveLeft = false; i.moveRight = false; i.parryHeld = false
        val alvo = e.enemies.filter { it.behavior != EnemyBehavior.DEAD && e.canBeHit(it) }.minByOrNull { kotlin.math.abs(it.x - p.x) }
        if (alvo == null) { i.moveRight = true; return }
        val d = alvo.x - p.x
        if (kotlin.math.abs(d) > 3.2f) { if (d > 0) i.moveRight = true else i.moveLeft = true; return }
        val ameaca = e.enemies.firstOrNull { it.behavior == EnemyBehavior.TELEGRAPH && kotlin.math.abs(it.x - p.x) < 3f && it.stateTimer < 0.10f }
        if (ameaca != null && t >= proximo) {
            if (r.nextFloat() < 0.5f) i.parryPressed = true else i.dashPressed = true
            rota = ""; proximo = t + 0.20f; return
        }
        if (t < proximo) return
        if (rota.isEmpty()) rota = rotas[r.nextInt(rotas.size)]
        when (rota[0]) { 'L' -> i.attackPressed = true; 'H' -> i.heavyPressed = true; 'D' -> i.dashPressed = true }
        rota = rota.drop(1); proximo = t + 0.13f + 0.04f * r.nextFloat()
        if (p.energy >= 50f && r.nextFloat() < 0.04f) i.powerPressed = true
    }
}

/** Quantos inimigos chegam a ficar em volta do Kage em cada zona e dificuldade, com ele parado apanhando sem cair. */
fun cerco() {
    for (m in Difficulty.entries) for (z in ZoneId.entries.take(3)) {
        val e = KageGameEngine(); e.chooseDifficulty(m); e.resetStage(z, keepTitle = false)
        val alvo = e.enemies.first { it.zone == z }; e.player.x = alvo.x - 1.5f; e.player.y = GameConstants.groundElevationAt(e.player.x); e.cameraX = e.player.x
        var mais = 0; var tempo = 0; var golpes = 0; val antes = HashMap<Int, EnemyBehavior>()
        repeat(60 * 25) { i ->
            e.player.hp = e.player.maxHp; if (i == 30) alvo.hp -= 1
            e.stepFrame(1f / 60f); e.fx.drainCues { }
            val n = e.enemies.count { it.behavior != EnemyBehavior.DEAD && kotlin.math.abs(it.x - e.player.x) < 5f }
            if (n > mais) { mais = n; tempo = i }
            for (x in e.enemies) { if (x.behavior == EnemyBehavior.ATTACK && antes[x.id] != EnemyBehavior.ATTACK) golpes++; antes[x.id] = x.behavior }
        }
        println("%-9s %s mais=%d aos %.1fs, golpes deles em 25 s: %d".format(java.util.Locale.ROOT, m, z.code, mais, tempo / 60f, golpes))
    }
}
