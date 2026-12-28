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
import androidx.compose.ui.unit.IntSize
import com.example.game.assets.KageAssetStore
import com.example.game.engine.KageGameEngine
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
    modifier: Modifier = Modifier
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

        val camX = engine.cameraX
        val groundBaseY = size.height * 0.77f

        fun toScreenX(wx: Float): Float = size.width * 0.5f + (wx - camX) * ppu + shakeX
        fun toScreenY(wy: Float): Float = groundBaseY - wy * ppu + shakeY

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

        // 1. L00 SKY (parallax 0.05)
        drawTiledParallaxLayer(
            image = assets.l00Sky,
            camX = camX,
            parallax = GameConstants.PARALLAX_L00,
            ppu = ppu,
            tileWorldW = 24f,
            topY = 0f,
            drawHeight = size.height,
            alpha = 1f,
            colorFilter = brightnessFilter
        )

        // Subtle atmospheric storm lightning glow in sky every ~7.5s
        val stormPhase = (engine.worldTime % 7.5f)
        if (stormPhase < 0.18f) {
            val flashAlpha = ((0.18f - stormPhase) / 0.18f) * 0.18f
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(KageElectricCyan.copy(alpha = flashAlpha), Color.Transparent),
                    center = Offset(size.width * 0.68f, size.height * 0.14f),
                    radius = size.width * 0.65f
                )
            )
        }

        // 2. L01 DISTANT MOUNTAINS (parallax 0.18)
        drawTiledParallaxLayer(
            image = assets.l01Mountains,
            camX = camX,
            parallax = GameConstants.PARALLAX_L01,
            ppu = ppu,
            tileWorldW = 22f,
            topY = size.height * 0.04f,
            drawHeight = size.height * 0.88f,
            alpha = 0.96f,
            colorFilter = brightnessFilter
        )

        // 3. L02 MIDGROUND VILLAGE & LANTERNS (parallax 0.35)
        drawTiledParallaxLayer(
            image = assets.l02Midground,
            camX = camX,
            parallax = GameConstants.PARALLAX_L02,
            ppu = ppu,
            tileWorldW = 19.5f,
            topY = size.height * 0.08f,
            drawHeight = size.height * 0.86f,
            alpha = 0.98f,
            colorFilter = brightnessFilter
        )

        // Zone-specific ambient lighting accents (Z02 warm forge glow, Z04 Cracked Bell Shrine backdrop)
        drawZoneAtmosphere(engine, assets, ::toScreenX, ppu, brightnessFilter)

        // 4. L03 NEAR BACKGROUND RUINED HOUSES (parallax 0.65)
        drawTiledParallaxLayer(
            image = assets.l03NearBg,
            camX = camX,
            parallax = GameConstants.PARALLAX_L03,
            ppu = ppu,
            tileWorldW = 17.5f,
            topY = size.height * 0.14f,
            drawHeight = size.height * 0.78f,
            alpha = if (camX > 76f) 0.55f else 0.96f,
            colorFilter = brightnessFilter
        )

        // 5. L04 PLAYABLE GROUND TERRAIN (parallax 1.00) + deep sub-earth fill
        drawPlayableTerrainL04(
            terrain = assets.l04Terrain,
            camX = camX,
            ppu = ppu,
            groundBaseY = groundBaseY + shakeY,
            shakeX = shakeX,
            colorFilter = brightnessFilter
        )

        // World Props: R01 Registro Scroll, Z04 Checkpoint Shrine, Boss Arena Barriers
        drawWorldProps(engine, ::toScreenX, ::toScreenY, ppu)

        // 6. ACTORS (Enemies, Boss B01, Kage) — real cut-out sprites with crisp legibility
        for (e in engine.enemies) {
            if (e.behavior == EnemyBehavior.DEAD && e.deathTimer > 3.5f) continue
            drawEnemy(e, assets, ::toScreenX, ::toScreenY, ppu, engine.worldTime)
        }

        drawKage(engine.player, assets, ::toScreenX, ::toScreenY, ppu, engine.worldTime)

        // 7. PROJECTILES & COMBAT VFX
        drawProjectiles(engine.projectiles, ::toScreenX, ::toScreenY, ppu, engine.worldTime)
        drawVfxEvents(engine.vfxList, ::toScreenX, ::toScreenY, ppu)

        // 8. RAIN STREAKS (light atmospheric rain from F01 Aldeia sem Amanhecer)
        drawRainStreaks(engine.worldTime, camX)

        // 9. L05 FOREGROUND (parallax 1.12) with dynamic combat transparency (KAGE_01 Section 8)
        val fgAlpha = if (engine.isInCombat() || engine.bossArenaLocked) 0.24f else 0.62f
        drawTiledParallaxLayer(
            image = assets.l05Foreground,
            camX = camX,
            parallax = GameConstants.PARALLAX_L05,
            ppu = ppu,
            tileWorldW = 17.0f,
            topY = 0f,
            drawHeight = size.height * 1.03f,
            alpha = fgAlpha,
            colorFilter = brightnessFilter
        )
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
    colorFilter: ColorFilter?
) {
    val tilePxW = tileWorldW * ppu
    val scrollPx = camX * parallax * ppu
    val firstTile = floor((scrollPx - size.width * 0.6f) / tilePxW).toInt() - 1
    val lastTile = ceil((scrollPx + size.width * 1.2f) / tilePxW).toInt() + 1

    val dstH = drawHeight.toInt().coerceAtLeast(1)
    val dstW = ceil(tilePxW).toInt() + 2 // +2px overlap prevents hairline seams
    val dstY = topY.toInt()

    for (tileIdx in firstTile..lastTile) {
        val leftX = tileIdx * tilePxW - scrollPx + size.width * 0.5f
        if (leftX + dstW < -40f || leftX > size.width + 40f) continue
        val mirrored = (tileIdx and 1) != 0
        if (!mirrored) {
            drawImage(
                image = image,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(image.width, image.height),
                dstOffset = IntOffset(leftX.toInt(), dstY),
                dstSize = IntSize(dstW, dstH),
                alpha = alpha,
                colorFilter = colorFilter
            )
        } else {
            withTransform({
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(leftX + dstW * 0.5f, dstY + dstH * 0.5f))
            }) {
                drawImage(
                    image = image,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(image.width, image.height),
                    dstOffset = IntOffset(leftX.toInt(), dstY),
                    dstSize = IntSize(dstW, dstH),
                    alpha = alpha,
                    colorFilter = colorFilter
                )
            }
        }
    }
}

