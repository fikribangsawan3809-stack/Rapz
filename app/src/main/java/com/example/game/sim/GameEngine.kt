package com.example.game.sim

import com.example.game.audio.SoundEngine
import com.example.game.world.AABB
import com.example.game.world.BuiltArena
import com.example.game.world.Vec3
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class EnemyBot(
    val id: Int,
    val archetype: BotArchetype,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float = 0f,
    var hp: Float = archetype.maxHp,
    var strafeDir: Float = if (Random.nextBoolean()) 1f else -1f,
    var strafeTimer: Float = Random.nextFloat() * 1.8f + 0.8f,
    var fireCooldown: Float = archetype.fireInterval * (0.6f + Random.nextFloat() * 0.8f),
    var walkPhase: Float = Random.nextFloat() * 6.28f,
    var hitFlash: Float = 0f,
    var muzzleFlash: Float = 0f,
    var recoilKick: Float = 0f,
    var laserTelegraph: Float = 0f,
    var isAlive: Boolean = true,
    var deathTimer: Float = 0f,
    var deathTilt: Float = 0f,
    var hasLos: Boolean = false,
)

class TracerFx(
    var x0: Float, var y0: Float, var z0: Float,
    var x1: Float, var y1: Float, var z1: Float,
    var r: Float, var g: Float, var b: Float,
    var life: Float,
    var maxLife: Float,
)

class ParticleFx(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    var r: Float, var g: Float, var b: Float,
    var size: Float,
    var life: Float,
    var maxLife: Float,
    var gravity: Float = 12f,
)

class AmbientMote(
    var x: Float, var y: Float, var z: Float,
    var vy: Float,
    var driftPhase: Float,
)

enum class HapticEvent { SHOT, HEADSHOT, KILL, HURT }

/**
 * High-performance decoupled FPS simulation running inside the render loop tick.
 * Emits throttled immutable HudSnapshot updates to Jetpack Compose without causing frame drops.
 */
