package com.example.game.sim

import androidx.annotation.DrawableRes
import com.example.R

enum class ArenaId(
    val title: String,
    val subtitle: String,
    val tag: String,
    @DrawableRes val imageRes: Int,
) {
    BAZAAR(
        title = "KOTA PASIR",
        subtitle = "Benteng gurun bermandikan cahaya senja keemasan dengan koridor tengah terbuka.",
        tag = "SIANG",
        imageRes = R.drawable.img_map_bazaar,
    ),
    NEXUS(
        title = "NEXUS ARKTIK",
        subtitle = "Fasilitas riset es berteknologi tinggi dengan saluran energi sian dan baja presisi.",
        tag = "SALJU",
        imageRes = R.drawable.img_map_nexus,
    ),
    NEON(
        title = "PLAZA NEON",
        subtitle = "Atap kota Tokyo basah diguyur hujan malam dengan pantulan neon merah & sian.",
        tag = "MALAM",
        imageRes = R.drawable.img_map_neon,
    ),
}

enum class WeaponType(
    val displayName: String,
    val shortCode: String,
    val maxAmmo: Int,
    val fireRate: Float,        // shots per second
    val bodyDamage: Float,
    val headDamage: Float,
    val reloadTime: Float,      // seconds
    val baseSpread: Float,      // radians
    val recoilKick: Float,      // degrees upward per shot
    val adsFov: Float,          // zoomed FOV
    val isAuto: Boolean,
    val muzzleLength: Float,
    val accentHex: Long,
) {
    VANDAL(
        displayName = "VANDAL-X",
        shortCode = "AR",
        maxAmmo = 25,
        fireRate = 9.0f,
        bodyDamage = 38f,
        headDamage = 155f,
        reloadTime = 1.65f,
        baseSpread = 0.008f,
        recoilKick = 1.35f,
        adsFov = 54f,
        isAuto = true,
        muzzleLength = 0.78f,
        accentHex = 0xFFFF4655L,
    ),
    SPECTRE(
        displayName = "SPECTRE-9",
        shortCode = "SMG",
        maxAmmo = 32,
        fireRate = 13.5f,
        bodyDamage = 24f,
        headDamage = 76f,
        reloadTime = 1.35f,
        baseSpread = 0.014f,
        recoilKick = 0.85f,
        adsFov = 58f,
        isAuto = true,
        muzzleLength = 0.56f,
        accentHex = 0xFF1FD1C2L,
    ),
    OPERATOR(
        displayName = "OP-7",
        shortCode = "SNP",
        maxAmmo = 5,
        fireRate = 0.95f,
        bodyDamage = 135f,
        headDamage = 280f,
        reloadTime = 2.25f,
        baseSpread = 0.0015f,
        recoilKick = 4.6f,
        adsFov = 28f,
        isAuto = false,
        muzzleLength = 1.05f,
        accentHex = 0xFFF5B841L,
    ),
}

enum class BotArchetype(
    val displayName: String,
    val maxHp: Float,
    val moveSpeed: Float,
    val fireInterval: Float,
    val damage: Float,
    val scoreValue: Int,
    val visorR: Float,
    val visorG: Float,
    val visorB: Float,
    val armorR: Float,
    val armorG: Float,
    val armorB: Float,
    val scale: Float,
) {
    SCOUT(
        displayName = "SCOUT",
        maxHp = 75f,
        moveSpeed = 5.4f,
        fireInterval = 0.42f,
        damage = 6f,
        scoreValue = 120,
        visorR = 1.0f, visorG = 0.35f, visorB = 0.25f,
        armorR = 0.86f, armorG = 0.88f, armorB = 0.92f,
        scale = 0.96f,
    ),
    TROOPER(
        displayName = "STRIKER",
        maxHp = 115f,
        moveSpeed = 3.9f,
        fireInterval = 0.62f,
        damage = 9f,
        scoreValue = 180,
        visorR = 1.0f, visorG = 0.22f, visorB = 0.30f,
        armorR = 0.94f, armorG = 0.92f, armorB = 0.90f,
        scale = 1.02f,
    ),
    HEAVY(
        displayName = "VANGUARD",
        maxHp = 210f,
        moveSpeed = 2.75f,
        fireInterval = 0.78f,
        damage = 14f,
        scoreValue = 300,
        visorR = 1.0f, visorG = 0.68f, visorB = 0.14f,
        armorR = 0.48f, armorG = 0.52f, armorB = 0.58f,
        scale = 1.18f,
    ),
    SNIPER(
        displayName = "MARKSMAN",
        maxHp = 95f,
        moveSpeed = 2.6f,
        fireInterval = 1.9f,
        damage = 24f,
        scoreValue = 260,
        visorR = 0.92f, visorG = 0.20f, visorB = 1.0f,
        armorR = 0.34f, armorG = 0.38f, armorB = 0.48f,
        scale = 1.0f,
    ),
}

enum class GraphicsQuality(val label: String, val renderScale: Float, val particleCount: Int) {
    BALANCED("SEIMBANG", 0.78f, 40),
    HIGH("TINGGI", 0.92f, 80),
    ULTRA("ULTRA", 1.0f, 130),
}

enum class AppScreen {
    MENU,
    PLAYING,
    PAUSED,
    GAME_OVER,
}

data class GameSettings(
    val sensitivity: Float = 1.0f,
    val invertY: Boolean = false,
    val autoFire: Boolean = false,
    val aimAssist: Boolean = true,
    val soundEnabled: Boolean = true,
    val quality: GraphicsQuality = GraphicsQuality.ULTRA,
)

data class KillFeedEntry(
    val id: Long,
    val weaponCode: String,
    val victim: String,
    val isHeadshot: Boolean,
    val timestampMs: Long,
)

data class RadarBlip(
    val x: Float,
    val z: Float,
    val isHeavy: Boolean,
    val isSniper: Boolean,
)

data class HudSnapshot(
    val hp: Int = 100,
    val maxHp: Int = 100,
    val shield: Int = 50,
    val maxShield: Int = 50,
    val ammo: Int = 25,
    val maxAmmo: Int = 25,
    val isReloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val weapon: WeaponType = WeaponType.VANDAL,
    val isAds: Boolean = false,
    val isCrouching: Boolean = false,
    val wave: Int = 1,
    val enemiesAlive: Int = 0,
    val enemiesRemainingInWave: Int = 0,
    val score: Int = 0,
    val kills: Int = 0,
    val headshots: Int = 0,
    val shotsFired: Int = 0,
    val shotsHit: Int = 0,
    val crosshairSpread: Float = 0f,
    val hitMarkerAlpha: Float = 0f,
    val hitMarkerHeadshot: Boolean = false,
    val hitMarkerKill: Boolean = false,
    val damageFlash: Float = 0f,
    val damageAngleDeg: Float = 0f, // relative angle from forward to attacker
    val damageIndicatorAlpha: Float = 0f,
    val streakBanner: String = "",
    val streakAlpha: Float = 0f,
    val waveBanner: String = "",
    val waveBannerAlpha: Float = 0f,
    val isEnemyUnderCrosshair: Boolean = false,
    val killFeed: List<KillFeedEntry> = emptyList(),
    val playerX: Float = 0f,
    val playerZ: Float = 0f,
    val playerYawDeg: Float = 0f,
    val radarBlips: List<RadarBlip> = emptyList(),
    val fps: Int = 60,
    val isGameOver: Boolean = false,
)
