package simulador

import com.example.game.engine.KageGameEngine
import com.example.game.model.*
import kotlin.math.abs

/**
 * Joga a fase como uma pessoa no toque: só reage depois de ver o aviso (tempo de reação com variação),
 * erra a mão às vezes, se distrai e usa a cura. Serve para saber se cada dificuldade dá para vencer.
 */
class Pessoa(semente: Int, val reacao: Float = 0.27f, val variacao: Float = 0.045f, val distracao: Float = 0.18f) {
    private val r = java.util.Random(semente.toLong())
    private class Plano(val quando: Float, val apara: Boolean)
    private val vistos = HashMap<Int, Boolean>()
    private val planos = ArrayList<Plano>()
    private var proximo = 0f
    private var rota = ""
    private val rotas = listOf("LLLLL", "LLHLLL", "LLLH", "LLLLH", "HHH", "LHLLH", "LLLLLH")
    var danoTomado = 0; var aparos = 0; private var vida = 100
    private val ondas = HashSet<Int>()

    fun joga(e: KageGameEngine, t: Float) {
        val i = e.input; val p = e.player
        if (p.hp < vida) danoTomado += vida - p.hp
        if (p.action == KageAction.PARRY_DEFLECT && p.actionTimer > 0.235f) aparos++
        vida = p.hp
        i.moveLeft = false; i.moveRight = false; i.parryHeld = false
        // Vê o começo de cada aviso e marca quando vai responder
        for (x in e.enemies) {
            val avisa = x.behavior == EnemyBehavior.TELEGRAPH
            if (avisa && vistos[x.id] != true) {
                val chefe = x.type == EnemyType.B01_ASH_GUARDIAN
                val alcance = if (x.type == EnemyType.E02_PAPER_WATCHER) 11f else if (chefe) (if (x.bossAttackKind == BossAttackKind.CHARGE) 9f else if (x.bossAttackKind == BossAttackKind.LEAP) 7.5f else 4.2f) else 2.8f
                if (abs(x.x - p.x) < alcance && r.nextFloat() > distracao) {
                    val voo = if (x.type == EnemyType.E02_PAPER_WATCHER) abs(x.x - p.x) / e.difficulty.speed(GameConstants.E02_ARROW_SPEED) else if (chefe) (when (x.bossAttackKind) { BossAttackKind.CHARGE -> maxOf(0.08f, (abs(x.x - p.x) - 1.6f) / 10f); BossAttackKind.LEAP -> 0.80f; BossAttackKind.BELL, BossAttackKind.EMBERS, BossAttackKind.ROCK -> 99f; else -> x.bossAttackKind.lands }) else 0.06f
                    val alvo = t + x.warnTime + voo - 0.06f + r.nextGaussian().toFloat() * variacao
                    if (voo < 50f) planos.add(Plano(maxOf(alvo, t + reacao + r.nextGaussian().toFloat() * variacao), r.nextFloat() < 0.6f))
                }
            }
            vistos[x.id] = avisa
        }
        // Onda no chão: pula. Coluna: sai de cima
        for (q in e.projectiles) if (!q.fromPlayer) {
            if (q.kind == ProjectileKind.B01_SHOCKWAVE && q.id !in ondas && (q.x - p.x) * q.vx < 0f && abs(q.x - p.x) < abs(q.vx) * 0.30f) { ondas.add(q.id); if (r.nextFloat() > distracao) i.jumpPressed = true }
            // Anel do sino e pedra: apara ou passa com o dash quando chega perto. Brasa: sai da marca
            if ((q.kind == ProjectileKind.B01_BELL_RING || q.kind == ProjectileKind.B01_ROCK) && q.id !in ondas && (q.x - p.x) * q.vx < 0f && abs(q.x - p.x) < abs(q.vx) * 0.11f + 0.7f) { ondas.add(q.id); if (r.nextFloat() > distracao) { if (r.nextFloat() < 0.5f) i.parryPressed = true else i.dashPressed = true } }
            if (q.kind == ProjectileKind.B01_EMBER && q.maxLife - q.life > reacao && q.maxLife - q.life < q.warn && q.warn - (q.maxLife - q.life) < 0.5f && abs(q.x - p.x) < 0.8f && r.nextFloat() > distracao * 0.3f) { if (p.x > q.x) i.moveRight = true else i.moveLeft = true; return }
            if (q.kind == ProjectileKind.B01_ASH_PILLAR && q.maxLife - q.life > reacao && q.maxLife - q.life < q.warn + 0.4f && abs(q.x - p.x) < 1.25f) { if (p.x > q.x) i.moveRight = true else i.moveLeft = true; return }
        }
        val agora = planos.firstOrNull { t >= it.quando }
        if (agora != null) {
            planos.remove(agora)
            if (agora.apara) i.parryPressed = true else i.dashPressed = true
            rota = ""; proximo = t + 0.22f; return
        }
        val alvo = e.enemies.filter { it.behavior != EnemyBehavior.DEAD && e.canBeHit(it) }.minByOrNull { abs(it.x - p.x) }
        val perto = e.enemies.any { it.behavior != EnemyBehavior.DEAD && e.canBeHit(it) && abs(it.x - p.x) < 4f && (it.behavior == EnemyBehavior.TELEGRAPH || it.behavior == EnemyBehavior.ATTACK) }
        if (p.hp <= 55 && p.healCharges > 0 && !perto) { i.healPressed = true; return }
        if (alvo == null) { i.moveRight = true; return }
        val d = alvo.x - p.x
        if (abs(d) > 2.6f) { if (d > 0) i.moveRight = true else i.moveLeft = true; return }
        if (planos.isNotEmpty() || t < proximo) return
        if (rota.isEmpty()) rota = rotas[r.nextInt(rotas.size)]
        when (rota[0]) { 'L' -> i.attackPressed = true; 'H' -> i.heavyPressed = true }
        rota = rota.drop(1); proximo = t + 0.17f + 0.06f * r.nextFloat() + if (rota.isEmpty()) 0.25f * r.nextFloat() else 0f
        if (p.energy >= 60f && r.nextFloat() < 0.05f) i.powerPressed = true
    }
}

