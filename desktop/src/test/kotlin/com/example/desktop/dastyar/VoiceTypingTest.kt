package com.example.desktop.dastyar

import com.example.desktop.LaunchInbox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class VoiceTypingTest {
    private fun tempDir(): File = Files.createTempDirectory("voice").toFile()
    private fun words(s: String) = VoiceText.words(s)

    private fun tone(seconds: Double, amp: Float = 0.2f) = FloatArray((16000 * seconds).toInt()) { i -> (amp * Math.sin(2 * Math.PI * 220 * i / 16000.0)).toFloat() }
    private fun silence(seconds: Double) = FloatArray((16000 * seconds).toInt())

    // ------------------------------------------------------------------------------- text --

    @Test
    fun normalizesArabicLettersAndSpaces() {
        assertEquals("یک کتاب", VoiceText.normalize("  يك   كتاب "))
    }

    @Test
    fun spokenNumbersBecomeDigits() {
        assertEquals(listOf("25"), VoiceText.spokenNumbersToDigits(words("بیست و پنج"), false))
        assertEquals(listOf("3200"), VoiceText.spokenNumbersToDigits(words("سه هزار و دویست"), false))
        assertEquals(listOf("1000000"), VoiceText.spokenNumbersToDigits(words("یک میلیون"), false))
        assertEquals(listOf("۱۵", "سیب"), VoiceText.spokenNumbersToDigits(words("پانزده سیب"), true))
        assertEquals(listOf("3", "سیب"), VoiceText.spokenNumbersToDigits(words("سه سیب"), false))
    }

    @Test
    fun ambiguousSingleWordsStayWords() {
        // «نه» (no), «دو تا», «ده» (village) alone are not numbers.
        assertEquals(words("نه من دو تا سیب دارم"), VoiceText.spokenNumbersToDigits(words("نه من دو تا سیب دارم"), false))
        assertEquals(listOf("12"), VoiceText.spokenNumbersToDigits(words("ده و دو"), false))
    }

    @Test
    fun punctuationCommands() {
        val toks = VoiceText.applyPunctuation(words("سلام علامت سوال خط جدید نقطه ویرگول"))
        assertEquals(listOf(VoiceText.Word("سلام"), VoiceText.Punct("؟"), VoiceText.Punct("\n"), VoiceText.Punct("؛")), toks)
        assertTrue(VoiceText.isCommandPrefix(listOf("علامت")))
        assertTrue(VoiceText.isCommandPrefix(listOf("نقطه")))
        assertFalse(VoiceText.isCommandPrefix(listOf("علامت", "سوال")))
        assertFalse(VoiceText.isCommandPrefix(listOf("سلام")))
    }

    @Test
    fun emitterHoldsBackPossibleCommandsAndNumbers() {
        val e = TextEmitter(punctuation = true, persianDigits = true)
        assertEquals("سلام", e.push(listOf("سلام")))
        assertEquals("", e.push(listOf("علامت")))
        assertEquals("؟", e.push(listOf("سوال", "بیست")))
        assertEquals(" ۲۵ سیب", e.push(listOf("و", "پنج", "سیب")))
        assertEquals("", e.flush())
    }

    @Test
    fun emitterNewLineAndFlush() {
        val e = TextEmitter()
        assertEquals("اول\nدوم", e.push(words("اول خط جدید دوم")))
        assertEquals("", e.push(listOf("نقطه")))
        assertEquals(".", e.flush())
        val plain = TextEmitter(punctuation = false, persianDigits = false)
        assertEquals("نقطه 7", plain.push(words("نقطه هفت")) + plain.flush())
    }

    @Test
    fun stabilizerCommitsOnlyRepeatedWordsAndNeverRetracts() {
        val s = WordStabilizer(2)
        assertEquals(emptyList<String>(), s.update("سلام"))
        assertEquals(emptyList<String>(), s.update("سلام دنیا"))
        assertEquals(listOf("سلام"), s.update("سلام دنیا خوب"))
        assertEquals(listOf("دنیا"), s.update("سلام دنیا خوبه"))
        assertEquals(listOf("خوبه", "است"), s.finalize("سلام دنیا خوبه است"))
        // After finalize a new utterance starts from zero.
        assertEquals(emptyList<String>(), s.update("بعدی"))
    }

    // -------------------------------------------------------------------------- dictation --

    @Test
    fun dictationTypesStableWordsThenTheRestAtTheEndOfAnUtterance() {
        val typed = ArrayList<String>()
        var decodes = 0
        val core = DictationCore(DictationCore.Options(), { decodes++; "سلام دنیا" }, { typed += it })
        repeat(10) { assertFalse(core.feed(tone(0.1))) }
        core.tick(false)
        core.tick(false)
        assertEquals(listOf("سلام"), typed)
        val endpoints = (1..10).map { core.feed(silence(0.1)) }
        assertTrue("0.8 s of silence ends the utterance", endpoints.any { it })
        core.tick(true)
        assertEquals("سلام دنیا", typed.joinToString(""))
        core.tick(false)
        core.finish()
        assertEquals(3, decodes)
        assertEquals("سلام دنیا", typed.joinToString(""))
    }

    @Test
    fun dictationIgnoresSilence() {
        var decodes = 0
        val core = DictationCore(DictationCore.Options(), { decodes++; "x" }, { })
        repeat(30) { core.feed(silence(0.1)) }
        core.tick(false)
        core.finish()
        assertEquals(0, decodes)
    }

    @Test
    fun dictationWithoutIncrementalTypingWaitsForTheEnd() {
        val typed = ArrayList<String>()
        val core = DictationCore(DictationCore.Options(incremental = false), { "بیست و پنج نقطه" }, { typed += it })
        repeat(10) { core.feed(tone(0.1)) }
        repeat(3) { core.tick(false) }
        assertTrue(typed.isEmpty())
        core.finish()
        assertEquals("۲۵.", typed.joinToString(""))
    }

    @Test
    fun resamplesToSixteenKilohertz() {
        val out = Microphone.resample(FloatArray(4800) { 0.5f }, 48000f, 16000f)
        assertEquals(1600, out.size)
        assertTrue(out.all { Math.abs(it - 0.5f) < 1e-6 })
        assertTrue(Microphone.resample(FloatArray(4410), 44100f, 16000f).size in 1599..1601)
        assertEquals(1600, Microphone.resample(FloatArray(800), 8000f, 16000f).size)
    }

    // ------------------------------------------------------------------------ transcripts --

    @Test
    fun segmentsSpeechBetweenPauses() {
        val audio = silence(1.0) + tone(1.5) + silence(1.0) + tone(2.0) + silence(1.0)
        val segs = Transcripts.segment(audio)
        assertEquals(2, segs.size)
        assertTrue(segs[0].start < 16000 && segs[0].end > 16000 * 2.5 - 1 && segs[0].end < 16000 * 3.5)
        assertTrue(segs[1].start in (16000 * 3)..(16000 * 7 / 2) && segs[1].end > 16000 * 5.5)
        assertTrue(Transcripts.segment(FloatArray(0)).isEmpty())
    }

    @Test
    fun longSpeechIsCut() {
        val segs = Transcripts.segment(tone(60.0))
        assertTrue(segs.size >= 3)
        assertTrue(segs.all { it.end - it.start <= 16000 * 26 })
    }

    @Test
    fun srtAndTimedText() {
        assertEquals("01:02:05,500", Transcripts.srtTime(3725.5))
        assertEquals("00:00:00,000", Transcripts.srtTime(0.0))
        val items = listOf(Transcripts.Item(1.0, 2.5, "سلام"), Transcripts.Item(3.25, 4.0, "دنیا"))
        assertEquals("1\n00:00:01,000 --> 00:00:02,500\nسلام\n\n2\n00:00:03,250 --> 00:00:04,000\nدنیا\n", Transcripts.srt(items))
        assertEquals("[00:00:01] سلام\n[00:00:03] دنیا", Transcripts.timedText(items))
    }

    @Test
    fun transcribesEachSegment() {
        val audio = silence(0.5) + tone(1.5) + silence(1.0) + tone(1.5) + silence(0.5)
        val progress = ArrayList<Int>()
        val items = Transcripts.transcribe(audio, { "بيست و پنج" }, { Transcripts.clean(it, true) }, onProgress = { progress += it })
        assertEquals(listOf("۲۵", "۲۵"), items.map { it.text })
        assertEquals(100, progress.last())
        assertTrue(items[0].start < items[1].start)
    }

    // ------------------------------------------------------------------- models and launch --

    @Test
    fun modelCatalogue() {
        assertEquals(3, SpeechModels.CATALOG.map { it.id }.toSet().size)
        assertTrue(SpeechModels.CATALOG.all { it.sha256.matches(Regex("[0-9a-f]{64}")) && it.bytes > 1_000_000 })
        assertEquals(SpeechModels.DEFAULT_ID, SpeechModels.byId(null).id)
        assertEquals("shenava-koochik", SpeechModels.byId("shenava-koochik").id)
        assertEquals("۳۳٫۲ مگابایت", SpeechModels.byId("shenava-rizeh-pizeh").sizeLabel)
    }

    @Test
    fun activeModelFolder() {
        val data = tempDir()
        val models = SpeechModels(data)
        val m = SpeechModels.byId(SpeechModels.DEFAULT_ID)
        assertNull(models.activeDir(m.id, null))
        val dir = models.dir(m).also { it.mkdirs() }
        File(dir, "model.onnx").writeText("x"); File(dir, "tokens.txt").writeText("x")
        assertNull("not marked installed yet", models.activeDir(m.id, null))
        File(dir, SpeechModels.MARKER).writeText("ok")
        assertEquals(dir, models.activeDir(m.id, ""))
        val custom = tempDir().also { File(it, "model.onnx").writeText("x"); File(it, "tokens.txt").writeText("x") }
        assertEquals(custom, models.activeDir(m.id, custom.path))
        assertEquals("an invalid custom folder falls back", dir, models.activeDir(m.id, tempDir().path))
        models.remove(m)
        assertFalse(models.isInstalled(m))
    }

    @Test
    fun explorerMenuCommand() {
        assertEquals("\"C:\\Apps\\GMTask\\GMTask.exe\" --files \"%1\"", ExplorerMenu.command("C:\\Apps\\GMTask\\GMTask.exe"))
        assertTrue(FileOp.SPEECH_SRT.appliesTo(listOf(File("talk.mp4"))))
        assertTrue(FileOp.SPEECH_TEXT.appliesTo(listOf(File("voice.ogg"))))
        assertFalse(FileOp.SPEECH_TEXT.appliesTo(listOf(File("a.pdf"))))
        assertNotNull(Hotkey.parse(HotkeyAction.DICTATION.default)?.virtualKey)
    }

    @Test
    fun launchInboxHandsFilesToTheRunningCopy() {
        assertEquals(listOf(File("C:\\a b.txt")), LaunchInbox.filesFromArgs(arrayOf("--files", "C:\\a b.txt")))
        assertTrue(LaunchInbox.filesFromArgs(arrayOf("--hidden")).isEmpty())
        val data = tempDir()
        val a = File(data, "a.png"); val b = File(data, "b.pdf")
        LaunchInbox.send(data, listOf(a))
        LaunchInbox.send(data, listOf(b, a))
        LaunchInbox.send(data, emptyList())
        val req = LaunchInbox.drain(data)
        assertEquals(setOf(a.absolutePath, b.absolutePath), req.files.map { it.absolutePath }.toSet())
        assertEquals(2, req.files.size)
        assertTrue(req.show)
        val again = LaunchInbox.drain(data)
        assertTrue(again.files.isEmpty() && !again.show)
        // A request left long ago (a crash) is dropped.
        LaunchInbox.send(data, listOf(a))
        LaunchInbox.dir(data).listFiles()!!.forEach { it.setLastModified(System.currentTimeMillis() - 120_000) }
        assertTrue(LaunchInbox.drain(data).files.isEmpty())
    }

    // ------------------------------------------------------------------ native recogniser --

    /**
     * Loads the real sherpa-onnx native library with the smallest «شنوا» model (33 MB, downloaded
     * and checked against its SHA-256). CI sets GMTASK_ASR_TEST=1; a failed download skips the
     * test, a failed load or decode fails it.
     */
    @Test
    fun nativeRecognizerLoadsAndDecodes() {
        assumeTrue("set GMTASK_ASR_TEST=1", System.getenv("GMTASK_ASR_TEST") == "1")
        val cache = File(System.getenv("GMTASK_ASR_CACHE") ?: File(System.getProperty("java.io.tmpdir"), "gmtask-asr-test").path)
        val models = SpeechModels(cache)
        val m = SpeechModels.byId("shenava-rizeh-pizeh")
        if (!models.isInstalled(m)) {
            val ok = runCatching { models.install(m) }
            assumeTrue("model download failed: ${ok.exceptionOrNull()?.message}", ok.isSuccess)
        }
        assertTrue(models.isInstalled(m))
        val r = SpeechRecognizer()
        r.ensure(models.activeDir(m.id, null), 2)
        assertTrue(r.isReady)
        assertEquals("", r.decode(FloatArray(0)))
        val quiet = r.decode(silence(1.0))
        println("silence -> '$quiet'")
        val buzz = r.decode(tone(1.0))
        println("tone -> '$buzz'")
        // The whole file path: segmentation + decoding + clean-up.
        val items = Transcripts.transcribe(silence(0.5) + tone(1.5) + silence(1.0), r::decode, { Transcripts.clean(it, true) })
        println("transcript -> $items")
        r.release()
        assertFalse(r.isReady)
    }
}
