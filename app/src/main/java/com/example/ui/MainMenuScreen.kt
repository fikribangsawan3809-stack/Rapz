package com.example.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.sim.ArenaId
import com.example.game.sim.GameSettings
import com.example.game.sim.GraphicsQuality
import com.example.game.sim.PlayerStats
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCream
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalSlate
import com.example.ui.theme.TacticalSlateElevated

@Composable
fun MainMenuScreen(
    selectedArena: ArenaId,
    stats: PlayerStats,
    settings: GameSettings,
    onSelectArena: (ArenaId) -> Unit,
    onStartGame: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleSound: () -> Unit,
    onCycleQuality: (GraphicsQuality) -> Unit,
) {
    val isPreview = LocalInspectionMode.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TacticalSlate),
    ) {
        // Full-bleed crossfading Arena Hero Artwork
        Crossfade(
            targetState = selectedArena,
            animationSpec = tween(420),
            label = "arena_hero",
        ) { arena ->
            val previewPainter = if (isPreview) painterResource(arena.imageRes) else null
            AsyncImage(
                model = arena.imageRes,
                contentDescription = stringResource(R.string.cd_arena_preview),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Dramatic Valorant-inspired diagonal dark gradient scrim for razor-sharp readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to TacticalSlate.copy(alpha = 0.94f),
                        0.48f to TacticalSlate.copy(alpha = 0.72f),
                        1.0f to TacticalSlate.copy(alpha = 0.25f),
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to TacticalSlate.copy(alpha = 0.55f),
                        0.65f to Color.Transparent,
                        1.0f to TacticalSlate.copy(alpha = 0.90f),
                    )
                )
        )

        // Main Safe-Area Landscape Lobby Layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar: Brand + Best Stats + Quick Settings/Audio
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(5.dp)
                            .height(34.dp)
                            .background(TacticalCrimson),
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 5.sp),
                            color = TacticalCream,
                        )
                        Text(
                            text = stringResource(R.string.game_subtitle),
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.4.sp),
                            color = TacticalCyan,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Best Score badge
                    Row(
                        modifier = Modifier
                            .background(TacticalSlateElevated.copy(alpha = 0.85f), CutCornerShape(6.dp))
                            .border(1.dp, TacticalBorder, CutCornerShape(6.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MilitaryTech,
                            contentDescription = null,
                            tint = TacticalAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.label_best_score),
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalMuted,
                            )
                            Text(
                                text = "${stats.bestScore}  ·  W${stats.bestWave}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TacticalCream,
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleSound,
                        modifier = Modifier
                            .testTag("menu_sound_button")
                            .background(TacticalSlateElevated.copy(alpha = 0.85f), CutCornerShape(6.dp))
                            .border(1.dp, TacticalBorder, CutCornerShape(6.dp)),
                    ) {
                        Icon(
                            imageVector = if (settings.soundEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            contentDescription = stringResource(R.string.label_sound),
                            tint = if (settings.soundEnabled) TacticalCyan else TacticalMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .testTag("menu_settings_button")
                            .background(TacticalSlateElevated.copy(alpha = 0.85f), CutCornerShape(6.dp))
                            .border(1.dp, TacticalBorder, CutCornerShape(6.dp)),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Pengaturan",
                            tint = TacticalCream,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Middle left hero details + Play CTA
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(0.50f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = selectedArena.tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalSlate,
                            modifier = Modifier
                                .background(TacticalCyan, CutCornerShape(3.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                        Text(
                            text = "GRAFIK ${settings.quality.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalAmber,
                            modifier = Modifier
                                .clickable {
                                    val values = GraphicsQuality.entries
                                    val next = values[(values.indexOf(settings.quality) + 1) % values.size]
                                    onCycleQuality(next)
                                }
                                .background(TacticalSlateElevated.copy(alpha = 0.82f), CutCornerShape(3.dp))
                                .border(1.dp, TacticalAmber.copy(alpha = 0.6f), CutCornerShape(3.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }

                    Text(
                        text = selectedArena.title,
                        style = MaterialTheme.typography.displayLarge,
                        color = TacticalCream,
                    )
                    Text(
                        text = selectedArena.subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TacticalCream.copy(alpha = 0.84f),
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Button(
                        onClick = onStartGame,
                        shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 2.dp, bottomStart = 2.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TacticalCrimson,
                            contentColor = TacticalCream,
                        ),
                        modifier = Modifier
                            .testTag("play_button")
                            .height(54.dp)
                            .width(236.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_play),
                            style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 2.sp),
                        )
                    }
                }
            }

            // Bottom Arena Selector Strip (3 distinct maps!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                ArenaId.entries.forEach { arena ->
                    val selected = arena == selectedArena
                    Surface(
                        onClick = { onSelectArena(arena) },
                        shape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp),
                        color = TacticalSlateElevated.copy(alpha = 0.88f),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) TacticalCrimson else TacticalBorder,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(82.dp)
                            .testTag("arena_card_${arena.name.lowercase()}"),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            val previewPainter = if (isPreview) painterResource(arena.imageRes) else null
                            AsyncImage(
                                model = arena.imageRes,
                                contentDescription = arena.title,
                                placeholder = previewPainter,
                                error = previewPainter,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Transparent,
                                                TacticalSlate.copy(alpha = if (selected) 0.72f else 0.88f),
                                            )
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = arena.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (selected) TacticalCream else TacticalCream.copy(alpha = 0.75f),
                                )
                                Text(
                                    text = arena.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) TacticalCrimson else TacticalMuted,
                                )
                            }
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .align(Alignment.TopCenter)
                                        .background(TacticalCrimson),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
