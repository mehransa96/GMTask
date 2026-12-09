package com.example.desktop.dastyar

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.LibraryUtils
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineNemoEncDecCtcModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import java.io.File
import java.io.IOException

/**
 * The offline recogniser (sherpa-onnx, NeMo CTC «شنوا» models, 16 kHz mono). Loading takes a
 * moment, so one instance is kept and reused while the model folder and thread count stay the
 * same. Decoding is serialised: the native recogniser is not used from two threads at once.
 */
class SpeechRecognizer {
    private var rec: OfflineRecognizer? = null
    private var dir: File? = null
    private var threads = 0

    @Synchronized
    fun ensure(modelDir: File?, numThreads: Int) {
        if (modelDir == null) throw IOException("هنوز مدل تشخیص گفتار نصب نشده است؛ از زبانه «تایپ با گفتار» یک مدل دانلود کنید")
        if (rec != null && dir == modelDir && threads == numThreads) return
        release()
        runCatching { LibraryUtils.disableDebug() }
        val config = OfflineRecognizerConfig.builder()
            .setFeatureConfig(FeatureConfig.builder().setSampleRate(SAMPLE_RATE).setFeatureDim(80).build())
            .setOfflineModelConfig(
                OfflineModelConfig.builder()
                    .setNemo(OfflineNemoEncDecCtcModelConfig.builder().setModel(File(modelDir, "model.onnx").path).build())
                    .setTokens(File(modelDir, "tokens.txt").path)
                    .setNumThreads(numThreads.coerceIn(1, 16))
                    .setDebug(false)
                    .setProvider("cpu")
                    .build()
            )
            .setDecodingMethod("greedy_search")
            .build()
        rec = try {
            OfflineRecognizer(config)
        } catch (e: Throwable) {
            throw IOException("بارگذاری موتور تشخیص گفتار ناموفق بود: ${e.message ?: e.javaClass.simpleName}", e)
        }
        dir = modelDir
        threads = numThreads
    }

    val isReady: Boolean @Synchronized get() = rec != null

    /** Text of 16 kHz mono [samples] (−1..1); empty for no audio. */
    @Synchronized
    fun decode(samples: FloatArray): String {
        val r = rec ?: throw IllegalStateException("موتور تشخیص گفتار آماده نیست")
        if (samples.isEmpty()) return ""
        val stream = r.createStream()
        try {
            stream.acceptWaveform(samples, SAMPLE_RATE)
            r.decode(stream)
            return r.getResult(stream).text.orEmpty().trim()
        } finally {
            stream.release()
        }
    }

    @Synchronized
    fun release() {
        rec?.release()
        rec = null
        dir = null
        threads = 0
    }

    companion object {
        const val SAMPLE_RATE = 16000
    }
}

/** Long audio to text with timestamps: energy-based segmentation, SRT and timed text. */
object Transcripts {
    data class Segment(val start: Int, val end: Int)
    data class Item(val start: Double, val end: Double, val text: String)

    /**
     * Splits 16 kHz mono audio into speech segments by short-time energy. Pauses of
     * [minSilenceMs] end a segment; one longer than [maxSegSec] is cut at its quietest frame.
     */
    fun segment(samples: FloatArray, sr: Int = 16000, frameMs: Int = 30, minSilenceMs: Int = 450, maxSegSec: Int = 25, minSegSec: Int = 1): List<Segment> {
        val frame = Math.round(sr * frameMs / 1000.0).toInt()
        val nFrames = samples.size / frame
        if (nFrames == 0) return if (samples.isNotEmpty()) listOf(Segment(0, samples.size)) else emptyList()
        val energy = FloatArray(nFrames) { f ->
            var s = 0.0
            for (i in f * frame until (f + 1) * frame) s += samples[i] * samples[i]
            Math.sqrt(s / frame).toFloat()
        }
        val sorted = energy.sortedArray()
        val noise = sorted[(sorted.size * 0.1).toInt()]
        val peak = sorted[minOf(sorted.size - 1, (sorted.size * 0.95).toInt())]
        val thr = maxOf(0.006f, noise + (peak - noise) * 0.12f)
        val voiced = BooleanArray(nFrames) { energy[it] > thr }
        val minSil = Math.ceil(minSilenceMs / frameMs.toDouble()).toInt()
        val maxLen = maxSegSec * 1000 / frameMs
        val minLen = minSegSec * 1000 / frameMs

        val segs = ArrayList<Segment>()
        var f = 0
        while (f < nFrames) {
            while (f < nFrames && !voiced[f]) f++
            if (f >= nFrames) break
            var start = maxOf(0, f - 5)
            var silence = 0
            var end = f
            while (f < nFrames) {
                if (voiced[f]) { silence = 0; end = f } else silence++
                if (silence >= minSil) break
                if (f - start >= maxLen) {
                    var cut = f
                    var best = Float.MAX_VALUE
                    for (k in maxOf(start + minLen, f - maxLen / 3)..f) if (energy[k] < best) { best = energy[k]; cut = k }
                    segs += Segment(start * frame, cut * frame)
                    start = cut; end = cut
                }
                f++
            }
            segs += Segment(start * frame, minOf(samples.size, (end + 6) * frame))
        }
        return segs.filter { it.end - it.start > frame * 3 }
    }

    /** 3725.5 s → "01:02:05,500". */
    fun srtTime(sec: Double): String {
        val ms = Math.round(sec * 1000)
        return String.format(java.util.Locale.US, "%02d:%02d:%02d,%03d", ms / 3_600_000, ms % 3_600_000 / 60_000, ms % 60_000 / 1000, ms % 1000)
    }

    fun srt(items: List<Item>): String =
        items.mapIndexed { i, it -> "${i + 1}\n${srtTime(it.start)} --> ${srtTime(it.end)}\n${it.text}\n" }.joinToString("\n")

    fun timedText(items: List<Item>): String = items.joinToString("\n") { "[${srtTime(it.start).take(8)}] ${it.text}" }

    /** Decodes each segment of [samples] with [decode]; [onProgress] gets 0..100. */
    fun transcribe(
        samples: FloatArray,
        decode: (FloatArray) -> String,
        postProcess: (String) -> String = { it },
        cancelled: () -> Boolean = { false },
        onProgress: (Int) -> Unit = {}
    ): List<Item> {
        val segs = segment(samples)
        val items = ArrayList<Item>()
        segs.forEachIndexed { i, s ->
            if (cancelled()) throw IOException("لغو شد")
            val text = postProcess(decode(samples.copyOfRange(s.start, s.end)))
            if (text.isNotBlank()) items += Item(s.start / 16000.0, s.end / 16000.0, text)
            onProgress((i + 1) * 100 / segs.size)
        }
        return items
    }

    /** Cleans a decoded segment for a transcript: Persian letters and spoken numbers as digits. */
    fun clean(text: String, persianDigits: Boolean): String {
        val e = TextEmitter(punctuation = false, persianDigits = persianDigits)
        return (e.push(VoiceText.words(VoiceText.normalize(text))) + e.flush()).trim()
    }
}
