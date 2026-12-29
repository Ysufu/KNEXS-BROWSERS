package com.knexs.browser.ui

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.os.Build
import android.text.InputType
import android.webkit.URLUtil
import android.widget.EditText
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
    val waiting = t.status == "Antre" && !Downloader.allowed()
    var s = "${t.name}\n${if (waiting) "Menunggu Wi-Fi" else t.status}  "
    s += if (t.size > 0) "${t.done * 100 / t.size}% dari ${mb(t.size)}" else mb(t.done)
    if (t.segTotal > 0 && t.status != "Selesai") s += "  •  ${t.segDone * 100 / t.segTotal}% (${t.segDone}/${t.segTotal} segmen)"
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
    AlertDialog.Builder(a).setTitle(t.name).setItems(arrayOf(first, "Hapus dari daftar", "Salin detail error")) { _, i ->
        when {
            i == 2 -> {
                val info = "${t.name}\n${Uri.parse(t.url).host}${Uri.parse(t.url).path}\n${t.status}: ${t.error}"
                a.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("error", info))
            }
            i == 1 -> Downloader.remove(t)
            first == "Lanjutkan" -> Downloader.resume(t)
            first == "Jeda" -> Downloader.pause(t)
            else -> runCatching {
                a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(t.uri)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            }.onFailure { Toast.makeText(a, "Tidak ada app untuk membuka file ini", Toast.LENGTH_SHORT).show() }
        }
    }.styled()
}

fun askNotification(a: Activity) {
    if (Build.VERSION.SDK_INT >= 33 &&
        a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) a.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
}

private fun options(a: Activity) {
    val limit = if (Downloader.limitKb == 0) "Tanpa batas" else "${Downloader.limitKb} KB/s"
    val items = arrayOf(
        "Tambah banyak URL", "Jeda semua", "Lanjutkan semua",
        "Koneksi per file: ${Downloader.connections}",
        "Unduhan bersamaan: ${Downloader.maxActive}",
        "Batas kecepatan: $limit",
        "Hanya Wi-Fi: ${if (Downloader.wifiOnly) "ON" else "OFF"}"
    )
    AlertDialog.Builder(a).setTitle("Opsi download").setItems(items) { _, i ->
        when (i) {
            0 -> batch(a)
            1 -> Downloader.pauseAll()
            2 -> Downloader.resumeAll()
            3 -> Downloader.connections = next(listOf(1, 4, 8, 16), Downloader.connections)
            4 -> Downloader.maxActive = next(listOf(1, 2, 3, 5), Downloader.maxActive)
            5 -> Downloader.limitKb = next(listOf(0, 256, 512, 1024, 2048), Downloader.limitKb)
            6 -> Downloader.wifiOnly = !Downloader.wifiOnly
        }
        if (i >= 3) options(a)
    }.styled()
}

private fun next(values: List<Int>, now: Int) = values[(values.indexOf(now) + 1) % values.size]

private fun batch(a: Activity) {
    val input = EditText(a).apply {
        hint = "Satu URL per baris"
        minLines = 5
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_VARIATION_URI
    }
    AlertDialog.Builder(a).setTitle("Tambah banyak URL").setView(input)
        .setPositiveButton("Unduh") { _, _ ->
            askNotification(a)
            val added = input.text.toString().lines().map { it.trim() }
                .filter { it.startsWith("http://") || it.startsWith("https://") }
                .filterNot { it.substringBefore('?').endsWith(".m3u8", true) || it.substringBefore('?').endsWith(".mpd", true) }
                .count { Downloader.add(it, URLUtil.guessFileName(it, null, null), emptyMap()) }
            Toast.makeText(a, "$added file masuk antrean", Toast.LENGTH_SHORT).show()
        }
        .setNegativeButton("Batal", null)
        .styled()
}

fun showDownloads(a: Activity) {
    val list = LinearLayout(a)
    list.orientation = LinearLayout.VERTICAL
    list.setPadding(48, 24, 48, 24)
    val scroll = ScrollView(a)
    scroll.addView(list)
    val dialog = AlertDialog.Builder(a).setTitle("Download").setView(scroll).setPositiveButton("Tutup", null)
        .setNeutralButton("Opsi") { _, _ -> options(a) }.create()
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
    dialog.window?.setBackgroundDrawableResource(android.R.color.background_dark)
    tick.run()
}
