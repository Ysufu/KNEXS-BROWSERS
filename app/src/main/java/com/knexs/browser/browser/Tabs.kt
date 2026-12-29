package com.knexs.browser.browser

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import com.knexs.browser.core.Blocker
import com.knexs.browser.core.Library
import com.knexs.browser.core.Trending
import com.knexs.browser.core.download.Downloader
import com.knexs.browser.ui.askNotification
import android.webkit.CookieManager
import android.webkit.URLUtil
import java.util.concurrent.ConcurrentHashMap
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.concurrent.thread
import com.knexs.browser.core.download.Hls
import com.knexs.browser.ui.styled
import org.json.JSONArray
import org.json.JSONObject

class Tabs(private val activity: Activity, private val box: FrameLayout, private val onChange: () -> Unit) {
    val list = mutableListOf<WebView>()
    var index = 0
        private set
    val current: WebView get() = list[index]

    // tab yang sedang memuat URL pilihan user: redirect server diizinkan
    private val trusted = mutableSetOf<WebView>()
    private var dialog: AlertDialog? = null
    private val sites = ConcurrentHashMap<WebView, String>()

    private val media = ConcurrentHashMap<WebView, MutableSet<String>>()
    private val mediaExt = Regex("\\.(mp4|mkv|webm|mov|avi|m4v|m3u8)$", RegexOption.IGNORE_CASE)

    fun found(w: WebView): MutableSet<String> = media.getOrPut(w) { ConcurrentHashMap.newKeySet<String>() }

    private fun toast(s: String) = Toast.makeText(activity, s, Toast.LENGTH_SHORT).show()

    fun download(w: WebView, url: String, name: String = URLUtil.guessFileName(url, null, null)) {
        if (!url.startsWith("http")) return toast("Link jenis ini belum bisa diunduh")
        val path = url.substringBefore('?')
        if (path.endsWith(".mpd", true)) return toast("Stream MPD (DASH) belum didukung")
        val headers = headers(w, url)
        if (path.endsWith(".m3u8", true)) return quality(url, w.title ?: "video", headers)
        toast(if (Downloader.add(url, name, headers)) "Masuk antrean: $name" else "Sudah ada di daftar download")
        askNotification(activity)
    }

    fun headers(w: WebView, url: String): Map<String, String> {
        val headers = HashMap<String, String>()
        headers["User-Agent"] = w.settings.userAgentString.orEmpty()
        w.url?.takeIf { it.startsWith("http") }?.let { headers["Referer"] = it }
        CookieManager.getInstance().getCookie(url)?.let { headers["Cookie"] = it }
        // header asli dari halaman, supaya server tidak menolak
        requests[url]?.filterKeys { !it.equals("Range", true) }?.let { headers.putAll(it) }
        return headers
    }

    private val requests = ConcurrentHashMap<String, Map<String, String>>()

    private fun quality(url: String, title: String, headers: Map<String, String>) {
        askNotification(activity)
        toast("Mengecek resolusi…")
        val name = title.replace(Regex("[^\\p{L}\\p{N} ._-]"), "").take(60).ifBlank { "video" } + ".mp4"
        thread {
            val result = runCatching { Hls.variants(url, headers) }
            activity.runOnUiThread {
                val list = result.getOrElse { return@runOnUiThread toast("Gagal baca stream: ${it.message}") }
                fun queue(v: String, label: String, audio: String) =
                    toast(if (Downloader.add(v, label, headers, audio)) "Masuk antrean: $label" else "Sudah ada di daftar download")
                if (list.isEmpty()) queue(url, name, "")
                else AlertDialog.Builder(activity).setTitle("Pilih resolusi")
                    .setItems(list.map { it.label }.toTypedArray()) { _, i ->
                        val tag = list[i].label.substringBefore(' ')
                        queue(list[i].url, name.removeSuffix(".mp4") + " $tag.mp4", list[i].audio)
                    }.styled()
            }
        }
    }

    fun add(url: String) {
        val w = create()
        list.add(w)
        box.addView(w)
        select(list.lastIndex)
        load(url)
    }

    fun load(url: String) {
        trusted.add(current)
        current.loadUrl(url)
    }

    fun select(i: Int) {
        index = i
        list.forEachIndexed { n, w ->
            w.visibility = if (n == i) View.VISIBLE else View.GONE
            if (n == i) w.onResume() else w.onPause()
        }
        onChange()
    }

    fun close(home: String) {
        val w = list.removeAt(index)
        box.removeView(w)
        trusted.remove(w)
        media.remove(w)
        w.destroy()
        if (list.isEmpty()) add(home) else select(minOf(index, list.lastIndex))
    }

