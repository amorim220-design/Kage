package com.example.game.render

/**
 * The colours of the night on a body, as a colour matrix (0 to 255): less of its own colour, a little colder, and the
 * dark tones opened up by [lift] (0 to 1) so a fight still reads well. [tint] is an ARGB laid over the result.
 */
internal fun grade(tint: Int, lift: Float): FloatArray {
    val sat = 0.80f + 0.06f * lift
    val gain = 1.44f + 0.32f * lift
    val a = (tint ushr 24) / 255f
    val out = FloatArray(20)
    for (row in 0..2) {
        val cold = if (row == 0) 0.93f else if (row == 1) 1.00f else 1.13f
        for (col in 0..2) {
            val grey = (if (col == 0) 0.30f else if (col == 1) 0.59f else 0.11f) * (1f - sat)
            out[row * 5 + col] = (grey + if (row == col) sat else 0f) * gain * cold * (1f - a)
        }
        val over = (tint ushr (16 - 8 * row)) and 0xFF
        out[row * 5 + 4] = (2f + row * 2f + 9f * lift) * (1f - a) + over * a
    }
    out[18] = 1f
    return out
}
