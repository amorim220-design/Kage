package com.example.game.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.example.game.assets.GuardianLook
import com.example.game.assets.KageAssetStore
import com.example.game.assets.KageLook
import com.example.game.engine.CombatFx
import com.example.game.engine.KageGameEngine
import com.example.game.engine.SwordCombatController
import com.example.game.model.*
import com.example.ui.theme.*
import kotlin.math.*

/**
 * High-performance 60 FPS Compose Canvas renderer for F01 — Aldeia sem Amanhecer.
 * Renders all 6 real parallax layers (L00-L05), real cut-out sprites (Kage, E01, E02, B01),
 * telegraphed attacks, lightning slash VFX, rain, and dynamic foreground transparency.
 */
@Composable
fun KageWorldCanvas(
    engine: KageGameEngine,
    assets: KageAssetStore,
    frameTick: Long,
    modifier: Modifier = Modifier,
    look: KageLook = assets.kage
) {
    // Reading frameTick binds Compose Canvas redraws directly to our 60fps simulation loop
    val tick = frameTick
    Canvas(modifier = modifier.fillMaxSize()) {
        if (tick < 0L || size.width <= 1f || size.height <= 1f) return@Canvas

        val worldViewHeight = 7.6f
        val ppu = size.height / worldViewHeight
        val worldViewWidth = size.width / ppu
        engine.viewportWorldWidth = worldViewWidth

        val shakeX = if (engine.cameraShake > 0f) {
            sin(engine.worldTime * 75f) * engine.cameraShake * ppu * 0.35f
        } else 0f
        val shakeY = if (engine.cameraShake > 0f) {
            cos(engine.worldTime * 61f) * engine.cameraShake * ppu * 0.25f
        } else 0f
        val fx = engine.fx
        val kickX = shakeX - fx.kickX * ppu
        val kickY = shakeY + fx.kickY * ppu

        val camX = engine.cameraX
        val groundBaseY = size.height * 0.77f

        fun toScreenX(wx: Float): Float = size.width * 0.5f + (wx - camX) * ppu + kickX
        val camY = engine.cameraY
        fun toScreenY(wy: Float): Float = groundBaseY - (wy - camY) * ppu + kickY

        val brightnessFilter = if (engine.highBrightness) {
            ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        1.24f, 0f, 0f, 0f, 18f,
                        0f, 1.24f, 0f, 0f, 20f,
                        0f, 0f, 1.24f, 0f, 24f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        } else null

        // The big hits pull the camera in for an instant, around the fight
        val canvas = drawContext.canvas
        canvas.save()
        if (fx.punch > 0f) {
            drawContext.transform.scale(1f + fx.punch, 1f + fx.punch, Offset(toScreenX(engine.player.x), toScreenY(engine.player.y + 0.9f)))
        }

        // The storm lights the clouds, which leaves the far village dark against them, then the houses and the wet path
        val room = engine.phase?.room?.takeIf { !it.street }
        val inside = room != null && room.theme in RoomPicture.INSIDE
        val rise = if (room == null) 0f else camY
        SceneLife.settle(engine)
        roomPicture.look(engine, ppu, kickX, groundBaseY + kickY)
        val storm = SceneLife.skyLight(engine)
        val bright = engine.highBrightness
        // A picture added on top of itself is the same picture under more light: that is how the sky and the houses flare
        val flare = SceneLife.flare(storm)
        val shrine = if (room == null) shrineBlend(camX) else 0f
        // In a room the far layers are a little taller than the screen, so they can move down when Kage climbs
        val far = if (room == null) 1f else 1.14f
        val sink = (rise * 0.055f * size.height / 7.6f).coerceIn(-0.02f * size.height, 0.13f * size.height)
        // The shrine of the last zone covers the whole sky, so there is no point in painting what is behind it
        if (room != null) drawRect(Color.Black)
        if (shrine < 1f && !inside) {
            // 1. L00 SKY (parallax 0.05), down to where the far village covers it
            fun sky(alpha: Float, blend: BlendMode) = drawTiledParallaxLayer(
                image = assets.l00Sky,
                camX = camX,
                parallax = GameConstants.PARALLAX_L00,
                ppu = ppu,
                tileWorldW = 24f,
                topY = 0f,
                drawHeight = size.height,
                alpha = alpha,
                colorFilter = brightnessFilter,
                keep = if (room == null) 0.56f else 0.75f,
                blend = blend
            )
            sky(1f, BlendMode.SrcOver)
            if (flare > 0.03f) sky((flare * 1.3f).coerceAtMost(1f), BlendMode.Plus)
            SceneLife.sky(this, assets.scene, engine, storm, shrine)

            // 2. L01 DISTANT MOUNTAINS (parallax 0.18), only the peaks over the far village
            drawTiledParallaxLayer(
                image = assets.l01Mountains,
                camX = camX,
                parallax = GameConstants.PARALLAX_L01,
                ppu = ppu,
                tileWorldW = 22f,
                topY = size.height * 0.4311f + sink * 0.7f,
                drawHeight = size.height * 0.3544f,
                alpha = 0.96f,
                colorFilter = brightnessFilter,
                keep = 0.36f
            )

            // 3. L02 MIDGROUND VILLAGE & LANTERNS (parallax 0.35)
            drawTiledParallaxLayer(
                image = assets.l02Midground,
                camX = camX,
                parallax = GameConstants.PARALLAX_L02,
                ppu = ppu,
                tileWorldW = 19.5f,
                topY = -1f - size.height * 0.727f * (far - 1f) + sink,
                drawHeight = size.height * 0.727f * far,
                alpha = 1f,
                colorFilter = brightnessFilter,
                mirrored = false
            )
        }

        if (room != null && !inside) roomPicture.valley(this, -1f - size.height * 0.727f * (far - 1f) + sink + size.height * 0.727f * far * 0.93f)

        // Zone-specific ambient lighting accents (Z02 warm forge glow, Z04 Cracked Bell Shrine backdrop)
        if (room == null) drawZoneAtmosphere(engine, assets, ::toScreenX, ppu, brightnessFilter)
        if (shrine >= 1f) SceneLife.sky(this, assets.scene, engine, storm, shrine)

        // The wet yard that joins the walkable ground to the doorsteps of the houses
        if (!inside) YardFloor.draw(this, assets.yard, camX, ppu, kickX, bright, rise)

        if (room == null) SceneLife.smoke(this, assets.scene, camX, ppu, kickX, engine.worldTime)
        else roomPicture.back(this, engine, assets)

        // 4. L03 NEAR BACKGROUND RUINED HOUSES (parallax 0.65): the village ends where the bell shrine opens
        fun houses(alpha: Float, blend: BlendMode) = drawTiledParallaxLayer(
            image = assets.l03NearBg,
            camX = camX,
            parallax = GameConstants.PARALLAX_L03,
            ppu = ppu,
            tileWorldW = 17.5f,
            topY = -1f - size.height * 0.7525f * (far - 1f) + rise * 0.65f * ppu,
            drawHeight = size.height * 0.7525f * far,
            alpha = alpha,
            colorFilter = brightnessFilter,
            mirrored = false,
            endTile = if (room == null) VILLAGE_LAST_TILE else Int.MAX_VALUE,
            endImage = assets.l03End,
            blend = blend
        )
        if (room == null || room.theme == "rua") {
            houses(1f, BlendMode.SrcOver)
            if (flare > 0.03f) houses(flare, BlendMode.Plus)
        }

        SceneLife.moonlight(this, assets.scene, camX, engine.worldTime, storm)

        // Fires, lamps and low mist between the houses and the path
        SceneLife.yard(this, assets.scene, camX, ppu, kickX, engine.worldTime, rise, mist = !inside)

        // 5. L04 PLAYABLE GROUND TERRAIN (parallax 1.00) + deep sub-earth fill
        if (room != null) roomPicture.ground(this, engine, assets, storm) else drawPlayableTerrainL04(
            terrain = assets.l04Terrain,
            reverse = assets.l04Reverse,
            camX = camX,
            ppu = ppu,
            groundBaseY = groundBaseY + kickY,
            shakeX = kickX,
            colorFilter = brightnessFilter,
            storm = storm
        )

        if (room == null) SceneLife.puddles(this, assets.scene, engine, ppu, storm, ::toScreenX, ::toScreenY)

        // World Props: R01 Registro Scroll, Z04 Checkpoint Shrine, Boss Arena Barriers
        if (room != null) roomPicture.things(this, engine, assets, front = false) else {
            drawWorldProps(engine, assets, ::toScreenX, ::toScreenY, ppu)
            if (engine.phase != null) roomPicture.things(this, engine, assets, front = false)
        }
        if (!inside) SceneLife.air(this, engine, camX, ppu, engine.worldTime, ::toScreenX, ::toScreenY)

        drawFxFlashes(fx, assets.vfx, behind = true, ::toScreenX, ::toScreenY, ppu)

        Bodies.updateFight(engine)
        warnings.clear()
        // 6. ACTORS (Enemies, Boss B01, Kage) — real cut-out sprites with crisp legibility
        for (e in engine.enemies) {
            if (e.behavior == EnemyBehavior.DEAD && e.deathTimer > 3.5f && e.type != EnemyType.B01_ASH_GUARDIAN) continue
            drawEnemy(e, engine, assets, ::toScreenX, ::toScreenY, ppu, engine.worldTime)
        }

        drawGhosts(fx, assets, look, ::toScreenX, ::toScreenY, ppu)
        drawKage(engine.player, engine, assets, look, ::toScreenX, ::toScreenY, ppu, engine.worldTime)

        if (room != null) roomPicture.things(this, engine, assets, front = true)
        else SceneLife.grass(this, assets.scene, camX, ppu, engine.worldTime, ::toScreenX, ::toScreenY)

        // 7. PROJECTILES & COMBAT VFX
        warnings.draw(this, assets.vfx, ppu, engine.worldTime)
        drawProjectiles(engine.projectiles, assets.vfx, assets.guardian, ::toScreenX, ::toScreenY, ppu, engine.worldTime)
        drawFxSwings(fx, assets.vfx, ::toScreenX, ::toScreenY, ppu)
        drawFxFlashes(fx, assets.vfx, behind = false, ::toScreenX, ::toScreenY, ppu)
        drawFxSparks(fx, ::toScreenX, ::toScreenY, ppu)
        drawVfxEvents(engine.vfxList, ::toScreenX, ::toScreenY, ppu)

        SceneLife.sparks(this, assets.vfx, camX, rise, ppu, engine.worldTime, ::toScreenX, ::toScreenY)

        // 8. RAIN STREAKS (light atmospheric rain from F01 Aldeia sem Amanhecer)
        if (!inside) drawRainStreaks(engine.worldTime, camX)

        // 9. L05 FOREGROUND (parallax 1.12) with dynamic combat transparency (KAGE_01 Section 8)
        // The big trees stand where one picture meets the next: when Kage walks behind one, it thins out enough to show the figure
        val along = (camX * GameConstants.PARALLAX_L05 + engine.player.x - camX) / FOREGROUND_TILE
        val toTree = abs(along - kotlin.math.round(along)) * FOREGROUND_TILE
        val clear = ((toTree - 2.2f) / 2.4f).coerceIn(0f, 1f)
        val fgAlpha = if (engine.isInCombat() || engine.bossArenaLocked) 0.24f else 0.24f + 0.38f * clear * clear * (3f - 2f * clear)
        if (!inside) drawTiledParallaxLayer(
            image = assets.l05Foreground,
            camX = camX,
            parallax = GameConstants.PARALLAX_L05,
            ppu = ppu,
            tileWorldW = FOREGROUND_TILE,
            topY = 0f,
            drawHeight = size.height * 1.03f,
            alpha = fgAlpha,
            colorFilter = brightnessFilter,
            parts = FOREGROUND_PARTS,
            mirrored = false
        )
        canvas.restore()
        if (!bright) SceneLife.lens(this, assets.scene)
        SceneLife.bars(this, engine)
        engine.phase?.let { roomPicture.fade(this, it) }
    }
}

