package com.example.desktop.dastyar

import java.io.File

/** One «فایل‌باز» operation, offered when the selected files include a matching kind. */
enum class FileOp(val title: String, val group: String, val kinds: Set<FileKind>, val needsFfmpeg: Boolean = false) {
    IMG_WEBP("WebP", "تصویر", setOf(FileKind.IMAGE), needsFfmpeg = true),
    IMG_JPG("JPG", "تصویر", setOf(FileKind.IMAGE)),
    IMG_PNG("PNG", "تصویر", setOf(FileKind.IMAGE)),
    IMG_ICO("آیکون ICO", "تصویر", setOf(FileKind.IMAGE)),
    IMG_COMPRESS3("فشرده + سه اندازه", "تصویر", setOf(FileKind.IMAGE), needsFfmpeg = true),
    IMG_WIDTH("عرض دلخواه (WebP)", "تصویر", setOf(FileKind.IMAGE), needsFfmpeg = true),
    IMG_PDF("یک PDF از تصاویر", "تصویر", setOf(FileKind.IMAGE)),

    VID_MP4("MP4 کم‌حجم", "ویدئو", setOf(FileKind.VIDEO), needsFfmpeg = true),
    VID_WEBM("WebM", "ویدئو", setOf(FileKind.VIDEO), needsFfmpeg = true),
    VID_GIF("GIF", "ویدئو", setOf(FileKind.VIDEO), needsFfmpeg = true),

    AUD_MP3("MP3", "صدا", setOf(FileKind.AUDIO, FileKind.VIDEO), needsFfmpeg = true),
    AUD_MP3HQ("MP3 باکیفیت", "صدا", setOf(FileKind.AUDIO, FileKind.VIDEO), needsFfmpeg = true),
    AUD_WAV("WAV", "صدا", setOf(FileKind.AUDIO, FileKind.VIDEO), needsFfmpeg = true),
    AUD_M4A("M4A", "صدا", setOf(FileKind.AUDIO, FileKind.VIDEO), needsFfmpeg = true),
    AUD_FLAC("FLAC", "صدا", setOf(FileKind.AUDIO, FileKind.VIDEO), needsFfmpeg = true),

    SHEET_CSV("CSV", "اکسل", setOf(FileKind.SHEET)),
    SHEET_HTML("HTML تعاملی", "اکسل", setOf(FileKind.SHEET)),

    PDF_MERGE("ادغام", "PDF", setOf(FileKind.PDF)),
    PDF_SPLIT("جداسازی صفحه‌ها", "PDF", setOf(FileKind.PDF)),
    PDF_COMPRESS("فشرده‌سازی", "PDF", setOf(FileKind.PDF)),
    PDF_PNG("صفحه‌ها به PNG", "PDF", setOf(FileKind.PDF)),

    SPEECH_TEXT("متن گفتار (TXT)", "گفتار", setOf(FileKind.AUDIO, FileKind.VIDEO), needsFfmpeg = true),
    SPEECH_SRT("زیرنویس SRT و متن زمان‌دار", "گفتار", setOf(FileKind.AUDIO, FileKind.VIDEO), needsFfmpeg = true),

    ZIP_CREATE("ساخت ZIP", "عملیات", FileKind.entries.toSet()),
    ZIP_EXTRACT("استخراج ZIP", "عملیات", setOf(FileKind.ARCHIVE));

    fun appliesTo(files: List<File>) = files.any { FileKinds.of(it) in kinds }
}

/** Options shared by the «فایل‌باز» operations. */
data class FileOptions(
    val imageQuality: Int = 82,
    val imageWidth: Int = 1280,
    val videoQuality: Int = 70,
    val videoReduction: Int = 0,
    val videoMaxHeight: Int = 0
)

/** Speech to text for «متن گفتار»: 16 kHz samples → timed items (see VoiceTyping.transcribe). */
typealias Transcriber = (samples: FloatArray, cancelled: () -> Boolean, onProgress: (Int) -> Unit) -> List<Transcripts.Item>

