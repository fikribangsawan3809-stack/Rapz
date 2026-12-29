package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.sim.GameSettings
import com.example.game.sim.GraphicsQuality
import com.example.game.sim.HudSnapshot
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCream
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TacticalSlateElevated
import kotlin.math.roundToInt

@Composable
fun SettingsModal(
    settings: GameSettings,
    onUpdate: (GameSettings) -> Unit,
    onDismiss: () -> Unit,
    showMatchButtons: Boolean = false,
    onResume: () -> Unit = {},
    onRestart: () -> Unit = {},
    onExitToMenu: () -> Unit = {},
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TacticalSlate.copy(alpha = 0.80f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp),
            color = TacticalSlateElevated,
            border = BorderStroke(1.5.dp, TacticalBorder),
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(0.88f)
                .padding(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (showMatchButtons) stringResource(R.string.label_paused) else "PENGATURAN",
                    style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 3.sp),
                    color = TacticalCream,
                )

                // Sensitivity slider
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.label_sensitivity), style = MaterialTheme.typography.bodyLarge, color = TacticalCream)
                        Text(
                            text = "${(settings.sensitivity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = TacticalCyan,
                        )
                    }
                    Slider(
                        value = settings.sensitivity,
                        onValueChange = { onUpdate(settings.copy(sensitivity = it)) },
                        valueRange = 0.35f..2.2f,
                        colors = SliderDefaults.colors(
                            thumbColor = TacticalCrimson,
                            activeTrackColor = TacticalCrimson,
                            inactiveTrackColor = TacticalBorder,
                        ),
                        modifier = Modifier.testTag("sensitivity_slider"),
                    )
                }

                // Graphics quality selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.label_graphics), style = MaterialTheme.typography.bodyLarge, color = TacticalCream)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GraphicsQuality.entries.forEach { q ->
                            val selected = settings.quality == q
                            Surface(
                                onClick = { onUpdate(settings.copy(quality = q)) },
                                shape = CutCornerShape(4.dp),
                                color = if (selected) TacticalAmber.copy(alpha = 0.25f) else TacticalSlate,
                                border = BorderStroke(1.dp, if (selected) TacticalAmber else TacticalBorder),
                            ) {
                                Text(
                                    text = q.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) TacticalAmber else TacticalMuted,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }

                ToggleRow(
                    label = stringResource(R.string.label_auto_fire),
                    checked = settings.autoFire,
                    onCheckedChange = { onUpdate(settings.copy(autoFire = it)) },
                )
                ToggleRow(
                    label = stringResource(R.string.label_aim_assist),
                    checked = settings.aimAssist,
                    onCheckedChange = { onUpdate(settings.copy(aimAssist = it)) },
                )
                ToggleRow(
                    label = stringResource(R.string.label_sound),
                    checked = settings.soundEnabled,
                    onCheckedChange = { onUpdate(settings.copy(soundEnabled = it)) },
                )
                ToggleRow(
                    label = stringResource(R.string.label_invert_y),
                    checked = settings.invertY,
                    onCheckedChange = { onUpdate(settings.copy(invertY = it)) },
                )

                Spacer(modifier = Modifier.height(4.dp))
                if (showMatchButtons) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onResume,
                            shape = CutCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TacticalCrimson),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("resume_button"),
                        ) {
                            Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onRestart,
                            shape = CutCornerShape(6.dp),
                            border = BorderStroke(1.dp, TacticalCyan),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("restart_button"),
                        ) {
                            Text(stringResource(R.string.action_retry), style = MaterialTheme.typography.labelLarge, color = TacticalCyan)
                        }
                    }
                    OutlinedButton(
                        onClick = onExitToMenu,
                        shape = CutCornerShape(6.dp),
                        border = BorderStroke(1.dp, TacticalBorder),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("exit_menu_button"),
                    ) {
                        Text(stringResource(R.string.action_change_arena), style = MaterialTheme.typography.labelLarge, color = TacticalMuted)
                    }
                } else {
                    Button(
                        onClick = onDismiss,
                        shape = CutCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TacticalCrimson),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("close_settings_button"),
                    ) {
                        Text("SELESAI", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = TacticalCream)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = TacticalCream,
                checkedTrackColor = TacticalCyan,
                uncheckedThumbColor = TacticalMuted,
                uncheckedTrackColor = TacticalSlate,
            ),
        )
    }
}

@Composable
fun GameOverOverlay(
    hud: HudSnapshot,
    bestScore: Int,
    onRetry: () -> Unit,
    onMenu: () -> Unit,
) {
    val accuracy = if (hud.shotsFired > 0) ((hud.shotsHit.toFloat() / hud.shotsFired) * 100f).roundToInt() else 0
    val hsPct = if (hud.kills > 0) ((hud.headshots.toFloat() / hud.kills) * 100f).roundToInt() else 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TacticalSlate.copy(alpha = 0.84f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp),
            color = TacticalSlateElevated,
            border = BorderStroke(2.dp, TacticalCrimson.copy(alpha = 0.85f)),
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(0.86f)
                .padding(16.dp),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.label_gameover),
                    style = MaterialTheme.typography.displayLarge.copy(letterSpacing = 6.sp),
                    color = TacticalCrimson,
                )
                if (hud.score >= bestScore && hud.score > 0) {
                    Text(
                        text = "REKOR BARU!",
                        style = MaterialTheme.typography.labelLarge,
                        color = TacticalSlate,
                        modifier = Modifier
                            .background(TacticalAmber, CutCornerShape(4.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ResultStat(stringResource(R.string.label_score), "${hud.score}", TacticalCream)
                    ResultStat(stringResource(R.string.label_wave), "${hud.wave}", TacticalCyan)
                    ResultStat(stringResource(R.string.label_kills), "${hud.kills}", TacticalCrimson)
                    ResultStat("HS%", "$hsPct%", TacticalAmber)
                    ResultStat("AKURASI", "$accuracy%", TacticalCyan)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        onClick = onRetry,
                        shape = CutCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TacticalCrimson),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("gameover_retry_button"),
                    ) {
                        Text(stringResource(R.string.action_retry), style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onMenu,
                        shape = CutCornerShape(6.dp),
                        border = BorderStroke(1.dp, TacticalBorder),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("gameover_menu_button"),
                    ) {
                        Text(stringResource(R.string.action_change_arena), style = MaterialTheme.typography.labelLarge, color = TacticalCream)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TacticalMuted)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, style = MaterialTheme.typography.headlineMedium, color = color)
    }
}