private fun DrawScope.drawTiledParallaxLayer(
    image: ImageBitmap,
    camX: Float,
    parallax: Float,
    ppu: Float,
    tileWorldW: Float,
    topY: Float,
    drawHeight: Float,
    alpha: Float,
    colorFilter: ColorFilter?,
    mirrored: Boolean = true, // false for the pictures whose right edge goes on at their left edge
    endTile: Int = Int.MAX_VALUE, // the layer stops after this tile,
    endImage: ImageBitmap = image, // which may have a picture of its own, narrower
    parts: List<IntRect>? = null, // only these blocks of the picture, for the ones with large empty areas
    blend: BlendMode = BlendMode.SrcOver,
    keep: Float = 1f // how much of the picture is painted, from the top; the rest is behind other layers
) {
    val tilePxW = tileWorldW * ppu
    val scrollPx = camX * parallax * ppu
    val firstTile = floor((scrollPx - size.width * 0.6f) / tilePxW).toInt() - 1
    val lastTile = ceil((scrollPx + size.width * 1.2f) / tilePxW).toInt() + 1

    val dstH = (drawHeight * keep).toInt().coerceAtLeast(1)
    // Solid layers overlap by 2px so no gap shows; on see-through ones the overlap itself would be a line
    val overlap = if (alpha < 1f) 0 else 2
    val dstY = topY.toInt()

    for (tileIdx in firstTile..lastTile) {
        val leftX = floor(tileIdx * tilePxW - scrollPx + size.width * 0.5f)
        val dstW = floor((tileIdx + 1) * tilePxW - scrollPx + size.width * 0.5f).toInt() - leftX.toInt() + overlap
        if (leftX + dstW < -40f || leftX > size.width + 40f) continue
        if (tileIdx > endTile) break
        val picture = if (tileIdx == endTile) endImage else image
        fun paint() {
            if (parts == null) {
                drawImage(
                    image = picture,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(picture.width, (picture.height * keep).toInt()),
                    dstOffset = IntOffset(leftX.toInt(), dstY),
                    dstSize = IntSize(dstW * picture.width / image.width, dstH),
                    alpha = alpha,
                    colorFilter = colorFilter,
                    blendMode = blend
                )
            } else for (r in parts) {
                val x0 = dstW * r.left / PART_COLS; val x1 = dstW * r.right / PART_COLS
                val y0 = dstH * r.top / PART_ROWS; val y1 = dstH * r.bottom / PART_ROWS
                val sx = picture.width / PART_COLS; val sy = picture.height / PART_ROWS
                drawImage(
                    image = picture,
                    srcOffset = IntOffset(r.left * sx, r.top * sy),
                    srcSize = IntSize(r.width * sx, r.height * sy),
                    dstOffset = IntOffset(leftX.toInt() + x0, dstY + y0),
                    dstSize = IntSize(x1 - x0, y1 - y0),
                    alpha = alpha,
                    colorFilter = colorFilter,
                    blendMode = blend
                )
            }
        }
        if (!mirrored || (tileIdx and 1) == 0) paint()
        else withTransform({
            scale(scaleX = -1f, scaleY = 1f, pivot = Offset(leftX + dstW * 0.5f, dstY + dstH * 0.5f))
        }) { paint() }
    }
}

