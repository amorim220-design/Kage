package com.example.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.assets.KageLook
import com.example.game.engine.KageGameEngine
import com.example.game.engine.Training
import com.example.game.engine.TrainingOptions
import com.example.game.model.EnemyType
import com.example.game.model.HudSnapshot
import com.example.game.model.MoveGroup
import com.example.game.model.Difficulty
import com.example.game.model.MoveGuide
import com.example.game.model.ScreenMode
import com.example.ui.theme.*

enum class ArenaPanel { OPTIONS, MOVES }

/** The way into the arena, under the zones of the title screen. */
@Composable
fun ArenaCard(artwork: ImageBitmap, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable { onClick() }
            .testTag("title_arena_button")
            .border(1.5.dp, KageElectricCyan.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
            .padding(1.5.dp)
    ) {
        Image(artwork, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(listOf(KageGraphiteDeep.copy(alpha = 0.92f), KageGraphiteDeep.copy(alpha = 0.45f))))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(KatanaIcon, contentDescription = null, tint = KageElectricCyan, modifier = Modifier.size(24.dp))
            Column {
                Text(stringResource(R.string.arena_title), style = MaterialTheme.typography.labelLarge.copy(color = KageAshText), maxLines = 1)
                Text(
                    stringResource(R.string.arena_summary),
                    style = MaterialTheme.typography.bodyMedium.copy(color = KageMutedText, fontSize = 12.sp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** The one row over the arena. Everything else opens on its own and stops the fight. */
@Composable
fun ArenaBar(
    hud: HudSnapshot,
    arena: Training,
    engine: KageGameEngine,
    versions: List<String>,
    look: KageLook,
    onLook: (String) -> Unit,
    onPanel: (ArenaPanel) -> Unit
) {
    var last by remember(arena) { mutableStateOf<MoveGuide?>(null) }
    var slow by remember(arena) { mutableStateOf(arena.options.slow) }
    // Reading hud keeps this in step with the show, which starts and ends inside the engine
    LaunchedEffect(hud.showing) { arena.showing?.let { last = it } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Chip(stringResource(R.string.arena_options), "arena_options") { onPanel(ArenaPanel.OPTIONS) }
            Chip(stringResource(R.string.arena_moves, hud.movesSeen, MoveGuide.of(engine.style).size), "arena_moves") { onPanel(ArenaPanel.MOVES) }
            Chip(stringResource(R.string.arena_kage, look.title), "arena_look", on = versions.size > 1) {
                onLook(versions[(versions.indexOf(look.id) + 1) % versions.size])
            }
            Chip(stringResource(R.string.arena_slow), "arena_slow", on = slow) {
                slow = !slow
                arena.choose(engine, arena.options.copy(slow = slow))
            }
            Spacer(Modifier.weight(1f))
            FpsBadge(hud.fps)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.width(126.dp)) { ComboTag(hud) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                val move = last
                if (hud.bossActive) BossHealthPanel(hud, Modifier.widthIn(max = 340.dp))
                else if (hud.showing != null) Chip(stringResource(R.string.arena_showing, hud.showing), "arena_showing", on = true) {}
                else if (move != null && hud.screenMode == ScreenMode.PLAYING) Chip(stringResource(R.string.arena_again, move.titleFor(engine.style)), "arena_again") { arena.show(engine, move) }
            }
            Spacer(Modifier.width(126.dp))
        }
    }
}

/** What opens over the arena, with the fight stopped underneath. */
@Composable
fun ArenaPanels(
    panel: ArenaPanel,
    arena: Training,
    engine: KageGameEngine,
    moveControl: MoveControlSetting,
    onDifficulty: (Difficulty) -> Unit,
    onArrange: () -> Unit,
    onResume: () -> Unit,
    onLeave: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KageGraphiteDeep.copy(alpha = 0.72f))
            .clickable(remember { MutableInteractionSource() }, indication = null) { onResume() }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = KageGraphite,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .widthIn(max = if (panel == ArenaPanel.MOVES) 780.dp else 600.dp)
                .fillMaxWidth(0.92f)
                .border(1.8.dp, KageCopper, RoundedCornerShape(14.dp))
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
        ) {
            if (panel == ArenaPanel.MOVES) MovesPanel(arena, engine, onResume) else OptionsPanel(arena, engine, moveControl, onDifficulty, onArrange, onResume, onLeave)
        }
    }
}

