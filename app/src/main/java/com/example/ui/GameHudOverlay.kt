package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.sim.GameEngine
import com.example.game.sim.HudSnapshot
import com.example.game.sim.WeaponType
import com.example.game.world.ArenaMaps
import com.example.game.world.AABB
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCream
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalSlate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GameHudOverlay(
    engine: GameEngine,
    hud: HudSnapshot,
    radarWalls: List<AABB>,
    onPause: () -> Unit,
) {
    var rootSize by remember { mutableStateOf(IntSize(1, 1)) }
    var movePointerId by remember { mutableStateOf<PointerId?>(null) }
    var moveOrigin by remember { mutableStateOf(Offset.Zero) }
    var moveCurrent by remember { mutableStateOf(Offset.Zero) }
    var lookPointerId by remember { mutableStateOf<PointerId?>(null) }
    var lookLast by remember { mutableStateOf(Offset.Zero) }

    val density = LocalDensity.current
    val stickMaxPx = with(density) { 54.dp.toPx() }
    val sensitivityBase = 0.0044f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { rootSize = it }
            // Full-screen multi-touch move (left half) + smooth look (right half)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val halfW = rootSize.width * 0.45f
                        for (change in event.changes) {
                            if (change.changedToDownIgnoreConsumed()) {
                                if (change.position.x < halfW && movePointerId == null) {
                                    movePointerId = change.id
                                    moveOrigin = change.position
                                    moveCurrent = change.position
                                } else if (change.position.x >= halfW && lookPointerId == null) {
                                    lookPointerId = change.id
                                    lookLast = change.position
                                }
                            } else if (change.changedToUpIgnoreConsumed()) {
                                if (change.id == movePointerId) {
                                    movePointerId = null
                                    engine.moveInputX = 0f
                                    engine.moveInputY = 0f
                                } else if (change.id == lookPointerId) {
                                    lookPointerId = null
                                }
                            } else if (change.pressed) {
                                if (change.id == movePointerId) {
                                    val raw = change.position - moveOrigin
                                    val dist = hypot(raw.x, raw.y)
                                    val clamped = if (dist > stickMaxPx) raw * (stickMaxPx / dist) else raw
                                    moveCurrent = moveOrigin + clamped
                                    engine.moveInputX = (clamped.x / stickMaxPx).coerceIn(-1f, 1f)
                                    engine.moveInputY = (-clamped.y / stickMaxPx).coerceIn(-1f, 1f)
                                    change.consume()
                                } else if (change.id == lookPointerId) {
                                    val delta = change.position - lookLast
                                    lookLast = change.position
                                    val mag = hypot(delta.x, delta.y)
                                    // Smooth micro-acceleration: slow drag = pinpoint headshot, fast swipe = quick 180 turn
                                    val accel = 1f + (mag / 38f).coerceAtMost(0.9f)
                                    engine.addLookDelta(delta.x * sensitivityBase * accel, delta.y * sensitivityBase * accel)
                                    change.consume()
                                }
                            }
                        }
                    }
                }
            }
    ) {
        // 1. Damage flash & low-HP vignette
        val lowHpFactor = if (hud.hp < 35) ((35 - hud.hp) / 35f) * 0.45f else 0f
        val vigAlpha = (hud.damageFlash * 0.55f + lowHpFactor).coerceIn(0f, 0.72f)
        if (vigAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, TacticalCrimson.copy(alpha = vigAlpha)),
                        )
                    )
            )
        }

        // 2. OP-7 Tactical Sniper Scope Overlay
        if (hud.weapon == WeaponType.OPERATOR && hud.isAds && !hud.isReloading) {
            SniperScopeOverlay()
        }

        // 3. Dynamic Valorant-style Crosshair + Hitmarker + Damage Arc
        DynamicCrosshair(
            hud = hud,
            modifier = Modifier.align(Alignment.Center),
        )

        // 4. Virtual joystick indicator on left side
        if (movePointerId != null) {
            val baseSizePx = with(density) { 112.dp.toPx() }
            val knobSizePx = with(density) { 44.dp.toPx() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (moveOrigin.x - baseSizePx / 2f).roundToInt(),
                            (moveOrigin.y - baseSizePx / 2f).roundToInt(),
                        )
                    }
                    .size(112.dp)
                    .background(Color.Black.copy(alpha = 0.24f), CircleShape)
                    .border(1.5.dp, TacticalCream.copy(alpha = 0.45f), CircleShape)
            )
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (moveCurrent.x - knobSizePx / 2f).roundToInt(),
                            (moveCurrent.y - knobSizePx / 2f).roundToInt(),
                        )
                    }
                    .size(44.dp)
                    .background(TacticalCream.copy(alpha = 0.72f), CircleShape)
                    .border(2.dp, TacticalCyan, CircleShape)
            )
        } else {
            // Subtle anchor hint so first-time players see immediately where to move
            Box(
                modifier = Modifier
                    .safeDrawingPadding()
                    .align(Alignment.BottomStart)
                    .padding(start = 26.dp, bottom = 78.dp)
                    .size(88.dp)
                    .alpha(0.32f)
                    .border(1.5.dp, TacticalCream, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(TacticalCream.copy(alpha = 0.4f), CircleShape)
                )
            }
        }

        // 5. Wave & Streak Center-Top Banners
        if (hud.waveBannerAlpha > 0.02f) {
            Text(
                text = hud.waveBanner,
                style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 4.sp),
                color = TacticalCream.copy(alpha = hud.waveBannerAlpha.coerceIn(0f, 1f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 74.dp)
                    .background(
                        TacticalSlate.copy(alpha = 0.65f * hud.waveBannerAlpha.coerceIn(0f, 1f)),
                        CutCornerShape(6.dp),
                    )
                    .padding(horizontal = 24.dp, vertical = 6.dp),
            )
        }
        if (hud.streakAlpha > 0.02f && hud.streakBanner.isNotEmpty()) {
            Text(
                text = hud.streakBanner,
                style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 2.5.sp),
                color = TacticalAmber.copy(alpha = hud.streakAlpha.coerceIn(0f, 1f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 122.dp),
            )
        }

        // 6. Safe-area HUD Chrome
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            // TOP-LEFT: Tactical Mini-Radar
            TacticalRadar(
                hud = hud,
                walls = radarWalls,
                modifier = Modifier.align(Alignment.TopStart),
            )

            // TOP-CENTER: Wave / Enemies / Score bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .background(TacticalSlate.copy(alpha = 0.72f), CutCornerShape(6.dp))
                    .border(1.dp, TacticalBorder.copy(alpha = 0.8f), CutCornerShape(6.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                HudMetricChip(label = "WAVE", value = "${hud.wave}", valueColor = TacticalCyan)
                Box(modifier = Modifier.width(1.dp).height(24.dp).background(TacticalBorder))
                HudMetricChip(label = "MUSUH", value = "${hud.enemiesRemainingInWave}", valueColor = TacticalCrimson)
                Box(modifier = Modifier.width(1.dp).height(24.dp).background(TacticalBorder))
                HudMetricChip(label = "SKOR", value = "${hud.score}", valueColor = TacticalCream)
            }

            // TOP-RIGHT: Pause Button & Kill Feed
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${hud.fps} FPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalGreen.copy(alpha = 0.85f),
                        modifier = Modifier
                            .background(TacticalSlate.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                    IconButton(
                        onClick = onPause,
                        modifier = Modifier
                            .testTag("pause_button")
                            .background(TacticalSlate.copy(alpha = 0.76f), CutCornerShape(6.dp))
                            .border(1.dp, TacticalBorder, CutCornerShape(6.dp)),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = stringResource(R.string.cd_pause_game),
                            tint = TacticalCream,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // Kill feed badges
                hud.killFeed.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .background(TacticalSlate.copy(alpha = 0.78f), CutCornerShape(4.dp))
                            .border(
                                1.dp,
                                if (entry.isHeadshot) TacticalAmber.copy(alpha = 0.75f) else TacticalCrimson.copy(alpha = 0.55f),
                                CutCornerShape(4.dp),
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = entry.weaponCode,
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalCream,
                        )
                        if (entry.isHeadshot) {
                            Icon(
                                imageVector = Icons.Filled.GpsFixed,
                                contentDescription = null,
                                tint = TacticalAmber,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                        Text(
                            text = entry.victim,
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalCrimson,
                        )
                    }
                }
            }

            // BOTTOM-LEFT: HP & Shield Status Bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .background(TacticalSlate.copy(alpha = 0.74f), CutCornerShape(topEnd = 10.dp, bottomStart = 4.dp))
                    .border(1.dp, TacticalBorder.copy(alpha = 0.85f), CutCornerShape(topEnd = 10.dp, bottomStart = 4.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .width(168.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${hud.hp}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (hud.hp <= 30) TacticalCrimson else TacticalCream,
                        )
                        Text(
                            text = "HP",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalMuted,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    }
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${hud.shield}",
                            style = MaterialTheme.typography.titleMedium,
                            color = TacticalCyan,
                        )
                        Text(
                            text = "SHD",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalMuted,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { (hud.hp / hud.maxHp.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(2.dp)),
                    color = if (hud.hp <= 30) TacticalCrimson else TacticalGreen,
                    trackColor = TacticalSlate,
                )
                LinearProgressIndicator(
                    progress = { (hud.shield / hud.maxShield.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                    color = TacticalCyan,
                    trackColor = TacticalSlate,
                )
            }

            // BOTTOM-CENTER: Weapon Switcher + Ammo Display
            Column(
                modifier = Modifier.align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WeaponType.entries.forEach { w ->
                        val selected = hud.weapon == w
                        val accent = Color(w.accentHex)
                        Surface(
                            onClick = { engine.weaponSwitchRequested = w },
                            shape = CutCornerShape(4.dp),
                            color = if (selected) accent.copy(alpha = 0.28f) else TacticalSlate.copy(alpha = 0.7f),
                            border = androidx.compose.foundation.BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) accent else TacticalBorder.copy(alpha = 0.7f),
                            ),
                            modifier = Modifier.testTag("weapon_slot_${w.shortCode.lowercase()}"),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = w.shortCode,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) TacticalCream else TacticalMuted,
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .background(TacticalSlate.copy(alpha = 0.76f), CutCornerShape(4.dp))
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (hud.isReloading) {
                        Text(
                            text = "ISI ULANG ${(hud.reloadProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = TacticalAmber,
                        )
                    } else {
                        Text(
                            text = "${hud.ammo}",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (hud.ammo <= 5) TacticalCrimson else TacticalCream,
                        )
                        Text(
                            text = "/ ${hud.maxAmmo} · ${hud.weapon.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalMuted,
                        )
                    }
                }
            }

            // BOTTOM-RIGHT: Ergonomic FPS Action Cluster (Fire supports drag-to-aim!)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 6.dp)
                    .size(196.dp),
            ) {
                // FIRE Button (supports simultaneous look-drag while held!)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 4.dp, top = 28.dp)
                        .size(86.dp)
                        .testTag("fire_button")
                        .background(
                            Brush.radialGradient(
                                listOf(TacticalCrimson.copy(alpha = 0.88f), TacticalCrimson.copy(alpha = 0.45f))
                            ),
                            CircleShape,
                        )
                        .border(2.5.dp, TacticalCream.copy(alpha = 0.9f), CircleShape)
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                var fireLast = Offset.Zero
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val active = ev.changes.firstOrNull { it.pressed }
                                    if (active != null) {
                                        if (active.changedToDownIgnoreConsumed()) {
                                            engine.isFiring = true
                                            fireLast = active.position
                                        } else {
                                            val delta = active.position - fireLast
                                            fireLast = active.position
                                            val mag = hypot(delta.x, delta.y)
                                            val accel = 1f + (mag / 38f).coerceAtMost(0.8f)
                                            engine.addLookDelta(delta.x * sensitivityBase * accel, delta.y * sensitivityBase * accel)
                                        }
                                        active.consume()
                                    } else {
                                        engine.isFiring = false
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.GpsFixed,
                        contentDescription = stringResource(R.string.cd_fire_weapon),
                        tint = TacticalCream,
                        modifier = Modifier.size(34.dp),
                    )
                }

                // ADS / Scope Button
                TacticalActionCircle(
                    icon = Icons.Filled.CenterFocusStrong,
                    contentDesc = stringResource(R.string.cd_ads_toggle),
                    active = hud.isAds,
                    activeColor = TacticalAmber,
                    onClick = { engine.adsToggleRequested = true },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 10.dp, top = 4.dp)
                        .testTag("ads_button"),
                )

                // Reload Button
                TacticalActionCircle(
                    icon = Icons.Filled.Refresh,
                    contentDesc = stringResource(R.string.cd_reload_weapon),
                    active = hud.isReloading,
                    activeColor = TacticalCyan,
                    onClick = { engine.reloadRequested = true },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp, end = 24.dp)
                        .testTag("reload_button"),
                )

                // Jump Button
                TacticalActionCircle(
                    icon = Icons.Outlined.KeyboardArrowUp,
                    contentDesc = stringResource(R.string.cd_jump),
                    active = false,
                    activeColor = TacticalCyan,
                    onClick = { engine.jumpRequested = true },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(top = 4.dp, start = 12.dp)
                        .testTag("jump_button"),
                )

                // Crouch Button
                TacticalActionCircle(
                    icon = Icons.Outlined.KeyboardArrowDown,
                    contentDesc = stringResource(R.string.cd_crouch),
                    active = hud.isCrouching,
                    activeColor = TacticalCyan,
                    onClick = { engine.crouchToggleRequested = true },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(end = 22.dp, bottom = 2.dp)
                        .testTag("crouch_button"),
                )
            }
        }
    }
}

