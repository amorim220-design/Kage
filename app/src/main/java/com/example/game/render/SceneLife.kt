package com.example.game.render

import kotlin.math.abs
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.engine.KageGameEngine
import com.example.game.engine.Storm
import com.example.game.model.GameConstants
import kotlin.math.floor
import kotlin.math.sin

/** Fire, lamps, mist and sky, prepared by ferramentas/faz_ambiente.py. */
class SceneSheets(
    val fire: ImageBitmap,
    val firewood: ImageBitmap,
    val warmth: ImageBitmap,
    val smoke: ImageBitmap,
    val mist: ImageBitmap,
    val post: ImageBitmap,
    val lamp: ImageBitmap,
    val clouds: ImageBitmap,
    val farBolt: ImageBitmap,
    val shrine: ImageBitmap,
    val scroll: ImageBitmap,
    val grass: ImageBitmap,
    val puddle: ImageBitmap,
    val moonlight: ImageBitmap,
    val lens: ImageBitmap
)

/** What moves in the village besides the fighters. Everything follows the clock of the world. */
internal object SceneLife {
    class Prop(val x: Float, val depth: Float, val size: Float)

    // In the yard between the path and the houses, where the ground dips and lets them show
    private val streetFires = listOf(Prop(8.4f, 0.80f, 1.0f), Prop(23.6f, 0.76f, 1.15f), Prop(40.6f, 0.80f, 1.0f), Prop(55.6f, 0.78f, 1.1f))
    private val streetLamps = listOf(Prop(2.6f, 0.90f, 1f), Prop(14.6f, 0.92f, 1f), Prop(30.2f, 0.90f, 1f), Prop(47.4f, 0.92f, 1f), Prop(62.6f, 0.90f, 1f), Prop(79.0f, 0.92f, 1f))

    var fires = streetFires
        private set
    var lamps = streetLamps
        private set
    private var placed: Any? = null

    /** The street has its own fires; a room says where its are. */
    fun settle(engine: KageGameEngine) {
        val room = engine.phase?.room?.takeIf { !it.street }
        if (placed === room) return
        placed = room
        fires = if (room == null) streetFires else room.things.filter { it.kind == "fogueira" }.map { Prop(it.x, it.depth, if (it.tall > 0f) it.tall else 1f) }
        lamps = if (room == null) streetLamps else room.things.filter { it.kind == "poste" }.map { Prop(it.x, it.depth, 1f) }
    }

    /** Where each fire and lamp falls on the path as it is seen now, how far it reaches and its strength. */
    inline fun eachFire(camX: Float, time: Float, use: (at: Float, reach: Float, power: Float) -> Unit) {
        for (k in fires.indices) use(camX + (fires[k].x - camX) * fires[k].depth, 3.2f, 0.92f + 0.08f * sin((time + k * 3.7f) * 11.3f))
        for (p in lamps) use(camX + (p.x - camX) * p.depth, 1.7f, 0.42f)
    }

    /** Fights ask for a calmer sky. Moves slowly, so the change is never seen. */
    private var calm = 1f
    private const val CALM_FIGHT = 0.60f

    /** 0 to 1, how much the sky is lit right now. */
    fun skyLight(engine: KageGameEngine): Float {
        val goal = if (engine.isInCombat() || engine.bossArenaLocked) CALM_FIGHT else 1f
        calm += (goal - calm) * 0.04f
        val s = Storm.current(engine.worldTime) ?: return 0f
        return Storm.light(s, engine.worldTime) * calm
    }

    /** 1 while exploring, 0 in a fight, where the phone has better things to draw. */
    private fun peace() = ((calm - CALM_FIGHT) / (1f - CALM_FIGHT) - 0.1f).coerceIn(0f, 1f)

    /** How much more light the whole sky and the houses get from the storm. */
    fun flare(light: Float): Float = 0.75f * light * peace()

