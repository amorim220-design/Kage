package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import kotlin.random.Random

/** Short sounds of the sword and its hits, all made from real recordings, and the rain that never stops. One voice pool, everything loaded up front. */
class CombatSounds(context: Context) {

    private class Cue(val files: List<String>, val volume: Float, val gapMs: Long, val spread: Float = 0.06f) {
        var lastMs = 0L
    }

    private val cues = mapOf(
        // The sword: made from the player's own recordings, heavier and with more lightning for the armour and for thunder
        "corte" to Cue(listOf("corte_n0", "corte_n1"), 0.52f, 45, 0.07f),
        "corte2" to Cue(listOf("corte_n1", "corte_n2"), 0.52f, 45, 0.07f),
        "corte3" to Cue(listOf("corte_n3"), 0.59f, 60, 0.06f),
        "pesado" to Cue(listOf("pesado_n", "pesado_n1"), 0.66f, 80, 0.05f),
        "acerto" to Cue(listOf("acerto0", "acerto1", "acerto2"), 0.50f, 38, 0.09f),
        "forte" to Cue(listOf("forte0", "forte1"), 0.69f, 70, 0.06f),
        "corte_a" to Cue(listOf("corte_a0", "corte_a1"), 0.56f, 45, 0.07f),
        "corte2_a" to Cue(listOf("corte_a1", "corte_a2"), 0.56f, 45, 0.07f),
        "corte3_a" to Cue(listOf("corte_a3"), 0.63f, 60, 0.06f),
        "pesado_a" to Cue(listOf("pesado_a", "pesado_a1"), 0.70f, 80, 0.05f),
        "acerto_a" to Cue(listOf("acerto_a0", "acerto_a1", "acerto_a2"), 0.55f, 38, 0.09f),
        "forte_a" to Cue(listOf("forte_a0", "forte_a1"), 0.73f, 70, 0.06f),
        "corte_t" to Cue(listOf("corte_t0", "corte_t1"), 0.60f, 45, 0.07f),
        "corte2_t" to Cue(listOf("corte_t1", "corte_t2"), 0.60f, 45, 0.07f),
        "corte3_t" to Cue(listOf("corte_t3"), 0.67f, 60, 0.06f),
        "pesado_t" to Cue(listOf("pesado_t", "pesado_t1"), 0.74f, 80, 0.05f),
        "acerto_t" to Cue(listOf("acerto_t0", "acerto_t1", "acerto_t2"), 0.59f, 38, 0.09f),
        "forte_t" to Cue(listOf("forte_t0", "forte_t1"), 0.77f, 70, 0.06f),
        "pancada" to Cue(listOf("pancada"), 0.80f, 120),
        "raio" to Cue(listOf("raio"), 0.60f, 120),
        "trovao" to Cue(listOf("trovao"), 0.90f, 300, 0.03f),
        "final" to Cue(listOf("final"), 0.90f, 400, 0f),
        "cinza" to Cue(listOf("cinza"), 0.50f, 90),
        "aparo" to Cue(listOf("aparo"), 0.90f, 100, 0.03f),
        "bloqueio" to Cue(listOf("bloqueio"), 0.70f, 100),
        "dano" to Cue(listOf("dano"), 0.70f, 150),
        "golpe_errante" to Cue(listOf("golpe_errante"), 0.55f, 60, 0.12f),
        "flecha" to Cue(listOf("flecha"), 0.55f, 60, 0.08f),
        "garra" to Cue(listOf("garra"), 0.80f, 120, 0.05f),
        "coluna" to Cue(listOf("coluna"), 0.70f, 90, 0.08f),
        // The Guardian: its bell, the rock, its feet
        "sino" to Cue(listOf("sino"), 0.80f, 250, 0.03f),
        "pedra" to Cue(listOf("pedra", "pedra1"), 0.70f, 110, 0.08f),
        "passo" to Cue(listOf("passo0", "passo1", "passo2"), 0.62f, 110, 0.10f),
        "aviso" to Cue(listOf("aviso"), 0.32f, 60, 0.04f),
        "brasa" to Cue(listOf("acende"), 0.34f, 140, 0.12f),
        "acende" to Cue(listOf("acende"), 0.75f, 500, 0f),
        "trovoada" to Cue(listOf("trovoada0", "trovoada1"), 0.55f, 2500, 0.10f)
    )

    private val pool = SoundPool.Builder()
        .setMaxStreams(12)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val ids: Map<String, Int> = cues.values.flatMap { it.files }.distinct().mapNotNull { file ->
        // A sound that fails to load only stays silent; the fight goes on
        runCatching { context.assets.openFd("sons/$file.wav").use { pool.load(it, 1) } }.getOrNull()?.let { file to it }
    }.toMap()

    /** The rain goes round without a seam: its end was mixed into its beginning. It starts as soon as it is loaded. */
    private val rain: Int = runCatching { context.assets.openFd("sons/chuva.wav").use { pool.load(it, 1) } }.getOrDefault(0)

    init {
        pool.setOnLoadCompleteListener { p, id, status -> if (id == rain && status == 0) p.play(rain, RAIN, RAIN, 2, -1, 1f) }
    }

    /** Silent while the game is out of sight. */
    fun hush() = pool.autoPause()

    fun wake() = pool.autoResume()

    fun play(name: String) {
        val cue = cues[name] ?: return
        val now = SystemClock.uptimeMillis()
        if (now - cue.lastMs < cue.gapMs) return
        cue.lastMs = now
        val id = ids[cue.files[Random.nextInt(cue.files.size)]] ?: return
        val rate = 1f + (Random.nextFloat() * 2f - 1f) * cue.spread
        pool.play(id, cue.volume, cue.volume, 1, 0, rate)
    }

    fun release() = pool.release()

    private companion object {
        const val RAIN = 0.42f
    }
}
