package com.example.game.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.engine.CombatFx
import com.example.game.engine.FxFlash
import com.example.game.engine.FxSheet
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** The light sheets of the sword, each a row of frames painted ahead of time. */
class CombatSheets(
    val ribbon: ImageBitmap,
    val thrust: ImageBitmap,
    val burst: ImageBitmap,
    val emberBurst: ImageBitmap,
    val bolt: ImageBitmap,
    val slam: ImageBitmap,
    val crack: ImageBitmap,
    val crackLight: ImageBitmap,
    val glow: ImageBitmap,
    // The enemies: soot and embers, never blue
    val ashRibbon: ImageBitmap,
    val emberSlam: ImageBitmap,
    val emberCrack: ImageBitmap,
    val arrow: ImageBitmap,
    val aim: ImageBitmap,
    val glint: ImageBitmap,
    val soft: ImageBitmap,
    val emberWave: ImageBitmap,
    val ashColumn: ImageBitmap,
    // Plain steel, for the Kage without lightning
    val steelRibbon: ImageBitmap,
    val steelThrust: ImageBitmap,
    val steelBurst: ImageBitmap,
    val steelSlam: ImageBitmap
)

/** Lights are added to the picture, so they glow over dark art without covering it. */
fun DrawScope.drawFxFlashes(fx: CombatFx, sheets: CombatSheets, behind: Boolean, toScreenX: (Float) -> Float, toScreenY: (Float) -> Float, ppu: Float) {
    val steel = fx.charge == 0
    for (i in fx.flashes.indices) {
        val f = fx.flashes[i]
        if (f.behind != behind) continue
        val sx = toScreenX(f.x)
        val w = f.size * ppu
        if (sx < -w || sx > size.width + w) continue
        val t = (f.age / f.duration).coerceIn(0f, 0.999f)
        val sy = toScreenY(f.y)
        when (f.sheet) {
            FxSheet.THRUST -> frame(if (steel) sheets.steelThrust else sheets.thrust, 4, (t * 4f).toInt(), f, sx, sy, w, 1f)
            FxSheet.BURST -> frame(if (steel) sheets.steelBurst else sheets.burst, 5, (t * 5f).toInt(), f, sx, sy, w, 1f)
            FxSheet.EMBER_BURST -> frame(sheets.emberBurst, 5, (t * 5f).toInt(), f, sx, sy, w, 1f)
            // Lightning changes shape while it lasts, and flickers out
            FxSheet.BOLT -> frame(sheets.bolt, 4, (f.variant + (t * 3f).toInt()) % 4, f, sx, sy, w, 1f - t * t)
            // Its ground line sits 34 px above the bottom of a 288 px tall frame
            FxSheet.SLAM -> frame(if (steel) sheets.steelSlam else sheets.slam, 5, (t * 5f).toInt(), f, sx, sy - w * (110f / 448f), w, 1f)
            FxSheet.GLOW -> frame(sheets.glow, 1, 0, f, sx, sy, w, (1f - t) * (1f - t))
            FxSheet.CRACK -> {
                val fade = ((1f - t) / 0.35f).coerceAtMost(1f)
                frame(sheets.crack, 1, 0, f, sx, sy, w, fade, BlendMode.SrcOver, 0.55f)
                val glow = 1f - t * 1.5f
                if (glow > 0f && !steel) frame(sheets.crackLight, 1, 0, f, sx, sy, w, glow, BlendMode.Plus, 0.55f)
            }
            FxSheet.EMBER_SLAM -> frame(sheets.emberSlam, 5, (t * 5f).toInt(), f, sx, sy - w * (110f / 448f), w, 1f)
            FxSheet.EMBER_CRACK -> {
                frame(sheets.crack, 1, 0, f, sx, sy, w, ((1f - t) / 0.35f).coerceAtMost(1f), BlendMode.SrcOver, 0.55f)
                frame(sheets.emberCrack, 1, 0, f, sx, sy, w, (1f - t) * (1f - t), BlendMode.Plus, 0.55f)
            }
        }
    }
}

