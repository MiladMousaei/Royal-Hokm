package com.example.hokm.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Fully offline procedural acoustic audio engine.
 * Synthesizes natural velvet card snaps, dealing swishes, golden Hokm chimes,
 * trick-win flourishes, and gentle Persian-scale ambient background music via AudioTrack.
 */
class AudioManager {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var musicEnabled: Boolean = true
        set(value) {
            field = value
            if (!value) stopMusicLoop() else if (appInForeground) startMusicLoop()
        }

    @Volatile
    private var appInForeground: Boolean = true

    private var musicJob: Job? = null

    private val cardPlayBuffer by lazy { buildCardPlaceSound() }
    private val cardDealBuffer by lazy { buildCardDealSound() }
    private val hokmSelectBuffer by lazy { buildChordSound(doubleArrayOf(293.66, 369.99, 440.0, 587.33), 0.55, 0.20) }
    private val trickWinBuffer by lazy { buildArpeggioSound(doubleArrayOf(392.0, 493.88, 587.33), 0.07, 0.28, 0.16) }
    private val trickLoseBuffer by lazy { buildArpeggioSound(doubleArrayOf(311.13, 261.63), 0.08, 0.22, 0.10) }
    private val roundWinBuffer by lazy {
        // Warm Persian-inspired harmonic cadence (D - F# - A - Bb - D)
        buildArpeggioSound(doubleArrayOf(293.66, 369.99, 440.0, 466.16, 587.33), 0.09, 0.52, 0.20)
    }
    private val roundLoseBuffer by lazy {
        buildArpeggioSound(doubleArrayOf(329.63, 293.66, 233.08, 220.0), 0.11, 0.45, 0.16)
    }
    private val clickBuffer by lazy { buildTapSound() }

    fun playCardPlace() = playPcmIfEnabled(cardPlayBuffer)

    fun playCardDeal() = playPcmIfEnabled(cardDealBuffer)

    fun playHokmSelected() = playPcmIfEnabled(hokmSelectBuffer)

    fun playTrickWin(isOurTeam: Boolean) {
        playPcmIfEnabled(if (isOurTeam) trickWinBuffer else trickLoseBuffer)
    }

    fun playRoundComplete(didWin: Boolean) {
        playPcmIfEnabled(if (didWin) roundWinBuffer else roundLoseBuffer)
    }

    fun playTap() = playPcmIfEnabled(clickBuffer)

    fun onForeground() {
        appInForeground = true
        if (musicEnabled) startMusicLoop()
    }

    fun onBackground() {
        appInForeground = false
        stopMusicLoop()
    }

    private fun startMusicLoop() {
        if (musicJob?.isActive == true) return
        musicJob = scope.launch {
            // Subtle calm ambient motif in D Hijaz / Isfahan mood
            val notes = doubleArrayOf(
                146.83, 220.0, 293.66, 233.08, 220.0,
                196.0, 233.08, 293.66, 349.23, 293.66,
                220.0, 185.0, 146.83, 220.0, 293.66, 220.0
            )
            var index = 0
            while (isActive && musicEnabled && appInForeground) {
                val freq = notes[index % notes.size]
                val buffer = buildPluckAmbientNote(freq, 1.55, 0.036)
                playPcmDirect(buffer)
                index++
                delay(1850L)
            }
        }
    }

    private fun stopMusicLoop() {
        musicJob?.cancel()
        musicJob = null
    }

    private fun playPcmIfEnabled(samples: ShortArray) {
        if (!soundEnabled) return
        scope.launch { playPcmDirect(samples) }
    }

    private fun playPcmDirect(samples: ShortArray) {
        runCatching {
            val byteSize = samples.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(byteSize)
                .build()

            track.write(samples, 0, samples.size)
            track.play()
            val durationMs = (samples.size * 1000L) / sampleRate + 60L
            Thread.sleep(durationMs)
            track.stop()
            track.release()
        }
    }

    private fun buildCardPlaceSound(): ShortArray {
        val durationSec = 0.095
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        val rng = Random(42)
        var lastNoise = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 48.0)
            val thud = sin(2.0 * PI * (155.0 - t * 650.0).coerceAtLeast(60.0) * t) * 0.42
            val raw = rng.nextDouble(-1.0, 1.0)
            lastNoise = lastNoise * 0.55 + raw * 0.45
            val sample = (thud + lastNoise * 0.36) * env * 0.55
            out[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun buildCardDealSound(): ShortArray {
        val durationSec = 0.065
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        val rng = Random(7)
        var prev = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = sin(PI * (i.toDouble() / count)).let { it * it }
            val n = rng.nextDouble(-1.0, 1.0)
            prev = prev * 0.3 + n * 0.7
            val sample = prev * env * 0.22
            out[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun buildTapSound(): ShortArray {
        val durationSec = 0.035
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 110.0)
            val sample = sin(2.0 * PI * 720.0 * t) * env * 0.16
            out[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun buildChordSound(freqs: DoubleArray, durationSec: Double, volume: Double): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val attack = (t / 0.025).coerceAtMost(1.0)
            val env = attack * exp(-t * 4.8)
            var sum = 0.0
            for (f in freqs) {
                sum += sin(2.0 * PI * f * t) + 0.25 * sin(4.0 * PI * f * t)
            }
            val sample = (sum / freqs.size) * env * volume
            out[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun buildArpeggioSound(
        freqs: DoubleArray,
        stepSec: Double,
        noteDecaySec: Double,
        volume: Double
    ): ShortArray {
        val totalSec = stepSec * (freqs.size - 1) + noteDecaySec
        val count = (sampleRate * totalSec).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            var sum = 0.0
            for ((idx, f) in freqs.withIndex()) {
                val nt = t - idx * stepSec
                if (nt >= 0.0) {
                    val attack = (nt / 0.015).coerceAtMost(1.0)
                    val env = attack * exp(-nt * (3.6 / noteDecaySec))
                    sum += (sin(2.0 * PI * f * nt) + 0.22 * sin(4.0 * PI * f * nt)) * env
                }
            }
            val sample = (sum / 1.8) * volume
            out[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun buildPluckAmbientNote(freq: Double, durationSec: Double, volume: Double): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val attack = (t / 0.05).coerceAtMost(1.0)
            val env = attack * exp(-t * 2.1)
            val fundamental = sin(2.0 * PI * freq * t)
            val overtone = 0.28 * sin(4.0 * PI * freq * t) * exp(-t * 4.5)
            val fifth = 0.14 * sin(2.0 * PI * (freq * 1.5) * t) * exp(-t * 3.0)
            val sample = (fundamental + overtone + fifth) * env * volume
            out[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    fun release() {
        stopMusicLoop()
        scope.cancel()
    }
}
