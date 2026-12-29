package com.example.game.model

/** What the lightning button does. */
enum class KagePower { NONE, WAVE, AXE }

/**
 * How each Kage fights. The moves and the buttons are the same; the weight behind them is not.
 *
 * The hero of the first stage has a plain sword and nothing else. The armour hits harder, a little slower, and lets some
 * lightning out of the blade. Thunder is the strongest and the fastest, with lightning all over the body and the axe.
 */
enum class KageStyle(
    val id: String,
    val force: Float,       // damage of every blow
    val pace: Float,        // speed of every blow
    val reach: Float,
    val push: Float,        // how far enemies are thrown
    val weight: Float,      // freeze and kick of the camera
    val harm: Float,        // how much of each blow Kage takes
    /** 0 for steel alone, 1 for some lightning out of the sword, 2 for lightning everywhere. */
    val charge: Int,
    val power: KagePower
) {
    NORMAL("normal", 1f, 1f, 1f, 1f, 1f, 1f, 0, KagePower.NONE),
    ARMOUR("armadura", 1.5f, 0.92f, 1.10f, 1.35f, 1.30f, 0.70f, 1, KagePower.WAVE),
    THUNDER("trovao", 2.2f, 1.18f, 1.25f, 1.70f, 1.35f, 0.60f, 2, KagePower.AXE);

    fun damage(base: Float): Float = base * force
    val powerCost: Float get() = if (power == KagePower.AXE) GameConstants.AXE_ENERGY_COST else GameConstants.P01_ENERGY_COST

    companion object {
        fun of(id: String): KageStyle = entries.firstOrNull { it.id == id } ?: NORMAL
    }
}
