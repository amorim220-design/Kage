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

/** The light sheets of the sword, each a row of frames painted ahead of time. */
class CombatSheets(
    val arc: ImageBitmap,
    val spin: ImageBitmap,
    val thrust: ImageBitmap,
    val burst: ImageBitmap,
    val emberBurst: ImageBitmap,
    val bolt: ImageBitmap,
    val slam: ImageBitmap,
    val crack: ImageBitmap,
    val crackLight: ImageBitmap,
    val glow: ImageBitmap
)

/** Lights are added to the picture, so they glow over dark art without covering it. */
fun DrawScope.drawFxFlashes(fx: CombatFx, sheets: CombatSheets, behind: Boolean, toScreenX: (Float) -> Float, toScreenY: (Float) -> Float, ppu: Float) {
    for (i in fx.flashes.indices) {
        val f = fx.flashes[i]
        if (f.behind != behind) continue
        val sx = toScreenX(f.x)
        val w = f.size * ppu
        if (sx < -w || sx > size.width + w) continue
        val t = (f.age / f.duration).coerceIn(0f, 0.999f)
        val sy = toScreenY(f.y)
        when (f.sheet) {
            FxSheet.ARC -> frame(sheets.arc, 5, (t * 5f).toInt(), f, sx, sy, w, 1f)
            FxSheet.SPIN -> frame(sheets.spin, 5, (t * 5f).toInt(), f, sx, sy, w, 1f)
            FxSheet.THRUST -> frame(sheets.thrust, 4, (t * 4f).toInt(), f, sx, sy, w, 1f)
            FxSheet.BURST -> frame(sheets.burst, 5, (t * 5f).toInt(), f, sx, sy, w, 1f)
            FxSheet.EMBER_BURST -> frame(sheets.emberBurst, 5, (t * 5f).toInt(), f, sx, sy, w, 1f)
            // Lightning changes shape while it lasts, and flickers out
            FxSheet.BOLT -> frame(sheets.bolt, 4, (f.variant + (t * 3f).toInt()) % 4, f, sx, sy, w, 1f - t * t)
            // Its ground line sits 34 px above the bottom of a 288 px tall frame
            FxSheet.SLAM -> frame(sheets.slam, 5, (t * 5f).toInt(), f, sx, sy - w * (110f / 448f), w, 1f)
            FxSheet.GLOW -> frame(sheets.glow, 1, 0, f, sx, sy, w, (1f - t) * (1f - t))
            FxSheet.CRACK -> {
                val fade = ((1f - t) / 0.35f).coerceAtMost(1f)
                frame(sheets.crack, 1, 0, f, sx, sy, w, fade, BlendMode.SrcOver, 0.55f)
                val glow = 1f - t * 1.5f
                if (glow > 0f) frame(sheets.crackLight, 1, 0, f, sx, sy, w, glow, BlendMode.Plus, 0.55f)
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
        drawImage(
            image = sheet,
            srcOffset = IntOffset(index.coerceIn(0, count - 1) * fw, 0),
            srcSize = IntSize(fw, sheet.height),
            dstOffset = IntOffset((-w * 0.5f).toInt(), (-h * 0.5f).toInt()),
            dstSize = IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1)),
            alpha = (alpha * f.strength).coerceIn(0f, 1f),
            blendMode = blend
        )
    }
}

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
        val color = if (s.warm) WARM else COLD
        drawLine(color.copy(alpha = left), Offset(sx - dx, sy - dy), Offset(sx, sy), ppu * 0.042f * (0.4f + left), StrokeCap.Round, blendMode = BlendMode.Plus)
        if (left > 0.45f) drawLine(Color.White.copy(alpha = left), Offset(sx - dx * 0.4f, sy - dy * 0.4f), Offset(sx, sy), ppu * 0.020f, StrokeCap.Round, blendMode = BlendMode.Plus)
    }
}

private val waveArc = FxFlash(FxSheet.ARC, 0f, 0f, 1f, 1f, right = true, rotation = 56f, squash = 1f)
private val waveBolt = FxFlash(FxSheet.BOLT, 0f, 0f, 1f, 1f, right = true)

fun DrawScope.drawLightningWave(sheets: CombatSheets, sx: Float, sy: Float, dir: Float, ppu: Float, worldTime: Float) {
    val step = (worldTime * 24f).toInt()
    withTransform({
        translate(sx, sy)
        if (dir < 0f) scale(-1f, 1f, Offset.Zero)
    }) {
        frame(sheets.glow, 1, 0, waveBolt, 0f, 0f, ppu * 3.4f, 0.8f)
        frame(sheets.arc, 5, 1, waveArc, -ppu * 0.55f, 0f, ppu * 3.0f, 1f)
        frame(sheets.bolt, 4, step % 4, waveBolt, -ppu * 0.7f, ppu * 0.1f, ppu * 2.6f, 0.9f)
    }
}

private val COLD = Color(0xFF2FA8FF)
private val WARM = Color(0xFFFF8A2A)
