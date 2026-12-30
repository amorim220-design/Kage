package com.example.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.example.R
import com.example.game.assets.KageAssetStore
import com.example.game.model.Difficulty
import com.example.game.model.HudSnapshot
import com.example.game.model.ZoneId
import com.example.ui.theme.*

@Composable
fun KageTitleScreen(
    assets: KageAssetStore,
    moveControl: MoveControlSetting,
    difficulty: Difficulty,
    onStartZone: (ZoneId, Difficulty) -> Unit,
    onArrange: () -> Unit,
    onArena: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showControlsModal by remember { mutableStateOf(false) }
    var showZones by remember { mutableStateOf(false) }
    var starting by remember { mutableStateOf<ZoneId?>(null) }
    BackHandler(enabled = starting != null || showControlsModal || showZones) {
        if (starting != null) starting = null else if (showControlsModal) showControlsModal = false else showZones = false
    }
    // The cover is only in memory while the title is on the screen
    val context = LocalContext.current
    val cover by produceState<ImageBitmap?>(null) { value = KageAssetStore.cover(context) }

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(KageGraphiteDeep)) {
        // It fills the screen from its left edge, where the name of the game and the buttons are
        val fullWidth = if (maxWidth / maxHeight > COVER_SHAPE) maxWidth else maxHeight * COVER_SHAPE
        val fullHeight = fullWidth / COVER_SHAPE
        val top = (maxHeight - fullHeight) / 2
        cover?.let {
            Image(
                bitmap = it,
                contentDescription = stringResource(R.string.menu_cover),
                contentScale = ContentScale.Crop,
                alignment = Alignment.CenterStart,
                modifier = Modifier.fillMaxSize()
            )
        }
        val place = { x: Float, y: Float -> Modifier.offset(fullWidth * x, top + fullHeight * y) }

        // JOGAR is painted on the cover: this is the area that answers to the finger
        val play = stringResource(R.string.menu_play)
        Box(
            modifier = place(0.070f, 0.580f)
                .size(fullWidth * 0.295f, fullHeight * 0.128f)
                .clip(RoundedCornerShape(8.dp))
                .testTag("title_play_button")
                .clickable(role = Role.Button) { starting = ZoneId.Z01 }
                .semantics { text = AnnotatedString(play) }
        )
        val rowHeight = fullHeight * 0.088f
        val letters = with(LocalDensity.current) { (fullHeight * 0.0385f).toSp() }      // as large as the painted ones, whatever the font size of the phone
        listOf(
            Triple(R.string.menu_zone_select, "title_zones_button") { showZones = true },
            Triple(R.string.menu_arena, "title_arena_button", onArena),
            Triple(R.string.menu_controls, "title_controls_button") { showControlsModal = true }
        ).forEachIndexed { k, (label, tag, act) ->
            CoverItem(
                text = stringResource(label), letters = letters, line = k > 0,
                modifier = place(0.070f, 0.712f).offset(y = rowHeight * k).size(fullWidth * 0.295f, rowHeight).testTag(tag),
                onClick = act
            )
        }

        if (showZones) ZonePicker(assets, onPick = { starting = it }, onDismiss = { showZones = false })
        if (showControlsModal) {
            ControlsHelpModal(moveControl, onArrange = onArrange, onDismiss = { showControlsModal = false })
        }
        starting?.let { zone ->
            DifficultyScreen(zone, difficulty, onPick = { onStartZone(zone, it) }, onDismiss = { starting = null })
        }
    }
}

private const val COVER_SHAPE = 2400f / 1079f

/** A line of the menu, lettered like the cover, with the same thin gold rule over it. */
@Composable
private fun CoverItem(text: String, letters: TextUnit, line: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .drawBehind {
                if (!line) return@drawBehind
                val mid = size.width / 2f
                val gem = size.height * 0.075f
                drawLine(
                    Brush.horizontalGradient(0f to Color.Transparent, 0.5f to COVER_GOLD, 1f to Color.Transparent, startX = size.width * 0.22f, endX = size.width * 0.78f),
                    Offset(size.width * 0.22f, 0f), Offset(size.width * 0.78f, 0f), 1.dp.toPx()
                )
                drawPath(Path().apply { moveTo(mid, -gem); lineTo(mid + gem, 0f); lineTo(mid, gem); lineTo(mid - gem, 0f); close() }, COVER_GOLD)
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TextStyle(fontFamily = CinzelFontFamily, fontWeight = FontWeight.Bold, fontSize = letters, letterSpacing = letters * 0.12f, color = COVER_IVORY),
            maxLines = 1,
            softWrap = false
        )
    }
}

