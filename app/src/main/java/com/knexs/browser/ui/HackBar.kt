package com.knexs.browser.ui

import android.app.Activity
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.Toast
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest

private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }

/** HackBar: encode/decode, hash, marker payload, dan edit parameter URL. Buat tes situs sendiri / yang berizin. */
fun showHackBar(a: Activity, page: WebView) {
    val view = WebView(a)
    val dialog = Dialog(a, android.R.style.Theme_Black_NoTitleBar)

    val bridge = object {
        @JavascriptInterface fun urlEncode(s: String) = runCatching { URLEncoder.encode(s, "UTF-8") }.getOrDefault("Error")
        @JavascriptInterface fun urlDecode(s: String) = runCatching { URLDecoder.decode(s, "UTF-8") }.getOrDefault("Error: bukan URL-encoded yang valid")
        @JavascriptInterface fun b64Encode(s: String) = Base64.encodeToString(s.toByteArray(), Base64.NO_WRAP)
        @JavascriptInterface fun b64Decode(s: String) = runCatching { String(Base64.decode(s.trim(), Base64.DEFAULT)) }.getOrDefault("Error: bukan Base64 yang valid")
        @JavascriptInterface fun hexEncode(s: String) = hex(s.toByteArray())
        @JavascriptInterface fun hexDecode(s: String) = runCatching {
            val clean = s.replace(Regex("[^0-9a-fA-F]"), "")
            String(ByteArray(clean.length / 2) { clean.substring(it * 2, it * 2 + 2).toInt(16).toByte() })
        }.getOrDefault("Error: bukan hex yang valid")
        @JavascriptInterface fun htmlEncode(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&#39;")
        @JavascriptInterface fun htmlDecode(s: String) = s.replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&")
        @JavascriptInterface fun hash(s: String): String {
            val b = s.toByteArray()
            fun d(algo: String) = hex(MessageDigest.getInstance(algo).digest(b))
            return "MD5\n${d("MD5")}\n\nSHA-1\n${d("SHA-1")}\n\nSHA-256\n${d("SHA-256")}"
        }
        @JavascriptInterface fun currentUrl(): String = page.url ?: "about:blank"
        @JavascriptInterface fun load(url: String) {
            page.post { page.loadUrl(url) }
            view.post { dialog.dismiss() }
        }
        @JavascriptInterface fun copy(text: String) {
            view.post {
                val cm = a.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("knexs", text))
                Toast.makeText(a, "Disalin", Toast.LENGTH_SHORT).show()
            }
        }
        @JavascriptInterface fun close() { view.post { dialog.dismiss() } }
    }

    view.settings.javaScriptEnabled = true
    view.addJavascriptInterface(bridge, "HB")
    val color = String.format("#%06X", 0xFFFFFF and accent(a))
    view.webViewClient = object : android.webkit.WebViewClient() {
        override fun onPageFinished(v: WebView, url: String) { v.evaluateJavascript("init('$color')", null) }
    }
    view.loadUrl("file:///android_asset/hackbar.html")
    dialog.setContentView(view)
    dialog.setOnDismissListener { view.destroy() }
    dialog.show()
}
