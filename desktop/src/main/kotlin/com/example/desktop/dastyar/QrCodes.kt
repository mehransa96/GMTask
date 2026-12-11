package com.example.desktop.dastyar

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.awt.image.BufferedImage

/** QR codes for «ساخت QR» (selected text) and «ارسال به گوشی» (the Wi‑Fi link). */
object QrCodes {
    /** Byte capacity of a version-40 QR code at level M; longer text cannot be encoded. */
    const val MAX_BYTES = 2331

    fun fits(text: String) = text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES

    /** A black-on-white QR image of [text] (UTF-8), [size] pixels square with a quiet zone. */
    fun image(text: String, size: Int = 360): BufferedImage {
        require(text.isNotEmpty()) { "متنی برای ساخت QR نیست" }
        require(fits(text)) { "متن برای یک QR بیش از حد طولانی است" }
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2
        )
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
        val img = BufferedImage(matrix.width, matrix.height, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            img.setRGB(x, y, if (matrix[x, y]) 0x000000 else 0xFFFFFF)
        }
        return img
    }
}
