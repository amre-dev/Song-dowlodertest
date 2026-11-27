package com.spiderstudio.songs.labs

import android.content.Context
import android.webkit.CookieManager
import java.io.File

/** كوكيز الجلسة من نافذة تسجيل الدخول → ملف Netscape بيفهمه yt-dlp (--cookies). للتجربة: مخزّن بمجلد التطبيق الخاص. */
object Cookies {

    class Site(val key: String, val label: String, val loginUrl: String, val urls: List<String>, val domains: List<String>)

    val SITES = listOf(
        Site("instagram", "Instagram", "https://www.instagram.com/accounts/login/",
            listOf("https://www.instagram.com/", "https://i.instagram.com/"), listOf(".instagram.com")),
        Site("facebook", "Facebook", "https://m.facebook.com/login/",
            listOf("https://www.facebook.com/", "https://m.facebook.com/"), listOf(".facebook.com")),
        Site("tiktok", "TikTok", "https://www.tiktok.com/login",
            listOf("https://www.tiktok.com/"), listOf(".tiktok.com")),
        Site("x", "X (Twitter)", "https://x.com/i/flow/login",
            listOf("https://x.com/", "https://twitter.com/"), listOf(".x.com", ".twitter.com")),
    )

    private fun dir(ctx: Context) = File(ctx.filesDir, "cookies").apply { mkdirs() }

    /** يحفظ كوكيز الموقع من الـ WebView. بيرجّع عدد الكوكيز المحفوظة. */
    fun save(ctx: Context, site: Site): Int {
        val cm = CookieManager.getInstance()
        cm.flush()
        val expiry = System.currentTimeMillis() / 1000 + 180L * 24 * 3600
        val lines = ArrayList<String>()
        for ((i, url) in site.urls.withIndex()) {
            val raw = cm.getCookie(url) ?: continue
            val domain = site.domains.getOrElse(i) { site.domains.last() }
            for (part in raw.split(";")) {
                val kv = part.trim()
                val eq = kv.indexOf('=')
                if (eq <= 0) continue
                val name = kv.substring(0, eq)
                val value = kv.substring(eq + 1)
                lines.add("$domain\tTRUE\t/\tTRUE\t$expiry\t$name\t$value")
            }
        }
        val f = File(dir(ctx), "${site.key}.txt")
        if (lines.isEmpty()) {
            f.delete()
        } else {
            f.writeText(lines.joinToString("\n") + "\n")
        }
        return lines.size
    }

    /** ملف واحد بكل كوكيز المواقع المحفوظة، أو null لو ما في. */
    fun build(ctx: Context): File? {
        val parts = dir(ctx).listFiles { f -> f.name.endsWith(".txt") }?.sortedBy { it.name } ?: return null
        if (parts.isEmpty()) return null
        val out = File(ctx.filesDir, "cookies.txt")
        out.writeText("# Netscape HTTP Cookie File\n" + parts.joinToString("") { it.readText() })
        return out
    }

    fun saved(ctx: Context): List<String> =
        SITES.filter { File(dir(ctx), "${it.key}.txt").exists() }.map { it.label }

    fun clear(ctx: Context) {
        dir(ctx).deleteRecursively()
        File(ctx.filesDir, "cookies.txt").delete()
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
    }
}
