package com.knexs.browser.core.download

import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** Periksa tiap link dulu (cara downloader seperti 1DM): hanya video utuh yang ditampilkan. */
object Scanner {
    class Item(val url: String, val label: String, val rank: Long, val children: List<String> = emptyList())

    fun scan(urls: List<String>, headers: (String) -> Map<String, String>): List<Item> {
        val found = java.util.Collections.synchronizedList(mutableListOf<Item>())
        urls.takeLast(30).map { u -> thread { runCatching { check(u, headers(u))?.let { found.add(it) } } } }
            .forEach { it.join() }
        val hidden = found.flatMap { it.children }.toSet()
        return found.filter { it.url !in hidden }.sortedByDescending { it.rank }
    }

    private fun check(url: String, headers: Map<String, String>): Item? {
        val stream = ".m3u8" in url
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8000
            c.readTimeout = 8000
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (!stream) c.setRequestProperty("Range", "bytes=0-0")
            if (c.responseCode !in listOf(200, 206)) return null
            val host = URL(url).host
            if (stream) {
                val lines = c.inputStream.bufferedReader().readLines()
                if (lines.firstOrNull()?.contains("#EXTM3U") != true) return null
                if (lines.any { it.startsWith("#EXT-X-STREAM-INF") }) {
                    val audio = lines.mapNotNull { Regex("URI=\"([^\"]+)\"").find(it)?.groupValues?.get(1) }
                    val children = (lines.filter { it.isNotBlank() && !it.startsWith("#") } + audio)
                        .map { URL(URL(url), it).toString() }
                    return Item(url, "STREAM • pilih resolusi\n$host", Long.MAX_VALUE, children)
                }
                val seconds = lines.filter { it.startsWith("#EXTINF:") }
                    .sumOf { it.substring(8).substringBefore(',').toDoubleOrNull() ?: 0.0 }.toLong()
                if (seconds == 0L || lines.any { ".aac" in it || "mp4a/" in it }) return null
                return Item(url, "STREAM • ${seconds / 60}:${"%02d".format(seconds % 60)}\n$host", seconds)
            }
            val type = c.contentType.orEmpty()
            val size = c.getHeaderField("Content-Range")?.substringAfter('/')?.toLongOrNull() ?: c.contentLengthLong
            // audio, halaman web, dan potongan kecil bukan video utuh
            if (type.startsWith("audio") || type.startsWith("text") || size < 500_000) return null
            val kind = type.substringAfter('/', "video").substringBefore(';').uppercase()
            return Item(url, "$kind • ${"%.1f".format(size / 1048576.0)} MB\n$host", size)
        } finally {
            c.disconnect()
        }
    }
}
