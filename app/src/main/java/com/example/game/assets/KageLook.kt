package com.example.game.assets

import androidx.compose.ui.graphics.ImageBitmap
import com.example.game.model.GameConstants
import com.example.game.model.KageAction
import com.example.game.model.PlayerState
import com.example.game.model.SwordMoves
import com.example.game.render.BodyShapes

/**
 * One version of Kage: all of its drawings, and how its body runs in each of them.
 *
 * Another version is a folder in assets/kage/ with drawings cut like today's (260 x 210, the standing figure
 * 174 tall, feet 8 above the bottom, looking right), named by what they show:
 * idle_0, run_0, jump_0 to jump_5, atk1_0, atk2_0, atk3_0, parry_0, dash_0 and stance, as .png or .webp;
 * nome.txt with the name to show and medidas.txt written by ferramentas/mede_poses.py.
 * A move that has drawings of its own is named after its action, such as attack_4_0, launcher_0 or hurt_0.
 * poses.txt, when there is one, says which drawings each of these names shows, one name to a line, so that the same
 * drawing serves several moves: "attack_1: corte_00 corte_02 corte_05* corte_08". The star is the drawing of the hit.
 * What a folder does not have is taken from today's Kage. ferramentas/faz_versao.py makes a folder out of sheets.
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
    private val own: Map<KageAction, Pose> = emptyMap()
) {
    /** Drawings in order, and which one is the hit (-1 when nothing says). */
    class Pose(val frames: List<ImageBitmap>, val hit: Int = -1)

    /** The drawing of its own for a sword move [t] seconds in, or null when it uses the shared ones. The blade is out exactly on the hit. */
    fun frame(action: KageAction, t: Float): ImageBitmap? {
        val pose = own[action] ?: return null
        val frames = pose.frames
        val move = SwordMoves.of(action)
        if (move == null) return if (action == KageAction.PLUNGE_FALL || action == KageAction.PLUNGE_IMPACT) frames[(t * 14f).toInt().coerceIn(frames.indices)] else null
        val strike = if (pose.hit >= 0) pose.hit else if (frames.size < 3) 0 else (frames.size + 1) / 3
        val hit = move.hits[0] - 0.012f
        val at = if (t < hit) t / hit * strike else strike + (t - hit) / (move.end - hit) * (frames.size - strike)
        return frames[at.toInt().coerceIn(frames.indices)]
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
            else -> return null
        }
        return frames[((1f - p.actionTimer / length) * frames.size).toInt().coerceIn(frames.indices)]
    }

    companion object {
        /** Reads the folders of the other versions, in order of their names. */
        fun others(
            folders: List<String>, base: KageLook, list: (String) -> List<String>, picture: (String) -> ImageBitmap, text: (String) -> String
        ): List<KageLook> = folders.sorted().map { id ->
            val files = list("kage/$id").toSet()
            val byName = HashMap<String, ImageBitmap>()
            fun one(name: String): ImageBitmap? = files.firstOrNull { it == "$name.png" || it == "$name.webp" }?.let { f -> byName.getOrPut(name) { picture("kage/$id/$f") } }
            val poses = (if ("poses.txt" in files) text("kage/$id/poses.txt") else "").lines().filter { ':' in it }
                .associate { it.substringBefore(':').trim() to it.substringAfter(':').trim().split(' ') }
            fun pose(name: String): Pose = poses[name]?.let { said ->
                val shown = said.mapNotNull { one(it.removeSuffix("*"))?.to(it.endsWith("*")) }
                Pose(shown.map { it.first }, shown.indexOfFirst { it.second })
            } ?: Pose(generateSequence(0) { it + 1 }.map { one("${name}_$it") }.takeWhile { it != null }.map { it!! }.toList())
            fun all(name: String) = pose(name).frames
            /** As many as the poses ask for, holding the last one when there are fewer. */
            fun part(name: String, count: Int, from: List<ImageBitmap>): List<ImageBitmap> {
                val mine = all(name)
                return if (mine.isEmpty()) from else mine + List((count - mine.size).coerceAtLeast(0)) { mine.last() }
            }
            val idle = part("idle", 1, base.idle)
            val look = KageLook(
                id = id,
                title = if ("nome.txt" in files) text("kage/$id/nome.txt").trim().uppercase() else id.uppercase(),
                idle = idle,
                run = part("run", 1, base.run),
                jump = part("jump", 6, base.jump),
                atk1 = part("atk1", 4, base.atk1),
                atk2 = part("atk2", 4, base.atk2),
                atk3 = part("atk3", 4, base.atk3),
                parry = part("parry", 3, base.parry),
                dash = part("dash", 2, base.dash),
                stance = all("stance").firstOrNull() ?: one("stance") ?: idle.first(),
                shapes = base.shapes,
                own = KageAction.entries.associateWith { pose(it.name.lowercase()) }.filterValues { it.frames.isNotEmpty() }
            )
            if ("medidas.txt" in files) base.shapes.add(text("kage/$id/medidas.txt"), byName)
            look
        }
    }
}
