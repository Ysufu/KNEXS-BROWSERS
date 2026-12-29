package com.knexs.browser.core

import android.content.Context
import android.net.Uri
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

object Blocker {
    private val hosts: MutableSet<String> = ConcurrentHashMap.newKeySet()
    @Volatile var enabled = true
    val count = AtomicInteger()

    fun load(context: Context) {
        if (hosts.isNotEmpty()) return
        Thread {
            runCatching {
                context.assets.open("hosts.txt").bufferedReader().useLines { lines ->
                    lines.filter { it.startsWith("0.0.0.0 ") }.forEach { hosts.add(it.split(' ')[1]) }
                }
            }
        }.start()
    }

    fun isBlocked(url: Uri): Boolean {
        var host = url.host ?: return false
        while (enabled && '.' in host) {
            if (host in hosts) {
                count.incrementAndGet()
                return true
            }
            host = host.substringAfter('.')
        }
        return false
    }
}
