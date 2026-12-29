package com.knexs.browser.core

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** Bookmark dan riwayat, disimpan lokal. Isi: (judul, url). */
object Library {
    private lateinit var p: SharedPreferences

    fun init(c: Context) {
        p = c.getSharedPreferences("library", Context.MODE_PRIVATE)
    }

    fun items(key: String): List<Pair<String, String>> {
        val a = JSONArray(p.getString(key, "[]")!!)
        return (0 until a.length()).map { a.getJSONObject(it).run { getString("t") to getString("u") } }
    }

    private fun save(key: String, l: List<Pair<String, String>>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("t", it.first).put("u", it.second)) }
        p.edit().putString(key, a.toString()).apply()
    }

    fun visit(title: String, url: String) =
        save("history", listOf(title to url) + items("history").filter { it.second != url }.take(199))

    fun toggleBookmark(title: String, url: String): Boolean {
        val l = items("bookmarks")
        val had = l.any { it.second == url }
        save("bookmarks", if (had) l.filter { it.second != url } else listOf(title to url) + l)
        return !had
    }

    fun clearHistory() = save("history", emptyList())
}
