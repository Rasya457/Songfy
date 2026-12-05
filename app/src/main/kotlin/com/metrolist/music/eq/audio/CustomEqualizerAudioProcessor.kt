package com.metrolist.music.eq.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.metrolist.music.eq.data.ParametricEQ
import com.metrolist.music.eq.data.ParametricEQBand
import timber.log.Timber
import java.nio.ByteBuffer
import kotlin.math.pow

/**
 * Applies AutoEQ / 10-Band parametric profiles with lock-free biquad filters.
 */
@UnstableApi
class CustomEqualizerAudioProcessor : BaseAudioProcessor() {

    private class ActiveConfig(
        val filters: Array<BiquadFilter>,
        val preampGain: Double,
    )

    @Volatile
    private var sampleRate = 0

    @Volatile
    private var channelCount = 0

    @Volatile
    private var activeConfig: ActiveConfig? = null

    @Volatile
    private var pendingProfile: ParametricEQ? = null

    @Synchronized
    fun applyProfile(parametricEQ: ParametricEQ) {
        val sr = sampleRate
        if (sr == 0) {
            Timber.tag(TAG)
                .d("Audio processor not configured yet. Storing profile as pending with ${parametricEQ.bands.size} bands")
            pendingProfile = parametricEQ
            return
        }

        val preamp = 10.0.pow(parametricEQ.preamp / 20.0)
        val builtFilters = buildFilters(sr, parametricEQ.bands)
        // Publish atomically via @Volatile so the audio thread picks it up on the very next buffer
        activeConfig = ActiveConfig(filters = builtFilters, preampGain = preamp)
        pendingProfile = null

        Timber.tag(TAG)
            .d("Applied EQ profile with ${builtFilters.size} bands and ${parametricEQ.preamp} dB preamp")
    }

    @Synchronized
    fun disable() {
        activeConfig = null
        pendingProfile = null
        Timber.tag(TAG).d("Equalizer disabled")
    }

    fun isEnabled(): Boolean = activeConfig != null || pendingProfile != null

    private fun buildFilters(sr: Int, bands: List<ParametricEQBand>): Array<BiquadFilter> {
        return bands
            .filter { it.enabled && it.frequency < sr / 2.0 && kotlin.math.abs(it.gain) > 0.01 }
            .map { band ->
                BiquadFilter(
                    sampleRate = sr,
                    frequency = band.frequency,
                    gain = band.gain,
                    q = band.q,
                    filterType = band.filterType,
                )
            }
            .toTypedArray()
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val isSupportedEncoding =
            inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
                inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        if (!isSupportedEncoding || inputAudioFormat.channelCount > 2) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }

        val sr = inputAudioFormat.sampleRate
        sampleRate = sr
        channelCount = inputAudioFormat.channelCount
        encoding = inputAudioFormat.encoding
        Timber.tag(TAG).d(
            "Configured: sampleRate=$sr, channels=$channelCount, encoding=$encoding",
        )

        pendingProfile?.let { profile ->
            val preamp = 10.0.pow(profile.preamp / 20.0)
            val builtFilters = buildFilters(sr, profile.bands)
            activeConfig = ActiveConfig(filters = builtFilters, preampGain = preamp)
            pendingProfile = null
            Timber.tag(TAG)
                .d("Applied pending profile with ${builtFilters.size} bands and ${profile.preamp} dB preamp")
        }

        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return

        val output = replaceOutputBuffer(inputBuffer.remaining())
        val config = activeConfig
        if (config == null || (config.filters.isEmpty() && kotlin.math.abs(config.preampGain - 1.0) < 1e-4)) {
            output.put(inputBuffer)
        } else {
            processAudioBuffer(inputBuffer, output, config)
        }
        output.flip()
    }

    private var encoding: Int = C.ENCODING_PCM_16BIT

    private fun processAudioBuffer(
        input: ByteBuffer,
        output: ByteBuffer,
        config: ActiveConfig,
    ) {
        val filters = config.filters
        val preampGain = config.preampGain
        val filterCount = filters.size
        val ch = channelCount

        if (encoding == C.ENCODING_PCM_FLOAT) {
            val frameCount = input.remaining() / (4 * ch)
            if (ch == 1) {
                for (n in 0 until frameCount) {
                    var sample = input.getFloat().toDouble()
                    for (i in 0 until filterCount) {
                        sample = filters[i].processLeft(sample)
                    }
                    output.putFloat((sample * preampGain).coerceIn(-1.0, 1.0).toFloat())
                }
            } else {
                for (n in 0 until frameCount) {
                    var left = input.getFloat().toDouble()
                    var right = input.getFloat().toDouble()
                    for (i in 0 until filterCount) {
                        val f = filters[i]
                        left = f.processLeft(left)
                        right = f.processRight(right)
                    }
                    output.putFloat((left * preampGain).coerceIn(-1.0, 1.0).toFloat())
                    output.putFloat((right * preampGain).coerceIn(-1.0, 1.0).toFloat())
                }
            }
            return
        }

        val frameCount = input.remaining() / (2 * ch)

        if (ch == 1) {
            for (n in 0 until frameCount) {
                var sample = input.getShort().toDouble() / 32768.0
                for (i in 0 until filterCount) {
                    sample = filters[i].processLeft(sample)
                }
                val scaled = (sample * preampGain * 32768.0).coerceIn(-32768.0, 32767.0)
                output.putShort(scaled.toInt().toShort())
            }
        } else {
            for (n in 0 until frameCount) {
                var left = input.getShort().toDouble() / 32768.0
                var right = input.getShort().toDouble() / 32768.0
                for (i in 0 until filterCount) {
                    val f = filters[i]
                    left = f.processLeft(left)
                    right = f.processRight(right)
                }
                output.putShort((left * preampGain * 32768.0).coerceIn(-32768.0, 32767.0).toInt().toShort())
                output.putShort((right * preampGain * 32768.0).coerceIn(-32768.0, 32767.0).toInt().toShort())
            }
        }
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        activeConfig?.filters?.forEach { it.reset() }
    }

    override fun onReset() {
        sampleRate = 0
        channelCount = 0
        activeConfig?.filters?.forEach { it.reset() }
    }

    private companion object {
        const val TAG = "CustomEqualizerAudioProcessor"
    }
}
