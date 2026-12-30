package com.example.game.render

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.game.model.GameConstants
import kotlin.math.floor

/**
 * The ground between the path where Kage walks and the houses behind it.
 * It lies flat and in perspective: its near edge moves with the path, its far edge moves with the houses,
 * so nothing slides over anything else when the camera runs.
 */
object YardFloor {
    private const val TILE = 28f // world units of one picture, at the depth of the path
    private const val COLS = 14
    private const val ROWS = 8
    private const val TOP = 0.665f // screen heights
    private const val BOTTOM = 0.835f
    private const val HOUSES_Y = 0.722f // where the houses touch the ground
    private const val PATH_Y = 0.80f
    private val points = FloatArray((COLS + 1) * (ROWS + 1) * 2)

    /** How much of the camera's movement reaches this height of the screen; also the scale of things there. */
    fun depthAt(y: Float): Float {
        val k = (y - HOUSES_Y) / (PATH_Y - HOUSES_Y)
        return GameConstants.PARALLAX_L03 + (GameConstants.PARALLAX_L04 - GameConstants.PARALLAX_L03) * k
    }

    /** The other way round: the height of the screen, 0 to 1, where things of that depth stand. */
    fun heightAt(depth: Float): Float =
        HOUSES_Y + (depth - GameConstants.PARALLAX_L03) / (GameConstants.PARALLAX_L04 - GameConstants.PARALLAX_L03) * (PATH_Y - HOUSES_Y)

    /** @param rise how high the camera is over the street */
    fun draw(scope: DrawScope, image: ImageBitmap, camX: Float, ppu: Float, kickX: Float, bright: Boolean, rise: Float = 0f) = with(scope) {
        val half = size.width * 0.5f
        val reach = half / (ppu * depthAt(TOP)) + 0.5f // and a little for the shaking camera
        for (tile in floor((camX - reach) / TILE).toInt()..floor((camX + reach) / TILE).toInt()) {
            var i = 0
            for (r in 0..ROWS) {
                val y = TOP + (BOTTOM - TOP) * r / ROWS
                val depth = depthAt(y)
                for (c in 0..COLS) {
                    val x = (tile + c / COLS.toFloat()) * TILE
                    points[i++] = half + (x - camX) * ppu * depth + kickX * depth
                    points[i++] = y * size.height + rise * ppu * depth
                }
            }
            MeshCanvas.body(drawContext.canvas, image, COLS, ROWS, points, 1f, 0, if (bright) 0.8f else 0f)
        }
    }
}
