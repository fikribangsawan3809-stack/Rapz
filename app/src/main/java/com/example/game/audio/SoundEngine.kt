package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.sim.WeaponType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Low-latency synthesized tactical FPS sound engine using PCM AudioTrack clips.
 * Zero external audio assets required; all gunshots, headshots, reloads, and cues play instantaneously.
 */
class SoundEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var enabled: Boolean = true

    private val rifleClip = synthShot(durationMs = 135, pitchStart = 210.0, pitchEnd = 52.0, noiseMix = 0.78f, volume = 0.65f, decay = 24.0)
    private val smgClip = synthShot(durationMs = 82, pitchStart = 320.0, pitchEnd = 90.0, noiseMix = 0.72f, volume = 0.48f, decay = 36.0)
    private val sniperClip = synthShot(durationMs = 340, pitchStart = 160.0, pitchEnd = 36.0, noiseMix = 0.85f, volume = 0.85f, decay = 9.5)
    private val enemyShotClip = synthShot(durationMs = 95, pitchStart = 260.0, pitchEnd = 70.0, noiseMix = 0.68f, volume = 0.24f, decay = 30.0)
    private val hitMarkerClip = synthTick(freq = 1480.0, durationMs = 36, volume = 0.35f)
    private val headshotClip = synthHeadshotDing()
    private val killClip = synthKillConfirm()
    private val reloadClip = synthReload()
    private val hurtClip = synthShot(durationMs = 110, pitchStart = 120.0, pitchEnd = 42.0, noiseMix = 0.45f, volume = 0.42f, decay = 22.0)
    private val waveClip = synthWaveHorn()

    fun playWeaponShot(weapon: WeaponType) {
        if (!enabled) return
        val clip = when (weapon) {
            WeaponType.VANDAL -> rifleClip
            WeaponType.SPECTRE -> smgClip
            WeaponType.OPERATOR -> sniperClip
        }
        playPcm(clip)
    }

    fun playEnemyShot() {
        if (!enabled) return
        playPcm(enemyShotClip)
    }

    fun playHitMarker() {
        if (!enabled) return
        playPcm(hitMarkerClip)
    }

    fun playHeadshot() {
        if (!enabled) return
        playPcm(headshotClip)
    }

    fun playKill() {
        if (!enabled) return
        playPcm(killClip)
    }

    fun playReload() {
        if (!enabled) return
        playPcm(reloadClip)
    }

    fun playHurt() {
        if (!enabled) return
        playPcm(hurtClip)
    }

    fun playWaveStart() {
        if (!enabled) return
        playPcm(waveClip)
    }

    private fun playPcm(data: ShortArray) {
        scope.launch {
            runCatching {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(data.size * 2)
                    .build()
                track.write(data, 0, data.size)
                track.play()
                val sleepMs = (data.size * 1000L / sampleRate) + 40L
                Thread.sleep(sleepMs)
                track.stop()
                track.release()
            }
        }
    }

    private fun synthShot(
        durationMs: Int,
        pitchStart: Double,
        pitchEnd: Double,
        noiseMix: Float,
        volume: Float,
        decay: Double,
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        val rng = Random(pitchStart.toInt())
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val frac = i.toDouble() / count
            val freq = pitchStart + (pitchEnd - pitchStart) * frac
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * decay)
            val body = sin(phase) * (1f - noiseMix)
            val crack = (rng.nextFloat() * 2f - 1f) * noiseMix * exp(-t * decay * 0.72)
            val sample = (body * env + crack) * volume
            out[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthTick(freq: Double, durationMs: Int, volume: Float): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 95.0)
            val s = sin(2.0 * PI * freq * t) * env * volume
            out[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthHeadshotDing(): ShortArray {
        val count = (sampleRate * 180) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 20.0)
            val s = (sin(2.0 * PI * 1860.0 * t) * 0.55 + sin(2.0 * PI * 2790.0 * t) * 0.35 + sin(2.0 * PI * 930.0 * t) * 0.25) * env * 0.52
            out[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthKillConfirm(): ShortArray {
        val count = (sampleRate * 220) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 14.0)
            val s = (sin(2.0 * PI * 520.0 * t) * 0.5 + sin(2.0 * PI * 1040.0 * t) * 0.35 + sin(2.0 * PI * 180.0 * t) * 0.35) * env * 0.45
            out[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthReload(): ShortArray {
        val count = (sampleRate * 260) / 1000
        val out = ShortArray(count)
        val rng = Random(9)
        for (i in 0 until count) {
            val ms = (i * 1000) / sampleRate
            val s = when {
                ms in 10..42 -> (sin(2.0 * PI * 680.0 * i / sampleRate) * 0.3 + (rng.nextFloat() * 2f - 1f) * 0.25)
                ms in 175..215 -> (sin(2.0 * PI * 980.0 * i / sampleRate) * 0.35 + (rng.nextFloat() * 2f - 1f) * 0.3)
                else -> 0.0
            }
            out[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE * 0.65).toInt().toShort()
        }
        return out
    }

    private fun synthWaveHorn(): ShortArray {
        val count = (sampleRate * 420) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val attack = (t / 0.04).coerceAtMost(1.0)
            val release = ((0.42 - t) / 0.16).coerceIn(0.0, 1.0)
            val s = (sin(2.0 * PI * 220.0 * t) * 0.45 + sin(2.0 * PI * 330.0 * t) * 0.32 + sin(2.0 * PI * 440.0 * t) * 0.2) * attack * release * 0.36
            out[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