private const val FOREGROUND_TILE = 17.0f
private const val PART_COLS = 16
private const val PART_ROWS = 8

/** Where the foreground picture has something painted: its empty middle would cost the phone the same as the trees. */
private val FOREGROUND_PARTS = listOf(
    IntRect(0, 0, 6, 3), IntRect(9, 0, 16, 3),
    IntRect(0, 3, 4, 4), IntRect(12, 3, 16, 4),
    IntRect(0, 4, 2, 6), IntRect(13, 4, 16, 6),
    IntRect(0, 6, 3, 7), IntRect(12, 6, 16, 7),
    IntRect(0, 7, 5, 8), IntRect(9, 7, 16, 8)
)

private fun DrawScope.drawZoneAtmosphere(
    engine: KageGameEngine,
    assets: KageAssetStore,
    toScreenX: (Float) -> Float,
    ppu: Float,
    colorFilter: ColorFilter?
) {
    // Z02 Rua dos Ferreiros: warm copper forge glow behind the street
    val forgeCenter = toScreenX(34f)
    val forgeReach = size.height * 0.68f
    if (forgeCenter > -forgeReach && forgeCenter < size.width + forgeReach) { // only as far as the glow goes
        drawRect(
            topLeft = Offset(forgeCenter - forgeReach, 0f),
            size = Size(forgeReach * 2f, size.height),
            brush = Brush.radialGradient(
                colors = listOf(KageCopper.copy(alpha = 0.24f), KageAmber.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(forgeCenter, size.height * 0.64f),
                radius = forgeReach
            )
        )
    }

    // Z04 Santuário do Sino: blend the iconic real Cracked Bronze Bell artwork (F01-Z04_A) into the arena backdrop!
    // The shrine stands far behind the end of the village and moves a little with the camera.
    val arenaBlend = shrineBlend(engine.cameraX)
    if (arenaBlend > 0.01f) {
        val bellArt = assets.shrineArt
        val w = size.width * 1.30f
        val drift = ((SHRINE_X - engine.cameraX) * 0.12f * ppu).coerceIn(-size.width * 0.15f, size.width * 0.15f)
        drawImage(
            image = bellArt,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bellArt.width, bellArt.height), // without what the yard covers
            dstOffset = IntOffset((drift - size.width * 0.15f).toInt(), (-size.height * 0.06f).toInt()),
            dstSize = IntSize(w.toInt(), (size.height * 1.2f * 0.66f).toInt()),
            alpha = arenaBlend,
            colorFilter = colorFilter
        )
    }
}

private const val SHRINE_X = 85f
private const val VILLAGE_LAST_TILE = 2
private val warnings = EnemyWarnings()
private val roomPicture = RoomPicture()

private fun shrineBlend(camX: Float) = ((camX - 65f) / 8f).coerceIn(0f, 1f)

private fun DrawScope.drawPlayableTerrainL04(
    terrain: ImageBitmap,
    reverse: ImageBitmap,
    camX: Float,
    ppu: Float,
    groundBaseY: Float,
    shakeX: Float,
    colorFilter: ColorFilter?,
    storm: Float
) {
    // Deep muddy slate sub-layer below terrain so bottom of screen is solid even on tall screens
    drawRect(
        color = Color(0xFF070A0E),
        topLeft = Offset(0f, groundBaseY + ppu * 0.35f),
        size = Size(size.width, (size.height - groundBaseY).coerceAtLeast(0f))
    )

    val tileW = GameConstants.L04_TILE_WIDTH * ppu
    val tileH = 9.0f * ppu // Matches GameConstants.groundElevationAt scale factor!
    // Surface reference is normY = 0.465f -> aligns exactly with groundBaseY
    // The pictures have only the rows with earth in them: painting the empty ones would cost the phone the same
    val dstY = (groundBaseY - 0.465f * tileH + tileH * 3 / 8).toInt()
    val dstW = ceil(tileW).toInt() + 2
    val dstH = ceil(tileH / 3).toInt()

    val minWorldX = camX - (size.width / ppu) * 0.7f
    val maxWorldX = camX + (size.width / ppu) * 0.7f
    val startTile = floor(minWorldX / GameConstants.L04_TILE_WIDTH).toInt().coerceAtLeast(0)
    val endTile = ceil(maxWorldX / GameConstants.L04_TILE_WIDTH).toInt()

    // Every second one is the same path seen the other way round, over other rocks
    for (tileIdx in startTile..endTile) {
        val picture = if ((tileIdx and 1) == 0) terrain else reverse
        val screenLeft = size.width * 0.5f + (tileIdx * GameConstants.L04_TILE_WIDTH - camX) * ppu + shakeX
        if (screenLeft > size.width || screenLeft + dstW < 0f) continue
        drawImage(
            image = picture,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(picture.width, picture.height),
            dstOffset = IntOffset(screenLeft.toInt(), dstY),
            dstSize = IntSize(dstW, dstH),
            colorFilter = colorFilter
        )
    }

    // Subtle moonlit wet-road sheen line along the walkable path for crisp contrast under characters
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, KageElectricCyan.copy(alpha = 0.08f + 0.16f * storm), Color.Transparent),
            startY = groundBaseY - ppu * 0.35f,
            endY = groundBaseY + ppu * 0.55f
        ),
        topLeft = Offset(0f, groundBaseY - ppu * 0.35f),
        size = Size(size.width, ppu * 0.9f)
    )
}

private fun DrawScope.drawWorldProps(
    engine: KageGameEngine,
    assets: KageAssetStore,
    toScreenX: (Float) -> Float,
    toScreenY: (Float) -> Float,
    ppu: Float
) {
    fun ground(x: Float) = toScreenY(GameConstants.groundElevationAt(x))
    val time = engine.worldTime
    if (!engine.r01Collected && engine.phase == null) {
        SceneLife.scroll(this, assets.scene, assets.vfx, toScreenX(GameConstants.R01_WORLD_X), ground(GameConstants.R01_WORLD_X), ppu, time)
    }
    if (engine.phase == null) SceneLife.shrine(this, assets.scene, assets.vfx, toScreenX(GameConstants.CHECKPOINT_X), ground(GameConstants.CHECKPOINT_X), ppu, time, engine.checkpointReached, engine.checkpointLitAt)
    if (engine.bossArenaLocked) {
        SceneLife.barrier(this, assets.scene, assets.vfx, toScreenX(GameConstants.BOSS_ARENA_MIN_X), ground(GameConstants.BOSS_ARENA_MIN_X), ppu, time)
        SceneLife.barrier(this, assets.scene, assets.vfx, toScreenX(GameConstants.BOSS_ARENA_MAX_X), ground(GameConstants.BOSS_ARENA_MAX_X), ppu, time)
    }
}

