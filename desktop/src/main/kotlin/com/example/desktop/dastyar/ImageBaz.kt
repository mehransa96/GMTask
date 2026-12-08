package com.example.desktop.dastyar

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import javax.imageio.ImageIO

/** «تصویرباز» batch rules: smart (small → ICO, large → WebP), WebP only, or a full icon set. */
class ImageBaz(private val tools: ImageTools) {
    enum class Mode(val id: String, val title: String, val hint: String) {
        SMART("smart", "هوشمند", "تصاویر کوچک (تا ۵۱۲ پیکسل) ← ICO، تصاویر بزرگ ← WebP"),
        WEBP("webp", "فقط WebP", "خروجی کم‌حجم در عرض‌های انتخاب‌شده"),
        ICON("icon", "ساخت آیکون", "ICO در اندازه‌های ۱۶ تا ۲۵۶ و یک PNG ۵۱۲");

        companion object { fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: SMART }
    }

    data class Options(
        val mode: Mode = Mode.SMART,
        val widths: List<Int> = listOf(1920, 1280, 640),
        val quality: Int = 82,
        val outputDir: File,
        val timestamp: Boolean = true
    )

    fun process(files: List<File>, o: Options, onProgress: (Int, Int, File) -> Unit = { _, _, _ -> }): List<ToolResult> {
        val images = files.filter { FileKinds.of(it) == FileKind.IMAGE }
        require(images.isNotEmpty()) { "ابتدا یک یا چند تصویر انتخاب کنید" }
        o.outputDir.mkdirs()
        return eachFile(images, onProgress = onProgress) { src ->
            val base = src.nameWithoutExtension + if (o.timestamp) "-" + SimpleDateFormat("yyyyMMdd-HHmmss").format(Date()) else ""
            val img = tools.read(src)
            val small = maxOf(img.width, img.height) <= 512
            fun out(name: String) = OutputPlan.unique(File(o.outputDir, name))
            when {
                o.mode == Mode.ICON -> {
                    ImageTools.ICON_SIZES.map { s -> out("$base-$s.ico").also { it.writeBytes(ImageTools.ico(img, listOf(s))) } } +
                        out("$base-512.png").also { ImageIO.write(ImageTools.square(img, 512), "png", it) }
                }
                o.mode == Mode.SMART && small -> listOf(out("$base.ico").also { it.writeBytes(ImageTools.ico(img)) })
                else -> widthsFor(img.width, o.widths).map { w -> tools.convert(src, out("$base-$w.webp"), ImageTools.Format.WEBP, o.quality, w) }
            }
        }
    }

    companion object {
        /** Requested widths capped at the image's own width, without duplicates (never enlarges). */
        fun widthsFor(imageWidth: Int, widths: List<Int>): List<Int> =
            (widths.filter { it > 0 }.ifEmpty { listOf(imageWidth) }).map { minOf(it, imageWidth) }.distinct()
    }
}
