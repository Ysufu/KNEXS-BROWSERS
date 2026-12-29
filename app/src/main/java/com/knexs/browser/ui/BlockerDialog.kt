package com.knexs.browser.ui

import android.app.Activity
import android.app.AlertDialog
import android.net.Uri
import android.widget.EditText
import com.knexs.browser.core.Blocker

fun showBlocker(a: Activity, url: String?, reload: () -> Unit) {
    val site = url?.takeIf { it.startsWith("http") }?.let { Uri.parse(it).host }
    val items = mutableListOf(
        "Pemblokir: ${if (Blocker.enabled) "ON" else "OFF"}",
        "Tambah domain ke daftar blokir",
        "Kelola daftar blokirku (${Blocker.list("block").size})",
        "Kelola situs yang diizinkan (${Blocker.list("allow").size})"
    )
    if (site != null) items.add(if (site in Blocker.list("allow")) "Lindungi lagi $site" else "Izinkan iklan di $site")
    AlertDialog.Builder(a)
        .setTitle("${Blocker.ads.get()} iklan • ${Blocker.trackers.get()} pelacak diblokir")
        .setItems(items.toTypedArray()) { _, i ->
            when (i) {
                0 -> { Blocker.enabled = !Blocker.enabled; reload() }
                1 -> addDomain(a, reload)
                2 -> manage(a, "block", "Ketuk untuk hapus", reload)
                3 -> manage(a, "allow", "Ketuk untuk hapus", reload)
                else -> { Blocker.toggle("allow", site!!); reload() }
            }
        }.styled()
}

private fun addDomain(a: Activity, reload: () -> Unit) {
    val input = EditText(a).apply { hint = "contoh: ads.situs.com"; setSingleLine() }
    AlertDialog.Builder(a).setTitle("Blokir domain").setView(input)
        .setPositiveButton("Blokir") { _, _ ->
            val d = input.text.toString().trim().lowercase().substringAfter("://").substringBefore('/')
            if ('.' in d && d !in Blocker.list("block")) Blocker.toggle("block", d)
            reload()
        }.styled()
}

private fun manage(a: Activity, key: String, title: String, reload: () -> Unit) {
    val list = Blocker.list(key).sorted()
    AlertDialog.Builder(a).setTitle(if (list.isEmpty()) "Daftar masih kosong" else title)
        .setItems(list.toTypedArray()) { _, i -> Blocker.toggle(key, list[i]); reload() }
        .styled()
}
