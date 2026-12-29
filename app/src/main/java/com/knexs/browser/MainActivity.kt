package com.knexs.browser

import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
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
import com.knexs.browser.ui.showDownloads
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Blocker.load(applicationContext)
        Library.init(applicationContext)
        Downloader.init(applicationContext)

        address = EditText(this).apply {
            hint = "Cari atau ketik URL"
            setSingleLine()
            imeOptions = EditorInfo.IME_ACTION_GO
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSelectAllOnFocus(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setOnEditorActionListener { _, _, _ -> go(); true }
        }
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)

        val nav = LinearLayout(this)
        fun button(label: String, action: () -> Unit) {
            val b = Button(this, null, android.R.attr.borderlessButtonStyle)
            b.text = label
            b.textSize = 20f
            b.isAllCaps = false
            b.setPadding(0, b.paddingTop, 0, b.paddingBottom)
            b.setOnClickListener { action() }
            nav.addView(b, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            buttons.add(b)
        }
        button("‹") { if (tabs.current.canGoBack()) tabs.current.goBack() }
        button("›") { if (tabs.current.canGoForward()) tabs.current.goForward() }
        button("⟳") { if (tabs.current.progress < 100) tabs.current.stopLoading() else tabs.current.reload() }
        button("⌂") { tabs.load(home) }
        button("[1]") { showTabs() }
        button("⇩") { showMedia() }
        button("⋮") { showMenu() }

        val box = FrameLayout(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF05070A.toInt())
            isFocusableInTouchMode = true
            addView(address)
            addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, 8))
            addView(box, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(nav)
        }
        val screen = FrameLayout(this)
        screen.addView(root)
        setContentView(screen)

        tabs = Tabs(this, box, ::refresh)
        applyTheme()
        tabs.add(home)

        if (prefs.getBoolean("intro", true) && ValueAnimator.areAnimatorsEnabled()) {
            screen.addView(IntroView(this, accent) { screen.removeView(it) })
        }
    }

    private fun go() {
        val t = address.text.toString().trim()
        if (t.isEmpty()) return
        val url = when {
            t.startsWith("http://") || t.startsWith("https://") -> t
            '.' in t && ' ' !in t -> "https://$t"
            else -> "https://www.google.com/search?q=" + Uri.encode(t)
        }
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(address.windowToken, 0)
        tabs.current.requestFocus()
        tabs.load(url)
    }

    private fun refresh() {
        val w = tabs.current
        if (!address.isFocused) address.setText(w.url?.takeUnless { it.startsWith("file:") } ?: "")
        bar.progress = w.progress
        bar.visibility = if (w.progress < 100) View.VISIBLE else View.INVISIBLE
        buttons[2].text = if (w.progress < 100) "✕" else "⟳"
        buttons[4].text = "[${tabs.list.size}]"
        val n = tabs.found(w).size
        buttons[5].text = if (n > 0) "⇩$n" else "⇩"
    }

    private fun applyTheme() {
        buttons.forEach { it.setTextColor(accent) }
        bar.progressTintList = ColorStateList.valueOf(accent)
        address.backgroundTintList = ColorStateList.valueOf(accent)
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
            .show()
    }

    private fun showMenu() {
        val intro = prefs.getBoolean("intro", true)
        val items = arrayOf(
            "Download", "Bookmark halaman ini", "Daftar bookmark", "Riwayat",
            "Tema: ${themes[themeIndex].first}",
            "Blokir iklan: ${if (Blocker.enabled) "ON" else "OFF"} (${Blocker.count.get()} diblokir)",
            "Intro: ${if (intro) "ON" else "OFF"}"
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
                5 -> {
                    Blocker.enabled = !Blocker.enabled
                    tabs.current.reload()
                }
                else -> prefs.edit().putBoolean("intro", !intro).apply()
            }
        }.show()
    }

    private fun showMedia() {
        val w = tabs.current
        val js = "JSON.stringify([...document.querySelectorAll('video,audio,source')]" +
            ".map(e=>e.currentSrc||e.src).filter(s=>s&&s.startsWith('http')))"
        w.evaluateJavascript(js) { result ->
            runCatching {
                val a = JSONArray(JSONTokener(result).nextValue() as String)
                for (i in 0 until a.length()) tabs.found(w).add(a.getString(i))
            }
            val urls = tabs.found(w).toList()
            val names = urls.map { URLUtil.guessFileName(it, null, null) }.toTypedArray()
            AlertDialog.Builder(this)
                .setTitle(if (urls.isEmpty()) "Belum ada media. Putar videonya dulu." else "Media di halaman ini")
                .setItems(names) { _, i -> tabs.download(w, urls[i]) }
                .setPositiveButton("Daftar download") { _, _ -> showDownloads(this) }
                .show()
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
        builder.show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (tabs.current.canGoBack()) tabs.current.goBack() else super.onBackPressed()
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
