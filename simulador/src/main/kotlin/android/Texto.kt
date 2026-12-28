@file:Suppress("PackageDirectoryMismatch")
package com.example.game.render

import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.TextLine

private val letra by lazy { FontMgr.default.matchFamilyStyle("DejaVu Sans", FontStyle.BOLD) }

fun Canvas.drawText(s: String, x: Float, y: Float, p: android.graphics.Paint) {
    val l = TextLine.make(s, Font(letra, p.textSize))
    val t = Paint().apply { color = p.color; isAntiAlias = true }
    if (p.style == android.graphics.Paint.Style.STROKE) { t.mode = PaintMode.STROKE; t.strokeWidth = p.strokeWidth }
    drawTextLine(l, x - l.width / 2, y, t)
}