class FileBaz(private val ffmpeg: Ffmpeg, private val images: ImageTools, private val transcriber: Transcriber? = null) {
    /**
     * Runs [op] on the matching files. [onProgress] receives (file index, file count, file,
     * percent within the file).
     */
    fun run(
        op: FileOp,
        files: List<File>,
        plan: OutputPlan,
        o: FileOptions = FileOptions(),
        job: Ffmpeg.Job = Ffmpeg.Job(),
        onProgress: (Int, Int, File, Int) -> Unit = { _, _, _, _ -> }
    ): List<ToolResult> {
        val list = files.filter { FileKinds.of(it) in op.kinds }
        require(list.isNotEmpty()) { "فایل مناسب این کار انتخاب نشده است" }
        if (op.needsFfmpeg && !ffmpeg.isInstalled) throw IllegalStateException("برای این کار FFmpeg لازم است؛ ابتدا «نصب FFmpeg» را بزنید")
        fun each(block: (File, (Int) -> Unit) -> List<File>): List<ToolResult> {
            var index = 0
            return eachFile(list, cancelled = { job.cancelled }, onProgress = { i, n, f -> index = i; onProgress(i, n, f, 0) }) { f ->
                block(f) { pct -> onProgress(index, list.size, f, pct) }
            }
        }
        fun single(source: File, block: () -> File): List<ToolResult> = try {
            listOf(ToolResult(source, listOf(block())))
        } catch (e: Exception) {
            listOf(ToolResult(source, emptyList(), e.message ?: e.javaClass.simpleName))
        }
        val q = o.imageQuality
        return when (op) {
            FileOp.IMG_WEBP -> each { f, _ -> listOf(images.convert(f, plan.fileFor(f, "", "webp"), ImageTools.Format.WEBP, q)) }
            FileOp.IMG_JPG -> each { f, _ -> listOf(images.convert(f, plan.fileFor(f, "", "jpg"), ImageTools.Format.JPG, q)) }
            FileOp.IMG_PNG -> each { f, _ -> listOf(images.convert(f, plan.fileFor(f, "", "png"), ImageTools.Format.PNG, q)) }
            FileOp.IMG_ICO -> each { f, _ -> listOf(images.convert(f, plan.fileFor(f, "", "ico"), ImageTools.Format.ICO)) }
            FileOp.IMG_COMPRESS3 -> each { f, _ ->
                listOf(images.convert(f, plan.fileFor(f, "compressed", "webp"), ImageTools.Format.WEBP, q)) +
                    listOf(1920, 854, 640).map { w -> images.convert(f, plan.fileFor(f, "w$w", "webp"), ImageTools.Format.WEBP, q, w) }
            }
            FileOp.IMG_WIDTH -> each { f, _ -> listOf(images.convert(f, plan.fileFor(f, "w${o.imageWidth}", "webp"), ImageTools.Format.WEBP, q, o.imageWidth)) }
            FileOp.IMG_PDF -> single(list.first()) {
                PdfTools.fromImages(list.map { images.read(it) }, plan.fileFor(list.first(), if (list.size > 1) "images-${list.size}" else "", "pdf"))
            }

            FileOp.VID_MP4 -> each { f, p ->
                val dest = plan.fileFor(f, "compressed", "mp4")
                ffmpeg.run(Ffmpeg.compressArgs(f, dest, ffmpeg.probe(f), o.videoQuality, o.videoReduction, o.videoMaxHeight), job, p)
                listOf(dest)
            }
            FileOp.VID_WEBM, FileOp.VID_GIF, FileOp.AUD_MP3, FileOp.AUD_MP3HQ, FileOp.AUD_WAV, FileOp.AUD_M4A, FileOp.AUD_FLAC -> {
                val preset = Ffmpeg.PRESETS.getValue(PRESET_IDS.getValue(op))
                each { f, p ->
                    val dest = plan.fileFor(f, preset.suffix, preset.ext)
                    ffmpeg.run(listOf("-i", f.path) + preset.args + dest.path, job, p)
                    listOf(dest)
                }
            }

            FileOp.SHEET_CSV -> each { f, _ ->
                val sheets = Sheets.read(f)
                sheets.map { s ->
                    plan.fileFor(f, if (sheets.size > 1) safeName(s.name) else "", "csv").also { it.writeText("﻿" + Sheets.toCsv(s.rows), Charsets.UTF_8) }
                }
            }
            FileOp.SHEET_HTML -> each { f, _ -> listOf(plan.fileFor(f, "", "html").also { it.writeText(Sheets.interactiveHtml(f.name, Sheets.read(f)), Charsets.UTF_8) }) }

            FileOp.PDF_MERGE -> single(list.first()) { PdfTools.merge(list, plan.fileFor(list.first(), "merged", "pdf")) }
            FileOp.PDF_SPLIT -> each { f, p -> PdfTools.split(f, OutputPlan.unique(java.io.File(plan.dirFor(f), "${f.nameWithoutExtension}-pages")), p) }
            FileOp.PDF_COMPRESS -> each { f, _ -> listOf(PdfTools.compress(f, plan.fileFor(f, "compressed", "pdf"))) }
            FileOp.PDF_PNG -> each { f, p -> PdfTools.toPngs(f, OutputPlan.unique(java.io.File(plan.dirFor(f), "${f.nameWithoutExtension}-png")), onProgress = p) }

            FileOp.SPEECH_TEXT, FileOp.SPEECH_SRT -> {
                val speech = transcriber ?: throw IllegalStateException("تبدیل گفتار به متن در دسترس نیست")
                each { f, p ->
                    val samples = ffmpeg.decodePcm(f, job)
                    p(5)
                    val items = speech(samples, { job.cancelled }) { pct -> p(5 + pct * 95 / 100) }
                    if (items.isEmpty()) throw java.io.IOException("گفتاری در این فایل تشخیص داده نشد")
                    if (op == FileOp.SPEECH_TEXT) {
                        listOf(plan.fileFor(f, "text", "txt").also { it.writeText("\uFEFF" + items.joinToString("\n") { i -> i.text }, Charsets.UTF_8) })
                    } else {
                        listOf(
                            plan.fileFor(f, "", "srt").also { it.writeText("\uFEFF" + Transcripts.srt(items), Charsets.UTF_8) },
                            plan.fileFor(f, "timed", "txt").also { it.writeText("\uFEFF" + Transcripts.timedText(items), Charsets.UTF_8) }
                        )
                    }
                }
            }

            FileOp.ZIP_CREATE -> single(list.first()) {
                ZipTools.create(list, plan.fileFor(list.first(), if (list.size > 1) "files-${list.size}" else "", "zip"))
            }
            FileOp.ZIP_EXTRACT -> each { f, _ -> listOf(ZipTools.extract(f, OutputPlan.unique(java.io.File(plan.dirFor(f), f.nameWithoutExtension)))) }
        }
    }

    companion object {
        private val PRESET_IDS = mapOf(
            FileOp.VID_WEBM to "webm", FileOp.VID_GIF to "gif", FileOp.AUD_MP3 to "mp3", FileOp.AUD_MP3HQ to "mp3hq",
            FileOp.AUD_WAV to "wav", FileOp.AUD_M4A to "m4a", FileOp.AUD_FLAC to "flac"
        )

        fun safeName(s: String) = s.replace(Regex("""[\\/:*?"<>|]"""), "_").take(60)
    }
}
