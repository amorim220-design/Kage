package simulador

import com.example.game.engine.KageGameEngine
import com.example.game.engine.Phase
import com.example.game.model.*
import java.util.Locale
import kotlin.math.abs

/**
 * Atravessa a fase inteira como uma pessoa: segue os pontos de passagem de cada sala (campo "rota"), luta quando há inimigo
 * por perto, usa alavancas e lanternas, pula, sobe escada e volta quando cai. Mede o tempo de cada sala.
 */
class Guia(val luta: Pessoa) {
    var sala = ""
    var passo = 0
    private var parado = 0f
    private var ultimoX = 0f
    private var ultimoY = 0f
    private var espera = 0f
    var preso = 0f

    fun joga(e: KageGameEngine, t: Float) {
        val f = e.phase ?: return
        val i = e.input
        val p = e.player
        if (f.room.id != sala) { sala = f.room.id; preso = 0f; passo = f.room.path.indices.minByOrNull { abs(f.room.path[it].x - p.x) + 3 * abs(f.room.path[it].y - p.y) }?.let { if (abs(p.x - f.room.startX) < 4f) 0 else it } ?: 0 }
        val perto = e.enemies.any { it.behavior != EnemyBehavior.DEAD && e.canBeHit(it) && abs(it.x - p.x) < (if (f.fight != null || e.bossArenaLocked) 30f else 6.5f) && abs(it.floorY - p.floorY) < 1.6f && alcanca(e, it) }
        i.moveUp = false; i.moveDown = false
        if (perto && p.action != KageAction.CLIMB && p.action != KageAction.LEDGE) { luta.joga(e, t); parado = 0f; preso = 0f; return }
        i.moveLeft = false; i.moveRight = false; i.parryHeld = false
        preso += 1f / 60f
        if (p.hp <= 60 && p.healCharges > 0 && p.onGround) { i.healPressed = true; return }
        if (espera > 0f) { espera -= 1f / 60f; return }
        // Quebra o que está no caminho
        val pedra = f.room.things.firstOrNull { it.kind in Phase.BREAKABLE && it.id !in f.flags && abs(it.x - p.x) < 2.3f + it.wide * 0.5f && f.room.blocks.any { b -> b.id == it.id } && it.x > p.x }
        if (pedra != null && p.onGround) { i.moveRight = p.x < pedra.x - 2.0f - pedra.wide * 0.3f; p.facingRight = true; if (pedra.kind == "raizes") { p.energy = maxOf(p.energy, 30f); i.powerPressed = true } else if (p.action == KageAction.IDLE || p.action == KageAction.RUN) i.heavyPressed = true; return }
        if (f.prompt != null && f.prompt !in setOf("ENTRAR", "SUBIR", "DESCER")) { i.interactPressed = true; return }
        val rota = f.room.path
        val resta = if (f.fight != null) e.enemies.filter { it.behavior != EnemyBehavior.DEAD }.minByOrNull { abs(it.x - p.x) + 3 * abs(it.y - p.y) } else null
        if (preso > 6f && resta == null) {
            val falta = f.room.things.firstOrNull { it.kind == "alavanca" && it.gives !in f.flags && f.state.has(it.needs) }
            if (falta != null) { val y = f.footOf(falta); rota.indices.minByOrNull { abs(rota[it].x - falta.x) + 2 * abs(rota[it].y - y) }?.let { if (it < passo) { passo = (it - 4).coerceAtLeast(0); preso = 0f } } }
        }
        val alvo = resta?.let { Spot(it.x, it.y) } ?: rota.getOrNull(passo) ?: Spot(f.room.maxX + 5f, p.y)
        val dx = alvo.x - p.x
        val dy = alvo.y - p.y
        if (resta == null && rota.isNotEmpty() && passo < rota.size && abs(dx) < 0.55f && abs(dy) < 0.7f && p.onGround) { passo++; espera = 0.08f; return }
        if (f.prompt == "ENTRAR" && passo >= rota.size - 1) { i.interactPressed = true; return }
        // Em cima de algo que anda: espera chegar perto da outra margem
        val balsa = (e.ground as? com.example.game.engine.RoomGround)?.plankUnder(p.x, p.y)?.takeIf { p.onGround && it.plan.to != null }
        if (balsa != null) {
            val d = if (dx > 0f) 1f else -1f
            val beira = if (d > 0f) balsa.x1 else balsa.x0
            val da = (1..6).any { k -> val y = e.ground.floor(beira + d * k * 0.45f, p.y + 1.5f, 0f); y > p.y - 2.6f }
            if (da) { anda(i, d); if (abs(beira - p.x) < 0.5f) i.jumpPressed = true } else { val meio = (balsa.x0 + balsa.x1) / 2 - p.x; if (abs(meio) > 0.4f) anda(i, meio) }
            return
        }
        // Escada: a mais perto do alvo, quando ele está noutro andar
        val esc = f.room.ladders.filter { (dy > 1.9f && it.y1 > p.y + 1f && it.y0 < p.y + 1.2f) || (dy < -1.5f && it.y1 > p.y - 0.6f && it.y0 < p.y - 1f) }.minByOrNull { abs(it.x - alvo.x) }
        if (p.action == KageAction.CLIMB) { if (dy > 0f) i.moveUp = true else i.moveDown = true; if (abs(dy) < 0.8f && dy < 0f) { i.moveDown = false; i.jumpPressed = true }; return }
        if (esc != null && abs(esc.x - alvo.x) < 1.2f) {
            if (abs(esc.x - p.x) < 0.35f) { if (dy > 0f) i.moveUp = true else i.moveDown = true; return }
            anda(i, esc.x - p.x); pula(e, esc.x - p.x); return
        }
        // Caiu de andar: sobe pela escada mais perto e retoma dali
        if (dy > 2.6f && rota.isNotEmpty() && resta == null && (passo == 0 || rota[passo - 1].y > p.y + 1.5f)) {
            // Caiu longe de qualquer escada: refaz o caminho deste andar
            if (preso > 3f && p.onGround && f.room.ladders.none { it.y1 > p.y + 2f && it.y0 < p.y + 1f }) { val aqui = rota.indices.filter { it < passo && abs(rota[it].y - p.y) < 1.2f }.minByOrNull { abs(rota[it].x - p.x) }; if (aqui != null) { passo = aqui; return } }
            val volta = f.room.ladders.filter { it.y1 > p.y + 2f && it.y0 < p.y + 1f }.minByOrNull { abs(it.x - p.x) }
            if (volta != null) {
                if (abs(volta.x - p.x) < 0.35f) { i.moveUp = true; passo = rota.indices.minByOrNull { abs(rota[it].x - volta.x) + 2 * abs(rota[it].y - volta.y1) }!! } else { anda(i, volta.x - p.x); pula(e, volta.x - p.x) }
                return
            }
        }
        if (preso > 12f && p.onGround && rota.isNotEmpty() && resta == null && abs(dy) > 1.5f && (preso * 60).toInt() % 360 == 0) rota.indices.filter { it <= passo && abs(rota[it].y - p.y) < 1.2f }.minByOrNull { abs(rota[it].x - p.x) }?.let { passo = it }
        // No ar, por cima de uma tábua estreita ou que anda: solta o direcional e cai nela
        if (!p.onGround && p.vy < 2f && f.state.planks.any { (it.plan.to != null || it.plan.crumbles) && it.solid && p.x > it.x0 + 0.3f && p.x < it.x1 && (if (dx > 0f) it.x1 - p.x else p.x - it.x0) > 0.7f && it.y < p.y + 0.1f && it.y > p.y - 3.2f }) return
        val dir = if (abs(dx) < 0.12f) 0f else dx
        // Espera a balsa: só pula se há onde cair
        anda(i, dir)
        pula(e, if (dir == 0f && dy > 0.6f) 0.01f else dir)
        // Tábua logo acima, ou descer por uma tábua para o alvo embaixo
        if (dy > 0.7f && abs(dx) < 3.4f && p.onGround) { i.jumpPressed = true }
        if (dy < -1.5f && abs(dx) < 1.5f && p.onGround) { i.moveDown = true; i.jumpPressed = true }
        parado = if (abs(p.x - ultimoX) < 0.02f && abs(p.y - ultimoY) < 0.02f) parado + 1f / 60f else 0f
        if (parado > 0.5f && p.onGround) { i.jumpPressed = true; parado = 0f }
        ultimoX = p.x; ultimoY = p.y
    }

