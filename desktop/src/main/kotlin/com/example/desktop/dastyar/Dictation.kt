package com.example.desktop.dastyar

import java.io.IOException
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.TargetDataLine

/**
 * Live dictation logic, independent of threads and devices so it can be tested: buffers 16 kHz
 * audio, finds speech by loudness, re-decodes the current utterance on each [tick] and passes
 * words to [output] once they are stable. An utterance ends after [ENDPOINT_SILENCE] seconds of
 * silence or [MAX_SEGMENT] seconds of audio.
 *
 * [feed] runs on the microphone thread and [tick]/[finish] on one worker thread.
 */
class DictationCore(
    private val options: Options,
    private val decode: (FloatArray) -> String,
    private val output: (String) -> Unit,
    private val onPartial: (String) -> Unit = {}
) {
    data class Options(
        val stability: Int = 2,
        val punctuation: Boolean = true,
        val persianDigits: Boolean = true,
        val incremental: Boolean = true
    )

    private val lock = Any()
    private var chunks = ArrayList<FloatArray>()
    private var length = 0
    private var speechSeen = false
    private var silentSamples = 0
    private var noise = 0.004f
    private var lastHyp = ""
    private val stabilizer = WordStabilizer(options.stability)
    private val emitter = TextEmitter(options.punctuation, options.persianDigits)

    /** Loudness (RMS) of the last chunk, for the level meter. */
    @Volatile var level = 0f
        private set

    /** Adds microphone audio. Returns true when the utterance just ended and a final [tick] is due. */
    fun feed(samples: FloatArray): Boolean = synchronized(lock) {
        val rms = rms(samples)
        level = rms
        val isSpeech = rms > maxOf(0.012f, noise * 3)
        if (!isSpeech) noise = noise * 0.95f + rms * 0.05f
        if (isSpeech) { speechSeen = true; silentSamples = 0 } else silentSamples += samples.size
        if (!speechSeen && length > SR / 2) {
            // Nobody is speaking: keep only a short pre-roll.
            chunks = ArrayList(chunks.takeLast(3))
            length = chunks.sumOf { it.size }
        }
        chunks.add(samples)
        length += samples.size
        val endpoint = speechSeen && silentSamples > SR * ENDPOINT_SILENCE
        endpoint || length > SR * MAX_SEGMENT
    }

    /** Decodes the current utterance; [final] ends it and types the rest of its words. */
    fun tick(final: Boolean) {
        val (samples, consumed) = synchronized(lock) {
            if (!speechSeen) {
                if (final) { chunks = ArrayList(); length = 0; silentSamples = 0 }
                return
            }
            buffer() to chunks.size
        }
        val hyp = VoiceText.normalize(decode(samples))
        if (hyp != lastHyp) { lastHyp = hyp; onPartial(hyp) }
        val words = if (final) {
            synchronized(lock) {
                // Audio that arrived while decoding starts the next utterance.
                chunks = ArrayList(chunks.drop(consumed))
                length = chunks.sumOf { it.size }
                speechSeen = false
                silentSamples = 0
            }
            lastHyp = ""
            stabilizer.finalize(hyp)
        } else if (options.incremental) {
            stabilizer.update(hyp)
        } else {
            emptyList()
        }
        val text = emitter.push(words)
        if (text.isNotEmpty()) output(text)
    }

    /** Stop: decodes what is left and types everything held back. */
    fun finish() {
        tick(true)
        val rest = emitter.flush()
        if (rest.isNotEmpty()) output(rest)
    }

    private fun buffer(): FloatArray {
        val out = FloatArray(length)
        var o = 0
        for (c in chunks) { c.copyInto(out, o); o += c.size }
        return out
    }

    companion object {
        const val SR = 16000
        const val ENDPOINT_SILENCE = 0.8
        const val MAX_SEGMENT = 20

        fun rms(samples: FloatArray): Float {
            var s = 0.0
            for (x in samples) s += x * x
            return Math.sqrt(s / maxOf(1, samples.size)).toFloat()
        }
    }
}

/**
 * Microphone capture with Java Sound: 16 kHz mono when the device offers it, otherwise its
 * own rate resampled to 16 kHz. [onChunk] gets about 100 ms of audio at a time on a
 * background thread.
 */
class Microphone(private val deviceName: String?, private val onChunk: (FloatArray) -> Unit) {
    @Volatile private var running = false
    private var line: TargetDataLine? = null
    private var thread: Thread? = null

    fun start() {
        val (l, rate) = open(deviceName)
        line = l
        running = true
        l.start()
        thread = Thread({
            val bytesPerChunk = (rate / 10).toInt() * 2
            val buf = ByteArray(bytesPerChunk)
            while (running) {
                val n = l.read(buf, 0, buf.size)
                if (n <= 0) continue
                val pcm = FloatArray(n / 2) { i -> ((buf[2 * i].toInt() and 0xFF) or (buf[2 * i + 1].toInt() shl 8)).toShort() / 32768f }
                runCatching { onChunk(if (rate == 16000f) pcm else resample(pcm, rate, 16000f)) }
            }
        }, "gmtask-mic").apply { isDaemon = true; start() }
    }

    fun stop() {
        running = false
        line?.let { runCatching { it.stop() }; runCatching { it.close() } }
        thread?.join(1000)
        line = null
        thread = null
    }

    companion object {
        private val RATES = listOf(16000f, 48000f, 44100f, 32000f, 22050f)

        private fun format(rate: Float) = AudioFormat(rate, 16, 1, true, false)

        /** Names of the capture devices (empty list when Java Sound finds none). */
        fun devices(): List<String> = runCatching {
            AudioSystem.getMixerInfo().filter { info ->
                val mixer = AudioSystem.getMixer(info)
                RATES.any { r -> runCatching { mixer.isLineSupported(DataLine.Info(TargetDataLine::class.java, format(r))) }.getOrDefault(false) }
            }.map { it.name }.distinct()
        }.getOrDefault(emptyList())

        private fun open(name: String?): Pair<TargetDataLine, Float> {
            val mixer = name?.takeIf { it.isNotBlank() }?.let { n -> AudioSystem.getMixerInfo().firstOrNull { it.name == n }?.let(AudioSystem::getMixer) }
            var last: Exception? = null
            for (rate in RATES) {
                try {
                    val info = DataLine.Info(TargetDataLine::class.java, format(rate))
                    val l = (if (mixer != null) mixer.getLine(info) else AudioSystem.getLine(info)) as TargetDataLine
                    l.open(format(rate), (rate / 5).toInt() * 2)
                    return l to rate
                } catch (e: Exception) {
                    last = e
                }
            }
            throw IOException("میکروفون در دسترس نیست: ${last?.message ?: "دستگاهی پیدا نشد"}")
        }

        /** Linear resampling (with a box filter when shrinking) — enough for speech recognition. */
        fun resample(input: FloatArray, from: Float, to: Float): FloatArray {
            if (input.isEmpty() || from == to) return input
            val ratio = from / to
            val n = (input.size / ratio).toInt()
            return FloatArray(n) { i ->
                val pos = i * ratio
                if (ratio > 1f) {
                    val a = pos.toInt()
                    val b = minOf(input.size, (pos + ratio).toInt().coerceAtLeast(a + 1))
                    var s = 0f
                    for (k in a until b) s += input[k]
                    s / (b - a)
                } else {
                    val a = pos.toInt().coerceAtMost(input.size - 1)
                    val b = minOf(input.size - 1, a + 1)
                    val t = pos - a
                    input[a] * (1 - t) + input[b] * t
                }
            }
        }
    }
}