private fun DrawScope.drawZoneAtmosphere(
    engine: KageGameEngine,
    assets: KageAssetStore,
    toScreenX: (Float) -> Float,
    ppu: Float,
    colorFilter: ColorFilter?
) {
    // Z02 Rua dos Ferreiros: warm copper forge glow behind the street
    val forgeCenter = toScreenX(34f)
    if (forgeCenter > -size.width && forgeCenter < size.width * 2f) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(KageCopper.copy(alpha = 0.24f), KageAmber.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(forgeCenter, size.height * 0.64f),
                radius = size.height * 0.68f
            )
        )
    }

    // Z04 Santuário do Sino: blend the iconic real Cracked Bronze Bell artwork (F01-Z04_A) into the arena backdrop!
    val arenaBlend = ((engine.cameraX - 71f) / 7f).coerceIn(0f, 1f)
    if (arenaBlend > 0.01f) {
        val bellArt = assets.zoneArt[3]
        drawImage(
            image = bellArt,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bellArt.width, bellArt.height),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
            alpha = arenaBlend * 0.68f,
            colorFilter = colorFilter
        )
    }
}

private fun DrawScope.drawPlayableTerrainL04(
    terrain: ImageBitmap,
    camX: Float,
    ppu: Float,
    groundBaseY: Float,
    shakeX: Float,
    colorFilter: ColorFilter?
) {
    // Deep muddy slate sub-layer below terrain so bottom of screen is solid even on tall screens
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF1F2533), Color(0xFF141822)),
            startY = groundBaseY + ppu * 0.35f,
            endY = size.height
        ),
        topLeft = Offset(0f, groundBaseY + ppu * 0.35f),
        size = Size(size.width, (size.height - groundBaseY).coerceAtLeast(0f))
    )

    val tileW = GameConstants.L04_TILE_WIDTH * ppu
    val tileH = 9.0f * ppu // Matches GameConstants.groundElevationAt scale factor!
    // Surface reference is normY = 0.465f -> aligns exactly with groundBaseY
    val dstY = (groundBaseY - 0.465f * tileH).toInt()
    val dstW = ceil(tileW).toInt() + 2
    val dstH = ceil(tileH).toInt()

    val minWorldX = camX - (size.width / ppu) * 0.7f
    val maxWorldX = camX + (size.width / ppu) * 0.7f
    val startTile = floor(minWorldX / GameConstants.L04_TILE_WIDTH).toInt().coerceAtLeast(0)
    val endTile = ceil(maxWorldX / GameConstants.L04_TILE_WIDTH).toInt()

    for (tileIdx in startTile..endTile) {
        val worldLeft = tileIdx * GameConstants.L04_TILE_WIDTH
        val screenLeft = size.width * 0.5f + (worldLeft - camX) * ppu + shakeX
        val mirrored = (tileIdx and 1) != 0
        if (!mirrored) {
            drawImage(
                image = terrain,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(terrain.width, terrain.height),
                dstOffset = IntOffset(screenLeft.toInt(), dstY),
                dstSize = IntSize(dstW, dstH),
                colorFilter = colorFilter
            )
        } else {
            withTransform({
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(screenLeft + dstW * 0.5f, dstY + dstH * 0.5f))
            }) {
                drawImage(
                    image = terrain,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(terrain.width, terrain.height),
                    dstOffset = IntOffset(screenLeft.toInt(), dstY),
                    dstSize = IntSize(dstW, dstH),
                    colorFilter = colorFilter
                )
            }
        }
    }

    // Subtle moonlit wet-road sheen line along the walkable path for crisp contrast under characters
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, KageElectricCyan.copy(alpha = 0.08f), Color.Transparent),
            startY = groundBaseY - ppu * 0.35f,
            endY = groundBaseY + ppu * 0.55f
        ),
        topLeft = Offset(0f, groundBaseY - ppu * 0.35f),
        size = Size(size.width, ppu * 0.9f)
    )
}

