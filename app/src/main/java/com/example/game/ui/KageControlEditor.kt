package com.example.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DoubleArrow
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.model.ControlLayout
import com.example.game.model.ControlPiece
import com.example.game.model.PlacedPiece
import com.example.ui.theme.*

/**
 * Where the player arranges the controls: each one is dragged with the finger, on the very place it will have in
 * the game, and the one touched last can be made smaller or bigger. Nothing leaves the screen, and a button let go
 * on top of another returns to the last free place. Every change is kept as soon as the finger lifts.
 */
@Composable
fun ControlEditorScreen(setting: MoveControlSetting, onDone: () -> Unit) {
    val useStick = setting.useStick
    var picked by remember { mutableStateOf(ControlPiece.ATTACK) }
    var draft by remember { mutableStateOf(setting.layout) }
    var blocked by remember { mutableStateOf<PlacedPiece?>(null) }     // where the finger is while it covers another button
    var note by remember { mutableStateOf(false) }

    fun keep(layout: ControlLayout) {
        draft = layout
        setting.arrange(layout)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(KageGraphiteDeep.copy(alpha = 0.62f))
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }    // nothing under this screen is touched
            .systemGestureExclusion()
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            val w = maxWidth.value
            val h = maxHeight.value
            val placed = draft.place(w, h, useStick)

            EditorPanel(
                picked, draft.scaleOf(picked), note,
                canGrow = resized(draft, placed, picked, 0.1f, w, h, useStick) != null,
                canShrink = draft.scaleOf(picked) > ControlLayout.SMALLEST + 0.01f,
                onSize = { step -> resized(draft, placed, picked, step, w, h, useStick)?.let { keep(it) } },
                onReset = {
                    note = false
                    keep(ControlLayout())
                },
                onDone = onDone,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            for (p in placed) key(p.piece) {
                val shown = blocked?.takeIf { it.piece == p.piece } ?: p
                Piece(
                    shown, picked == p.piece, wrong = shown !== p,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset((shown.x - p.size / 2f).dp, (p.size / 2f - shown.y).dp)
                        .size(p.size.dp)
                        .testTag("place_${p.piece.name}")
                        .semantics { contentDescription = p.piece.title }
                        .pointerInput(p.piece, w, h, useStick) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                picked = p.piece
                                note = false
                                val scale = draft.scaleOf(p.piece)
                                val from = draft.place(w, h, useStick).first { it.piece == p.piece }
                                var x = from.x
                                var y = from.y
                                var travelled = 0f
                                while (true) {
                                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    // The box itself moves under the finger, so what counts is where the finger is inside it
                                    val step = change.position - change.previousPosition
                                    change.consume()
                                    if (step.x == 0f && step.y == 0f) continue
                                    travelled += step.getDistance()
                                    if (travelled < 6.dp.toPx()) continue
                                    x += step.x.toDp().value
                                    y -= step.y.toDp().value
                                    val r = from.size / 2f
                                    val cx = x.coerceIn(r, w - r)
                                    val cy = y.coerceIn(r, h - ControlLayout.TOP_BAR - r)
                                    val next = draft.with(p.piece, cx, cy, scale, w, h, useStick)
                                    if (next != null) {
                                        draft = next
                                        blocked = null
                                    } else blocked = PlacedPiece(p.piece, cx, cy, from.size, from.touch, true)
                                }
                                note = blocked != null
                                blocked = null
                                setting.arrange(draft)
                            }
                        }
                )
            }
        }
    }
}

/** The layout with [piece] a [step] bigger or smaller, moved in from the edges if it needs to; null if there is no room. */
private fun resized(layout: ControlLayout, placed: List<PlacedPiece>, piece: ControlPiece, step: Float, w: Float, h: Float, useStick: Boolean): ControlLayout? {
    val scale = Math.round((layout.scaleOf(piece) + step) * 10f) / 10f
    if (scale < ControlLayout.SMALLEST - 0.01f || scale > ControlLayout.BIGGEST + 0.01f) return null
    val at = placed.firstOrNull { it.piece == piece } ?: return null
    return layout.with(piece, at.x, at.y, scale, w, h, useStick)
}

