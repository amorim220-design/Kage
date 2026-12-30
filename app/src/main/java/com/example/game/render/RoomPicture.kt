package com.example.game.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.assets.KageAssetStore
import com.example.game.assets.RoomArt
import com.example.game.engine.KageGameEngine
import com.example.game.engine.Phase
import com.example.game.model.*
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin

/**
 * Draws a room of a phase: its walls or its buildings, the ground whatever its shape, ladders, planks and everything that can
 * be used. The skins of the ground are 160 pixels to a world unit and follow any slope.
 */
internal class RoomPicture {
    private var camX = 0f
    private var camY = 0f
    private var ppu = 1f
    private var kickX = 0f
    private var baseY = 0f                     // where height 0 is on the screen, with the camera at 0
    private var bright = false
    private var sorted: Room? = null
    private var behind: List<Thing> = emptyList()

    private fun DrawScope.sx(x: Float) = size.width * 0.5f + (x - camX) * ppu + kickX
    private fun sy(y: Float) = baseY - (y - camY) * ppu

    fun look(engine: KageGameEngine, ppu: Float, kickX: Float, baseY: Float) {
        camX = engine.cameraX
        camY = engine.cameraY
        this.ppu = ppu
        this.kickX = kickX
        this.baseY = baseY
        bright = engine.highBrightness
    }

    // ---------------------------------------------------------------- behind

    /** The night under the far village: a valley full of mist, seen from the roofs, the bridge and the stairs. */
    fun valley(scope: DrawScope, top: Float) = with(scope) {
        val soft = size.height * 0.10f
        if (top < size.height) {
            drawRect(Brush.verticalGradient(listOf(HAZE.copy(alpha = 0f), HAZE), top - soft, top), Offset(0f, top - soft), Size(size.width, soft + 1f))
            drawRect(Brush.verticalGradient(listOf(HAZE, HAZE_LOW, DEEP), top, maxOf(top + size.height * 0.55f, size.height)), Offset(0f, top), Size(size.width, size.height - top))
        }
    }

    /** Everything farther than the path. */
    fun back(scope: DrawScope, engine: KageGameEngine, assets: KageAssetStore) = with(scope) {
        val room = engine.phase!!.room
        val art = assets.rooms
        when (room.theme) {
            "cripta" -> wall(art.of("salas/parede_cripta"), 0f)
            "madeira" -> wall(art.of("salas/parede_moinho"), 0f)
        }
        if (sorted !== room) {
            sorted = room
            behind = room.things.filter { it.depth < 0.995f }.sortedBy { it.depth }
        }
        for (t in behind) far(engine, art, t)
    }

    /** The wall behind a closed place, repeated as far as needed, a little slower than the path. */
    private fun DrawScope.wall(image: ImageBitmap?, foot: Float) {
        if (image == null) return
        val u = ppu * WALL_DEPTH
        val w = 14f * u
        val h = w * image.height / image.width
        val left = size.width * 0.5f - camX * u + kickX * WALL_DEPTH
        val bottom = baseY - (foot - 0.6f - camY) * u
        for (i in floor(-left / w).toInt()..floor((size.width - left) / w).toInt()) {
            var top = bottom - h * (floor(bottom / h) + 1f)
            while (top < size.height) {
                picture(image, left + i * w, top, w + 1f, h + 1f)
                top += h
            }
        }
    }

    private fun DrawScope.picture(image: ImageBitmap, x: Float, y: Float, w: Float, h: Float, turned: Boolean = false, alpha: Float = 1f, light: Float = 1f, blend: BlendMode = BlendMode.SrcOver) {
        if (x > size.width || x + w < 0f || y > size.height || y + h < 0f) return
        val left = floor(x).toInt()
        val top = floor(y).toInt()
        withTransform({ if (turned) scale(-1f, 1f, Offset(x + w * 0.5f, y)) }) {
            drawImage(
                image, IntOffset.Zero, IntSize(image.width, image.height), IntOffset(left, top), IntSize(ceil(w).toInt().coerceAtLeast(1), ceil(h).toInt().coerceAtLeast(1)),
                alpha = alpha, colorFilter = dim(light), blendMode = blend
            )
        }
    }

