package com.knexs.browser

import android.content.Context

/**
 * Teks UI dua bahasa. Baru mencakup toolbar, menu titik 3, tab, dan layar Pengaturan —
 * dialog lain (Download, Pemblokir, Inspector, HackBar) masih bahasa Indonesia saja (belum ikut setting ini).
 * Default bahasa: Inggris.
 */
object Strings {
    private val EN = mapOf(
        "search_hint" to "Search or type URL",
        "menu_download" to "Downloads",
        "menu_bookmark_add" to "Bookmark this page",
        "menu_bookmark_list" to "Bookmarks",
        "menu_history" to "History",
        "menu_blocker" to "Ad blocker (%d blocked)",
        "menu_reload" to "Reload",
        "menu_stop" to "Stop loading",
        "menu_forward" to "Forward",
        "menu_inspector" to "Inspector",
        "menu_hackbar" to "HackBar",
        "menu_translate" to "Translate page",
        "menu_settings" to "⚙ Settings",
        "tabs_title" to "Tabs",
        "tabs_new" to "New tab",
        "tabs_close" to "Close current tab",
        "settings_title" to "Settings",
        "settings_display" to "Display",
        "settings_theme" to "Theme",
        "settings_toolbar_pos" to "Toolbar position",
        "settings_intro" to "Intro animation",
        "settings_language" to "Language",
        "settings_about" to "About",
        "settings_version" to "Version",
        "settings_license" to "License",
        "settings_license_text" to "No third-party libraries. Personal project — free to use and modify. Some screens (Downloads, Ad blocker, Inspector, HackBar) are still Indonesian-only for now.",
        "pos_top" to "Top", "pos_side" to "Side", "pos_bottom" to "Bottom",
        "on" to "ON", "off" to "OFF",
        "close" to "Close",
        "translate_title" to "Translate to",
        "translate_other" to "Other…",
        "translate_code_hint" to "Language code (e.g. fr, de, ko)",
        "translate_go" to "Translate",
        "translate_cancel" to "Cancel",
        "translate_started" to "Translating… needs internet; some sites block it",
        "translate_need_page" to "Open a web page first"
    )
    private val ID = mapOf(
        "search_hint" to "Cari atau ketik URL",
        "menu_download" to "Download",
        "menu_bookmark_add" to "Bookmark halaman ini",
        "menu_bookmark_list" to "Daftar bookmark",
        "menu_history" to "Riwayat",
        "menu_blocker" to "Pemblokir iklan (%d diblokir)",
        "menu_reload" to "Muat ulang",
        "menu_stop" to "Berhenti memuat",
        "menu_forward" to "Maju",
        "menu_inspector" to "Inspector",
        "menu_hackbar" to "HackBar",
        "menu_translate" to "Terjemahkan halaman",
        "menu_settings" to "⚙ Pengaturan",
        "tabs_title" to "Tab",
        "tabs_new" to "Tab baru",
        "tabs_close" to "Tutup tab aktif",
        "settings_title" to "Pengaturan",
        "settings_display" to "Tampilan",
        "settings_theme" to "Tema",
        "settings_toolbar_pos" to "Posisi toolbar",
        "settings_intro" to "Animasi pembuka",
        "settings_language" to "Bahasa",
        "settings_about" to "Tentang",
        "settings_version" to "Versi",
        "settings_license" to "Lisensi",
        "settings_license_text" to "Tanpa pustaka pihak ketiga. Proyek pribadi — bebas dipakai dan diubah sendiri. Beberapa layar (Download, Pemblokir iklan, Inspector, HackBar) untuk sementara masih bahasa Indonesia saja.",
        "pos_top" to "Atas", "pos_side" to "Pinggir kiri", "pos_bottom" to "Bawah",
        "on" to "ON", "off" to "OFF",
        "close" to "Tutup",
        "translate_title" to "Terjemahkan ke",
        "translate_other" to "Lainnya…",
        "translate_code_hint" to "Kode bahasa (contoh: fr, de, ko)",
        "translate_go" to "Terjemahkan",
        "translate_cancel" to "Batal",
        "translate_started" to "Menerjemahkan… butuh internet; sebagian situs memblokirnya",
        "translate_need_page" to "Buka halaman web dulu"
    )

    fun lang(ctx: Context): String =
        ctx.getSharedPreferences("knexs", Context.MODE_PRIVATE).getString("lang", "en") ?: "en"

    fun t(ctx: Context, key: String): String = (if (lang(ctx) == "id") ID else EN)[key] ?: key
}

fun t(ctx: Context, key: String): String = Strings.t(ctx, key)
