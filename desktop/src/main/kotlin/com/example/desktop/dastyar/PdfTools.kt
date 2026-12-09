package com.example.desktop.dastyar

import org.apache.pdfbox.Loader
import org.apache.pdfbox.io.IOUtils
import org.apache.pdfbox.multipdf.PDFMergerUtility
import org.apache.pdfbox.multipdf.Splitter
import org.apache.pdfbox.pdfwriter.compress.CompressParameters
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory
import org.apache.pdfbox.rendering.ImageType
import org.apache.pdfbox.rendering.PDFRenderer
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** «فایل‌باز» PDF operations (Apache PDFBox). */
object PdfTools {
    fun merge(pdfs: List<File>, dest: File): File {
        require(pdfs.size >= 2) { "برای ادغام دست‌کم دو فایل PDF انتخاب کنید" }
        val merger = PDFMergerUtility()
        pdfs.forEach { merger.addSource(it) }
        merger.destinationFileName = dest.path
        merger.mergeDocuments(IOUtils.createTempFileOnlyStreamCache(), CompressParameters.DEFAULT_COMPRESSION)
        return dest
    }

    /** One PDF per page in [folder]: `<name>-01.pdf`, `<name>-02.pdf`… */
    fun split(pdf: File, folder: File, onProgress: (Int) -> Unit = {}): List<File> {
        folder.mkdirs()
        Loader.loadPDF(pdf).use { doc ->
            val pages = Splitter().split(doc)
            val digits = pages.size.toString().length
            return pages.mapIndexed { i, one ->
                one.use {
                    val f = File(folder, "${pdf.nameWithoutExtension}-${(i + 1).toString().padStart(digits, '0')}.pdf")
                    it.save(f)
                    onProgress((i + 1) * 100 / pages.size)
                    f
                }
            }
        }
    }

    /** Re-saves with compressed object streams (helps most for PDFs written by simple tools). */
    fun compress(pdf: File, dest: File): File {
        Loader.loadPDF(pdf).use { it.save(dest, CompressParameters.DEFAULT_COMPRESSION) }
        return dest
    }

    /** Each page as a PNG at [dpi] into [folder]. */
    fun toPngs(pdf: File, folder: File, dpi: Float = 150f, onProgress: (Int) -> Unit = {}): List<File> {
        folder.mkdirs()
        Loader.loadPDF(pdf).use { doc ->
            val renderer = PDFRenderer(doc)
            val n = doc.numberOfPages
            val digits = n.toString().length
            return (0 until n).map { i ->
                val img = renderer.renderImageWithDPI(i, dpi, ImageType.RGB)
                val f = File(folder, "${pdf.nameWithoutExtension}-${(i + 1).toString().padStart(digits, '0')}.png")
                ImageIO.write(img, "png", f)
                onProgress((i + 1) * 100 / n)
                f
            }
        }
    }

    /** One page per image, page size equal to the image size (in points). */
    fun fromImages(images: List<BufferedImage>, dest: File): File {
        require(images.isNotEmpty()) { "تصویری در فایل‌های انتخاب‌شده نیست" }
        PDDocument().use { doc ->
            for (img in images) {
                val page = PDPage(PDRectangle(img.width.toFloat(), img.height.toFloat()))
                doc.addPage(page)
                val x = if (img.colorModel.hasAlpha()) LosslessFactory.createFromImage(doc, img) else JPEGFactory.createFromImage(doc, img, 0.92f)
                PDPageContentStream(doc, page).use { it.drawImage(x, 0f, 0f, img.width.toFloat(), img.height.toFloat()) }
            }
            doc.save(dest)
        }
        return dest
    }
}
