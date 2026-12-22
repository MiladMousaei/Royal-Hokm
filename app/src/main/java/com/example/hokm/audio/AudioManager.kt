package com.example.hokm.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager as AndroidAudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Build
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Offline acoustic audio engine for HOKM ROYALE.
 * - Plays seamless looping royal Persian instrumental music ([R.raw.bg_music_persian_royal])
 *   with single-instance MediaPlayer management and proper Android Audio Focus handling.
 * - Synthesizes crisp natural velvet card snaps, dealing swishes, golden Hokm chimes,
 *   trump cut flourishes, and Kot fanfares via AudioTrack.
 */
class AudioManager(
    private val context: Context? = null
) {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val musicLock = Any()
    private var mediaPlayer: MediaPlayer? = null
    private var volumeFadeJob: Job? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus: Boolean = false
    private var pausedByTransientFocusLoss: Boolean = false
    private var isReleased: Boolean = false

    @Volatile
    private var isInGameMode: Boolean = false

    @Volatile
    private var isDuckedBySystem: Boolean = false

    @Volatile
    internal var currentMusicVolume: Float = NORMAL_MUSIC_VOLUME
        private set

    private val systemAudioManager: AndroidAudioManager? by lazy {
        context?.getSystemService(Context.AUDIO_SERVICE) as? AndroidAudioManager
    }

    private fun targetMusicVolume(): Float = when {
        isDuckedBySystem -> DUCKED_MUSIC_VOLUME
        isInGameMode -> IN_GAME_MUSIC_VOLUME
        else -> NORMAL_MUSIC_VOLUME
    }

    private val focusChangeListener = AndroidAudioManager.OnAudioFocusChangeListener { change ->
        synchronized(musicLock) {
            if (isReleased) return@synchronized
            when (change) {
                AndroidAudioManager.AUDIOFOCUS_GAIN -> {
                    hasAudioFocus = true
                    isDuckedBySystem = false
                    val target = targetMusicVolume()
                    applyMusicVolumeSmoothlyLocked(target)
                    if (pausedByTransientFocusLoss && musicEnabled && soundEnabled && appInForeground) {
                        pausedByTransientFocusLoss = false
                        runCatching {
                            if (mediaPlayer?.isPlaying == false) mediaPlayer?.start()
                        }
                    }
                }
                AndroidAudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    isDuckedBySystem = true
                    applyMusicVolumeLocked(DUCKED_MUSIC_VOLUME)
                }
                AndroidAudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    pausedByTransientFocusLoss = mediaPlayer?.isPlaying == true
                    runCatching {
                        if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause()
                    }
                }
                AndroidAudioManager.AUDIOFOCUS_LOSS -> {
                    hasAudioFocus = false
                    pausedByTransientFocusLoss = false
                    runCatching {
                        if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause()
                    }
                }
            }
        }
    }

    @Volatile
    var soundEnabled: Boolean = true
        set(value) {
            field = value
            if (!value) {
                pauseOrStopMusic(releasePlayer = false)
            } else if (musicEnabled && appInForeground) {
                startOrResumeMusic()
            }
        }

    @Volatile
    var trumpCutSoundEnabled: Boolean = true

    @Volatile
    var musicEnabled: Boolean = true
        set(value) {
            field = value
            if (!value) pauseOrStopMusic(releasePlayer = false) else if (soundEnabled && appInForeground) startOrResumeMusic()
        }

    @Volatile
    private var appInForeground: Boolean = true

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
    private val trumpCutBuffer by lazy { buildTrumpCutSound() }
    private val kotBuffer by lazy {
        // Dramatic royal 2-point fanfare
        buildArpeggioSound(doubleArrayOf(392.0, 493.88, 587.33, 783.99), 0.08, 0.65, 0.24)
    }
    private val hakemKotBuffer by lazy {
        // Majestic royal crown fanfare chord progression for 3-point Hakem Kot
        buildHakemKotSound()
    }
    private val clickBuffer by lazy { buildTapSound() }
    private val emojiSelectBuffer by lazy { buildEmojiPopSound() }

    /** Exposes whether the single music MediaPlayer instance is currently active/playing. */
    fun isMusicPlaying(): Boolean = synchronized(musicLock) {
        runCatching { mediaPlayer?.isPlaying == true }.getOrDefault(false)
    }

    /** Exposes whether a single music player instance is currently allocated (useful for lifecycle checks). */
    internal fun hasActiveMusicPlayerInstance(): Boolean = synchronized(musicLock) {
        mediaPlayer != null
    }

    fun playCardPlace() = playPcmIfEnabled(cardPlayBuffer)

    fun playCardDeal() = playPcmIfEnabled(cardDealBuffer)

    fun playHokmSelected() = playPcmIfEnabled(hokmSelectBuffer)

    fun playEmojiSelect() = playPcmIfEnabled(emojiSelectBuffer)

    fun playTrumpCut() {
        if (soundEnabled && trumpCutSoundEnabled) {
            scope.launch { playPcmDirect(trumpCutBuffer) }
        }
    }

    fun playKot() = playPcmIfEnabled(kotBuffer)

    fun playHakemKot() = playPcmIfEnabled(hakemKotBuffer)

    fun playTrickWin(isOurTeam: Boolean) {
        playPcmIfEnabled(if (isOurTeam) trickWinBuffer else trickLoseBuffer)
    }

    fun playRoundComplete(didWin: Boolean) {
        playPcmIfEnabled(if (didWin) roundWinBuffer else roundLoseBuffer)
    }

    fun playTap() = playPcmIfEnabled(clickBuffer)

    fun setInGameMode(inGame: Boolean) {
        synchronized(musicLock) {
            if (isInGameMode == inGame) return
            isInGameMode = inGame
            if (isReleased) return
            val target = targetMusicVolume()
            if (mediaPlayer != null && musicEnabled && soundEnabled && appInForeground) {
                applyMusicVolumeSmoothlyLocked(target)
            } else {
                volumeFadeJob?.cancel()
                volumeFadeJob = null
                currentMusicVolume = target
            }
        }
    }

    internal fun isInGameMusicMode(): Boolean = isInGameMode

    fun onForeground() {
        appInForeground = true
        if (musicEnabled && soundEnabled) startOrResumeMusic()
    }

    fun onBackground() {
        appInForeground = false
        pauseOrStopMusic(releasePlayer = false)
    }

    private fun musicAudioAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private fun requestMusicAudioFocus(): Boolean {
        val am = systemAudioManager ?: return false
        if (hasAudioFocus) return true
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = audioFocusRequest ?: AudioFocusRequest.Builder(AndroidAudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(musicAudioAttributes())
                .setWillPauseWhenDucked(false)
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
                .also { audioFocusRequest = it }
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                focusChangeListener,
                AndroidAudioManager.STREAM_MUSIC,
                AndroidAudioManager.AUDIOFOCUS_GAIN
            )
        }
        hasAudioFocus = result == AndroidAudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasAudioFocus
    }

    private fun abandonMusicAudioFocus() {
        val am = systemAudioManager ?: return
        if (!hasAudioFocus && audioFocusRequest == null) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(focusChangeListener)
            }
        }
        hasAudioFocus = false
    }

    private fun startOrResumeMusic() {
        val ctx = context?.applicationContext ?: return
        synchronized(musicLock) {
            if (isReleased || !musicEnabled || !soundEnabled || !appInForeground) return
            if (!requestMusicAudioFocus()) return
            pausedByTransientFocusLoss = false

            val existing = mediaPlayer
            if (existing != null) {
                val target = targetMusicVolume()
                runCatching {
                    applyMusicVolumeLocked(target)
                    if (!existing.isPlaying) existing.start()
                }.onFailure {
                    releasePlayerLocked()
                }
                if (mediaPlayer != null) return
            }

            // Create exactly one looping MediaPlayer instance backed by R.raw.bg_music_persian_royal
            runCatching {
                val target = targetMusicVolume()
                val player = MediaPlayer()
                val afd = ctx.resources.openRawResourceFd(R.raw.bg_music_persian_royal)
                afd.use {
                    player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
                player.setAudioAttributes(musicAudioAttributes())
                player.isLooping = true
                player.setVolume(target, target)
                currentMusicVolume = target
                player.setOnErrorListener { _, _, _ ->
                    synchronized(musicLock) {
                        releasePlayerLocked()
                    }
                    true
                }
                player.prepare()
                mediaPlayer = player
                if (musicEnabled && soundEnabled && appInForeground && !isReleased) {
                    player.start()
                }
            }.onFailure {
                releasePlayerLocked()
            }
        }
    }

    private fun pauseOrStopMusic(releasePlayer: Boolean) {
        synchronized(musicLock) {
            pausedByTransientFocusLoss = false
            if (releasePlayer) {
                releasePlayerLocked()
                abandonMusicAudioFocus()
            } else {
                runCatching {
                    if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause()
                }
                abandonMusicAudioFocus()
            }
        }
    }

    private fun applyMusicVolumeLocked(volume: Float) {
        volumeFadeJob?.cancel()
        volumeFadeJob = null
        val clamped = volume.coerceIn(0f, 1f)
        currentMusicVolume = clamped
        runCatching { mediaPlayer?.setVolume(clamped, clamped) }
    }

    private fun applyMusicVolumeSmoothlyLocked(target: Float) {
        volumeFadeJob?.cancel()
        val safeTarget = target.coerceIn(0f, 1f)
        val start = currentMusicVolume.coerceIn(0f, 1f)
        if (kotlin.math.abs(safeTarget - start) < 0.005f) {
            applyMusicVolumeLocked(safeTarget)
            return
        }
        val steps = FADE_STEPS
        val stepDelayMs = FADE_DURATION_MS / steps
        volumeFadeJob = scope.launch {
            for (i in 1..steps) {
                delay(stepDelayMs)
                val fraction = i.toFloat() / steps.toFloat()
                // Smooth cosine-like ease-in-out approximation (cubic smoothstep)
                val eased = fraction * fraction * (3f - 2f * fraction)
                val v = (start + (safeTarget - start) * eased).coerceIn(0f, 1f)
                synchronized(musicLock) {
                    if (isReleased || targetMusicVolume() != safeTarget) return@launch
                    currentMusicVolume = v
                    runCatching { mediaPlayer?.setVolume(v, v) }
                }
            }
        }
    }

    private fun releasePlayerLocked() {
        volumeFadeJob?.cancel()
        volumeFadeJob = null
        val player = mediaPlayer ?: return
        mediaPlayer = null
        runCatching {
            if (player.isPlaying) player.stop()
        }
        runCatching {
            player.reset()
            player.release()
        }
    }

    companion object {
        const val NORMAL_MUSIC_VOLUME = 0.36f
        const val IN_GAME_MUSIC_VOLUME = 0.23f // ~64% of menu volume (within requested 60-70%)
        const val DUCKED_MUSIC_VOLUME = 0.10f
        private const val FADE_DURATION_MS = 640L
        private const val FADE_STEPS = 16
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

    private fun buildEmojiPopSound(): ShortArray {
        val durationSec = 0.085
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val freq = 540.0 + (t * 6200.0).coerceAtMost(520.0)
            val env = (t / 0.008).coerceAtMost(1.0) * exp(-t * 36.0)
            val sample = (sin(2.0 * PI * freq * t) + 0.25 * sin(4.0 * PI * freq * t)) * env * 0.22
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

    /**
     * Crisp metallic golden slash + deep felt impact thump for authentic trump cut («بُریدم!»).
     */
    private fun buildTrumpCutSound(): ShortArray {
        val durationSec = 0.34
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        val rng = Random(99)
        var lastNoise = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            // Fast upward metallic sweep for the cut glint
            val slashFreq = 520.0 + (t * 2800.0).coerceAtMost(980.0)
            val slashEnv = exp(-t * 14.0)
            val slash = (sin(2.0 * PI * slashFreq * t) * 0.35 + sin(4.0 * PI * slashFreq * t) * 0.18) * slashEnv
            // Punchy low impact thud
            val thudFreq = (185.0 - t * 620.0).coerceAtLeast(52.0)
            val thudEnv = exp(-t * 24.0)
            val thud = sin(2.0 * PI * thudFreq * t) * thudEnv * 0.52
            // Filtered snap texture
            val n = rng.nextDouble(-1.0, 1.0)
            lastNoise = lastNoise * 0.4 + n * 0.6
            val snap = lastNoise * exp(-t * 36.0) * 0.25
            // Subtle golden chime tail
            val chime = (sin(2.0 * PI * 880.0 * t) + 0.5 * sin(2.0 * PI * 1318.5 * t)) * exp(-t * 7.2) * 0.14
            val sample = (slash + thud + snap + chime) * 0.72
            out[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    /**
     * Royal brass-like chord + shimmering crown arpeggio for 3-point Hakem Kot.
     */
    private fun buildHakemKotSound(): ShortArray {
        val durationSec = 1.05
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        val arp = doubleArrayOf(293.66, 369.99, 440.0, 587.33, 739.99, 880.0)
        val chord = doubleArrayOf(293.66, 440.0, 587.33)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            var sum = 0.0
            for ((idx, f) in arp.withIndex()) {
                val nt = t - idx * 0.075
                if (nt >= 0.0) {
                    val env = (nt / 0.015).coerceAtMost(1.0) * exp(-nt * 4.2)
                    sum += (sin(2.0 * PI * f * nt) + 0.28 * sin(4.0 * PI * f * nt)) * env * 0.26
                }
            }
            val chordT = t - 0.30
            if (chordT >= 0.0) {
                val env = (chordT / 0.03).coerceAtMost(1.0) * exp(-chordT * 2.5)
                for (cf in chord) {
                    sum += (sin(2.0 * PI * cf * chordT) + 0.18 * sin(4.0 * PI * cf * chordT)) * env * 0.14
                }
            }
            val sample = sum.coerceIn(-1.0, 1.0)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    fun release() {
        synchronized(musicLock) {
            isReleased = true
            pausedByTransientFocusLoss = false
            releasePlayerLocked()
            abandonMusicAudioFocus()
        }
        scope.cancel()
    }
}
