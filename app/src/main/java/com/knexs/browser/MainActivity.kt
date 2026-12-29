package com.knexs.browser

import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import com.knexs.browser.browser.Tabs
import com.knexs.browser.core.Blocker
import com.knexs.browser.ui.IntroView
import com.knexs.browser.core.Library
import com.knexs.browser.core.download.Downloader
import com.knexs.browser.core.download.Scanner
import kotlin.concurrent.thread
import com.knexs.browser.ui.showDownloads
import com.knexs.browser.ui.styled
import com.knexs.browser.ui.showBlocker
import com.knexs.browser.ui.showInspector
import com.knexs.browser.ui.showHackBar
import android.webkit.URLUtil
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONTokener

class MainActivity : Activity() {
    private val themes = listOf(
        "Viper Teal" to "25C7B7", "Matrix Green" to "00FF88", "Cyber Blue" to "00C8FF",
        "Crimson Red" to "FF3355", "Tactical Yellow" to "FFD000"
    )
    private val prefs by lazy { getSharedPreferences("knexs", MODE_PRIVATE) }
    private val themeIndex: Int get() = prefs.getInt("theme", 0)
    private val accent: Int get() = Color.parseColor("#" + themes[themeIndex].second)
    private val home: String get() = "file:///android_asset/home.html#" + themes[themeIndex].second