private fun DrawScope.frame(
    sheet: ImageBitmap, count: Int, index: Int, f: FxFlash,
    sx: Float, sy: Float, w: Float, alpha: Float,
    blend: BlendMode = BlendMode.Plus, flatten: Float = 1f
) {
    val fw = sheet.width / count
    val h = w * sheet.height / fw
    withTransform({
        translate(sx, sy)
        if (!f.right) scale(-1f, 1f, Offset.Zero)
        if (f.rotation != 0f) rotate(f.rotation, Offset.Zero)
        val sq = f.squash * flatten
        if (sq != 1f || f.flipY) scale(1f, if (f.flipY) -sq else sq, Offset.Zero)
    }) {
        // Only the part of the frame with something drawn: the empty border would cost the phone the same
        val at = index.coerceIn(0, count - 1)
        val box = SheetBoxes.of(f.sheet)?.takeIf { (at + 1) * 4 <= it.size && count > 1 }
        val x0 = box?.get(at * 4) ?: 0; val y0 = box?.get(at * 4 + 1) ?: 0
        val x1 = box?.get(at * 4 + 2) ?: fw; val y1 = box?.get(at * 4 + 3) ?: sheet.height
        val k = w / fw
        val left = (x0 * k - w * 0.5f).toInt(); val top = (y0 * k - h * 0.5f).toInt()
        drawImage(
            image = sheet,
            srcOffset = IntOffset(at * fw + x0, y0),
            srcSize = IntSize(x1 - x0, y1 - y0),
            dstOffset = IntOffset(left, top),
            dstSize = IntSize(((x1 - x0) * k).toInt().coerceAtLeast(1), ((y1 - y0) * k).toInt().coerceAtLeast(1)),
            alpha = (alpha * f.strength).coerceIn(0f, 1f),
            blendMode = blend
        )
    }
}

/** Each ribbon races along the path of its cut: the edge leads, the tail catches up and thins out. */
fun DrawScope.drawFxSwings(fx: CombatFx, sheets: CombatSheets, toScreenX: (Float) -> Float, toScreenY: (Float) -> Float, ppu: Float) {
    for (i in fx.swings.indices) {
        val s = fx.swings[i]
        if (s.age < 0f) continue
        val t = (s.age / s.duration).coerceIn(0f, 1f)
        val run = (s.age / s.sweep).coerceAtMost(1f)
        val head = run * (1.45f - 0.45f * run)
        val chase = ((t - 0.18f) / 0.82f).coerceAtLeast(0f)
        val tail = chase * chase * 0.96f
        if (head - tail < 0.10f) continue
        val alpha = if (t < 0.45f) 1f else 1f - (t - 0.45f) / 0.55f
        val sx = toScreenX(s.x + if (s.right) s.ahead else -s.ahead)
        withTransform({ translate(sx, toScreenY(s.y)) }) {
            ribbon(if (s.ash) sheets.ashRibbon else if (fx.charge == 0) sheets.steelRibbon else sheets.ribbon, tail, head, s.from, s.to, s.tip * (1f + 0.05f * t), s.width * (if (!s.ash && fx.charge == 0) 0.62f else 1f) * (1f - 0.35f * t), s.squash, s.tilt, s.right, ppu, alpha, s.ash)
        }
    }
}

private const val RIBBON_STEPS = 24
private val ribbonPoints = FloatArray((RIBBON_STEPS + 1) * 2 * 2)

private fun DrawScope.ribbon(
    sheet: ImageBitmap, tail: Float, head: Float, from: Float, to: Float, tip: Float, width: Float,
    squash: Float, tilt: Float, right: Boolean, ppu: Float, alpha: Float, solid: Boolean = false
) {
    val dir = if (right) 1f else -1f
    val ct = cos(tilt * DEG)
    val st = sin(tilt * DEG)
    for (i in 0..RIBBON_STEPS) {
        val q = i / RIBBON_STEPS.toFloat()
        val a = (from + (to - from) * (tail + (head - tail) * q)) * DEG
        // Thin at the tail, full behind the edge, closing to a point at the edge itself
        val body = (q * 1.25f).coerceAtMost(1f) * sqrt(((1f - q) / 0.34f).coerceIn(0f, 1f))
        for (edge in 0..1) {
            val r = tip - if (edge == 0) 0f else width * body + 0.03f
            val x = cos(a) * r
            val y = sin(a) * r * squash
            val k = (edge * (RIBBON_STEPS + 1) + i) * 2
            ribbonPoints[k] = (x * ct - y * st) * dir * ppu
            ribbonPoints[k + 1] = -(x * st + y * ct) * ppu
        }
    }
    if (solid) MeshCanvas.body(drawContext.canvas, sheet, RIBBON_STEPS, 1, ribbonPoints, alpha, 0, 0f)
    else MeshCanvas.light(drawContext.canvas, sheet, RIBBON_STEPS, 1, ribbonPoints, alpha)
}

