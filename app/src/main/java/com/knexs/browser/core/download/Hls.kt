package com.knexs.browser.core.download

import android.media.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/** HLS tanpa enkripsi: pilih kualitas, unduh segmen, gabungkan jadi MP4. */
object Hls {
    class Variant(val label: String, val url: String, val audio: String)
    private class Seg(val url: String, val range: String?)

    private fun open(url: String, headers: Map<String, String>, range: String? = null) =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 15000
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (range != null) setRequestProperty("Range", range)
            check(responseCode == if (range == null) 200 else 206) { "HTTP $responseCode" }
        }

    private fun lines(url: String, h: Map<String, String>) =
        open(url, h).inputStream.bufferedReader().readLines().also {
            check(it.firstOrNull()?.contains("#EXTM3U") == true) { "Bukan playlist video" }
        }

    private fun attr(line: String, key: String) =
        Regex("[:,]$key=(\"[^\"]*\"|[^,]*)").find(line)?.groupValues?.get(1)?.trim('"')

    private fun abs(base: String, u: String) = URL(URL(base), u).toString()

    fun variants(url: String, h: Map<String, String>): List<Variant> {
        val l = lines(url, h)
        val audio = l.filter { it.startsWith("#EXT-X-MEDIA:") && attr(it, "TYPE") == "AUDIO" && attr(it, "URI") != null }
            .sortedBy { attr(it, "DEFAULT") == "YES" }
            .associate { attr(it, "GROUP-ID") to abs(url, attr(it, "URI")!!) }
        return l.indices.filter { l[it].startsWith("#EXT-X-STREAM-INF:") }.map { i ->
            val size = attr(l[i], "RESOLUTION")
            val kbps = (attr(l[i], "BANDWIDTH")?.toLongOrNull() ?: 0) / 1000
            val name = size?.let { it.substringAfter('x') + "p ($it)" } ?: "Kualitas"
            val next = l.drop(i + 1).first { it.isNotBlank() && !it.startsWith("#") }
            kbps to Variant("$name  •  $kbps kbps", abs(url, next), audio[attr(l[i], "AUDIO")].orEmpty())
        }.sortedByDescending { it.first }.map { it.second }
    }

    private fun segments(url: String, h: Map<String, String>): List<Seg> {
        val l = lines(url, h)
        check(l.none { it.startsWith("#EXT-X-KEY") && attr(it, "METHOD") != "NONE" }) { "Stream terenkripsi, tidak didukung" }
        check(l.any { it.startsWith("#EXT-X-ENDLIST") }) { "Siaran langsung belum didukung" }
        val out = mutableListOf<Seg>()
        var range: String? = null
        var offset = 0L
        fun parse(v: String): String {
            val n = v.substringBefore('@').toLong()
            val start = v.substringAfter('@', "").toLongOrNull() ?: offset
            offset = start + n
            return "bytes=$start-${offset - 1}"
        }
        for (line in l) when {
            line.startsWith("#EXT-X-MAP:") -> out.add(Seg(abs(url, attr(line, "URI")!!), attr(line, "BYTERANGE")?.let { parse(it) }))
            line.startsWith("#EXT-X-BYTERANGE:") -> range = parse(line.substringAfter(':'))
            line.isNotBlank() && !line.startsWith("#") -> {
                out.add(Seg(abs(url, line), range))
                range = null
            }
        }
        check(out.isNotEmpty()) { "Playlist kosong" }
        return out
    }

    /** Mengembalikan file hasil, atau null kalau dijeda/dibatalkan. */
    fun download(t: Downloader.Task, dir: File): File? {
        dir.mkdirs()
        val lists = listOf(t.url, t.audio).filter { it.isNotEmpty() }.map { segments(it, t.headers) }
        t.segTotal = lists.sumOf { it.size }
        val bytes = AtomicLong()
        val done = AtomicLong()
        var error: String? = null
        val pool = Executors.newFixedThreadPool(Downloader.connections)
        lists.forEachIndexed { a, segs ->
            segs.forEachIndexed { i, s ->
                pool.execute {
                    val target = File(dir, "$a-$i")
                    var tries = 0
                    while (!target.exists() && t.status == "Jalan" && error == null) try {
                        val tmp = File(dir, "$a-$i.tmp")
                        open(s.url, t.headers, s.range).inputStream.use { input ->
                            tmp.outputStream().use { out ->
                                val buf = ByteArray(65536)
                                while (t.status == "Jalan") {
                                    val n = input.read(buf)
                                    if (n < 0) {
                                        tmp.renameTo(target)
                                        break
                                    }
                                    out.write(buf, 0, n)
                                    bytes.addAndGet(n.toLong())
                                    Downloader.throttle(n)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        if (++tries == 4) { error = e.message ?: "Segmen gagal" } else { Thread.sleep(1500) }
                    }
                    if (target.exists()) t.segDone = done.incrementAndGet().toInt()
                }
            }
        }
        pool.shutdown()
        var last = 0L
        while (!pool.awaitTermination(1, TimeUnit.SECONDS)) {
            t.speed = bytes.get() - last
            last = bytes.get()
        }
        if (t.status != "Jalan") return null
        check(error == null) { error!! }
        val joined = lists.mapIndexed { a, segs ->
            File(dir, "track$a").also { f ->
                f.outputStream().use { out -> segs.indices.forEach { i -> File(dir, "$a-$i").inputStream().use { it.copyTo(out) } } }
            }
        }
        val mp4 = File(dir, "out.mp4")
        return try {
            remux(joined, mp4)
            mp4
        } catch (e: Exception) {
            check(joined.size == 1) { "Gagal menggabungkan video dan audio" }
            t.name = t.name.substringBeforeLast('.') + if (lists[0][0].url.contains(".ts")) ".ts" else ".mp4"
            joined[0]
        }
    }

    private fun remux(inputs: List<File>, out: File) {
        val muxer = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val sources = mutableListOf<Pair<MediaExtractor, Int>>()
        var size = 4 shl 20
        inputs.forEach { f ->
            val count = MediaExtractor().run { setDataSource(f.path); trackCount.also { release() } }
            for (i in 0 until count) {
                val x = MediaExtractor().apply { setDataSource(f.path) }
                val format = x.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (!mime.startsWith("video/") && !mime.startsWith("audio/")) continue
                if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) size = maxOf(size, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                x.selectTrack(i)
                sources.add(x to muxer.addTrack(format))
            }
        }
        check(sources.isNotEmpty())
        val start = sources.minOf { it.first.sampleTime }
        muxer.start()
        val buf = ByteBuffer.allocate(size)
        val info = MediaCodec.BufferInfo()
        for ((x, track) in sources) {
            while (true) {
                val n = x.readSampleData(buf, 0)
                if (n < 0) break
                val key = if (x.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                info.set(0, n, maxOf(0L, x.sampleTime - start), key)
                muxer.writeSampleData(track, buf, info)
                x.advance()
            }
            x.release()
        }
        muxer.stop()
        muxer.release()
    }
}
