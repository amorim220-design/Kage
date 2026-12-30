package com.example.game.assets

import androidx.compose.ui.graphics.ImageBitmap
import com.example.game.model.GameConstants
import com.example.game.model.KageAction
import com.example.game.model.KageStyle
import com.example.game.model.PlayerState
import com.example.game.model.SwordMove
import com.example.game.model.SwordMoves
import com.example.game.render.BodyShapes

/**
 * One version of Kage: all of its drawings, and how its body runs in each of them.
 *
 * Each version is a folder in assets/kage/, and "normal" is the hero of the stage. Every drawing looks right, has the
 * middle of the body in the middle of its width and the feet 8 parts above the bottom, where the standing figure is 174
 * parts tall. Files are .png or .webp.
 * poses.txt says which drawings each pose shows, one pose to a line: "attack_1: corte_00 corte_02 corte_05* corte_08".
 * The star is the drawing of the hit, one for each hit of the move, and a ~ after the name shows it from the other side. The poses are idle, run, jump (6: down, up, slower, top, falling, landed), atk1,
 * atk2 and atk3 (4: ready, out, further, done), parry (3), dash (2) and stance; a move with drawings of its own is
 * named after its action, such as attack_4, launcher or hurt. "altura: 244" is how many pixels tall the standing figure is.
 * Without a line in poses.txt, a pose takes the files called after it, such as run_0 and run_1.
 * nome.txt has the name to show, and medidas.txt is written by ferramentas/mede_poses.py.
 * What a folder does not have is taken from the hero of the stage.
 */
