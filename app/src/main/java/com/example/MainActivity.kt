package com.example

import android.content.Context
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.audio.SoundEngine
import com.example.game.engine.GameRenderer
import com.example.game.sim.AppScreen
import com.example.game.sim.ArenaId
import com.example.game.sim.GameEngine
import com.example.game.sim.GameSettings
import com.example.game.sim.HapticEvent
import com.example.game.sim.PlayerStats
import com.example.game.sim.PreferencesRepo
import com.example.ui.GameHudOverlay
import com.example.ui.GameOverOverlay
import com.example.ui.MainMenuScreen
import com.example.ui.SettingsModal
import com.example.ui.theme.VectrTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var soundEngine: SoundEngine
    private lateinit var prefsRepo: PreferencesRepo

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        soundEngine = SoundEngine()
        prefsRepo = PreferencesRepo(applicationContext)

        setContent {
            VectrTheme {
                VectrApp(
                    soundEngine = soundEngine,
                    prefsRepo = prefsRepo,
                    onHaptic = ::triggerHaptic,
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun triggerHaptic(event: HapticEvent) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator?.hasVibrator() != true) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = when (event) {
                HapticEvent.SHOT -> VibrationEffect.createOneShot(14L, 90)
                HapticEvent.HEADSHOT -> VibrationEffect.createOneShot(32L, 210)
                HapticEvent.KILL -> VibrationEffect.createOneShot(28L, 180)
                HapticEvent.HURT -> VibrationEffect.createOneShot(45L, 190)
            }
            vibrator.vibrate(effect)
        }
    }
}

@Composable
private fun VectrApp(
    soundEngine: SoundEngine,
    prefsRepo: PreferencesRepo,
    onHaptic: (HapticEvent) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val stats by prefsRepo.statsFlow.collectAsStateWithLifecycle(initialValue = PlayerStats())
    val settings by prefsRepo.settingsFlow.collectAsStateWithLifecycle(initialValue = GameSettings())
    val savedArena by prefsRepo.selectedArenaFlow.collectAsStateWithLifecycle(initialValue = ArenaId.BAZAAR)

    var screen by remember { mutableStateOf(AppScreen.MENU) }
    var showMenuSettings by remember { mutableStateOf(false) }

    val engine = remember {
        GameEngine(
            soundEngine = soundEngine,
            onHaptic = onHaptic,
            onGameOver = { score, wave, kills, headshots ->
                scope.launch {
                    screen = AppScreen.GAME_OVER
                    prefsRepo.recordMatchResult(score, wave, kills, headshots)
                }
            },
        )
    }
    val renderer = remember { GameRenderer(engine, savedArena) }
    val hud by engine.hudState.collectAsStateWithLifecycle()

    LaunchedEffect(settings) {
        engine.settings = settings
        soundEngine.enabled = settings.soundEnabled
    }

    BackHandler(enabled = screen != AppScreen.MENU || showMenuSettings) {
        when {
            showMenuSettings -> showMenuSettings = false
            screen == AppScreen.PLAYING -> {
                engine.isPaused = true
                engine.isFiring = false
                screen = AppScreen.PAUSED
            }
            screen == AppScreen.PAUSED -> {
                engine.isPaused = false
                screen = AppScreen.PLAYING
            }
            screen == AppScreen.GAME_OVER -> {
                engine.isPaused = true
                screen = AppScreen.MENU
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (screen == AppScreen.MENU) {
            MainMenuScreen(
                selectedArena = savedArena,
                stats = stats,
                settings = settings,
                onSelectArena = { arena ->
                    scope.launch { prefsRepo.saveArena(arena) }
                    renderer.switchArena(arena)
                },
                onStartGame = {
                    renderer.switchArena(savedArena)
                    engine.resetMatch()
                    engine.isPaused = false
                    screen = AppScreen.PLAYING
                },
                onOpenSettings = { showMenuSettings = true },
                onToggleSound = {
                    val updated = settings.copy(soundEnabled = !settings.soundEnabled)
                    scope.launch { prefsRepo.saveSettings(updated) }
                },
                onCycleQuality = { q ->
                    scope.launch { prefsRepo.saveSettings(settings.copy(quality = q)) }
                },
            )
            if (showMenuSettings) {
                SettingsModal(
                    settings = settings,
                    onUpdate = { updated -> scope.launch { prefsRepo.saveSettings(updated) } },
                    onDismiss = { showMenuSettings = false },
                )
            }
        } else {
            // Live OpenGL ES 3.0 3D Game Viewport
            var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }
            AndroidView(
                factory = { ctx ->
                    GLSurfaceView(ctx).apply {
                        setEGLContextClientVersion(3)
                        preserveEGLContextOnPause = true
                        setRenderer(renderer)
                        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                        glViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            DisposableEffect(Unit) {
                onDispose { glViewRef?.onPause() }
            }

            if (screen == AppScreen.PLAYING) {
                GameHudOverlay(
                    engine = engine,
                    hud = hud,
                    radarWalls = engine.radarWalls,
                    onPause = {
                        engine.isPaused = true
                        engine.isFiring = false
                        screen = AppScreen.PAUSED
                    },
                )
            }

            if (screen == AppScreen.PAUSED) {
                SettingsModal(
                    settings = settings,
                    onUpdate = { updated -> scope.launch { prefsRepo.saveSettings(updated) } },
                    onDismiss = {
                        engine.isPaused = false
                        screen = AppScreen.PLAYING
                    },
                    showMatchButtons = true,
                    onResume = {
                        engine.isPaused = false
                        screen = AppScreen.PLAYING
                    },
                    onRestart = {
                        engine.resetMatch()
                        engine.isPaused = false
                        screen = AppScreen.PLAYING
                    },
                    onExitToMenu = {
                        engine.isPaused = true
                        engine.isFiring = false
                        screen = AppScreen.MENU
                    },
                )
            }

            if (screen == AppScreen.GAME_OVER) {
                GameOverOverlay(
                    hud = hud,
                    bestScore = maxOf(stats.bestScore, hud.score),
                    onRetry = {
                        engine.resetMatch()
                        engine.isPaused = false
                        screen = AppScreen.PLAYING
                    },
                    onMenu = {
                        engine.isPaused = true
                        screen = AppScreen.MENU
                    },
                )
            }
        }
    }
}
