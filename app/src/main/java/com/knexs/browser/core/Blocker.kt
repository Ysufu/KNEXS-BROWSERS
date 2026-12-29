package com.knexs.browser.core

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

object Blocker {
    private val hosts: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private lateinit var p: SharedPreferences
    val ads = AtomicInteger()
    val trackers = AtomicInteger()
    private val trackerWords = Regex("analytic|track|metric|telemetry|pixel|stats")

    var enabled: Boolean
        get() = p.getBoolean("enabled", true)
        set(v) = p.edit().putBoolean("enabled", v).apply()

    fun load(context: Context) {
        p = context.getSharedPreferences("blocker", Context.MODE_PRIVATE)
        if (hosts.isNotEmpty()) return
        Thread {
            runCatching {
                context.assets.open("hosts.txt").bufferedReader().useLines { lines ->
                    lines.filter { it.startsWith("0.0.0.0 ") }.forEach { hosts.add(it.split(' ')[1]) }
                }
            }
        }.start()
    }

    fun list(key: String): Set<String> = p.getStringSet(key, emptySet())!!.toSet()

    fun toggle(key: String, domain: String) {
        val now = list(key)
        p.edit().putStringSet(key, if (domain in now) now - domain else now + domain).apply()
    }

    fun active(site: String?): Boolean = enabled && (site == null || site !in list("allow"))

    fun isBlocked(url: Uri, site: String? = null): Boolean {
        val full = url.host ?: return false
        if (!active(site)) return false
        val mine = list("block")
        var host: String = full
        while ('.' in host) {
            if (host in hosts || host in mine) {
                if (trackerWords.containsMatchIn(full)) trackers.incrementAndGet() else ads.incrementAndGet()
                return true
            }
            host = host.substringAfter('.')
        }
        return false
    }

    /** Sembunyikan kotak iklan yang umum (filter kosmetik dasar). */
    const val COSMETIC = "(function(){var s=document.createElement('style');" +
        "s.textContent='ins.adsbygoogle,[id^=\\\"div-gpt-ad\\\"],[id^=\\\"google_ads\\\"],.ad-banner,.adsbox,.ad-container{display:none!important}';" +
        "document.documentElement.appendChild(s)})()"
}