    /** The cloud that lights up from inside and, now and then, a bolt far away. Pale violet: Kage's lightning is the blue one. */
    fun sky(scope: DrawScope, art: SceneSheets, engine: KageGameEngine, light: Float, shrine: Float) = with(scope) {
        if (light < 0.02f) return@with
        val s = Storm.current(engine.worldTime) ?: return@with
        val x = if (shrine > 0.5f) size.width * (0.20f + 0.10f * s.place) else size.width * (0.14f + 0.72f * s.place)
        val part = (s.place * 2.99f).toInt()
        val pw = art.clouds.width / 3
        val w = size.height * 1.15f
        val h = w * art.clouds.height / pw
        drawImage(
            art.clouds, IntOffset(part * pw, 0), IntSize(pw, art.clouds.height),
            IntOffset((x - w * 0.5f).toInt(), (-size.height * 0.10f).toInt()), IntSize(w.toInt(), h.toInt()),
            alpha = light.coerceAtMost(1f) * (1f - 0.65f * shrine), blendMode = BlendMode.Plus // the sky of the shrine is bright already
        )
        if (s.bolt >= 0 && shrine < 0.5f) {
            val age = Storm.sinceSwell(s, engine.worldTime)
            val show = (light / s.power) * (1f - ((age - 0.10f) / 0.42f).coerceIn(0f, 1f))
            if (show > 0.02f) {
                val bw = art.farBolt.width / 2
                val bh = size.height * 0.60f
                drawImage(
                    art.farBolt, IntOffset(s.bolt * bw, 0), IntSize(bw, art.farBolt.height),
                    IntOffset((x - bh * bw / art.farBolt.height * 0.5f).toInt(), (size.height * 0.02f).toInt()), IntSize((bh * bw / art.farBolt.height).toInt(), bh.toInt()),
                    alpha = show.coerceAtMost(1f) * 0.85f, blendMode = BlendMode.Plus
                )
            }
        }
    }

    /** Fires, lamps and mist of the yard. Drawn over the houses and under the path. */
    fun yard(scope: DrawScope, art: SceneSheets, camX: Float, ppu: Float, kickX: Float, time: Float, rise: Float = 0f, mist: Boolean = true) = with(scope) {
        val half = size.width * 0.5f
        fun place(p: Prop) = half + (p.x - camX) * ppu * p.depth + kickX * p.depth
        // Mist creeps along the yard, a little on its own and a little with the camera
        val mw = 15f * ppu
        val slide = (camX * 0.78f + time * 0.22f) * ppu
        var i = floor(slide / mw).toInt()
        val my = (size.height * 0.60f + rise * ppu * 0.8f).toInt()
        if (mist) while (i * mw - slide < size.width) {
            val left = floor(i * mw - slide).toInt()
            val right = floor((i + 1) * mw - slide).toInt()
            drawImage(art.mist, IntOffset.Zero, IntSize(art.mist.width, art.mist.height), IntOffset(left, my), IntSize(right - left, (size.height * 0.20f).toInt()))
            i++
        }
        for (k in lamps.indices) {
            val p = lamps[k]
            val u = ppu * p.depth
            val x = place(p)
            if (x < -3f * u || x > size.width + 3f * u) continue
            lamp(art, x, YardFloor.heightAt(p.depth) * size.height + rise * u, u, time, k)
        }
        for (k in fires.indices) {
            val p = fires[k]
            val u = ppu * p.depth * p.size
            val x = place(p)
            if (x < -3f * u || x > size.width + 3f * u) continue
            bonfire(art, x, YardFloor.heightAt(p.depth) * size.height + rise * ppu * p.depth, u, time + k * 3.7f)
        }
    }

