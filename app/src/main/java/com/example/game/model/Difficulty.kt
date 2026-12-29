package com.example.game.model

/**
 * How hard the enemies hit, how much time they give and what they dare to do. Fácil is the game as it was first tuned.
 * Numbers alone are not felt, because a combo keeps an enemy from ever striking: from Médio on they are faster and more of
 * them come, go around and strike back through the combo; in Difícil four at a time are on Kage, and none of them waits.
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
    /** Which of the enemies waiting in the ash take part, 0 for none. From 1 on they also keep to both sides. */
    val reinforcements: Int,
    /** How many can be around Kage at the same time. The others wait for one to fall. */
    val crowd: Int,
    /** How many blows the Guardian can link before it rests. */
    val bossChain: Int,
    /** Seconds before the Guardian can be brought to its knees again by the last cut of a combo. */
    val bossBreath: Float
) {
    EASY("FÁCIL", "Poucos inimigos, com tempo para respirar.", 1f, 1f, 1f, 1f, 1f, 1f, 2, Int.MAX_VALUE, 0, 2, 1, 0f),
    MEDIUM("MÉDIO", "Inimigos mais rápidos e em maior número, até 3 de uma vez.", 1.35f, 1.25f, 1.25f, 0.80f, 1.35f, 0.45f, 3, 3, 1, 3, 2, 5f),
    HARD("DIFÍCIL", "4 de uma vez em cima de você, atacando sem parar.", 1.40f, 1.35f, 1.35f, 0.66f, 1.60f, 0.12f, 4, 2, 2, 4, 2, 7f);

    val surrounds: Boolean get() = reinforcements > 0

    /** The blow that answers a combo is always given a little more time than the others: the thumb is busy cutting. */
    fun answerWarning(base: Float): Float = maxOf(warningOf(base), if (this == MEDIUM) 0.44f else 0.38f)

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
