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
import com.example.game.model.ControlLayout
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

    // Arrows and stick each keep their own arrangement, since what fits over one may cover the other
    private var withStick by mutableStateOf(ControlLayout.read(prefs.getString("lugares_analogico", null)))
    private var withArrows by mutableStateOf(ControlLayout.read(prefs.getString("lugares_setas", null)))

    val layout: ControlLayout get() = if (useStick) withStick else withArrows

    fun arrange(layout: ControlLayout) {
        if (useStick) withStick = layout else withArrows = layout
        prefs.edit().putString(if (useStick) "lugares_analogico" else "lugares_setas", layout.write()).apply()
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
 * @param rest where the hint is drawn while nobody touches it, in dp from the top left of the area; the corner if null
 */
@Composable
fun KageMoveStick(engine: KageGameEngine, modifier: Modifier = Modifier, size: Float = ControlLayout.STICK_SIZE, rest: Offset? = null) {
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
            .pointerInput(engine, size) {
                val radius = size.dp.toPx() / 2f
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
        val radius = size.dp.toPx() / 2f
        val held = base != Offset.Unspecified
        // At rest, only a thin ring hints where the thumb goes
        val center = if (held) base else if (rest != null) Offset(rest.x.dp.toPx(), rest.y.dp.toPx()) else Offset(radius + 8.dp.toPx(), this.size.height - radius - 4.dp.toPx())
        if (!held) {
            drawCircle(KageAshText.copy(alpha = 0.20f), radius * 0.86f, center, style = Stroke(1.2.dp.toPx()))
            drawCircle(KageAshText.copy(alpha = 0.16f), radius * 0.34f, center)
            return@Canvas
        }
        drawCircle(KageGraphite.copy(alpha = 0.26f), radius, center)
        drawCircle(KageCopperBright.copy(alpha = 0.50f), radius, center, style = Stroke(1.4.dp.toPx()))
        drawCircle(KageIndigo.copy(alpha = 0.55f), radius * 0.42f, center + knob)
        drawCircle(KageElectricCyan.copy(alpha = 0.70f), radius * 0.42f, center + knob, style = Stroke(1.6.dp.toPx()))
    }
}
