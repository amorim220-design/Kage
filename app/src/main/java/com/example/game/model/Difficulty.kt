package com.example.game.model

/**
 * How hard the enemies hit and how much time they give. Normal is the game as it was tuned; Difícil takes the
 * harm and life of the "Mestre" mode of KAGE_03 and adds speed; Pesadelo goes past it.
 * Kage never changes: same blows, same run, same parry window.
 */
enum class Difficulty(
    val title: String,
    val summary: String,
    private val harm: Float,        // damage of every enemy blow
    private val life: Float,        // life of every enemy
    private val warning: Float,     // time between the first sign of a blow and the blow
    private val pace: Float,        // walking and arrows
    private val rest: Float,        // pauses after an attack
    val attackersAtOnce: Int,
    val standsFirm: Boolean         // once the weapon flares, only a strong cut stops the blow
) {
    NORMAL("NORMAL", "O ritmo de sempre.", 1f, 1f, 1f, 1f, 1f, 2, false),
    HARD("DIFÍCIL", "Golpes mais rápidos e fortes, com menos pausa entre eles.", 1.50f, 1.10f, 0.86f, 1.15f, 0.65f, 2, false),
    NIGHTMARE("PESADELO", "Quase sem pausa: eles atacam juntos e batem muito forte.", 2.00f, 1.10f, 0.74f, 1.30f, 0.40f, 3, true);

    fun damage(base: Int): Int = Math.round(base * harm)
    fun lifeOf(base: Int): Int = Math.round(base * life)

    /** Never less than what an eye and a thumb need. */
    fun warningOf(base: Float): Float = (base * warning).coerceAtLeast(minOf(base, SHORTEST_WARNING))
    fun speed(base: Float): Float = base * pace
    fun pause(base: Float): Float = base * rest

    /** The Guardian's open core is the moment to strike back, so it shrinks less than the other pauses. */
    fun opening(base: Float): Float = base * (1f + rest) * 0.5f

    companion object {
        const val SHORTEST_WARNING = 0.30f
    }
}
