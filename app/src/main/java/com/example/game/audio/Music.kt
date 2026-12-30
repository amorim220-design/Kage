package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import kotlin.math.abs

/**
 * The music: one piece at a time, and over it the drums of the fight, which come in and go without stopping it.
 * The pieces go round without a seam. Changing piece, one fades while the other comes up.
 */
class Music(private val context: Context) {
    private class Voice(val name: String, val player: MediaPlayer) {
        var level = 0f
        var goal = 1f
    }

    private val prefs = context.getSharedPreferences("jogo", Context.MODE_PRIVATE)
    private var now: Voice? = null
    private var drums: Voice? = null
    private val leaving = ArrayList<Voice>()
    private var hidden = false

    var on: Boolean = prefs.getBoolean("musica", true)
        private set

    fun turn(on: Boolean) {
        this.on = on
        prefs.edit().putBoolean("musica", on).apply()
        if (!on) quiet()
    }

    /** Called every frame with what should be heard: an empty name is silence. */
    fun update(piece: String, fight: Boolean, dt: Float) {
        if (hidden) return
        val wanted = if (on) piece else ""
        if (wanted != (now?.name ?: "")) {
            now?.let { it.goal = 0f; leaving.add(it) }
            drums?.let { it.goal = 0f; leaving.add(it) }
            now = open(wanted)
            // The drums were written over these two, bar by bar: they start together and only their volume changes
            drums = if (wanted in WITH_DRUMS) open(DRUMS)?.also { it.goal = 0f } else null
            runCatching { now?.player?.start(); drums?.player?.start() }
        }
        drums?.goal = if (fight) 1f else 0f
        now?.let { fade(it, dt / FADE) }
        drums?.let { fade(it, dt / (if (fight) 0.6f else 2.8f)) }
        for (v in leaving.toList()) {
            fade(v, dt / FADE)
            if (v.level <= 0f) { v.player.release(); leaving.remove(v) }
        }
    }

    private fun fade(v: Voice, step: Float) {
        if (v.level == v.goal) return
        v.level = if (abs(v.goal - v.level) <= step) v.goal else if (v.goal > v.level) v.level + step else v.level - step
        val loud = v.level * v.level * VOLUME
        runCatching { v.player.setVolume(loud, loud) }
    }

    private fun open(name: String): Voice? {
        if (name.isEmpty()) return null
        // A piece that fails to open only stays silent
        return runCatching {
            val m = MediaPlayer()
            m.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            context.assets.openFd("musica/$name.ogg").use { m.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            m.isLooping = true
            m.setVolume(0f, 0f)
            m.prepare()
            Voice(name, m)
        }.getOrNull()
    }

    private fun all() = listOfNotNull(now, drums) + leaving

    private fun quiet() {
        all().forEach { runCatching { it.player.release() } }
        leaving.clear()
        now = null
        drums = null
    }

    /** Silent while the game is out of sight. */
    fun hush() {
        hidden = true
        all().forEach { runCatching { it.player.pause() } }
    }

    fun wake() {
        hidden = false
        all().forEach { runCatching { it.player.start() } }
    }

    fun release() = quiet()

    private companion object {
        const val DRUMS = "luta"
        val WITH_DRUMS = setOf("aldeia", "moinho")
        const val FADE = 1.6f
        const val VOLUME = 0.55f
    }
}