private fun DrawScope.drawKage(
    p: PlayerState,
    engine: KageGameEngine,
    assets: KageAssetStore,
    look: KageLook,
    toScreenX: (Float) -> Float,
    toScreenY: (Float) -> Float,
    ppu: Float,
    worldTime: Float
) {
    val sx = toScreenX(p.x)
    val feetY = toScreenY(p.y)
    val groundY = toScreenY(p.floorY)

    // Where the feet touch: small and soft, along the slope. The body lays its own shadow besides
    val altitude = (p.y - p.floorY).coerceAtLeast(0f)
    contactShadow(assets.vfx.soft, sx, groundY, slopeAt(engine, p.x, p.floorY), ppu, 1.15f * (1f - altitude * 0.22f).coerceIn(0.35f, 1f), 0.62f * (1f - altitude * 0.30f).coerceIn(0.25f, 1f))

    // A breath of light behind Kage keeps the figure readable on a small screen
    softLight(assets.vfx.soft, sx, feetY - ppu * 0.95f, ppu * 2.9f, ppu * 2.9f, 0.13f + 0.03f * Bodies.fight, HALO_KAGE, BlendMode.SrcOver)

    // The heal: a green light that starts at the ground and climbs past the head as it goes out
    val heal = engine.fx
    if (heal.healFor > 0f) {
        val t = heal.healAge / heal.healFor
        val k = (t / 0.15f).coerceAtMost(1f) * ((1f - t) / 0.45f).coerceAtMost(1f)
        val hx = toScreenX(heal.healX)
        val hy = toScreenY(heal.healY)
        softLight(assets.vfx.soft, hx, hy - ppu * 0.05f, ppu * 3.2f, ppu * 1.0f, 0.80f * k, HALO_HEAL)
        softLight(assets.vfx.soft, hx, hy - ppu * (0.45f + 1.15f * t), ppu * 2.6f, ppu * (2.2f + 1.9f * t), 0.62f * k, HALO_HEAL)
    }

    val pose = kagePose
    if (!pose.setAttack(p.action, p.moveTime, look)) {
        if (p.flipTimer > 0f) {
            // Turns over once in the air after bouncing off an enemy
            val t = 1f - p.flipTimer / SwordCombatController.FLIP_SEC
            pose.set(if (t < 0.12f) look.atk3[1] else look.jump[2], 48f + 312f * t * (2f - t), spin = true)
        } else pose.set(selectKageSprite(p, look))
    }
    val body = Bodies.kage(engine)
    body.driveKage(p, pose, look, engine.fx.bodyTime)

    val blinkAlpha = if (p.invulnTimer > 0f && !engine.won && p.action != KageAction.DASH && p.action != KageAction.AXE_SLAM && ((worldTime * 24f).toInt() % 2 == 0)) {
        0.55f
    } else 1f

    // The blue of the lightning is only for who carries it; plain steel gets a touch of warm light
    val charged = engine.style.charge > 0
    val glow = if (charged) KageElectricCyan else STEEL_LIGHT
    val tint = when {
        p.action == KageAction.PARRY_GUARD || p.action == KageAction.PARRY_DEFLECT ||
            p.action == KageAction.COUNTER_RIPOSTE || p.action == KageAction.DASH_STRIKE -> glow.copy(alpha = if (charged) 0.28f else 0.14f)
        p.action == KageAction.PHANTOM_CUT && p.moveTime < GameConstants.PHANTOM_TRAVEL -> glow.copy(alpha = if (charged) 0.80f else 0.45f)
        charged && (p.action == KageAction.THUNDER_THRUST || p.action == KageAction.THUNDER_FINISH) -> KageElectricCyan.copy(alpha = 0.22f)
        !charged && p.action == KageAction.HEAVY_SLASH -> KageAmber.copy(alpha = 0.12f)
        p.action == KageAction.HURT -> KageDangerRed.copy(alpha = 0.42f)
        else -> Color.Transparent
    }

    // Heavy slash charge aura during windup
    if (p.action == KageAction.HEAVY_SLASH) {
        val progress = 1f - (p.actionTimer / 0.46f)
        if (p.moveTime < 0.12f) {
            val chargeR = ppu * (0.45f + progress * 1.8f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (charged) listOf(KageElectricCyan.copy(alpha = 0.40f), KageElectricCyan.copy(alpha = 0.18f), Color.Transparent) else listOf(KageAmber.copy(alpha = 0.22f), KageAmber.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(sx, feetY - ppu * 1.15f),
                    radius = chargeR
                ),
                radius = chargeR,
                center = Offset(sx, feetY - ppu * 1.15f)
            )
        }
    }

    drawBody(body, engine, p.x, GameConstants.KAGE_HEIGHT, sx, feetY, groundY - feetY, ppu, blinkAlpha, if (tint.alpha == 0f) 0 else tint.toArgb(), KAGE_RIM, 0.26f + 0.74f * Bodies.fight, 0.60f + 0.40f * Bodies.fight, p.floorY) // the hero is never lost in the dark, fight or no fight

    // Parry active window bright cyan guard arc
    if (p.action == KageAction.PARRY_GUARD) {
        val elapsed = GameConstants.PARRY_HOLD_MAX - p.actionTimer
        val isPerfectWindow = elapsed <= GameConstants.PARRY_WINDOW
        val guardColor = if (isPerfectWindow) KageElectricCyan else KageAmber
        val dir = if (p.facingRight) 1f else -1f
        drawArc(
            color = guardColor.copy(alpha = if (isPerfectWindow) 0.92f else 0.52f),
            startAngle = if (p.facingRight) -65f else 115f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(sx + dir * ppu * 0.15f - ppu * 0.65f, feetY - ppu * 1.55f),
            size = Size(ppu * 1.3f, ppu * 1.3f),
            style = Stroke(width = if (isPerfectWindow) 7f else 4f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.contactShadow(soft: ImageBitmap, sx: Float, groundY: Float, slope: Float, ppu: Float, width: Float, alpha: Float) {
    withTransform({ rotate(atan(slope) * 57.2958f, Offset(sx, groundY)) }) {
        softLight(soft, sx, groundY + 0.02f * ppu, width * ppu, 0.26f * ppu, alpha, CONTACT, BlendMode.SrcOver)
    }
}

private val kagePose = KagePose()
private val ghostPose = KagePose()

private fun DrawScope.drawKagePose(pose: KagePose, tall: Float, sx: Float, feetY: Float, ppu: Float, facingRight: Boolean, alpha: Float, tint: ColorFilter?) {
    // Standing, Kage is [tall] px in any drawing of the version, feet 8/174 of that over its bottom -> 1.75 world units
    val sprite = pose.sprite
    val spriteWorldH = GameConstants.KAGE_HEIGHT * (sprite.height / tall)
    val drawH = (spriteWorldH * ppu).toInt()
    val drawW = (spriteWorldH * (sprite.width.toFloat() / sprite.height.toFloat()) * ppu).toInt()
    val dir = if (facingRight) 1f else -1f
    val cx = sx + dir * pose.shift * ppu
    val cy = feetY - pose.lift * ppu
    val left = (cx - drawW * 0.5f).toInt()
    val top = (cy - drawH + (8f * tall / 174f / sprite.height) * drawH).toInt()
    val right = facingRight != pose.mirror
    if (pose.lean == 0f) {
        drawSpriteOriented(sprite, left, top, drawW, drawH, right, alpha, tint)
        return
    }
    withTransform({
        rotate(pose.lean * dir, Offset(cx, if (pose.spin) cy - ppu * 0.92f else cy))
    }) {
        drawSpriteOriented(sprite, left, top, drawW, drawH, right, alpha, tint)
    }
}

/** Fading electric copies left behind by the strongest cuts. */
private fun DrawScope.drawGhosts(fx: CombatFx, assets: KageAssetStore, look: KageLook, toScreenX: (Float) -> Float, toScreenY: (Float) -> Float, ppu: Float) {
    for (g in fx.ghosts) {
        if (!ghostPose.setAttack(g.action, g.moveTime, look)) ghostPose.set(if (g.action == KageAction.DASH) look.dash[if (g.moveTime > 0f) 1 else 0] else look.stance)
        val left = 1f - g.age / g.duration
        if (g.dash) {
            // The dash leaves Kage behind: the figure itself, armour and all, turned into blue light that thins out
            val sx = toScreenX(g.x)
            val sy = toScreenY(g.y)
            if (fx.charge > 0) softLight(assets.vfx.soft, sx, sy - 0.85f * ppu, 1.9f * ppu, 2.2f * ppu, 0.26f * left, HALO_KAGE)
            // Without lightning only a grey blur stays behind
            drawKagePose(ghostPose, look.tall, sx, sy, ppu, g.right, (if (fx.charge > 0) 0.78f else 0.42f) * left, if (fx.charge > 0) GHOST_LIGHT else GHOST_STEEL)
        } else drawKagePose(ghostPose, look.tall, toScreenX(g.x), toScreenY(g.y), ppu, g.right, (if (fx.charge > 0) 0.45f else 0.30f) * left, if (fx.charge > 0) GHOST_TINT else GHOST_STEEL)
    }
}

/** Light and shade of the drawing kept, its colours replaced by blue ones. */
private val GHOST_LIGHT = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    0.16f, 0.30f, 0.06f, 0f, 14f,
    0.40f, 0.78f, 0.16f, 0f, 74f,
    0.44f, 0.86f, 0.18f, 0f, 138f,
    0f, 0f, 0f, 1f, 0f
)))
private val GHOST_STEEL = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    0.35f, 0.50f, 0.10f, 0f, 22f,
    0.35f, 0.50f, 0.10f, 0f, 24f,
    0.35f, 0.52f, 0.12f, 0f, 30f,
    0f, 0f, 0f, 1f, 0f
)))
private val GHOST_TINT = ColorFilter.tint(KageElectricCyan, BlendMode.SrcAtop)
private const val BOSS_HIT_TINT = 0x18FFFFFF       // so large a body only needs a hint of it
private val KAGE_RIM = 0xFFA6CBEA.toInt()
private val ENEMY_RIM = 0xFFC9B49A.toInt()
private val CONTACT = lightTint(Color.Black)
private val HARD_RIM = 0xFFE0A050.toInt()
private val NIGHTMARE_RIM = 0xFFE0523A.toInt()
private val WARN_RIM = 0xFFFF5A24.toInt()
private val HALO_KAGE = lightTint(KageElectricCyan)
private val STEEL_LIGHT = Color(0xFFE8E4DA)
private val HALO_HEAL = lightTint(Color(0xFF3CF08A))
private val HALO_VIOLET = lightTint(KageVoidViolet)
private val HALO_AMBER = lightTint(KageAmber)
private val HALO_WARN = lightTint(Color(0xFFFF6A2E))
private const val HIT_TINT = 0x30FFF2E6
/** Its drawings: 462 pixels to the feet, 359 of them standing. */
private const val E03_UNIT = GameConstants.E03_HEIGHT / 359f

