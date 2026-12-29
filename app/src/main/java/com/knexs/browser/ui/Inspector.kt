package com.knexs.browser.ui

import android.app.Activity
import android.app.Dialog
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

private const val COLLECT = """(()=>{
const r=performance.getEntriesByType('resource');
const dom=[...document.querySelectorAll('script[src],link[href][rel=stylesheet],img[src],iframe[src]')].map(e=>e.src||e.href);
let s='';try{s='Cookie:\n'+document.cookie.split('; ').join('\n')+'\n\nlocalStorage:\n'+Object.entries(localStorage).map(x=>x.join(' = ')).join('\n')}catch(e){s=String(e)}
return {url:location.href,html:document.documentElement.outerHTML.slice(0,600000),storage:s,
files:[...new Set([location.href,...dom,...r.map(e=>e.name)])],
net:r.map(e=>({url:e.name,type:e.initiatorType,ms:Math.round(e.duration),kb:Math.round((e.transferSize||0)/1024)}))}})()"""

/** Inspector ala DevTools: Elements, Sources, Console, Network, Storage. */
fun showInspector(a: Activity, page: WebView) {
    val view = WebView(a)
    val dialog = Dialog(a, android.R.style.Theme_Black_NoTitleBar)
    val agent = page.settings.userAgentString
    val referer = page.url ?: ""

    fun call(js: String) = view.post { view.evaluateJavascript(js, null) }

    fun download(url: String): String = runCatching {
        require(url.startsWith("http://") || url.startsWith("https://")) { "Bukan file web" }
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 15000
        c.setRequestProperty("User-Agent", agent)
        c.setRequestProperty("Referer", referer)
        CookieManager.getInstance().getCookie(url)?.let { c.setRequestProperty("Cookie", it) }
        try {
            val type = c.contentType ?: ""
            if (listOf("video", "audio", "font", "image", "octet-stream").any { it in type }) {
                "File biner ($type), tidak bisa ditampilkan sebagai kode."
            } else {
                c.inputStream.bufferedReader().use { input ->
                    val buffer = CharArray(400_000)
                    var n = 0
                    while (n < buffer.size) {
                        val got = input.read(buffer, n, buffer.size - n)
                        if (got < 0) break
                        n += got
                    }
                    String(buffer, 0, n)
                }
            }
        } finally {
            c.disconnect()
        }
    }.getOrElse { "Gagal memuat: ${it.message}" }

    val bridge = object {
        @JavascriptInterface
        fun load(url: String) {
            thread { call("got(${JSONObject.quote(url)},${JSONObject.quote(download(url))})") }
        }

        @JavascriptInterface
        fun run(code: String) {
            val wrapped = "(()=>{try{return String((0,eval)(${JSONObject.quote(code)}))}catch(e){return String(e)}})()"
            page.post {
                page.evaluateJavascript(wrapped) { r -> call("out(String($r))") }
            }
        }

        @JavascriptInterface
        fun close() {
            view.post { dialog.dismiss() }
        }
    }

    view.settings.javaScriptEnabled = true
    view.addJavascriptInterface(bridge, "K")
    view.webViewClient = object : WebViewClient() {
        override fun onPageFinished(v: WebView, url: String) {
            val color = String.format("#%06X", 0xFFFFFF and accent(a))
            page.evaluateJavascript(COLLECT) { data -> call("init($data,'$color')") }
        }
    }
    view.loadUrl("file:///android_asset/inspector.html")
    dialog.setContentView(view)
    dialog.setOnDismissListener { view.destroy() }
    dialog.show()
}
