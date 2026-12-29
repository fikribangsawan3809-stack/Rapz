package com.example.game.engine

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class Mesh(
    private val vbo: Int,
    private val vao: Int,
    val vertexCount: Int,
    val texId: TexId,
    val roughness: Float = 0.65f,
    val metallic: Float = 0.08f,
    val bumpStrength: Float = 0.6f,
    val emissiveR: Float = 0f,
    val emissiveG: Float = 0f,
    val emissiveB: Float = 0f,
    val unlit: Boolean = false,
) {
    fun draw() {
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)
    }

    fun release() {
        GLES30.glDeleteBuffers(1, intArrayOf(vbo), 0)
        GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
    }

    companion object {
        const val FLOATS_PER_VERT = 12
        const val STRIDE_BYTES = FLOATS_PER_VERT * 4

        fun createFromFloats(
            data: FloatArray,
            texId: TexId,
            roughness: Float = 0.65f,
            metallic: Float = 0.08f,
            bumpStrength: Float = 0.6f,
            emissiveR: Float = 0f,
            emissiveG: Float = 0f,
            emissiveB: Float = 0f,
            unlit: Boolean = false,
        ): Mesh {
            val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .apply { put(data); position(0) }

            val vaos = IntArray(1)
            val vbos = IntArray(1)
            GLES30.glGenVertexArrays(1, vaos, 0)
            GLES30.glGenBuffers(1, vbos, 0)

            GLES30.glBindVertexArray(vaos[0])
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[0])
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, buffer, GLES30.GL_STATIC_DRAW)

            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 0)
            GLES30.glEnableVertexAttribArray(1)
            GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 3 * 4)
            GLES30.glEnableVertexAttribArray(2)
            GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, STRIDE_BYTES, 6 * 4)
            GLES30.glEnableVertexAttribArray(3)
            GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, STRIDE_BYTES, 8 * 4)
            GLES30.glEnableVertexAttribArray(4)
            GLES30.glVertexAttribPointer(4, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 9 * 4)

            GLES30.glBindVertexArray(0)
            return Mesh(
                vbo = vbos[0], vao = vaos[0],
                vertexCount = data.size / FLOATS_PER_VERT,
                texId = texId, roughness = roughness, metallic = metallic, bumpStrength = bumpStrength,
                emissiveR = emissiveR, emissiveG = emissiveG, emissiveB = emissiveB, unlit = unlit,
            )
        }
    }
}

class MeshBuilder {
    private var buf = FloatArray(1024)
    private var size = 0

    private fun ensure(extra: Int) {
        if (size + extra > buf.size) {
            var newSize = buf.size * 2
            while (newSize < size + extra) newSize *= 2
            buf = buf.copyOf(newSize)
        }
    }

    fun pushVert(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float,
        ao: Float,
        r: Float, g: Float, b: Float,
    ) {
        ensure(Mesh.FLOATS_PER_VERT)
        buf[size++] = x; buf[size++] = y; buf[size++] = z
        buf[size++] = nx; buf[size++] = ny; buf[size++] = nz
        buf[size++] = u; buf[size++] = v
        buf[size++] = ao
        buf[size++] = r; buf[size++] = g; buf[size++] = b
    }

    fun addBox(
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float,
        tileSize: Float = 2.6f,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        aoBottom: Float = 0.56f,
        aoTop: Float = 1.0f,
        unitUv: Boolean = false,
        skipBottom: Boolean = false,
        skipTop: Boolean = false,
    ) {
        val sx = maxX - minX
        val sy = maxY - minY
        val sz = maxZ - minZ
        val uX = if (unitUv) 1f else sx / tileSize
        val vY = if (unitUv) 1f else sy / tileSize
        val uZ = if (unitUv) 1f else sz / tileSize

        quad(minX, minY, maxZ, 0f, vY, aoBottom, maxX, minY, maxZ, uX, vY, aoBottom, maxX, maxY, maxZ, uX, 0f, aoTop, minX, maxY, maxZ, 0f, 0f, aoTop, 0f, 0f, 1f, r, g, b)
        quad(maxX, minY, minZ, 0f, vY, aoBottom, minX, minY, minZ, uX, vY, aoBottom, minX, maxY, minZ, uX, 0f, aoTop, maxX, maxY, minZ, 0f, 0f, aoTop, 0f, 0f, -1f, r, g, b)
        quad(maxX, minY, maxZ, 0f, vY, aoBottom, maxX, minY, minZ, uZ, vY, aoBottom, maxX, maxY, minZ, uZ, 0f, aoTop, maxX, maxY, maxZ, 0f, 0f, aoTop, 1f, 0f, 0f, r, g, b)
        quad(minX, minY, minZ, 0f, vY, aoBottom, minX, minY, maxZ, uZ, vY, aoBottom, minX, maxY, maxZ, uZ, 0f, aoTop, minX, maxY, minZ, 0f, 0f, aoTop, -1f, 0f, 0f, r, g, b)
        if (!skipTop) quad(minX, maxY, maxZ, 0f, uZ, aoTop, maxX, maxY, maxZ, uX, uZ, aoTop, maxX, maxY, minZ, uX, 0f, aoTop, minX, maxY, minZ, 0f, 0f, aoTop, 0f, 1f, 0f, r, g, b)
        if (!skipBottom) quad(minX, minY, minZ, 0f, 0f, aoBottom, maxX, minY, minZ, uX, 0f, aoBottom, maxX, minY, maxZ, uX, uZ, aoBottom, minX, minY, maxZ, 0f, uZ, aoBottom, 0f, -1f, 0f, r, g, b)
    }

