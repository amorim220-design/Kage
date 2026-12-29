package com.example.game.model

enum class MoveGroup(val title: String) { MOVE("MOVIMENTO"), LIGHT("LEVES"), HEAVY("PESADOS"), AIR("NO AR"), DASH("DASH E APARO") }

/**
 * One line of the arena's list: how to do a move with the buttons, and the taps with which Kage shows it.
 *
 * Taps: L light, H heavy, U cut up, V cut down, J jump, D dash, P parry, T lightning, C heal, X fall;
 * > and < run to a side, ! an enemy strikes and the next tap answers it, . waits a moment.
 */
enum class MoveGuide(val action: KageAction, val group: MoveGroup, val how: String, val taps: String, name: String? = null) {
    RUN(KageAction.RUN, MoveGroup.MOVE, "Setas ou analógico", "><", "CORRIDA"),
    JUMP(KageAction.JUMP_RISE, MoveGroup.MOVE, "SALTAR", "J", "SALTO"),
    DASH(KageAction.DASH, MoveGroup.MOVE, "DASH", "D", "DASH"),
    GUARD(KageAction.PARRY_GUARD, MoveGroup.MOVE, "APARAR", "P", "GUARDA"),
    HEAL(KageAction.HEAL, MoveGroup.MOVE, "Botão de cura, ferido", "C", "CURA"),
    HURT(KageAction.HURT, MoveGroup.MOVE, "Levar um golpe", "!", "FERIDO"),
    FALL(KageAction.DEAD, MoveGroup.MOVE, "Só mostrado aqui", "X", "QUEDA"),

    CUT_1(KageAction.ATTACK_1, MoveGroup.LIGHT, "ATACAR", "L"),
    CUT_2(KageAction.ATTACK_2, MoveGroup.LIGHT, "ATACAR 2 vezes", "LL"),
    CUT_3(KageAction.ATTACK_3, MoveGroup.LIGHT, "ATACAR 3 vezes", "LLL"),
    CUT_4(KageAction.ATTACK_4, MoveGroup.LIGHT, "ATACAR 4 vezes", "LLLL"),
    CUT_5(KageAction.ATTACK_5, MoveGroup.LIGHT, "ATACAR 5 vezes", "LLLLL"),
    SWEEP(KageAction.LOW_SWEEP, MoveGroup.LIGHT, "ATACAR e deslizar para baixo", "V"),

    HEAVY_1(KageAction.HEAVY_SLASH, MoveGroup.HEAVY, "PESADO", "H"),
    HEAVY_2(KageAction.HEAVY_2, MoveGroup.HEAVY, "PESADO 2 vezes", "HH"),
    HEAVY_3(KageAction.HEAVY_3, MoveGroup.HEAVY, "PESADO 3 vezes", "HHH"),
    THRUST(KageAction.THUNDER_THRUST, MoveGroup.HEAVY, "ATACAR 3 vezes, PESADO", "LLLH"),
    THUNDER(KageAction.THUNDER_FINISH, MoveGroup.HEAVY, "ATACAR 4 vezes, PESADO", "LLLLH"),
    LIGHTNING(KageAction.POWER_SLASH, MoveGroup.HEAVY, "RELÂMPAGO", "T", "CORTE RELÂMPAGO"),
    AXE(KageAction.AXE_SLAM, MoveGroup.HEAVY, "RELÂMPAGO", "T"),

    LAUNCH(KageAction.LAUNCHER, MoveGroup.AIR, "ATACAR, PESADO", "LH"),
    AIR_1(KageAction.AIR_ATTACK_1, MoveGroup.AIR, "ATACAR, PESADO, ATACAR", "LHL"),
    AIR_2(KageAction.AIR_ATTACK_2, MoveGroup.AIR, "No ar: ATACAR 2 vezes", "LHLL"),
    AIR_3(KageAction.AIR_ATTACK_3, MoveGroup.AIR, "No ar: ATACAR 3 vezes", "LHLLL"),
    AIR_4(KageAction.AIR_ATTACK_4, MoveGroup.AIR, "No ar: ATACAR 4 vezes", "LHLLLL"),
    AIR_UP(KageAction.AIR_CUT_UP, MoveGroup.AIR, "No ar: ATACAR e deslizar para cima", "J.U"),
    AIR_DOWN(KageAction.AIR_CUT_DOWN, MoveGroup.AIR, "No ar: ATACAR e deslizar para baixo", "J.V"),
    PLUNGE(KageAction.PLUNGE_FALL, MoveGroup.AIR, "No ar: PESADO", "J..H", "MERGULHO DA LÂMINA"),

    DASH_CUT(KageAction.DASH_STRIKE, MoveGroup.DASH, "DASH, ATACAR", "DL"),
    PHANTOM(KageAction.PHANTOM_CUT, MoveGroup.DASH, "DASH, PESADO", "DH"),
    PARRY(KageAction.PARRY_DEFLECT, MoveGroup.DASH, "APARAR na hora do golpe", "!P", "APARO PERFEITO"),
    COUNTER(KageAction.COUNTER_RIPOSTE, MoveGroup.DASH, "Aparo perfeito, ATACAR", "!PL");

    val title: String = name ?: SwordMoves.of(action)!!.name

    fun titleFor(style: KageStyle): String = if (this == PLUNGE) title else SwordMoves.of(action)?.nameFor(style) ?: title

    companion object {
        private val lists = KageStyle.entries.associateWith { s ->
            entries.filter { (it != LIGHTNING || s.power == KagePower.WAVE) && (it != AXE || s.power == KagePower.AXE) }
        }

        /** What each Kage can do: the lightning button brings the wave for one, the axe for another and nothing for the first. */
        fun of(style: KageStyle): List<MoveGuide> = lists.getValue(style)
    }
}