/** Turns of the run in a second: today's eight drawings at 13 a second. */
private const val RUN_CYCLE = 13f / 8f

private fun selectKageSprite(p: PlayerState, look: KageLook): ImageBitmap {
    look.frame(p)?.let { return it }
    return when (p.action) {
        KageAction.IDLE -> {
            if (p.outOfCombatTimer < 2.5f) look.stance
            else look.idle[((p.animTimer * 3.5f).toInt()) % look.idle.size]
        }
        KageAction.RUN -> look.run[((p.animTimer * RUN_CYCLE * look.run.size).toInt()) % look.run.size]
        KageAction.JUMP_RISE -> if (p.vy > 7.0f) look.jump[1] else look.jump[2]
        KageAction.JUMP_APEX -> look.jump[3]
        KageAction.JUMP_FALL -> look.jump[4]
        KageAction.LAND -> look.jump[5]
        KageAction.DASH -> {
            val progress = 1f - (p.actionTimer / GameConstants.DASH_DURATION)
            if (progress < 0.22f) look.dash[0] else look.dash[1]
        }
        KageAction.POWER_SLASH -> {
            val idx = ((1f - p.actionTimer / GameConstants.P01_DURATION) * 4f).toInt().coerceIn(0, 3)
            look.atk3[idx]
        }
        KageAction.PARRY_GUARD -> {
            val elapsed = GameConstants.PARRY_HOLD_MAX - p.actionTimer
            if (elapsed < 0.05f) look.parry[0] else look.parry[1]
        }
        KageAction.PARRY_DEFLECT -> look.parry[2]
        KageAction.HEAL -> look.jump[0]
        KageAction.HURT -> look.parry[0]
        KageAction.DEAD -> look.jump[5]
        else -> look.stance          // sword moves have their own poses
    }
}