private fun DrawScope.drawWorldProps(
    engine: KageGameEngine,
    toScreenX: (Float) -> Float,
    toScreenY: (Float) -> Float,
    ppu: Float
) {
    // 1. Optional Collectible: Registro R01 in Z03
    if (!engine.r01Collected) {
        val rx = toScreenX(GameConstants.R01_WORLD_X)
        val ry = toScreenY(GameConstants.groundElevationAt(GameConstants.R01_WORLD_X))
        if (rx in -100f..(size.width + 100f)) {
            val pulse = 0.72f + 0.28f * sin(engine.worldTime * 4.5f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(KageAmber.copy(alpha = 0.45f * pulse), Color.Transparent),
                    center = Offset(rx, ry - ppu * 0.75f),
                    radius = ppu * 0.95f
                ),
                radius = ppu * 0.95f,
                center = Offset(rx, ry - ppu * 0.75f)
            )
            // Scroll icon pillar
            drawRoundRect(
                color = KageCopper,
                topLeft = Offset(rx - ppu * 0.16f, ry - ppu * 0.9f),
                size = Size(ppu * 0.32f, ppu * 0.42f)
            )
            drawRoundRect(
                color = KageAmber,
                topLeft = Offset(rx - ppu * 0.11f, ry - ppu * 0.84f),
                size = Size(ppu * 0.22f, ppu * 0.30f)
            )
        }
    }

    // 2. Z04 Checkpoint Lantern Shrine
    val cx = toScreenX(GameConstants.CHECKPOINT_X)
    val cy = toScreenY(GameConstants.groundElevationAt(GameConstants.CHECKPOINT_X))
    if (cx in -120f..(size.width + 120f)) {
        val activeColor = if (engine.checkpointReached) KageElectricCyan else KageCopper
        val pulse = 0.75f + 0.25f * sin(engine.worldTime * 3.8f)
        // Stone pedestal
        drawRect(
            color = KageGraphiteSurface,
            topLeft = Offset(cx - ppu * 0.24f, cy - ppu * 1.1f),
            size = Size(ppu * 0.48f, ppu * 1.1f)
        )
        drawRect(
            color = KageCopper,
            topLeft = Offset(cx - ppu * 0.32f, cy - ppu * 1.25f),
            size = Size(ppu * 0.64f, ppu * 0.18f)
        )
        // Lantern flame core
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(activeColor.copy(alpha = 0.65f * pulse), Color.Transparent),
                center = Offset(cx, cy - ppu * 1.48f),
                radius = ppu * 1.15f
            ),
            radius = ppu * 1.15f,
            center = Offset(cx, cy - ppu * 1.48f)
        )
        drawCircle(
            color = activeColor,
            radius = ppu * 0.18f,
            center = Offset(cx, cy - ppu * 1.48f)
        )
    }

    // 3. Boss Arena Storm Barriers when locked
    if (engine.bossArenaLocked) {
        for (bx in listOf(GameConstants.BOSS_ARENA_MIN_X, GameConstants.BOSS_ARENA_MAX_X)) {
            val sx = toScreenX(bx)
            if (sx in -60f..(size.width + 60f)) {
                val pulse = 0.55f + 0.35f * sin(engine.worldTime * 8f)
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, KageVoidViolet.copy(alpha = 0.55f * pulse), Color.Transparent),
                        startX = sx - ppu * 0.35f,
                        endX = sx + ppu * 0.35f
                    ),
                    topLeft = Offset(sx - ppu * 0.35f, 0f),
                    size = Size(ppu * 0.70f, size.height)
                )
            }
        }
    }
}