class KageLook(
    val id: String,
    val title: String,
    val idle: List<ImageBitmap>,
    val run: List<ImageBitmap>,
    val jump: List<ImageBitmap>,
    val atk1: List<ImageBitmap>,
    val atk2: List<ImageBitmap>,
    val atk3: List<ImageBitmap>,
    val parry: List<ImageBitmap>,
    val dash: List<ImageBitmap>,
    val stance: ImageBitmap,
    val shapes: BodyShapes,
    /** How many pixels tall the standing figure is in these drawings. */
    val tall: Float = 174f,
    private val own: Map<KageAction, Pose> = emptyMap()
) {
    /** Drawings in order, which ones land the hits (none when nothing says) and which ones are turned around. */
    class Pose(val frames: List<ImageBitmap>, val hits: List<Int> = emptyList(), val turned: List<Boolean> = emptyList())

    /** How this one fights. */
    val style: KageStyle get() = KageStyle.of(id)

    /** The drawing of its own for a sword move [t] seconds in, or null when it uses the shared ones. The blade is out exactly on the hit. */
    fun frame(action: KageAction, t: Float): ImageBitmap? {
        val pose = own[action] ?: return null
        val frames = pose.frames
        val move = SwordMoves.of(action)
        if (move == null) return if (action == KageAction.PLUNGE_FALL || action == KageAction.PLUNGE_IMPACT) frames[(t * 14f).toInt().coerceIn(frames.indices)] else null
        return frames[at(pose, move, t)]
    }

    /** Whether the drawing of [frame] is turned around. */
    fun mirrored(action: KageAction, t: Float): Boolean {
        val pose = own[action] ?: return false
        val move = SwordMoves.of(action) ?: return false
        return pose.turned.getOrElse(at(pose, move, t)) { false }
    }

    /** Each hit falls on its own drawing, and the ones between share the time evenly. */
    private fun at(pose: Pose, move: SwordMove, t: Float): Int {
        val size = pose.frames.size
        val hits = pose.hits.ifEmpty { listOf(if (size < 3) 0 else (size + 1) / 3) }
        var t0 = 0f
        var i0 = 0
        for (k in 0 until minOf(hits.size, move.hits.size)) {
            val t1 = move.hits[k] - 0.012f
            if (t < t1) return (i0 + (t - t0) / (t1 - t0) * (hits[k] - i0)).toInt().coerceIn(0, size - 1)
            t0 = t1
            i0 = hits[k]
        }
        return (i0 + (t - t0) / (move.end - t0) * (size - i0)).toInt().coerceIn(0, size - 1)
    }

    /** The same for everything that is not a sword move and lasts a known time. */
    fun frame(p: PlayerState): ImageBitmap? {
        val frames = own[p.action]?.frames ?: return null
        val length = when (p.action) {
            KageAction.HURT -> 0.24f
            KageAction.HEAL -> GameConstants.HEAL_DURATION
            KageAction.DEAD -> GameConstants.FALL_DURATION
            KageAction.POWER_SLASH -> GameConstants.P01_DURATION
            KageAction.PARRY_DEFLECT -> 0.24f
            KageAction.LEDGE -> GameConstants.LEDGE_TIME
            KageAction.USE_LEVER -> 0.85f
            KageAction.PICK_UP -> 0.75f
            // Hand over hand: the drawing changes with the way made, not with the time
            KageAction.CLIMB -> return frames[kotlin.math.floor(p.climbed / 0.38f).toInt().mod(frames.size)]
            else -> return null
        }
        return frames[((1f - p.actionTimer / length) * frames.size).toInt().coerceIn(frames.indices)]
    }

    companion object {
        const val HERO = "normal"

        /** Reads one folder. Without a [base] to take from, the folder has to have every pose. */
        fun read(id: String, base: KageLook?, list: (String) -> List<String>, picture: (String) -> ImageBitmap, text: (String) -> String): KageLook {
            val files = list("kage/$id").toSet()
            val byName = HashMap<String, ImageBitmap>()
            fun one(name: String): ImageBitmap? = files.firstOrNull { it == "$name.png" || it == "$name.webp" }?.let { f -> byName.getOrPut(name) { picture("kage/$id/$f") } }
            val poses = (if ("poses.txt" in files) text("kage/$id/poses.txt") else "").lines().filter { ':' in it }
                .associate { it.substringBefore(':').trim() to it.substringAfter(':').trim().split(' ') }
            fun pose(name: String): Pose = poses[name]?.let { said ->
                val shown = said.mapNotNull { one(it.trimEnd('*', '~'))?.to(it) }
                Pose(shown.map { it.first }, shown.indices.filter { '*' in shown[it].second }, shown.map { '~' in it.second })
            } ?: Pose(generateSequence(0) { it + 1 }.map { one("${name}_$it") }.takeWhile { it != null }.map { it!! }.toList())
            val tall = poses["altura"]?.first()?.toFloatOrNull() ?: 174f
            /** As many as the poses ask for, holding the last one when there are fewer. */
            fun part(name: String, count: Int, from: KageLook.() -> List<ImageBitmap>): List<ImageBitmap> {
                val mine = pose(name).frames
                return if (mine.isEmpty()) base?.from() ?: error("kage/$id sem $name") else mine + List((count - mine.size).coerceAtLeast(0)) { mine.last() }
            }
            val idle = part("idle", 1) { idle }
            val look = KageLook(
                id = id,
                title = title(id, list, text),
                idle = idle,
                run = part("run", 1) { run },
                jump = part("jump", 6) { jump },
                atk1 = part("atk1", 4) { atk1 },
                atk2 = part("atk2", 4) { atk2 },
                atk3 = part("atk3", 4) { atk3 },
                parry = part("parry", 3) { parry },
                dash = part("dash", 2) { dash },
                stance = pose("stance").frames.firstOrNull() ?: one("stance") ?: idle.first(),
                shapes = BodyShapes.read("", emptyMap()),
                tall = tall,
                own = KageAction.entries.associateWith { pose(it.name.lowercase()) }.filterValues { it.frames.isNotEmpty() }
            )
            if ("medidas.txt" in files) look.shapes.add(text("kage/$id/medidas.txt"), byName)
            return look
        }

        fun title(id: String, list: (String) -> List<String>, text: (String) -> String): String =
            if ("nome.txt" in list("kage/$id")) text("kage/$id/nome.txt").trim().uppercase() else id.uppercase()
    }
}
