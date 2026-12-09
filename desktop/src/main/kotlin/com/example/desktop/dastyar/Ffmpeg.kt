package com.example.desktop.dastyar

import java.io.File
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.zip.ZipInputStream

/**
 * Finds, installs (Windows: a static build into the app's data folder) and runs FFmpeg, which
 * handles video/audio conversion and WebP images in «فایل‌باز» and «تصویرباز».
 */
class Ffmpeg(private val dataDir: File) {
    private val localDir get() = File(dataDir, "ffmpeg")
    private val exeName = if (isWindows) "ffmpeg.exe" else "ffmpeg"

    fun find(): File? {
        File(localDir, exeName).takeIf { it.isFile }?.let { return it }
        return System.getenv("PATH").orEmpty().split(File.pathSeparator).filter { it.isNotBlank() }
            .map { File(it, exeName) }.firstOrNull { it.isFile && it.canExecute() }
    }

    val isInstalled get() = find() != null

    /** Downloads FFmpeg (first source that works). [onProgress] gets 0..100, or -1 when the size is unknown. */
    fun install(onProgress: (Int) -> Unit = {}, cancelled: () -> Boolean = { false }): File {
        if (!isWindows) throw IOException("نصب خودکار FFmpeg فقط در ویندوز ممکن است؛ آن را با مدیر بسته سیستم نصب کنید")
        localDir.mkdirs()
        val client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20)).build()
        var last: Exception? = null
        for (url in DOWNLOADS) {
            try {
                val res = client.send(HttpRequest.newBuilder(URI(url)).GET().build(), HttpResponse.BodyHandlers.ofInputStream())
                if (res.statusCode() !in 200..299) { res.body().close(); throw IOException("HTTP ${res.statusCode()}") }
                val total = res.headers().firstValueAsLong("content-length").orElse(-1)
                val counting = CountingStream(res.body()) { done ->
                    if (cancelled()) throw IOException("لغو شد")
                    onProgress(if (total > 0) (done * 100 / total).toInt() else -1)
                }
                ZipInputStream(counting.buffered()).use { zip ->
                    while (true) {
                        val e = zip.nextEntry ?: break
                        val base = e.name.substringAfterLast('/').lowercase()
                        if (!e.isDirectory && (base == "ffmpeg.exe" || base == "ffprobe.exe")) {
                            File(localDir, base).outputStream().use { zip.copyTo(it) }
                        }
                    }
                }
                return find() ?: throw IOException("ffmpeg.exe در بسته پیدا نشد")
            } catch (e: Exception) {
                last = e
                if (cancelled()) break
            }
        }
        throw IOException("نصب FFmpeg ناموفق بود: ${last?.message}")
    }

    /**
     * Runs ffmpeg with [args] (after `-hide_banner -y`). Progress 0..99 comes from the `time=`
     * lines against the input's duration. [job] can cancel the process.
     */
    fun run(args: List<String>, job: Job? = null, onProgress: (Int) -> Unit = {}) {
        val bin = find() ?: throw IOException("موتور FFmpeg نصب نیست؛ از دکمه «نصب FFmpeg» استفاده کنید")
        val p = ProcessBuilder(listOf(bin.path, "-hide_banner", "-y") + args).redirectErrorStream(true).start()
        job?.process = p
        var duration: Double? = null
        val tail = ArrayDeque<String>()
        p.inputStream.bufferedReader().useLines { lines ->
            for (raw in lines) {
                // ffmpeg separates progress updates with \r.
                for (line in raw.split('\r')) {
                    if (tail.size >= 6) tail.removeFirst()
                    if (line.isNotBlank()) tail.addLast(line.trim())
                    if (duration == null) DURATION.find(line)?.let { duration = parseTime(it.groupValues[1]) }
                    val t = TIME.findAll(line).lastOrNull()?.let { parseTime(it.groupValues[1]) }
                    val d = duration
                    if (t != null && d != null && d > 0) onProgress(minOf(99, (t / d * 100).toInt()))
                }
            }
        }
        val code = p.waitFor()
        if (job?.cancelled == true) throw IOException("لغو شد")
        if (code != 0) throw IOException("FFmpeg خطا داد: " + tail.takeLast(2).joinToString(" "))
    }

    /** Audio of [file] (any format FFmpeg reads, video too) as 16 kHz mono samples for speech recognition. */
    fun decodePcm(file: File, job: Job? = null): FloatArray {
        val bin = find() ?: throw IOException("موتور FFmpeg نصب نیست؛ از دکمه «نصب FFmpeg» استفاده کنید")
        val p = ProcessBuilder(bin.path, "-hide_banner", "-nostdin", "-i", file.path, "-vn", "-ac", "1", "-ar", "16000", "-f", "f32le", "pipe:1").start()
        job?.process = p
        val err = StringBuilder()
        // stderr is drained on its own thread so a chatty ffmpeg never blocks on a full pipe.
        val errThread = Thread { p.errorStream.bufferedReader().forEachLine { synchronized(err) { err.append(it).append('\n'); if (err.length > 4000) err.delete(0, err.length - 2000) } } }
        errThread.isDaemon = true
        errThread.start()
        val bytes = p.inputStream.use { it.readBytes() }
        val code = p.waitFor()
        errThread.join(1000)
        if (job?.cancelled == true) throw IOException("لغو شد")
        if (code != 0) throw IOException("خواندن صدای فایل ناموفق بود: " + synchronized(err) { err.lines().filter { it.isNotBlank() }.takeLast(2).joinToString(" ") })
        val buf = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        return FloatArray(buf.remaining()).also { buf.get(it) }
    }

    /** Duration (s), overall bitrate (kb/s) and video size from `ffmpeg -i`. */
    fun probe(file: File): MediaInfo {
        val bin = find() ?: return MediaInfo()
        val p = ProcessBuilder(bin.path, "-hide_banner", "-i", file.path).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        p.waitFor()
        return parseProbe(out)
    }

    /** Lets the UI cancel a running conversion. */
    class Job {
        @Volatile var cancelled = false
        @Volatile var process: Process? = null
        fun cancel() { cancelled = true; process?.destroy() }
    }

    data class MediaInfo(val duration: Double? = null, val bitrate: Int? = null, val width: Int? = null, val height: Int? = null)

    companion object {
        val isWindows = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)
        private val DOWNLOADS = listOf(
            "https://www.gyan.dev/ffmpeg/builds/ffmpeg-release-essentials.zip",
            "https://github.com/BtbN/FFmpeg-Builds/releases/download/latest/ffmpeg-master-latest-win64-gpl.zip"
        )
        private val DURATION = Regex("""Duration: (\d+:\d+:\d+(?:\.\d+)?)""")
        private val TIME = Regex("""time=(\d+:\d+:\d+(?:\.\d+)?)""")

        fun parseTime(s: String): Double? {
            val m = Regex("""(\d+):(\d+):(\d+(?:\.\d+)?)""").find(s) ?: return null
            return m.groupValues[1].toInt() * 3600 + m.groupValues[2].toInt() * 60 + m.groupValues[3].toDouble()
        }

        fun parseProbe(out: String): MediaInfo {
            val d = DURATION.find(out)?.let { parseTime(it.groupValues[1]) }
            val br = Regex("""bitrate: (\d+) kb/s""").find(out)?.groupValues?.get(1)?.toInt()
            val v = Regex("""Video: .*?, (\d{2,5})x(\d{2,5})""").find(out)
            return MediaInfo(d, br, v?.groupValues?.get(1)?.toInt(), v?.groupValues?.get(2)?.toInt())
        }

        /** ffmpeg arguments for one «فایل‌باز» media preset (input and output added by the caller). */
        val PRESETS: Map<String, MediaPreset> = linkedMapOf(
            "mp3" to MediaPreset("MP3", "mp3", "", false, listOf("-vn", "-c:a", "libmp3lame", "-q:a", "2")),
            "mp3hq" to MediaPreset("MP3 باکیفیت (۳۲۰)", "mp3", "hq", false, listOf("-vn", "-c:a", "libmp3lame", "-b:a", "320k")),
            "wav" to MediaPreset("WAV", "wav", "", false, listOf("-vn", "-c:a", "pcm_s16le")),
            "m4a" to MediaPreset("M4A", "m4a", "", false, listOf("-vn", "-c:a", "aac", "-b:a", "192k")),
            "flac" to MediaPreset("FLAC", "flac", "", false, listOf("-vn", "-c:a", "flac")),
            "webm" to MediaPreset("WebM", "webm", "", true, listOf("-c:v", "libvpx-vp9", "-crf", "33", "-b:v", "0", "-row-mt", "1", "-c:a", "libopus", "-b:a", "96k")),
            "gif" to MediaPreset("GIF", "gif", "", true, listOf("-filter_complex", "[0:v]fps=12,scale=480:-2:flags=lanczos,split[a][b];[a]palettegen=max_colors=128[p];[b][p]paletteuse=dither=bayer", "-an"))
        )

        /**
         * H.264/AAC MP4. [quality] 0..100 maps to CRF 35..18; a [reduction] percent instead targets
         * that much less bitrate; [maxHeight] scales down taller videos.
         */
        fun compressArgs(input: File, output: File, info: MediaInfo, quality: Int, reduction: Int, maxHeight: Int): List<String> {
            val args = mutableListOf("-i", input.path, "-map", "0:v:0", "-map", "0:a:0?", "-c:v", "libx264", "-preset", "medium", "-pix_fmt", "yuv420p")
            if (maxHeight > 0 && (info.height ?: 0) > maxHeight) args += listOf("-vf", "scale=-2:$maxHeight")
            val br = info.bitrate
            if (reduction > 0 && br != null) {
                val target = maxOf(150, Math.round(br * (1 - reduction / 100.0)).toInt() - 128)
                args += listOf("-b:v", "${target}k", "-maxrate", "${Math.round(target * 1.5)}k", "-bufsize", "${target * 2}k")
            } else {
                args += listOf("-crf", Math.round(35 - quality.coerceIn(0, 100) / 100.0 * 17).toString())
            }
            args += listOf("-c:a", "aac", "-b:a", "128k", "-movflags", "+faststart", output.path)
            return args
        }
    }
}

data class MediaPreset(val title: String, val ext: String, val suffix: String, val videoOnly: Boolean, val args: List<String>)

private class CountingStream(private val inner: java.io.InputStream, private val onCount: (Long) -> Unit) : java.io.FilterInputStream(inner) {
    private var done = 0L
    private var lastReport = 0L
    private fun count(n: Int) {
        if (n <= 0) return
        done += n
        val now = System.currentTimeMillis()
        if (now - lastReport > 250) { lastReport = now; onCount(done) }
    }
    override fun read(): Int = super.read().also { if (it >= 0) count(1) }
    override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { count(it) }
}