    private fun alcanca(e: KageGameEngine, x: EnemyEntity): Boolean {
        val d = if (x.x > e.player.x) 0.5f else -0.5f
        var at = e.player.x
        while (abs(x.x - at) > 0.6f) { at += d; if (abs(e.ground.floor(at, e.player.floorY + 0.8f) - e.player.floorY) > 1.7f) return false }
        return true
    }

    private fun anda(i: InputState, dx: Float) { if (dx > 0f) i.moveRight = true else if (dx < 0f) i.moveLeft = true }

    private fun pula(e: KageGameEngine, dx: Float) {
        val p = e.player
        val i = e.input
        if (dx == 0f || p.action == KageAction.CLIMB) return
        val dir = if (dx > 0f) 1f else -1f
        val g = e.ground
        if (p.onGround) {
            val logo = g.floor(p.x + dir * 0.55f, p.y)
            if (logo < p.y - 3.2f && g.floor(p.x + dir * 1.2f, p.y) < p.y - 3.2f) {
                // Beira: há onde cair a até 5 passos?
                val chega = (3..9).any { k -> val y = g.floor(p.x + dir * k * 0.45f, p.y + 1.6f, 0f); y > p.y - 2.6f }
                if (chega) i.jumpPressed = true
                else if (g.floor(p.x + dir * 1.5f, p.y) < -50f || logo < -50f || e.phase!!.room.planks.any { it.to != null && abs(it.x0 - p.x) < 9f }) { i.moveLeft = false; i.moveRight = false; e.player.vx = 0f }
            }
            if (g.slide(p.x, p.x + dir * 0.7f, p.y, 0.3f, 1.6f) != p.x + dir * 0.7f) i.jumpPressed = true
        }
    }
}

