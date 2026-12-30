package com.example.game.model

/** Reads the level files. Small and without anything of Android, so the same levels open anywhere. */
class PlainJson private constructor(private val s: String) {
    private var i = 0

    private fun fail(what: String): Nothing = error("$what na posição $i: ${s.substring((i - 30).coerceAtLeast(0), (i + 10).coerceAtMost(s.length))}")

    private fun gap() {
        while (i < s.length && s[i].isWhitespace()) i++
    }

    private fun value(): Any? {
        gap()
        if (i >= s.length) fail("Fim inesperado")
        return when (val c = s[i]) {
            '{' -> LinkedHashMap<String, Any?>().also { map ->
                i++
                gap()
                if (s[i] == '}') i++ else while (true) {
                    gap()
                    val key = text()
                    gap()
                    if (s[i++] != ':') fail("Falta dois-pontos")
                    map[key] = value()
                    gap()
                    if (s[i] == ',') i++ else if (s[i] == '}') { i++; break } else fail("Falta vírgula")
                }
            }
            '[' -> ArrayList<Any?>().also { list ->
                i++
                gap()
                if (s[i] == ']') i++ else while (true) {
                    list.add(value())
                    gap()
                    if (s[i] == ',') i++ else if (s[i] == ']') { i++; break } else fail("Falta vírgula")
                }
            }
            '"' -> text()
            't' -> { i += 4; true }
            'f' -> { i += 5; false }
            'n' -> { i += 4; null }
            else -> {
                if (c != '-' && !c.isDigit()) fail("Não entendi")
                val from = i
                while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
                s.substring(from, i).toFloat()
            }
        }
    }

    private fun text(): String {
        if (s[i++] != '"') fail("Falta aspas")
        val out = StringBuilder()
        while (s[i] != '"') {
            if (s[i] == '\\') {
                i++
                when (s[i]) {
                    'n' -> out.append('\n')
                    'u' -> { out.append(s.substring(i + 1, i + 5).toInt(16).toChar()); i += 4 }
                    else -> out.append(s[i])
                }
            } else out.append(s[i])
            i++
        }
        i++
        return out.toString()
    }

    companion object {
        fun read(text: String): JsonNode = JsonNode(PlainJson(text).value())
    }
}

/** One value of the file, asked for by name. What is missing takes the value given. */
class JsonNode(private val raw: Any?) {
    val there: Boolean get() = raw != null
    operator fun get(key: String) = JsonNode((raw as? Map<*, *>)?.get(key))
    operator fun get(at: Int) = JsonNode((raw as? List<*>)?.getOrNull(at))
    val items: List<JsonNode> get() = (raw as? List<*>)?.map { JsonNode(it) } ?: emptyList()
    val entries: List<Pair<String, JsonNode>> get() = (raw as? Map<*, *>)?.map { it.key as String to JsonNode(it.value) } ?: emptyList()
    fun num(or: Float = 0f): Float = raw as? Float ?: or
    fun text(or: String = ""): String = raw as? String ?: or
    fun yes(or: Boolean = false): Boolean = raw as? Boolean ?: or
}
