package com.example.game.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** A katana, so the sword buttons stop looking like the lightning one. */
val KatanaIcon: ImageVector by lazy { blade("Katana", heavy = false) }

/** The same katana coming down hard. */
val HeavyBladeIcon: ImageVector by lazy { blade("KatanaPesada", heavy = true) }

private fun blade(name: String, heavy: Boolean) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
    val ink = SolidColor(Color.White)
    path(fill = ink) { // blade, with its slight curve
        moveTo(21.2f, 2.4f); quadTo(17.6f, 9.2f, 9.4f, 16.2f); lineTo(7.8f, 14.6f); quadTo(14.4f, 7.2f, 21.2f, 2.4f); close()
    }
    path(stroke = ink, strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round) { moveTo(5.9f, 13.6f); lineTo(10.4f, 18.1f) } // guard
    path(stroke = ink, strokeLineWidth = 2.3f, strokeLineCap = StrokeCap.Round) { moveTo(7.0f, 17.0f); lineTo(3.4f, 20.6f) } // grip
    if (heavy) {
        path(stroke = ink, strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round) { moveTo(21.4f, 10.2f); quadTo(19.0f, 16.6f, 13.6f, 20.4f) }
        path(stroke = ink, strokeLineWidth = 1.5f, strokeLineCap = StrokeCap.Round) { moveTo(21.8f, 16.2f); quadTo(20.4f, 18.8f, 18.0f, 20.8f) }
    }
}.build()
