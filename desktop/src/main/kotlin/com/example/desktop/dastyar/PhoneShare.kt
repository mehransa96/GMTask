package com.example.desktop.dastyar

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.Executors

/**
 * «ارسال به گوشی»: serves the chosen files on the local Wi‑Fi network, on a random port behind an
 * unguessable token, until [stop]. The phone opens the link by scanning its QR code.
 */
class PhoneShare {
    private var server: HttpServer? = null
    var url: String? = null
        private set

    fun start(files: List<File>): String {
        stop()
        val list = files.filter { it.isFile }
        require(list.isNotEmpty()) { "فایلی برای ارسال انتخاب نشده است" }
        val token = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(12).also { SecureRandom().nextBytes(it) })
        val s = HttpServer.create(InetSocketAddress("0.0.0.0", 0), 0)
        s.createContext("/") { ex ->
            try {
                serve(ex, token, list)
            } finally {
                ex.close()
            }
        }
        s.executor = Executors.newFixedThreadPool(4) { r -> Thread(r, "gmtask-share").apply { isDaemon = true } }
        s.start()
        server = s
        return "http://${lanAddress()}:${s.address.port}/$token".also { url = it }
    }

    private fun serve(ex: com.sun.net.httpserver.HttpExchange, token: String, list: List<File>) {
        val parts = ex.requestURI.path.split('/').filter { it.isNotEmpty() }
        if (parts.firstOrNull() != token || ex.requestMethod != "GET") { ex.sendResponseHeaders(404, -1); return }
        if (parts.size == 1) {
            val body = page(token, list).toByteArray(Charsets.UTF_8)
            ex.responseHeaders.add("content-type", "text/html; charset=utf-8")
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.write(body)
            return
        }
        val f = parts.getOrNull(1)?.toIntOrNull()?.let { list.getOrNull(it) }
        if (f == null || !f.isFile) { ex.sendResponseHeaders(404, -1); return }
        ex.responseHeaders.add("content-type", "application/octet-stream")
        ex.responseHeaders.add("content-disposition", "attachment; filename*=UTF-8''" + URLEncoder.encode(f.name, Charsets.UTF_8).replace("+", "%20"))
        ex.sendResponseHeaders(200, f.length())
        f.inputStream().use { it.copyTo(ex.responseBody) }
    }

    fun stop() {
        server?.stop(0)
        server = null
        url = null
    }

    val isRunning get() = server != null

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun page(token: String, files: List<File>): String = buildString {
        append("<!doctype html><html lang=\"fa\" dir=\"rtl\"><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>دریافت فایل</title>")
        append("<body style=\"font-family:Tahoma,sans-serif;background:#f4f7fb;margin:0;padding:24px\"><h2>دریافت فایل روی گوشی</h2>")
        files.forEachIndexed { i, f ->
            val mb = String.format(java.util.Locale.US, "%.1f", f.length() / 1048576.0)
            append("<a style=\"display:block;background:#fff;border-radius:12px;padding:16px;margin:10px 0;color:#1d4ed8;text-decoration:none;box-shadow:0 1px 3px #0002\" href=\"/$token/$i\">⬇ ${esc(f.name)} <small style=\"color:#667\">($mb MB)</small></a>")
        }
        append("</body></html>")
    }

    companion object {
        /** The most likely Wi‑Fi/LAN IPv4 address (private ranges first, virtual adapters last). */
        fun lanAddress(): String {
            val candidates = NetworkInterface.getNetworkInterfaces().toList()
                .filter { runCatching { it.isUp && !it.isLoopback }.getOrDefault(false) }
                .flatMap { ni -> ni.inetAddresses.toList().filterIsInstance<Inet4Address>().map { ni.displayName.orEmpty() + " " + ni.name to it.hostAddress } }
            return candidates.maxByOrNull { (name, ip) -> score(name, ip) }?.second ?: "127.0.0.1"
        }

        fun score(name: String, ip: String): Int {
            var s = when {
                ip.startsWith("192.168.") -> 3
                ip.startsWith("10.") -> 2
                Regex("""^172\.(1[6-9]|2\d|3[01])\.""").containsMatchIn(ip) -> 1
                else -> 0
            }
            if (Regex("vmware|virtual|vbox|hyper-v|vethernet|docker|wsl", RegexOption.IGNORE_CASE).containsMatchIn(name)) s -= 5
            return s
        }
    }
}