private fun DrawScope.drawEnemy(
    e: EnemyEntity,
    engine: KageGameEngine,
    assets: KageAssetStore,
    toScreenX: (Float) -> Float,
    toScreenY: (Float) -> Float,
    ppu: Float,
    worldTime: Float
) {
    val sx = toScreenX(e.x)
    val margin = ppu * if (e.type == EnemyType.B01_ASH_GUARDIAN) 4f else 2.2f
    if (sx < -margin || sx > size.width + margin) return
    val feetY = toScreenY(e.y)

    val isBoss = e.type == EnemyType.B01_ASH_GUARDIAN
    val shadowW = if (isBoss) 2.9f else if (e.type.heavy) 1.75f else 1.15f
    val deadAlpha = if (e.behavior == EnemyBehavior.DEAD && !isBoss) (1f - e.deathTimer / 3.5f).coerceIn(0f, 1f) else 1f

    val groundY = toScreenY(e.floorY)
    contactShadow(assets.vfx.soft, sx, groundY, slopeAt(engine, e.x, e.floorY), ppu, shadowW, 0.62f * deadAlpha * (1f - (groundY - feetY) / ppu * 0.30f).coerceIn(0.25f, 1f))

    // Subtle enemy silhouette backlight so dark enemies stand out cleanly from the village ruins
    val warning = e.behavior == EnemyBehavior.TELEGRAPH
    val halo = when {
        isBoss && e.behavior == EnemyBehavior.STAGGER -> HALO_AMBER
        warning || (isBoss && e.bossPhase == 2) -> HALO_WARN
        else -> HALO_VIOLET
    }
    val haloAlpha = when (halo) {
        HALO_AMBER -> 0.55f
        HALO_WARN -> if (warning) 0.42f else 0.20f
        else -> 0.10f
    }
    val haloW = ppu * (if (isBoss) 5.4f else 2.0f)
    // The street's enemies only get it as a warning: there may be five of them, and the rim is enough to see them
    if ((isBoss && e.behavior != EnemyBehavior.DEAD) || warning) softLight(assets.vfx.soft, sx, feetY - ppu * (if (isBoss) 2.0f else 0.95f), haloW, haloW, haloAlpha * deadAlpha, halo, BlendMode.SrcOver)

    val body = Bodies.enemy(engine, e)
    if (isBoss) {
        val drawing = assets.guardian.of(e)
        body.driveEnemy(e, drawing, assets.guardian.shapes, engine.fx.bodyTime, GuardianLook.UNIT, assets.guardian.flows)
    } else {
        val drawing = selectEnemySprite(e, assets)
        body.driveEnemy(e, drawing, assets.shapes, engine.fx.bodyTime, if (e.type.heavy) E03_UNIT else 2.15f / drawing.height)
    }
    val tint = if (e.hitFlashTimer <= 0f) 0 else if (isBoss) BOSS_HIT_TINT else HIT_TINT
    val shake = if (e.flinch > 0f) sin(worldTime * 160f) * (e.flinch / 0.20f).coerceAtMost(1f) * ppu * (if (isBoss) 0.02f else 0.04f) else 0f
    // Getting ready to strike, the whole edge of the body turns red hot
    // Otherwise the light on its edge tells how dangerous it is in this mode
    val rim = if (warning) WARN_RIM else when (engine.difficulty) {
        Difficulty.EASY -> ENEMY_RIM
        Difficulty.MEDIUM -> HARD_RIM
        Difficulty.HARD -> NIGHTMARE_RIM
    }
    drawBody(body, engine, e.x, if (isBoss) GameConstants.B01_HEIGHT else if (e.type.heavy) GameConstants.E03_HEIGHT else GameConstants.KAGE_HEIGHT, sx + shake, feetY, groundY - feetY, ppu, deadAlpha, tint, rim, if (e.behavior == EnemyBehavior.DEAD) 0f else if (warning) 1.3f else Bodies.fight, floor = e.floorY)
    warnings.note(e, sx + shake, feetY, ppu)

    // Floating compact HP bar for non-boss enemies when damaged
    if (!isBoss && e.behavior != EnemyBehavior.DEAD && e.hp < e.maxHp) {
        val barW = ppu * 1.15f
        val barH = 8f
        val barX = sx - barW * 0.5f
        val barY = feetY - ppu * (if (e.type.heavy) 2.65f else 2.05f)
        drawRect(color = KageGraphiteDeep.copy(alpha = 0.85f), topLeft = Offset(barX - 2f, barY - 2f), size = Size(barW + 4f, barH + 4f))
        drawRect(
            color = KageCopper,
            topLeft = Offset(barX, barY),
            size = Size(barW * (e.hp.toFloat() / e.maxHp).coerceIn(0f, 1f), barH)
        )
    }
}

/**
 * The drawing under each reaction. The springs in BodyMotion do the bending; this only picks the
 * drawing that starts closest, and steps back or gets up with the ones the enemy walks with.
 */
private fun selectEnemySprite(e: EnemyEntity, assets: KageAssetStore): ImageBitmap {
    if (e.type == EnemyType.E03_COAL_BELLY) return assets.e03.getValue(
        when (e.behavior) {
            // One drawing of the step: between two of them it stands, which suits how heavily it walks
            EnemyBehavior.APPROACH, EnemyBehavior.RETREAT -> if (e.far > 0f || (e.animTimer * 2.6f).toInt() % 2 == 0) "idle" else "walk"
            EnemyBehavior.TELEGRAPH -> "windup"
            EnemyBehavior.ATTACK -> "attack"
            EnemyBehavior.RECOVER -> if (e.since < 0.28f) "attack" else "recover"
            EnemyBehavior.STAGGER -> if (e.reactAge < 0.16f) "hit" else "stagger"
            EnemyBehavior.HURT -> if (e.downTimer > 0f) "stagger" else "hit"
            EnemyBehavior.DEAD -> if (e.deathTimer < 0.20f) "stagger" else "dead"
            EnemyBehavior.IDLE -> "idle"
        }
    )
    val blow = e.type != EnemyType.B01_ASH_GUARDIAN && (e.behavior == EnemyBehavior.HURT || e.behavior == EnemyBehavior.STAGGER)
    val ash = e.type == EnemyType.E01_ASH_WANDERER
    if (blow) {
        val height = e.y - e.floorY
        if (e.downTimer > 0f) return if (e.downTimer > 0.12f) (if (ash) assets.e01Dead else assets.e02Dead) else (if (ash) assets.e01Stagger else assets.e02Stagger)
        // Stumbles back a couple of steps after a strong push
        if (height < 0.1f && e.reactAge > 0.13f && abs(e.vx) > 0.9f) {
            val step = (e.reactAge * 9f).toInt() % 2
            return if (ash) assets.e01Walk[step] else if (step == 0) assets.e02Walk else assets.e02Stagger
        }
        return if (ash) when (e.react) {
            HitReact.HEAD_BACK -> assets.e01Walk[0]
            HitReact.CRUSHED -> assets.e01Stagger
            HitReact.DOUBLED -> assets.e01Hit
            HitReact.TWISTED -> assets.e01Walk[1]
            HitReact.ON_HANDS -> if (e.reactAge < 0.22f) assets.e01Dead else assets.e01Stagger
            HitReact.ARCHED -> assets.e01Idle
            HitReact.TUMBLING -> assets.e01Hit
        } else when (e.react) {
            HitReact.HEAD_BACK, HitReact.ARCHED -> assets.e02Hit
            HitReact.CRUSHED, HitReact.DOUBLED -> assets.e02Stagger
            HitReact.TWISTED -> assets.e02Walk
            HitReact.ON_HANDS -> if (e.reactAge < 0.22f) assets.e02Dead else assets.e02Stagger
            HitReact.TUMBLING -> assets.e02Hit
        }
    }
    // The last blow is taken like the others before the body goes down
    if (e.behavior == EnemyBehavior.DEAD && e.type != EnemyType.B01_ASH_GUARDIAN) {
        val flying = e.y > e.floorY + 0.15f
        val kneels = e.react == HitReact.CRUSHED || e.react == HitReact.DOUBLED || e.react == HitReact.TWISTED
        return when {
            flying -> if (ash) assets.e01Hit else assets.e02Hit
            e.deathTimer < 0.16f && kneels -> if (ash) assets.e01Stagger else assets.e02Stagger
            ash -> assets.e01Dead
            else -> assets.e02Dead
        }
    }
    return when (e.type) {
        EnemyType.E01_ASH_WANDERER -> when (e.behavior) {
            EnemyBehavior.APPROACH, EnemyBehavior.RETREAT -> assets.e01Walk[((e.animTimer * 5f).toInt()) % 2]
            EnemyBehavior.TELEGRAPH -> assets.e01Windup
            EnemyBehavior.ATTACK -> assets.e01Attack
            else -> assets.e01Idle
        }
        EnemyType.E02_PAPER_WATCHER -> when (e.behavior) {
            EnemyBehavior.APPROACH, EnemyBehavior.RETREAT -> if (((e.animTimer * 4f).toInt()) % 2 == 0) assets.e02Walk else assets.e02Idle
            EnemyBehavior.TELEGRAPH -> assets.e02Aim
            EnemyBehavior.ATTACK -> assets.e02Shoot
            EnemyBehavior.RECOVER -> assets.e02Reload
            else -> assets.e02Idle
        }
        EnemyType.B01_ASH_GUARDIAN -> assets.guardian.of(e)
        EnemyType.E03_COAL_BELLY -> assets.e03.getValue("idle")
    }
}