@Composable
private fun OptionsPanel(
    arena: Training, engine: KageGameEngine, moveControl: MoveControlSetting, onDifficulty: (Difficulty) -> Unit, onArrange: () -> Unit, onResume: () -> Unit, onLeave: () -> Unit
) {
    var chosen by remember(arena) { mutableStateOf(arena.options) }
    fun pick(next: TrainingOptions) {
        chosen = next
        arena.choose(engine, next)
    }
    Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // The way back is always in sight, however small the screen; only the choices scroll
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.arena_title), style = MaterialTheme.typography.headlineMedium.copy(color = KageAmber), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            TextButton(onClick = onLeave, modifier = Modifier.heightIn(min = 48.dp).testTag("arena_leave")) {
                Text(stringResource(R.string.arena_leave), color = KageAshText, maxLines = 1)
            }
            Button(
                onClick = onResume,
                colors = ButtonDefaults.buttonColors(containerColor = KageCopper, contentColor = KageGraphiteDeep),
                modifier = Modifier.height(48.dp).testTag("arena_resume")
            ) { Text(stringResource(R.string.arena_back), style = MaterialTheme.typography.labelLarge, maxLines = 1) }
        }
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Brings as many enemies as the stage puts around Kage in that mode, all of them striking
            var mode by remember(arena) { mutableStateOf(engine.difficulty) }
            Choice("DIFICULDADE", Difficulty.entries.map { it.title to it }, mode) {
                mode = it
                onDifficulty(it)
                pick(chosen.copy(count = if (chosen.foe == EnemyType.B01_ASH_GUARDIAN) 1 else it.crowd, strikes = true, endless = false))
            }
            Choice("INIMIGO", listOf("ERRANTE" to EnemyType.E01_ASH_WANDERER, "VIGIA" to EnemyType.E02_PAPER_WATCHER, "GUARDIÃO" to EnemyType.B01_ASH_GUARDIAN), chosen.foe) {
                pick(chosen.copy(foe = it, count = if (it == EnemyType.B01_ASH_GUARDIAN) 1 else chosen.count))
            }
            if (chosen.foe == EnemyType.B01_ASH_GUARDIAN) Choice("ETAPA", listOf("1" to 1, "2 EM BRASAS" to 2), chosen.stage) { pick(chosen.copy(stage = it)) }
            else Choice("QUANTOS", listOf("1" to 1, "2" to 2, "3" to 3, "4" to 4), chosen.count) { pick(chosen.copy(count = it)) }
            Choice("ELE", listOf("FICA PARADO" to false, "ATACA" to true), chosen.strikes) { pick(chosen.copy(strikes = it)) }
            Choice("VIDA DELE", listOf("SEM FIM" to true, "NORMAL" to false), chosen.endless) { pick(chosen.copy(endless = it)) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                MoveControlPicker(moveControl)
                ArrangeButton(onArrange)
            }
        }
    }
}

@Composable
private fun <T> Choice(label: String, options: List<Pair<String, T>>, current: T, onPick: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = KageElectricCyan), modifier = Modifier.width(96.dp))
        for ((name, value) in options) {
            val on = value == current
            OutlinedButton(
                onClick = { onPick(value) },
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(if (on) 2.dp else 1.dp, if (on) KageElectricCyan else KageIndigoLight),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = if (on) KageIndigo else Color.Transparent),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.heightIn(min = 44.dp).semantics { selected = on }
            ) {
                Text(name, style = MaterialTheme.typography.labelSmall.copy(color = if (on) KageElectricCyan else KageAshText), maxLines = 1)
            }
        }
    }
}

@Composable
private fun MovesPanel(arena: Training, engine: KageGameEngine, onResume: () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.arena_moves_title), style = MaterialTheme.typography.headlineMedium.copy(color = KageAmber))
                Text(stringResource(R.string.arena_moves_hint), style = MaterialTheme.typography.bodyMedium.copy(color = KageMutedText))
            }
            TextButton(onClick = onResume, modifier = Modifier.heightIn(min = 48.dp).testTag("arena_moves_back")) {
                Text(stringResource(R.string.arena_back), color = KageAshText)
            }
        }
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (group in MoveGroup.entries) {
                Text(group.title, style = MaterialTheme.typography.labelSmall.copy(color = KageElectricCyan))
                for (line in MoveGuide.of(engine.style).filter { it.group == group }.chunked(3)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (move in line) MoveTile(move, move.titleFor(engine.style), move.action in arena.seen, Modifier.weight(1f)) {
                            arena.show(engine, move)
                            onResume()
                        }
                        repeat(3 - line.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoveTile(move: MoveGuide, title: String, seen: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = if (seen) KageIndigo else KageGraphiteDeep.copy(alpha = 0.7f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (seen) KageElectricCyan.copy(alpha = 0.7f) else KageIndigoLight),
        modifier = modifier.heightIn(min = 50.dp).testTag("move_${move.name}").semantics { selected = seen }
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelSmall.copy(color = KageAshText), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(move.how, style = MaterialTheme.typography.bodyMedium.copy(color = KageMutedText, fontSize = 11.sp, lineHeight = 13.sp), maxLines = 2)
            }
            Icon(
                if (seen) Icons.Filled.Check else Icons.Filled.PlayArrow, contentDescription = null,
                tint = if (seen) KageElectricCyan else KageCopper, modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Small on the eye, 44 dp for the thumb. */
@Composable
private fun Chip(text: String, tag: String, on: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clickable(remember { MutableInteractionSource() }, indication = null) { onClick() }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall.copy(color = if (on) KageElectricCyan else KageAshText),
            maxLines = 1,
            modifier = Modifier
                .background(if (on) KageIndigo.copy(alpha = 0.88f) else KageGraphiteDeep.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                .border(1.dp, if (on) KageElectricCyan else KageCopper.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}
