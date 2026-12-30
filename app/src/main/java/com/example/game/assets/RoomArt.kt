package com.example.game.assets

import androidx.compose.ui.graphics.ImageBitmap
import com.example.game.model.Level
import com.example.game.model.Room
import java.util.concurrent.ConcurrentHashMap

/**
 * The pictures of the rooms. Only those of the room being played, and of the ones its doors lead to, are in memory:
 * all of them together would weigh more than the fighters.
 */
class RoomArt(private val read: (String) -> ImageBitmap) {
    private val pictures = ConcurrentHashMap<String, ImageBitmap>()

    /** The room whose pictures are all there. */
    @Volatile
    var ready: String = ""
        private set

    /** Null until it has been read: whoever draws simply leaves it out for that frame. */
    fun of(name: String): ImageBitmap? = pictures[name]

    /** Reads what [room] needs and drops what nobody near needs. Slow: never on the thread that draws. */
    fun prepare(level: Level, room: Room) {
        val mine = namesFor(room)
        for (n in mine) pictures.getOrPut(n) { read(n) }
        ready = room.id
        val near = HashSet(mine)
        for (e in room.exits) if (e.to.isNotEmpty() && level.rooms.any { it.id == e.to }) near.addAll(namesFor(level.room(e.to)))
        pictures.keys.retainAll(near)
        for (n in near) pictures.getOrPut(n) { read(n) }
    }

    fun readNow(name: String): ImageBitmap = pictures.getOrPut(name) { read(name) }

    companion object {
        val NAMI = listOf("parada", "sentada", "alerta", "passo_0", "passo_1", "corre_0", "corre_1", "some").map { "nami/$it" }

        fun namesFor(room: Room): Set<String> {
            val out = LinkedHashSet<String>()
            when (room.theme) {
                "cripta" -> out.add("salas/parede_cripta")
                "madeira" -> out.add("salas/parede_moinho")
            }
            for (e in room.earth) {
                out.add("salas/pele_${e.material}")
                val stone = if (e.material == "terra") "terra" else "pedra"
                out.add("salas/miolo_$stone")
                out.add("salas/face_$stone")
            }
            for (p in room.planks) if (p.material != "corda") out.add("salas/pele_${p.material}")
            if (room.planks.any { it.material == "madeira" }) out.add("salas/viga")
            if (room.planks.any { it.material == "telha" && !it.crumbles }) out.add("salas/parede_moinho")
            for (b in room.blocks) when (b.material) {
                "pedra" -> { out.add("salas/miolo_pedra"); out.add("salas/pele_pedra") }
                "madeira" -> out.add("salas/viga")
            }
            if (room.ladders.isNotEmpty()) out.add("objetos/escada")
            for (t in room.things) out.addAll(picturesOf(t.kind))
            return out
        }

        /** The first is how it looks at first; the second, after it has been used or broken. */
        fun picturesOf(kind: String): List<String> = when (kind) {
            "caixa" -> listOf("objetos/caixa", "objetos/caixa_rota")
            "barricada" -> listOf("objetos/barricada", "objetos/barricada_rota")
            "alavanca" -> listOf("salas/alavanca", "salas/alavanca_b", "salas/alavanca_base")
            "raizes" -> listOf("objetos/mato")
            "agua" -> listOf("salas/agua")
            "nami" -> NAMI
            "lanterna", "registro", "fogueira", "poste", "luz", "escuro" -> emptyList()      // drawn with the lights of the village
            else -> if (kind.startsWith("p_")) listOf("salas/$kind") else listOf("objetos/$kind")
        }
    }
}