private fun DrawScope.drawSpriteOriented(
    image: ImageBitmap,
    left: Int,
    top: Int,
    width: Int,
    height: Int,
    facingRight: Boolean,
    alpha: Float,
    colorFilter: ColorFilter?
) {
    if (facingRight) {
        drawImage(
            image = image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(image.width, image.height),
            dstOffset = IntOffset(left, top),
            dstSize = IntSize(width, height),
            alpha = alpha,
            colorFilter = colorFilter
        )
    } else {
        withTransform({
            scale(scaleX = -1f, scaleY = 1f, pivot = Offset(left + width * 0.5f, top + height * 0.5f))
        }) {
            drawImage(
                image = image,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(image.width, image.height),
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(width, height),
                alpha = alpha,
                colorFilter = colorFilter
            )
        }
    }
}

private fun DrawScope.drawProjectiles(
    projectiles: List<ProjectileEntity>,
    sheets: CombatSheets,
    guardian: GuardianLook,
    toScreenX: (Float) -> Float,
    toScreenY: (Float) -> Float,
    ppu: Float,
    worldTime: Float
) {
    for (proj in projectiles) {
        val sx = toScreenX(proj.x)
        val sy = toScreenY(proj.y)
        val dir = if (proj.vx >= 0f) 1f else -1f

        when (proj.kind) {
            ProjectileKind.E02_ARROW -> {
                // The shaft in front and a tail of burning paper behind it
                val w = ppu * 2.55f
                val h = w * sheets.arrow.height / sheets.arrow.width
                softLight(sheets.soft, sx, sy, ppu * 1.5f, ppu * 0.8f, 0.45f, HALO_WARN)
                val fall = if (proj.vy == 0f) 0f else atan2(-proj.vy, abs(proj.vx)) * 57.2958f
                withTransform({
                    if (dir < 0f) scale(-1f, 1f, Offset(sx, sy))
                    if (fall != 0f) rotate(fall, Offset(sx, sy))
                }) {
                    drawImage(
                        sheets.arrow, IntOffset.Zero, IntSize(sheets.arrow.width, sheets.arrow.height),
                        IntOffset((sx + ppu * 0.42f - w).toInt(), (sy - h * 0.5f + ppu * 0.012f * sin(worldTime * 60f)).toInt()), IntSize(w.toInt(), h.toInt())
                    )
                }
            }
            ProjectileKind.KAGE_LIGHTNING_WAVE -> {
                // P01 Corte Relâmpago: a crescent of light with lightning running through it
                drawLightningWave(sheets, sx, sy, dir, ppu, worldTime)
            }
            ProjectileKind.B01_SHOCKWAVE -> {
                // Low wave of broken, burning earth: jump over it
                val fw = sheets.emberWave.width / 4
                val step = (worldTime * 14f).toInt() % 4
                val h = ppu * 1.15f
                val w = h * fw / sheets.emberWave.height
                val base = toScreenY(GameConstants.groundElevationAt(proj.x)) + ppu * 0.10f
                softLight(sheets.soft, sx, base - ppu * 0.2f, ppu * 3.0f, ppu * 1.3f, 0.45f, HALO_WARN)
                withTransform({ if (dir < 0f) scale(-1f, 1f, Offset(sx, base)) }) {
                    drawImage(
                        sheets.emberWave, IntOffset(step * fw, 0), IntSize(fw, sheets.emberWave.height),
                        IntOffset((sx - w * 0.62f).toInt(), (base - h * 0.93f).toInt()), IntSize(w.toInt(), h.toInt()),
                        alpha = (proj.life / 0.18f).coerceIn(0f, 1f)
                    )
                }
            }
            ProjectileKind.B01_BELL_RING -> {
                // The ring of sound, with a fainter one trailing behind
                val fw = guardian.ring.width / 3
                val step = (worldTime * 16f).toInt() % 3
                val fade = (proj.life / 0.25f).coerceIn(0f, 1f)
                val h = ppu * (3.3f + 0.10f * sin(worldTime * 31f))
                val w = h * fw / guardian.ring.height
                softLight(sheets.soft, sx, sy, ppu * 2.6f, ppu * 3.8f, 0.32f * fade, HALO_WARN)
                for (k in 2 downTo 0) {
                    val s = 1f - 0.16f * k
                    drawImage(
                        guardian.ring, IntOffset(((step + k) % 3) * fw, 0), IntSize(fw, guardian.ring.height),
                        IntOffset((sx - dir * ppu * 0.42f * k - w * s * 0.5f).toInt(), (sy - h * s * 0.5f).toInt()), IntSize((w * s).toInt(), (h * s).toInt()),
                        alpha = fade * (0.72f - 0.27f * k), blendMode = BlendMode.Plus
                    )
                }
            }
            ProjectileKind.B01_ROCK -> {
                val w = ppu * 1.02f
                val h = w * guardian.rock.height / guardian.rock.width
                val ground = toScreenY(GameConstants.groundElevationAt(proj.x))
                contactShadow(sheets.soft, sx, ground, 0f, ppu, 1.1f, 0.5f * (1f - (ground - sy) / (ppu * 5f)).coerceIn(0.2f, 1f))
                withTransform({ rotate((proj.maxLife - proj.life) * 330f * dir, Offset(sx, sy)) }) {
                    drawImage(guardian.rock, IntOffset.Zero, IntSize(guardian.rock.width, guardian.rock.height), IntOffset((sx - w * 0.5f).toInt(), (sy - h * 0.5f).toInt()), IntSize(w.toInt(), h.toInt()), colorFilter = ROCK_SHADE)
                }
            }
            ProjectileKind.B01_EMBER -> {
                val elapsed = proj.maxLife - proj.life
                val ground = toScreenY(proj.y)
                if (elapsed < proj.warn) {
                    val q = (elapsed / proj.warn).coerceIn(0f, 1f)
                    val beat = 0.8f + 0.2f * sin(worldTime * (14f + 16f * q))
                    softLight(sheets.emberCrack, sx, ground + ppu * 0.03f, ppu * (0.9f + 0.4f * q), ppu * (0.26f + 0.10f * q), (0.35f + 0.65f * q) * beat)
                    softLight(sheets.soft, sx, ground, ppu * 1.3f, ppu * 0.5f, (0.25f + 0.55f * q) * beat, HALO_WARN)
                    // It falls during the last instants, slanting like the rain
                    val left = proj.warn - elapsed
                    if (left < EMBER_FALL) {
                        val up = left / EMBER_FALL * ppu * 6.4f
                        val ex = sx + up * 0.20f
                        val ey = ground - up
                        // A burning stone, its tail thinner and darker the farther it is
                        for (k in 5 downTo 0) {
                            val a = k / 6f
                            val len = ppu * 1.7f
                            drawLine(
                                (if (k < 2) EMBER_HOT else EMBER_RISE).copy(alpha = (1f - a) * (1f - a) * 0.85f),
                                Offset(ex + len * 0.2f * (a + 0.17f), ey - len * (a + 0.17f)), Offset(ex + len * 0.2f * a, ey - len * a),
                                ppu * 0.085f * (1f - a * 0.85f), blendMode = BlendMode.Plus
                            )
                        }
                        softLight(sheets.soft, ex, ey, ppu * 0.75f, ppu * 0.75f, 0.7f, EMBER_LIGHT)
                        softLight(sheets.soft, ex, ey, ppu * 0.24f, ppu * 0.24f, 1f)
                    }
                }
            }
            ProjectileKind.B01_ASH_PILLAR -> {
                val elapsed = proj.maxLife - proj.life
                val groundY = toScreenY(proj.y)
                if (elapsed < proj.warn) {
                    // The ground cracks open and glows brighter until it bursts
                    val q = (elapsed / proj.warn).coerceIn(0f, 1f)
                    val beat = 0.80f + 0.20f * sin(worldTime * (16f + 14f * q))
                    val w = ppu * (1.5f + 0.7f * q)
                    softLight(sheets.emberCrack, sx, groundY + ppu * 0.04f, w, w * 0.30f, (0.45f + 0.55f * q) * beat)
                    softLight(sheets.soft, sx, groundY, ppu * 2.2f, ppu * (0.5f + 0.9f * q), (0.30f + 0.50f * q) * beat, HALO_WARN)
                    for (s in 0 until 5) {
                        val t = (worldTime * (1.1f + 0.13f * s) + s * 0.27f) % 1f
                        val ex = sx + (s - 2) * ppu * 0.24f
                        drawLine(EMBER_RISE.copy(alpha = q * (1f - t)), Offset(ex, groundY - ppu * 0.9f * t), Offset(ex, groundY - ppu * (0.9f * t + 0.09f)), ppu * 0.035f, StrokeCap.Round, blendMode = BlendMode.Plus)
                    }
                } else {
                    val q = ((elapsed - proj.warn) / (proj.maxLife - proj.warn)).coerceIn(0f, 0.999f)
                    val fw = sheets.ashColumn.width / 6
                    val h = ppu * 3.3f
                    val w = h * fw / sheets.ashColumn.height
                    softLight(sheets.soft, sx, groundY - ppu * 0.8f, ppu * 3.4f, ppu * 3.6f, 0.55f * (1f - q), HALO_WARN)
                    drawImage(
                        sheets.ashColumn, IntOffset((q * 6f).toInt() * fw, 0), IntSize(fw, sheets.ashColumn.height),
                        IntOffset((sx - w * 0.5f).toInt(), (groundY - h * 0.98f).toInt()), IntSize(w.toInt(), h.toInt())
                    )
                }
            }
        }
    }
}

