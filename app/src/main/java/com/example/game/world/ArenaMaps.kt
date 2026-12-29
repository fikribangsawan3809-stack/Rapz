package com.example.game.world

import com.example.game.engine.Mesh
import com.example.game.engine.MeshBuilder
import com.example.game.engine.TexId
import com.example.game.sim.ArenaId
import kotlin.math.cos
import kotlin.math.sin

data class AABB(
    val minX: Float,
    val minY: Float,
    val minZ: Float,
    val maxX: Float,
    val maxY: Float,
    val maxZ: Float,
    val isWallForRadar: Boolean = true,
    val blocksMovement: Boolean = true,
    val blocksBullets: Boolean = true,
) {
    fun centerX(): Float = (minX + maxX) * 0.5f
    fun centerZ(): Float = (minZ + maxZ) * 0.5f
}

data class Vec3(val x: Float, val y: Float, val z: Float)

data class ArenaTheme(
    val sunDir: Vec3,
    val sunColor: Vec3,
    val skyColor: Vec3,
    val groundBounceColor: Vec3,
    val zenithColor: Vec3,
    val horizonColor: Vec3,
    val fogColor: Vec3,
    val fogDensity: Float,
    val cloudStrength: Float,
    val wetness: Float,
    val pointPos0: Vec3,
    val pointColor0: Vec3,
    val pointPos1: Vec3,
    val pointColor1: Vec3,
    val dustColor: FloatArray, // RGBA
    val isRain: Boolean,
)

class BuiltArena(
    val id: ArenaId,
    val theme: ArenaTheme,
    val halfSize: Float,
    val colliders: List<AABB>,
    val radarWalls: List<AABB>,
    val meshes: List<Mesh>,
    val playerSpawn: Vec3,
    val playerSpawnYaw: Float,
    val enemySpawns: List<Vec3>,
) {
    fun release() {
        meshes.forEach { it.release() }
    }
}

/**
 * Constructs three distinct, high-contrast tactical FPS arenas inspired by competitive arena shooters.
 * Every visual block registers an exact matching AABB collider so physics & bullet hits align 1:1.
 */
object ArenaMaps {
    const val HALF_SIZE = 26f

    fun build(id: ArenaId): BuiltArena {
        return when (id) {
            ArenaId.BAZAAR -> buildBazaar()
            ArenaId.NEXUS -> buildNexus()
            ArenaId.NEON -> buildNeon()
        }
    }

    private fun commonEnemySpawns(): List<Vec3> = listOf(
        Vec3(-16f, 0f, -18f),
        Vec3(16f, 0f, -18f),
        Vec3(0f, 0f, -20f),
        Vec3(-19f, 0f, 0f),
        Vec3(19f, 0f, 0f),
        Vec3(-14f, 0f, 18f),
        Vec3(14f, 0f, 18f),
        Vec3(0f, 0f, 20f),
        Vec3(-10f, 0f, -10f),
        Vec3(10f, 0f, -10f),
    )