private const val DEG = 0.017453292f

fun DrawScope.drawFxSparks(fx: CombatFx, toScreenX: (Float) -> Float, toScreenY: (Float) -> Float, ppu: Float) {
    for (i in fx.sparks.indices) {
        val s = fx.sparks[i]
        val sx = toScreenX(s.x)
        if (sx < -40f || sx > size.width + 40f) continue
        val sy = toScreenY(s.y)
        val left = 1f - s.age / s.life
        val speed = (abs(s.vx) + abs(s.vy)).coerceAtLeast(0.1f)
        val len = (s.size * ppu * (0.35f + speed * 0.07f)).coerceAtMost(ppu * 0.9f)
        val dx = s.vx / speed * len
        val dy = -s.vy / speed * len
        if (s.heal) {
            // A round light that swells and goes out on its way up, with a short tail under it
            val k = (left * 1.6f).coerceAtMost(1f) * (s.age / 0.10f).coerceAtMost(1f)
            val r = s.size * ppu
            drawLine(HEAL.copy(alpha = 0.45f * k), Offset(sx, sy + r * 5f), Offset(sx, sy), r * 0.55f, StrokeCap.Round, blendMode = BlendMode.Plus)
            drawCircle(HEAL.copy(alpha = 0.32f * k), r * 1.5f, Offset(sx, sy), blendMode = BlendMode.Plus)
            drawCircle(HEAL_CORE.copy(alpha = 0.90f * k), r * 0.55f, Offset(sx, sy), blendMode = BlendMode.Plus)
            continue
        }
        if (s.stone) {
            // A chip with corners, turning as it flies
            val r = s.size * ppu
            val a = s.age * 9f + i
            val cx = cos(a) * r
            val cy = sin(a) * r
            drawLine(STONE_EDGE, Offset(sx - cx, sy - cy), Offset(sx + cx, sy + cy), r * 1.7f, StrokeCap.Square, alpha = (left * 3f).coerceAtMost(1f))
            drawLine(STONE, Offset(sx - cx * 0.9f, sy - cy * 0.9f - r * 0.15f), Offset(sx + cx * 0.6f, sy + cy * 0.6f - r * 0.15f), r * 1.1f, StrokeCap.Square, alpha = (left * 3f).coerceAtMost(1f))
            continue
        }
        val color = if (s.warm) WARM else if (fx.charge == 0) STEEL else COLD
        drawLine(color.copy(alpha = left), Offset(sx - dx, sy - dy), Offset(sx, sy), ppu * 0.028f * (0.3f + left), StrokeCap.Round, blendMode = BlendMode.Plus)
        if (left > 0.45f) drawLine(Color.White.copy(alpha = left), Offset(sx - dx * 0.4f, sy - dy * 0.4f), Offset(sx, sy), ppu * 0.013f, StrokeCap.Round, blendMode = BlendMode.Plus)
    }
}

private val waveBolt = FxFlash(FxSheet.BOLT, 0f, 0f, 1f, 1f, right = true)

fun DrawScope.drawLightningWave(sheets: CombatSheets, sx: Float, sy: Float, dir: Float, ppu: Float, worldTime: Float) {
    val step = (worldTime * 24f).toInt()
    withTransform({
        translate(sx, sy)
        if (dir < 0f) scale(-1f, 1f, Offset.Zero)
    }) {
        frame(sheets.glow, 1, 0, waveBolt, 0f, 0f, ppu * 3.4f, 0.8f)
        ribbon(sheets.ribbon, 0f, 1f, 96f, -74f, 1.30f, 0.62f, 1f, 0f, true, ppu, 1f)
        frame(sheets.bolt, 4, step % 4, waveBolt, -ppu * 0.7f, ppu * 0.1f, ppu * 2.6f, 0.9f)
    }
}

private val HEAL = Color(0xFF38E07C)
private val HEAL_CORE = Color(0xFFC8FFDC)
private val STONE = Color(0xFF7C7A76)
private val STONE_EDGE = Color(0xFF1A1918)
private val STEEL = Color(0xFFC9CDD2)
private val COLD = Color(0xFF2FA8FF)
private val WARM = Color(0xFFFF8A2A)