    private fun DrawScope.bonfire(art: SceneSheets, x: Float, y: Float, u: Float, time: Float) {
        val flick = 0.80f + 0.09f * sin(time * 11.3f) + 0.07f * sin(time * 17.9f + 1f) + 0.04f * sin(time * 29f)
        // Light on the walls behind and on the wet ground
        softLight(art.warmth, x, y - 0.75f * u, 5.2f * u, 4.2f * u, 0.42f * flick)
        softLight(art.warmth, x, y + 0.05f * u, 3.6f * u, 0.75f * u, 0.60f * flick)
        for (s in 0..2) {
            val t = (time * 0.21f + s / 3f) % 1f
            val d = (0.8f + 1.5f * t) * u
            softLight(art.smoke, x + (0.55f * t * t + 0.10f * sin(time * 0.9f + s * 2f)) * u, y - (0.9f + 2.1f * t) * u, d, d, 0.62f * (t * 5f).coerceAtMost(1f) * (1f - t), null, BlendMode.SrcOver)
        }
        drawImage(
            art.firewood, IntOffset.Zero, IntSize(art.firewood.width, art.firewood.height),
            IntOffset((x - 0.62f * u).toInt(), (y - 0.36f * u).toInt()), IntSize((1.24f * u).toInt(), (0.46f * u).toInt())
        )
        softLight(art.warmth, x, y - 0.12f * u, 1.5f * u, 0.7f * u, 0.75f * flick)
        val step = (time * 15f).toInt()
        flame(art.fire, x - 0.24f * u, y - 0.05f * u, 0.74f * u, step + 5, false, 0.9f)
        flame(art.fire, x + 0.24f * u, y - 0.04f * u, 0.66f * u, step + 11, true, 0.9f)
        flame(art.fire, x, y - 0.02f * u, 1.18f * u, step, (step / 48) % 2 == 0, 1f)
        for (s in 0 until 6) {
            val t = (time * (0.42f + 0.06f * s) + s * 0.37f) % 1f
            val ex = x + (0.34f * sin(s * 2.4f) + 0.22f * sin(time * 1.7f + s * 1.3f) * t) * u
            val ey = y - (0.35f + 1.75f * t) * u
            drawLine(EMBER.copy(alpha = (1f - t) * 0.95f), Offset(ex, ey), Offset(ex + 0.02f * u, ey - 0.05f * u), 0.030f * u, StrokeCap.Round, blendMode = BlendMode.Plus)
        }
    }