    private lateinit var tabs: Tabs
    private lateinit var address: EditText
    private lateinit var bar: ProgressBar
    private val buttons = mutableListOf<Button>()
    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var toolbar: LinearLayout
    private lateinit var box: FrameLayout
    private lateinit var homeButton: Button
    private lateinit var searchButton: Button
    private lateinit var mediaButton: Button
    private lateinit var tabButton: Button
    private lateinit var menuButton: Button
    private val positions = arrayOf("Atas", "Pinggir kiri", "Bawah")
    private val position: Int get() = prefs.getInt("toolbar", 0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Blocker.load(applicationContext)
        Library.init(applicationContext)
        Downloader.init(applicationContext)

        address = EditText(this).apply {
            hint = "Cari atau ketik URL"
            setSingleLine()
            textSize = 15f
            imeOptions = EditorInfo.IME_ACTION_GO
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSelectAllOnFocus(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setPadding(dp(16), 0, dp(16), 0)
            setOnEditorActionListener { _, _, _ -> go(); true }
        }
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)

        fun button(label: String, action: () -> Unit) = Button(this, null, android.R.attr.borderlessButtonStyle).apply {
            text = label
            textSize = 20f
            isAllCaps = false
            minWidth = 0
            minimumWidth = 0
            setPadding(0, 0, 0, 0)
            setOnClickListener { action() }
            buttons.add(this)
        }
        homeButton = button("⌂") { tabs.load(home) }
        searchButton = button("⌕") { openSearch() }
        mediaButton = button("⇩") { showMedia() }
        tabButton = button("1") { showTabs() }
        tabButton.textSize = 13f
        menuButton = button("⋮") { showMenu() }

        box = FrameLayout(this)
        toolbar = LinearLayout(this)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root = LinearLayout(this).apply {
            setBackgroundColor(0xFF05070A.toInt())
            isFocusableInTouchMode = true
        }
        val screen = FrameLayout(this)
        screen.addView(root)
        setContentView(screen)
        arrange()

        tabs = Tabs(this, box, ::refresh)
        applyTheme()
        tabs.add(home)

        if (prefs.getBoolean("intro", true) && ValueAnimator.areAnimatorsEnabled()) {
            screen.addView(IntroView(this, accent) { screen.removeView(it) })
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun pill(radius: Int, fill: Int, line: Int = 0) = GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(fill)
        if (line != 0) setStroke(dp(2), line)
    }

    // susun ulang toolbar sesuai posisi pilihan user
    private fun arrange() {
        val side = position == 1
        listOf(address, bar, homeButton, searchButton, mediaButton, tabButton, menuButton, box, toolbar, content)
            .forEach { (it.parent as? ViewGroup)?.removeView(it) }
        root.orientation = if (side) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        toolbar.orientation = if (side) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        toolbar.gravity = Gravity.CENTER
        toolbar.setBackgroundColor(0xFF101419.toInt())
        toolbar.setPadding(dp(4), dp(6), dp(4), dp(6))

        fun icon(v: View) = toolbar.addView(v, LinearLayout.LayoutParams(dp(44), dp(44)))
        icon(homeButton)
        if (side) icon(searchButton)
        else toolbar.addView(address, LinearLayout.LayoutParams(0, dp(44), 1f))
        icon(mediaButton)
        toolbar.addView(tabButton, LinearLayout.LayoutParams(dp(28), dp(28)).apply { setMargins(dp(8), dp(8), dp(8), dp(8)) })
        icon(menuButton)

        val progress = LinearLayout.LayoutParams(MATCH_PARENT, dp(3))
        val page = LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)
        if (side) {
            // mode kiri: kolom URL muncul di atas halaman saat tombol cari ditekan
            address.visibility = View.GONE
            content.addView(address, LinearLayout.LayoutParams(MATCH_PARENT, dp(44)).apply { setMargins(dp(6), dp(6), dp(6), dp(6)) })
        } else address.visibility = View.VISIBLE
        if (position == 2) {
            content.addView(box, page)
            content.addView(bar, progress)
        } else {
            content.addView(bar, progress)
            content.addView(box, page)
        }

        val main = if (side) LinearLayout.LayoutParams(0, MATCH_PARENT, 1f) else LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)
        val strip = if (side) LinearLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT) else LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        if (position == 2) {
            root.addView(content, main)
            root.addView(toolbar, strip)
        } else {
            root.addView(toolbar, strip)
            root.addView(content, main)
        }
    }

    private fun openSearch() {
        if (address.visibility == View.VISIBLE) return closeSearch()
        address.visibility = View.VISIBLE
        address.requestFocus()
        address.selectAll()
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(address, 0)
    }

    private fun closeSearch() {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(address.windowToken, 0)
        address.clearFocus()
        if (position == 1) address.visibility = View.GONE
    }

    private fun choosePosition() {
        AlertDialog.Builder(this)
            .setTitle("Posisi toolbar")
            .setSingleChoiceItems(positions, position) { dialog, i ->
                closeSearch()
                prefs.edit().putInt("toolbar", i).apply()
                arrange()
                refresh()
                dialog.dismiss()
            }
            .styled()
    }

    private fun go() {
        val t = address.text.toString().trim()
        if (t.isEmpty()) return
        val url = when {
            t.startsWith("http://") || t.startsWith("https://") -> t
            '.' in t && ' ' !in t -> "https://$t"
            else -> "https://www.google.com/search?q=" + Uri.encode(t)
        }
        closeSearch()
        tabs.current.requestFocus()
        tabs.load(url)
    }

    private fun refresh() {
        val w = tabs.current
        if (!address.isFocused) address.setText(w.url?.takeUnless { it.startsWith("file:") } ?: "")
        bar.progress = w.progress
        bar.visibility = if (w.progress < 100) View.VISIBLE else View.INVISIBLE
        tabButton.text = "${tabs.list.size}"
        val n = tabs.found(w).size
        mediaButton.text = if (n > 0) "⇩$n" else "⇩"
    }

    private fun applyTheme() {
        buttons.forEach { it.setTextColor(accent) }
        bar.progressTintList = ColorStateList.valueOf(accent)
        address.background = pill(22, 0xFF1C232B.toInt())
        tabButton.background = pill(6, Color.TRANSPARENT, accent)
    }

    private fun showTabs() {
        val items = tabs.list.mapIndexed { i, w ->
            (if (i == tabs.index) "● " else "") + (w.title ?: "Tab ${i + 1}")
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Tab")
            .setItems(items) { _, i -> tabs.select(i) }
            .setPositiveButton("Tab baru") { _, _ -> tabs.add(home) }
            .setNegativeButton("Tutup tab aktif") { _, _ -> tabs.close(home) }
            .styled()
    }

    private fun showMenu() {
        val intro = prefs.getBoolean("intro", true)
        val w = tabs.current
        val items = arrayOf(
            "Download", "Bookmark halaman ini", "Daftar bookmark", "Riwayat",
            "Tema: ${themes[themeIndex].first}",
            "Pemblokir iklan (${Blocker.ads.get() + Blocker.trackers.get()} diblokir)",
            "Intro: ${if (intro) "ON" else "OFF"}",
            "Posisi toolbar: ${positions[position]}",
            if (w.progress < 100) "Berhenti memuat" else "Muat ulang",
            "Maju",
            "Inspector",
            "HackBar"
        )
        AlertDialog.Builder(this).setItems(items) { _, i ->
            when (i) {
                0 -> showDownloads(this)
                1 -> bookmarkPage()
                2 -> showList("Bookmark", "bookmarks")
                3 -> showList("Riwayat", "history")
                4 -> {
                    prefs.edit().putInt("theme", (themeIndex + 1) % themes.size).apply()
                    applyTheme()
                    if (tabs.current.url?.startsWith("file:") == true) tabs.load(home)
                }
                5 -> showBlocker(this, w.url) { w.reload() }
                6 -> prefs.edit().putBoolean("intro", !intro).apply()
                7 -> choosePosition()
                8 -> if (w.progress < 100) w.stopLoading() else w.reload()
                9 -> if (w.canGoForward()) w.goForward()
                10 -> showInspector(this, w)
                else -> showHackBar(this, w)
            }
        }.styled()
    }

    private fun showMedia() {
        val w = tabs.current
        val js = "JSON.stringify([...document.querySelectorAll('video,video source')]" +
            ".map(e=>e.currentSrc||e.src).filter(s=>s&&s.startsWith('http')))"
        w.evaluateJavascript(js) { result ->
            runCatching {
                val a = JSONArray(JSONTokener(result).nextValue() as String)
                for (i in 0 until a.length()) tabs.found(w).add(a.getString(i))
            }
            val urls = tabs.found(w).toList()
            val headers = urls.associateWith { tabs.headers(w, it) }
            Toast.makeText(this, "Memindai video…", Toast.LENGTH_SHORT).show()
            thread {
                val videos = Scanner.scan(urls) { headers[it].orEmpty() }
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
                    AlertDialog.Builder(this)
                        .setTitle(if (videos.isEmpty()) "Video tidak ditemukan. Putar dulu videonya." else "Video di halaman ini")
                        .setItems(videos.map { it.label }.toTypedArray()) { _, i -> tabs.download(w, videos[i].url) }
                        .setPositiveButton("Daftar download") { _, _ -> showDownloads(this) }
                        .styled()
                }
            }
        }
    }

    private fun bookmarkPage() {
        val w = tabs.current
        val url = w.url ?: return
        if (!url.startsWith("http")) return
        val added = Library.toggleBookmark(w.title ?: url, url)
        Toast.makeText(this, if (added) "Bookmark disimpan" else "Bookmark dihapus", Toast.LENGTH_SHORT).show()
    }

    private fun showList(title: String, key: String) {
        val items = Library.items(key)
        val builder = AlertDialog.Builder(this)
            .setTitle(if (items.isEmpty()) "$title kosong" else title)
            .setItems(items.map { it.first }.toTypedArray()) { _, i -> tabs.load(items[i].second) }
        if (key == "history") builder.setNeutralButton("Hapus riwayat") { _, _ -> Library.clearHistory() }
        builder.styled()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            position == 1 && address.visibility == View.VISIBLE -> closeSearch()
            tabs.current.canGoBack() -> tabs.current.goBack()
            else -> super.onBackPressed()
        }
    }

    override fun onPause() {
        super.onPause()
        tabs.current.onPause()
    }

    override fun onResume() {
        super.onResume()
        tabs.current.onResume()
    }

    override fun onDestroy() {
        tabs.list.forEach { it.destroy() }
        super.onDestroy()
    }
}
