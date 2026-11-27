package com.spiderstudio.songs.labs

import android.app.Activity
import android.os.Bundle
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast

/** تسجيل دخول داخلي: بتدخل بياناتك على صفحة الموقع الحقيقية، وبعدين بتضغط "تم" لحفظ الجلسة. */
class LoginActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val site = Cookies.SITES.firstOrNull { it.key == intent.getStringExtra("site") }
        if (site == null) {
            finish()
            return
        }
        title = "تسجيل دخول: ${site.label}"

        val web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = WebViewClient()
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)

        val done = Button(this).apply {
            text = "✔ تم — احفظ الجلسة"
            setOnClickListener {
                val n = Cookies.save(this@LoginActivity, site)
                Toast.makeText(
                    this@LoginActivity,
                    if (n > 0) "تم حفظ $n كوكي لـ ${site.label}" else "ما لقيت كوكيز: تأكد إنك سجّلت الدخول",
                    Toast.LENGTH_LONG,
                ).show()
                if (n > 0) finish()
            }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(web, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(done, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        setContentView(root)
        web.loadUrl(site.loginUrl)
    }
}