    // Data buat beranda: riwayat (logo situs saja, maks 12 situs unik terbaru), trending, dan data terpakai sejak HP aktif.
    private fun homeData(): String {
        val seen = LinkedHashSet<String>()
        val hist = JSONArray()
        for ((_, url) in Library.items("history")) {
            val host = runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("")
            if (host.isBlank() || !seen.add(host)) continue
            hist.put(JSONObject().put("host", host).put("url", url).put("icon", Library.favicon(host)))
            if (seen.size >= 12) break
        }
        val trend = JSONArray()
        Trending.items.forEach { (title, link) -> trend.put(JSONObject().put("title", title).put("link", link)) }
        val uid = android.os.Process.myUid()
        val rx = android.net.TrafficStats.getUidRxBytes(uid).let { if (it < 0) 0L else it }
        val tx = android.net.TrafficStats.getUidTxBytes(uid).let { if (it < 0) 0L else it }
        return JSONObject().put("history", hist).put("trending", trend).put("rx", rx).put("tx", tx).toString()
    }

    /** Suntik ulang data beranda (riwayat/trending/data terpakai) kalau tab aktif lagi nampilin home.html. */
    fun refreshHome() {
        val w = current
        if (w.url?.contains("home.html") == true) w.evaluateJavascript("window.initHome && window.initHome(${homeData()})", null)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun create(): WebView = WebView(activity).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.allowContentAccess = false
        settings.setSupportMultipleWindows(true)
        webViewClient = client
        webChromeClient = chrome
        setDownloadListener { url, _, disposition, mime, _ ->
            download(this, url, URLUtil.guessFileName(url, disposition, mime))
        }
    }

    private fun site(u: Uri): String {
        val p = (u.host ?: "").split('.')
        val n = if (p.size > 2 && p[p.size - 2] in setOf("co", "com", "or", "ac", "go", "web", "my")) 3 else 2
        return p.takeLast(n).joinToString(".")
    }

    private fun isSafe(from: Uri, to: Uri): Boolean =
        (from.scheme != "http" && from.scheme != "https") || site(from) == site(to) ||
            from.host?.contains(Regex("(^|\\.)(google|duckduckgo|bing)\\.[a-z.]{2,6}$")) == true

    private fun confirm(to: Uri, ok: () -> Unit) {
        if (dialog?.isShowing == true) return
        dialog = AlertDialog.Builder(activity)
            .setTitle("Pindah ke situs lain?")
            .setMessage(to.toString().take(200))
            .setPositiveButton("Buka") { _, _ -> ok() }
            .setNegativeButton("Blokir", null)
            .styled()
    }

    private val client: WebViewClient = object : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            if (!request.isForMainFrame && Blocker.isBlocked(request.url, sites[view]))
                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
            if (request.url.path?.let { mediaExt.containsMatchIn(it) } == true) {
                found(view).add(request.url.toString())
                requests[request.url.toString()] = request.requestHeaders
                view.post { onChange() }
            }
            return null
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val to = request.url
            if (to.scheme != "http" && to.scheme != "https") return true // intent://, market://
            if (!request.isForMainFrame) return false
            if (Blocker.isBlocked(to, sites[view])) {
                Toast.makeText(activity, "Redirect iklan diblokir", Toast.LENGTH_SHORT).show()
                return true
            }
            if (request.isRedirect && view in trusted) return false
            if (isSafe(Uri.parse(view.url ?: ""), to)) return false
            confirm(to) {
                trusted.add(view)
                view.loadUrl(to.toString())
            }
            return true
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            media.remove(view)
            sites[view] = Uri.parse(url).host.orEmpty()
            onChange()
        }

        override fun onPageFinished(view: WebView, url: String) {
            trusted.remove(view)
            if (url.startsWith("http") && Blocker.active(sites[view])) view.evaluateJavascript(Blocker.COSMETIC, null)
            if (url.startsWith("http")) Library.visit(view.title ?: url, url)
            if (url.contains("home.html")) view.evaluateJavascript("window.initHome && window.initHome(${homeData()})", null)
            onChange()
        }
    }

    private val chrome: WebChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            onChange()
        }

        // logo situs buat ditampilkan di riwayat beranda; disimpan kecil (48x48) biar hemat
        override fun onReceivedIcon(view: WebView, icon: Bitmap) {
            val host = sites[view]
            if (host.isNullOrBlank()) return
            thread {
                runCatching {
                    val scaled = Bitmap.createScaledBitmap(icon, 48, 48, true)
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
                    Library.saveFavicon(host, android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP))
                }
            }
        }

        // popup ditolak; hanya link yang benar-benar diklik dibuka di tab baru
        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
            val hit = view.hitTestResult
            val link = hit.extra
            if (isUserGesture && hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE && link != null) {
                val to = Uri.parse(link)
                if (!Blocker.isBlocked(to, sites[view])) {
                    if (isSafe(Uri.parse(view.url ?: ""), to)) add(link) else confirm(to) { add(link) }
                }
            }
            return false
        }
    }
}