/** Joga a fase inteira em cada dificuldade, muitas vezes, voltando do checkpoint quando cai. */
fun campanha(partidas: Int) {
    for ((nome, faz) in listOf<Pair<String, (Int) -> Pessoa>>("mediana" to { s -> Pessoa(s) }, "iniciante" to { s -> Pessoa(s, 0.36f, 0.08f, 0.55f) }, "distraida" to { s -> Pessoa(s, 0.42f, 0.10f, 0.80f) }))
        for (m in Difficulty.entries) {
            var venceu = 0; var quedasVila = 0; var quedasChefe = 0; var tempo = 0f; var dano = 0; var ap = 0; var deUma = 0; var antes = 0
            for (s in 1..partidas) {
                val e = KageGameEngine(); e.chooseDifficulty(m); e.resetStage(ZoneId.Z01, keepTitle = false)
                val g = faz(s); var t = 0f; var q = 0; var ultima = 100
                while (t < 900f && e.screenMode != ScreenMode.VICTORY) {
                    if (e.screenMode == ScreenMode.DEFEAT) { q++; if (e.checkpointReached) quedasChefe++ else quedasVila++; if (q > 25) break; e.respawnAtCheckpoint() }
                    if (!e.checkpointReached && q == 0) antes += maxOf(0, ultima - e.player.hp); ultima = e.player.hp
                    g.joga(e, t); e.stepFrame(1f / 60f); e.fx.drainCues { }; t += 1f / 60f
                }
                if (e.screenMode == ScreenMode.VICTORY) { venceu++; tempo += t; if (q == 0) deUma++ }
                dano += g.danoTomado; ap += g.aparos
            }
            println("%-10s %-10s venceu %d/%d, sem cair %d, quedas por partida: vila %.1f chefe %.1f, tempo %.0fs, dano %.0f, aparos %.1f, dano na vila %.0f".format(java.util.Locale.ROOT, nome, m.title, venceu, partidas, deUma, quedasVila / partidas.toFloat(), quedasChefe / partidas.toFloat(), tempo / maxOf(venceu, 1), dano / partidas.toFloat(), ap / partidas.toFloat(), antes / partidas.toFloat()))
        }
}

/**
 * O que se sente em cada dificuldade, zona por zona, com quem aperta ATACAR sem parar e só às vezes se defende:
 * golpes levados, ataques inimigos que chegaram a sair, tempo da luta e quedas.
 */
fun sente(partidas: Int) {
    for ((nome, defesa) in listOf("so ataca" to 0f, "defende 1 em 3" to 0.33f, "defende 2 em 3" to 0.66f)) for (m in Difficulty.entries) {
        val linhas = StringBuilder("%-15s %-9s".format(nome, m.title))
        for (z in ZoneId.entries) {
            var golpes = 0; var saidas = 0; var avisos = 0; var tempo = 0f; var quedas = 0; var dano = 0; var maiorSemLevar = 0
            for (s in 1..partidas) {
                val e = KageGameEngine(); e.chooseDifficulty(m); e.resetStage(z, keepTitle = false)
                val r = java.util.Random(s * 31L + z.index)
                val g = Pessoa(s, 0.34f, 0.07f, 1f - defesa); var vida = 100; var t = 0f; val antes = HashMap<Int, EnemyBehavior>()
                val meus = { e.enemies.filter { it.zone == z } }
                while (t < 150f && e.screenMode == ScreenMode.PLAYING && meus().any { it.behavior != EnemyBehavior.DEAD }) {
                    g.joga(e, t)
                    e.stepFrame(1f / 60f); e.fx.drainCues { }; t += 1f / 60f
                    if (e.player.hp < vida) { golpes++; dano += vida - e.player.hp }; vida = e.player.hp
                    var luta = false
                    for (x in e.enemies) {
                        val a = antes[x.id]
                        if (x.behavior == EnemyBehavior.TELEGRAPH && a != EnemyBehavior.TELEGRAPH) avisos++
                        if (x.behavior == EnemyBehavior.ATTACK && a != EnemyBehavior.ATTACK) saidas++
                        antes[x.id] = x.behavior
                        if (x.behavior != EnemyBehavior.DEAD && abs(x.x - e.player.x) < 5f) luta = true
                    }
                    if (luta) tempo += 1f / 60f
                }
                if (e.screenMode == ScreenMode.DEFEAT) quedas++
            }
            val n = partidas.toFloat()
            linhas.append(" | %s levou %.1f dano %.0f avisos %.1f saiu %.1f luta %.0fs caiu %.0f%%".format(java.util.Locale.ROOT, z.code, golpes / n, dano / n, avisos / n, saidas / n, tempo / n, 100 * quedas / n))
        }
        println(linhas)
    }
}
