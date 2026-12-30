package com.example.game.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.assets.GuardianLook
import com.example.game.engine.EnemyDirector
import com.example.game.model.BossAttackKind
import com.example.game.model.EnemyBehavior
import com.example.game.model.EnemyEntity
import com.example.game.model.EnemyType
import kotlin.math.sin

/** A soft round light, tinted. [w] and [h] in pixels, centred. */
internal fun DrawScope.softLight(image: ImageBitmap, x: Float, y: Float, w: Float, h: Float, alpha: Float, tint: ColorFilter? = null, blend: BlendMode = BlendMode.Plus) {
    if (alpha <= 0.01f || x < -w || x > size.width + w) return
    drawImage(
        image = image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset((x - w * 0.5f).toInt(), (y - h * 0.5f).toInt()),
        dstSize = IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1)),
        alpha = alpha.coerceAtMost(1f),
        colorFilter = tint,
        blendMode = blend
    )
}

internal fun lightTint(color: Color): ColorFilter = ColorFilter.tint(color, BlendMode.Modulate)

/**
 * Tells that a blow is coming without anything floating over the enemy: the eyes light up as soon as it
 * gets ready, the glow runs along the weapon, and the weapon flares at the moment to parry.
 * The spots are taken from each body as it is drawn, and painted over everybody at the end, so two
 * enemies in the same place still show two flares.
 */
internal class EnemyWarnings {
    private val spots = FloatArray(MAX * STRIDE)
    private var count = 0

    fun clear() {
        count = 0
    }

    /** Right after the body of [e] was drawn with its feet at ([sx], [feetY]). */
    fun note(e: EnemyEntity, sx: Float, feetY: Float, ppu: Float) {
        if (e.behavior != EnemyBehavior.TELEGRAPH || count >= MAX) return
        val eye: Offset
        val hilt: Offset
        val tip: Offset
        when (e.type) {
            EnemyType.E01_ASH_WANDERER -> { eye = lastBodySpot(0.604f, 0.300f); hilt = lastBodySpot(0.492f, 0.216f); tip = lastBodySpot(0.690f, 0.112f) }
            EnemyType.E02_PAPER_WATCHER -> { eye = lastBodySpot(0.424f, 0.262f); hilt = lastBodySpot(0.560f, 0.290f); tip = lastBodySpot(0.768f, 0.222f) }
            EnemyType.E03_COAL_BELLY -> { eye = lastBodySpot(0.330f, 0.270f); hilt = lastBodySpot(0.640f, 0.260f); tip = lastBodySpot(0.330f, 0.075f) }
            EnemyType.B01_ASH_GUARDIAN -> {
                val at = GuardianLook.spotOf(e.bossAttackKind)
                val side = if (e.facingRight) ppu else -ppu
                tip = Offset(at[0] * side, -at[1] * ppu)
                hilt = Offset(at[0] * side, -(at[1] - 0.6f) * ppu)
                eye = tip
            }
        }
        val k = count++ * STRIDE
        spots[k] = sx + eye.x; spots[k + 1] = feetY + eye.y
        spots[k + 2] = sx + hilt.x; spots[k + 3] = feetY + hilt.y
        spots[k + 4] = sx + tip.x; spots[k + 5] = feetY + tip.y
        spots[k + 6] = 1f - (e.stateTimer / e.warnTime).coerceIn(0f, 1f)
        spots[k + 7] = 1f - (e.stateTimer / EnemyDirector.GLINT).coerceIn(0f, 1f)
        spots[k + 8] = if (e.type == EnemyType.B01_ASH_GUARDIAN) 1.8f else 1f
        spots[k + 10] = if (e.bossAttackKind == BossAttackKind.ROCK) 0.84f else 0.62f
        spots[k + 9] = if (e.type == EnemyType.E02_PAPER_WATCHER) (if (e.facingRight) 1f else -1f) else 0f
    }

    fun draw(scope: DrawScope, sheets: CombatSheets, ppu: Float, time: Float) = with(scope) {
        for (i in 0 until count) {
            val k = i * STRIDE
            val q = spots[k + 6]
            val flare = spots[k + 7]
            val big = spots[k + 8]
            // The Guardian's light waits for its hand to be up there
            val rise = if (big > 1f) ((q - spots[k + 10]) * 6f).coerceIn(0f, 1f) else (q * 4f).coerceAtMost(1f)
            val eyeX = spots[k]
            val eyeY = spots[k + 1]
            val hx = spots[k + 2]
            val hy = spots[k + 3]
            val tx = spots[k + 4]
            val ty = spots[k + 5]
            val shiver = 0.88f + 0.12f * sin(time * 47f + i)

            // The line of the arrow, thin and growing brighter
            val aim = spots[k + 9]
            if (aim != 0f) {
                withTransform({
                    translate(tx, ty)
                    if (aim < 0f) scale(-1f, 1f, Offset.Zero)
                }) {
                    drawImage(
                        sheets.aim, IntOffset.Zero, IntSize(sheets.aim.width, sheets.aim.height),
                        IntOffset(0, (-ppu * 0.10f).toInt()), IntSize((ppu * 7.4f).toInt(), (ppu * 0.20f).toInt()),
                        alpha = (0.25f + 0.75f * q) * shiver, blendMode = BlendMode.Plus
                    )
                }
            }
            softLight(sheets.soft, eyeX, eyeY, ppu * 0.62f * big, ppu * 0.46f * big, rise * shiver, EYES)
            softLight(sheets.soft, eyeX, eyeY, ppu * 0.17f * big, ppu * 0.13f * big, rise, CORE)

            // Heat runs from the hand to the end of the weapon
            val run = (q * 1.5f).coerceAtMost(1f)
            for (s in 0..3) {
                val at = run * s / 3f
                softLight(sheets.soft, hx + (tx - hx) * at, hy + (ty - hy) * at, ppu * 0.36f * big, ppu * 0.36f * big, 0.55f * rise * shiver, HEAT)
            }
            // And flares when it is time to parry
            if (flare > 0f) {
                val grow = 1f - (1f - flare) * (1f - flare)
                val w = ppu * (0.7f + 1.25f * grow) * (0.6f + 0.4f * big)
                withTransform({ rotate(26f * flare, Offset(tx, ty)) }) {
                    softLight(sheets.glint, tx, ty, w, w, 1f, FLARE)
                    softLight(sheets.glint, tx, ty, w * 0.55f, w * 0.55f, 1f)
                }
            }
        }
    }

    private companion object {
        const val MAX = 6
        const val STRIDE = 11
        val EYES = lightTint(Color(0xFFFF4A1C))
        val CORE = lightTint(Color(0xFFFFE0A8))
        val HEAT = lightTint(Color(0xFFFF7A2A))
        val FLARE = lightTint(Color(0xFFFFB060))
    }
}
