package com.example.game.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.opengl.GLES30
import android.opengl.GLUtils
import kotlin.math.sin
import kotlin.random.Random

enum class TexId {
    SANDSTONE,
    TERRACOTTA,
    CONCRETE,
    STEEL_WALL,
    CRATE_TEAL,
    CRATE_ICE,
    CRATE_DARK,
    ASPHALT_WET,
    GUNMETAL,
    BOT_ARMOR,
    WHITE_GLOW,
}

object ProceduralTextures {
    private const val SIZE = 256

    fun createAll(): Map<TexId, Int> {
        val map = mutableMapOf<TexId, Int>()
        map[TexId.SANDSTONE] = upload(genSandstone())
        map[TexId.TERRACOTTA] = upload(genTerracotta())
        map[TexId.CONCRETE] = upload(genConcrete())
        map[TexId.STEEL_WALL] = upload(genSteelWall())
        map[TexId.CRATE_TEAL] = upload(genCrate(Color.rgb(42, 118, 122), Color.rgb(26, 76, 80), Color.rgb(230, 178, 86)))
        map[TexId.CRATE_ICE] = upload(genCrate(Color.rgb(112, 138, 158), Color.rgb(68, 92, 112), Color.rgb(38, 212, 200)))
        map[TexId.CRATE_DARK] = upload(genCrate(Color.rgb(42, 46, 58), Color.rgb(24, 27, 36), Color.rgb(255, 70, 85)))
        map[TexId.ASPHALT_WET] = upload(genAsphalt())
        map[TexId.GUNMETAL] = upload(genGunmetal())
        map[TexId.BOT_ARMOR] = upload(genBotArmor())
        map[TexId.WHITE_GLOW] = upload(genSolidWhite())
        return map
    }

    private fun upload(bitmap: Bitmap): Int {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        bitmap.recycle()
        return id
    }

    private fun clamp255(v: Int): Int = v.coerceIn(0, 255)

    private fun addGrain(bmp: Bitmap, strength: Int, seed: Int) {
        val rng = Random(seed)
        val pixels = IntArray(SIZE * SIZE)
        bmp.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
        for (i in pixels.indices) {
            val c = pixels[i]
            val n = rng.nextInt(-strength, strength + 1)
            val wave = (sin((i / SIZE) * 0.09) * 3.0).toInt()
            val r = clamp255(Color.red(c) + n + wave)
            val g = clamp255(Color.green(c) + n + wave)
            val b = clamp255(Color.blue(c) + n + wave)
            pixels[i] = Color.rgb(r, g, b)
        }
        bmp.setPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
    }

