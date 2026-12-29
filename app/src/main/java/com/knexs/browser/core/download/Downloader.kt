package com.knexs.browser.core.download

import android.content.ContentValues
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/** Mesin download: multi-koneksi (HTTP Range), jeda/lanjut, antrean. Tidak bergantung pada UI. */
object Downloader {
    class Task(val url: String, @Volatile var name: String, val headers: Map<String, String>, val audio: String = "") {
        @Volatile var segDone = 0
        @Volatile var segTotal = 0
        @Volatile var status = "Antre"
        @Volatile var size = -1L
        @Volatile var speed = 0L
        @Volatile var error = ""
        @Volatile var busy = false
        var parts = listOf<LongArray>() // [awal, akhir, sudah]
        var uri = ""
        var file = "${System.nanoTime()}.part"
        val done: Long get() = parts.sumOf { it[2] }
    }

    val tasks = CopyOnWriteArrayList<Task>()
    private lateinit var app: Context
    private var nextFree = 0L

    private val prefs get() = app.getSharedPreferences("download", Context.MODE_PRIVATE)
    var connections: Int
        get() = prefs.getInt("connections", 4)
        set(v) = prefs.edit().putInt("connections", v).apply()
    var maxActive: Int
        get() = prefs.getInt("maxActive", 2)
        set(v) {
            prefs.edit().putInt("maxActive", v).apply()
            pump()
        }
    var limitKb: Int // 0 = tanpa batas
        get() = prefs.getInt("limitKb", 0)
        set(v) = prefs.edit().putInt("limitKb", v).apply()
    var wifiOnly: Boolean
        get() = prefs.getBoolean("wifiOnly", false)
        set(v) {
            prefs.edit().putBoolean("wifiOnly", v).apply()
            enforceNetwork()
        }

    private val network get() = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun allowed(): Boolean = !wifiOnly || !network.isActiveNetworkMetered

    private fun enforceNetwork() {
        if (allowed()) pump()
        else tasks.filter { it.status == "Jalan" }.forEach { it.status = "Antre" }
    }

    fun pauseAll() {
        tasks.filter { it.status == "Jalan" || it.status == "Antre" }.forEach { it.status = "Jeda" }
        save()
    }

    fun resumeAll() {
        tasks.filter { it.status == "Jeda" || it.status == "Gagal" }.forEach { it.status = "Antre" }
        pump()
    }

    // batas kecepatan dipakai bersama semua koneksi
    fun throttle(bytes: Int) {
        val limit = limitKb * 1024L
        if (limit <= 0) return
        val wait = synchronized(this) {
            val now = System.currentTimeMillis()
            nextFree = maxOf(nextFree, now) + bytes * 1000L / limit
            nextFree - now
        }
        if (wait > 0) Thread.sleep(wait)
    }

