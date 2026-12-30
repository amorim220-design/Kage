package com.example.game.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.assets.KageAssetStore
import com.example.game.engine.Phase
import com.example.game.engine.ScenePlayer
import com.example.game.model.HudSnapshot
import com.example.game.model.Level
import com.example.game.model.Room
import com.example.game.model.SaveKeeper
import com.example.game.model.SavedGame
import com.example.ui.theme.*

/** Keeps the progress in the phone. */
class PhoneKeeper(context: Context) : SaveKeeper {
    private val prefs = context.getSharedPreferences("progresso", Context.MODE_PRIVATE)
    override fun load(): SavedGame? = SavedGame.read(prefs.getString("fase1", null))
    override fun save(game: SavedGame) = prefs.edit().putString("fase1", game.write()).apply()
    override fun forget() = prefs.edit().remove("fase1").apply()

    /** Something to go on with: a finished phase starts over. */
    fun unfinished(): SavedGame? = load()?.takeIf { Phase.END !in it.flags }
}

internal fun clockOf(seconds: Float): String {
    val s = seconds.toInt()
    return if (s >= 3600) "${s / 3600} h ${s / 60 % 60} min" else if (s >= 60) "${s / 60} min ${s % 60} s" else "$s s"
}

// ---------------------------------------------------------------- scenes

/** A scene: the painting, with the camera moving slowly over it, and what is said. A tap goes on. */
@Composable
fun SceneOverlay(scene: ScenePlayer, frameTick: Long, onNext: () -> Unit, onSkip: () -> Unit) {
    val context = LocalContext.current
    val pictures = remember(scene) { mutableStateMapOf<String, ImageBitmap>() }
    LaunchedEffect(scene) {
        for (name in scene.script.shots.map { it.picture }.distinct()) KageAssetStore.picture(context, name)?.let { pictures[name] = it }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("scene")
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onNext)
    ) {
        val tick = frameTick
        val shot = scene.now
        Canvas(Modifier.fillMaxSize()) {
            if (tick < 0L) return@Canvas
            val image = pictures[shot.picture] ?: return@Canvas
            // Slow at both ends, and it never stops short of its last view
            val t = (scene.clock / (3.5f + 3.8f * shot.lines.size)).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
            fun at(k: Int) = shot.from[k] + (shot.until[k] - shot.from[k]) * t
            val zoom = maxOf(size.width / image.width, size.height / image.height) * at(2)
            val w = image.width * zoom
            val h = image.height * zoom
            val x = (size.width * 0.5f - at(0) * w).coerceIn(size.width - w, 0f)
            val y = (size.height * 0.5f - at(1) * h).coerceIn(size.height - h, 0f)
            val alpha = (scene.clock / 0.7f).coerceIn(0f, 1f)
            drawContext.canvas.save()
            drawContext.transform.translate(x, y)
            drawContext.transform.scale(zoom, zoom, androidx.compose.ui.geometry.Offset.Zero)
            drawImage(image, IntOffset.Zero, IntSize(image.width, image.height), alpha = alpha)
            drawContext.canvas.restore()
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f)), startY = size.height * 0.60f))
        }
        val said = scene.said
        if (said != null) Column(
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 28.dp, vertical = 20.dp)
                .widthIn(max = 620.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (said.who.isNotEmpty()) Text(said.who.uppercase(), style = MaterialTheme.typography.labelLarge.copy(color = if (said.who == "Nami") KageElectricCyan else KageAmber, letterSpacing = 2.sp))
            Text(
                said.text,
                style = MaterialTheme.typography.bodyLarge.copy(color = if (said.who.isEmpty()) KageMutedText else KageAshText, fontSize = 18.sp, lineHeight = 25.sp),
                textAlign = TextAlign.Center
            )
        }
        TextButton(
            onClick = onSkip,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(8.dp)
                .heightIn(min = 48.dp)
                .testTag("scene_skip")
        ) { Text(stringResource(R.string.scene_skip), style = MaterialTheme.typography.labelLarge.copy(color = KageAshText.copy(alpha = 0.8f))) }
    }
}

// ---------------------------------------------------------------- start

