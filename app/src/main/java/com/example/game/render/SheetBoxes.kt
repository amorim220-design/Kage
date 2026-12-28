package com.example.game.render

import com.example.game.engine.FxSheet

/** The part of each effect frame that has something in it: left, top, right, bottom. Written by ferramentas/mede_efeitos.py. */
internal object SheetBoxes {
    fun of(sheet: FxSheet): IntArray? = when (sheet) {
        FxSheet.THRUST -> THRUST
        FxSheet.BURST -> BURST
        FxSheet.EMBER_BURST -> EMBER_BURST
        FxSheet.SLAM -> SLAM
        FxSheet.EMBER_SLAM -> EMBER_SLAM
        else -> null
    }

    private val THRUST = intArrayOf(
        28, 29, 507, 101,
        38, 16, 507, 110,
        57, 7, 505, 117,
        166, 12, 501, 122
    )
    private val BURST = intArrayOf(
        85, 85, 171, 171,
        69, 68, 192, 188,
        51, 48, 213, 206,
        35, 32, 231, 220,
        25, 21, 243, 230
    )
    private val EMBER_BURST = intArrayOf(
        86, 86, 170, 170,
        70, 67, 190, 187,
        51, 48, 213, 206,
        36, 31, 230, 223,
        25, 20, 242, 233
    )
    private val SLAM = intArrayOf(
        80, 176, 369, 288,
        30, 139, 419, 288,
        0, 104, 448, 288,
        0, 76, 448, 284,
        0, 58, 448, 273
    )
    private val EMBER_SLAM = intArrayOf(
        103, 183, 346, 288,
        63, 141, 386, 286,
        26, 106, 423, 280,
        10, 79, 439, 274,
        90, 68, 349, 264
    )
}
