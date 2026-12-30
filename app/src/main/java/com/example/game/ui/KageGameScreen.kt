package com.example.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.game.assets.KageAssetStore
import com.example.game.audio.CombatSounds
import com.example.game.audio.Music
import com.example.game.engine.KageGameEngine
import com.example.game.model.Difficulty
import com.example.game.model.HudSnapshot
import com.example.game.model.EnemyType
import com.example.game.model.MemoryKeeper
import com.example.game.model.Room
import com.example.game.model.SavedGame
import com.example.game.model.ScreenMode
import com.example.game.render.KageWorldCanvas
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun KageGameScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var assetStore by remember { mutableStateOf<KageAssetStore?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            assetStore = KageAssetStore.load(context)
        } catch (e: Exception) {
            loadError = e.message ?: "Erro ao carregar recursos da fase F01."
        }
    }

    if (loadError != null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(KageGraphiteDeep),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = loadError ?: "",
                style = MaterialTheme.typography.bodyMedium.copy(color = KageDangerRed)
            )
        }
        return
    }

    val assets = assetStore
    if (assets == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(KageGraphiteDeep),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(color = KageElectricCyan, trackColor = KageIndigo)
                Text(
                    text = "KAGE — CARREGANDO F01...",
                    style = MaterialTheme.typography.labelSmall.copy(color = KageAmber)
                )
            }
        }
        return
    }

    val difficulty = remember { DifficultySetting(context.applicationContext) }
    val engine = remember { KageGameEngine().apply { chooseDifficulty(difficulty.mode) } }
    val moveControl = remember { MoveControlSetting(context.applicationContext) }
    val sounds = remember { CombatSounds(context.applicationContext) }
    val music = remember { Music(context.applicationContext) }
    var musicOn by remember { mutableStateOf(music.on) }
    val keeper = remember { PhoneKeeper(context.applicationContext) }
    DisposableEffect(sounds) { onDispose { sounds.release(); music.release() } }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, sounds) {
        val watch = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) { sounds.hush(); music.hush() } else if (event == Lifecycle.Event.ON_RESUME) { sounds.wake(); music.wake() }
        }
        owner.lifecycle.addObserver(watch)
        onDispose { owner.lifecycle.removeObserver(watch) }
    }
    var frameTick by remember { mutableLongStateOf(0L) }
    var look by remember(assets) { mutableStateOf(assets.kage) }
    var wanted by remember(assets) { mutableStateOf(assets.kage.id) }
    LaunchedEffect(assets, wanted) { if (look.id != wanted) look = assets.look(wanted) }
    var arenaPanel by remember { mutableStateOf(ArenaPanel.OPTIONS) }
    var arranging by remember { mutableStateOf(false) }
    var hud by remember { mutableStateOf(engine.buildHudSnapshot()) }
    SideEffect { engine.style = if (hud.training) look.style else assets.kage.style }
    val focusRequester = remember { FocusRequester() }

    // Real-time game loop synchronized to display VSync via withFrameNanos
    LaunchedEffect(engine) {
        var lastFrameNs = 0L
        var hudAccum = 0f
        while (true) {
            withFrameNanos { nowNs ->
                if (lastFrameNs == 0L) {
                    lastFrameNs = nowNs
                }
                val rawDt = ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
                lastFrameNs = nowNs

                engine.stepFrame(rawDt)
                engine.fx.drainCues(sounds::play)
                music.update(pieceFor(engine), engine.inFight, rawDt)
                frameTick++

                // Refresh Compose HUD snapshot at ~20Hz or immediately on screen state change
                hudAccum += rawDt
                if (hudAccum >= 0.05f || hud.screenMode != engine.screenMode) {
                    hudAccum = 0f
                    hud = engine.buildHudSnapshot()
                }
            }
        }
    }

    // The pictures of the room Kage is in, and of the ones its doors lead to, read away from the thread that draws
    LaunchedEffect(hud.roomId) {
        val room = engine.phase?.room ?: return@LaunchedEffect
        withContext(Dispatchers.IO) { assets.rooms.prepare(assets.level, room) }
    }

    fun begin(saved: SavedGame?, from: Room?) {
        // Trying out a room leaves the saved game alone
        engine.startPhase(assets.level, if (from != null) MemoryKeeper() else keeper, saved, from?.id)
        engine.phase?.shown = { assets.rooms.ready == it.id }
        hud = engine.buildHudSnapshot()
    }

    // Request keyboard focus whenever entering active play
    LaunchedEffect(hud.screenMode) {
        if (hud.screenMode == ScreenMode.PLAYING) {
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    // Handle Android Back gesture gracefully across non-Title states
    BackHandler(enabled = arranging || hud.screenMode != ScreenMode.TITLE) {
        if (arranging) {
            arranging = false
            return@BackHandler
        }
        when (engine.screenMode) {
            ScreenMode.PLAYING -> {
                engine.screenMode = ScreenMode.PAUSED
                hud = engine.buildHudSnapshot()
            }
            ScreenMode.PAUSED -> {
                engine.screenMode = ScreenMode.PLAYING
                arenaPanel = ArenaPanel.OPTIONS
                hud = engine.buildHudSnapshot()
            }
            ScreenMode.DEFEAT, ScreenMode.VICTORY -> {
                engine.resetStage(keepTitle = true)
                hud = engine.buildHudSnapshot()
            }
            ScreenMode.SCENE -> engine.skipScene()
            ScreenMode.TITLE -> Unit
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(KageGraphiteDeep)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                handleHardwareKeyEvent(keyEvent, engine) {
                    hud = engine.buildHudSnapshot()
                }
            }
    ) {
        when (hud.screenMode) {
            ScreenMode.TITLE -> {
                if (!arranging) KageTitleScreen(
                    assets = assets,
                    moveControl = moveControl,
                    difficulty = difficulty.mode,
                    saved = remember { keeper.unfinished() },
                    onContinue = {
                        keeper.unfinished()?.let { difficulty.choose(it.difficulty); begin(it, null) }
                    },
                    onStart = { room, mode ->
                        difficulty.choose(mode)
                        engine.chooseDifficulty(mode)
                        if (room == null) keeper.forget()
                        begin(null, room)
                    },
                    onArrange = { arranging = true },
                    onArena = {
                        engine.startTraining()
                        hud = engine.buildHudSnapshot()
                    }
                )
            }
            else -> {
                val arena = engine.training
                val scene = engine.scene
                // Live 6-layer parallax world + sprites + VFX
                if (scene == null) KageWorldCanvas(
                    engine = engine,
                    assets = assets,
                    frameTick = frameTick,
                    look = if (arena != null) look else assets.kage
                )

                // UI01 HUD (bars, Boss bar, measured FPS, brightness toggle, dialogue)
                if (arena != null) ArenaBar(
                    hud = hud,
                    arena = arena,
                    engine = engine,
                    versions = assets.versions,
                    look = look,
                    onLook = { wanted = it },
                    onPanel = {
                        arenaPanel = it
                        engine.screenMode = ScreenMode.PAUSED
                        hud = engine.buildHudSnapshot()
                    }
                ) else if (scene == null) KageHudOverlay(
                    hud = hud,
                    onPauseClick = {
                        engine.screenMode = ScreenMode.PAUSED
                        hud = engine.buildHudSnapshot()
                    },
                    onToggleBrightness = {
                        engine.highBrightness = !engine.highBrightness
                        hud = engine.buildHudSnapshot()
                    },
                    onInteractClick = {
                        engine.input.interactPressed = true
                    }
                )

                if (scene != null) SceneOverlay(scene, frameTick, onNext = engine::nextLine, onSkip = engine::skipScene)

                // Large multi-touch controls during active gameplay
                if (hud.screenMode == ScreenMode.PLAYING) {
                    KageTouchControls(engine = engine, hud = hud, useStick = moveControl.useStick, layout = moveControl.layout)
                }

                val changeDifficulty = { mode: Difficulty ->
                    difficulty.choose(mode)
                    engine.chooseDifficulty(mode)
                    hud = engine.buildHudSnapshot()
                }

                // Pause / Defeat / Victory overlays
                if (arena != null) {
                    if (hud.screenMode == ScreenMode.PAUSED && !arranging) ArenaPanels(
                        panel = arenaPanel,
                        arena = arena,
                        engine = engine,
                        moveControl = moveControl,
                        onDifficulty = changeDifficulty,
                        onArrange = { arranging = true },
                        onResume = {
                            engine.screenMode = ScreenMode.PLAYING
                            arenaPanel = ArenaPanel.OPTIONS
                            hud = engine.buildHudSnapshot()
                        },
                        onLeave = {
                            arenaPanel = ArenaPanel.OPTIONS
                            engine.resetStage(keepTitle = true)
                            hud = engine.buildHudSnapshot()
                        }
                    )
                } else when (if (arranging) ScreenMode.PLAYING else hud.screenMode) {
                    ScreenMode.PAUSED -> {
                        KagePauseOverlay(
                            hud = hud,
                            moveControl = moveControl,
                            onDifficulty = changeDifficulty,
                            onArrange = { arranging = true },
                            onResume = {
                                engine.screenMode = ScreenMode.PLAYING
                                hud = engine.buildHudSnapshot()
                            },
                            onRestartCheckpoint = {
                                engine.respawnAtCheckpoint()
                                hud = engine.buildHudSnapshot()
                            },
                            musicOn = musicOn,
                            onMusic = { music.turn(it); musicOn = it },
                            onBackTitle = {
                                engine.resetStage(keepTitle = true)
                                hud = engine.buildHudSnapshot()
                            }
                        )
                    }
                    ScreenMode.DEFEAT -> {
                        KageDefeatOverlay(
                            hud = hud,
                            onDifficulty = changeDifficulty,
                            onPrimaryAction = {
                                engine.respawnAtCheckpoint()
                                hud = engine.buildHudSnapshot()
                            },
                            onBackTitle = {
                                engine.resetStage(keepTitle = true)
                                hud = engine.buildHudSnapshot()
                            }
                        )
                    }
                    ScreenMode.VICTORY -> {
                        PhaseEndOverlay(
                            hud = hud,
                            onAgain = { keeper.forget(); begin(null, null) },
                            onTitle = {
                                engine.resetStage(keepTitle = true)
                                hud = engine.buildHudSnapshot()
                            }
                        )
                    }
                    else -> Unit
                }
            }
        }
        if (arranging) ControlEditorScreen(moveControl, onDone = { arranging = false })
    }
}

/** What should be heard now. */
private fun pieceFor(engine: KageGameEngine): String {
    if (engine.training != null) return ""
    if (engine.screenMode == ScreenMode.TITLE) return "abertura"
    engine.scene?.let { return it.script.music }
    val phase = engine.phase ?: return ""
    if (engine.bossArenaLocked) return if (engine.enemies.any { it.type == EnemyType.B01_ASH_GUARDIAN && it.bossPhase == 2 }) "chefe2" else "chefe1"
    return phase.room.music
}

private fun handleHardwareKeyEvent(
    event: KeyEvent,
    engine: KageGameEngine,
    onModeChanged: () -> Unit
): Boolean {
    val isDown = event.type == KeyEventType.KeyDown
    val isUp = event.type == KeyEventType.KeyUp
    if (!isDown && !isUp) return false

    if (isDown && (event.key == Key.Escape || event.key == Key.P)) {
        if (engine.screenMode == ScreenMode.PLAYING) {
            engine.screenMode = ScreenMode.PAUSED
            onModeChanged()
            return true
        } else if (engine.screenMode == ScreenMode.PAUSED) {
            engine.screenMode = ScreenMode.PLAYING
            onModeChanged()
            return true
        }
    }

    if (engine.screenMode == ScreenMode.SCENE) {
        if (isDown && (event.key == Key.Spacebar || event.key == Key.Enter || event.key == Key.J || event.key == Key.E)) engine.nextLine()
        return true
    }
    if (engine.screenMode != ScreenMode.PLAYING) return false

    when (event.key) {
        Key.A, Key.DirectionLeft -> {
            engine.input.moveLeft = isDown
            return true
        }
        Key.D, Key.DirectionRight -> {
            engine.input.moveRight = isDown
            return true
        }
        Key.Spacebar -> {
            if (isDown) engine.input.jumpPressed = true
            return true
        }
        Key.W, Key.DirectionUp -> {
            engine.input.moveUp = isDown
            if (isDown && !engine.input.attackPressed) engine.input.jumpPressed = true
            return true
        }
        Key.S, Key.DirectionDown -> {
            engine.input.moveDown = isDown
            return true
        }
        Key.J, Key.Z, Key.Enter -> {
            if (isDown) engine.input.attackPressed = true
            return true
        }
        Key.H, Key.U, Key.V -> {
            if (isDown) engine.input.heavyPressed = true
            return true
        }
        Key.ShiftLeft, Key.ShiftRight, Key.L -> {
            if (isDown) engine.input.dashPressed = true
            return true
        }
        Key.CtrlLeft, Key.CtrlRight, Key.C, Key.I -> {
            if (isDown && !engine.input.parryHeld) {
                engine.input.parryPressed = true
            }
            engine.input.parryHeld = isDown
            return true
        }
        Key.K, Key.X, Key.One -> {
            if (isDown) engine.input.powerPressed = true
            return true
        }
        Key.Q -> {
            if (isDown) engine.input.healPressed = true
            return true
        }
        Key.E -> {
            if (isDown) engine.input.interactPressed = true
            return true
        }
        else -> return false
    }
}