    private val dims = HashMap<Int, ColorFilter>()

    private fun dim(light: Float): ColorFilter? {
        val k = (light * (if (bright) 1.35f else 1f) * 20f).toInt()
        if (k == 20) return null
        return dims.getOrPut(k) { val v = k / 20f; ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(v, 0f, 0f, 0f, 0f, 0f, v, 0f, 0f, 0f, 0f, 0f, v, 0f, 0f, 0f, 0f, 0f, 1f, 0f))) }
    }

    /** A building or an object behind the path. Without a height of its own it stands in the yard. */
    private fun DrawScope.far(engine: KageGameEngine, art: RoomArt, t: Thing) {
        if (!engine.phase!!.state.has(t.needs)) return
        val image = art.of(RoomArt.picturesOf(t.kind).firstOrNull() ?: return) ?: return
        val u = ppu * t.depth
        val h = t.tall * u
        val w = h * image.width / image.height
        val x = size.width * 0.5f + (t.x - camX) * u + kickX * t.depth
        val foot = if (t.y == null) YardFloor.heightAt(t.depth) * size.height + camY * u else baseY - (t.y - camY) * u
        picture(image, x - w * 0.5f, foot - h, w, h, t.turned, light = t.dim)
    }

    // ---------------------------------------------------------------- the ground

    private val shape = Path()
    private val mesh = FloatArray((MESH + 1) * 2 * 2)

    fun ground(scope: DrawScope, engine: KageGameEngine, assets: KageAssetStore, storm: Float) = with(scope) {
        val phase = engine.phase!!
        val room = phase.room
        val art = assets.rooms
        val half = size.width * 0.5f / ppu + 0.5f
        for (t in room.things) if (t.kind == "agua") water(art.of("salas/agua"), t, engine.worldTime)
        for (b in room.blocks) if (phase.state.stands(b.id) && b.x1 > camX - half && b.x0 < camX + half) block(art, b)
        for (e in room.earth) if (e.right > camX - half && e.left < camX + half) earth(art, e)
        for (p in phase.state.planks) if (p.plan.material == "telha" && !p.plan.crumbles && p.x1 > camX - half && p.x0 < camX + half &&
            room.things.none { it.kind.startsWith("p_") && it.depth > 0.95f && it.x > p.x0 && it.x < p.x1 }) house(art, p, phase.ground)
        for (l in room.ladders) if (abs(l.x - camX) < half + 1f) ladder(art.of("objetos/escada"), l)
        for (p in phase.state.planks) if (p.plan.material == "madeira" && p.plan.to == null && !p.plan.crumbles && p.solid && p.x1 > camX - half && p.x0 < camX + half) posts(art, p, phase.ground)
        for (p in phase.state.planks) if (p.x1 > camX - half && p.x0 < camX + half) plank(art, p, engine.worldTime)
        if (storm > 0.03f && room.theme !in INSIDE) drawRect(Color(0xFF9FC4FF).copy(alpha = 0.05f * storm), Offset.Zero, size, blendMode = BlendMode.Plus)
    }

    private fun DrawScope.earth(art: RoomArt, e: Earth) {
        val skin = art.of("salas/pele_${e.material}") ?: return
        val stone = if (e.material == "terra") "terra" else "pedra"
        val half = size.width * 0.5f / ppu + 0.5f
        if (sx(e.right) < -2f || sx(e.left) > size.width + 2f) return
        val pts = e.points
        val foot = size.height + 4f
        // The mass under the skin
        shape.reset()
        shape.moveTo(sx(pts[0].x), foot)
        for (p in pts) shape.lineTo(sx(p.x), sy(p.y) + 0.30f * ppu)
        shape.lineTo(sx(pts.last().x), foot)
        shape.close()
        var tall = false
        for (p in pts) if (p.x > camX - half - 4f && p.x < camX + half + 4f && p.y > camY + 0.4f) tall = true
        val core = if (tall) art.of("salas/miolo_$stone") else null
        clipPath(shape) {
            drawRect(DEEP, Offset(maxOf(0f, sx(e.left)), 0f), Size(minOf(size.width, sx(e.right)) - maxOf(0f, sx(e.left)), size.height))
            if (core != null) {
                val t = core.width / PIXELS * ppu
                val x0 = sx(0f)
                val y0 = sy(0f)
                for (i in floor((maxOf(0f, sx(e.left)) - x0) / t).toInt()..floor((minOf(size.width, sx(e.right)) - x0) / t).toInt())
                    for (j in floor(-y0 / t).toInt()..floor((size.height - y0) / t).toInt()) picture(core, x0 + i * t, y0 + j * t, t + 1f, t + 1f, light = 0.8f)
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, DEEP.copy(alpha = 0.85f)), size.height * 0.35f, size.height), Offset.Zero, size)
            }
        }
        // The sides of cliffs and of pits
        art.of("salas/face_$stone")?.let { face ->
            cliff(face, e.left, pts.first().y, camY - 4f, leftSide = true)
            cliff(face, e.right, pts.last().y, camY - 4f, leftSide = false)
            for (k in 0 until pts.size - 1) {
                val a = pts[k]
                val b = pts[k + 1]
                if (b.x - a.x < 0.001f && abs(b.y - a.y) > 0.05f) cliff(face, a.x, maxOf(a.y, b.y), minOf(a.y, b.y), leftSide = b.y > a.y)
            }
        }
        // And the skin over it, one stretch between cliffs after the other
        var from = 0
        for (k in 1..pts.size) {
            if (k == pts.size || pts[k].x - pts[k - 1].x < 0.001f) {
                if (k - 1 > from) skin(skin, e, from, k - 1, half)
                from = k
            }
        }
    }

    private fun DrawScope.cliff(face: ImageBitmap, x: Float, top: Float, bottom: Float, leftSide: Boolean) {
        if (abs(x - camX) > size.width * 0.5f / ppu + 1.5f) return
        val w = face.width / PIXELS * ppu
        val h = (top - bottom - 0.12f) * ppu
        if (h <= 2f) return
        val y0 = sy(top - 0.12f)
        val x0 = sx(x) - (if (leftSide) 0.09f * ppu else w - 0.09f * ppu)
        val full = face.height / PIXELS * ppu
        var y = 0f
        while (y < h) {
            val part = minOf(full, h - y)
            val y1 = y0 + y
            if (y1 < size.height && y1 + part > 0f) withTransform({ if (!leftSide) scale(-1f, 1f, Offset(x0 + w * 0.5f, y1)) }) {
                drawImage(face, IntOffset.Zero, IntSize(face.width, (face.height * part / full).toInt().coerceAtLeast(1)), IntOffset(x0.toInt(), y1.toInt()), IntSize(w.toInt(), part.toInt() + 1), colorFilter = dim(1f))
            }
            y += part
        }
    }

    private fun DrawScope.skin(image: ImageBitmap, e: Earth, from: Int, until: Int, half: Float) {
        val pts = e.points
        val x0 = maxOf(pts[from].x, camX - half - 0.5f)
        val x1 = minOf(pts[until].x, camX + half + 0.5f)
        if (x1 <= x0) return
        val tile = image.width / PIXELS
        val up = SKIN_UP / PIXELS
        val down = (image.height - SKIN_UP) / PIXELS
        var level = true
        for (k in from until until) if (abs(pts[k + 1].y - pts[k].y) > 0.01f) level = false
        for (i in floor(x0 / tile).toInt()..floor(x1 / tile).toInt()) {
            val a = maxOf(x0, i * tile)
            val b = minOf(x1, (i + 1) * tile)
            if (b - a < 0.01f) continue
            if (level) {
                val s0 = ((a - i * tile) * PIXELS).toInt()
                val s1 = ((b - i * tile) * PIXELS).toInt().coerceAtMost(image.width)
                val left = floor(sx(a)).toInt()
                drawImage(image, IntOffset(s0, 0), IntSize((s1 - s0).coerceAtLeast(1), image.height), IntOffset(left, floor(sy(pts[from].y + up)).toInt()), IntSize(ceil(sx(b)).toInt() - left + 1, ceil((up + down) * ppu).toInt()), colorFilter = dim(1f))
                continue
            }
            // Folded over the slope: the whole picture is laid down, and what falls outside is pressed to nothing
            for (c in 0..MESH) {
                val x = (i * tile + tile * c / MESH)
                val at = x.coerceIn(pts[from].x, pts[until].x)
                val y = between(pts, from, until, at)
                mesh[c * 2] = sx(at)
                mesh[c * 2 + 1] = sy(y + up)
                val low = (MESH + 1 + c) * 2
                mesh[low] = sx(at)
                mesh[low + 1] = sy(y - down)
            }
            MeshCanvas.body(drawContext.canvas, image, MESH, 1, mesh, 1f, 0, if (bright) 0.8f else 0f)
        }
    }

    private fun between(pts: List<Spot>, from: Int, until: Int, x: Float): Float {
        for (k in from until until) if (x <= pts[k + 1].x) return pts[k].y + (pts[k + 1].y - pts[k].y) * ((x - pts[k].x) / (pts[k + 1].x - pts[k].x)).coerceIn(0f, 1f)
        return pts[until].y
    }

    private fun DrawScope.block(art: RoomArt, b: Block) {
        val x = sx(b.x0)
        val y = sy(b.y1)
        val w = (b.x1 - b.x0) * ppu
        val h = (b.y1 - b.y0) * ppu
        when (b.material) {
            "pedra" -> {
                val core = art.of("salas/miolo_pedra") ?: return
                clipped(x, y, w, h) {
                    val t = core.width / PIXELS * ppu
                    for (i in floor((maxOf(0f, x) - sx(0f)) / t).toInt()..floor((minOf(size.width, x + w) - sx(0f)) / t).toInt())
                        for (j in floor((maxOf(0f, y) - sy(0f)) / t).toInt()..floor((minOf(size.height, y + h) - sy(0f)) / t).toInt()) picture(core, sx(0f) + i * t, sy(0f) + j * t, t + 1f, t + 1f, light = 1.5f)
                    drawRect(Brush.horizontalGradient(listOf(Color(0x40A8C8FF), Color.Transparent, Color(0x90000000)), x, x + w), Offset(x, y), Size(w, h))
                }
                val skin = art.of("salas/pele_pedra") ?: return
                val from = ((b.x0 * 2.7f).mod(8f) * PIXELS).toInt()
                val n = ((b.x1 - b.x0) * PIXELS).toInt().coerceAtMost(skin.width - from)
                drawImage(skin, IntOffset(from, 0), IntSize(n, SKIN_UP.toInt() + 46), IntOffset(x.toInt(), (y - SKIN_UP / PIXELS * ppu).toInt()), IntSize(w.toInt(), ((SKIN_UP + 46) / PIXELS * ppu).toInt()), colorFilter = dim(1f))
            }
            "madeira" -> {
                val beam = art.of("salas/viga") ?: return
                // Lying or standing, the grain runs along it
                if (w >= h) drawImage(beam, IntOffset.Zero, IntSize((beam.height * w / h).toInt().coerceIn(20, beam.width), beam.height), IntOffset(x.toInt(), y.toInt()), IntSize(w.toInt() + 1, h.toInt() + 1), colorFilter = dim(1f))
                else withTransform({ rotate(90f, Offset(x + w, y)) }) {
                    drawImage(beam, IntOffset.Zero, IntSize((beam.height * h / w).toInt().coerceIn(20, beam.width), beam.height), IntOffset((x + w).toInt(), y.toInt()), IntSize(h.toInt() + 1, w.toInt() + 1), colorFilter = dim(1f))
                }
            }
        }
    }

    private inline fun DrawScope.clipped(x: Float, y: Float, w: Float, h: Float, draw: () -> Unit) {
        val canvas = drawContext.canvas
        canvas.save()
        canvas.clipRect(x, y, x + w, y + h)
        draw()
        canvas.restore()
    }

    /** Under a roof there is a house: its boards, down to the ground, in the shade of the eaves. */
    private fun DrawScope.house(art: RoomArt, p: com.example.game.engine.RoomState.LivePlank, ground: com.example.game.engine.Ground) {
        val wall = art.of("salas/parede_moinho") ?: return
        val left = p.x0 + 0.55f
        val right = p.x1 - 0.55f
        val low = minOf(ground.floor(left, p.y - 0.6f), ground.floor(right, p.y - 0.6f), ground.floor((left + right) / 2f, p.y - 0.6f)).let { if (it > -100f) it else p.y - 8f }
        val y0 = sy(p.y - 0.9f)
        val h = sy(low - 0.15f) - y0
        if (h <= 0f || y0 > size.height) return
        // The part of the picture between two windows, tile after tile. Board and gap keep their size whatever the house
        val tile = 12.8f
        val tw = tile * ppu
        val th = tw * WALL_H / WALL_W
        clipRect(sx(left), y0, sx(right), y0 + h) {
            for (i in 0..ceil((right - left) / tile).toInt()) {
                val x = sx(left + i * tile)
                if (x > size.width || x + tw < 0f) continue
                var y = y0
                var row = 0
                while (y < y0 + h) {
                    withTransform({ if (i + row > 0) scale(if (i % 2 == 1) -1f else 1f, if (row % 2 == 1) -1f else 1f, Offset(x + tw * 0.5f, y + th * 0.5f)) }) {
                        drawImage(wall, IntOffset(WALL_X, WALL_Y), IntSize(WALL_W, WALL_H), IntOffset(x.toInt(), y.toInt()), IntSize(tw.toInt() + 1, th.toInt() + 1), colorFilter = dim(1.25f))
                    }
                    y += th
                    row++
                }
            }
            drawRect(Brush.verticalGradient(listOf(DEEP.copy(alpha = 0.85f), HAZE.copy(alpha = 0.10f), HAZE.copy(alpha = 0.22f)), y0, y0 + h), Offset(sx(left), y0), Size(sx(right) - sx(left), h))
        }
        art.of("salas/viga")?.let { beam ->
            for (at in floatArrayOf(left, (left + right) / 2f, right)) {
                val w = 0.30f * ppu
                val x = sx(at) - w * 0.5f
                withTransform({ rotate(90f, Offset(x + w, y0)) }) {
                    drawImage(beam, IntOffset(0, 0), IntSize((beam.height * h / w * 0.45f).toInt().coerceIn(20, beam.width), beam.height), IntOffset((x + w).toInt(), y0.toInt()), IntSize(h.toInt() + 1, w.toInt()), colorFilter = dim(0.6f))
                }
            }
        }
    }

    /** What holds a floor of planks up, down to whatever is under it. */
    private fun DrawScope.posts(art: RoomArt, p: com.example.game.engine.RoomState.LivePlank, ground: com.example.game.engine.Ground) {
        val beam = art.of("salas/viga") ?: return
        val n = (floor((p.x1 - p.x0) / 6f).toInt() + 1).coerceAtLeast(1)
        for (k in 0..n) {
            val at = p.x0 + 0.35f + (p.x1 - p.x0 - 0.7f) * k / n
            if (abs(at - camX) > size.width * 0.5f / ppu + 1f) continue
            val low = ground.floor(at, p.y - 0.6f)
            val foot = if (low > -100f) low else p.y - 9f
            val w = 0.24f * ppu
            val x = sx(at) - w * 0.5f
            val y = sy(p.y - 0.16f)
            val h = minOf(sy(foot) - y + 0.04f * ppu, size.height - y + 4f)
            if (h > 0f) withTransform({ rotate(90f, Offset(x + w, y)) }) {
                drawImage(beam, IntOffset((k * 190) % 400, 0), IntSize((beam.height * h / w * 0.45f).toInt().coerceIn(20, beam.width - 400), beam.height), IntOffset((x + w).toInt(), y.toInt()), IntSize(h.toInt() + 1, w.toInt()), colorFilter = dim(0.75f))
            }
        }
    }

    private fun DrawScope.plank(art: RoomArt, p: com.example.game.engine.RoomState.LivePlank, time: Float) {
        if (!p.solid && !p.plan.crumbles) return
        val x = sx(p.x0)
        val w = (p.x1 - p.x0) * ppu
        if (p.plan.material == "corda") {
            // Two copper threads, a little slack
            for (k in 0..1) {
                val y = sy(p.y) + (k * 0.05f + 0.02f) * ppu
                shape.reset()
                shape.moveTo(x, y)
                shape.quadraticBezierTo(x + w * 0.5f, y + 0.16f * ppu, x + w, y)
                drawPath(shape, Color(0xFF8A4E28), style = androidx.compose.ui.graphics.drawscope.Stroke(0.055f * ppu))
                drawPath(shape, Color(0xFFF0A868).copy(alpha = 0.55f + 0.2f * sin(time * 3f + k)), style = androidx.compose.ui.graphics.drawscope.Stroke(0.016f * ppu))
            }
            return
        }
        val skin = art.of("salas/pele_${p.plan.material}") ?: return
        val up = if (p.plan.material == "telha") 40f else 30f
        val shake = if (p.weight in 0f..com.example.game.engine.RoomState.CRUMBLE) sin(p.weight * 70f) * 0.03f * ppu else 0f
        val y = sy(p.y) - (up - 14f) / PIXELS * ppu + shake
        var from = ((p.plan.x0 * 1.7f).mod(skin.width / PIXELS) * PIXELS).toInt()
        var done = 0f
        // From wherever this one starts in the picture, going round when it ends
        while (done < w - 0.5f) {
            val n = minOf(skin.width - from, ((w - done) / ppu * PIXELS).toInt().coerceAtLeast(1))
            val part = n / PIXELS * ppu
            drawImage(skin, IntOffset(from, 0), IntSize(n, skin.height), IntOffset(floor(x + done).toInt(), y.toInt()), IntSize(ceil(part).toInt() + 1, (skin.height / PIXELS * ppu).toInt()), colorFilter = dim(1f), alpha = if (p.weight > 0.9f) 0f else 1f)
            done += part
            from = 0
        }
    }

    private fun DrawScope.ladder(image: ImageBitmap?, l: Ladder) {
        if (image == null) return
        val w = 0.95f * ppu
        val scale = w / image.width
        val full = image.height * scale
        val top = sy(l.y1 + 0.35f)
        val h = sy(l.y0) - top
        val x = sx(l.x) - w * 0.5f
        // Its head and its foot as they are, and between them as many rungs as it takes
        val head = minOf(h * 0.5f, full * 0.42f)
        fun part(s0: Float, s1: Float, y: Float, tall: Float) = drawImage(image, IntOffset(0, (image.height * s0).toInt()), IntSize(image.width, (image.height * (s1 - s0)).toInt().coerceAtLeast(1)), IntOffset(x.toInt(), y.toInt()), IntSize(w.toInt(), tall.toInt() + 1), colorFilter = dim(0.72f))
        part(0f, head / full, top, head)
        part(1f - head / full, 1f, top + h - head, head)
        var y = head
        while (y < h - head - 1f) {
            val n = minOf(full * 0.44f, h - head - y)
            part(0.42f, 0.42f + n / full, top + y, n)
            y += n
        }
    }

    private fun DrawScope.water(image: ImageBitmap?, t: Thing, time: Float) {
        if (image == null) return
        val y = sy(t.y ?: 0f)
        val x0 = maxOf(0f, sx(t.x))
        val x1 = minOf(size.width, sx(t.x + t.wide))
        if (x1 <= x0 || y > size.height) return
        val w = 7f * ppu
        for (layer in 0..1) {
            val slide = (camX * ppu - time * (0.35f + 0.25f * layer) * ppu * (if (layer == 0) 1f else -1f)).mod(w)
            clipped(x0, y - 0.1f * ppu, x1 - x0, size.height - y + ppu) {
                var x = -slide
                while (x < size.width) {
                    if (layer == 0) picture(image, x, y, w + 1f, size.height - y + 2f)
                    else picture(image, x, y + 0.02f * ppu, w + 1f, 0.8f * ppu, alpha = 0.5f, blend = BlendMode.Plus)
                    x += w
                }
            }
        }
    }

    // ---------------------------------------------------------------- things

    /** What stands on the path. [front] is what the fighters pass behind. */
    fun things(scope: DrawScope, engine: KageGameEngine, assets: KageAssetStore, front: Boolean) = with(scope) {
        val phase = engine.phase!!
        val room = phase.room
        val art = assets.rooms
        val vfx = assets.vfx
        val time = engine.worldTime
        val half = size.width * 0.5f / ppu + 4f
        if (!front) {
            room.lantern?.let { SceneLife.shrine(this, assets.scene, vfx, sx(it), sy(phase.ground.floor(it, 500f)), ppu, time, Phase.LANTERN + room.id in phase.flags, phase.since[Phase.LANTERN + room.id] ?: -99f) }
            phase.lock?.let {
                SceneLife.barrier(this, assets.scene, vfx, sx(it.start - 0.3f), sy(phase.ground.floor(it.start + 0.2f, engine.player.floorY + 1f)), ppu, time)
                SceneLife.barrier(this, assets.scene, vfx, sx(it.endInclusive + 0.3f), sy(phase.ground.floor(it.endInclusive - 0.2f, engine.player.floorY + 1f)), ppu, time)
            }
        }
        for (t in room.things) {
            if (t.depth < 0.995f || t.front != front || abs(t.x - camX) > half + t.wide || t.kind == "agua") continue
            val done = t.id in phase.flags || (t.gives.isNotEmpty() && t.gives in phase.flags)
            val age = phase.since[t.id]?.let { time - it } ?: 99f
            val y = phase.footOf(t)
            val x = sx(t.x)
            val foot = sy(y)
            when (t.kind) {
                "lanterna" -> if (phase.state.has(t.needs)) SceneLife.shrine(this, assets.scene, vfx, x, foot, ppu, time, done, phase.since[t.id] ?: -99f)
                "registro" -> if (!done) SceneLife.scroll(this, assets.scene, vfx, x, foot, ppu, time)
                "luz" -> softLight(vfx.soft, x, foot, t.wide * ppu, t.tall * ppu, t.dim * (0.9f + 0.1f * sin(time * 2.1f + t.x)), COLD)
                "escuro" -> softLight(vfx.soft, x, foot, t.wide * ppu, t.tall * ppu, t.dim, BLACK, BlendMode.SrcOver)
                "fogueira", "poste" -> Unit                       // with the yard
                "nami" -> nami(phase, art, t, x, foot, time, vfx)
                "alavanca" -> {
                    val busy = engine.player.action == KageAction.USE_LEVER && age < Phase.LEVER
                    val name = if (busy) "salas/alavanca_base" else if (done) "salas/alavanca_b" else "salas/alavanca"
                    if (!done) softLight(vfx.soft, x, foot - 0.5f * ppu, 1.8f * ppu, 1.8f * ppu, 0.20f + 0.08f * sin(time * 3f), AMBER)
                    art.of(name)?.let { val w = it.width / 139f * ppu; val h = it.height / 139f * ppu; picture(it, x - w * 0.5f, foot - h + 0.04f * ppu, w, h, t.turned) }
                }
                "portao" -> art.of("objetos/portao")?.let {
                    // Goes up into the wall
                    val open = if (t.id in phase.flags) 1f else (age / Phase.OPENING).let { a -> if (a > 90f) 0f else a.coerceIn(0f, 1f) }
                    val h = t.tall * ppu
                    val w = h * it.width / it.height
                    clipped(x - w, foot - h, w * 2f, h) { picture(it, x - w * 0.5f, foot - h - h * 0.86f * open * open, w, h, light = 0.72f) }
                }
                "frasco", "nucleo" -> if (!done && phase.state.has(t.needs)) art.of("objetos/${t.kind}")?.let {
                    val h = (if (t.kind == "frasco") 0.62f else 0.8f) * ppu
                    val w = h * it.width / it.height
                    val cy = foot - (0.75f + 0.06f * sin(time * 2f)) * ppu
                    softLight(vfx.soft, x, cy, 1.9f * ppu, 1.9f * ppu, 0.45f + 0.10f * sin(time * 3f), COLD)
                    picture(it, x - w * 0.5f, cy - h * 0.5f, w, h)
                }
                "raizes" -> art.of("objetos/mato")?.let {
                    val gone = if (done) (age / 0.5f).coerceIn(0f, 1f) else 0f
                    if (gone < 1f) for (k in 0..3) {
                        val h = t.tall * ppu * (0.95f - 0.12f * k)
                        val w = h * it.width / it.height
                        picture(it, x - w * 0.5f + (k - 1.5f) * 0.45f * ppu, foot - h + 0.1f * ppu, w, h, k % 2 == 1, alpha = 1f - gone, light = 0.75f)
                    }
                    if (!done && engine.power != KagePower.NONE) softLight(vfx.soft, x, foot - 1.2f * ppu, 2.6f * ppu, 3.2f * ppu, 0.25f + 0.10f * sin(time * 4f), COLD)
                }
                else -> {
                    if (!phase.state.has(t.needs)) continue
                    val names = RoomArt.picturesOf(t.kind)
                    val broken = done && names.size > 1
                    val image = art.of(names[if (broken) 1 else 0]) ?: continue
                    val h = t.tall * ppu
                    val w = h * image.width / image.height
                    // What was broken stays for a while and sinks into the dark
                    val alpha = if (broken && t.kind == "caixa") (1f - (age - 1.5f) / 1f).coerceIn(0f, 1f) else 1f
                    if (alpha > 0f) {
                        if (t.kind in Phase.BREAKABLE) softLight(vfx.soft, x, foot, w * 1.15f, 0.35f * ppu, 0.7f, BLACK, BlendMode.SrcOver)
                        picture(image, x - w * 0.5f, foot - h + 0.06f * ppu, w, h, t.turned, alpha, t.dim * 0.74f)
                    }
                }
            }
        }
    }

    /** She waits, listens while Kage is near, and runs on ahead. */
    private fun DrawScope.nami(phase: Phase, art: RoomArt, t: Thing, x: Float, foot: Float, time: Float, vfx: CombatSheets) {
        if (!phase.state.has(t.needs)) return
        val age = phase.since[t.id]?.let { time - it } ?: -1f
        val stay = t.wide.coerceAtLeast(2.5f)
        val run = (age - stay).coerceAtLeast(0f)
        if (run > 1.5f) return
        val pose = when {
            age < 0f -> "sentada"
            run <= 0f -> if (age < 0.35f) "alerta" else "parada"
            run > 1.1f -> "some"
            else -> if ((run * 7f).toInt() % 2 == 0) "corre_0" else "corre_1"
        }
        val image = art.of("nami/$pose") ?: return
        val u = NAMI_SIZE * ppu
        val alpha = (1f - (run - 0.9f) / 0.6f).coerceIn(0f, 1f) * 0.94f
        val at = x + run * 7.5f * ppu * (if (t.turned) -1f else 1f)
        val breath = 0.02f * sin(time * 2.4f) * ppu
        softLight(vfx.soft, at, foot - 0.5f * ppu, 3.0f * ppu, 2.4f * ppu, 0.42f * alpha, COLD)
        val w = image.width * u
        val h = image.height * u
        // Waiting for Kage she looks back at him; running, ahead
        picture(image, at - w * 0.5f, foot - h + 8f * u - breath, w, h + breath, if (run > 0f) t.turned else !t.turned, alpha)
    }

    /** Changes of room and falls: everything goes dark and comes back. */
    fun fade(scope: DrawScope, phase: Phase) = with(scope) {
        if (phase.fade > 0.01f) drawRect(Color.Black.copy(alpha = phase.fade), Offset.Zero, size)
    }

    companion object {
        const val PIXELS = 160f
        private const val SKIN_UP = 74f
        private const val MESH = 32
        private const val WALL_DEPTH = 0.88f
        private const val NAMI_SIZE = 1.25f / 250f
        // The boards under the windows, in the picture of the wall of the mill
        private const val WALL_X = 0
        private const val WALL_Y = 690
        private const val WALL_W = 2048
        private const val WALL_H = 620
        private val DEEP = Color(0xFF070A0E)
        private val HAZE = Color(0xFF26365A)
        private val HAZE_LOW = Color(0xFF131C30)
        private val COLD = lightTint(Color(0xFF4FB4FF))
        private val AMBER = lightTint(Color(0xFFFFB45A))
        private val BLACK = lightTint(Color.Black)
        val INSIDE = setOf("cripta", "madeira")
    }
}
