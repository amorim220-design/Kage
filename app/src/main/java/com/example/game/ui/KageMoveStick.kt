package com.example.game.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.game.engine.KageGameEngine
import com.example.ui.theme.*

/** How Kage is steered: the two arrow buttons or the stick. Remembered between sessions. */
class MoveControlSetting(context: Context) {
    private val prefs = context.getSharedPreferences("controles", Context.MODE_PRIVATE)

    var useStick by mutableStateOf(prefs.getBoolean("analogico", false))
        private set

    fun choose(stick: Boolean) {
        useStick = stick
        prefs.edit().putBoolean("analogico", stick).apply()
    }
}

@Composable
fun MoveControlPicker(setting: MoveControlSetting, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("MOVIMENTO", style = MaterialTheme.typography.labelSmall.copy(color = KageElectricCyan))
        for ((name, stick) in listOf("SETAS" to false, "ANALÓGICO" to true)) {
            val on = setting.useStick == stick
            OutlinedButton(
                onClick = { setting.choose(stick) },
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(if (on) 2.dp else 1.dp, if (on) KageAmber else KageIndigoLight),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = if (on) KageCopper.copy(alpha = 0.35f) else Color.Transparent),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(if (stick) "move_stick" else "move_arrows")
                    .semantics { selected = on }
            ) {
                Text(name, style = MaterialTheme.typography.labelSmall.copy(color = if (on) KageAmber else KageAshText))
            }
        }
    }
}

/**
 * A stick that shows up under the thumb, wherever it lands on the left side, and follows it when
 * it slides past the rim. Only the finger that started it moves it, so the other thumb is free.
 */
@Composable
fun KageMoveStick(engine: KageGameEngine, modifier: Modifier = Modifier) {
    var base by remember { mutableStateOf(Offset.Unspecified) }
    var knob by remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(engine) {
        onDispose {
            engine.input.stickX = 0f
            engine.input.stickY = 0f
        }
    }

    Canvas(
        modifier = modifier
            .testTag("move_stick_area")
            .semantics { contentDescription = "Analógico: mover e apontar os cortes" }
            .systemGestureExclusion()
            .pointerInput(engine) {
                val radius = STICK_RADIUS.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    base = down.position
                    knob = Offset.Zero
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            var d = change.position - base
                            val dist = d.getDistance()
                            if (dist > radius) {
                                val rim = d * (radius / dist)
                                base += d - rim
                                d = rim
                            }
                            knob = d
                            engine.input.stickX = d.x / radius
                            engine.input.stickY = -d.y / radius
                        }
                    } finally {
                        engine.input.stickX = 0f
                        engine.input.stickY = 0f
                        base = Offset.Unspecified
                        knob = Offset.Zero
                    }
                }
            }
    ) {
        val radius = STICK_RADIUS.toPx()
        val held = base != Offset.Unspecified
        // At rest it only hints where the thumb goes
        val center = if (held) base else Offset(radius + 14.dp.toPx(), size.height - radius - 8.dp.toPx())
        val alpha = if (held) 1f else 0.55f
        drawCircle(KageGraphite.copy(alpha = 0.42f * alpha), radius, center)
        drawCircle(KageCopperBright.copy(alpha = 0.75f * alpha), radius, center, style = Stroke(1.8.dp.toPx()))
        drawCircle(KageIndigo.copy(alpha = 0.85f * alpha), radius * 0.44f, center + knob)
        drawCircle((if (held) KageElectricCyan else KageCopperBright).copy(alpha = 0.9f * alpha), radius * 0.44f, center + knob, style = Stroke(2.dp.toPx()))
    }
}

private val STICK_RADIUS = 54.dp