private val COVER_GOLD = Color(0xFFC9964E)
private val COVER_IVORY = Color(0xFFF1E9DC)

/** The four zones, with their own pictures, over the cover. */
@Composable
private fun ZonePicker(assets: KageAssetStore, onPick: (ZoneId) -> Unit, onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KageGraphiteDeep.copy(alpha = 0.80f))
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.menu_zone_select),
                style = MaterialTheme.typography.headlineMedium.copy(color = KageAshText)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(ZoneId.entries) { zone -> ZoneCard(zone = zone, artwork = assets.zoneArt[zone.index], onClick = { onPick(zone) }) }
            }
        }
    }
}

@Composable
private fun ZoneCard(
    zone: ZoneId,
    artwork: androidx.compose.ui.graphics.ImageBitmap,
    onClick: () -> Unit
) {
    Surface(
        color = KageGraphite.copy(alpha = 0.92f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .width(158.dp)
            .height(142.dp)
            .testTag("zone_card_${zone.code}")
            .border(1.5.dp, KageCopper, RoundedCornerShape(10.dp))
            .clickable { onClick() }
    ) {
        Column {
            Image(
                bitmap = artwork,
                contentDescription = zone.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
            )
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                Text(
                    text = zone.code,
                    style = MaterialTheme.typography.labelSmall.copy(color = KageElectricCyan)
                )
                Text(
                    text = zone.displayName,
                    style = MaterialTheme.typography.bodyMedium.copy(color = KageAshText, fontSize = 12.sp),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun KagePauseOverlay(
    hud: HudSnapshot,
    moveControl: MoveControlSetting,
    onDifficulty: (Difficulty) -> Unit,
    onArrange: () -> Unit,
    onResume: () -> Unit,
    onRestartCheckpoint: () -> Unit,
    onJumpZone: (ZoneId) -> Unit,
    onBackTitle: () -> Unit
) {
    var showControls by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KageGraphiteDeep.copy(alpha = 0.80f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = KageGraphite,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth(0.86f)
                .border(1.8.dp, KageCopper, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.paused_title),
                    style = MaterialTheme.typography.headlineMedium.copy(color = KageAmber)
                )
                Text(
                    text = "${hud.zone.code} · ${hud.zone.displayName}  |  Inimigos: ${hud.defeatedCount}/${hud.totalEnemies}  |  R01: ${if (hud.r01Collected) "Coletado" else "Pendente"}",
                    style = MaterialTheme.typography.labelSmall.copy(color = KageMutedText),
                    textAlign = TextAlign.Center
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onResume,
                        colors = ButtonDefaults.buttonColors(containerColor = KageCopper, contentColor = KageGraphiteDeep),
                        modifier = Modifier
                            .testTag("pause_resume_button")
                            .height(48.dp)
                    ) {
                        Text(stringResource(R.string.menu_continue), style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = { showControls = !showControls },
                        border = androidx.compose.foundation.BorderStroke(1.dp, KageElectricCyan),
                        modifier = Modifier
                            .testTag("pause_controls_button")
                            .height(48.dp)
                    ) {
                        Text(
                            text = if (showControls) "OCULTAR TECLAS" else "CONTROLES",
                            style = MaterialTheme.typography.labelLarge.copy(color = KageElectricCyan)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    MoveControlPicker(moveControl)
                    ArrangeButton(onArrange)
                }
                DifficultyPicker(hud.difficulty, onDifficulty)

                if (showControls) {
                    ControlsSummaryBox()
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ZoneId.entries.forEach { z ->
                        OutlinedButton(
                            onClick = { onJumpZone(z) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(z.code, style = MaterialTheme.typography.labelSmall.copy(color = KageAmber))
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(
                        onClick = onRestartCheckpoint,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Replay, contentDescription = null, tint = KageAshText, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.menu_restart_checkpoint), color = KageAshText)
                    }
                    TextButton(
                        onClick = onBackTitle,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.menu_back_title), color = KageMutedText)
                    }
                }
            }
        }
    }
}

@Composable
fun KageOutcomeOverlay(
    isVictory: Boolean,
    hud: HudSnapshot,
    onDifficulty: (Difficulty) -> Unit,
    onPrimaryAction: () -> Unit,
    onBackTitle: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KageGraphiteDeep.copy(alpha = 0.84f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = KageGraphite,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth(0.86f)
                .border(2.dp, if (isVictory) KageElectricCyan else KageDangerRed, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(if (isVictory) R.string.victory_title else R.string.defeat_title),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = if (isVictory) KageElectricCyan else KageDangerRed
                    ),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(if (isVictory) R.string.victory_subtitle else R.string.defeat_subtitle),
                    style = MaterialTheme.typography.bodyMedium.copy(color = KageAshText),
                    textAlign = TextAlign.Center
                )
                if (isVictory) {
                    Text(
                        text = "Modo: ${hud.difficulty.title.lowercase().replaceFirstChar(Char::uppercase)}  ·  Inimigos derrotados: ${hud.defeatedCount}/${hud.totalEnemies}  ·  Registro R01: ${if (hud.r01Collected) "Encontrado" else "Não coletado"}",
                        style = MaterialTheme.typography.labelSmall.copy(color = KageAmber)
                    )
                }
                // After a fall the mode can change at no cost: the stage goes on from the same checkpoint
                if (!isVictory) DifficultyPicker(hud.difficulty, onDifficulty)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onPrimaryAction,
                        colors = ButtonDefaults.buttonColors(containerColor = KageCopper, contentColor = KageGraphiteDeep),
                        modifier = Modifier
                            .testTag("outcome_primary_button")
                            .height(48.dp)
                    ) {
                        Text(
                            text = stringResource(if (isVictory) R.string.menu_restart_stage else R.string.menu_restart_checkpoint),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    OutlinedButton(
                        onClick = onBackTitle,
                        modifier = Modifier
                            .testTag("outcome_title_button")
                            .height(48.dp)
                    ) {
                        Text(stringResource(R.string.menu_back_title), color = KageAshText)
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlsHelpModal(moveControl: MoveControlSetting, onArrange: () -> Unit, onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KageGraphiteDeep.copy(alpha = 0.86f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = KageGraphite,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth(0.90f)
                .border(1.5.dp, KageCopper, RoundedCornerShape(14.dp))
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.menu_controls),
                        style = MaterialTheme.typography.headlineMedium.copy(color = KageAmber)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close), tint = KageAshText)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    MoveControlPicker(moveControl)
                    ArrangeButton(onArrange)
                }
                ControlsSummaryBox()
            }
        }
    }
}