private fun DrawScope.drawKage(
    p: PlayerState,
    assets: KageAssetStore,
    toScreenX: (Float) -> Float,
    toScreenY: (Float) -> Float,
    ppu: Float,
    worldTime: Float
) {
    val sx = toScreenX(p.x)
    val feetY = toScreenY(p.y)
    val groundY = toScreenY(GameConstants.groundElevationAt(p.x))

    // Grounded contact shadow (scales subtly with jump height)
    val altitude = (p.y - GameConstants.groundElevationAt(p.x)).coerceAtLeast(0f)
    val shadowScale = (1f - altitude * 0.22f).coerceIn(0.35f, 1f)
    drawOval(
        color = Color.Black.copy(alpha = 0.48f * shadowScale),
        topLeft = Offset(sx - ppu * 0.52f * shadowScale, groundY - ppu * 0.10f),
        size = Size(ppu * 1.04f * shadowScale, ppu * 0.22f)
    )

    // Subtle electric rim-halo behind Kage so hero silhouette ALWAYS reads clearly on mobile!
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(KageElectricCyan.copy(alpha = 0.22f), Color.Transparent),
            center = Offset(sx, feetY - ppu * 0.95f),
            radius = ppu * 1.35f
        ),
        radius = ppu * 1.35f,
        center = Offset(sx, feetY - ppu * 0.95f)
    )

    val sprite: ImageBitmap = selectKageSprite(p, assets)
    // Kage canvas is 260x210 with standing character ~174px tall -> 1.75 world units
    val spriteWorldH = GameConstants.KAGE_HEIGHT * (210f / 174f)
    val spriteWorldW = spriteWorldH * (sprite.width.toFloat() / sprite.height.toFloat())
    val drawW = (spriteWorldW * ppu).toInt()
    val drawH = (spriteWorldH * ppu).toInt()
    val dstLeft = (sx - drawW * 0.5f).toInt()
    val dstTop = (feetY - drawH + (8f / 210f) * drawH).toInt()

    val blinkAlpha = if (p.invulnTimer > 0f && p.action != KageAction.DASH && ((worldTime * 24f).toInt() % 2 == 0)) {
        0.55f
    } else 1f

    val tint = when {
        p.action == KageAction.PARRY_GUARD || p.action == KageAction.PARRY_DEFLECT ||
            p.action == KageAction.COUNTER_RIPOSTE || p.action == KageAction.DASH_STRIKE ->
            ColorFilter.tint(KageElectricCyan.copy(alpha = 0.28f), BlendMode.SrcAtop)
        p.action == KageAction.HEAVY_SLASH ->
            ColorFilter.tint(KageAmber.copy(alpha = 0.28f), BlendMode.SrcAtop)
        p.action == KageAction.HURT ->
            ColorFilter.tint(KageDangerRed.copy(alpha = 0.42f), BlendMode.SrcAtop)
        else -> null
    }

    // Heavy slash charge aura during windup
    if (p.action == KageAction.HEAVY_SLASH) {
        val progress = 1f - (p.actionTimer / GameConstants.HEAVY_DURATION)
        if (progress < 0.36f) {
            val chargeR = ppu * (0.45f + progress * 1.8f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(KageAmber.copy(alpha = 0.55f), KageElectricCyan.copy(alpha = 0.25f), Color.Transparent),
                    center = Offset(sx, feetY - ppu * 1.15f),
                    radius = chargeR
                ),
                radius = chargeR,
                center = Offset(sx, feetY - ppu * 1.15f)
            )
        }
    }

    drawSpriteOriented(sprite, dstLeft, dstTop, drawW, drawH, p.facingRight, blinkAlpha, tint)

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