    // -------------------------------------------------------------------------
    // 1. KOTA PASIR — Sunlit Mediterranean Desert Citadel
    // -------------------------------------------------------------------------
    private fun buildBazaar(): BuiltArena {
        val colliders = mutableListOf<AABB>()
        val floorB = MeshBuilder()
        val wallB = MeshBuilder()
        val crateB = MeshBuilder()
        val accentB = MeshBuilder()
        val metalB = MeshBuilder()
        val distantB = MeshBuilder()

        fun addWall(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, r: Float = 1f, g: Float = 0.96f, b: Float = 0.9f, radar: Boolean = true) {
            wallB.addBox(x0, y0, z0, x1, y1, z1, tileSize = 3.2f, r = r, g = g, b = b, aoBottom = 0.52f, aoTop = 1.0f)
            colliders += AABB(x0, y0, z0, x1, y1, z1, isWallForRadar = radar)
        }

        fun addCrate(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float) {
            crateB.addBox(x0, y0, z0, x1, y1, z1, tileSize = 1.8f, r = 1f, g = 1f, b = 1f, aoBottom = 0.58f, aoTop = 1.0f, unitUv = true)
            colliders += AABB(x0, y0, z0, x1, y1, z1, isWallForRadar = true)
        }

        // Main courtyard terracotta floor + raised central stone pad
        floorB.addBox(-HALF_SIZE, -0.4f, -HALF_SIZE, HALF_SIZE, 0f, HALF_SIZE, tileSize = 2.8f, r = 1f, g = 0.95f, b = 0.9f, aoBottom = 0.95f, aoTop = 1.0f)
        floorB.addBox(-6f, 0f, -6f, 6f, 0.14f, 6f, tileSize = 2.0f, r = 1.06f, g = 1.0f, b = 0.92f, aoBottom = 0.8f, aoTop = 1.0f)
        // Subtle perimeter ground beyond walls
        distantB.addBox(-95f, -0.8f, -95f, 95f, -0.42f, 95f, tileSize = 8f, r = 0.86f, g = 0.72f, b = 0.52f, aoBottom = 1f, aoTop = 1f)

        // Perimeter citadel walls + stepped merlons
        val h = 6.4f
        val t = 1.4f
        addWall(-HALF_SIZE - t, 0f, -HALF_SIZE - t, HALF_SIZE + t, h, -HALF_SIZE)
        addWall(-HALF_SIZE - t, 0f, HALF_SIZE, HALF_SIZE + t, h, HALF_SIZE + t)
        addWall(-HALF_SIZE - t, 0f, -HALF_SIZE, -HALF_SIZE, h, HALF_SIZE)
        addWall(HALF_SIZE, 0f, -HALF_SIZE, HALF_SIZE + t, h, HALF_SIZE)

        // Architectural parapet trim & battlements (visual polish)
        for (i in -20..20 step 8) {
            wallB.addBox(i - 1.2f, h, -HALF_SIZE - t, i + 1.2f, h + 1.1f, -HALF_SIZE, tileSize = 2.4f, r = 1.05f, g = 0.98f, b = 0.88f)
            wallB.addBox(i - 1.2f, h, HALF_SIZE, i + 1.2f, h + 1.1f, HALF_SIZE + t, tileSize = 2.4f, r = 1.05f, g = 0.98f, b = 0.88f)
            wallB.addBox(-HALF_SIZE - t, h, i - 1.2f, -HALF_SIZE, h + 1.1f, i + 1.2f, tileSize = 2.4f, r = 1.05f, g = 0.98f, b = 0.88f)
            wallB.addBox(HALF_SIZE, h, i - 1.2f, HALF_SIZE + t, h + 1.1f, i + 1.2f, tileSize = 2.4f, r = 1.05f, g = 0.98f, b = 0.88f)
        }

        // Tall corner desert towers & distant skyline
        for (sx in listOf(-1f, 1f)) {
            for (sz in listOf(-1f, 1f)) {
                distantB.addBox(sx * 31f - 4.5f, 0f, sz * 31f - 4.5f, sx * 31f + 4.5f, 18f, sz * 31f + 4.5f, tileSize = 4f, r = 0.95f, g = 0.82f, b = 0.64f)
            }
        }
        distantB.addBox(-24f, 0f, -44f, -10f, 14f, -34f, tileSize = 4f, r = 0.92f, g = 0.78f, b = 0.60f)
        distantB.addBox(12f, 0f, -48f, 28f, 22f, -36f, tileSize = 4f, r = 0.88f, g = 0.76f, b = 0.58f)
        distantB.addBox(-46f, 0f, -14f, -34f, 15f, 12f, tileSize = 4f, r = 0.90f, g = 0.77f, b = 0.58f)

        // Central fountain pillar + overhead archway beams
        addWall(-1.8f, 0f, -1.8f, 1.8f, 1.3f, 1.8f, r = 1.04f, g = 0.98f, b = 0.88f)
        addWall(-0.9f, 1.3f, -0.9f, 0.9f, 4.4f, 0.9f, r = 0.96f, g = 0.90f, b = 0.82f)
        accentB.addBox(-1.4f, 0.92f, -1.4f, 1.4f, 1.02f, 1.4f, r = 0.16f, g = 0.78f, b = 0.80f, unitUv = true)

        // Symmetric Mid flank walls creating clean Valorant tactical lanes
        addWall(-12f, 0f, -9f, -5.5f, 4.0f, -7.2f)
        addWall(5.5f, 0f, -9f, 12f, 4.0f, -7.2f)
        addWall(-12f, 0f, 7.2f, -5.5f, 4.0f, 9f)
        addWall(5.5f, 0f, 7.2f, 12f, 4.0f, 9f)

        // Side lane cover pillars & arches
        addWall(-16.5f, 0f, -3.5f, -14.5f, 5.2f, -1.5f)
        addWall(-16.5f, 0f, 1.5f, -14.5f, 5.2f, 3.5f)
        wallB.addBox(-16.8f, 4.4f, -3.8f, -14.2f, 5.5f, 3.8f, tileSize = 2.6f, r = 1.0f, g = 0.94f, b = 0.84f)

        addWall(14.5f, 0f, -3.5f, 16.5f, 5.2f, -1.5f)
        addWall(14.5f, 0f, 1.5f, 16.5f, 5.2f, 3.5f)
        wallB.addBox(14.2f, 4.4f, -3.8f, 16.8f, 5.5f, 3.8f, tileSize = 2.6f, r = 1.0f, g = 0.94f, b = 0.84f)

        // Teal tactical crates (iconic visual contrast against sandstone!)
        addCrate(-9.5f, 0f, -1.6f, -7.5f, 1.85f, 0.4f)
        addCrate(7.5f, 0f, -0.4f, 9.5f, 1.85f, 1.6f)
        addCrate(-3.6f, 0f, -14.5f, -1.6f, 1.8f, -12.5f)
        addCrate(1.6f, 0f, -14.5f, 3.6f, 1.8f, -12.5f)
        addCrate(1.8f, 1.8f, -14.4f, 3.4f, 3.1f, -12.8f) // double stacked
        addCrate(-19.5f, 0f, -12.5f, -17.3f, 2.0f, -10.3f)
        addCrate(17.3f, 0f, -12.5f, 19.5f, 2.0f, -10.3f)
        addCrate(-19.5f, 0f, 10.5f, -17.3f, 1.9f, 12.7f)
        addCrate(17.3f, 0f, 10.5f, 19.5f, 1.9f, 12.7f)
        addCrate(-4.8f, 0f, 12.5f, -2.8f, 1.6f, 14.5f)
        addCrate(2.8f, 0f, 12.5f, 4.8f, 1.6f, 14.5f)

        // Hanging teal/gold fabric banners along walls
        for (bx in listOf(-14f, 0f, 14f)) {
            accentB.addBox(bx - 0.8f, 2.4f, -HALF_SIZE + 0.08f, bx + 0.8f, 5.6f, -HALF_SIZE + 0.16f, r = 0.16f, g = 0.56f, b = 0.58f, unitUv = true)
            accentB.addBox(bx - 0.8f, 2.4f, HALF_SIZE - 0.16f, bx + 0.8f, 5.6f, HALF_SIZE - 0.08f, r = 0.90f, g = 0.62f, b = 0.24f, unitUv = true)
        }

        // Overhead steel shade beams
        metalB.addBox(-13f, 4.8f, -15.5f, 13f, 5.1f, -15.1f, r = 0.36f, g = 0.30f, b = 0.24f)
        metalB.addBox(-13f, 4.8f, 15.1f, 13f, 5.1f, 15.5f, r = 0.36f, g = 0.30f, b = 0.24f)

        val meshes = listOf(
            floorB.build(TexId.TERRACOTTA, roughness = 0.68f, metallic = 0.05f, bumpStrength = 0.72f),
            wallB.build(TexId.SANDSTONE, roughness = 0.78f, metallic = 0.02f, bumpStrength = 0.85f),
            crateB.build(TexId.CRATE_TEAL, roughness = 0.50f, metallic = 0.28f, bumpStrength = 0.68f),
            metalB.build(TexId.STEEL_WALL, roughness = 0.45f, metallic = 0.62f, bumpStrength = 0.4f),
            accentB.build(TexId.WHITE_GLOW, roughness = 0.5f, metallic = 0.1f, bumpStrength = 0.1f),
            distantB.build(TexId.SANDSTONE, roughness = 0.9f, metallic = 0f, bumpStrength = 0.2f),
        )

        val theme = ArenaTheme(
            sunDir = Vec3(0.58f, 0.72f, 0.38f),
            sunColor = Vec3(1.55f, 1.32f, 1.04f),
            skyColor = Vec3(0.56f, 0.74f, 0.98f),
            groundBounceColor = Vec3(0.46f, 0.34f, 0.22f),
            zenithColor = Vec3(0.18f, 0.46f, 0.84f),
            horizonColor = Vec3(0.92f, 0.80f, 0.64f),
            fogColor = Vec3(0.86f, 0.76f, 0.64f),
            fogDensity = 0.0115f,
            cloudStrength = 0.42f,
            wetness = 0.0f,
            pointPos0 = Vec3(0f, 3.2f, 0f),
            pointColor0 = Vec3(0.25f, 0.85f, 0.90f),
            pointPos1 = Vec3(-12f, 3.8f, -18f),
            pointColor1 = Vec3(1.1f, 0.75f, 0.38f),
            dustColor = floatArrayOf(1.0f, 0.90f, 0.68f, 0.55f),
            isRain = false,
        )

        return BuiltArena(
            id = ArenaId.BAZAAR,
            theme = theme,
            halfSize = HALF_SIZE,
            colliders = colliders,
            radarWalls = colliders.filter { it.isWallForRadar },
            meshes = meshes,
            playerSpawn = Vec3(0f, 0f, 18.5f),
            playerSpawnYaw = 0f,
            enemySpawns = commonEnemySpawns(),
        )
    }

