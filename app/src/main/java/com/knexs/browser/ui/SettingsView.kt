package com.knexs.browser.ui

import android.app.AlertDialog
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.knexs.browser.Strings
import com.knexs.browser.t

/**
 * Layar Pengaturan, full screen (bukan popup), diakses lewat ikon gear di menu titik 3.
 * Tema, posisi toolbar, intro, dan bahasa (ID/EN, default Inggris) ada di sini.
 */
fun showSettings(
    a: Activity,
    themeNames: List<String>,
    version: String,
    onThemeChanged: () -> Unit,
    onPositionChanged: () -> Unit,
    onIntroChanged: () -> Unit,
    onLanguageChanged: () -> Unit
) {
    val prefs = a.getSharedPreferences("knexs", Context.MODE_PRIVATE)
    val dialog = Dialog(a, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
    val density = a.resources.displayMetrics.density
    fun dp(v: Int) = (v * density).toInt()
    val color = accent(a)

    val titleView = TextView(a).apply {
        setTextColor(Color.WHITE); textSize = 17f
    }
    val header = LinearLayout(a).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(0xFF101419.toInt())
        setPadding(dp(4), dp(14), dp(18), dp(14))
    }
    header.addView(Button(a, null, android.R.attr.borderlessButtonStyle).apply {
        text = "←"; setTextColor(color); textSize = 20f; isAllCaps = false
        setOnClickListener { dialog.dismiss() }
    }, LinearLayout.LayoutParams(dp(48), dp(48)))
    header.addView(titleView, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(6) })

    val body = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(24)) }
    val scroll = ScrollView(a).apply { addView(body) }

    fun section(title: String) = body.addView(TextView(a).apply {
        text = title.uppercase(); setTextColor(color); textSize = 12f
        setPadding(dp(18), dp(22), dp(18), dp(8))
    })

    fun divider() = body.addView(View(a).apply { setBackgroundColor(0xFF1C232B.toInt()) }, LinearLayout.LayoutParams(MATCH_PARENT, dp(1)))

    fun row(label: String, value: String, enabled: Boolean = true, onClick: () -> Unit) {
        val r = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            if (enabled) {
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
            }
        }
        r.addView(TextView(a).apply { text = label; setTextColor(Color.WHITE); textSize = 15f },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        r.addView(TextView(a).apply { text = value; setTextColor(if (enabled) color else 0xFF8A97A6.toInt()); textSize = 14f })
        body.addView(r)
    }

    fun choice(title: String, options: List<String>, selected: Int, onPick: (Int) -> Unit) {
        AlertDialog.Builder(a).setTitle(title)
            .setSingleChoiceItems(options.toTypedArray(), selected) { d, i -> d.dismiss(); onPick(i) }
            .styled()
    }

    fun refresh() {
        titleView.text = t(a, "settings_title")
        body.removeAllViews()
        val intro = prefs.getBoolean("intro", true)
        val themeIndex = prefs.getInt("theme", 0)
        val posIndex = prefs.getInt("toolbar", 0)
        val lang = Strings.lang(a)
        val positionNames = listOf(t(a, "pos_top"), t(a, "pos_side"), t(a, "pos_bottom"))

        section(t(a, "settings_display"))
        row(t(a, "settings_theme"), themeNames[themeIndex]) {
            choice(t(a, "settings_theme"), themeNames, themeIndex) { i ->
                prefs.edit().putInt("theme", i).apply(); onThemeChanged(); refresh()
            }
        }
        divider()
        row(t(a, "settings_toolbar_pos"), positionNames[posIndex]) {
            choice(t(a, "settings_toolbar_pos"), positionNames, posIndex) { i ->
                prefs.edit().putInt("toolbar", i).apply(); onPositionChanged(); refresh()
            }
        }
        divider()
        row(t(a, "settings_intro"), if (intro) t(a, "on") else t(a, "off")) {
            prefs.edit().putBoolean("intro", !intro).apply(); onIntroChanged(); refresh()
        }

        section(t(a, "settings_language"))
        val langs = listOf("en" to "English", "id" to "Indonesia")
        row(t(a, "settings_language"), langs.first { it.first == lang }.second) {
            choice(t(a, "settings_language"), langs.map { it.second }, langs.indexOfFirst { it.first == lang }) { i ->
                prefs.edit().putString("lang", langs[i].first).apply(); onLanguageChanged(); refresh()
            }
        }

        section(t(a, "settings_about"))
        row(t(a, "settings_version"), version, enabled = false) {}
        divider()
        row(t(a, "settings_license"), "") {
            AlertDialog.Builder(a).setTitle(t(a, "settings_license"))
                .setMessage(t(a, "settings_license_text"))
                .setPositiveButton(t(a, "close"), null).styled()
        }
    }
    refresh()

    val root = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(0xFF05070A.toInt())
        addView(header, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
    }
    dialog.setContentView(root)
    dialog.window?.setLayout(MATCH_PARENT, MATCH_PARENT)
    dialog.show()
}
