package com.example.game.render

import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.nativeCanvas

/** Draws pictures on bent grids. The only part of the renderer that talks to Android's own canvas. */
object MeshCanvas {
    private val body = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val light = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
    private val lifts = Array(6) { step ->
        val k = step / 5f
        if (step == 0) null else ColorMatrixColorFilter(
            floatArrayOf(
                1f + 0.42f * k, 0f, 0f, 0f, 13f * k,
                0f, 1f + 0.42f * k, 0f, 0f, 14f * k,
                0f, 0f, 1f + 0.42f * k, 0f, 17f * k,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }
    private val tints = HashMap<Int, PorterDuffColorFilter>()

    /**
     * @param tint ARGB laid over the drawing, 0 for none
     * @param lift 0 to 1, opens up the dark tones of an untinted drawing
     */
    fun body(canvas: Canvas, image: ImageBitmap, cols: Int, rows: Int, points: FloatArray, alpha: Float, tint: Int, lift: Float) {
        body.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        body.colorFilter = if (tint == 0) lifts[(lift * (lifts.size - 1)).toInt().coerceIn(0, lifts.size - 1)] else tints.getOrPut(tint) { PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_ATOP) }
        canvas.nativeCanvas.drawBitmapMesh(image.asAndroidBitmap(), cols, rows, points, 0, null, 0, body)
    }

    fun light(canvas: Canvas, image: ImageBitmap, cols: Int, rows: Int, points: FloatArray, alpha: Float) {
        light.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        canvas.nativeCanvas.drawBitmapMesh(image.asAndroidBitmap(), cols, rows, points, 0, null, 0, light)
    }
}
