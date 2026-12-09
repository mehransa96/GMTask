package com.example.desktop.dastyar

import java.io.File
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.MessageDigest
import java.time.Duration

/** One offline Persian speech model («شنوا»: NeMo CTC for sherpa-onnx, Apache-2.0). */
data class SpeechModel(
    val id: String,
    val repo: String,
    val name: String,
    val mode: String,
    val bytes: Long,
    val sha256: String,
    val wer: String,
    val description: String
) {
    val sizeLabel: String get() = VoiceText.toPersianDigits(String.format(java.util.Locale.US, "%.1f", bytes / 1_000_000.0)).replace('.', '٫') + " مگابایت"
}

/**
 * Downloads, checks and finds the speech models under `<data>/models/<id>`. A model counts as
 * installed once `model.onnx` has the expected size and SHA-256 and the `.installed` marker is
 * written; a folder the user chose ([customDir]) only needs `model.onnx` and `tokens.txt`.
 */
class SpeechModels(dataDir: File) {
    val root = File(dataDir, "models")

    fun dir(model: SpeechModel) = File(root, model.id)

    fun isInstalled(model: SpeechModel) = File(dir(model), MARKER).isFile && isModelDir(dir(model))

    /** The folder to load: the user's own folder if valid, else [modelId] if installed. */
    fun activeDir(modelId: String, customDir: String?): File? {
        customDir?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf(::isModelDir)?.let { return it }
        val m = CATALOG.firstOrNull { it.id == modelId } ?: return null
        return dir(m).takeIf { isInstalled(m) }
    }

    fun remove(model: SpeechModel) { dir(model).deleteRecursively() }

    /**
     * Downloads [model] from the first source that works. [onProgress] gets (file, percent);
     * [cancelled] stops the download. Partial files are resumed by size only for model.onnx
     * when complete; anything else is fetched again.
     */
    fun install(model: SpeechModel, onProgress: (String, Int) -> Unit = { _, _ -> }, cancelled: () -> Boolean = { false }) {
        val dir = dir(model).also { it.mkdirs() }
        File(dir, MARKER).delete()
        val client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20)).build()
        var last: Exception? = null
        for (source in SOURCES) {
            try {
                for (file in FILES) {
                    if (cancelled()) throw IOException("لغو شد")
                    val dest = File(dir, file)
                    if (file == "model.onnx" && dest.length() == model.bytes && sha256(dest) == model.sha256) continue
                    download(client, source(model.repo, file), dest, if (file == "model.onnx") model.bytes else null, required = file != "LICENSE", cancelled) { pct ->
                        onProgress(file, pct)
                    }
                }
                val model0 = File(dir, "model.onnx")
                if (sha256(model0) != model.sha256) {
                    model0.delete()
                    throw IOException("فایل مدل دانلودشده سالم نیست (SHA-256 نادرست)")
                }
                File(dir, MARKER).writeText("source=${source(model.repo, "")}\nsha256=${model.sha256}\n")
                return
            } catch (e: Exception) {
                last = e
                if (cancelled()) break
            }
        }
        throw IOException("دانلود مدل ناموفق بود: ${last?.message}")
    }

    private fun download(
        client: HttpClient, url: String, dest: File, expected: Long?, required: Boolean,
        cancelled: () -> Boolean, onProgress: (Int) -> Unit
    ) {
        val res = client.send(HttpRequest.newBuilder(URI(url)).timeout(Duration.ofMinutes(30)).GET().build(), HttpResponse.BodyHandlers.ofInputStream())
        if (res.statusCode() !in 200..299) {
            res.body().close()
            if (!required && res.statusCode() == 404) return
            throw IOException("HTTP ${res.statusCode()}")
        }
        val total = expected ?: res.headers().firstValueAsLong("content-length").orElse(-1)
        val part = File(dest.path + ".part")
        var done = 0L
        var lastReport = 0L
        res.body().use { input ->
            part.outputStream().buffered().use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    if (cancelled()) throw IOException("لغو شد")
                    out.write(buf, 0, n)
                    done += n
                    val now = System.currentTimeMillis()
                    if (now - lastReport > 250) { lastReport = now; onProgress(if (total > 0) (done * 100 / total).toInt() else -1) }
                }
            }
        }
        if (expected != null && done != expected) { part.delete(); throw IOException("حجم فایل دانلودشده درست نیست") }
        dest.delete()
        if (!part.renameTo(dest)) throw IOException("ذخیره ${dest.name} ناموفق بود")
    }

    companion object {
        const val MARKER = ".installed"
        val FILES = listOf("tokens.txt", "LICENSE", "model.onnx")

        val SOURCES: List<(String, String) -> String> = listOf(
            { repo, file -> "https://huggingface.co/Reza2kn/$repo/resolve/main/$file" },
            { repo, file -> "https://hf-mirror.com/Reza2kn/$repo/resolve/main/$file" }
        )

        val CATALOG = listOf(
            SpeechModel(
                "shenava-rizeh-pizeh", "Shenava-Rizeh-Pizeh-v1.0-sherpa-onnx", "شنوا ریزه‌پیزه", "سریع", 33_201_018,
                "b1478bd8894558c26f0ce8fdd4a52afcc586ed03422510550425f24b21f68f66", "خطای واژه حدود ۲۴٫۶٪",
                "مناسب رایانه‌های قدیمی و ضعیف؛ سریع‌ترین اجرا و کمترین مصرف حافظه."
            ),
            SpeechModel(
                "shenava-rizeh", "Shenava-Rizeh-v1.0-sherpa-onnx", "شنوا ریزه", "متعادل · پیشنهادی", 116_700_660,
                "ec66d191f1eee10a1cc4b58ce5d2d328e160193975e118139e4600102550255b", "خطای واژه حدود ۱۲٫۱٪",
                "بهترین تعادل سرعت و دقت برای تایپ روزمره روی بیشتر لپ‌تاپ‌ها و رایانه‌ها."
            ),
            SpeechModel(
                "shenava-koochik", "Shenava-Koochik-v1.0-sherpa-onnx", "شنوا کوچیک", "دقیق", 458_819_249,
                "6a564b5541920ce1c37bbc91d22e4b3a6838648b9b327eb88997e8db1f90950d", "خطای واژه حدود ۷٫۵٪",
                "برای سیستم‌های قوی‌تر؛ دانلود و مصرف حافظه بیشتر، اما خطای تشخیص کمتر."
            )
        )
        const val DEFAULT_ID = "shenava-rizeh"

        fun byId(id: String?) = CATALOG.firstOrNull { it.id == id } ?: CATALOG.first { it.id == DEFAULT_ID }

        fun isModelDir(dir: File) = File(dir, "model.onnx").isFile && File(dir, "tokens.txt").isFile

        fun sha256(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered().use { input ->
                val buf = ByteArray(1 shl 16)
                while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
