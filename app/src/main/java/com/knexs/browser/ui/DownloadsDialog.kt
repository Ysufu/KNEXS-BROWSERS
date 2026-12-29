package com.knexs.browser.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.knexs.browser.core.download.Downloader

private fun mb(b: Long) = "%.1f MB".format(b / 1048576.0)

private fun describe(t: Downloader.Task): String {
    var s = "${t.name}\n${t.status}  "
    s += if (t.size > 0) "${t.done * 100 / t.size}% dari ${mb(t.size)}" else mb(t.done)
    if (t.speed > 0) {
        s += "  ${mb(t.speed)}/s"
        if (t.size > 0) s += "  sisa ${(t.size - t.done) / t.speed} dtk"
    }
    if (t.status == "Gagal") s += "\n${t.error}"
    return s
}

private fun actions(a: Activity, t: Downloader.Task) {
    val first = when (t.status) {
        "Selesai" -> "Buka"
        "Jeda", "Gagal" -> "Lanjutkan"
        else -> "Jeda"
    }
    AlertDialog.Builder(a).setTitle(t.name).setItems(arrayOf(first, "Hapus dari daftar")) { _, i ->
        when {
            i == 1 -> Downloader.remove(t)
            first == "Lanjutkan" -> Downloader.resume(t)
            first == "Jeda" -> Downloader.pause(t)
            else -> runCatching {
                a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(t.uri)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            }.onFailure { Toast.makeText(a, "Tidak ada app untuk membuka file ini", Toast.LENGTH_SHORT).show() }
        }
    }.show()
}

fun showDownloads(a: Activity) {
    val list = LinearLayout(a)
    list.orientation = LinearLayout.VERTICAL
    list.setPadding(48, 24, 48, 24)
    val scroll = ScrollView(a)
    scroll.addView(list)
    val dialog = AlertDialog.Builder(a).setTitle("Download").setView(scroll).setPositiveButton("Tutup", null).create()
    val handler = Handler(Looper.getMainLooper())
    val tick = object : Runnable {
        override fun run() {
            val items = Downloader.tasks.toList()
            dialog.setTitle(if (items.isEmpty()) "Belum ada download" else "Download")
            if (list.childCount != items.size) {
                list.removeAllViews()
                repeat(items.size) { list.addView(TextView(a).apply { setPadding(0, 24, 0, 24) }) }
            }
            items.forEachIndexed { i, t ->
                val row = list.getChildAt(i) as TextView
                row.text = describe(t)
                row.setOnClickListener { actions(a, t) }
            }
            handler.postDelayed(this, 1000)
        }
    }
    dialog.setOnDismissListener { handler.removeCallbacks(tick) }
    dialog.show()
    tick.run()
}
