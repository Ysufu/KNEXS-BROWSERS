package com.knexs.browser.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT

fun accent(c: Context): Int {
    val colors = listOf("#25C7B7", "#00FF88", "#00C8FF", "#FF3355", "#FFD000")
    return Color.parseColor(colors[c.getSharedPreferences("knexs", Context.MODE_PRIVATE).getInt("theme", 0)])
}

/** Semua popup: panel gelap di bawah layar, garis warna tema. */
fun AlertDialog.Builder.styled(): AlertDialog {
    val d = show()
    val c = d.context
    val dp = c.resources.displayMetrics.density
    val color = accent(c)
    d.window?.apply {
        setBackgroundDrawable(GradientDrawable().apply {
            setColor(0xFF0D1218.toInt())
            cornerRadius = 18 * dp
            setStroke((1.5f * dp).toInt(), color)
        })
        setGravity(Gravity.BOTTOM)
        setLayout(MATCH_PARENT, WRAP_CONTENT)
    }
    listOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL)
        .forEach { d.getButton(it)?.setTextColor(color) }
    return d
}
