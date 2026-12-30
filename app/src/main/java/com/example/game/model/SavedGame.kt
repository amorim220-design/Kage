package com.example.game.model

/** Where the game goes on from: the last lantern lit or room entered, and all that had happened by then. */
class SavedGame(
    val room: String,
    val x: Float,
    val flags: Set<String>,
    val difficulty: Difficulty,
    val seconds: Float,
    val falls: Int,
    val y: Float = 0f
) {
    /** One line of text, so any platform can keep it wherever it keeps things. */
    fun write(): String = listOf(VERSION, room, "$x;$y", difficulty.name, seconds.toString(), falls.toString(), flags.sorted().joinToString(",")).joinToString("|")

    companion object {
        private const val VERSION = "kage1"

        /** Null when there is nothing, or something this version does not know. */
        fun read(text: String?): SavedGame? = runCatching {
            val p = text!!.split("|")
            require(p[0] == VERSION && p.size == 7)
            val at = p[2].split(";").map { it.toFloat() }
            SavedGame(p[1], at[0], p[6].split(",").filter { it.isNotEmpty() }.toSet(), Difficulty.valueOf(p[3]), p[4].toFloat(), p[5].toInt(), at[1])
        }.getOrNull()
    }
}

/** Whoever keeps the game between one day and the next. */
interface SaveKeeper {
    fun load(): SavedGame?
    fun save(game: SavedGame)
    fun forget()
}

/** Keeps it only while the program runs: for the tests, and until a real one is given. */
class MemoryKeeper(private var game: SavedGame? = null) : SaveKeeper {
    override fun load() = game
    override fun save(game: SavedGame) { this.game = game }
    override fun forget() { game = null }
}
