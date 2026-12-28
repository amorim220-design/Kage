package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import kotlin.random.Random

/** Short sounds of the sword and its hits. One voice pool, everything loaded up front. */
class CombatSounds(context: Context) {

    private class Cue(val files: List<String>, val volume: Float, val gapMs: Long, val spread: Float = 0.06f) {
        var lastMs = 0L
    }

    private val cues = mapOf(
        "corte" to Cue(listOf("corte0", "corte1"), 0.50f, 45),
        "corte2" to Cue(listOf("corte1", "corte2"), 0.50f, 45),
        "corte3" to Cue(listOf("corte3"), 0.62f, 60),
        "pesado" to Cue(listOf("pesado"), 0.70f, 80),
        "acerto" to Cue(listOf("acerto0", "acerto1", "acerto2"), 0.62f, 38, 0.10f),
        "forte" to Cue(listOf("forte0", "forte1"), 0.85f, 70),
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
}
