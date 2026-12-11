package com.example.desktop.dastyar

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DastyarToolsTest {
    private fun tempDir(): File = Files.createTempDirectory("dastyar").toFile()

    // ---------------------------------------------------------------------- keyboard layout --

    @Test
    fun fixesLatinTypedOnPersianLayout() {
        assertEquals("سلام", KeyboardLayout.fix("sghl"))
        assertEquals("سلام دنیا", KeyboardLayout.fix("sghl nkdh"))
    }

    @Test
    fun fixesPersianTypedOnLatinLayout() {
        assertEquals("sghl", KeyboardLayout.fix("سلام"))
        assertEquals(KeyboardLayout.Direction.FA_TO_EN, KeyboardLayout.detectDirection("سلام a"))
        assertNull(KeyboardLayout.detectDirection("123 ..."))
        assertEquals("123", KeyboardLayout.fix("123"))
    }

    @Test
    fun legacyLayoutDiffersOnlyWhereWindowsDid() {
        assertEquals("پ", KeyboardLayout.fix("m", KeyboardLayout.Variant.STANDARD, KeyboardLayout.Direction.EN_TO_FA))
        assertEquals("ئ", KeyboardLayout.fix("m", KeyboardLayout.Variant.LEGACY, KeyboardLayout.Direction.EN_TO_FA))
        assertEquals("پ", KeyboardLayout.fix("\\", KeyboardLayout.Variant.LEGACY, KeyboardLayout.Direction.EN_TO_FA))
        assertEquals(KeyboardLayout.Variant.LEGACY, KeyboardLayout.Variant.fromId("legacy"))
        assertEquals(KeyboardLayout.Variant.STANDARD, KeyboardLayout.Variant.fromId(null))
    }

    // ------------------------------------------------------------------------------ hotkeys --

    @Test
    fun parsesShortcuts() {
        val hk = Hotkey.parse(" ctrl + alt + l ")!!
        assertEquals("Ctrl+Alt+L", hk.toString())
        assertEquals(Hotkey(ctrl = false, alt = false, shift = true, win = true, key = "F5"), Hotkey.parse("Win+Shift+f5"))
        assertNull("a bare key would swallow typing", Hotkey.parse("L"))
        assertNull(Hotkey.parse("Shift+L"))
        assertNull(Hotkey.parse("Ctrl+Alt"))
        assertNull(Hotkey.parse("Ctrl+Alt+ß"))
        HotkeyAction.entries.forEach { assertTrue(it.default, Hotkey.parse(it.default) != null) }
    }

    @Test
    fun findsConflictingShortcuts() {
        val same = Hotkey.parse("Ctrl+Alt+L")
        assertEquals(setOf("a", "b"), Hotkey.conflicts(mapOf("a" to same, "b" to Hotkey.parse("alt+ctrl+l"), "c" to Hotkey.parse("Ctrl+Alt+Q"), "d" to null, "e" to null)))
        assertTrue(Hotkey.conflicts(HotkeyAction.entries.associateWith { Hotkey.parse(it.default) }).isEmpty())
    }

    // -------------------------------------------------------------------------------- smart --

    @Test
    fun buildsMessagesRequest() {
        val body = SmartText.requestBody(SmartText.Mode.TRANSLATE, "سلام", "  کوتاه  ", " ")
        assertEquals(SmartText.DEFAULT_MODEL, body.getString("model"))
        val content = body.getJSONArray("messages").getJSONObject(0).getString("content")
        assertTrue(content.contains("<text>\nسلام\n</text>"))
        assertTrue(content.contains("درخواست تکمیلی: کوتاه"))
        assertEquals("other-model", SmartText.requestBody(SmartText.Mode.FIX, "x", null, "other-model").getString("model"))
    }

    @Test
    fun parsesMessagesResponse() {
        val ok = JSONObject().put("content", org.json.JSONArray().put(JSONObject().put("type", "text").put("text", " نتیجه ")))
        assertEquals("نتیجه", SmartText.parseResponse(200, ok.toString()))
        val err = JSONObject().put("error", JSONObject().put("message", "invalid x-api-key"))
        val e = runCatching { SmartText.parseResponse(401, err.toString()) }.exceptionOrNull()
        assertEquals("invalid x-api-key", e?.message)
        assertTrue(runCatching { SmartText.parseResponse(500, "<html>") }.exceptionOrNull()!!.message!!.contains("500"))
    }

    // ------------------------------------------------------------------------------- sheets --

    @Test
    fun csvRoundTrip() {
        val rows = listOf(listOf("نام", "توضیح"), listOf("الف", "دارای \"نقل\", ویرگول"), listOf("ب", "دو\nخط"))
        assertEquals(rows, Sheets.parseCsv(Sheets.toCsv(rows)))
        assertEquals(2, Sheets.columnIndex("C12"))
        assertEquals(26, Sheets.columnIndex("AA1"))
        assertNull(Sheets.columnIndex("12"))
    }

    @Test
    fun readsXlsx() {
        val f = File(tempDir(), "book.xlsx")
        ZipOutputStream(f.outputStream()).use { z ->
            fun put(name: String, text: String) { z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray()); z.closeEntry() }
            put("xl/workbook.xml", """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="فروش" sheetId="1" r:id="rId1"/></sheets></workbook>""")
            put("xl/_rels/workbook.xml.rels", """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="worksheet" Target="worksheets/sheet1.xml"/></Relationships>""")
            put("xl/sharedStrings.xml", """<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><si><t>کالا</t></si><si><r><t>تعد</t></r><r><t>اد</t></r></si></sst>""")
            put("xl/worksheets/sheet1.xml", """<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>
                <row r="1"><c r="A1" t="s"><v>0</v></c><c r="B1" t="s"><v>1</v></c></row>
                <row r="2"><c r="A2" t="inlineStr"><is><t>قلم</t></is></c><c r="C2"><v>3.0</v></c></row>
                <row r="3"><c r="B3" t="b"><v>1</v></c></row>
                </sheetData></worksheet>""")
        }
        val sheets = Sheets.read(f)
        assertEquals(1, sheets.size)
        assertEquals("فروش", sheets[0].name)
        assertEquals(listOf(listOf("کالا", "تعداد", ""), listOf("قلم", "", "3"), listOf("", "TRUE", "")), sheets[0].rows)
        val html = Sheets.interactiveHtml("<b>", sheets)
        assertTrue(html.contains("&lt;b&gt;"))
        assertTrue(html.contains("فروش"))
    }

    @Test
    fun refusesXlsxWithDoctype() {
        val f = File(tempDir(), "evil.xlsx")
        ZipOutputStream(f.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("xl/workbook.xml"))
            z.write("""<?xml version="1.0"?><!DOCTYPE x [<!ENTITY e SYSTEM "file:///etc/passwd">]><workbook>&e;</workbook>""".toByteArray())
            z.closeEntry()
        }
        assertTrue(runCatching { Sheets.read(f) }.isFailure)
    }

    // --------------------------------------------------------------------------- zip / files --

    @Test
    fun zipRoundTripAndZipSlip() {
        val dir = tempDir()
        val a = File(dir, "a.txt").apply { writeText("الف") }
        val sub = File(dir, "pics").apply { mkdirs(); File(this, "b.txt").writeText("ب") }
        val zip = ZipTools.create(listOf(a, sub), File(dir, "out.zip"))
        val out = ZipTools.extract(zip, File(dir, "out"))
        assertEquals("الف", File(out, "a.txt").readText())
        assertEquals("ب", File(out, "pics/b.txt").readText())

        val evil = File(dir, "evil.zip")
        ZipOutputStream(evil.outputStream()).use { z -> z.putNextEntry(ZipEntry("ok.txt")); z.closeEntry(); z.putNextEntry(ZipEntry("../escaped.txt")); z.closeEntry() }
        val target = File(dir, "evil-out")
        assertTrue(runCatching { ZipTools.extract(evil, target) }.exceptionOrNull() is IOException)
        assertFalse("nothing is written before the check", File(target, "ok.txt").exists())
        assertFalse(File(dir, "escaped.txt").exists())
    }

    @Test
    fun uniqueNamesAndKinds() {
        val dir = tempDir()
        val f = File(dir, "a.png")
        assertEquals(f, OutputPlan.unique(f))
        f.writeText("x")
        assertEquals("a (1).png", OutputPlan.unique(f).name)
        File(dir, "a (1).png").writeText("x")
        assertEquals("a (2).png", OutputPlan.unique(f).name)
        assertEquals(FileKind.IMAGE, FileKinds.of(File("x.JPG")))
        assertEquals(FileKind.SHEET, FileKinds.of(File("x.xlsx")))
        assertEquals(FileKind.OTHER, FileKinds.of(File("x.unknown")))
        assertTrue(FileOp.PDF_MERGE.appliesTo(listOf(File("a.pdf"))))
        assertFalse(FileOp.PDF_MERGE.appliesTo(listOf(File("a.png"))))
    }

    @Test
    fun failuresStayPerFile() {
        val files = listOf(File("a"), File("b"))
        val r = eachFile(files) { f -> if (f.name == "a") error("خراب") else listOf(f) }
        assertEquals("خراب", r[0].error)
        assertNull(r[1].error)
    }

    // ------------------------------------------------------------------------------- images --

    @Test
    fun buildsIcoHeader() {
        val ico = ImageTools.buildIco(listOf(16 to ByteArray(10), 256 to ByteArray(20)))
        val b = ByteBuffer.wrap(ico).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0, b.getShort(0).toInt())
        assertEquals(1, b.getShort(2).toInt())
        assertEquals(2, b.getShort(4).toInt())
        assertEquals(16, ico[6].toInt())
        assertEquals(0, ico[6 + 16].toInt()) // 256 is written as 0
        assertEquals(6 + 32, b.getInt(6 + 12))
        assertEquals(6 + 32 + 10, b.getInt(6 + 16 + 12))
        assertEquals(6 + 32 + 30, ico.size)
    }

    @Test
    fun icoFromImageHasAllSizes() {
        val img = java.awt.image.BufferedImage(40, 20, java.awt.image.BufferedImage.TYPE_INT_ARGB)
        val ico = ImageTools.ico(img)
        assertEquals(ImageTools.ICON_SIZES.size, ByteBuffer.wrap(ico).order(ByteOrder.LITTLE_ENDIAN).getShort(4).toInt())
    }

    @Test
    fun neverEnlargesImages() {
        assertEquals(listOf(800, 640), ImageBaz.widthsFor(800, listOf(1920, 1280, 640)))
        assertEquals(listOf(300), ImageBaz.widthsFor(300, emptyList()))
    }

    @Test
    fun qrCodes() {
        assertTrue(QrCodes.fits("https://example.com"))
        assertFalse(QrCodes.fits("x".repeat(QrCodes.MAX_BYTES + 1)))
        val img = QrCodes.image("سلام", 200)
        assertEquals(200, img.width)
    }

    // ------------------------------------------------------------------------------- ffmpeg --

    @Test
    fun parsesProbeOutput() {
        val out = """
            Input #0, mov,mp4,m4a,3gp,3g2,mj2, from 'a.mp4':
              Duration: 00:01:02.50, start: 0.000000, bitrate: 2500 kb/s
              Stream #0:0[0x1](und): Video: h264 (High) (avc1 / 0x31637661), yuv420p(progressive), 1920x1080 [SAR 1:1 DAR 16:9], 2300 kb/s, 30 fps
        """.trimIndent()
        val info = Ffmpeg.parseProbe(out)
        assertEquals(62.5, info.duration!!, 0.001)
        assertEquals(2500, info.bitrate)
        assertEquals(1920, info.width)
        assertEquals(1080, info.height)
        assertEquals(3723.0, Ffmpeg.parseTime("time=01:02:03.00")!!, 0.001)
    }

    @Test
    fun compressionArguments() {
        val info = Ffmpeg.MediaInfo(60.0, 2000, 1920, 1080)
        val crf = Ffmpeg.compressArgs(File("in.mp4"), File("out.mp4"), info, 100, 0, 720)
        assertTrue(crf.containsAll(listOf("-crf", "18", "-vf", "scale=-2:720")))
        val br = Ffmpeg.compressArgs(File("in.mp4"), File("out.mp4"), info, 70, 50, 0)
        assertTrue(br.contains("872k"))
        assertFalse(br.contains("-vf"))
        assertEquals("out.mp4", br.last())
    }

    @Test
    fun prefersRealLanAdapters() {
        assertTrue(PhoneShare.score("Wi-Fi", "192.168.1.5") > PhoneShare.score("vEthernet (WSL)", "192.168.80.1"))
        assertTrue(PhoneShare.score("Ethernet", "10.0.0.2") > PhoneShare.score("Ethernet", "169.254.3.4"))
    }
}
