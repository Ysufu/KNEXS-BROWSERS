package com.knexs.browser.ui

import android.app.Activity
import android.app.AlertDialog
import android.webkit.WebView
import org.json.JSONTokener

/** Inspector sederhana: source, daftar resource, storage halaman aktif. */
fun showInspector(a: Activity, w: WebView) {
    val names = arrayOf("Source halaman", "Network (resource dimuat)", "Cookie & storage")
    val scripts = arrayOf(
        "document.documentElement.outerHTML.slice(0,100000)",
        "performance.getEntriesByType('resource').map(e=>e.initiatorType+' '+Math.round(e.duration)+'ms\\n'+e.name).join('\\n\\n')",
        "(()=>{try{return 'Cookie:\\n'+document.cookie+'\\n\\nlocalStorage:\\n'+JSON.stringify(localStorage)}catch(e){return String(e)}})()"
    )
    AlertDialog.Builder(a).setTitle("Inspector").setItems(names) { _, i ->
        w.evaluateJavascript(scripts[i]) { raw ->
            val text = runCatching { JSONTokener(raw).nextValue().toString() }.getOrDefault(raw)
            AlertDialog.Builder(a).setTitle(names[i]).setMessage(text.ifBlank { "Kosong" })
                .setPositiveButton("Tutup", null).styled()
        }
    }.styled()
}