private fun selectKageSprite(p: PlayerState, assets: KageAssetStore): ImageBitmap {
    return when (p.action) {
        KageAction.IDLE -> {
            if (p.outOfCombatTimer < 2.5f) assets.kageStance
            else assets.kageIdle[((p.animTimer * 3.5f).toInt()) % assets.kageIdle.size]
        }
        KageAction.RUN -> assets.kageRun[((p.animTimer * 13f).toInt()) % assets.kageRun.size]
        KageAction.JUMP_RISE -> if (p.vy > 7.0f) assets.kageJump[1] else assets.kageJump[2]
        KageAction.JUMP_APEX -> assets.kageJump[3]
        KageAction.JUMP_FALL -> assets.kageJump[4]
        KageAction.LAND -> assets.kageJump[5]
        KageAction.DASH -> {
            val progress = 1f - (p.actionTimer / GameConstants.DASH_DURATION)
            if (progress < 0.22f) assets.kageDash[0] else assets.kageDash[1]
        }
        KageAction.ATTACK_1 -> {
            val idx = ((1f - p.actionTimer / GameConstants.COMBO_DURATION[0]) * 4f).toInt().coerceIn(0, 3)
            assets.kageAtk1[idx]
        }
        KageAction.ATTACK_2 -> {
            val idx = ((1f - p.actionTimer / GameConstants.COMBO_DURATION[1]) * 4f).toInt().coerceIn(0, 3)
            assets.kageAtk2[idx]
        }
        KageAction.ATTACK_3, KageAction.POWER_SLASH -> {
            val dur = if (p.action == KageAction.POWER_SLASH) GameConstants.P01_DURATION else GameConstants.COMBO_DURATION[2]
            val idx = ((1f - p.actionTimer / dur) * 4f).toInt().coerceIn(0, 3)
            assets.kageAtk3[idx]
        }
        KageAction.HEAVY_SLASH -> {
            val progress = 1f - (p.actionTimer / GameConstants.HEAVY_DURATION)
            when {
                progress < 0.34f -> assets.kageAtk3[0] // Overhead dramatic windup
                progress < 0.62f -> assets.kageAtk3[1] // Cleave strike
                progress < 0.85f -> assets.kageAtk3[2] // Deep follow-through
                else -> assets.kageAtk3[3]
            }
        }
        KageAction.LAUNCHER -> {
            val progress = 1f - (p.actionTimer / GameConstants.LAUNCHER_DURATION)
            when {
                progress < 0.25f -> assets.kageAtk2[0]
                progress < 0.65f -> assets.kageParry[2] // Wide upward rising sweep
                else -> assets.kageJump[2]
            }
        }
        KageAction.AIR_ATTACK_1 -> {
            val idx = ((1f - p.actionTimer / GameConstants.AIR_COMBO_DURATION[0]) * 3f).toInt().coerceIn(0, 2)
            assets.kageAtk1[idx]
        }
        KageAction.AIR_ATTACK_2 -> {
            val idx = ((1f - p.actionTimer / GameConstants.AIR_COMBO_DURATION[1]) * 3f).toInt().coerceIn(0, 2)
            assets.kageAtk3[idx]
        }
        KageAction.PLUNGE_FALL -> assets.kageAtk3[1]
        KageAction.PLUNGE_IMPACT -> assets.kageDash[0]
        KageAction.DASH_STRIKE -> {
            val progress = 1f - (p.actionTimer / GameConstants.DASH_STRIKE_DURATION)
            if (progress < 0.65f) assets.kageAtk1[1] else assets.kageAtk1[2]
        }
        KageAction.COUNTER_RIPOSTE -> {
            val progress = 1f - (p.actionTimer / GameConstants.RIPOSTE_DURATION)
            when {
                progress < 0.45f -> assets.kageParry[2]
                else -> assets.kageAtk3[2]
            }
        }
        KageAction.PARRY_GUARD -> {
            val elapsed = GameConstants.PARRY_HOLD_MAX - p.actionTimer
            if (elapsed < 0.05f) assets.kageParry[0] else assets.kageParry[1]
        }
        KageAction.PARRY_DEFLECT -> assets.kageParry[2]
        KageAction.HEAL -> assets.kageJump[0]
        KageAction.HURT -> assets.kageParry[0]
        KageAction.DEAD -> assets.kageJump[5]
    }
}

private fun DrawScope.drawEnemy(
    e: EnemyEntity,
    assets: KageAssetStore,
    toScreenX: (Float) -> Float,
    toScreenY: (Float) -> Float,
    ppu: Float,
    worldTime: Float
) {
    val sx = toScreenX(e.x)
    if (sx < -ppu * 4f || sx > size.width + ppu * 4f) return
    val feetY = toScreenY(e.y)

    val isBoss = e.type == EnemyType.B01_ASH_GUARDIAN
    val shadowW = if (isBoss) ppu * 2.2f else ppu * 0.95f
    val deadAlpha = if (e.behavior == EnemyBehavior.DEAD) (1f - e.deathTimer / 3.5f).coerceIn(0f, 1f) else 1f

    // Contact shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.45f * deadAlpha),
        topLeft = Offset(sx - shadowW * 0.5f, feetY - ppu * 0.12f),
        size = Size(shadowW, ppu * 0.24f)
    )

    // Subtle enemy silhouette backlight so dark enemies stand out cleanly from the village ruins
    val rimColor = when {
        isBoss && e.behavior == EnemyBehavior.STAGGER -> KageAmber.copy(alpha = 0.42f)
        isBoss && e.bossPhase == 2 -> KageVoidViolet.copy(alpha = 0.34f)
        e.behavior == EnemyBehavior.TELEGRAPH -> KageAmber.copy(alpha = 0.38f)
        else -> KageVoidViolet.copy(alpha = 0.16f)
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(rimColor.copy(alpha = rimColor.alpha * deadAlpha), Color.Transparent),
            center = Offset(sx, feetY - ppu * (if (isBoss) 1.5f else 0.95f)),
            radius = ppu * (if (isBoss) 2.2f else 1.2f)
        ),
        radius = ppu * (if (isBoss) 2.2f else 1.2f),
        center = Offset(sx, feetY - ppu * (if (isBoss) 1.5f else 0.95f))
    )

    val sprite = selectEnemySprite(e, assets)
    val targetWorldH = if (isBoss) 3.45f else 2.15f
    val drawH = (targetWorldH * ppu).toInt()
    val drawW = (drawH * (sprite.width.toFloat() / sprite.height.toFloat())).toInt()
    val dstLeft = (sx - drawW * 0.5f).toInt()
    val dstTop = (feetY - drawH + (8f / sprite.height.toFloat()) * drawH).toInt()

    val tint = if (e.hitFlashTimer > 0f) {
        ColorFilter.tint(Color.White.copy(alpha = 0.58f), BlendMode.SrcAtop)
    } else null

    drawSpriteOriented(sprite, dstLeft, dstTop, drawW, drawH, e.facingRight, deadAlpha, tint)

    // Clear Visual Telegraph Indicators (KAGE_01/03 accessibility & readability without sound!)
    if (e.behavior == EnemyBehavior.TELEGRAPH) {
        val pulse = 0.65f + 0.35f * sin(worldTime * 30f)
        val warnY = feetY - ppu * (if (isBoss) 3.1f else 2.05f)
        // Bright amber/red warning diamond spark above head
        drawCircle(
            color = KageAmber.copy(alpha = 0.95f * pulse),
            radius = ppu * (if (isBoss) 0.24f else 0.15f),
            center = Offset(sx, warnY)
        )
        drawCircle(
            color = KageDangerRed.copy(alpha = 0.85f * pulse),
            radius = ppu * (if (isBoss) 0.42f else 0.28f),
            center = Offset(sx, warnY),
            style = Stroke(width = 4f)
        )
        // E02 Archer laser sightline!
        if (e.type == EnemyType.E02_PAPER_WATCHER) {
            val dir = if (e.facingRight) 1f else -1f
            drawLine(
                color = KageAmber.copy(alpha = 0.72f * pulse),
                start = Offset(sx + dir * ppu * 0.6f, feetY - ppu * 1.12f),
                end = Offset(sx + dir * ppu * 7.5f, feetY - ppu * 1.12f),
                strokeWidth = 3f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f))
            )
        }
    }

    // Floating compact HP bar for non-boss enemies when damaged
    if (!isBoss && e.behavior != EnemyBehavior.DEAD && e.hp < e.maxHp) {
        val barW = ppu * 1.15f
        val barH = 8f
        val barX = sx - barW * 0.5f
        val barY = feetY - ppu * 2.05f
        drawRect(color = KageGraphiteDeep.copy(alpha = 0.85f), topLeft = Offset(barX - 2f, barY - 2f), size = Size(barW + 4f, barH + 4f))
        drawRect(
            color = KageCopper,
            topLeft = Offset(barX, barY),
            size = Size(barW * (e.hp.toFloat() / e.maxHp).coerceIn(0f, 1f), barH)
        )
    }
}

