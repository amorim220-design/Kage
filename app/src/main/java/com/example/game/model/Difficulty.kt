package com.example.game.model

/**
 * How hard the enemies hit, how much time they give and what they dare to do. Normal is the game as it was tuned.
 * Numbers alone are not felt, because a combo keeps an enemy from ever striking: from Difícil on they come in
 * bigger groups, go around, and after a few cuts strike back through the combo.
 * Kage never changes: same blows, same run, same parry window.
 */
enum class Difficulty(
    val title: String,
    val summary: String,
    private val harm: Float,        // damage of the blows of the street's enemies
    private val bossHarm: Float,    // and of the Guardian, which already hits hard
    private val life: Float,        // life of every enemy
    private val warning: Float,     // time between the first sign of a blow and the blow
    private val pace: Float,        // walking and arrows
    private val rest: Float,        // pauses after an attack
    val attackersAtOnce: Int,
    /** Cuts an enemy takes in a row before it strikes back through them. Only a heavy cut, a parry or a dash answers that. */
    val patience: Int,
    /** More enemies for every group, rising from the ash at Kage's back; and they keep to both sides. */
    val reinforcements: Int,
    /** How many blows the Guardian can link before it rests. */
    val bossChain: Int,
    /** Seconds before the Guardian can be brought to its knees again by the last cut of a combo. */
    val bossBreath: Float
) {
    NORMAL("NORMAL", "O ritmo de sempre.", 1f, 1f, 1f, 1f, 1f, 1f, 2, Int.MAX_VALUE, 0, 1, 0f),
    HARD("DIFÍCIL", "Mais inimigos, que cercam e revidam no meio do combo.", 1.75f, 1.40f, 1.60f, 0.86f, 1.20f, 0.55f, 2, 3, 1, 2, 5f),
    NIGHTMARE("PESADELO", "Muitos de uma vez, sem pausa. Revidam rápido e batem em dobro.", 2.00f, 1.65f, 1.60f, 0.74f, 1.40f, 0.30f, 3, 2, 2, 2, 7f);

    val surrounds: Boolean get() = reinforcements > 0

    /** The blow that answers a combo is always given a little more time than the others: the thumb is busy cutting. */
    fun answerWarning(base: Float): Float = maxOf(warningOf(base), if (this == HARD) 0.44f else 0.38f)

    fun damage(base: Int): Int = Math.round(base * harm)
    fun bossDamage(base: Int): Int = Math.round(base * bossHarm)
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
