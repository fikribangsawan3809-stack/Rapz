package com.example.game.engine

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.sim.ArenaId
import com.example.game.sim.GameEngine
import com.example.game.sim.WeaponType
import com.example.game.world.ArenaMaps
import com.example.game.world.BuiltArena
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.sin

/**
 * OpenGL ES 3.0 tactical FPS renderer.
 * Draws: animated procedural sky dome -> PBR-lit arena architecture -> articulated bots with
 * contact shadows & laser telegraphs -> additive tracers/sparks/rain/dust -> depth-cleared
 * first-person 3D weapon with dynamic sway, recoil, reload tilt, ADS transition, and muzzle flash.
 */
class GameRenderer(
    private val engine: GameEngine,
    initialArena: ArenaId,
) : GLSurfaceView.Renderer {

    private lateinit var worldShader: WorldShader
    private lateinit var skyShader: SkyShader
    private lateinit var fxShader: FxShader
    private lateinit var textures: Map<TexId, Int>
    private lateinit var weaponModels: Map<WeaponType, WeaponModel>
    private lateinit var botModels: BotModels

    private var skyVao = 0
    private var skyVbo = 0
    private var fxVao = 0
    private var fxVbo = 0
    private val maxFxVerts = 2200
    private val fxArray = FloatArray(maxFxVerts * 7)
    private lateinit var fxBuffer: FloatBuffer

    private var currentArena: BuiltArena? = null
    private var lastArenaId: ArenaId = initialArena
    @Volatile private var pendingArenaId: ArenaId? = initialArena

    private var screenW = 1
    private var screenH = 1
    private var lastTimeNanos = 0L
    private var elapsedTime = 0f

    // Reusable matrices to avoid GC pressure at 60fps
    private val projMat = FloatArray(16)
    private val viewMat = FloatArray(16)
    private val skyViewMat = FloatArray(16)
    private val vpMat = FloatArray(16)
    private val modelMat = FloatArray(16)
    private val mvpMat = FloatArray(16)
    private val normalMat = FloatArray(9)
    private val weaponProjMat = FloatArray(16)

    fun switchArena(arenaId: ArenaId) {
        lastArenaId = arenaId
        pendingArenaId = arenaId
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        // New EGL context: drop old handle references without calling glDelete on stale IDs
        currentArena = null
        if (pendingArenaId == null) {
            pendingArenaId = lastArenaId
        }

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        worldShader = WorldShader(ShaderPrograms.buildProgram(ShaderPrograms.WORLD_VERT, ShaderPrograms.WORLD_FRAG))
        skyShader = SkyShader(ShaderPrograms.buildProgram(ShaderPrograms.SKY_VERT, ShaderPrograms.SKY_FRAG))
        fxShader = FxShader(ShaderPrograms.buildProgram(ShaderPrograms.FX_VERT, ShaderPrograms.FX_FRAG))

        textures = ProceduralTextures.createAll()
        weaponModels = WeaponMeshes.buildAll()
        botModels = BotModels.build()

        val skyPair = SkyDomeBuilder.createCubeVao()
        skyVao = skyPair.first
        skyVbo = skyPair.second

        fxBuffer = ByteBuffer.allocateDirect(fxArray.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        val vaos = IntArray(1)
        val vbos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(1, vbos, 0)
        fxVao = vaos[0]
        fxVbo = vbos[0]
        GLES30.glBindVertexArray(fxVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, fxVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, fxArray.size * 4, null, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 7 * 4, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, 7 * 4, 3 * 4)
        GLES30.glBindVertexArray(0)

        lastTimeNanos = System.nanoTime()
        loadPendingArenaIfNeeded()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        screenW = width.coerceAtLeast(1)
        screenH = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, screenW, screenH)
    }

    private fun loadPendingArenaIfNeeded() {
        val next = pendingArenaId ?: return
        pendingArenaId = null
        currentArena?.release()
        val built = ArenaMaps.build(next)
        currentArena = built
        engine.loadArena(built)
    }

    override fun onDrawFrame(gl: GL10?) {
        loadPendingArenaIfNeeded()
        val arena = currentArena ?: return

        val now = System.nanoTime()
        val dt = ((now - lastTimeNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastTimeNanos = now
        elapsedTime += dt

        engine.step(dt)

        val aspect = screenW.toFloat() / screenH.toFloat()
        Matrix.perspectiveM(projMat, 0, engine.currentFov, aspect, 0.1f, 180f)

        val camPos = engine.getCameraPos()
        val lookDir = engine.getLookDir()
        Matrix.setLookAtM(
            viewMat, 0,
            camPos.x, camPos.y, camPos.z,
            camPos.x + lookDir.x, camPos.y + lookDir.y, camPos.z + lookDir.z,
            0f, 1f, 0f,
        )
        Matrix.multiplyMM(vpMat, 0, projMat, 0, viewMat, 0)

        GLES30.glClearColor(arena.theme.fogColor.x, arena.theme.fogColor.y, arena.theme.fogColor.z, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 1. Draw Arena World & Bots
        setupWorldShaderFrame(arena, camPos)
        Matrix.setIdentityM(modelMat, 0)
        applyModelTransform()
        GLES30.glUniform1f(worldShader.uIsWeapon, 0f)
        GLES30.glUniform1f(worldShader.uAlpha, 1f)

        for (mesh in arena.meshes) {
            drawMesh(mesh, arena.theme.wetness)
        }

        // Draw Bots + contact shadows
        drawBots()

        // 2. Draw Sky Dome behind everything (LEQUAL depth)
        drawSky(arena)

        // 3. Draw FX (Tracers, laser telegraph, sparks, rain/dust motes)
        drawEffects(arena)

        // 4. Draw First-Person 3D Weapon (hide during Operator sniper scope ADS)
        val hideGunForSniperScope = engine.currentWeapon == WeaponType.OPERATOR && engine.adsBlend > 0.72f
        if (!hideGunForSniperScope) {
            drawFirstPersonWeapon(arena, aspect)
        }
    }

    private fun setupWorldShaderFrame(arena: BuiltArena, camPos: com.example.game.world.Vec3) {
        val t = arena.theme
        GLES30.glUseProgram(worldShader.program)
        GLES30.glUniform1i(worldShader.uTex, 0)
        GLES30.glUniform3f(worldShader.uCameraPos, camPos.x, camPos.y, camPos.z)
        GLES30.glUniform3f(worldShader.uSunDir, t.sunDir.x, t.sunDir.y, t.sunDir.z)
        GLES30.glUniform3f(worldShader.uSunColor, t.sunColor.x, t.sunColor.y, t.sunColor.z)
        GLES30.glUniform3f(worldShader.uSkyColor, t.skyColor.x, t.skyColor.y, t.skyColor.z)
        GLES30.glUniform3f(worldShader.uGroundColor, t.groundBounceColor.x, t.groundBounceColor.y, t.groundBounceColor.z)
        GLES30.glUniform3f(worldShader.uFogColor, t.fogColor.x, t.fogColor.y, t.fogColor.z)
        GLES30.glUniform1f(worldShader.uFogDensity, t.fogDensity)
        GLES30.glUniform3f(worldShader.uPointPos0, t.pointPos0.x, t.pointPos0.y, t.pointPos0.z)
        GLES30.glUniform3f(worldShader.uPointColor0, t.pointColor0.x, t.pointColor0.y, t.pointColor0.z)
        GLES30.glUniform3f(worldShader.uPointPos1, t.pointPos1.x, t.pointPos1.y, t.pointPos1.z)
        GLES30.glUniform3f(worldShader.uPointColor1, t.pointColor1.x, t.pointColor1.y, t.pointColor1.z)
        GLES30.glUniform3f(worldShader.uFlashPos, engine.flashWorldX, engine.flashWorldY, engine.flashWorldZ)
        GLES30.glUniform3f(worldShader.uFlashColor, engine.flashR, engine.flashG, engine.flashB)
        GLES30.glUniform1f(worldShader.uFlashIntensity, engine.playerMuzzleFlash * 3.6f)
    }

    private fun applyModelTransform() {
        Matrix.multiplyMM(mvpMat, 0, vpMat, 0, modelMat, 0)
        GLES30.glUniformMatrix4fv(worldShader.uMVP, 1, false, mvpMat, 0)
        GLES30.glUniformMatrix4fv(worldShader.uModel, 1, false, modelMat, 0)
        // Upper 3x3 normal matrix (safe for uniform scale + rotations)
        normalMat[0] = modelMat[0]; normalMat[1] = modelMat[1]; normalMat[2] = modelMat[2]
        normalMat[3] = modelMat[4]; normalMat[4] = modelMat[5]; normalMat[5] = modelMat[6]
        normalMat[6] = modelMat[8]; normalMat[7] = modelMat[9]; normalMat[8] = modelMat[10]
        GLES30.glUniformMatrix3fv(worldShader.uNormalMat, 1, false, normalMat, 0)
    }

    private fun drawMesh(
        mesh: Mesh,
        wetness: Float = 0f,
        tintR: Float = 1f, tintG: Float = 1f, tintB: Float = 1f,
        extraEmissiveR: Float = 0f, extraEmissiveG: Float = 0f, extraEmissiveB: Float = 0f,
        alpha: Float = 1f,
    ) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures[mesh.texId] ?: 0)
        GLES30.glUniform3f(worldShader.uTintMul, tintR, tintG, tintB)
        GLES30.glUniform1f(worldShader.uRoughness, mesh.roughness)
        GLES30.glUniform1f(worldShader.uMetallic, mesh.metallic)
        GLES30.glUniform1f(worldShader.uBumpStrength, mesh.bumpStrength)
        GLES30.glUniform1f(worldShader.uWetness, wetness)
        GLES30.glUniform3f(
            worldShader.uEmissive,
            mesh.emissiveR + extraEmissiveR,
            mesh.emissiveG + extraEmissiveG,
            mesh.emissiveB + extraEmissiveB,
        )
        GLES30.glUniform1f(worldShader.uUnlit, if (mesh.unlit) 1f else 0f)
        GLES30.glUniform1f(worldShader.uAlpha, alpha)
        mesh.draw()
    }

    private fun drawBots() {
        val baseMat = FloatArray(16)
        val partMat = FloatArray(16)

        for (bot in engine.bots) {
            val arch = bot.archetype
            val s = arch.scale
            val yawDeg = bot.yaw * 180f / PI.toFloat()

            // Soft contact shadow disc on ground
            if (bot.isAlive) {
                GLES30.glEnable(GLES30.GL_BLEND)
                GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
                GLES30.glDepthMask(false)
                Matrix.setIdentityM(modelMat, 0)
                Matrix.translateM(modelMat, 0, bot.x, 0.02f, bot.z)
                Matrix.scaleM(modelMat, 0, s, 1f, s)
                applyModelTransform()
                drawMesh(botModels.shadowDisc, alpha = 0.42f)
                GLES30.glDepthMask(true)
                GLES30.glDisable(GLES30.GL_BLEND)
            }

            // Root transform for bot
            Matrix.setIdentityM(baseMat, 0)
            Matrix.translateM(baseMat, 0, bot.x, bot.y, bot.z)
            Matrix.rotateM(baseMat, 0, yawDeg, 0f, 1f, 0f)
            if (!bot.isAlive) {
                Matrix.rotateM(baseMat, 0, -bot.deathTilt * 62f, 1f, 0f, 0f)
            }
            Matrix.scaleM(baseMat, 0, s, s, s)

            val flashR = bot.hitFlash * 1.4f
            val flashG = bot.hitFlash * 0.45f
            val flashB = bot.hitFlash * 0.42f

            // Torso & Head
            System.arraycopy(baseMat, 0, modelMat, 0, 16)
            applyModelTransform()
            drawMesh(botModels.torso, tintR = arch.armorR, tintG = arch.armorG, tintB = arch.armorB, extraEmissiveR = flashR, extraEmissiveG = flashG, extraEmissiveB = flashB)
            drawMesh(botModels.head, tintR = arch.armorR, tintG = arch.armorG, tintB = arch.armorB, extraEmissiveR = flashR, extraEmissiveG = flashG, extraEmissiveB = flashB)
            drawMesh(
                botModels.visor,
                tintR = arch.visorR, tintG = arch.visorG, tintB = arch.visorB,
                extraEmissiveR = arch.visorR * 0.6f + flashR,
                extraEmissiveG = arch.visorG * 0.6f + flashG,
                extraEmissiveB = arch.visorB * 0.6f + flashB,
            )

            // Walking legs
            val swing = if (bot.isAlive) sin(bot.walkPhase) * 24f else 0f
            Matrix.translateM(partMat, 0, baseMat, 0, -0.15f, 0.74f, 0f)
            Matrix.rotateM(partMat, 0, swing, 1f, 0f, 0f)
            System.arraycopy(partMat, 0, modelMat, 0, 16)
            applyModelTransform()
            drawMesh(botModels.leg, extraEmissiveR = flashR, extraEmissiveG = flashG, extraEmissiveB = flashB)

            Matrix.translateM(partMat, 0, baseMat, 0, 0.15f, 0.74f, 0f)
            Matrix.rotateM(partMat, 0, -swing, 1f, 0f, 0f)
            System.arraycopy(partMat, 0, modelMat, 0, 16)
            applyModelTransform()
            drawMesh(botModels.leg, extraEmissiveR = flashR, extraEmissiveG = flashG, extraEmissiveB = flashB)

            // Aiming arms + gun with recoil
            Matrix.translateM(partMat, 0, baseMat, 0, 0f, 1.24f, -bot.recoilKick * 0.08f)
            Matrix.rotateM(partMat, 0, -bot.recoilKick * 8f, 1f, 0f, 0f)
            System.arraycopy(partMat, 0, modelMat, 0, 16)
            applyModelTransform()
            drawMesh(botModels.armAndGun, extraEmissiveR = flashR, extraEmissiveG = flashG, extraEmissiveB = flashB)
        }
    }

    private fun drawSky(arena: BuiltArena) {
        val t = arena.theme
        GLES30.glUseProgram(skyShader.program)
        // Strip translation from view matrix so sky stays infinitely far
        System.arraycopy(viewMat, 0, skyViewMat, 0, 16)
        skyViewMat[12] = 0f; skyViewMat[13] = 0f; skyViewMat[14] = 0f
        Matrix.multiplyMM(mvpMat, 0, projMat, 0, skyViewMat, 0)
        GLES30.glUniformMatrix4fv(skyShader.uVP, 1, false, mvpMat, 0)
        GLES30.glUniform3f(skyShader.uZenithColor, t.zenithColor.x, t.zenithColor.y, t.zenithColor.z)
        GLES30.glUniform3f(skyShader.uHorizonColor, t.horizonColor.x, t.horizonColor.y, t.horizonColor.z)
        GLES30.glUniform3f(skyShader.uGroundColor, t.groundBounceColor.x * 0.7f, t.groundBounceColor.y * 0.7f, t.groundBounceColor.z * 0.7f)
        GLES30.glUniform3f(skyShader.uSunDir, t.sunDir.x, t.sunDir.y, t.sunDir.z)
        GLES30.glUniform3f(skyShader.uSunColor, t.sunColor.x, t.sunColor.y, t.sunColor.z)
        GLES30.glUniform1f(skyShader.uTime, elapsedTime)
        GLES30.glUniform1f(skyShader.uCloudStrength, t.cloudStrength)

        GLES30.glCullFace(GLES30.GL_FRONT)
        GLES30.glDepthMask(false)
        GLES30.glBindVertexArray(skyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 36)
        GLES30.glDepthMask(true)
        GLES30.glCullFace(GLES30.GL_BACK)
    }

    private fun drawEffects(arena: BuiltArena) {
        var idx = 0
        fun pushLine(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            r: Float, g: Float, b: Float, a: Float,
        ) {
            if (idx + 14 > fxArray.size) return
            fxArray[idx++] = x0; fxArray[idx++] = y0; fxArray[idx++] = z0
            fxArray[idx++] = r; fxArray[idx++] = g; fxArray[idx++] = b; fxArray[idx++] = a
            fxArray[idx++] = x1; fxArray[idx++] = y1; fxArray[idx++] = z1
            fxArray[idx++] = r; fxArray[idx++] = g; fxArray[idx++] = b; fxArray[idx++] = a
        }

        // Bullet tracer lines
        for (tr in engine.tracers) {
            val a = (tr.life / tr.maxLife).coerceIn(0f, 1f)
            pushLine(tr.x0, tr.y0, tr.z0, tr.x1, tr.y1, tr.z1, tr.r, tr.g, tr.b, a)
        }

        // Sniper bot red warning laser telegraph
        val camPos = engine.getCameraPos()
        for (bot in engine.bots) {
            if (bot.isAlive && bot.laserTelegraph > 0.1f) {
                pushLine(
                    bot.x, bot.y + 1.38f * bot.archetype.scale, bot.z,
                    camPos.x, camPos.y - 0.12f, camPos.z,
                    1.0f, 0.12f, 0.35f, 0.72f,
                )
            }
        }

        // Sparks (short velocity streaks look super punchy!)
        for (p in engine.particles) {
            val a = (p.life / p.maxLife).coerceIn(0f, 1f)
            pushLine(
                p.x, p.y, p.z,
                p.x + p.vx * 0.045f, p.y + p.vy * 0.045f, p.z + p.vz * 0.045f,
                p.r, p.g, p.b, a,
            )
        }

        // Ambient dust / snow / rain streaks
        val dc = arena.theme.dustColor
        val lenY = if (arena.theme.isRain) 0.58f else 0.07f
        val slantX = if (arena.theme.isRain) 0.08f else 0.04f
        for (m in engine.ambientMotes) {
            pushLine(
                m.x, m.y, m.z,
                m.x + slantX, m.y + lenY, m.z,
                dc[0], dc[1], dc[2], dc[3],
            )
        }

        if (idx == 0) return
        fxBuffer.clear()
        fxBuffer.put(fxArray, 0, idx)
        fxBuffer.position(0)

        GLES30.glUseProgram(fxShader.program)
        GLES30.glUniformMatrix4fv(fxShader.uVP, 1, false, vpMat, 0)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        GLES30.glDepthMask(false)
        GLES30.glLineWidth(3.2f)

        GLES30.glBindVertexArray(fxVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, fxVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, idx * 4, fxBuffer)
        GLES30.glDrawArrays(GLES30.GL_LINES, 0, idx / 7)

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawFirstPersonWeapon(arena: BuiltArena, aspect: Float) {
        val model = weaponModels[engine.currentWeapon] ?: return
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glUseProgram(worldShader.program)
        GLES30.glUniform1f(worldShader.uIsWeapon, 1f)

        Matrix.perspectiveM(weaponProjMat, 0, 66f, aspect, 0.05f, 12f)
        // Compute weapon position blending smoothly between Hip-fire and ADS
        val hipX = 0.24f
        val hipY = -0.22f
        val hipZ = -0.44f
        val adsX = 0.0f
        val adsY = -0.095f
        val adsZ = -0.34f
        val b = engine.adsBlend

        val bobX = kotlin.math.cos(engine.walkBobTime) * 0.012f * engine.walkBobAmount * (1f - b * 0.78f)
        val bobY = kotlin.math.abs(sin(engine.walkBobTime)) * 0.016f * engine.walkBobAmount * (1f - b * 0.78f)
        val reloadDip = if (engine.isReloading) -0.18f else 0f
        val switchDip = -engine.gunSwitchOffset * 0.30f

        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(
            modelMat, 0,
            hipX + (adsX - hipX) * b + bobX + engine.gunSwayX,
            hipY + (adsY - hipY) * b - bobY + engine.gunSwayY + reloadDip + switchDip,
            hipZ + (adsZ - hipZ) * b + engine.gunRecoilBack,
        )
        Matrix.rotateM(modelMat, 0, engine.gunRecoilPitch, 1f, 0f, 0f)
        if (engine.isReloading) {
            Matrix.rotateM(modelMat, 0, -26f, 0f, 0f, 1f)
            Matrix.rotateM(modelMat, 0, -18f, 1f, 0f, 0f)
        }

        // Camera at origin looking down -Z for weapon view-model
        GLES30.glUniform3f(worldShader.uCameraPos, 0f, 0f, 0f)
        Matrix.multiplyMM(mvpMat, 0, weaponProjMat, 0, modelMat, 0)
        GLES30.glUniformMatrix4fv(worldShader.uMVP, 1, false, mvpMat, 0)
        GLES30.glUniformMatrix4fv(worldShader.uModel, 1, false, modelMat, 0)
        normalMat[0] = modelMat[0]; normalMat[1] = modelMat[1]; normalMat[2] = modelMat[2]
        normalMat[3] = modelMat[4]; normalMat[4] = modelMat[5]; normalMat[5] = modelMat[6]
        normalMat[6] = modelMat[8]; normalMat[7] = modelMat[9]; normalMat[8] = modelMat[10]
        GLES30.glUniformMatrix3fv(worldShader.uNormalMat, 1, false, normalMat, 0)

        // Bright warm key light from front-top for crisp metallic weapon highlights
        GLES30.glUniform3f(worldShader.uFlashPos, 0f, 0.08f, -1.0f)
        GLES30.glUniform1f(worldShader.uFlashIntensity, engine.playerMuzzleFlash * 2.8f)

        drawMesh(model.body, wetness = if (arena.theme.isRain) 0.35f else 0f)
        drawMesh(model.accent)
        drawMesh(model.glow)
    }
}