class GameEngine(
    private val soundEngine: SoundEngine,
    private val onHaptic: (HapticEvent) -> Unit,
    private val onGameOver: (score: Int, wave: Int, kills: Int, headshots: Int) -> Unit,
) {
    private val _hudState = MutableStateFlow(HudSnapshot())
    val hudState: StateFlow<HudSnapshot> = _hudState.asStateFlow()

    @Volatile var settings: GameSettings = GameSettings()
    @Volatile var isPaused: Boolean = false

    // Thread-safe input state written by Compose touch handlers
    @Volatile var moveInputX: Float = 0f // -1 left .. +1 right
    @Volatile var moveInputY: Float = 0f // -1 back .. +1 forward
    @Volatile var isFiring: Boolean = false
    @Volatile var pendingLookYaw: Float = 0f
    @Volatile var pendingLookPitch: Float = 0f
    @Volatile var jumpRequested: Boolean = false
    @Volatile var reloadRequested: Boolean = false
    @Volatile var adsToggleRequested: Boolean = false
    @Volatile var crouchToggleRequested: Boolean = false
    @Volatile var weaponSwitchRequested: WeaponType? = null

    private val lock = Any()
    private val lookLock = Any()

    // Player state
    var playerX = 0f
    var playerY = 0f
    var playerZ = 18.5f
    var playerVy = 0f
    var playerYaw = 0f
    var playerPitch = 0f
    var smoothVelX = 0f
    var smoothVelZ = 0f
    var isGrounded = true
    var coyoteTimer = 0f
    var isCrouching = false
    var currentEyeHeight = EYE_STAND
    var walkBobTime = 0f
    var walkBobAmount = 0f
    var landingDip = 0f

    // Vitality
    private var hp = 100f
    private var shield = 50f
    private var shieldRegenDelay = 0f
    var isGameOver = false

    // Weapon state
    var currentWeapon = WeaponType.VANDAL
    private val ammoByWeapon = mutableMapOf(
        WeaponType.VANDAL to WeaponType.VANDAL.maxAmmo,
        WeaponType.SPECTRE to WeaponType.SPECTRE.maxAmmo,
        WeaponType.OPERATOR to WeaponType.OPERATOR.maxAmmo,
    )
    var isAds = false
    var adsBlend = 0f // 0..1 smooth zoom & gun ADS transition
    private var fireCooldown = 0f
    var isReloading = false
    private var reloadTimer = 0f
    var gunRecoilBack = 0f
    var gunRecoilPitch = 0f
    var gunSwitchOffset = 0f
    var gunSwayX = 0f
    var gunSwayY = 0f
    var playerMuzzleFlash = 0f
    var flashWorldX = 0f
    var flashWorldY = 0f
    var flashWorldZ = 0f
    var flashR = 1f
    var flashG = 0.72f
    var flashB = 0.35f
    var dynamicSpread = 0f
    var currentFov = BASE_FOV

    // Wave & combat metrics
    private var wave = 1
    private var waveSpawnQueue = 0
    private var spawnTimer = 0f
    private var betweenWaveTimer = 0f
    private var score = 0
    private var kills = 0
    private var headshots = 0
    private var shotsFired = 0
    private var shotsHit = 0
    private var streakCount = 0
    private var streakTimer = 0f
    private var streakBanner = ""
    private var streakAlpha = 0f
    private var waveBanner = ""
    private var waveBannerAlpha = 0f
    private var hitMarkerAlpha = 0f
    private var hitMarkerHeadshot = false
    private var hitMarkerKill = false
    private var damageFlash = 0f
    private var damageIndicatorAlpha = 0f
    private var damageAngleDeg = 0f
    private var isEnemyUnderCrosshair = false
    private var lastTriggerPressed = false
    private var camShake = 0f
    private val killFeedList = mutableListOf<KillFeedEntry>()
    private val idCounter = AtomicLong(1L)
    private val botIdCounter = AtomicInteger(1)

    // World entities
    val bots = mutableListOf<EnemyBot>()
    val tracers = mutableListOf<TracerFx>()
    val particles = mutableListOf<ParticleFx>()
    val ambientMotes = mutableListOf<AmbientMote>()

    private var arenaRef: BuiltArena? = null
    @Volatile var radarWalls: List<AABB> = emptyList()
    private var hudEmitAccum = 0f
    private var fpsAccumTime = 0f
    private var fpsFrames = 0
    private var currentFps = 60

    fun loadArena(arena: BuiltArena) {
        synchronized(lock) {
            arenaRef = arena
            radarWalls = arena.radarWalls
            resetMatchLocked()
        }
    }

    fun resetMatch() {
        synchronized(lock) {
            resetMatchLocked()
        }
    }

    private fun resetMatchLocked() {
        val arena = arenaRef ?: return
        playerX = arena.playerSpawn.x
        playerY = arena.playerSpawn.y
        playerZ = arena.playerSpawn.z
        playerVy = 0f
        playerYaw = arena.playerSpawnYaw
        playerPitch = 0f
        smoothVelX = 0f
        smoothVelZ = 0f
        isGrounded = true
        isCrouching = false
        currentEyeHeight = EYE_STAND
        hp = 100f
        shield = 50f
        shieldRegenDelay = 0f
        isGameOver = false
        isAds = false
        adsBlend = 0f
        isReloading = false
        reloadTimer = 0f
        fireCooldown = 0f
        currentWeapon = WeaponType.VANDAL
        WeaponType.entries.forEach { ammoByWeapon[it] = it.maxAmmo }
        gunRecoilBack = 0f
        gunRecoilPitch = 0f
        gunSwitchOffset = 0f
        dynamicSpread = 0f
        playerMuzzleFlash = 0f
        camShake = 0f
        wave = 1
        score = 0
        kills = 0
        headshots = 0
        shotsFired = 0
        shotsHit = 0
        streakCount = 0
        streakTimer = 0f
        streakBanner = ""
        streakAlpha = 0f
        hitMarkerAlpha = 0f
        damageFlash = 0f
        damageIndicatorAlpha = 0f
        killFeedList.clear()
        bots.clear()
        tracers.clear()
        particles.clear()

        // Seed ambient motes/rain
        ambientMotes.clear()
        val count = settings.quality.particleCount
        for (i in 0 until count) {
            ambientMotes += AmbientMote(
                x = (Random.nextFloat() * 2f - 1f) * arena.halfSize,
                y = Random.nextFloat() * 9f + 0.5f,
                z = (Random.nextFloat() * 2f - 1f) * arena.halfSize,
                vy = if (arena.theme.isRain) -(14f + Random.nextFloat() * 8f) else -(0.22f + Random.nextFloat() * 0.25f),
                driftPhase = Random.nextFloat() * 6.28f,
            )
        }

        startWaveLocked(1)
        emitHudSnapshotLocked()
    }

    private fun startWaveLocked(num: Int) {
        wave = num
        waveSpawnQueue = 4 + num * 2
        spawnTimer = 0.25f
        waveBanner = "GELOMBANG $num"
        waveBannerAlpha = 1.6f
        soundEngine.playWaveStart()
        // Refill partial shield & health on new wave
        if (num > 1) {
            hp = min(100f, hp + 35f)
            shield = 50f
        }
    }

    fun addLookDelta(dx: Float, dy: Float) {
        synchronized(lookLock) {
            pendingLookYaw += dx
            pendingLookPitch += dy
        }
    }

    fun getLookDir(): Vec3 {
        val cp = cos(playerPitch)
        return Vec3(-sin(playerYaw) * cp, sin(playerPitch), -cos(playerYaw) * cp)
    }

    fun getCameraPos(): Vec3 {
        val bobY = sin(walkBobTime * 2f) * 0.042f * walkBobAmount * (1f - adsBlend * 0.7f)
        val shakeY = if (camShake > 0.001f) (Random.nextFloat() * 2f - 1f) * camShake * 0.055f else 0f
        return Vec3(playerX, playerY + currentEyeHeight + bobY + landingDip + shakeY, playerZ)
    }

    fun step(rawDt: Float) {
        val arena = arenaRef ?: return
        val dt = rawDt.coerceIn(0.001f, 0.05f)

        fpsAccumTime += dt
        fpsFrames++
        if (fpsAccumTime >= 0.5f) {
            currentFps = (fpsFrames / fpsAccumTime).toInt().coerceIn(1, 120)
            fpsFrames = 0
            fpsAccumTime = 0f
        }

        synchronized(lock) {
            if (isPaused || isGameOver) {
                emitHudSnapshotLocked()
                return
            }

            // 1. Consume look delta with smooth sensitivity scaling
            var dYaw = 0f
            var dPitch = 0f
            synchronized(lookLock) {
                dYaw = pendingLookYaw
                dPitch = pendingLookPitch
                pendingLookYaw = 0f
                pendingLookPitch = 0f
            }
            val sensScale = settings.sensitivity * (if (isAds) currentWeapon.adsFov / BASE_FOV else 1f)
            val inv = if (settings.invertY) -1f else 1f
            playerYaw -= dYaw * sensScale
            playerPitch = (playerPitch - dPitch * sensScale * inv).coerceIn(-1.32f, 1.32f)

            // Smooth weapon sway responding to turning
            gunSwayX += ((-dYaw * 0.8f).coerceIn(-0.045f, 0.045f) - gunSwayX) * min(1f, dt * 10f)
            gunSwayY += ((-dPitch * 0.6f).coerceIn(-0.035f, 0.035f) - gunSwayY) * min(1f, dt * 10f)

            // 2. Toggle requests
            if (adsToggleRequested) {
                adsToggleRequested = false
                isAds = !isAds
            }
            if (crouchToggleRequested) {
                crouchToggleRequested = false
                isCrouching = !isCrouching
            }
            weaponSwitchRequested?.let { target ->
                weaponSwitchRequested = null
                if (target != currentWeapon) {
                    currentWeapon = target
                    isReloading = false
                    reloadTimer = 0f
                    isAds = false
                    gunSwitchOffset = 1f
                }
            }
            if (reloadRequested) {
                reloadRequested = false
                tryStartReloadLocked()
            }

            // 3. Smooth ADS & FOV transition
            val targetAds = if (isAds && !isReloading) 1f else 0f
            adsBlend += (targetAds - adsBlend) * min(1f, dt * 14f)
            val targetFov = BASE_FOV + (currentWeapon.adsFov - BASE_FOV) * adsBlend
            currentFov += (targetFov - currentFov) * min(1f, dt * 15f)

            // 4. Player movement with smooth acceleration + wall sliding
            val targetEye = if (isCrouching) EYE_CROUCH else EYE_STAND
            currentEyeHeight += (targetEye - currentEyeHeight) * min(1f, dt * 12f)

            val fx = -sin(playerYaw)
            val fz = -cos(playerYaw)
            val rx = cos(playerYaw)
            val rz = -sin(playerYaw)

            val speedMult = when {
                isCrouching -> 0.56f
                isAds -> 0.64f
                else -> 1.0f
            }
            val maxSpeed = MOVE_SPEED * speedMult
            val wishX = (fx * moveInputY + rx * moveInputX)
            val wishZ = (fz * moveInputY + rz * moveInputX)
            val wishMag = sqrt(wishX * wishX + wishZ * wishZ)
            val normX = if (wishMag > 1f) wishX / wishMag else wishX
            val normZ = if (wishMag > 1f) wishZ / wishMag else wishZ

            val accel = if (isGrounded) 15f else 5.5f
            smoothVelX += (normX * maxSpeed - smoothVelX) * min(1f, dt * accel)
            smoothVelZ += (normZ * maxSpeed - smoothVelZ) * min(1f, dt * accel)

            moveEntityWithSliding(arena, smoothVelX * dt, smoothVelZ * dt)

            // Jump & gravity with coyote time
            if (isGrounded) coyoteTimer = 0.12f else coyoteTimer = max(0f, coyoteTimer - dt)
            if (jumpRequested) {
                jumpRequested = false
                if (coyoteTimer > 0f) {
                    playerVy = JUMP_VEL
                    isGrounded = false
                    coyoteTimer = 0f
                    isCrouching = false
                }
            }
            val wasGrounded = isGrounded
            playerVy -= GRAVITY * dt
            playerY += playerVy * dt
            if (playerY <= 0f) {
                if (!wasGrounded && playerVy < -4f) {
                    landingDip = -0.14f
                }
                playerY = 0f
                playerVy = 0f
                isGrounded = true
            }
            landingDip += (0f - landingDip) * min(1f, dt * 11f)

            val horizSpeed = sqrt(smoothVelX * smoothVelX + smoothVelZ * smoothVelZ)
            if (isGrounded && horizSpeed > 0.4f) {
                walkBobTime += dt * (4.6f + horizSpeed * 0.42f)
                walkBobAmount += (min(1f, horizSpeed / MOVE_SPEED) - walkBobAmount) * min(1f, dt * 8f)
            } else {
                walkBobAmount += (0f - walkBobAmount) * min(1f, dt * 8f)
            }

            // 5. Crosshair enemy detection & gentle aim magnetism
            val lookDir = getLookDir()
            val camPos = getCameraPos()
            val targetHit = raycastBots(arena, camPos, lookDir)
            isEnemyUnderCrosshair = targetHit != null

            if (settings.aimAssist && targetHit != null && abs(dYaw) + abs(dPitch) > 0.0001f) {
                // Slight slowdown feel handled subtly by nudging toward center of head/torso on firing
                if (isFiring) {
                    val bot = targetHit.bot
                    val aimY = if (targetHit.isHeadshot) bot.y + 1.66f * bot.archetype.scale else bot.y + 1.15f * bot.archetype.scale
                    val toX = bot.x - camPos.x
                    val toZ = bot.z - camPos.z
                    val toY = aimY - camPos.y
                    val targetYaw = atan2(-toX, -toZ)
                    val horizDist = max(0.5f, sqrt(toX * toX + toZ * toZ))
                    val targetPitch = atan2(toY, horizDist)
                    val dyaw = normalizeAngle(targetYaw - playerYaw)
                    val dpitch = targetPitch - playerPitch
                    if (abs(dyaw) < 0.08f && abs(dpitch) < 0.08f) {
                        playerYaw += dyaw * min(1f, dt * 3.8f)
                        playerPitch += dpitch * min(1f, dt * 3.8f)
                    }
                }
            }

            // 6. Reload & weapon fire logic
            if (isReloading) {
                reloadTimer -= dt
                if (reloadTimer <= 0f) {
                    isReloading = false
                    ammoByWeapon[currentWeapon] = currentWeapon.maxAmmo
                }
            }

            fireCooldown = max(0f, fireCooldown - dt)
            gunRecoilBack += (0f - gunRecoilBack) * min(1f, dt * 16f)
            gunRecoilPitch += (0f - gunRecoilPitch) * min(1f, dt * 12f)
            gunSwitchOffset += (0f - gunSwitchOffset) * min(1f, dt * 12f)
            dynamicSpread = max(0f, dynamicSpread - dt * 0.14f)
            playerMuzzleFlash = max(0f, playerMuzzleFlash - dt * 12f)
            camShake = max(0f, camShake - dt * 4.5f)

            val wantFire = isFiring || (settings.autoFire && isEnemyUnderCrosshair)
            val triggerAllow = currentWeapon.isAuto || !lastTriggerPressed || settings.autoFire
            if (wantFire && triggerAllow && !isReloading && fireCooldown <= 0f) {
                val ammo = ammoByWeapon[currentWeapon] ?: 0
                if (ammo > 0) {
                    firePlayerWeaponLocked(arena)
                } else {
                    tryStartReloadLocked()
                }
            }
            lastTriggerPressed = isFiring

            // 7. Shield regeneration after avoiding damage
            shieldRegenDelay = max(0f, shieldRegenDelay - dt)
            if (shieldRegenDelay <= 0f && shield < 50f) {
                shield = min(50f, shield + dt * 9f)
            }

            // 8. Wave spawning & bot AI
            updateWavesAndBotsLocked(arena, dt)

            // 9. Update VFX (tracers, sparks, ambient motes/rain)
            updateEffectsLocked(arena, dt)

            // 10. Fade feedback banners
            hitMarkerAlpha = max(0f, hitMarkerAlpha - dt * 3.8f)
            damageFlash = max(0f, damageFlash - dt * 2.8f)
            damageIndicatorAlpha = max(0f, damageIndicatorAlpha - dt * 1.4f)
            streakAlpha = max(0f, streakAlpha - dt * 0.85f)
            waveBannerAlpha = max(0f, waveBannerAlpha - dt * 0.65f)
            if (streakTimer > 0f) {
                streakTimer -= dt
                if (streakTimer <= 0f) streakCount = 0
            }
            val nowMs = System.currentTimeMillis()
            killFeedList.removeAll { nowMs - it.timestampMs > 5200L }

            // Emit throttled HUD snapshot (~30 Hz for ultra-smooth UI with minimal CPU)
            hudEmitAccum += dt
            if (hudEmitAccum >= 0.032f) {
                hudEmitAccum = 0f
                emitHudSnapshotLocked()
            }
        }
    }

    private fun tryStartReloadLocked() {
        val ammo = ammoByWeapon[currentWeapon] ?: 0
        if (!isReloading && ammo < currentWeapon.maxAmmo) {
            isReloading = true
            reloadTimer = currentWeapon.reloadTime
            isAds = false
            soundEngine.playReload()
        }
    }

    private fun firePlayerWeaponLocked(arena: BuiltArena) {
        val w = currentWeapon
        val curAmmo = ammoByWeapon[w] ?: 0
        ammoByWeapon[w] = max(0, curAmmo - 1)
        fireCooldown = 1f / w.fireRate
        shotsFired++

        // Visual & physical kick
        gunRecoilBack = if (w == WeaponType.OPERATOR) 0.16f else 0.065f
        gunRecoilPitch = if (w == WeaponType.OPERATOR) 9f else 3.2f
        playerPitch = (playerPitch + w.recoilKick * 0.014f * (if (isAds) 0.65f else 1f)).coerceIn(-1.32f, 1.32f)
        playerMuzzleFlash = 1.0f
        camShake = if (w == WeaponType.OPERATOR) 0.7f else 0.22f
        soundEngine.playWeaponShot(w)
        onHaptic(HapticEvent.SHOT)

        // Compute spread based on stance + recoil
        val moveSpread = sqrt(smoothVelX * smoothVelX + smoothVelZ * smoothVelZ) * 0.0022f
        val stanceMult = (if (isAds) 0.28f else 1f) * (if (isCrouching) 0.62f else 1f)
        val spread = (w.baseSpread + dynamicSpread + moveSpread) * stanceMult
        dynamicSpread = min(0.055f, dynamicSpread + w.recoilKick * 0.006f)

        val camPos = getCameraPos()
        val baseDir = getLookDir()
        val dx = (baseDir.x + (Random.nextFloat() * 2f - 1f) * spread)
        val dy = (baseDir.y + (Random.nextFloat() * 2f - 1f) * spread)
        val dz = (baseDir.z + (Random.nextFloat() * 2f - 1f) * spread)
        val len = sqrt(dx * dx + dy * dy + dz * dz)
        val rayDir = Vec3(dx / len, dy / len, dz / len)

        // Muzzle world origin (slightly right and below eye line unless sniper ADS)
        val rx = cos(playerYaw)
        val rz = -sin(playerYaw)
        val sideOff = if (isAds) 0.0f else 0.22f
        val downOff = if (isAds) -0.06f else -0.18f
        val muzzlePos = Vec3(
            camPos.x + rayDir.x * 0.7f + rx * sideOff,
            camPos.y + rayDir.y * 0.7f + downOff,
            camPos.z + rayDir.z * 0.7f + rz * sideOff,
        )
        flashWorldX = muzzlePos.x
        flashWorldY = muzzlePos.y
        flashWorldZ = muzzlePos.z
        flashR = if (w == WeaponType.SPECTRE) 0.45f else 1.0f
        flashG = if (w == WeaponType.SPECTRE) 0.96f else 0.76f
        flashB = if (w == WeaponType.SPECTRE) 0.98f else 0.36f

        val wallDist = raycastWorld(arena, camPos, rayDir, 110f)
        val hit = raycastBots(arena, camPos, rayDir, wallDist)

        val endPos = if (hit != null) {
            Vec3(
                camPos.x + rayDir.x * hit.dist,
                camPos.y + rayDir.y * hit.dist,
                camPos.z + rayDir.z * hit.dist,
            )
        } else {
            Vec3(
                camPos.x + rayDir.x * wallDist,
                camPos.y + rayDir.y * wallDist,
                camPos.z + rayDir.z * wallDist,
            )
        }

        // Tracer streak
        val trR = if (w == WeaponType.SPECTRE) 0.3f else 1.0f
        val trG = if (w == WeaponType.SPECTRE) 1.0f else 0.85f
        val trB = if (w == WeaponType.SPECTRE) 0.95f else 0.42f
        tracers += TracerFx(
            muzzlePos.x, muzzlePos.y, muzzlePos.z,
            endPos.x, endPos.y, endPos.z,
            trR, trG, trB,
            life = if (w == WeaponType.OPERATOR) 0.24f else 0.09f,
            maxLife = if (w == WeaponType.OPERATOR) 0.24f else 0.09f,
        )

        if (hit != null) {
            shotsHit++
            val bot = hit.bot
            val dmg = if (hit.isHeadshot) w.headDamage else w.bodyDamage
            bot.hp -= dmg
            bot.hitFlash = 1.0f
            hitMarkerAlpha = 1.0f
            hitMarkerHeadshot = hit.isHeadshot

            // Burst sparks
            val spCount = if (hit.isHeadshot) 16 else 9
            for (i in 0 until spCount) {
                particles += ParticleFx(
                    x = endPos.x, y = endPos.y, z = endPos.z,
                    vx = (Random.nextFloat() * 2f - 1f) * 5.2f,
                    vy = Random.nextFloat() * 4.2f + 1.0f,
                    vz = (Random.nextFloat() * 2f - 1f) * 5.2f,
                    r = if (hit.isHeadshot) 1.0f else 1.0f,
                    g = if (hit.isHeadshot) 0.82f else 0.28f,
                    b = if (hit.isHeadshot) 0.22f else 0.34f,
                    size = if (hit.isHeadshot) 0.14f else 0.10f,
                    life = 0.28f + Random.nextFloat() * 0.22f,
                    maxLife = 0.50f,
                )
            }

            if (bot.hp <= 0f) {
                bot.isAlive = false
                bot.deathTimer = 0.72f
                hitMarkerKill = true
                kills++
                if (hit.isHeadshot) headshots++
                val hsBonus = if (hit.isHeadshot) 100 else 0
                score += bot.archetype.scoreValue + hsBonus

                streakCount++
                streakTimer = 4.2f
                if (streakCount >= 2) {
                    streakBanner = when (streakCount) {
                        2 -> "DOUBLE KILL"
                        3 -> "TRIPLE KILL"
                        4 -> "QUADRA KILL"
                        else -> "ACE · TAK TERHENTIKAN!"
                    }
                    streakAlpha = 1.5f
                }

                killFeedList.add(
                    0,
                    KillFeedEntry(
                        id = idCounter.getAndIncrement(),
                        weaponCode = w.displayName,
                        victim = bot.archetype.displayName,
                        isHeadshot = hit.isHeadshot,
                        timestampMs = System.currentTimeMillis(),
                    )
                )
                if (killFeedList.size > 4) killFeedList.removeAt(killFeedList.lastIndex)

                if (hit.isHeadshot) {
                    soundEngine.playHeadshot()
                    onHaptic(HapticEvent.HEADSHOT)
                } else {
                    soundEngine.playKill()
                    onHaptic(HapticEvent.KILL)
                }
            } else {
                hitMarkerKill = false
                if (hit.isHeadshot) {
                    soundEngine.playHeadshot()
                    onHaptic(HapticEvent.HEADSHOT)
                } else {
                    soundEngine.playHitMarker()
                }
            }
        } else if (wallDist < 105f) {
            // Wall spark impact
            for (i in 0 until 7) {
                particles += ParticleFx(
                    x = endPos.x - rayDir.x * 0.08f,
                    y = endPos.y - rayDir.y * 0.08f,
                    z = endPos.z - rayDir.z * 0.08f,
                    vx = (Random.nextFloat() * 2f - 1f) * 3.8f - rayDir.x * 2.2f,
                    vy = Random.nextFloat() * 3.4f + 0.5f,
                    vz = (Random.nextFloat() * 2f - 1f) * 3.8f - rayDir.z * 2.2f,
                    r = 1.0f, g = 0.88f, b = 0.62f,
                    size = 0.08f,
                    life = 0.22f + Random.nextFloat() * 0.14f,
                    maxLife = 0.36f,
                )
            }
        }

        // Auto-reload when magazine hits zero
        if ((ammoByWeapon[w] ?: 0) == 0) {
            tryStartReloadLocked()
        }
    }

    private fun updateWavesAndBotsLocked(arena: BuiltArena, dt: Float) {
        val aliveCount = bots.count { it.isAlive }
        val maxSimultaneous = min(8, 3 + wave)

        if (waveSpawnQueue > 0 && aliveCount < maxSimultaneous) {
            spawnTimer -= dt
            if (spawnTimer <= 0f) {
                spawnBotLocked(arena)
                waveSpawnQueue--
                spawnTimer = max(0.55f, 1.4f - wave * 0.08f)
            }
        } else if (waveSpawnQueue == 0 && aliveCount == 0) {
            if (betweenWaveTimer <= 0f) {
                betweenWaveTimer = 2.0f
            } else {
                betweenWaveTimer -= dt
                if (betweenWaveTimer <= 0f) {
                    startWaveLocked(wave + 1)
                }
            }
        }

        val camPos = getCameraPos()
        val iter = bots.iterator()
        while (iter.hasNext()) {
            val bot = iter.next()
            bot.hitFlash = max(0f, bot.hitFlash - dt * 5.2f)
            bot.muzzleFlash = max(0f, bot.muzzleFlash - dt * 11f)
            bot.recoilKick = max(0f, bot.recoilKick - dt * 8f)

            if (!bot.isAlive) {
                bot.deathTimer -= dt
                bot.deathTilt = min(1.45f, bot.deathTilt + dt * 4.2f)
                if (bot.deathTimer <= 0f) iter.remove()
                continue
            }

            val toX = playerX - bot.x
            val toZ = playerZ - bot.z
            val dist = max(0.01f, sqrt(toX * toX + toZ * toZ))
            val dirX = toX / dist
            val dirZ = toZ / dist

            // Smoothly face player
            val targetYaw = atan2(toX, toZ)
            bot.yaw += normalizeAngle(targetYaw - bot.yaw) * min(1f, dt * 8f)

            // Line-of-sight check from bot eye to player eye
            val botEye = Vec3(bot.x, bot.y + 1.5f * bot.archetype.scale, bot.z)
            val losVecX = camPos.x - botEye.x
            val losVecY = camPos.y - botEye.y
            val losVecZ = camPos.z - botEye.z
            val losDist = sqrt(losVecX * losVecX + losVecY * losVecY + losVecZ * losVecZ)
            val losDir = Vec3(losVecX / max(0.01f, losDist), losVecY / max(0.01f, losDist), losVecZ / max(0.01f, losDist))
            val wallHitDist = raycastWorld(arena, botEye, losDir, losDist)
            bot.hasLos = wallHitDist >= losDist - 0.35f

            // Tactical strafe + advance movement
            bot.strafeTimer -= dt
            if (bot.strafeTimer <= 0f) {
                bot.strafeDir = -bot.strafeDir
                bot.strafeTimer = Random.nextFloat() * 1.6f + 0.7f
            }

            val preferredRange = when (bot.archetype) {
                BotArchetype.SCOUT -> 8f
                BotArchetype.TROOPER -> 13f
                BotArchetype.HEAVY -> 11f
                BotArchetype.SNIPER -> 21f
            }
            var moveX = -dirZ * bot.strafeDir * 0.72f
            var moveZ = dirX * bot.strafeDir * 0.72f
            if (!bot.hasLos || dist > preferredRange + 2.5f) {
                moveX += dirX * 0.85f
                moveZ += dirZ * 0.85f
            } else if (dist < preferredRange - 3.5f) {
                moveX -= dirX * 0.45f
                moveZ -= dirZ * 0.45f
            }
            val mm = max(0.01f, sqrt(moveX * moveX + moveZ * moveZ))
            val stepSpeed = bot.archetype.moveSpeed * dt
            val nx = bot.x + (moveX / mm) * stepSpeed
            val nz = bot.z + (moveZ / mm) * stepSpeed
            val oldX = bot.x
            val oldZ = bot.z
            if (!collidesWorld(arena, nx, bot.z, 0.52f)) bot.x = nx
            if (!collidesWorld(arena, bot.x, nz, 0.52f)) bot.z = nz
            val moved = sqrt((bot.x - oldX) * (bot.x - oldX) + (bot.z - oldZ) * (bot.z - oldZ))
            if (moved < stepSpeed * 0.2f) {
                // Reverse strafe when bumping wall
                bot.strafeDir = -bot.strafeDir
            }
            bot.walkPhase += moved * 2.8f

            // Combat firing with sniper laser telegraph
            if (bot.hasLos && dist < 44f) {
                bot.fireCooldown -= dt
                if (bot.archetype == BotArchetype.SNIPER && bot.fireCooldown < 0.65f && bot.fireCooldown > 0f) {
                    bot.laserTelegraph = 1f
                } else {
                    bot.laserTelegraph = 0f
                }
                if (bot.fireCooldown <= 0f) {
                    bot.fireCooldown = bot.archetype.fireInterval * (0.85f + Random.nextFloat() * 0.35f)
                    bot.muzzleFlash = 1.0f
                    bot.recoilKick = 1.0f
                    bot.laserTelegraph = 0f
                    soundEngine.playEnemyShot()

                    val gunOrigin = Vec3(bot.x + dirX * 0.6f, bot.y + 1.25f * bot.archetype.scale, bot.z + dirZ * 0.6f)
                    val missChance = when (bot.archetype) {
                        BotArchetype.SCOUT -> 0.42f
                        BotArchetype.TROOPER -> 0.34f
                        BotArchetype.HEAVY -> 0.28f
                        BotArchetype.SNIPER -> 0.24f
                    }
                    val playerDodgeFactor = min(0.26f, sqrt(smoothVelX * smoothVelX + smoothVelZ * smoothVelZ) * 0.025f)
                    val hitsPlayer = Random.nextFloat() > (missChance + playerDodgeFactor)

                    val aimErr = if (hitsPlayer) 0.1f else 0.9f
                    val tx = camPos.x + (Random.nextFloat() * 2f - 1f) * aimErr
                    val ty = camPos.y - 0.15f + (Random.nextFloat() * 2f - 1f) * aimErr * 0.4f
                    val tz = camPos.z + (Random.nextFloat() * 2f - 1f) * aimErr

                    tracers += TracerFx(
                        gunOrigin.x, gunOrigin.y, gunOrigin.z,
                        tx, ty, tz,
                        bot.archetype.visorR, bot.archetype.visorG, bot.archetype.visorB,
                        life = 0.11f, maxLife = 0.11f,
                    )

                    if (hitsPlayer) {
                        applyDamageToPlayerLocked(bot.archetype.damage, bot.x, bot.z)
                    }
                }
            } else {
                bot.laserTelegraph = 0f
            }
        }
    }

    private fun spawnBotLocked(arena: BuiltArena) {
        val candidates = arena.enemySpawns.sortedByDescending { sp ->
            val dx = sp.x - playerX
            val dz = sp.z - playerZ
            dx * dx + dz * dz
        }
        val pick = candidates.take(4).random()
        val roll = Random.nextFloat()
        val arch = when {
            wave >= 3 && roll > 0.80f -> BotArchetype.SNIPER
            wave >= 2 && roll > 0.60f -> BotArchetype.HEAVY
            roll > 0.36f -> BotArchetype.TROOPER
            else -> BotArchetype.SCOUT
        }
        val hpScale = 1f + (wave - 1) * 0.08f
        bots += EnemyBot(
            id = botIdCounter.getAndIncrement(),
            archetype = arch,
            x = pick.x + (Random.nextFloat() * 2f - 1f) * 1.4f,
            y = 0f,
            z = pick.z + (Random.nextFloat() * 2f - 1f) * 1.4f,
            hp = arch.maxHp * hpScale,
        )
    }

    private fun applyDamageToPlayerLocked(amount: Float, attackerX: Float, attackerZ: Float) {
        shieldRegenDelay = 4.2f
        damageFlash = 1.0f
        damageIndicatorAlpha = 1.0f
        camShake = max(camShake, 0.45f)
        soundEngine.playHurt()
        onHaptic(HapticEvent.HURT)

        val toAttX = attackerX - playerX
        val toAttZ = attackerZ - playerZ
        val attAngle = atan2(-toAttX, -toAttZ)
        damageAngleDeg = (normalizeAngle(playerYaw - attAngle) * 180f / PI.toFloat())

        var rem = amount
        if (shield > 0f) {
            val absorb = min(shield, rem * 0.68f)
            shield -= absorb
            rem -= absorb
        }
        hp = max(0f, hp - rem)

        if (hp <= 0f && !isGameOver) {
            isGameOver = true
            isFiring = false
            emitHudSnapshotLocked()
            onGameOver(score, wave, kills, headshots)
        }
    }

    private fun updateEffectsLocked(arena: BuiltArena, dt: Float) {
        val ti = tracers.iterator()
        while (ti.hasNext()) {
            val tr = ti.next()
            tr.life -= dt
            if (tr.life <= 0f) ti.remove()
        }

        val pi = particles.iterator()
        while (pi.hasNext()) {
            val p = pi.next()
            p.life -= dt
            if (p.life <= 0f) {
                pi.remove()
                continue
            }
            p.vy -= p.gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            if (p.y < 0.04f) {
                p.y = 0.04f
                p.vy *= -0.35f
                p.vx *= 0.65f
                p.vz *= 0.65f
            }
        }

        for (m in ambientMotes) {
            m.driftPhase += dt * 1.4f
            m.y += m.vy * dt
            if (!arena.theme.isRain) {
                m.x += sin(m.driftPhase) * 0.25f * dt
                m.z += cos(m.driftPhase * 0.8f) * 0.25f * dt
            }
            if (m.y < 0.1f) {
                m.y = 9.5f + Random.nextFloat() * 3f
                m.x = (Random.nextFloat() * 2f - 1f) * arena.halfSize
                m.z = (Random.nextFloat() * 2f - 1f) * arena.halfSize
            }
        }
    }

    private fun moveEntityWithSliding(arena: BuiltArena, dx: Float, dz: Float) {
        val r = 0.46f
        val tryX = playerX + dx
        if (!collidesWorld(arena, tryX, playerZ, r)) {
            playerX = tryX
        }
        val tryZ = playerZ + dz
        if (!collidesWorld(arena, playerX, tryZ, r)) {
            playerZ = tryZ
        }
    }

    private fun collidesWorld(arena: BuiltArena, x: Float, z: Float, radius: Float): Boolean {
        val lim = arena.halfSize - radius
        if (x < -lim || x > lim || z < -lim || z > lim) return true
        for (b in arena.colliders) {
            if (!b.blocksMovement) continue
            if (b.minY > 1.8f) continue // allow walking under arches/bridges
            if (x + radius > b.minX && x - radius < b.maxX && z + radius > b.minZ && z - radius < b.maxZ) {
                return true
            }
        }
        return false
    }

    private data class BotHit(val bot: EnemyBot, val dist: Float, val isHeadshot: Boolean)

    private fun raycastBots(arena: BuiltArena, origin: Vec3, dir: Vec3, maxDist: Float = 110f): BotHit? {
        var best: BotHit? = null
        val wallLimit = min(maxDist, raycastWorld(arena, origin, dir, maxDist))

        for (bot in bots) {
            if (!bot.isAlive) continue
            val s = bot.archetype.scale
            // Check head sphere first (critical!)
            val headY = bot.y + 1.66f * s
            val headHit = raySphereIntersect(origin, dir, bot.x, headY, bot.z, 0.28f * s)
            if (headHit != null && headHit < wallLimit && (best == null || headHit < best.dist)) {
                best = BotHit(bot, headHit, isHeadshot = true)
                continue
            }
            // Check body box
            val bodyBox = AABB(
                bot.x - 0.36f * s, bot.y, bot.z - 0.36f * s,
                bot.x + 0.36f * s, bot.y + 1.48f * s, bot.z + 0.36f * s,
            )
            val bodyHit = rayAabbIntersect(origin, dir, bodyBox)
            if (bodyHit != null && bodyHit < wallLimit && (best == null || bodyHit < best.dist)) {
                best = BotHit(bot, bodyHit, isHeadshot = false)
            }
        }
        return best
    }

    private fun raycastWorld(arena: BuiltArena, origin: Vec3, dir: Vec3, maxDist: Float): Float {
        var closest = maxDist
        if (dir.y < -0.001f) {
            val tGround = -origin.y / dir.y
            if (tGround > 0.05f && tGround < closest) closest = tGround
        }
        for (box in arena.colliders) {
            if (!box.blocksBullets) continue
            val t = rayAabbIntersect(origin, dir, box)
            if (t != null && t > 0.05f && t < closest) closest = t
        }
        return closest
    }

    private fun raySphereIntersect(o: Vec3, d: Vec3, cx: Float, cy: Float, cz: Float, r: Float): Float? {
        val ocX = o.x - cx
        val ocY = o.y - cy
        val ocZ = o.z - cz
        val b = ocX * d.x + ocY * d.y + ocZ * d.z
        val c = ocX * ocX + ocY * ocY + ocZ * ocZ - r * r
        val disc = b * b - c
        if (disc < 0f) return null
        val t = -b - sqrt(disc)
        return if (t > 0.05f) t else null
    }

    private fun rayAabbIntersect(o: Vec3, d: Vec3, b: AABB): Float? {
        val invX = if (abs(d.x) > 1e-6f) 1f / d.x else 1e9f
        val invY = if (abs(d.y) > 1e-6f) 1f / d.y else 1e9f
        val invZ = if (abs(d.z) > 1e-6f) 1f / d.z else 1e9f

        val t1 = (b.minX - o.x) * invX
        val t2 = (b.maxX - o.x) * invX
        val t3 = (b.minY - o.y) * invY
        val t4 = (b.maxY - o.y) * invY
        val t5 = (b.minZ - o.z) * invZ
        val t6 = (b.maxZ - o.z) * invZ

        val tmin = max(max(min(t1, t2), min(t3, t4)), min(t5, t6))
        val tmax = min(min(max(t1, t2), max(t3, t4)), max(t5, t6))
        if (tmax < 0f || tmin > tmax) return null
        return if (tmin >= 0f) tmin else tmax
    }

    private fun normalizeAngle(a: Float): Float {
        var x = a
        while (x > PI.toFloat()) x -= 2f * PI.toFloat()
        while (x < -PI.toFloat()) x += 2f * PI.toFloat()
        return x
    }

    private fun emitHudSnapshotLocked() {
        val aliveBots = bots.filter { it.isAlive }
        val moveSpread = sqrt(smoothVelX * smoothVelX + smoothVelZ * smoothVelZ) * 0.002f
        val reloadProg = if (isReloading) (1f - (reloadTimer / currentWeapon.reloadTime)).coerceIn(0f, 1f) else 0f
        _hudState.value = HudSnapshot(
            hp = hp.toInt(),
            maxHp = 100,
            shield = shield.toInt(),
            maxShield = 50,
            ammo = ammoByWeapon[currentWeapon] ?: 0,
            maxAmmo = currentWeapon.maxAmmo,
            isReloading = isReloading,
            reloadProgress = reloadProg,
            weapon = currentWeapon,
            isAds = isAds,
            isCrouching = isCrouching,
            wave = wave,
            enemiesAlive = aliveBots.size,
            enemiesRemainingInWave = aliveBots.size + waveSpawnQueue,
            score = score,
            kills = kills,
            headshots = headshots,
            shotsFired = shotsFired,
            shotsHit = shotsHit,
            crosshairSpread = ((currentWeapon.baseSpread + dynamicSpread + moveSpread) * 420f).coerceIn(0f, 28f),
            hitMarkerAlpha = hitMarkerAlpha.coerceIn(0f, 1f),
            hitMarkerHeadshot = hitMarkerHeadshot,
            hitMarkerKill = hitMarkerKill,
            damageFlash = damageFlash.coerceIn(0f, 1f),
            damageAngleDeg = damageAngleDeg,
            damageIndicatorAlpha = damageIndicatorAlpha.coerceIn(0f, 1f),
            streakBanner = streakBanner,
            streakAlpha = streakAlpha.coerceIn(0f, 1f),
            waveBanner = waveBanner,
            waveBannerAlpha = waveBannerAlpha.coerceIn(0f, 1f),
            isEnemyUnderCrosshair = isEnemyUnderCrosshair,
            killFeed = killFeedList.toList(),
            playerX = playerX,
            playerZ = playerZ,
            playerYawDeg = playerYaw * 180f / PI.toFloat(),
            radarBlips = aliveBots.map {
                RadarBlip(
                    x = it.x,
                    z = it.z,
                    isHeavy = it.archetype == BotArchetype.HEAVY,
                    isSniper = it.archetype == BotArchetype.SNIPER,
                )
            },
            fps = currentFps,
            isGameOver = isGameOver,
        )
    }

    companion object {
        const val BASE_FOV = 74f
        const val EYE_STAND = 1.68f
        const val EYE_CROUCH = 1.06f
        const val MOVE_SPEED = 7.4f
        const val GRAVITY = 22f
        const val JUMP_VEL = 7.8f
    }
}