    // -------------------------------------------------------------------------
    // 2. NEXUS ARKTIK — Alpine Industrial Research Facility
    // -------------------------------------------------------------------------
    private fun buildNexus(): BuiltArena {
        val colliders = mutableListOf<AABB>()
        val floorB = MeshBuilder()
        val wallB = MeshBuilder()
        val crateB = MeshBuilder()
        val steelB = MeshBuilder()
        val glowB = MeshBuilder()
        val distantB = MeshBuilder()

        fun addConcrete(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, r: Float = 0.96f, g: Float = 0.99f, b: Float = 1.02f) {
            wallB.addBox(x0, y0, z0, x1, y1, z1, tileSize = 3.2f, r = r, g = g, b = b, aoBottom = 0.5f, aoTop = 1.0f)
            colliders += AABB(x0, y0, z0, x1, y1, z1)
        }

        fun addCrate(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float) {
            crateB.addBox(x0, y0, z0, x1, y1, z1, tileSize = 1.8f, r = 1f, g = 1f, b = 1f, aoBottom = 0.58f, aoTop = 1.0f, unitUv = true)
            colliders += AABB(x0, y0, z0, x1, y1, z1)
        }

        // Cool concrete floor + steel grid mid corridor
        floorB.addBox(-HALF_SIZE, -0.4f, -HALF_SIZE, HALF_SIZE, 0f, HALF_SIZE, tileSize = 3.0f, r = 0.88f, g = 0.93f, b = 0.98f, aoBottom = 1f, aoTop = 1f)
        steelB.addBox(-4.2f, 0f, -22f, 4.2f, 0.08f, 22f, tileSize = 2.4f, r = 0.72f, g = 0.80f, b = 0.90f, aoBottom = 0.9f, aoTop = 1f)
        distantB.addBox(-110f, -0.9f, -110f, 110f, -0.42f, 110f, tileSize = 12f, r = 0.76f, g = 0.86f, b = 0.95f)

        // Perimeter facility walls
        val h = 6.8f
        val t = 1.4f
        addConcrete(-HALF_SIZE - t, 0f, -HALF_SIZE - t, HALF_SIZE + t, h, -HALF_SIZE)
        addConcrete(-HALF_SIZE - t, 0f, HALF_SIZE, HALF_SIZE + t, h, HALF_SIZE + t)
        addConcrete(-HALF_SIZE - t, 0f, -HALF_SIZE, -HALF_SIZE, h, HALF_SIZE)
        addConcrete(HALF_SIZE, 0f, -HALF_SIZE, HALF_SIZE + t, h, HALF_SIZE)

        // Glowing cyan cryo-conduit light strips running along perimeter
        for (y in listOf(4.2f)) {
            glowB.addBox(-HALF_SIZE + 0.05f, y, -HALF_SIZE + 0.05f, HALF_SIZE - 0.05f, y + 0.16f, -HALF_SIZE + 0.18f, unitUv = true, r = 0.2f, g = 1.0f, b = 0.95f)
            glowB.addBox(-HALF_SIZE + 0.05f, y, HALF_SIZE - 0.18f, HALF_SIZE - 0.05f, y + 0.16f, HALF_SIZE - 0.05f, unitUv = true, r = 0.2f, g = 1.0f, b = 0.95f)
            glowB.addBox(-HALF_SIZE + 0.05f, y, -HALF_SIZE + 0.05f, -HALF_SIZE + 0.18f, y + 0.16f, HALF_SIZE - 0.05f, unitUv = true, r = 0.2f, g = 1.0f, b = 0.95f)
            glowB.addBox(HALF_SIZE - 0.18f, y, -HALF_SIZE + 0.05f, HALF_SIZE - 0.05f, y + 0.16f, HALF_SIZE - 0.05f, unitUv = true, r = 0.2f, g = 1.0f, b = 0.95f)
        }

        // Distant industrial towers & alpine silhouettes
        distantB.addBox(-48f, 0f, -48f, -26f, 26f, -32f, tileSize = 6f, r = 0.62f, g = 0.72f, b = 0.84f)
        distantB.addBox(24f, 0f, -52f, 48f, 34f, -34f, tileSize = 6f, r = 0.56f, g = 0.66f, b = 0.78f)
        distantB.addBox(-12f, 0f, -56f, 14f, 18f, -38f, tileSize = 6f, r = 0.68f, g = 0.78f, b = 0.88f)
        distantB.addBox(-52f, 0f, -8f, -34f, 24f, 18f, tileSize = 6f, r = 0.62f, g = 0.72f, b = 0.84f)

        // Central Cryo Core Pylon (landmark)
        addConcrete(-2.2f, 0f, -2.2f, 2.2f, 5.8f, 2.2f, r = 0.86f, g = 0.92f, b = 0.98f)
        glowB.addBox(-2.28f, 1.2f, -0.35f, 2.28f, 4.4f, 0.35f, unitUv = true, r = 0.2f, g = 1.0f, b = 0.96f)
        glowB.addBox(-0.35f, 1.2f, -2.28f, 0.35f, 4.4f, 2.28f, unitUv = true, r = 0.2f, g = 1.0f, b = 0.96f)

        // Clean angled bunker walls (open tactical sightlines)
        addConcrete(-15f, 0f, -13f, -13f, 4.4f, -4f)
        addConcrete(13f, 0f, -13f, 15f, 4.4f, -4f)
        addConcrete(-15f, 0f, 4f, -13f, 4.4f, 13f)
        addConcrete(13f, 0f, 4f, 15f, 4.4f, 13f)

        // Overhead gantry bridges
        steelB.addBox(-15f, 4.4f, -10.5f, 15f, 5.0f, -8.5f, tileSize = 2.4f, r = 0.75f, g = 0.82f, b = 0.90f)
        steelB.addBox(-15f, 4.4f, 8.5f, 15f, 5.0f, 10.5f, tileSize = 2.4f, r = 0.75f, g = 0.82f, b = 0.90f)

        // Mid frosted tactical crates
        addCrate(-8.5f, 0f, -8.5f, -6.3f, 1.9f, -6.3f)
        addCrate(6.3f, 0f, -8.5f, 8.5f, 1.9f, -6.3f)
        addCrate(-8.5f, 0f, 6.3f, -6.3f, 1.9f, 8.5f)
        addCrate(6.3f, 0f, 6.3f, 8.5f, 1.9f, 8.5f)

        // Side low cover barriers
        addConcrete(-21f, 0f, -1.2f, -17.5f, 1.35f, 1.2f, r = 0.72f, g = 0.80f, b = 0.88f)
        addConcrete(17.5f, 0f, -1.2f, 21f, 1.35f, 1.2f, r = 0.72f, g = 0.80f, b = 0.88f)
        addCrate(-3.6f, 0f, -15.5f, -1.5f, 1.7f, -13.5f)
        addCrate(1.5f, 0f, -15.5f, 3.6f, 1.7f, -13.5f)
        addCrate(-4.2f, 0f, 13.5f, -2.0f, 1.65f, 15.6f)
        addCrate(2.0f, 0f, 13.5f, 4.2f, 1.65f, 15.6f)

        val meshes = listOf(
            floorB.build(TexId.CONCRETE, roughness = 0.42f, metallic = 0.14f, bumpStrength = 0.65f),
            wallB.build(TexId.CONCRETE, roughness = 0.56f, metallic = 0.12f, bumpStrength = 0.72f),
            steelB.build(TexId.STEEL_WALL, roughness = 0.34f, metallic = 0.78f, bumpStrength = 0.58f),
            crateB.build(TexId.CRATE_ICE, roughness = 0.38f, metallic = 0.36f, bumpStrength = 0.62f),
            glowB.build(TexId.WHITE_GLOW, emissiveR = 0.18f, emissiveG = 1.45f, emissiveB = 1.38f, unlit = true),
            distantB.build(TexId.CONCRETE, roughness = 0.88f, metallic = 0.04f, bumpStrength = 0.15f),
        )

        val theme = ArenaTheme(
            sunDir = Vec3(-0.48f, 0.78f, 0.42f),
            sunColor = Vec3(1.25f, 1.38f, 1.58f),
            skyColor = Vec3(0.55f, 0.72f, 0.92f),
            groundBounceColor = Vec3(0.32f, 0.42f, 0.52f),
            zenithColor = Vec3(0.24f, 0.42f, 0.66f),
            horizonColor = Vec3(0.76f, 0.86f, 0.94f),
            fogColor = Vec3(0.72f, 0.82f, 0.92f),
            fogDensity = 0.0145f,
            cloudStrength = 0.58f,
            wetness = 0.25f,
            pointPos0 = Vec3(0f, 3.0f, 0f),
            pointColor0 = Vec3(0.18f, 1.5f, 1.45f),
            pointPos1 = Vec3(0f, 4.0f, -18f),
            pointColor1 = Vec3(0.2f, 1.0f, 1.15f),
            dustColor = floatArrayOf(0.86f, 0.96f, 1.0f, 0.65f),
            isRain = false,
        )

        return BuiltArena(
            id = ArenaId.NEXUS,
            theme = theme,
            halfSize = HALF_SIZE,
            colliders = colliders,
            radarWalls = colliders.filter { it.isWallForRadar },
            meshes = meshes,
            playerSpawn = Vec3(0f, 0f, 18.5f),
            playerSpawnYaw = 0f,
            enemySpawns = commonEnemySpawns(),
        )
    }