    fun init(c: Context) {
        if (::app.isInitialized) return
        app = c.applicationContext
        load()
        network.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(n: Network, c: NetworkCapabilities) = enforceNetwork()
        })
    }

    fun add(url: String, name: String, headers: Map<String, String>, audio: String = ""): Boolean {
        if (tasks.any { it.url == url }) return false
        tasks.add(0, Task(url, name, headers, audio))
        pump()
        return true
    }

    fun pause(t: Task) {
        t.status = "Jeda"
        save()
    }

    fun resume(t: Task) {
        t.status = "Antre"
        pump()
    }

    fun remove(t: Task) {
        t.status = "Batal"
        tasks.remove(t)
        if (!t.busy) temp(t).deleteRecursively()
        save()
    }

    private fun temp(t: Task) = File(app.getExternalFilesDir(null), t.file)

    @Synchronized
    private fun pump() {
        if (!allowed()) return
        while (tasks.count { it.busy } < maxActive) {
            val t = tasks.lastOrNull { it.status == "Antre" && !it.busy } ?: break
            t.busy = true
            t.status = "Jalan"
            DownloadService.start(app)
            thread {
                work(t)
                t.busy = false
                save()
                pump()
            }
        }
    }

    private fun conn(t: Task, range: String?): HttpURLConnection =
        (URL(t.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 15000
            t.headers.forEach { (k, v) -> setRequestProperty(k, v) }
            setRequestProperty("Accept-Encoding", "identity")
            if (range != null) setRequestProperty("Range", range)
        }

    private fun probe(t: Task) {
        val c = conn(t, "bytes=0-0")
        try {
            val code = c.responseCode
            check(code == 200 || code == 206) { "HTTP $code" }
            val type = c.contentType.orEmpty().substringBefore(';').trim().lowercase()
            check(type != "text/html" || t.name.endsWith(".html")) { "Server mengirim halaman web, bukan file (link kedaluwarsa/ditolak)" }
            val types = MimeTypeMap.getSingleton()
            if (t.name.endsWith(".bin")) types.getExtensionFromMimeType(type)?.let { t.name = t.name.removeSuffix("bin") + it }
            val total = if (code == 206)
                c.getHeaderField("Content-Range")?.substringAfter('/')?.toLongOrNull() ?: -1L else -1L
            t.size = total
            t.parts = if (total > 0) {
                val n = if (total < 1_000_000) 1 else connections
                val step = total / n
                List(n) { longArrayOf(it * step, if (it == n - 1) total - 1 else (it + 1) * step - 1, 0) }
            } else listOf(longArrayOf(0, -1, 0))
        } finally {
            c.disconnect()
        }
    }

    private fun part(t: Task, p: LongArray, file: File) {
        var message = "Koneksi putus"
        var tries = 0
        val ranged = t.size > 0
        while (t.status == "Jalan" && (!ranged || p[2] <= p[1] - p[0])) {
            if (tries++ == 5) {
                t.error = message
                return
            }
            try {
                val c = conn(t, if (ranged) "bytes=${p[0] + p[2]}-${p[1]}" else null)
                check(c.responseCode == if (ranged) 206 else 200) { "HTTP ${c.responseCode}" }
                if (!ranged) p[2] = 0L // server tanpa Range: ulang dari awal
                c.inputStream.use { input ->
                    RandomAccessFile(file, "rw").use { out ->
                        out.seek(p[0] + p[2])
                        val buffer = ByteArray(65536)
                        while (t.status == "Jalan") {
                            val n = input.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            p[2] += n.toLong()
                            throttle(n)
                        }
                        if (!ranged) out.setLength(p[2])
                    }
                }
                if (!ranged) return
            } catch (e: Exception) {
                message = e.message ?: message
                Thread.sleep(2000)
            }
        }
    }

    private fun work(t: Task) {
        try {
            val file = temp(t)
            t.error = ""
            if (t.url.substringBefore('?').endsWith(".m3u8", true)) {
                val out = Hls.download(t, file)
                if (out == null) {
                    if (t !in tasks) file.deleteRecursively()
                    return
                }
                publish(t, out)
                file.deleteRecursively()
                t.status = "Selesai"
                DownloadService.result(app, "Download selesai", t.name, t.uri)
                return
            }
            if (t.parts.isEmpty() || !file.exists()) probe(t)
            var workers = t.parts.map { p -> thread { part(t, p, file) } }
            var last = t.done
            while (workers.any { it.isAlive }) {
                Thread.sleep(1000)
                t.speed = t.done - last
                last = t.done
                save()
            }
            // server menolak banyak koneksi: ulangi dengan satu koneksi
            if (t.status == "Jalan" && t.error.isNotEmpty() && t.parts.size > 1) {
                t.error = ""
                t.parts = listOf(longArrayOf(0, t.size - 1, 0))
                workers = t.parts.map { p -> thread { part(t, p, file) } }
                while (workers.any { it.isAlive }) {
                    Thread.sleep(1000)
                    t.speed = t.done - last
                    last = t.done
                }
            }
            if (t.status != "Jalan") {
                if (t !in tasks) file.deleteRecursively()
                return
            }
            check(t.error.isEmpty()) { t.error }
            check(t.size < 0 || t.done == t.size) { "Ukuran file tidak cocok" }
            publish(t, file)
            t.status = "Selesai"
            DownloadService.result(app, "Download selesai", t.name, t.uri)
        } catch (e: Exception) {
            t.error = e.message ?: "Gagal"
            if (t.status == "Jalan") {
                t.status = "Gagal"
                DownloadService.result(app, "Download gagal", t.name)
            }
        } finally {
            t.speed = 0
        }
    }

    // pindahkan ke folder Download publik, dikelompokkan per jenis
    private fun publish(t: Task, file: File) {
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(t.name.substringAfterLast('.').lowercase())
        val folder = when (mime?.substringBefore('/')) {
            "video" -> "Video"
            "audio" -> "Audio"
            "image" -> "Gambar"
            else -> "Lainnya"
        }
        val values = ContentValues()
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, t.name)
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/KNEXS/$folder")
        values.put(MediaStore.MediaColumns.IS_PENDING, 1)
        if (mime != null) values.put(MediaStore.MediaColumns.MIME_TYPE, mime)
        val resolver = app.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)!!
        resolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
        val ready = ContentValues()
        ready.put(MediaStore.MediaColumns.IS_PENDING, 0)
        resolver.update(uri, ready, null, null)
        t.uri = uri.toString()
        file.delete()
    }

    @Synchronized
    private fun save() {
        val a = JSONArray()
        tasks.forEach { t ->
            val parts = JSONArray()
            t.parts.forEach { parts.put(JSONArray(it.toList())) }
            a.put(
                JSONObject().put("url", t.url).put("name", t.name).put("headers", JSONObject(t.headers))
                    .put("status", t.status).put("size", t.size).put("uri", t.uri)
                    .put("file", t.file).put("parts", parts).put("audio", t.audio)
            )
        }
        File(app.filesDir, "downloads.json").writeText(a.toString())
    }

    private fun load() {
        runCatching {
            val a = JSONArray(File(app.filesDir, "downloads.json").readText())
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val h = o.getJSONObject("headers")
                val t = Task(o.getString("url"), o.getString("name"), h.keys().asSequence().associateWith { h.getString(it) }, o.optString("audio"))
                val s = o.getString("status")
                t.status = if (s == "Selesai" || s == "Gagal") s else "Jeda"
                t.size = o.getLong("size")
                t.uri = o.getString("uri")
                t.file = o.getString("file")
                val parts = o.getJSONArray("parts")
                t.parts = List(parts.length()) { n ->
                    val x = parts.getJSONArray(n)
                    LongArray(3) { x.getLong(it) }
                }
                tasks.add(t)
            }
        }
    }
}
