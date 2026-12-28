package com.example.game.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.DialogueBanner
import com.example.game.model.HudSnapshot
import com.example.ui.theme.*

/**
 * Minimal UI01-faithful HUD:
 * - Top-left: Angled graphite/indigo/copper HP & Energy bars + circular electric medallion
 * - Top-center: Boss B01 bar when arena is active, the zone tag otherwise
 * - Top-right: Real measured FPS counter, Brightness boost toggle, Pause button
 * - Under the top row: combo on the left, notices and dialogue in the middle
 * - Bottom-center: R01 interact strip
 */
@Composable
fun KageHudOverlay(
    hud: HudSnapshot,
    onPauseClick: () -> Unit,
    onToggleBrightness: () -> Unit,
    onInteractClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        val short = LocalConfiguration.current.screenHeightDp < 400
        Column(modifier = Modifier.fillMaxWidth()) {
            // One row for everything on top, so nothing can lie over anything else: vitals, then the Guardian or the zone, then the buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    // Angled HP Bar (Amber/Copper fill over Indigo inside Copper bevel)
                    AngledStatusBar(
                        fraction = (hud.hp.toFloat() / hud.maxHp).coerceIn(0f, 1f),
                        fillBrush = Brush.horizontalGradient(listOf(KageCopper, KageAmber)),
                        widthDp = 178f,
                        heightDp = 18f,
                        label = "${hud.hp}/${hud.maxHp}"
                    )
                    // Angled Energy Bar (Electric Cyan fill)
                    AngledStatusBar(
                        fraction = (hud.energy / hud.maxEnergy).coerceIn(0f, 1f),
                        fillBrush = Brush.horizontalGradient(listOf(KageIndigoLight, KageElectricCyan)),
                        widthDp = 154f,
                        heightDp = 12f,
                        label = "${hud.energy.toInt()}"
                    )
                }

                // UI01 Circular Electric Medallion
                Box(
                    modifier = Modifier.size(46.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val energyFrac = (hud.energy / hud.maxEnergy).coerceIn(0f, 1f)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(color = KageIndigo, radius = size.minDimension * 0.46f)
                        drawCircle(
                            color = KageCopper,
                            radius = size.minDimension * 0.46f,
                            style = Stroke(width = 2.6.dp.toPx())
                        )
                        drawArc(
                            color = KageElectricCyan,
                            startAngle = -90f,
                            sweepAngle = 360f * energyFrac,
                            useCenter = false,
                            topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                            size = Size(size.width - 6.dp.toPx(), size.height - 6.dp.toPx()),
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = stringResource(R.string.hud_energy_label),
                        tint = if (hud.powerReady) KageElectricCyan else KageMutedText,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(modifier = Modifier.weight(1f), contentAlignment = if (hud.bossActive) Alignment.Center else Alignment.CenterEnd) {
                    if (hud.bossActive) BossHealthPanel(hud = hud, modifier = Modifier.widthIn(max = 340.dp))
                    else if (LocalConfiguration.current.screenWidthDp >= 700) {
                        Surface(
                            color = KageGraphite.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.border(1.dp, KageCopper.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                        ) {
                            Text(
                                text = "${hud.zone.code} · ${hud.zone.displayName}",
                                style = MaterialTheme.typography.labelSmall.copy(color = KageAshText),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                maxLines = 1
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Real Measured FPS Badge (mandatory per user request)
                    val fpsColor = when {
                        hud.fps >= 50 -> KageElectricCyan
                        hud.fps >= 30 -> KageAmber
                        else -> KageDangerRed
                    }
                    Surface(
                        color = KageGraphiteDeep.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .testTag("hud_fps_badge")
                            .border(1.dp, fpsColor.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                    ) {
                        Text(
                            text = stringResource(R.string.hud_fps_format, hud.fps),
                            style = MaterialTheme.typography.labelSmall.copy(color = fpsColor, fontSize = 11.sp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }

                    // Mobile Readability Brightness Boost Button (48.dp touch target)
                    IconButton(
                        onClick = onToggleBrightness,
                        modifier = Modifier
                            .testTag("hud_brightness_button")
                            .clip(CircleShape)
                            .background(if (hud.highBrightness) KageAmber.copy(alpha = 0.28f) else KageGraphite.copy(alpha = 0.82f))
                            .border(1.dp, if (hud.highBrightness) KageAmber else KageCopper, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WbSunny,
                            contentDescription = stringResource(R.string.cd_brightness),
                            tint = if (hud.highBrightness) KageAmber else KageAshText,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Pause Button (48.dp touch target)
                    IconButton(
                        onClick = onPauseClick,
                        modifier = Modifier
                            .testTag("hud_pause_button")
                            .clip(CircleShape)
                            .background(KageGraphite.copy(alpha = 0.85f))
                            .border(1.dp, KageCopper, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = stringResource(R.string.cd_pause),
                            tint = KageAshText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Under it: the combo on the left, what is said and announced in the middle, one below the other
            Box(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Column(modifier = Modifier.widthIn(max = 126.dp)) {
                    AnimatedVisibility(
                        visible = hud.comboCount >= 2 || hud.lastMoveName.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            color = KageIndigo.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.border(
                                1.dp,
                                if (hud.canRiposte) KageAmber else KageElectricCyan,
                                RoundedCornerShape(6.dp)
                            )
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                if (hud.comboCount >= 2) {
                                    Text(
                                        text = stringResource(R.string.hud_combo_format, hud.comboCount),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = KageElectricCyan,
                                            fontSize = 12.sp
                                        )
                                    )
                                }
                                if (hud.lastMoveName.isNotEmpty()) {
                                    Text(
                                        text = hud.lastMoveName,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = KageAmber,
                                            fontSize = 10.sp
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
                // Always says which mode is being played
                Text(
                    text = hud.difficulty.title,
                    style = MaterialTheme.typography.labelSmall.copy(color = hud.difficulty.color, fontSize = 10.sp),
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("hud_difficulty")
                        .background(KageGraphiteDeep.copy(alpha = 0.72f), RoundedCornerShape(5.dp))
                        .border(1.dp, hud.difficulty.color.copy(alpha = 0.60f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = if (short) 300.dp else 360.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    AnimatedVisibility(visible = hud.statusToast != null, enter = fadeIn(), exit = fadeOut()) {
                        hud.statusToast?.let { toast ->
                            Surface(
                                color = KageGraphite.copy(alpha = 0.90f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.border(1.dp, KageAmber, RoundedCornerShape(6.dp))
                            ) {
                                Text(
                                    text = toast,
                                    style = MaterialTheme.typography.labelSmall.copy(color = KageAmber),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    maxLines = 2,
                                    textAlign = TextAlign.Center,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (!hud.bossActive) DialogueStrip(hud.dialogue, short)
                }
            }
        }

        // BOTTOM-CENTER: UI01 Dialogue / Registro R01 Prompt Strip
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp)
                .offset(x = (-32).dp), // clear of the sword buttons on narrow phones
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // The Guardian is tall: what is said in that fight goes under the path, off its head and arms
            if (hud.bossActive) DialogueStrip(hud.dialogue, short, Modifier.widthIn(max = if (short) 236.dp else 330.dp))
            // Interact prompt near R01
            AnimatedVisibility(visible = hud.nearR01, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    color = KageIndigo.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .testTag("interact_r01_button")
                        .heightIn(min = 48.dp)
                        .border(1.5.dp, KageAmber, RoundedCornerShape(8.dp))
                        .clickable { onInteractClick() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = KageAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "[E] ${stringResource(R.string.btn_interact)}",
                            style = MaterialTheme.typography.labelLarge.copy(color = KageAmber)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AngledStatusBar(
    fraction: Float,
    fillBrush: Brush,
    widthDp: Float,
    heightDp: Float,
    label: String
) {
    Box(
        modifier = Modifier
            .width(widthDp.dp)
            .height(heightDp.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val slant = size.height * 0.65f
            val bgPath = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo((size.width - slant).coerceAtLeast(0f), size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(bgPath, color = KageIndigo.copy(alpha = 0.92f))

            val fillW = (size.width * fraction).coerceIn(0f, size.width)
            if (fillW > 2f) {
                val fillPath = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(fillW, 0f)
                    lineTo((fillW - slant * fraction).coerceAtLeast(0f), size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(fillPath, brush = fillBrush)
            }

            drawPath(bgPath, color = KageCopper, style = Stroke(width = 1.8.dp.toPx()))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = KageAshText,
                fontSize = if (heightDp >= 16f) 10.sp else 9.sp,
                fontWeight = FontWeight.Bold
            ),
            modifier = Modifier.padding(start = 7.dp)
        )
    }
}

@Composable
private fun BossHealthPanel(hud: HudSnapshot, modifier: Modifier = Modifier) {
    val hpFrac = (hud.bossHp.toFloat() / hud.bossMaxHp).coerceIn(0f, 1f)
    Surface(
        color = KageGraphiteDeep.copy(alpha = 0.90f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.5.dp, if (hud.bossPhase == 2) KageVoidViolet else KageCopper, RoundedCornerShape(8.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.boss_b01_name),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (hud.bossStaggered) KageAmber else KageAshText,
                        fontSize = 11.sp
                    )
                )
                Text(
                    text = if (hud.bossPhase == 2) "ETAPA II · ${hud.bossHp}" else "${hud.bossHp}/${hud.bossMaxHp}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (hud.bossPhase == 2) KageVoidViolet else KageAmber,
                        fontSize = 10.sp
                    )
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(KageIndigo)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(hpFrac)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                if (hud.bossPhase == 2) listOf(KageVoidViolet, KageAmber)
                                else listOf(KageCopper, KageAmber)
                            )
                        )
                )
            }
        }
    }
}

/** Brief narrative dialogue strip (UI01 bottom bar style). */
@Composable
private fun DialogueStrip(line: DialogueBanner?, short: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible = line != null, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        line?.let { dlg ->
            Surface(
                color = KageIndigo.copy(alpha = 0.90f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.border(1.5.dp, KageCopper, RoundedCornerShape(8.dp))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = dlg.speaker.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(color = KageAmber)
                    )
                    Text(
                        text = dlg.text,
                        style = MaterialTheme.typography.bodyMedium.copy(color = KageAshText),
                        maxLines = if (short) 3 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
