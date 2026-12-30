package com.example.game.model

/**
 * A phase as it is written in assets/fases/, one room after the other. What each word of the file means is in
 * kage-f01/fase-1/FORMATOS.md. World units everywhere, y up, and Kage standing is 1.75 tall.
 */
class Level(val id: String, val title: String, val rooms: List<Room>, val scenes: Map<String, SceneScript>) {
    private val byId = rooms.associateBy { it.id }
    fun room(id: String): Room = byId[id] ?: error("Sala desconhecida: $id")
    val first: Room get() = rooms.first()

    companion object {
        fun read(text: String): Level {
            val root = PlainJson.read(text)
            val rooms = root["salas"].items.map(Room::read)
            return Level(root["id"].text(), root["nome"].text(), rooms, root["cenas"].entries.associate { (id, n) -> id to SceneScript.read(id, n) })
        }
    }
}

/** Solid earth: a line from left to right. Two points with the same x make a cliff; between two pieces there is a pit. */
class Earth(val material: String, val points: List<Spot>) {
    val left = points.first().x
    val right = points.last().x

    fun topAt(x: Float): Float {
        var top = Float.NEGATIVE_INFINITY
        for (k in 0 until points.size - 1) {
            val a = points[k]
            val b = points[k + 1]
            if (x < a.x || x > b.x) continue
            val y = if (b.x - a.x < 0.001f) maxOf(a.y, b.y) else a.y + (b.y - a.y) * (x - a.x) / (b.x - a.x)
            if (y > top) top = y
        }
        return top
    }
}

class Spot(val x: Float, val y: Float)

/** Something thin to stand on, that lets Kage through from below. It may move, wait for something, or give way. */
class Plank(
    val id: String, val material: String, val x0: Float, val x1: Float, val y: Float,
    val to: Spot?, val period: Float, val needs: List<String>, val crumbles: Boolean
)

/** A closed block: a wall, a beam, a crate. */
class Block(val id: String, val material: String, val x0: Float, val x1: Float, val y0: Float, val y1: Float)

class Ladder(val x: Float, val y0: Float, val y1: Float)

/** Anything drawn or used in the room. [kind] is the picture or the thing it does. */
class Thing(
    val id: String, val kind: String, val x: Float, val y: Float?, val tall: Float, val depth: Float, val front: Boolean, val turned: Boolean,
    val needs: List<String>, val gives: String, val text: String, val who: String, val dim: Float, val wide: Float
)

class Foe(val type: EnemyType, val x: Float, val y: Float?)

/** A fight that closes the way until it is over, wave after wave. */
class Encounter(val id: String, val from: Float, val to: Float, val startsAt: Float, val y: Float?, val closes: Boolean, val needs: List<String>, val waves: List<List<Foe>>)

class Line(val id: String, val x: Float, val y: Float?, val who: String, val text: String, val seconds: Float, val needs: List<String>)

class Exit(val x: Float, val y: Float?, val to: String, val atX: Float, val atY: Float?, val door: Boolean, val needs: List<String>, val right: Boolean, val scene: String)