@Composable
private fun EditorPanel(
    piece: ControlPiece, scale: Float, note: Boolean, canGrow: Boolean, canShrink: Boolean,
    onSize: (Float) -> Unit, onReset: () -> Unit, onDone: () -> Unit, modifier: Modifier
) {
    Surface(
        color = KageGraphite.copy(alpha = 0.94f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.4.dp, KageCopper),
        modifier = modifier.widthIn(max = 390.dp)
    ) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                stringResource(if (note) R.string.editor_overlap else R.string.editor_hint),
                style = MaterialTheme.typography.labelSmall.copy(color = if (note) KageDangerRed else KageMutedText),
                textAlign = TextAlign.Center
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SizeButton("−", stringResource(R.string.cd_smaller), "size_down", canShrink) { onSize(-0.1f) }
                Column(Modifier.width(132.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(piece.title, style = MaterialTheme.typography.labelLarge.copy(color = KageAmber), maxLines = 1)
                    Text("${Math.round(scale * 100)}%", style = MaterialTheme.typography.labelSmall.copy(color = KageAshText))
                }
                SizeButton("+", stringResource(R.string.cd_bigger), "size_up", canGrow) { onSize(0.1f) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(onClick = onReset, modifier = Modifier.heightIn(min = 48.dp).testTag("editor_reset")) {
                    Text(stringResource(R.string.editor_reset), color = KageAshText)
                }
                Button(
                    onClick = onDone,
                    colors = ButtonDefaults.buttonColors(containerColor = KageCopper, contentColor = KageGraphiteDeep),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("editor_done")
                ) { Text(stringResource(R.string.editor_done), style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

@Composable
private fun SizeButton(sign: String, cd: String, tag: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        border = BorderStroke(1.4.dp, if (enabled) KageElectricCyan else KageIndigoLight),
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.size(48.dp).testTag(tag).semantics { contentDescription = cd }
    ) {
        Text(sign, style = MaterialTheme.typography.headlineMedium.copy(color = if (enabled) KageElectricCyan else KageMutedText))
    }
}

@Composable
private fun Piece(p: PlacedPiece, picked: Boolean, wrong: Boolean, modifier: Modifier) {
    val edge = if (wrong) KageDangerRed else if (picked) KageElectricCyan else Color.Transparent
    Box(modifier, contentAlignment = Alignment.Center) {
        if (p.piece == ControlPiece.STICK) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(KageGraphite.copy(alpha = 0.55f))
                drawCircle(KageCopperBright.copy(alpha = 0.8f), style = Stroke(1.6.dp.toPx()))
                drawCircle(KageIndigo.copy(alpha = 0.9f), size.minDimension * 0.21f)
                drawCircle(KageElectricCyan.copy(alpha = 0.8f), size.minDimension * 0.21f, style = Stroke(1.6.dp.toPx()))
            }
        } else {
            val (icon, color) = when (p.piece) {
                ControlPiece.ATTACK -> KatanaIcon to KageAmber
                ControlPiece.JUMP -> Icons.Filled.ArrowUpward to KageAshText
                ControlPiece.DASH -> Icons.Filled.DoubleArrow to KageElectricCyan
                ControlPiece.HEAVY -> HeavyBladeIcon to KageCopperBright
                ControlPiece.HEAL -> Icons.Filled.LocalDrink to KageElectricCyan
                ControlPiece.PARRY -> Icons.Filled.Shield to KageAmber
                ControlPiece.POWER -> Icons.Filled.Bolt to KageElectricCyan
                ControlPiece.ARROW_LEFT -> Icons.AutoMirrored.Filled.ArrowBack to KageCopperBright
                else -> Icons.AutoMirrored.Filled.ArrowForward to KageCopperBright
            }
            val name = if (p.piece.button?.left == false) p.piece.title else ""
            PadFace(icon, name, p.size.dp, color, (if (p.piece == ControlPiece.ATTACK) KageCopper else KageIndigo).copy(alpha = 0.55f))
        }
        if (edge != Color.Transparent) Box(Modifier.fillMaxSize().border(3.dp, edge, CircleShape))
    }
}