/** JOGAR with a game under way: go on, or start over. */
@Composable
fun ContinuePanel(saved: SavedGame, level: Level, onContinue: () -> Unit, onNew: () -> Unit, onDismiss: () -> Unit) {
    Panel(onDismiss) {
        Text(stringResource(R.string.continue_title), style = MaterialTheme.typography.headlineMedium.copy(color = KageAmber))
        Text(
            "${level.rooms.firstOrNull { it.id == saved.room }?.name ?: ""}  ·  ${saved.difficulty.title}  ·  ${clockOf(saved.seconds)}",
            style = MaterialTheme.typography.bodyMedium.copy(color = KageAshText),
            textAlign = TextAlign.Center
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onContinue,
                colors = ButtonDefaults.buttonColors(containerColor = KageCopper, contentColor = KageGraphiteDeep),
                modifier = Modifier.height(50.dp).testTag("continue_game")
            ) { Text(stringResource(R.string.menu_continue), style = MaterialTheme.typography.labelLarge) }
            OutlinedButton(onClick = onNew, modifier = Modifier.height(50.dp).testTag("new_game")) {
                Text(stringResource(R.string.new_game), style = MaterialTheme.typography.labelLarge.copy(color = KageAshText))
            }
        }
        Text(stringResource(R.string.new_game_warning), style = MaterialTheme.typography.labelSmall.copy(color = KageMutedText), textAlign = TextAlign.Center)
    }
}

/** The rooms of the phase, to start from any of them. It doesn't touch the saved game. */
@Composable
fun RoomPicker(level: Level, assets: KageAssetStore, onPick: (Room) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    Box(
        Modifier
            .fillMaxSize()
            .background(KageGraphiteDeep.copy(alpha = 0.84f))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(stringResource(R.string.room_pick_title), style = MaterialTheme.typography.headlineMedium.copy(color = KageAshText))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.testTag("room_list")) {
                itemsIndexed(level.rooms) { k, room ->
                    Surface(
                        onClick = { onPick(room) },
                        color = KageGraphite.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, KageCopper),
                        modifier = Modifier.width(164.dp).height(146.dp).testTag("room_${room.id}")
                    ) {
                        Column {
                            // A small picture of the room itself, taken from the game
                            val picture by produceState<ImageBitmap?>(null, room.id) { value = KageAssetStore.picture(context, "salas/mini/${room.id}") }
                            Image(picture ?: assets.zoneArt[room.zone.index], null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(82.dp))
                            Column(Modifier.padding(horizontal = 9.dp, vertical = 6.dp)) {
                                Text("${k + 1}", style = MaterialTheme.typography.labelSmall.copy(color = KageElectricCyan))
                                Text(room.name, style = MaterialTheme.typography.bodyMedium.copy(color = KageAshText, fontSize = 12.sp, lineHeight = 15.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            Text(stringResource(R.string.room_pick_note), style = MaterialTheme.typography.labelSmall.copy(color = KageMutedText), textAlign = TextAlign.Center)
        }
    }
}

// ---------------------------------------------------------------- the end

@Composable
fun PhaseEndOverlay(hud: HudSnapshot, onAgain: () -> Unit, onTitle: () -> Unit) {
    Panel(null) {
        Text(stringResource(R.string.phase_end_title), style = MaterialTheme.typography.headlineMedium.copy(color = KageElectricCyan), textAlign = TextAlign.Center)
        Text(stringResource(R.string.phase_end_text), style = MaterialTheme.typography.bodyMedium.copy(color = KageAshText), textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
            Fact(stringResource(R.string.phase_end_time), clockOf(hud.playedSeconds))
            Fact(stringResource(R.string.phase_end_falls), "${hud.falls}")
            Fact(stringResource(R.string.phase_end_scroll), stringResource(if (hud.r01Collected) R.string.found else R.string.not_found))
            Fact(stringResource(R.string.phase_end_mode), hud.difficulty.title)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onTitle, colors = ButtonDefaults.buttonColors(containerColor = KageCopper, contentColor = KageGraphiteDeep), modifier = Modifier.height(48.dp).testTag("end_title")) {
                Text(stringResource(R.string.menu_back_title), style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(onClick = onAgain, modifier = Modifier.height(48.dp)) { Text(stringResource(R.string.play_again), color = KageAshText) }
        }
    }
}

@Composable
private fun Fact(name: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(name, style = MaterialTheme.typography.labelSmall.copy(color = KageMutedText))
        Text(value, style = MaterialTheme.typography.labelLarge.copy(color = KageAmber, fontSize = 16.sp))
    }
}

/** Something in the middle of the screen, over what was there. A tap outside closes it, when it can be closed. */
@Composable
private fun Panel(onDismiss: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(KageGraphiteDeep.copy(alpha = 0.82f))
            .clickable(remember { MutableInteractionSource() }, indication = null) { onDismiss?.invoke() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 600.dp)
                .fillMaxWidth(0.88f)
                .clip(RoundedCornerShape(14.dp))
                .background(KageGraphite)
                .border(1.8.dp, KageCopper, RoundedCornerShape(14.dp))
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content
        )
    }
}