private fun selectEnemySprite(e: EnemyEntity, assets: KageAssetStore): ImageBitmap {
    return when (e.type) {
        EnemyType.E01_ASH_WANDERER -> when (e.behavior) {
            EnemyBehavior.IDLE, EnemyBehavior.RECOVER -> assets.e01Idle
            EnemyBehavior.APPROACH, EnemyBehavior.RETREAT -> assets.e01Walk[((e.animTimer * 5f).toInt()) % 2]
            EnemyBehavior.TELEGRAPH -> assets.e01Windup
            EnemyBehavior.ATTACK -> assets.e01Attack
            EnemyBehavior.HURT -> assets.e01Hit
            EnemyBehavior.STAGGER -> assets.e01Stagger
            EnemyBehavior.DEAD -> assets.e01Dead
        }
        EnemyType.E02_PAPER_WATCHER -> when (e.behavior) {
            EnemyBehavior.IDLE -> assets.e02Idle
            EnemyBehavior.APPROACH, EnemyBehavior.RETREAT -> if (((e.animTimer * 4f).toInt()) % 2 == 0) assets.e02Walk else assets.e02Idle
            EnemyBehavior.TELEGRAPH -> assets.e02Aim
            EnemyBehavior.ATTACK -> assets.e02Shoot
            EnemyBehavior.RECOVER -> assets.e02Reload
            EnemyBehavior.HURT -> assets.e02Hit
            EnemyBehavior.STAGGER -> assets.e02Stagger
            EnemyBehavior.DEAD -> assets.e02Dead
        }
        EnemyType.B01_ASH_GUARDIAN -> {
            if (e.behavior == EnemyBehavior.DEAD) return assets.b01Dead
            if (e.behavior == EnemyBehavior.STAGGER) return assets.b01P1Stagger
            if (e.bossPhase == 2) {
                when (e.behavior) {
                    EnemyBehavior.TELEGRAPH -> assets.b01P2Raise
                    EnemyBehavior.ATTACK -> assets.b01P2Slam
                    EnemyBehavior.APPROACH -> if (((e.animTimer * 3.5f).toInt()) % 2 == 0) assets.b01P1Walk else assets.b01P2Idle
                    else -> assets.b01P2Idle
                }
            } else {
                when (e.behavior) {
                    EnemyBehavior.APPROACH -> if (((e.animTimer * 3.5f).toInt()) % 2 == 0) assets.b01P1Walk else assets.b01P1Idle
                    EnemyBehavior.TELEGRAPH -> if (e.bossAttackKind == BossAttackKind.SWIPE) assets.b01P1Windup else assets.b01P1Raise
                    EnemyBehavior.ATTACK -> if (e.bossAttackKind == BossAttackKind.SWIPE) assets.b01P1Swipe else assets.b01P1Slam
                    EnemyBehavior.RECOVER -> assets.b01P1Stand
                    else -> assets.b01P1Idle
                }
            }
        }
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
                // Glowing readable arrow shaft + tip
                drawLine(
                    color = KageAmber.copy(alpha = 0.45f),
                    start = Offset(sx - dir * ppu * 0.85f, sy),
                    end = Offset(sx + dir * ppu * 0.35f, sy),
                    strokeWidth = 9f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = KageAshText,
                    start = Offset(sx - dir * ppu * 0.55f, sy),
                    end = Offset(sx + dir * ppu * 0.35f, sy),
                    strokeWidth = 3.5f,
                    cap = StrokeCap.Round
                )
                drawCircle(color = KageAmber, radius = 6f, center = Offset(sx + dir * ppu * 0.35f, sy))
            }
            ProjectileKind.KAGE_LIGHTNING_WAVE -> {
                // P01 Corte Relâmpago electric cyan crescent arc
                val r = ppu * 0.92f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(KageElectricCyan.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(sx, sy),
                        radius = r * 1.2f
                    ),
                    radius = r * 1.2f,
                    center = Offset(sx, sy)
                )
                drawArc(
                    color = KageElectricCyan,
                    startAngle = if (dir > 0f) -70f else 110f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(sx - r * 0.75f, sy - r * 0.75f),
                    size = Size(r * 1.5f, r * 1.5f),
                    style = Stroke(width = 11f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = Color.White,
                    startAngle = if (dir > 0f) -55f else 125f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(sx - r * 0.65f, sy - r * 0.65f),
                    size = Size(r * 1.3f, r * 1.3f),
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )
            }
            ProjectileKind.B01_SHOCKWAVE -> {
                // Jumpable low amber/copper earth wave
                val r = ppu * 0.72f
                drawArc(
                    color = KageAmber,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(sx - r, sy - r * 0.7f),
                    size = Size(r * 2f, r * 1.4f),
                    alpha = 0.85f
                )
                drawArc(
                    color = KageCopper,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(sx - r * 1.05f, sy - r * 0.78f),
                    size = Size(r * 2.1f, r * 1.56f),
                    style = Stroke(width = 6f)
                )
            }
            ProjectileKind.B01_ASH_PILLAR -> {
                val elapsed = proj.maxLife - proj.life
                val groundY = toScreenY(proj.y)
                if (elapsed < 0.72f) {
                    // Ground telegraph crack!
                    val warnProg = (elapsed / 0.72f).coerceIn(0f, 1f)
                    val w = ppu * 1.45f * (0.5f + 0.5f * warnProg)
                    drawOval(
                        color = KageVoidViolet.copy(alpha = 0.45f + 0.4f * sin(worldTime * 28f).coerceAtLeast(0f)),
                        topLeft = Offset(sx - w * 0.5f, groundY - ppu * 0.16f),
                        size = Size(w, ppu * 0.32f)
                    )
                    drawOval(
                        color = KageAmber,
                        topLeft = Offset(sx - w * 0.5f, groundY - ppu * 0.16f),
                        size = Size(w, ppu * 0.32f),
                        style = Stroke(width = 3f)
                    )
                } else {
                    // Erupting violet/ember ash column!
                    val eruptAlpha = ((proj.life) / 0.73f).coerceIn(0f, 1f)
                    val colH = ppu * 3.0f
                    val colW = ppu * 1.35f
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                KageVoidViolet.copy(alpha = 0.85f * eruptAlpha),
                                KageAmber.copy(alpha = 0.92f * eruptAlpha)
                            ),
                            startY = groundY - colH,
                            endY = groundY
                        ),
                        topLeft = Offset(sx - colW * 0.5f, groundY - colH),
                        size = Size(colW, colH)
                    )
                }
            }
        }
    }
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
            VfxKind.SLASH_ARC_1, VfxKind.SLASH_ARC_2, VfxKind.SLASH_ARC_3 -> {
                val r = ppu * (if (v.kind == VfxKind.SLASH_ARC_3) 1.52f else 1.22f)
                val startA = when {
                    v.kind == VfxKind.SLASH_ARC_2 && v.facingRight -> 25f
                    v.kind == VfxKind.SLASH_ARC_2 -> 155f
                    v.facingRight -> -78f
                    else -> 102f
                }
                val sweepA = if (v.kind == VfxKind.SLASH_ARC_2) -140f else 150f
                // Outer electric glow trail
                drawArc(
                    color = baseColor.copy(alpha = alpha * 0.72f),
                    startAngle = startA,
                    sweepAngle = sweepA,
                    useCenter = false,
                    topLeft = Offset(sx - r, sy - r * 0.78f),
                    size = Size(r * 2f, r * 1.56f),
                    style = Stroke(width = (16f * alpha).coerceAtLeast(3f), cap = StrokeCap.Round)
                )
                // Razor white inner blade edge
                drawArc(
                    color = Color.White.copy(alpha = alpha * 0.92f),
                    startAngle = startA + sweepA * 0.1f,
                    sweepAngle = sweepA * 0.8f,
                    useCenter = false,
                    topLeft = Offset(sx - r * 0.94f, sy - r * 0.72f),
                    size = Size(r * 1.88f, r * 1.44f),
                    style = Stroke(width = (5.5f * alpha).coerceAtLeast(1.5f), cap = StrokeCap.Round)
                )
            }
            VfxKind.HEAVY_CLEAVE -> {
                val r = ppu * 1.85f
                val startA = if (v.facingRight) -105f else -75f
                val sweepA = if (v.facingRight) 185f else -185f
                drawArc(
                    color = baseColor.copy(alpha = alpha * 0.85f),
                    startAngle = startA,
                    sweepAngle = sweepA,
                    useCenter = false,
                    topLeft = Offset(sx - r, sy - r * 0.85f),
                    size = Size(r * 2f, r * 1.7f),
                    style = Stroke(width = (22f * alpha).coerceAtLeast(4f), cap = StrokeCap.Round)
                )
                drawArc(
                    color = Color.White.copy(alpha = alpha),
                    startAngle = startA + sweepA * 0.12f,
                    sweepAngle = sweepA * 0.76f,
                    useCenter = false,
                    topLeft = Offset(sx - r * 0.92f, sy - r * 0.78f),
                    size = Size(r * 1.84f, r * 1.56f),
                    style = Stroke(width = (7f * alpha).coerceAtLeast(2f), cap = StrokeCap.Round)
                )
            }
            VfxKind.LAUNCHER_UP_ARC -> {
                val r = ppu * 1.55f
                val startA = if (v.facingRight) 65f else 115f
                val sweepA = if (v.facingRight) -165f else 165f
                drawArc(
                    color = KageElectricCyan.copy(alpha = alpha * 0.88f),
                    startAngle = startA,
                    sweepAngle = sweepA,
                    useCenter = false,
                    topLeft = Offset(sx - r * 0.85f, sy - r),
                    size = Size(r * 1.7f, r * 2f),
                    style = Stroke(width = (18f * alpha).coerceAtLeast(3f), cap = StrokeCap.Round)
                )
                drawArc(
                    color = Color.White.copy(alpha = alpha),
                    startAngle = startA + sweepA * 0.1f,
                    sweepAngle = sweepA * 0.8f,
                    useCenter = false,
                    topLeft = Offset(sx - r * 0.78f, sy - r * 0.92f),
                    size = Size(r * 1.56f, r * 1.84f),
                    style = Stroke(width = (6f * alpha).coerceAtLeast(1.5f), cap = StrokeCap.Round)
                )
            }
            VfxKind.THRUST_STREAK -> {
                val dir = if (v.facingRight) 1f else -1f
                val len = ppu * (2.4f + 0.8f * t)
                drawLine(
                    color = KageElectricCyan.copy(alpha = alpha * 0.85f),
                    start = Offset(sx - dir * len * 0.65f, sy),
                    end = Offset(sx + dir * len * 0.55f, sy),
                    strokeWidth = (18f * alpha).coerceAtLeast(3f),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White.copy(alpha = alpha),
                    start = Offset(sx - dir * len * 0.45f, sy),
                    end = Offset(sx + dir * len * 0.58f, sy),
                    strokeWidth = (6f * alpha).coerceAtLeast(1.5f),
                    cap = StrokeCap.Round
                )
            }
            VfxKind.PLUNGE_TRAIL -> {
                val h = ppu * 1.9f
                drawLine(
                    color = KageElectricCyan.copy(alpha = alpha * 0.78f),
                    start = Offset(sx, sy - h),
                    end = Offset(sx, sy + ppu * 0.35f),
                    strokeWidth = (16f * alpha).coerceAtLeast(3f),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White.copy(alpha = alpha * 0.9f),
                    start = Offset(sx, sy - h * 0.8f),
                    end = Offset(sx, sy + ppu * 0.3f),
                    strokeWidth = (5f * alpha).coerceAtLeast(1.5f),
                    cap = StrokeCap.Round
                )
            }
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
            VfxKind.DASH_AFTERIMAGE -> {
                drawOval(
                    color = KageElectricCyan.copy(alpha = alpha * 0.42f),
                    topLeft = Offset(sx - ppu * 0.5f, sy - ppu * 1.4f),
                    size = Size(ppu * 1.0f, ppu * 1.35f)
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
                    val paint = android.graphics.Paint().apply {
                        color = android.graphics.Color.argb(
                            (alpha * 255).toInt(),
                            (baseColor.red * 255).toInt(),
                            (baseColor.green * 255).toInt(),
                            (baseColor.blue * 255).toInt()
                        )
                        textSize = ppu * 0.34f
                        textAlign = android.graphics.Paint.Align.CENTER
                        isFakeBoldText = true
                        isAntiAlias = true
                        setShadowLayer(6f, 0f, 2f, android.graphics.Color.BLACK)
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