    private fun genSandstone(): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        c.drawColor(Color.rgb(218, 190, 146))
        val rows = 4
        val rowH = SIZE / rows
        val rng = Random(11)
        for (r in 0 until rows) {
            val y = r * rowH
            val cols = 2
            val colW = SIZE / cols
            val offset = if (r % 2 == 1) colW / 2 else 0
            for (k in -1..cols) {
                val x = k * colW + offset
                val shade = rng.nextInt(-14, 15)
                p.color = Color.rgb(clamp255(214 + shade), clamp255(184 + shade), clamp255(138 + shade))
                p.style = Paint.Style.FILL
                c.drawRect((x + 2).toFloat(), (y + 2).toFloat(), (x + colW - 2).toFloat(), (y + rowH - 2).toFloat(), p)
                p.color = Color.argb(48, 255, 246, 224)
                c.drawRect((x + 2).toFloat(), (y + 2).toFloat(), (x + colW - 2).toFloat(), (y + 6).toFloat(), p)
                p.color = Color.argb(65, 92, 68, 42)
                c.drawRect((x + 2).toFloat(), (y + rowH - 5).toFloat(), (x + colW - 2).toFloat(), (y + rowH - 2).toFloat(), p)
            }
        }
        p.color = Color.argb(55, 165, 130, 88)
        c.drawRect(0f, (SIZE - 26).toFloat(), SIZE.toFloat(), (SIZE - 18).toFloat(), p)
        addGrain(bmp, 9, 101)
        return bmp
    }

    private fun genTerracotta(): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        c.drawColor(Color.rgb(122, 86, 66))
        val n = 4
        val step = SIZE / n
        val rng = Random(22)
        for (y in 0 until n) {
            for (x in 0 until n) {
                val shade = rng.nextInt(-15, 15)
                p.color = Color.rgb(clamp255(178 + shade), clamp255(132 + shade), clamp255(96 + shade))
                val lx = x * step + 3f
                val ty = y * step + 3f
                c.drawRect(lx, ty, lx + step - 6f, ty + step - 6f, p)
                p.color = Color.argb(38, 255, 228, 196)
                c.drawRect(lx, ty, lx + step - 6f, ty + 3f, p)
                p.color = Color.argb(40, 80, 48, 32)
                c.drawRect(lx, ty + step - 9f, lx + step - 6f, ty + step - 6f, p)
            }
        }
        addGrain(bmp, 10, 202)
        return bmp
    }

    private fun genConcrete(): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        c.drawColor(Color.rgb(154, 166, 178))
        val panels = listOf(0, SIZE / 2)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.color = Color.rgb(98, 112, 126)
        for (px in panels) {
            for (py in panels) {
                c.drawRect(px.toFloat(), py.toFloat(), (px + SIZE / 2).toFloat(), (py + SIZE / 2).toFloat(), p)
            }
        }
        p.style = Paint.Style.FILL
        for (px in panels) {
            for (py in panels) {
                p.color = Color.argb(40, 220, 236, 248)
                c.drawRect((px + 3).toFloat(), (py + 3).toFloat(), (px + SIZE / 2 - 3).toFloat(), (py + 7).toFloat(), p)
                p.color = Color.rgb(78, 90, 104)
                val offs = 18f
                val maxO = SIZE / 2f - 18f
                c.drawCircle(px + offs, py + offs, 3f, p)
                c.drawCircle(px + maxO, py + offs, 3f, p)
                c.drawCircle(px + offs, py + maxO, 3f, p)
                c.drawCircle(px + maxO, py + maxO, 3f, p)
            }
        }
        addGrain(bmp, 8, 303)
        return bmp
    }

    private fun genSteelWall(): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        c.drawColor(Color.rgb(54, 62, 74))
        for (i in 0 until 8) {
            val x = i * (SIZE / 8)
            p.color = if (i % 2 == 0) Color.rgb(62, 71, 86) else Color.rgb(48, 56, 68)
            c.drawRect(x.toFloat(), 0f, (x + SIZE / 8 - 2).toFloat(), SIZE.toFloat(), p)
            p.color = Color.argb(45, 160, 190, 220)
            c.drawRect(x.toFloat(), 0f, (x + 2).toFloat(), SIZE.toFloat(), p)
        }
        p.color = Color.rgb(34, 40, 50)
        c.drawRect(0f, SIZE * 0.25f, SIZE.toFloat(), SIZE * 0.25f + 5f, p)
        c.drawRect(0f, SIZE * 0.75f, SIZE.toFloat(), SIZE * 0.75f + 5f, p)
        addGrain(bmp, 6, 404)
        return bmp
    }

    private fun genCrate(base: Int, frame: Int, stripe: Int): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        c.drawColor(base)
        for (i in 1 until 8) {
            val y = i * (SIZE / 8f)
            p.color = Color.argb(55, 0, 0, 0)
            c.drawRect(18f, y, SIZE - 18f, y + 6f, p)
            p.color = Color.argb(45, 255, 255, 255)
            c.drawRect(18f, y + 6f, SIZE - 18f, y + 10f, p)
        }
        p.color = stripe
        c.drawRect(22f, SIZE * 0.44f, SIZE - 22f, SIZE * 0.56f, p)
        p.color = frame
        c.drawRect(36f, SIZE * 0.47f, SIZE * 0.36f, SIZE * 0.53f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 26f
        p.color = frame
        c.drawRect(0f, 0f, SIZE.toFloat(), SIZE.toFloat(), p)
        p.style = Paint.Style.FILL
        p.color = Color.argb(120, 220, 230, 235)
        for (bx in listOf(14f, SIZE - 14f)) {
            for (by in listOf(14f, SIZE - 14f)) {
                c.drawCircle(bx, by, 4f, p)
            }
        }
        addGrain(bmp, 7, 505)
        return bmp
    }

    private fun genAsphalt(): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        c.drawColor(Color.rgb(38, 42, 52))
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.color = Color.rgb(58, 66, 82)
        c.drawRect(2f, 2f, SIZE - 2f, SIZE - 2f, p)
        p.color = Color.argb(60, 120, 145, 175)
        c.drawLine(0f, SIZE / 2f, SIZE.toFloat(), SIZE / 2f, p)
        c.drawLine(SIZE / 2f, 0f, SIZE / 2f, SIZE.toFloat(), p)
        addGrain(bmp, 12, 606)
        return bmp
    }

    private fun genGunmetal(): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        c.drawColor(Color.rgb(66, 72, 82))
        val rng = Random(707)
        for (y in 0 until SIZE) {
            val s = rng.nextInt(-10, 11)
            p.color = Color.rgb(clamp255(68 + s), clamp255(74 + s), clamp255(84 + s))
            c.drawLine(0f, y.toFloat(), SIZE.toFloat(), y.toFloat(), p)
        }
        p.color = Color.argb(35, 255, 255, 255)
        c.drawRect(0f, SIZE * 0.48f, SIZE.toFloat(), SIZE * 0.50f, p)
        return bmp
    }

    private fun genBotArmor(): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        c.drawColor(Color.rgb(218, 222, 228))
        p.style = Paint.Style.STROKE
        p.strokeWidth = 6f
        p.color = Color.rgb(112, 122, 134)
        c.drawRect(12f, 12f, SIZE - 12f, SIZE - 12f, p)
        c.drawLine(12f, SIZE / 2f, SIZE - 12f, SIZE / 2f, p)
        addGrain(bmp, 5, 808)
        return bmp
    }

    private fun genSolidWhite(): Bitmap {
        val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        return bmp
    }
}