class Room(
    val id: String, val name: String, val zone: ZoneId, val theme: String, val music: String, val minX: Float, val maxX: Float, val street: Boolean,
    val startX: Float, val startY: Float?, val bottom: Float, val lowest: Float, val highest: Float,
    val earth: List<Earth>, val planks: List<Plank>, val blocks: List<Block>, val ladders: List<Ladder>, val things: List<Thing>,
    val foes: List<Foe>, val encounters: List<Encounter>, val lines: List<Line>, val exits: List<Exit>, val lantern: Float?, val scene: String,
    /** Hints for whoever plays alone in the tests. */
    val path: List<Spot>
) {
    companion object {
        private fun spot(n: JsonNode) = Spot(n[0].num(), n[1].num())
        private fun JsonNode.numOrNull(): Float? = if (there) num() else null
        private fun JsonNode.names(): List<String> = if (items.isNotEmpty()) items.map { it.text() } else text().let { if (it.isEmpty()) emptyList() else listOf(it) }

        private fun foe(n: JsonNode) = Foe(
            when (val t = n["t"].text()) {
                "errante" -> EnemyType.E01_ASH_WANDERER
                "vigia" -> EnemyType.E02_PAPER_WATCHER
                "barrigudo" -> EnemyType.E03_COAL_BELLY
                "guardiao" -> EnemyType.B01_ASH_GUARDIAN
                else -> error("Inimigo desconhecido: $t")
            }, n["x"].num(), n["y"].numOrNull()
        )

        fun read(n: JsonNode): Room {
            val id = n["id"].text()
            return Room(
                id = id, name = n["nome"].text(), zone = ZoneId.entries[(n["zona"].num(1f)).toInt() - 1], theme = n["tema"].text(), music = n["musica"].text("aldeia"),
                minX = n["x"][0].num(), maxX = n["x"][1].num(), street = n["rua"].yes(),
                startX = n["entra"][0].num(1.5f), startY = n["entra"][1].numOrNull(), bottom = n["fundo"].num(-7f), lowest = n["camera"][0].num(-50f), highest = n["camera"][1].num(50f),
                earth = n["chao"].items.map { Earth(it["m"].text("terra"), it["p"].items.map(::spot)) },
                planks = n["tabuas"].items.mapIndexed { k, p ->
                    Plank(p["id"].text("$id.tabua$k"), p["m"].text("madeira"), p["x"][0].num(), p["x"][1].num(), p["y"].num(), if (p["ate"].there) spot(p["ate"]) else null, p["tempo"].num(4f), p["pede"].names(), p["cai"].yes())
                },
                blocks = n["blocos"].items.mapIndexed { k, b -> Block(b["id"].text("$id.bloco$k"), b["m"].text("pedra"), b["x"][0].num(), b["x"][1].num(), b["y"][0].num(), b["y"][1].num()) },
                ladders = n["escadas"].items.map { Ladder(it["x"].num(), it["y"][0].num(), it["y"][1].num()) },
                things = n["coisas"].items.mapIndexed { k, t ->
                    Thing(
                        t["id"].text("$id.coisa$k"), t["t"].text(), t["x"].num(), t["y"].numOrNull(), t["alto"].num(0f), t["fundo"].num(1f), t["frente"].yes(), t["virado"].yes(),
                        t["pede"].names(), t["da"].text(), t["texto"].text(), t["quem"].text(), t["luz"].num(1f), t["largo"].num(0f)
                    )
                },
                foes = n["inimigos"].items.map(::foe),
                encounters = n["lutas"].items.mapIndexed { k, l ->
                    Encounter(l["id"].text("$id.luta$k"), l["x"][0].num(), l["x"][1].num(), l["quando"].num(l["x"][0].num() + 1f), l["y"].numOrNull(), l["fecha"].yes(true), l["pede"].names(), l["ondas"].items.map { w -> w.items.map(::foe) })
                },
                lines = n["falas"].items.mapIndexed { k, f -> Line("$id.fala$k", f["x"].num(), f["y"].numOrNull(), f["quem"].text(), f["texto"].text(), f["s"].num(4.5f), f["pede"].names()) },
                exits = n["saidas"].items.map { Exit(it["x"].num(), it["y"].numOrNull(), it["para"].text(), it["em"][0].num(1.5f), it["em"][1].numOrNull(), it["porta"].yes(), it["pede"].names(), it["direita"].yes(true), it["cena"].text()) },
                lantern = n["salvar"].numOrNull(), scene = n["cena"].text(),
                path = n["rota"].items.map(::spot)
            )
        }
    }
}

/** A scene that is watched: one picture after the other, with what is said over them. */
class SceneScript(val id: String, val music: String, val shots: List<Shot>, val gives: List<String>, val to: String, val atX: Float) {
    /** [from] and [until]: middle of the picture (0 to 1 both ways) and how close, at the start and at the end of the shot. */
    class Shot(val picture: String, val from: FloatArray, val until: FloatArray, val lines: List<Said>)
    class Said(val who: String, val text: String)

    companion object {
        fun read(id: String, n: JsonNode) = SceneScript(
            id, n["musica"].text(),
            n["quadros"].items.map { q ->
                fun view(k: String) = FloatArray(3) { i -> q[k][i].num(if (i == 2) 1f else 0.5f) }
                Shot(q["imagem"].text(), view("de"), view("ate"), q["falas"].items.map { Said(it[0].text(), it[1].text()) })
            },
            n["da"].items.map { it.text() }, n["para"].text(), n["em"].num(1.5f)
        )
    }
}
