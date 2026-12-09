package com.example.desktop.dastyar

import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam

/**
 * Image conversions for «فایل‌باز» and «تصویرباز». PNG, JPEG, BMP, GIF and TIFF go through
 * ImageIO; WebP (and any format ImageIO cannot read) goes through [ffmpeg]. ICO files are written
 * here (PNG-compressed entries, Windows Vista+).
 */
class ImageTools(private val ffmpeg: Ffmpeg) {
    enum class Format(val ext: String, val title: String) {
        WEBP("webp", "WebP"), JPG("jpg", "JPG"), PNG("png", "PNG"), ICO("ico", "ICO (آیکون)")
    }

    fun read(file: File): BufferedImage {
        runCatching { ImageIO.read(file) }.getOrNull()?.let { return it }
        // WebP, AVIF, HEIC…: let FFmpeg decode the first frame.
        val tmp = File.createTempFile("gmtask-img", ".png")
        try {
            ffmpeg.run(listOf("-i", file.path, "-frames:v", "1", tmp.path))
            return ImageIO.read(tmp) ?: throw IOException("خواندن تصویر ناموفق بود")
        } catch (e: IOException) {
            throw IOException(if (ffmpeg.isInstalled) "این تصویر خوانده نشد: ${e.message}" else "برای خواندن این قالب تصویر FFmpeg لازم است")
        } finally {
            tmp.delete()
        }
    }

    /** Converts [input] to [format]; [width] is a maximum width (never enlarges). */
    fun convert(input: File, output: File, format: Format, quality: Int = 82, width: Int? = null): File {
        val src = read(input)
        if (format == Format.ICO) {
            output.writeBytes(ico(src))
            return output
        }
        val img = if (width != null && width > 0 && src.width > width) scale(src, width, Math.round(src.height * width / src.width.toDouble()).toInt()) else src
        when (format) {
            Format.PNG -> ImageIO.write(withAlpha(img), "png", output)
            Format.JPG -> writeJpeg(flatten(img), output, quality)
            Format.WEBP -> {
                val tmp = File.createTempFile("gmtask-img", ".png")
                try {
                    ImageIO.write(withAlpha(img), "png", tmp)
                    ffmpeg.run(listOf("-i", tmp.path, "-c:v", "libwebp", "-quality", quality.coerceIn(1, 100).toString(), "-frames:v", "1", output.path))
                } finally {
                    tmp.delete()
                }
            }
            Format.ICO -> Unit
        }
        return output
    }

    companion object {
        val ICON_SIZES = listOf(16, 24, 32, 48, 64, 128, 256)

        fun writeJpeg(img: BufferedImage, output: File, quality: Int) {
            val writer = ImageIO.getImageWritersByFormatName("jpeg").next()
            try {
                javax.imageio.stream.FileImageOutputStream(output).use { out ->
                    writer.output = out
                    val p = writer.defaultWriteParam.apply {
                        compressionMode = ImageWriteParam.MODE_EXPLICIT
                        compressionQuality = quality.coerceIn(1, 100) / 100f
                    }
                    writer.write(null, IIOImage(img, null, null), p)
                }
            } finally {
                writer.dispose()
            }
        }

        fun withAlpha(img: BufferedImage): BufferedImage =
            if (img.type == BufferedImage.TYPE_INT_ARGB) img else BufferedImage(img.width, img.height, BufferedImage.TYPE_INT_ARGB).also {
                it.createGraphics().apply { drawImage(img, 0, 0, null); dispose() }
            }

        /** JPEG has no transparency: put the image on white. */
        fun flatten(img: BufferedImage): BufferedImage = BufferedImage(img.width, img.height, BufferedImage.TYPE_INT_RGB).also {
            it.createGraphics().apply { color = Color.WHITE; fillRect(0, 0, img.width, img.height); drawImage(img, 0, 0, null); dispose() }
        }

        /** High-quality downscale (halving steps, then bicubic). */
        fun scale(src: BufferedImage, w: Int, h: Int): BufferedImage {
            var cur = withAlpha(src)
            while (cur.width / 2 >= w && cur.height / 2 >= h) cur = draw(cur, cur.width / 2, cur.height / 2)
            return if (cur.width == w && cur.height == h) cur else draw(cur, maxOf(1, w), maxOf(1, h))
        }

        private fun draw(src: BufferedImage, w: Int, h: Int) = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB).also {
            it.createGraphics().apply {
                setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
                setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
                setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                drawImage(src, 0, 0, w, h, null)
                dispose()
            }
        }

        /** The image centred in a transparent [size]×[size] square. */
        fun square(src: BufferedImage, size: Int): BufferedImage {
            val k = minOf(size / src.width.toDouble(), size / src.height.toDouble())
            val w = maxOf(1, Math.round(src.width * k).toInt())
            val h = maxOf(1, Math.round(src.height * k).toInt())
            val scaled = scale(src, w, h)
            return BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB).also {
                it.createGraphics().apply { drawImage(scaled, (size - w) / 2, (size - h) / 2, null); dispose() }
            }
        }

        fun png(img: BufferedImage): ByteArray = ByteArrayOutputStream().also { ImageIO.write(img, "png", it) }.toByteArray()

        /** A multi-size .ico (16…256 px) with PNG entries. */
        fun ico(src: BufferedImage, sizes: List<Int> = ICON_SIZES): ByteArray = buildIco(sizes.map { it to png(square(src, it)) })

        fun buildIco(entries: List<Pair<Int, ByteArray>>): ByteArray {
            val header = ByteBuffer.allocate(6 + 16 * entries.size).order(ByteOrder.LITTLE_ENDIAN)
            header.putShort(0).putShort(1).putShort(entries.size.toShort())
            var offset = 6 + 16 * entries.size
            for ((size, data) in entries) {
                val b = if (size >= 256) 0 else size
                header.put(b.toByte()).put(b.toByte()).put(0).put(0)
                header.putShort(1).putShort(32).putInt(data.size).putInt(offset)
                offset += data.size
            }
            return ByteArrayOutputStream().apply { write(header.array()); entries.forEach { write(it.second) } }.toByteArray()
        }
    }
}