@Composable
private fun TacticalActionCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) activeColor.copy(alpha = 0.34f) else TacticalSlate.copy(alpha = 0.72f),
        border = androidx.compose.foundation.BorderStroke(
            width = if (active) 2.dp else 1.2.dp,
            color = if (active) activeColor else TacticalCream.copy(alpha = 0.55f),
        ),
        modifier = modifier.size(50.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = if (active) activeColor else TacticalCream,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun HudMetricChip(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TacticalMuted)
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = valueColor)
    }
}

@Composable
private fun DynamicCrosshair(hud: HudSnapshot, modifier: Modifier = Modifier) {
    val crossColor = when {
        hud.isEnemyUnderCrosshair -> TacticalCrimson
        else -> TacticalCyan
    }
    Canvas(modifier = modifier.size(120.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val gap = (5.dp.toPx() + hud.crosshairSpread * 1.15f) * (if (hud.isAds) 0.55f else 1f)
        val arm = if (hud.isAds) 6.dp.toPx() else 8.dp.toPx()
        val strokeW = 2.dp.toPx()

        if (!(hud.weapon == WeaponType.OPERATOR && hud.isAds)) {
            // Center precision dot
            drawCircle(color = crossColor, radius = 1.8.dp.toPx(), center = Offset(cx, cy))
            // 4 crisp tactical lines
            drawLine(crossColor, Offset(cx - gap - arm, cy), Offset(cx - gap, cy), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(crossColor, Offset(cx + gap, cy), Offset(cx + gap + arm, cy), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(crossColor, Offset(cx, cy - gap - arm), Offset(cx, cy - gap), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(crossColor, Offset(cx, cy + gap), Offset(cx, cy + gap + arm), strokeWidth = strokeW, cap = StrokeCap.Round)
        }

        // Hitmarker X on impact
        if (hud.hitMarkerAlpha > 0.02f) {
            val hmColor = when {
                hud.hitMarkerHeadshot -> TacticalAmber
                hud.hitMarkerKill -> TacticalCrimson
                else -> TacticalCream
            }.copy(alpha = hud.hitMarkerAlpha)
            val d0 = 6.dp.toPx()
            val d1 = if (hud.hitMarkerKill) 16.dp.toPx() else 12.dp.toPx()
            val hw = if (hud.hitMarkerHeadshot || hud.hitMarkerKill) 2.6.dp.toPx() else 1.8.dp.toPx()
            drawLine(hmColor, Offset(cx - d1, cy - d1), Offset(cx - d0, cy - d0), strokeWidth = hw, cap = StrokeCap.Round)
            drawLine(hmColor, Offset(cx + d1, cy - d1), Offset(cx + d0, cy - d0), strokeWidth = hw, cap = StrokeCap.Round)
            drawLine(hmColor, Offset(cx - d1, cy + d1), Offset(cx - d0, cy + d0), strokeWidth = hw, cap = StrokeCap.Round)
            drawLine(hmColor, Offset(cx + d1, cy + d1), Offset(cx + d0, cy + d0), strokeWidth = hw, cap = StrokeCap.Round)
        }

        // Directional damage arc pointing toward attacker
        if (hud.damageIndicatorAlpha > 0.02f) {
            rotate(degrees = hud.damageAngleDeg - 90f, pivot = Offset(cx, cy)) {
                val r = 44.dp.toPx()
                drawArc(
                    color = TacticalCrimson.copy(alpha = hud.damageIndicatorAlpha * 0.85f),
                    startAngle = -28f,
                    sweepAngle = 56f,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}

@Composable
private fun SniperScopeOverlay() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = size.minDimension * 0.44f

        val outerPath = Path().apply {
            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
            addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
            addOval(androidx.compose.ui.geometry.Rect(cx - radius, cy - radius, cx + radius, cy + radius))
        }
        drawPath(outerPath, color = Color.Black.copy(alpha = 0.94f))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                center = Offset(cx, cy),
                radius = radius,
            ),
            radius = radius,
            center = Offset(cx, cy),
        )
        drawCircle(color = TacticalAmber.copy(alpha = 0.65f), radius = radius, center = Offset(cx, cy), style = Stroke(width = 2.dp.toPx()))
        // Fine mil-dot reticle lines
        drawLine(Color.Black, Offset(cx - radius, cy), Offset(cx + radius, cy), strokeWidth = 2f)
        drawLine(Color.Black, Offset(cx, cy - radius), Offset(cx, cy + radius), strokeWidth = 2f)
        for (i in 1..3) {
            val tick = radius * (i * 0.22f)
            drawLine(Color.Black, Offset(cx - tick, cy - 5.dp.toPx()), Offset(cx - tick, cy + 5.dp.toPx()), strokeWidth = 1.6f)
            drawLine(Color.Black, Offset(cx + tick, cy - 5.dp.toPx()), Offset(cx + tick, cy + 5.dp.toPx()), strokeWidth = 1.6f)
            drawLine(Color.Black, Offset(cx - 5.dp.toPx(), cy + tick), Offset(cx + 5.dp.toPx(), cy + tick), strokeWidth = 1.6f)
        }
        drawCircle(color = TacticalCrimson, radius = 3.dp.toPx(), center = Offset(cx, cy))
    }
}

@Composable
private fun TacticalRadar(
    hud: HudSnapshot,
    walls: List<AABB>,
    modifier: Modifier = Modifier,
) {
    val sizeDp = 104.dp
    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(TacticalSlate.copy(alpha = 0.78f))
            .border(1.5.dp, TacticalCyan.copy(alpha = 0.65f), CircleShape),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val scale = size.width / (ArenaMaps.HALF_SIZE * 2.05f)
            val rad = hud.playerYawDeg * (PI / 180.0).toFloat()
            val c = cos(rad)
            val s = sin(rad)

            fun toRadar(wx: Float, wz: Float): Offset {
                val dx = wx - hud.playerX
                val dz = wz - hud.playerZ
                // Rotate so player's forward faces UP on radar
                val rx = dx * c - dz * s
                val rz = dx * s + dz * c
                return Offset(cx + rx * scale, cy + rz * scale)
            }

            // FOV cone pointing UP
            val conePath = Path().apply {
                moveTo(cx, cy)
                lineTo(cx - size.width * 0.24f, cy - size.height * 0.42f)
                lineTo(cx + size.width * 0.24f, cy - size.height * 0.42f)
                close()
            }
            drawPath(conePath, color = TacticalCyan.copy(alpha = 0.14f))

            // Draw real arena walls
            for (w in walls) {
                val p1 = toRadar(w.minX, w.minZ)
                val p2 = toRadar(w.maxX, w.minZ)
                val p3 = toRadar(w.maxX, w.maxZ)
                val p4 = toRadar(w.minX, w.maxZ)
                val path = Path().apply {
                    moveTo(p1.x, p1.y)
                    lineTo(p2.x, p2.y)
                    lineTo(p3.x, p3.y)
                    lineTo(p4.x, p4.y)
                    close()
                }
                drawPath(path, color = TacticalCream.copy(alpha = 0.26f))
            }

            // Enemy blips
            for (blip in hud.radarBlips) {
                val pt = toRadar(blip.x, blip.z)
                val distFromCenter = hypot(pt.x - cx, pt.y - cy)
                if (distFromCenter < cx - 3.dp.toPx()) {
                    val col = when {
                        blip.isHeavy -> TacticalAmber
                        blip.isSniper -> Color(0xFFD946EF)
                        else -> TacticalCrimson
                    }
                    drawCircle(color = col, radius = 3.5.dp.toPx(), center = pt)
                }
            }

            // Player chevron at center
            val playerDot = Path().apply {
                moveTo(cx, cy - 5.dp.toPx())
                lineTo(cx - 3.5.dp.toPx(), cy + 3.5.dp.toPx())
                lineTo(cx + 3.5.dp.toPx(), cy + 3.5.dp.toPx())
                close()
            }
            drawPath(playerDot, color = TacticalCyan)
        }
    }
}