/** Opens the screen where each button is dragged and resized. */
@Composable
internal fun ArrangeButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(1.4.dp, KageElectricCyan),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("arrange_buttons")
    ) {
        Text(stringResource(R.string.menu_arrange), style = MaterialTheme.typography.labelSmall.copy(color = KageElectricCyan), maxLines = 1)
    }
}

@Composable
private fun ControlsSummaryBox() {
    Surface(
        color = KageGraphiteDeep.copy(alpha = 0.78f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, KageIndigoLight, RoundedCornerShape(8.dp))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("COMBOS E GOLPES DE KATANA:", style = MaterialTheme.typography.labelSmall.copy(color = KageElectricCyan))
            Text("• Leve (J/Z ou ATACAR): 5 cortes em sequência, com rajada e giro no fim, e recomeça sem parar", style = MaterialTheme.typography.bodyMedium.copy(color = KageAshText))
            Text("• Pesado (H/U/V ou PESADO): Corte Pesado → Corte Cruzado → Quebra-Chão", style = MaterialTheme.typography.bodyMedium.copy(color = KageAshText))
            Text("• Lançar (1 ou 2 leves → PESADO): ergue os inimigos · No ar: 4 cortes · Acertar no ar devolve um salto · PESADO no ar: mergulho", style = MaterialTheme.typography.bodyMedium.copy(color = KageAshText))
            Text("• Cima e baixo (toque em ATACAR e deslize, ou aponte o analógico): corte alto · no ar, o corte baixo quica no inimigo", style = MaterialTheme.typography.bodyMedium.copy(color = KageAshText))
            Text("• Finais (3 leves → PESADO): Estocada · (4 ou 5 leves → PESADO): Fecho", style = MaterialTheme.typography.bodyMedium.copy(color = KageAshText))
            Text("• Dash (DASH → ATACAR): Estocada · (DASH → PESADO): Corte Fantasma, atravessa e corta pelas costas", style = MaterialTheme.typography.bodyMedium.copy(color = KageAshText))
            Text("• Contra-Golpe (APARO PERFEITO → ATACAR). Dash, salto e aparo cortam qualquer golpe", style = MaterialTheme.typography.bodyMedium.copy(color = KageAshText))
            Spacer(Modifier.height(2.dp))
            Text("MOVIMENTO & PODERES: A/D correr · Espaço saltar · Shift/L dash · Ctrl/C aparar · K/X/1 poder (armadura e trovão) · Q curar · E ler R01", style = MaterialTheme.typography.labelSmall.copy(color = KageAmber))
        }
    }
}
