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
import com.knexs.browser.core.download.Downloader
import com.knexs.browser.ui.askNotification
import android.webkit.CookieManager
import android.webkit.URLUtil
import java.util.concurrent.ConcurrentHashMap
import java.io.ByteArrayInputStream

class Tabs(private val activity: Activity, private val box: FrameLayout, private val onChange: () -> Unit) {
    val list = mutableListOf<WebView>()
    var index = 0
        private set
    val current: WebView get() = list[index]

    // tab yang sedang memuat URL pilihan user: redirect server diizinkan
    private val trusted = mutableSetOf<WebView>()
    private var dialog: AlertDialog? = null

    private val media = ConcurrentHashMap<WebView, MutableSet<String>>()
    private val mediaExt = Regex("\\.(mp4|mkv|webm|mov|avi|m4v|mp3|wav|flac|aac|ogg|m4a|opus|m3u8|mpd)$", RegexOption.IGNORE_CASE)

    fun found(w: WebView): MutableSet<String> = media.getOrPut(w) { ConcurrentHashMap.newKeySet<String>() }

    private fun toast(s: String) = Toast.makeText(activity, s, Toast.LENGTH_SHORT).show()

    fun download(w: WebView, url: String, name: String = URLUtil.guessFileName(url, null, null)) {
        if (!url.startsWith("http")) return toast("Link jenis ini belum bisa diunduh")
        val path = url.substringBefore('?')
        if (path.endsWith(".m3u8", true) || path.endsWith(".mpd", true)) return toast("Stream M3U8/MPD menyusul di paket 2B")
        val headers = HashMap<String, String>()
        headers["User-Agent"] = w.settings.userAgentString.orEmpty()
        w.url?.takeIf { it.startsWith("http") }?.let { headers["Referer"] = it }
        CookieManager.getInstance().getCookie(url)?.let { headers["Cookie"] = it }
        askNotification(activity)
        toast(if (Downloader.add(url, name, headers)) "Masuk antrean: $name" else "Sudah ada di daftar download")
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
            .show()
    }

    private val client: WebViewClient = object : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            if (!request.isForMainFrame && Blocker.isBlocked(request.url))
                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
            if (request.url.path?.let { mediaExt.containsMatchIn(it) } == true) {
                found(view).add(request.url.toString())
                view.post { onChange() }
            }
            return null
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val to = request.url
            if (to.scheme != "http" && to.scheme != "https") return true // intent://, market://
            if (!request.isForMainFrame) return false
            if (Blocker.isBlocked(to)) {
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
            onChange()
        }

        override fun onPageFinished(view: WebView, url: String) {
            trusted.remove(view)
            if (url.startsWith("http")) Library.visit(view.title ?: url, url)
            onChange()
        }
    }

    private val chrome: WebChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            onChange()
        }

        // popup ditolak; hanya link yang benar-benar diklik dibuka di tab baru
        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
            val hit = view.hitTestResult
            val link = hit.extra
            if (isUserGesture && hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE && link != null) {
                val to = Uri.parse(link)
                if (!Blocker.isBlocked(to)) {
                    if (isSafe(Uri.parse(view.url ?: ""), to)) add(link) else confirm(to) { add(link) }
                }
            }
            return false
        }
    }
}