private val EMBER_RISE = Color(0xFFFF9A3C)
private val ROCK_SHADE = lightTint(Color(0xFFC3CEDF))        // the cold light of the yard
private val EMBER_HOT = Color(0xFFFFD08A)
private val EMBER_LIGHT = lightTint(Color(0xFFFF7A2A))
private const val EMBER_FALL = 0.34f

private val numberPaint = android.graphics.Paint().apply {
    textAlign = android.graphics.Paint.Align.CENTER
    isFakeBoldText = true
    isAntiAlias = true
    setShadowLayer(6f, 0f, 2f, android.graphics.Color.BLACK)
}

private fun DrawScope.drawVfxEvents(
    vfxList: List<VfxEvent>,
    toScreenX: (Float) -> Float,
    toScreenY: (Float) -> Float,
    ppu: Float
) {
    for (v in vfxList) {
        val t = (v.age / v.duration).coerceIn(0f, 1f)
        val alpha = (1f - t).coerceIn(0f, 1f)
        val sx = toScreenX(v.x)
        val sy = toScreenY(v.y)
        val baseColor = Color(v.colorArgb)

        when (v.kind) {
            VfxKind.PARRY_RING, VfxKind.SHOCK_RING, VfxKind.HEAL_PULSE -> {
                val maxR = ppu * (if (v.kind == VfxKind.SHOCK_RING) 2.2f else 1.45f)
                val curR = maxR * (0.25f + 0.75f * t)
                drawCircle(
                    color = baseColor.copy(alpha = alpha * 0.9f),
                    radius = curR,
                    center = Offset(sx, sy),
                    style = Stroke(width = (9f * alpha).coerceAtLeast(2f))
                )
            }
            VfxKind.HIT_BLOOM, VfxKind.ELECTRIC_SPARK -> {
                val r = ppu * (0.35f + 0.55f * t)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = alpha), baseColor.copy(alpha = alpha * 0.7f), Color.Transparent),
                        center = Offset(sx, sy),
                        radius = r
                    ),
                    radius = r,
                    center = Offset(sx, sy)
                )
            }
            VfxKind.FLOAT_TEXT -> {
                // Rendered crisply via Canvas native paint for zero-allocation combat damage numbers
                drawContext.canvas.nativeCanvas.apply {
                    val paint = numberPaint.apply {
                        color = android.graphics.Color.argb(
                            (alpha * 255).toInt(),
                            (baseColor.red * 255).toInt(),
                            (baseColor.green * 255).toInt(),
                            (baseColor.blue * 255).toInt()
                        )
                        textSize = ppu * 0.34f
                    }
                    drawText(v.text, sx, sy, paint)
                }
            }
        }
    }
}

private fun DrawScope.drawRainStreaks(worldTime: Float, camX: Float) {
    val dropCount = 34
    val rainColor = KageElectricCyan.copy(alpha = 0.14f)
    for (i in 0 until dropCount) {
        val seed = i * 73.137f
        val xFrac = ((seed * 0.013f - camX * 0.06f - worldTime * 0.18f) % 1f + 1f) % 1f
        val yFrac = ((seed * 0.029f + worldTime * (1.25f + (i % 4) * 0.15f)) % 1f + 1f) % 1f
        val sx = xFrac * size.width
        val sy = yFrac * size.height
        val len = 18f + (i % 3) * 10f
        drawLine(
            color = rainColor,
            start = Offset(sx, sy),
            end = Offset(sx - len * 0.24f, sy + len),
            strokeWidth = 1.6f
        )
    }
}
