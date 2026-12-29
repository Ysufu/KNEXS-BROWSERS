package com.knexs.browser.ui

import android.app.Activity
import android.app.AlertDialog
import android.text.InputType
import android.webkit.WebView
import android.widget.EditText
import android.widget.Toast
import com.knexs.browser.t

private const val INJECT = """(function(lang){
  try{
    document.cookie='googtrans=/auto/'+lang+';path=/';
    document.cookie='googtrans=/auto/'+lang+';path=/;domain=.'+location.hostname;
  }catch(e){}
  if(document.getElementById('google_translate_element')){ location.reload(); return; }
  var d=document.createElement('div');
  d.id='google_translate_element';
  d.style.cssText='position:fixed;top:0;left:0;right:0;z-index:2147483647;';
  document.body.insertBefore(d, document.body.firstChild);
  window.__knexsTranslateInit=function(){
    new google.translate.TranslateElement({pageLanguage:'auto',autoDisplay:true}, 'google_translate_element');
  };
  var s=document.createElement('script');
  s.src='https://translate.google.com/translate_a/element.js?cb=__knexsTranslateInit';
  document.head.appendChild(s);
})('%s');"""

/**
 * Terjemahkan halaman yang lagi dibuka pakai widget Website Translator Google (tanpa API key).
 * Catatan jujur: butuh internet, dan situs dengan CSP ketat bisa memblokir widget ini.
 */
fun translatePage(a: Activity, w: WebView) {
    val url = w.url
    if (url == null || !url.startsWith("http")) {
        Toast.makeText(a, t(a, "translate_need_page"), Toast.LENGTH_SHORT).show()
        return
    }

    fun run(code: String) {
        w.evaluateJavascript(INJECT.format(code), null)
        Toast.makeText(a, t(a, "translate_started"), Toast.LENGTH_SHORT).show()
    }

    val targets = listOf("Indonesia" to "id", "English" to "en", "日本語" to "ja", "Español" to "es", "العربية" to "ar")
    val items = (targets.map { it.first } + t(a, "translate_other")).toTypedArray()
    AlertDialog.Builder(a).setTitle(t(a, "translate_title"))
        .setItems(items) { _, i ->
            if (i < targets.size) run(targets[i].second)
            else {
                val input = EditText(a).apply {
                    hint = t(a, "translate_code_hint")
                    inputType = InputType.TYPE_CLASS_TEXT
                }
                AlertDialog.Builder(a).setTitle(t(a, "translate_title")).setView(input)
                    .setPositiveButton(t(a, "translate_go")) { _, _ ->
                        val code = input.text.toString().trim()
                        if (code.isNotEmpty()) run(code)
                    }
                    .setNegativeButton(t(a, "translate_cancel"), null)
                    .styled()
            }
        }.styled()
}