    // -------------------------------------------------------------------------
    // 3. PLAZA NEON — Rain-Slicked Twilight Tokyo Rooftop
    // -------------------------------------------------------------------------
    private fun buildNeon(): BuiltArena {
        val colliders = mutableListOf<AABB>()
        val floorB = MeshBuilder()
        val wallB = MeshBuilder()
        val crateB = MeshBuilder()
        val neonRedB = MeshBuilder()
        val neonCyanB = MeshBuilder()
        val distantB = MeshBuilder()

        fun addSteelWall(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, r: Float = 0.9f, g: Float = 0.92f, b: Float = 0.98f) {
            wallB.addBox(x0, y0, z0, x1, y1, z1, tileSize = 2.8f, r = r, g = g, b = b, aoBottom = 0.45f, aoTop = 1.0f)
            colliders += AABB(x0, y0, z0, x1, y1, z1)
        }

        fun addCrate(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float) {
            crateB.addBox(x0, y0, z0, x1, y1, z1, tileSize = 1.8f, r = 1f, g = 1f, b = 1f, aoBottom = 0.55f, aoTop = 1.0f, unitUv = true)
            colliders += AABB(x0, y0, z0, x1, y1, z1)
        }

        // Wet dark asphalt floor
        floorB.addBox(-HALF_SIZE, -0.4f, -HALF_SIZE, HALF_SIZE, 0f, HALF_SIZE, tileSize = 2.8f, r = 0.92f, g = 0.94f, b = 1.0f, aoBottom = 1f, aoTop = 1f)

        // Glowing neon lane guide strips flush with rooftop floor
        neonRedB.addBox(-HALF_SIZE + 1.5f, 0.01f, -0.14f, -4.5f, 0.04f, 0.14f, unitUv = true, r = 1f, g = 0.2f, b = 0.3f)
        neonCyanB.addBox(4.5f, 0.01f, -0.14f, HALF_SIZE - 1.5f, 0.04f, 0.14f, unitUv = true, r = 0.1f, g = 1f, b = 0.92f)
        neonRedB.addBox(-0.14f, 0.01f, 5.5f, 0.14f, 0.04f, HALF_SIZE - 2f, unitUv = true, r = 1f, g = 0.22f, b = 0.34f)
        neonCyanB.addBox(-0.14f, 0.01f, -HALF_SIZE + 2f, 0.14f, 0.04f, -5.5f, unitUv = true, r = 0.1f, g = 1f, b = 0.92f)

        // Perimeter sleek rooftop parapet walls
        val h = 4.6f
        val t = 1.3f
        addSteelWall(-HALF_SIZE - t, 0f, -HALF_SIZE - t, HALF_SIZE + t, h, -HALF_SIZE)
        addSteelWall(-HALF_SIZE - t, 0f, HALF_SIZE, HALF_SIZE + t, h, HALF_SIZE + t)
        addSteelWall(-HALF_SIZE - t, 0f, -HALF_SIZE, -HALF_SIZE, h, HALF_SIZE)
        addSteelWall(HALF_SIZE, 0f, -HALF_SIZE, HALF_SIZE + t, h, HALF_SIZE)

        // Dual-tone neon perimeter cap strips
        neonRedB.addBox(-HALF_SIZE, h - 0.18f, -HALF_SIZE + 0.05f, 0f, h - 0.02f, -HALF_SIZE + 0.18f, unitUv = true, r = 1f, g = 0.22f, b = 0.34f)
        neonCyanB.addBox(0f, h - 0.18f, -HALF_SIZE + 0.05f, HALF_SIZE, h - 0.02f, -HALF_SIZE + 0.18f, unitUv = true, r = 0.1f, g = 1f, b = 0.95f)
        neonCyanB.addBox(-HALF_SIZE, h - 0.18f, HALF_SIZE - 0.18f, 0f, h - 0.02f, HALF_SIZE - 0.05f, unitUv = true, r = 0.1f, g = 1f, b = 0.95f)
        neonRedB.addBox(0f, h - 0.18f, HALF_SIZE - 0.18f, HALF_SIZE, h - 0.02f, HALF_SIZE - 0.05f, unitUv = true, r = 1f, g = 0.22f, b = 0.34f)

        // Futuristic Tokyo skyscraper skyline around rooftop
        val towers = listOf(
            floatArrayOf(-44f, -44f, 10f, 38f, 0f),
            floatArrayOf(-26f, -50f, 12f, 52f, 1f),
            floatArrayOf(-6f, -46f, 10f, 44f, 0f),
            floatArrayOf(16f, -52f, 14f, 58f, 1f),
            floatArrayOf(38f, -44f, 11f, 40f, 0f),
            floatArrayOf(-50f, -12f, 12f, 46f, 1f),
            floatArrayOf(-48f, 18f, 12f, 36f, 0f),
            floatArrayOf(48f, -12f, 12f, 48f, 0f),
            floatArrayOf(48f, 20f, 12f, 38f, 1f),
            floatArrayOf(-18f, 50f, 14f, 42f, 0f),
            floatArrayOf(18f, 50f, 14f, 46f, 1f),
        )
        for (tw in towers) {
            val tx = tw[0]
            val tz = tw[1]
            val w = tw[2] * 0.5f
            val th = tw[3]
            distantB.addBox(tx - w, -12f, tz - w, tx + w, th, tz + w, tileSize = 6f, r = 0.55f, g = 0.58f, b = 0.72f)
            val nb = if (tw[4] < 0.5f) neonRedB else neonCyanB
            nb.addBox(tx - w - 0.1f, th * 0.65f, tz - 0.5f, tx + w + 0.1f, th * 0.65f + 0.8f, tz + 0.5f, unitUv = true)
            nb.addBox(tx - 0.5f, th - 0.8f, tz - w - 0.1f, tx + 0.5f, th - 0.2f, tz + w + 0.1f, unitUv = true)
        }

        // Sleek geometric cover walls & glowing billboard pillars
        addSteelWall(-10.5f, 0f, -10.5f, -4.5f, 2.3f, -9.2f)
        neonRedB.addBox(-10.5f, 2.15f, -9.18f, -4.5f, 2.28f, -9.08f, unitUv = true)
        addSteelWall(4.5f, 0f, -10.5f, 10.5f, 2.3f, -9.2f)
        neonCyanB.addBox(4.5f, 2.15f, -9.18f, 10.5f, 2.28f, -9.08f, unitUv = true)

        addSteelWall(-10.5f, 0f, 9.2f, -4.5f, 2.3f, 10.5f)
        neonCyanB.addBox(-10.5f, 2.15f, 9.08f, -4.5f, 2.28f, 9.18f, unitUv = true)
        addSteelWall(4.5f, 0f, 9.2f, 10.5f, 2.3f, 10.5f)
        neonRedB.addBox(4.5f, 2.15f, 9.08f, 10.5f, 2.28f, 9.18f, unitUv = true)

        // Central dual-frame neon monument
        addSteelWall(-2.8f, 0f, -0.7f, -1.6f, 4.8f, 0.7f)
        addSteelWall(1.6f, 0f, -0.7f, 2.8f, 4.8f, 0.7f)
        wallB.addBox(-2.8f, 4.1f, -0.8f, 2.8f, 4.9f, 0.8f, tileSize = 2.4f)
        neonRedB.addBox(-1.62f, 0.5f, -0.4f, -1.52f, 4.1f, 0.4f, unitUv = true)
        neonCyanB.addBox(1.52f, 0.5f, -0.4f, 1.62f, 4.1f, 0.4f, unitUv = true)

        // Tactical dark crimson-striped crates
        addCrate(-17.5f, 0f, -13f, -15.2f, 1.85f, -10.8f)
        addCrate(15.2f, 0f, -13f, 17.5f, 1.85f, -10.8f)
        addCrate(-17.5f, 0f, 10.8f, -15.2f, 1.85f, 13f)
        addCrate(15.2f, 0f, 10.8f, 17.5f, 1.85f, 13f)
        addCrate(-14.5f, 0f, -1.1f, -12.3f, 1.9f, 1.1f)
        addCrate(12.3f, 0f, -1.1f, 14.5f, 1.9f, 1.1f)
        addCrate(-3.6f, 0f, -16.8f, -1.5f, 1.65f, -14.7f)
        addCrate(1.5f, 0f, -16.8f, 3.6f, 1.65f, -14.7f)
        addCrate(-3.6f, 0f, 14.2f, -1.5f, 1.65f, 16.3f)
        addCrate(1.5f, 0f, 14.2f, 3.6f, 1.65f, 16.3f)

        val meshes = listOf(
            floorB.build(TexId.ASPHALT_WET, roughness = 0.24f, metallic = 0.22f, bumpStrength = 0.65f),
            wallB.build(TexId.STEEL_WALL, roughness = 0.30f, metallic = 0.72f, bumpStrength = 0.55f),
            crateB.build(TexId.CRATE_DARK, roughness = 0.35f, metallic = 0.45f, bumpStrength = 0.60f),
            neonRedB.build(TexId.WHITE_GLOW, emissiveR = 2.0f, emissiveG = 0.25f, emissiveB = 0.42f, unlit = true),
            neonCyanB.build(TexId.WHITE_GLOW, emissiveR = 0.14f, emissiveG = 1.7f, emissiveB = 1.65f, unlit = true),
            distantB.build(TexId.STEEL_WALL, roughness = 0.7f, metallic = 0.3f, bumpStrength = 0.1f),
        )

        val theme = ArenaTheme(
            sunDir = Vec3(0.32f, 0.48f, -0.82f),
            sunColor = Vec3(0.68f, 0.78f, 1.25f),
            skyColor = Vec3(0.28f, 0.34f, 0.56f),
            groundBounceColor = Vec3(0.22f, 0.16f, 0.26f),
            zenithColor = Vec3(0.05f, 0.06f, 0.14f),
            horizonColor = Vec3(0.22f, 0.18f, 0.36f),
            fogColor = Vec3(0.14f, 0.13f, 0.24f),
            fogDensity = 0.0155f,
            cloudStrength = 0.32f,
            wetness = 0.88f,
            pointPos0 = Vec3(-8f, 2.8f, 0f),
            pointColor0 = Vec3(2.1f, 0.28f, 0.52f),
            pointPos1 = Vec3(8f, 2.8f, 0f),
            pointColor1 = Vec3(0.18f, 1.85f, 1.85f),
            dustColor = floatArrayOf(0.75f, 0.86f, 1.0f, 0.50f),
            isRain = true,
        )

        return BuiltArena(
            id = ArenaId.NEON,
            theme = theme,
            halfSize = HALF_SIZE,
            colliders = colliders,
            radarWalls = colliders.filter { it.isWallForRadar },
            meshes = meshes,
            playerSpawn = Vec3(0f, 0f, 18.5f),
            playerSpawnYaw = 0f,
            enemySpawns = commonEnemySpawns(),
        )
    }
}
