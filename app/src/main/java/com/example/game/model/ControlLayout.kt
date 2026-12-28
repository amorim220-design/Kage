package com.example.game.model

import kotlin.math.hypot

/** Everything on the screen that the thumbs use and that can be moved: the seven buttons, the arrows and the stick. */
enum class ControlPiece(val title: String, val button: ActionButton? = null) {
    ATTACK("ATACAR", ActionButton.ATTACK),
    JUMP("SALTAR", ActionButton.JUMP),
    DASH("DASH", ActionButton.DASH),
    HEAVY("PESADO", ActionButton.HEAVY),
    HEAL("CURA", ActionButton.HEAL),
    PARRY("APARAR", ActionButton.PARRY),
    POWER("RELÂMPAGO", ActionButton.POWER),
    ARROW_LEFT("SETA ESQUERDA"),
    ARROW_RIGHT("SETA DIREITA"),
    STICK("ANALÓGICO");

    fun shown(useStick: Boolean): Boolean = when (this) {
        STICK -> useStick
        ARROW_LEFT, ARROW_RIGHT -> !useStick
        else -> true
    }
}

/** Where a piece is, in dp from the bottom left corner of the controls, how big it is drawn and how far it answers. */
class PlacedPiece(val piece: ControlPiece, val x: Float, val y: Float, val size: Float, var touch: Float, val moved: Boolean) {
    fun gapTo(o: PlacedPiece): Float = hypot(x - o.x, y - o.y) - (size + o.size) / 2f
}

/** A place chosen by the player: the centre as a share of the width and height, and the size against the usual one. */
data class PieceSpot(val x: Float, val y: Float, val scale: Float)

/**
 * The arrangement of the controls. Only what the player changed is kept; the rest follows [ActionButton].
 * Immutable: every change gives a new one.
 */
class ControlLayout(private val spots: Map<ControlPiece, PieceSpot> = emptyMap()) {

    val changed: Boolean get() = spots.isNotEmpty()

    fun scaleOf(piece: ControlPiece): Float = spots[piece]?.scale ?: 1f

    /** All the pieces of a screen of [w] by [h] dp, always inside it and never two answering in the same place. */
    fun place(w: Float, h: Float, useStick: Boolean): List<PlacedPiece> {
        val placed = ControlPiece.entries.filter { it.shown(useStick) }.map { one(it, w, h, useStick) }
        // Where two fingers' circles meet, both give way, down to the size of the drawing
        for (i in placed.indices) for (j in i + 1 until placed.size) {
            val a = placed[i]
            val b = placed[j]
            if (a.piece == ControlPiece.STICK || b.piece == ControlPiece.STICK) continue
            val over = (a.touch + b.touch) / 2f - hypot(a.x - b.x, a.y - b.y)
            if (over <= 0.5f) continue
            val roomA = a.touch - a.size
            val roomB = b.touch - b.size
            val room = roomA + roomB
            if (room <= 0f) continue
            val give = (over * 2f / room).coerceAtMost(1f)
            a.touch -= roomA * give
            b.touch -= roomB * give
        }
        return placed
    }

    private fun one(piece: ControlPiece, w: Float, h: Float, useStick: Boolean): PlacedPiece {
        val screen = ActionButton.scaleFor(h)
        val b = piece.button
        val spot = spots[piece]
        val k = spot?.scale ?: 1f
        val size: Float
        val touch: Float
        val x: Float
        val y: Float
        when {
            b != null -> {
                size = b.size * screen
                touch = b.touch * screen
                x = if (b.left) b.fromSide * screen else w - b.fromSide * screen
                y = b.fromBottom(useStick) * screen
            }
            piece == ControlPiece.STICK -> {
                size = STICK_SIZE
                touch = STICK_SIZE
                x = STICK_SIZE / 2f + 8f
                y = STICK_SIZE / 2f + 4f
            }
            else -> {
                size = ActionButton.ARROW * screen
                touch = ActionButton.ARROW_TOUCH * screen
                x = if (piece == ControlPiece.ARROW_LEFT) touch / 2f else touch * 1.5f + 2f
                y = touch / 2f
            }
        }
        if (spot == null) return PlacedPiece(piece, x, y, size, touch, false)
        val s = size * k
        val inside = s / 2f
        return PlacedPiece(
            piece,
            (spot.x * w).coerceIn(inside, maxOf(inside, w - inside)),
            (spot.y * h).coerceIn(inside, maxOf(inside, h - TOP_BAR - inside)),
            s, maxOf(touch * k, SMALLEST_TOUCH), true
        )
    }

    /** With [piece] centred on ([x], [y]) dp at [scale], or null if it would sit on top of another. */
    fun with(piece: ControlPiece, x: Float, y: Float, scale: Float, w: Float, h: Float, useStick: Boolean): ControlLayout? {
        val next = ControlLayout(spots + (piece to PieceSpot(x / w, y / h, scale.coerceIn(SMALLEST, BIGGEST))))
        return if (next.clear(piece, w, h, useStick)) next else null
    }

    private fun clear(piece: ControlPiece, w: Float, h: Float, useStick: Boolean): Boolean {
        val all = place(w, h, useStick)
        val me = all.first { it.piece == piece }
        return all.all { it === me || it.gapTo(me) >= -0.5f }
    }

    fun write(): String = spots.entries.joinToString(";") { (p, s) -> "${p.name},${s.x},${s.y},${s.scale}" }

    companion object {
        const val SMALLEST = 0.7f
        const val BIGGEST = 1.7f
        const val SMALLEST_TOUCH = 44f
        const val STICK_SIZE = 96f

        /** The row with life, pause and the Guardian's bar stays free. */
        const val TOP_BAR = 50f

        /** What cannot be understood is left out, so an old or broken note never keeps the game from opening. */
        fun read(text: String?): ControlLayout = ControlLayout(
            text.orEmpty().split(";").mapNotNull { line ->
                val f = line.split(",")
                val piece = ControlPiece.entries.firstOrNull { it.name == f[0] } ?: return@mapNotNull null
                val n = f.drop(1).mapNotNull { it.toFloatOrNull()?.takeIf(Float::isFinite) }
                if (n.size != 3) null else piece to PieceSpot(n[0].coerceIn(0f, 1f), n[1].coerceIn(0f, 1f), n[2].coerceIn(SMALLEST, BIGGEST))
            }.toMap()
        )
    }
}
