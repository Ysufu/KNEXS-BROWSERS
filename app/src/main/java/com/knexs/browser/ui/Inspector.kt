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

// Nangkep console.log/warn/error/info dan error JS halaman, dikirim ke K_CONSOLE.
// Catatan jujur: cuma aktif dari saat Inspector dibuka sampai halaman di-reload/navigasi lagi.
private const val CONSOLE_PATCH = """(function(){
  if(window.__knexsConsolePatched) return;
  window.__knexsConsolePatched = true;
  ['log','warn','error','info'].forEach(function(m){
    var orig = console[m];
    console[m] = function(){
      try{
        var parts = Array.prototype.map.call(arguments, function(a){
          try{ return typeof a==='object' ? JSON.stringify(a) : String(a) }catch(e){ return String(a) }
        });
        window.K_CONSOLE && window.K_CONSOLE.log(m, parts.join(' '));
      }catch(e){}
      orig.apply(console, arguments);
    };
  });
  window.addEventListener('error', function(e){
    try{ window.K_CONSOLE && window.K_CONSOLE.log('error', e.message+' ('+(e.filename||'')+':'+(e.lineno||0)+')'); }catch(ex){}
  });
})();"""

/** Inspector ala DevTools: Elements (+edit HTML & CSS kustom), Sources, Console (+log halaman), Network, Storage. */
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
        fun getHtml(selector: String) {
            page.post {
                val js = "(()=>{try{var e=document.querySelector(${JSONObject.quote(selector)});return e?e.outerHTML:null}catch(err){return 'ERR:'+err}})()"
                page.evaluateJavascript(js) { raw -> call("gotHtml(${JSONObject.quote(selector)}, $raw)") }
            }
        }

        @JavascriptInterface
        fun setHtml(selector: String, html: String) {
            page.post {
                val js = "(()=>{try{var e=document.querySelector(${JSONObject.quote(selector)});if(!e)return 'notfound';e.outerHTML=${JSONObject.quote(html)};return 'ok'}catch(err){return 'ERR:'+String(err)}})()"
                page.evaluateJavascript(js) { raw -> call("setHtmlDone($raw)") }
            }
        }

        @JavascriptInterface
        fun setCss(css: String) {
            page.post {
                val js = "(()=>{var s=document.getElementById('knexs-style');if(!s){s=document.createElement('style');s.id='knexs-style';document.head.appendChild(s);}s.textContent=${JSONObject.quote(css)};return 'ok'})()"
                page.evaluateJavascript(js) { raw -> call("setCssDone($raw)") }
            }
        }

        @JavascriptInterface
        fun close() {
            view.post { dialog.dismiss() }
        }
    }

    val consoleBridge = object {
        @JavascriptInterface
        fun log(type: String, msg: String) {
            call("pageLog(${JSONObject.quote(type)}, ${JSONObject.quote(msg)})")
        }
    }

    view.settings.javaScriptEnabled = true
    view.addJavascriptInterface(bridge, "K")
    view.webViewClient = object : WebViewClient() {
        override fun onPageFinished(v: WebView, url: String) {
            val color = String.format("#%06X", 0xFFFFFF and accent(a))
            page.addJavascriptInterface(consoleBridge, "K_CONSOLE")
            page.evaluateJavascript(CONSOLE_PATCH, null)
            page.evaluateJavascript(COLLECT) { data -> call("init($data,'$color')") }
        }
    }
    view.loadUrl("file:///android_asset/inspector.html")
    dialog.setContentView(view)
    dialog.setOnDismissListener { view.destroy() }
    dialog.show()
}