    /** One tongue of the fire sheet, standing on ([x], [y]). */
    fun DrawScope.flame(sheet: ImageBitmap, x: Float, y: Float, h: Float, step: Int, flip: Boolean, alpha: Float, tint: ColorFilter? = null) {
        val fw = sheet.width / FRAMES
        val w = h * fw / sheet.height
        withTransform({ if (flip) scale(-1f, 1f, Offset(x, y)) }) {
            drawImage(
                sheet, IntOffset((step.mod(FRAMES)) * fw, 0), IntSize(fw, sheet.height),
                IntOffset((x - w * 0.5f).toInt(), (y - h).toInt()), IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1)),
                alpha = alpha, colorFilter = tint, blendMode = BlendMode.Plus
            )
        }
    }

    private fun DrawScope.lamp(art: SceneSheets, x: Float, y: Float, u: Float, time: Float, k: Int) {
        val h = 2.35f * u
        val w = h * art.post.width / art.post.height
        val left = x - w * 0.16f
        val top = y - h * 0.94f
        drawImage(art.post, IntOffset.Zero, IntSize(art.post.width, art.post.height), IntOffset(left.toInt(), top.toInt()), IntSize(w.toInt(), h.toInt()))
        // The lamp hangs from the arm and swings with the wind
        val hook = Offset(left + w * (29f / 70f), top + h * (17f / 150f))
        val lh = h * (50f / 150f)
        val lw = lh * art.lamp.width / art.lamp.height
        val swing = 5.5f * sin(time * 1.55f + k * 1.9f) + 3f * sin(time * 0.63f + k) * sin(time * 2.7f)
        val glow = 0.82f + 0.08f * sin(time * 7.1f + k) + 0.06f * sin(time * 12.7f + k * 2f)
        withTransform({ rotate(swing, hook) }) {
            val c = Offset(hook.x, hook.y + lh * 0.52f)
            softLight(art.warmth, c.x, c.y, 2.3f * u, 2.3f * u, 0.34f * glow, LAMP)
            drawImage(art.lamp, IntOffset.Zero, IntSize(art.lamp.width, art.lamp.height), IntOffset((hook.x - lw * 0.48f).toInt(), (hook.y - lh * 0.06f).toInt()), IntSize(lw.toInt(), lh.toInt()))
            softLight(art.warmth, c.x, c.y, 0.52f * u, 0.62f * u, glow)
        }
    }

    /** Leaves in the wind and drops breaking on the path. Drawn with the fighters' ground. */
    /** Shafts of moonlight over the ruins, behind the fighters. They come and go slowly, and the lightning fills them. */
    fun moonlight(scope: DrawScope, art: SceneSheets, camX: Float, time: Float, storm: Float) = with(scope) {
        val w = size.width * 0.78f
        val gap = size.width * 1.15f
        val slide = camX * 0.055f * size.width
        var i = floor((slide - w) / gap).toInt()
        while (i * gap - slide < size.width) {
            val breath = 0.78f + 0.22f * sin(time * 0.35f + i * 2.4f)
            drawImage(
                art.moonlight, IntOffset.Zero, IntSize(art.moonlight.width, art.moonlight.height), IntOffset((i * gap - slide).toInt(), 0),
                IntSize(w.toInt(), (size.height * 0.80f).toInt()), alpha = (breath + storm * 0.5f).coerceAtMost(1f), blendMode = BlendMode.Plus
            )
            i++
        }
    }

    /** The dark edge of a lens. The middle of the picture, where the fight is, stays as it is. */
    fun lens(scope: DrawScope, art: SceneSheets) = with(scope) {
val w = size.width.toInt() + 1
        val h = size.height.toInt() + 1
        val iw = art.lens.width
        val ih = art.lens.height
        // The middle is empty: painting it would cost the phone the same as the edges
        fun piece(l: Int, t: Int, r: Int, b: Int) = drawImage(
            art.lens, IntOffset(iw * l / 16, ih * t / 16), IntSize(iw * (r - l) / 16, ih * (b - t) / 16),
            IntOffset(w * l / 16, h * t / 16), IntSize(w * r / 16 - w * l / 16, h * b / 16 - h * t / 16)
        )
        piece(0, 0, 16, 4)
        piece(0, 4, 4, 13)
        piece(12, 4, 16, 13)
        piece(0, 13, 16, 16)
    }

    private var bars = 0f
    private var barsAt = 0f

    /** Two black bars close in while the boss makes its entrance, bursts out of the bell or falls, and open again for the fight. */
    fun bars(scope: DrawScope, engine: KageGameEngine) = with(scope) {
        val dt = (engine.worldTime - barsAt).coerceIn(0f, 0.1f)
        barsAt = engine.worldTime
        bars += ((if (engine.bossScene()) 1f else 0f) - bars) * (dt * 5f).coerceAtMost(1f)
        if (bars < 0.01f) return@with
        val h = size.height * 0.085f * bars
        drawRect(Color.Black, Offset.Zero, Size(size.width, h))
        drawRect(Color.Black, Offset(0f, size.height - h), Size(size.width, h))
    }

    fun air(scope: DrawScope, engine: KageGameEngine, camX: Float, ppu: Float, time: Float, toScreenX: (Float) -> Float, toScreenY: (Float) -> Float) = with(scope) {
        val span = size.width / ppu + 3f
        for (s in 0 until 9) {
            val speed = 1.5f + 0.35f * (s % 4)
            val raw = s * 7.31f - time * speed + 0.5f * sin(time * 0.8f + s)
            val wx = raw - floor((raw - camX) / span + 0.5f) * span
            val wy = engine.cameraY + 0.5f + (s * 1.37f) % 3.6f + 0.35f * sin(time * 1.3f + s * 2.1f)
            val a = time * (2.2f + 0.4f * (s % 3)) + s
            val l = 0.055f * ppu
            val c = Offset(toScreenX(wx), toScreenY(wy))
            val dx = l * sin(a)
            val dy = l * 0.6f * sin(a * 1.3f + 1f)
            drawLine(if (s % 3 == 0) LEAF_DRY else LEAF, Offset(c.x - dx, c.y - dy), Offset(c.x + dx, c.y + dy), 0.045f * ppu, StrokeCap.Round)
        }
        for (s in 0 until 8) {
            val clock = time * 2.6f + s * 0.31f
            val turn = floor(clock)
            val t = clock - turn
            val pick = sin(turn * 12.9898f + s * 78.233f) * 43758.547f
            val wx = camX + ((pick - floor(pick)) - 0.5f) * (span - 3f)
            val x = toScreenX(wx)
            val y = toScreenY(engine.ground.floor(wx, engine.cameraY + 2f)) + 0.06f * ppu
            val r = (0.03f + 0.09f * t) * ppu
            val up = 0.09f * ppu * t * (1.6f - t)
            val color = DROP.copy(alpha = 0.42f * (1f - t))
            drawLine(color, Offset(x - r * 0.4f, y - up * 0.3f), Offset(x - r, y - up), 1.6f)
            drawLine(color, Offset(x + r * 0.4f, y - up * 0.3f), Offset(x + r, y - up), 1.6f)
        }
    }

    /** The checkpoint: an old stone lantern that wakes up with a blue flame when Kage goes by. */
    fun shrine(scope: DrawScope, art: SceneSheets, vfx: CombatSheets, x: Float, y: Float, ppu: Float, time: Float, on: Boolean, litAt: Float) = with(scope) {
        val h = 2.28f * ppu
        val w = h * art.shrine.width / art.shrine.height
        if (x < -3f * ppu || x > size.width + 3f * ppu) return@with
        val age = time - litAt
        val wake = if (!on) 0f else (age / 0.45f).coerceIn(0f, 1f)
        val glow = wake * (0.86f + 0.08f * sin(time * 6.3f) + 0.06f * sin(time * 13.1f))
        val fx = x
        val top = y + 0.07f * ppu - h * SHRINE_FOOT
        val fy = top + h * SHRINE_FLAME
        // Its shadow lies on the path, the way every body's does; the flame takes it away
        softLight(vfx.soft, x + 0.42f * ppu, y + 0.10f * ppu, 2.5f * ppu, 0.46f * ppu, 0.62f * (1f - 0.75f * wake), DARK, BlendMode.SrcOver)
        softLight(vfx.soft, x, y + 0.04f * ppu, 1.7f * ppu, 0.34f * ppu, 0.75f, DARK, BlendMode.SrcOver)
        // On the wall behind, only a breath of light
        if (wake > 0f) softLight(vfx.soft, x, fy, 3.6f * ppu, 3.0f * ppu, 0.26f * glow, BLUE)
        drawImage(art.shrine, IntOffset.Zero, IntSize(art.shrine.width, art.shrine.height), IntOffset((x - w * 0.5f).toInt(), top.toInt()), IntSize(w.toInt(), h.toInt()))
        if (wake <= 0f) return@with
        val step = (time * 13f).toInt()
        softLight(vfx.soft, fx, fy - 0.10f * ppu, 0.80f * ppu, 0.72f * ppu, 0.85f * glow, BLUE)
        flame(art.fire, fx, fy, 0.34f * ppu * (0.4f + 0.6f * wake), step, false, wake, BLUE_FIRE)
        // Cold light runs over the wet stones around the base
        softLight(vfx.soft, x, y + 0.16f * ppu, 4.2f * ppu, 0.62f * ppu, 0.42f * glow, BLUE)
        // The flame leaps out as it catches
        if (age < 0.9f) {
            val out = (age / 0.9f)
            val burst = (1f - out) * (1f - out)
            softLight(vfx.soft, x, fy, (3f + 5f * out) * ppu, (3f + 5f * out) * ppu, 0.8f * burst, BLUE)
            softLight(vfx.glint, x, fy - 0.1f * ppu, (1.2f + 1.6f * out) * ppu, (1.2f + 1.6f * out) * ppu, burst, BLUE)
            flame(art.fire, x, fy + 0.05f * ppu, (0.5f + 1.1f * sin(out * 3.1416f)) * ppu, step, true, burst, BLUE_FIRE)
        }
        for (s in 0 until 3) {
            val t = (time * (0.30f + 0.05f * s) + s * 0.41f) % 1f
            val ex = x + (0.16f * sin(s * 2.4f) + 0.16f * sin(time * 1.4f + s * 2f) * t) * ppu
            drawLine(BLUE_EMBER.copy(alpha = (1f - t) * 0.9f * wake), Offset(ex, fy - (0.5f + 1.1f * t) * ppu), Offset(ex, fy - (0.54f + 1.1f * t) * ppu), 0.026f * ppu, StrokeCap.Round, blendMode = BlendMode.Plus)
        }
    }

    private class Pool(val at: Float, val below: Float, val width: Float, val height: Float, val flip: Boolean)

    // In the drawing of the path (a share of its width, and world units under the edge Kage walks on)
    private val pools = listOf(Pool(0.135f, 0.42f, 3.1f, 0.50f, false), Pool(0.395f, 0.27f, 1.7f, 0.28f, true), Pool(0.925f, 0.33f, 2.5f, 0.42f, false))

    /**
     * Rain water standing on the path. It never stops moving: the light runs over it, drops open rings, it gives back
     * the fires and the lightning, and Kage's steps shake it.
     */
    fun puddles(scope: DrawScope, art: SceneSheets, engine: KageGameEngine, ppu: Float, storm: Float, toScreenX: (Float) -> Float, toScreenY: (Float) -> Float) = with(scope) {
        val time = engine.worldTime
        val tileW = GameConstants.L04_TILE_WIDTH
        val half = size.width * 0.5f / ppu + 2f
        val fw = art.puddle.width / 4
        val fh = art.puddle.height / 4
        for (tile in floor((engine.cameraX - half) / tileW).toInt()..floor((engine.cameraX + half) / tileW).toInt()) {
            if (tile < 0) continue
            val turned = tile % 2 == 1                              // the path is drawn mirrored on these
            for ((k, p) in pools.withIndex()) {
                val wx = (tile + if (turned) 1f - p.at else p.at) * tileW
                if (abs(wx - engine.cameraX) > half) continue
                val x = toScreenX(wx)
                val y = toScreenY(GameConstants.groundElevationAt(wx) - p.below)
                val w = p.width * ppu
                val h = p.height * ppu
                val to = IntOffset((x - w * 0.5f).toInt(), (y - h * 0.5f).toInt())
                val box = IntSize(w.toInt(), h.toInt())
                val clock = time * 9f + k * 5.3f + tile * 2.7f
                val f = floor(clock)
                val blend = clock - f
                fun frame(n: Int, alpha: Float, mode: BlendMode) = drawImage(
                    art.puddle, IntOffset(n.mod(4) * fw, n.mod(16) / 4 * fh), IntSize(fw, fh), to, box, alpha = alpha, blendMode = mode
                )
                withTransform({ if (p.flip != turned) scale(-1f, 1f, Offset(x, y)) }) {
                    // One frame melts into the next, so the water has no steps
                    frame(f.toInt(), 1f, BlendMode.SrcOver)
                    frame(f.toInt() + 1, blend, BlendMode.SrcOver)
                    if (storm > 0.05f) frame(f.toInt(), (storm * 0.75f).coerceAtMost(1f), BlendMode.Plus)
                }
                // The fire on the water: a broken streak that never stands still
                eachFire(engine.cameraX, time) { at, reach, power ->
                    val d = (at - wx) / (reach * 0.8f)
                    if (abs(d) < 1f) {
                        val fx = x + (at - wx).coerceIn(-p.width * 0.28f, p.width * 0.28f) * ppu
                        val glow = power * (1f - d * d)
                        for (s in 0..2) softLight(
                            art.warmth, fx + 0.07f * ppu * sin(time * (2.7f + s) + s * 2f), y + (s - 1) * h * 0.24f,
                            (0.46f - 0.07f * s) * ppu, 0.13f * ppu, glow * (0.85f + 0.15f * sin(time * 9f + s))
                        )
                    }
                }
                // Drops
                for (s in 0..2) {
                    val drop = time * 1.15f + s * 0.37f + k * 0.21f
                    val turn = floor(drop)
                    val t = drop - turn
                    val r = sin(turn * 12.9898f + s * 78.233f + k * 37.7f + tile) * 43758.547f
                    val a = r - floor(r)
                    val b = (a * 7.13f) - floor(a * 7.13f)
                    ring(x + (a - 0.5f) * w * 0.62f, y + (b - 0.5f) * h * 0.42f, (0.04f + 0.20f * t) * ppu, h / w, 0.55f * (1f - t), ppu)
                }
                // Steps
                val kage = engine.player
                if (kage.onGround && abs(kage.vx) > 0.8f && abs(kage.x - wx) < p.width * 0.42f) for (s in 0..1) {
                    val t = (time * 2.6f + s * 0.5f) % 1f
                    ring(toScreenX(kage.x), y - h * 0.16f, (0.10f + 0.42f * t) * ppu, h / w, 0.80f * (1f - t), ppu)
                }
            }
        }
    }

    private fun DrawScope.ring(x: Float, y: Float, r: Float, squash: Float, alpha: Float, ppu: Float) {
        val flat = r * (squash * 1.7f).coerceIn(0.2f, 0.45f)
        drawOval(DROP.copy(alpha = alpha), Offset(x - r, y - flat), Size(r * 2f, flat * 2f), style = Stroke(0.016f * ppu))
    }

    // Smoke from what still burns inside the ruins, behind the yard
    private val chimneys = listOf(Prop(5.2f, 0.67f, 1.0f), Prop(16.4f, 0.67f, 1.25f), Prop(27.5f, 0.67f, 1.0f), Prop(37.0f, 0.67f, 1.3f), Prop(48.5f, 0.67f, 1.1f), Prop(59.0f, 0.67f, 1.2f))

    /** Columns of smoke rising from the ruins and leaning with the wind. Drawn before the houses, which hide where they start. */
    fun smoke(scope: DrawScope, art: SceneSheets, camX: Float, ppu: Float, kickX: Float, time: Float) = with(scope) {
        val puffs = if (peace() > 0.5f) 3 else 2
        for ((k, p) in chimneys.withIndex()) {
            val u = ppu * p.depth * p.size
            val x = size.width * 0.5f + (p.x - camX) * ppu * p.depth + kickX * p.depth
            if (x < -4f * u || x > size.width + 3f * u) continue
            val y = size.height * 0.40f
            for (s in 0 until puffs) {
                val t = (time * 0.075f + s / puffs.toFloat() + k * 0.31f) % 1f
                val d = (1.6f + 2.6f * t) * u
                softLight(
                    art.smoke, x + (2.2f * t * t + 0.22f * sin(time * 0.6f + s * 2.1f + k) * t) * u, y - 3.1f * t * u, d, d * 0.9f,
                    (t * 5f).coerceAtMost(1f) * (1f - t), null, BlendMode.SrcOver
                )
            }
        }
    }

    /** Sparks that the wind carries up from the fires, all over the street, in front of the fighters. */
    fun sparks(scope: DrawScope, vfx: CombatSheets, camX: Float, rise: Float, ppu: Float, time: Float, toScreenX: (Float) -> Float, toScreenY: (Float) -> Float) = with(scope) {
        val span = size.width / ppu + 2f
        for (s in 0 until if (peace() > 0.5f) 28 else 15) {
            val clock = time * (0.16f + 0.018f * (s % 5)) + s * 0.387f
            val life = clock - floor(clock)
            val r = sin(floor(clock) * 12.9898f + s * 78.233f) * 43758.547f
            val pick = r - floor(r)
            val raw = pick * span + s * 1.9f + 1.1f * life + 0.30f * sin(time * 1.5f + s * 1.7f)
            val wx = raw - floor((raw - camX) / span + 0.5f) * span
            val wy = rise + 0.1f + 4.9f * life + 0.10f * sin(time * 2.3f + s)
            val glow = (life * 6f).coerceAtMost(1f) * (1f - life) * (0.72f + 0.28f * sin(time * 14f + s * 2.2f))
            val c = Offset(toScreenX(wx), toScreenY(wy))
            val big = 0.75f + 0.5f * pick
            if (s % 3 == 0) softLight(vfx.soft, c.x, c.y, 0.34f * ppu * big, 0.34f * ppu * big, 0.75f * glow, AMBER)
            drawLine(EMBER.copy(alpha = glow), c, Offset(c.x - 0.026f * ppu, c.y + 0.065f * ppu * big), 0.038f * ppu * big, StrokeCap.Round, blendMode = BlendMode.Plus)
        }
    }

    /** Grass along the edge of the path, in front of the fighters, so their feet walk through it. */
    fun grass(scope: DrawScope, art: SceneSheets, camX: Float, ppu: Float, time: Float, toScreenX: (Float) -> Float, toScreenY: (Float) -> Float) = with(scope) {
        val half = size.width * 0.5f / ppu + 1f
        val cell = art.grass.width / TUFTS
        for (i in floor((camX - half) / TUFT_STEP).toInt()..floor((camX + half) / TUFT_STEP).toInt()) {
            val r = sin(i * 12.9898f) * 43758.547f
            val pick = r - floor(r)
            val wx = (i + 0.15f + 0.7f * pick) * TUFT_STEP
            if (wx < 0f || !GameConstants.grassAt(wx)) continue
            val w = (0.80f + 0.45f * pick) * ppu
            val h = w * art.grass.height / cell
            val x = toScreenX(wx)
            val y = toScreenY(GameConstants.groundElevationAt(wx)) + 0.13f * ppu
            withTransform({
                // The wind leans it from the root
                transform(Matrix().apply { this[1, 0] = 0.07f * sin(time * 1.3f + wx) + 0.03f * sin(time * 3.1f + wx * 2f); this[3, 0] = -this[1, 0] * y })
            }) {
                drawImage(art.grass, IntOffset((i.mod(TUFTS)) * cell, 0), IntSize(cell, art.grass.height), IntOffset((x - w * 0.5f).toInt(), (y - h).toInt()), IntSize(w.toInt(), h.toInt()))
            }
        }
    }

    /** The lost record: a scroll that floats over the path. */
    fun scroll(scope: DrawScope, art: SceneSheets, vfx: CombatSheets, x: Float, y: Float, ppu: Float, time: Float) = with(scope) {
        val cy = y - (0.85f + 0.06f * sin(time * 2f)) * ppu
        softLight(vfx.soft, x, cy, 2.1f * ppu, 2.1f * ppu, 0.40f + 0.10f * sin(time * 3f), AMBER)
        softLight(vfx.soft, x, y, 1.4f * ppu, 0.30f * ppu, 0.35f, AMBER)
        val w = 0.80f * ppu
        val h = w * art.scroll.height / art.scroll.width
        withTransform({ rotate(4f * sin(time * 1.3f), Offset(x, cy)) }) {
            drawImage(art.scroll, IntOffset.Zero, IntSize(art.scroll.width, art.scroll.height), IntOffset((x - w * 0.5f).toInt(), (cy - h * 0.5f).toInt()), IntSize(w.toInt(), h.toInt()))
        }
    }

    /** What closes the arena while the Guardian stands: a wall of violet fire. */
    fun barrier(scope: DrawScope, art: SceneSheets, vfx: CombatSheets, x: Float, y: Float, ppu: Float, time: Float) = with(scope) {
        if (x < -2f * ppu || x > size.width + 2f * ppu) return@with
        softLight(vfx.soft, x, y - 1.2f * ppu, 1.5f * ppu, 4.2f * ppu, 0.44f + 0.06f * sin(time * 5f), VIOLET)
        val step = (time * 14f).toInt()
        flame(art.fire, x + 0.20f * ppu, y + 0.10f * ppu, 1.9f * ppu, step + 9, true, 0.50f, VIOLET_FIRE)
        flame(art.fire, x, y + 0.12f * ppu, 2.9f * ppu, step, false, 0.62f, VIOLET_FIRE)
    }

    private const val FRAMES = 16
    private const val TUFTS = 4
    private const val TUFT_STEP = 0.95f
    private const val SHRINE_FLAME = 110f / 301f              // in the drawing: the bottom of the window
    private const val SHRINE_FOOT = 270f / 301f               // and where the stone meets the ground
    private val DARK = lightTint(Color.Black)
    private val EMBER = Color(0xFFFF9A3C)
    private val BLUE_EMBER = Color(0xFF7FD8FF)
    private val LEAF = Color(0xB0202A26)
    private val LEAF_DRY = Color(0xB04A3A26)
    private val DROP = Color(0xFFB8D4F0)
    private val LAMP = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(0.55f, 0f, 0f, 0f, 0f, 0f, 1.25f, 0f, 0f, 0f, 0f, 0f, 4.2f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
    private val BLUE = lightTint(Color(0xFF4FB4FF))
    private val AMBER = lightTint(Color(0xFFFFB45A))
    private val VIOLET = lightTint(Color(0xFF8A50E0))
    // The same fire with its colours turned round
    private val BLUE_FIRE = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(0f, 0.25f, 0.9f, 0f, 0f, 0.15f, 0.85f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
    private val VIOLET_FIRE = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(0.55f, 0.10f, 0.3f, 0f, 0f, 0.05f, 0.35f, 0.4f, 0f, 0f, 0.95f, 0.1f, 0f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
}