/** --passeio=N [--modo=] [--jogador=0..2] [--sala=id] [--diario]: N partidas da fase inteira, com o tempo de cada sala. */
fun passeio(a: Map<String, String>) {
    val n = a["passeio"]!!.toInt()
    val modo = Difficulty.entries[a["modo"]?.toInt() ?: 0]
    val jeito = a["jogador"]?.toInt() ?: 1
    val soma = LinkedHashMap<String, Float>()
    var fim = 0; var total = 0f; var quedas = 0
    for (s in 1..n) {
        val e = KageGameEngine(); e.chooseDifficulty(modo)
        e.viewportWorldWidth = 16.9f
        e.startPhase(fase1, MemoryKeeper(), from = a["sala"])
        val g = Guia(when (jeito) { 0 -> Pessoa(s); 1 -> Pessoa(s, 0.36f, 0.08f, 0.55f); else -> Pessoa(s, 0.42f, 0.10f, 0.80f) })
        var t = 0f; var antes = ""; var chegou = 0f; var q = 0; var ultimo = 0
        while (t < 7200f && e.screenMode != ScreenMode.VICTORY) {
            // As cenas: tempo de ler cada fala
            if (e.screenMode == ScreenMode.SCENE) { val c = e.scene!!; if (c.lineClock > 1.2f + (c.said?.text?.length ?: 30) * 0.055f) e.nextLine() }
            else if (e.screenMode == ScreenMode.DEFEAT) { q++; if (a.containsKey("diario")) println("   caiu em ${e.phase!!.room.id} x=%.1f".format(Locale.ROOT, e.player.x)); if (q > 40) break; e.respawnAtCheckpoint(); g.sala = "" }
            else { g.joga(e, t); if (a.containsKey("passos") && (t * 60).toInt() % 20 == 0) println("%.1f x=%.2f y=%.2f %s passo=%d preso=%.0f l=%b r=%b j=%b u=%b".format(Locale.ROOT, t, e.player.x, e.player.y, e.player.action, g.passo, g.preso, e.input.moveLeft, e.input.moveRight, e.input.jumpPressed, e.input.moveUp)) }
            e.stepFrame(1f / 60f); e.fx.drainCues { }; t += 1f / 60f
            val f = e.phase!!
            if (a.containsKey("so") && f.room.id != a["sala"]) { fim++; total += t; break }
            if (f.room.id != antes) { if (a.containsKey("diario")) println("%6.0f s  %-10s vida=%d frascos=%d".format(Locale.ROOT, t, f.room.id, e.player.hp, e.player.healCharges)); antes = f.room.id; chegou = t }
            if (f.room.id == antes && t - chegou > 900f && f.room.id != "arena" || g.preso > 45f) { println("PRESO em ${f.room.id} x=%.2f y=%.2f %s passo; luta=%s inimigos=%s bandeiras=%s".format(Locale.ROOT, e.player.x, e.player.y, e.player.action, f.fight?.id, e.enemies.filter { it.behavior != EnemyBehavior.DEAD }.map { "%s@%.1f,%.1f %s".format(Locale.ROOT, it.type.name.take(3), it.x, it.y, it.behavior) }, f.flags.filter { f.room.id in it })); break }
        }
        val f = e.phase!!
        if (e.screenMode == ScreenMode.VICTORY) { fim++; total += t }
        quedas += q
        for ((k, v) in f.roomSeconds) soma[k] = (soma[k] ?: 0f) + v
    }
    println("%s jogador %d: terminou %d de %d, %.1f min em média, %.1f quedas".format(Locale.ROOT, modo, jeito, fim, n, total / 60f / maxOf(1, fim), quedas / n.toFloat()))
    println(soma.entries.joinToString("  ") { "%s %.0fs".format(Locale.ROOT, it.key, it.value / n) })
}
