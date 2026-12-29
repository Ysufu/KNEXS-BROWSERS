package com.knexs.browser.core.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.knexs.browser.ui.accent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.knexs.browser.MainActivity

/** Menjaga download tetap jalan saat app di background, dengan notifikasi progres. */
class DownloadService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            val active = Downloader.tasks.any { it.busy || (it.status == "Antre" && Downloader.allowed()) }
            if (!active) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return
            }
            getSystemService(NotificationManager::class.java).notify(ID, progress())
            handler.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Downloader.init(applicationContext)
        channel(this)
        startForeground(ID, progress())
        if (intent?.action == PAUSE) Downloader.pauseAll()
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, 1000)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    private fun progress(): Notification {
        val running = Downloader.tasks.filter { it.status == "Jalan" }
        val known = running.filter { it.size > 0 }
        val total = known.sumOf { it.size }
        val segs = running.sumOf { it.segTotal }
        val percent = if (total > 0) (known.sumOf { it.done } * 100 / total).toInt()
            else if (segs > 0) running.sumOf { it.segDone } * 100 / segs else 0
        val speed = running.sumOf { it.speed } / 1024
        val pause = PendingIntent.getService(
            this, 1, Intent(this, DownloadService::class.java).setAction(PAUSE), PendingIntent.FLAG_IMMUTABLE
        )
        val names = running.joinToString("\n") { "• ${it.name}" }
        return Notification.Builder(this, CHANNEL)
            .setStyle(Notification.BigTextStyle().bigText("$speed KB/s\n$names"))
            .setColor(accent(this))
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Mengunduh ${running.size} file • $percent%")
            .setContentText("$percent%  $speed KB/s")
            .setProgress(100, percent, total <= 0 && segs == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open(this))
            .addAction(Notification.Action.Builder(null, "Jeda semua", pause).build())
            .build()
    }

    companion object {
        private const val CHANNEL = "download"
        private const val PAUSE = "com.knexs.browser.PAUSE_ALL"
        private const val ID = 1

        fun start(c: Context) {
            // bisa ditolak Android kalau app sedang di background; download tetap dicoba
            runCatching { c.startForegroundService(Intent(c, DownloadService::class.java)) }
        }

        fun result(c: Context, title: String, name: String, uri: String = "") {
            val view = if (uri.isEmpty()) open(c) else PendingIntent.getActivity(
                c, name.hashCode(),
                Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                PendingIntent.FLAG_IMMUTABLE
            )
            channel(c)
            val n = Notification.Builder(c, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(title)
                .setContentText(name)
                .setContentIntent(view)
                .setSubText(if (uri.isEmpty()) "Ketuk untuk cek" else "Ketuk untuk memutar")
                .setAutoCancel(true)
                .build()
            c.getSystemService(NotificationManager::class.java).notify(name.hashCode(), n)
        }

        private fun channel(c: Context) {
            c.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, "Download", NotificationManager.IMPORTANCE_LOW)
            )
        }

        private fun open(c: Context): PendingIntent = PendingIntent.getActivity(
            c, 0,
            Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
    }
}
