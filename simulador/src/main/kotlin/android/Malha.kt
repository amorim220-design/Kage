@file:Suppress("PackageDirectoryMismatch")
package com.example.game.render

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.nativeCanvas
import org.jetbrains.skia.*
import java.util.IdentityHashMap

/** O mesmo desenho em malha do app, com o Skia do computador. */
object MeshCanvas {
    private val sombras = IdentityHashMap<ImageBitmap, Shader>()
    private fun desenha(canvas: Canvas, image: ImageBitmap, cols: Int, rows: Int, p: FloatArray, tinta: Paint, cores: IntArray? = null) {
        tinta.shader = sombras.getOrPut(image) { Image.makeFromBitmap(image.asSkiaBitmap()).makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR) }
        val n = (cols + 1) * (rows + 1)
        val pos = p.copyOf(n * 2)
        val tex = FloatArray(n * 2) { val v = it / 2; if (it % 2 == 0) image.width * (v % (cols + 1)) / cols.toFloat() else image.height * (v / (cols + 1)) / rows.toFloat() }
        val ix = ShortArray(cols * rows * 6); var k = 0
        for (j in 0 until rows) for (i in 0 until cols) {
            val a = j * (cols + 1) + i
            for (v in intArrayOf(a, a + 1, a + cols + 2, a, a + cols + 2, a + cols + 1)) ix[k++] = v.toShort()
        }
        canvas.nativeCanvas.drawVertices(VertexMode.TRIANGLES, pos, cores, tex, ix, if (cores == null) BlendMode.SRC_OVER else BlendMode.MODULATE, tinta)
    }
    fun body(canvas: Canvas, image: ImageBitmap, cols: Int, rows: Int, points: FloatArray, alpha: Float, tint: Int, lift: Float) =
        desenha(canvas, image, cols, rows, points, Paint().apply {
            this.alpha = (alpha * 255).toInt().coerceIn(0, 255)
            val k = (lift * 5).toInt() / 5f
            if (tint != 0) colorFilter = ColorFilter.makeBlend(tint, BlendMode.SRC_ATOP)
            else if (k > 0f) colorFilter = ColorFilter.makeMatrix(ColorMatrix(1f + .42f * k, 0f, 0f, 0f, 13f * k / 255, 0f, 1f + .42f * k, 0f, 0f, 14f * k / 255, 0f, 0f, 1f + .42f * k, 0f, 17f * k / 255, 0f, 0f, 0f, 1f, 0f))
        })
    private val graus = HashMap<Long, ColorFilter>()
    private val preto = ColorFilter.makeBlend(0xFF000000.toInt(), BlendMode.SRC_IN)
    fun lit(canvas: Canvas, image: ImageBitmap, cols: Int, rows: Int, points: FloatArray, colors: IntArray, alpha: Float, tint: Int, lift: Float) =
        desenha(canvas, image, cols, rows, points, Paint().apply {
            this.alpha = (alpha * 255).toInt().coerceIn(0, 255); val k = (lift * 5).toInt().coerceIn(0, 5)
            colorFilter = graus.getOrPut((tint.toLong() shl 3) or k.toLong()) { val m = grade(tint, k / 5f); for (l in 0..3) m[l * 5 + 4] /= 255f; ColorFilter.makeMatrix(ColorMatrix(*m)) }
        }, colors)
    fun shade(canvas: Canvas, image: ImageBitmap, cols: Int, rows: Int, points: FloatArray, colors: IntArray) =
        desenha(canvas, image, cols, rows, points, Paint().apply { colorFilter = preto }, colors)
    fun light(canvas: Canvas, image: ImageBitmap, cols: Int, rows: Int, points: FloatArray, alpha: Float) =
        desenha(canvas, image, cols, rows, points, Paint().apply { this.alpha = (alpha * 255).toInt().coerceIn(0, 255); blendMode = BlendMode.PLUS })
}
