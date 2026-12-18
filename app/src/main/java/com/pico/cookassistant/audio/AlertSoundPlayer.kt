package com.pico.cookassistant.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import com.pico.spatial.audio.SpatialAudioTrackExtension
import com.pico.spatial.core.ecs.Entity
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin

/**
 * Synthesizes 44.1kHz 16-bit mono PCM chord chimes with smooth envelope fade-in/out and plays them via
 * PICO [SpatialAudioTrackExtension]:
 * - Full-Space MR pot beacon bound -> [SpatialAudioTrackExtension.SpatialAudioMode.OBJECT] attached to 3D [Entity] (听声辨锅)
 * - Shared Space window / unbound  -> [SpatialAudioTrackExtension.SpatialAudioMode.AMBIENT] attached to container [Context]
 */
class AlertSoundPlayer(context: Context) {
    companion object {
        const val SAMPLE_RATE = 44_100
    }

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioExecutor = Executors.newSingleThreadExecutor()
    private val boundBeaconEntities = ConcurrentHashMap<String, Entity>()

    private val initialCompletePcm: ShortArray by lazy {
        synthesizeSequence(
            notesHz = listOf(523.25 to 0.16, 659.25 to 0.16, 783.99 to 0.18, 1046.50 to 0.34),
            harmonicWeight = 0.28,
            amplitude = 0.72,
        )
    }

    private val urgentOvertimePcm: ShortArray by lazy {
        synthesizeSequence(
            notesHz = listOf(880.0 to 0.11, 1318.5 to 0.11, 880.0 to 0.11, 1318.5 to 0.18, 1760.0 to 0.22),
            harmonicWeight = 0.42,
            amplitude = 0.85,
        )
    }

    fun bindTimerBeaconEntity(timerId: String, entity: Entity) {
        boundBeaconEntities[timerId] = entity
    }

    fun unbindTimerBeaconEntity(timerId: String) {
        boundBeaconEntities.remove(timerId)
    }

    fun clearAllBeaconBindings() {
        boundBeaconEntities.clear()
    }

    fun playTimerChime(
        timerId: String?,
        isOvertimeRepeat: Boolean,
        containerContext: Context? = null,
    ) {
        val pcmSamples = if (isOvertimeRepeat) urgentOvertimePcm else initialCompletePcm
        val targetEntity = timerId?.let { boundBeaconEntities[it] }
        val hostContext = containerContext ?: appContext

        // SpatialAudioTrackExtension.attachToEntityWithBuilder and release() are @MainThread
        mainHandler.post {
            val byteSize = pcmSamples.size * 2
            val extension = SpatialAudioTrackExtension()
            val builder = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(byteSize)

            runCatching {
                if (targetEntity != null) {
                    extension.spatialAudioTrackExtensionConfig(
                        mode = SpatialAudioTrackExtension.SpatialAudioMode.OBJECT,
                        isAmbisonic = false,
                        builder = builder,
                    )
                    extension.attachToEntityWithBuilder(targetEntity, builder)
                } else {
                    extension.spatialAudioTrackExtensionConfig(
                        mode = SpatialAudioTrackExtension.SpatialAudioMode.AMBIENT,
                        isAmbisonic = false,
                        builder = builder,
                    )
                    extension.attachToContainerWithBuilder(hostContext, builder)
                }
            }

            val track = runCatching { builder.build() }.getOrNull() ?: run {
                runCatching { extension.release() }
                return@post
            }

            audioExecutor.execute {
                try {
                    track.write(pcmSamples, 0, pcmSamples.size)
                    track.play()
                    val durationMs = (pcmSamples.size * 1000L / SAMPLE_RATE) + 140L
                    Thread.sleep(durationMs)
                } catch (_: Throwable) {
                } finally {
                    mainHandler.post {
                        runCatching { extension.release() }
                        runCatching {
                            track.stop()
                            track.release()
                        }
                    }
                }
            }
        }
    }

    private fun synthesizeSequence(
        notesHz: List<Pair<Double, Double>>,
        harmonicWeight: Double,
        amplitude: Double,
    ): ShortArray {
        val totalSamples = notesHz.sumOf { (_, sec) -> (sec * SAMPLE_RATE).toInt() }
        val out = ShortArray(totalSamples)
        var cursor = 0
        for ((freq, durationSec) in notesHz) {
            val count = (durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
            val fadeSamples = (count * 0.16).toInt().coerceAtLeast(32)
            for (i in 0 until count) {
                val t = i.toDouble() / SAMPLE_RATE
                val fundamental = sin(2.0 * PI * freq * t)
                val secondHarmonic = sin(2.0 * PI * (freq * 2.0) * t) * harmonicWeight
                val fifthHarmony = sin(2.0 * PI * (freq * 1.498) * t) * 0.18
                val fadeIn = if (i < fadeSamples) i.toDouble() / fadeSamples else 1.0
                val fadeOut = if (i > count - fadeSamples) (count - i).toDouble() / fadeSamples else 1.0
                val envelope = (fadeIn * fadeOut).coerceIn(0.0, 1.0)
                val normalized = ((fundamental + secondHarmonic + fifthHarmony) / (1.18 + harmonicWeight)) *
                    amplitude * envelope
                out[cursor + i] = (normalized.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
            cursor += count
        }
        return out
    }
}
