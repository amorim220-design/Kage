package com.example.game.engine

import com.example.game.model.*
import kotlin.math.abs

/** What there is to stand on. The plain street is one long path; a room of a phase is a [RoomGround]. */
open class Ground(open val minX: Float, open val maxX: Float) {
    /** The highest surface under [y], or one that a step of [step] still reaches. [PIT] where there is none. */
    open fun floor(x: Float, y: Float, step: Float = STEP): Float = GameConstants.groundElevationAt(x)

    /** How far a body at height [y] gets on the way from [from] to [to] before a wall stops it. */
    open fun slide(from: Float, to: Float, y: Float, half: Float, tall: Float): Float = to

    /** The same for whoever minds the edge: enemies never walk off one. */
    open fun walk(from: Float, to: Float, y: Float): Float = to.coerceIn(minX, maxX)

    /** Top of the wall right in front, for climbing over it. */
    open fun edge(x: Float, y: Float): Float = PIT

    /** How high the head may go. */
    open fun ceiling(x: Float, y: Float): Float = Float.MAX_VALUE

    companion object {
        const val STEP = 0.45f
        const val PIT = -1000f
        val STREET = Ground(GameConstants.WORLD_MIN_X, GameConstants.WORLD_MAX_X)
    }
}

/** The end of the street, with the shrine, as a room of its own. */
class ShrineGround(override val minX: Float, override val maxX: Float) : Ground(minX, maxX)

class RoomGround(private val room: Room, private val state: RoomState) : Ground(room.minX, room.maxX) {

    fun earthAt(x: Float): Float {
        var top = PIT
        for (e in room.earth) if (x >= e.left && x <= e.right) top = maxOf(top, e.topAt(x))
        return top
    }

    override fun floor(x: Float, y: Float, step: Float): Float {
        var top = earthAt(x)
        for (b in room.blocks) if (x >= b.x0 - LIP && x <= b.x1 + LIP && b.y1 <= y + step && b.y1 > top && state.stands(b.id)) top = b.y1
        for (p in state.planks) if (p.solid && x >= p.x0 - LIP && x <= p.x1 + LIP && p.y <= y + step && p.y > top && p !== state.letThrough) top = p.y
        return top
    }

    /** The plank under these feet, if that is what holds them. */
    fun plankUnder(x: Float, y: Float): RoomState.LivePlank? = state.planks.firstOrNull { it.solid && x >= it.x0 - LIP && x <= it.x1 + LIP && abs(it.y - y) < 0.06f }

    private fun blocked(x: Float, y: Float, tall: Float): Boolean {
        if (x < minX || x > maxX) return true
        if (earthAt(x) > y + STEP) return true
        for (b in room.blocks) if (x > b.x0 && x < b.x1 && y + STEP < b.y1 && y + tall > b.y0 && state.stands(b.id)) return true
        return false
    }

    override fun slide(from: Float, to: Float, y: Float, half: Float, tall: Float): Float {
        val dir = if (to >= from) 1f else -1f
        var x = from
        // In short strides, so nothing thin is jumped over
        while (abs(to - x) > 0.0001f) {
            val next = if (abs(to - x) > 0.2f) x + dir * 0.2f else to
            if (blocked(next + dir * half, y, tall)) {
                if (blocked(x + dir * half, y, tall)) return x
                var free = x
                var shut = next
                repeat(6) { val m = (free + shut) * 0.5f; if (blocked(m + dir * half, y, tall)) shut = m else free = m }
                return free
            }
            x = next
        }
        return x
    }

    override fun walk(from: Float, to: Float, y: Float): Float {
        val x = slide(from, to.coerceIn(minX + 0.5f, maxX - 0.5f), y, 0.3f, 1.6f)
        val dir = if (x >= from) 0.35f else -0.35f
        return if (floor(x + dir, y) < y - 0.75f && floor(from + dir, y) >= floor(x + dir, y)) from else x
    }

    override fun edge(x: Float, y: Float): Float {
        var top = earthAt(x)
        for (b in room.blocks) if (x > b.x0 && x < b.x1 && b.y1 > top && b.y0 < y + 1.9f && state.stands(b.id)) top = b.y1
        return top
    }

    override fun ceiling(x: Float, y: Float): Float {
        var low = Float.MAX_VALUE
        for (b in room.blocks) if (x > b.x0 && x < b.x1 && b.y0 >= y + 0.9f && b.y0 < low && state.stands(b.id)) low = b.y0
        return low
    }

    private companion object {
        const val LIP = 0.12f
    }
}

/** What has changed in a room since Kage came in: what is broken, open, lit, and where the moving planks are. */
class RoomState(val room: Room, private val flags: Set<String>) {
    class LivePlank(val plan: Plank) {
        var x0 = plan.x0
        var x1 = plan.x1
        var y = plan.y
        var dx = 0f
        var dy = 0f
        var solid = true
        var clock = 0f
        /** Seconds since somebody stepped on one that gives way, or -1. */
        var weight = -1f
    }

    val planks = room.planks.map(::LivePlank)
    var letThrough: LivePlank? = null
    private var letFor = 0f

    fun has(needs: List<String>) = needs.all { if (it.startsWith("!")) it.drop(1) !in flags else it in flags }

    /** A block with a name is there until something with its name has happened. */
    fun stands(id: String) = id !in flags

    fun dropThrough(p: LivePlank) {
        letThrough = p
        letFor = 0.28f
    }

    fun update(dt: Float, standing: LivePlank?) {
        if (letFor > 0f) {
            letFor -= dt
            if (letFor <= 0f) letThrough = null
        }
        for (p in planks) {
            val on = has(p.plan.needs)
            val goal = p.plan.to
            val x = p.x0
            val y = p.y
            if (goal != null) {
                if (on) p.clock += dt
                // Rests a little at each end
                val s = (0.5f - 0.62f * kotlin.math.cos(p.clock / p.plan.period * 2f * Math.PI.toFloat())).coerceIn(0f, 1f)
                p.x0 = p.plan.x0 + (goal.x - p.plan.x0) * s
                p.x1 = p.x0 + (p.plan.x1 - p.plan.x0)
                p.y = p.plan.y + (goal.y - p.plan.y) * s
                p.solid = true
            } else p.solid = on
            if (p.plan.crumbles && on) {
                if (p === standing && p.weight < 0f) p.weight = 0f
                if (p.weight >= 0f) {
                    p.weight += dt
                    val fall = (p.weight - CRUMBLE).coerceAtLeast(0f)
                    p.y = p.plan.y - 13f * fall * fall
                    p.solid = fall < 0.10f
                    if (p.weight > CRUMBLE + BACK) { p.weight = -1f; p.y = p.plan.y; p.solid = true }
                }
            }
            p.dx = p.x0 - x
            p.dy = p.y - y
        }
    }

    companion object {
        const val CRUMBLE = 0.55f
        const val BACK = 2.4f
    }
}