    fun addCenteredBox(
        cx: Float, cy: Float, cz: Float,
        wx: Float, hy: Float, dz: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        unitUv: Boolean = true,
        aoBottom: Float = 0.78f,
        aoTop: Float = 1.0f,
    ) {
        addBox(cx - wx * 0.5f, cy - hy * 0.5f, cz - dz * 0.5f, cx + wx * 0.5f, cy + hy * 0.5f, cz + dz * 0.5f, 1f, r, g, b, aoBottom, aoTop, unitUv)
    }

    fun addCylinderZ(cx: Float, cy: Float, z0: Float, z1: Float, radius: Float, segments: Int = 10, r: Float = 1f, g: Float = 1f, b: Float = 1f) {
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val x0 = cx + cos(a0) * radius; val y0 = cy + sin(a0) * radius
            val x1 = cx + cos(a1) * radius; val y1 = cy + sin(a1) * radius
            val nx0 = cos(a0); val ny0 = sin(a0); val nx1 = cos(a1); val ny1 = sin(a1)
            val u0 = i.toFloat() / segments; val u1 = (i + 1).toFloat() / segments
            pushVert(x0, y0, z0, nx0, ny0, 0f, u0, 0f, 0.92f, r, g, b)
            pushVert(x1, y1, z0, nx1, ny1, 0f, u1, 0f, 0.92f, r, g, b)
            pushVert(x1, y1, z1, nx1, ny1, 0f, u1, 1f, 0.92f, r, g, b)
            pushVert(x0, y0, z0, nx0, ny0, 0f, u0, 0f, 0.92f, r, g, b)
            pushVert(x1, y1, z1, nx1, ny1, 0f, u1, 1f, 0.92f, r, g, b)
            pushVert(x0, y0, z1, nx0, ny0, 0f, u0, 1f, 0.92f, r, g, b)
            pushVert(cx, cy, z1, 0f, 0f, 1f, 0.5f, 0.5f, 0.85f, r * 0.7f, g * 0.7f, b * 0.7f)
            pushVert(x0, y0, z1, 0f, 0f, 1f, 0.5f, 0.5f, 0.85f, r * 0.7f, g * 0.7f, b * 0.7f)
            pushVert(x1, y1, z1, 0f, 0f, 1f, 0.5f, 0.5f, 0.85f, r * 0.7f, g * 0.7f, b * 0.7f)
        }
    }

    fun addDiscXZ(cx: Float, y: Float, cz: Float, radius: Float, segments: Int = 16, r: Float = 0f, g: Float = 0f, b: Float = 0f) {
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            pushVert(cx, y, cz, 0f, 1f, 0f, 0.5f, 0.5f, 1f, r, g, b)
            pushVert(cx + cos(a1) * radius, y, cz + sin(a1) * radius, 0f, 1f, 0f, 0.5f, 0.5f, 1f, r, g, b)
            pushVert(cx + cos(a0) * radius, y, cz + sin(a0) * radius, 0f, 1f, 0f, 0.5f, 0.5f, 1f, r, g, b)
        }
    }

    private fun quad(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float, ao0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float, ao1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float, ao2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float, ao3: Float,
        nx: Float, ny: Float, nz: Float, r: Float, g: Float, b: Float,
    ) {
        pushVert(x0, y0, z0, nx, ny, nz, u0, v0, ao0, r, g, b)
        pushVert(x1, y1, z1, nx, ny, nz, u1, v1, ao1, r, g, b)
        pushVert(x2, y2, z2, nx, ny, nz, u2, v2, ao2, r, g, b)
        pushVert(x0, y0, z0, nx, ny, nz, u0, v0, ao0, r, g, b)
        pushVert(x2, y2, z2, nx, ny, nz, u2, v2, ao2, r, g, b)
        pushVert(x3, y3, z3, nx, ny, nz, u3, v3, ao3, r, g, b)
    }

    fun build(
        texId: TexId,
        roughness: Float = 0.65f,
        metallic: Float = 0.08f,
        bumpStrength: Float = 0.6f,
        emissiveR: Float = 0f,
        emissiveG: Float = 0f,
        emissiveB: Float = 0f,
        unlit: Boolean = false,
    ): Mesh = Mesh.createFromFloats(buf.copyOf(size), texId, roughness, metallic, bumpStrength, emissiveR, emissiveG, emissiveB, unlit)
}

object SkyDomeBuilder {
    fun createCubeVao(): Pair<Int, Int> {
        val verts = floatArrayOf(
            -1f,  1f, -1f, -1f, -1f, -1f,  1f, -1f, -1f,  1f, -1f, -1f,  1f,  1f, -1f, -1f,  1f, -1f,
            -1f, -1f,  1f, -1f, -1f, -1f, -1f,  1f, -1f, -1f,  1f, -1f, -1f,  1f,  1f, -1f, -1f,  1f,
             1f, -1f, -1f,  1f, -1f,  1f,  1f,  1f,  1f,  1f,  1f,  1f,  1f,  1f, -1f,  1f, -1f, -1f,
            -1f, -1f,  1f, -1f,  1f,  1f,  1f,  1f,  1f,  1f,  1f,  1f,  1f, -1f,  1f, -1f, -1f,  1f,
            -1f,  1f, -1f,  1f,  1f, -1f,  1f,  1f,  1f,  1f,  1f,  1f, -1f,  1f,  1f, -1f,  1f, -1f,
            -1f, -1f, -1f, -1f, -1f,  1f,  1f, -1f, -1f,  1f, -1f, -1f, -1f, -1f,  1f,  1f, -1f,  1f,
        )
        val buffer = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(verts); position(0) }
        val vaos = IntArray(1)
        val vbos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(1, vbos, 0)
        GLES30.glBindVertexArray(vaos[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.size * 4, buffer, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, 0)
        GLES30.glBindVertexArray(0)
        return vaos[0] to vbos[0]
    }
}
