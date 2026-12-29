package com.knexs.browser.core

import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.concurrent.thread

/**
 * Berita trending dari RSS Google News, sesuai bahasa/wilayah perangkat. Tanpa API key.
 * Catatan jujur: butuh internet; kalau gagal (situs berubah format, tidak ada koneksi), daftar cuma kosong, tidak nge-crash.
 */
object Trending {
    var items: List<Pair<String, String>> = emptyList()
        private set

    fun refresh(onDone: () -> Unit) {
        thread {
            runCatching {
                val lang = Locale.getDefault().language.ifBlank { "en" }
                val country = Locale.getDefault().country.ifBlank { "US" }
                val url = "https://news.google.com/rss?hl=$lang&gl=$country&ceid=$country:$lang"
                val c = URL(url).openConnection() as HttpURLConnection
                c.connectTimeout = 8000
                c.readTimeout = 10000
                c.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) KNEXS")
                val doc = c.inputStream.use { DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it) }
                c.disconnect()
                val nodes = doc.getElementsByTagName("item")
                (0 until minOf(nodes.length, 10)).mapNotNull { i ->
                    val n = nodes.item(i)
                    var title = ""
                    var link = ""
                    for (j in 0 until n.childNodes.length) {
                        val c2 = n.childNodes.item(j)
                        if (c2.nodeName == "title") title = c2.textContent ?: ""
                        if (c2.nodeName == "link") link = c2.textContent ?: ""
                    }
                    if (title.isBlank() || link.isBlank()) null else title to link
                }
            }.onSuccess { items = it }
            onDone()
        }
    }
}
