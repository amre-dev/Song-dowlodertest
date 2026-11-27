package com.spiderstudio.songs.labs

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.InputType
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.webkit.MimeTypeMap
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File

/**
 * Amrtune Labs: تجربة مكتبة yt-dlp على روابط مواقع التواصل.
 * كل محاولة بتتسجّل بتقرير بتنسخه وتبعتلي إياه (بدون حساب / بحساب).
 */
class MainActivity : Activity() {

    private val ui = Handler(Looper.getMainLooper())
    private val report = ArrayList<String>()
    private val processId = "labs"

    private lateinit var status: TextView
    private lateinit var urlBox: EditText
    private lateinit var useCookies: CheckBox
    private lateinit var cookieInfo: TextView
    private lateinit var logView: TextView
    private lateinit var scroll: ScrollView

    @Volatile private var ready = false
    @Volatile private var busy = false

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        status = TextView(this).apply { text = "⏳ جاري تجهيز المحرك (أول مرة ممكن ياخد وقت)…"; textSize = 14f }
        urlBox = EditText(this).apply {
            hint = "الصق رابط (إنستغرام، فيسبوك، تيك توك، X…)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true)
        }
        useCookies = CheckBox(this).apply { text = "استعمال الجلسة المحفوظة (بحساب)" }
        cookieInfo = TextView(this).apply { textSize = 12f }
        logView = TextView(this).apply { textSize = 12f; setTextIsSelectable(true) }
        scroll = ScrollView(this).apply { addView(logView) }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            addView(status)
            addView(urlBox, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(useCookies)
            addView(row(btn("معلومات") { run("info") }, btn("فيديو mp4") { run("video") }, btn("صوت mp3") { run("audio") }))
            addView(row(btn("إيقاف") { cancel() }, btn("تسجيل دخول") { pickSite() }, btn("مسح الجلسات") { clearSessions() }))
            addView(row(btn("تحديث yt-dlp") { updateEngine() }, btn("تشخيص") { diag() }, btn("نسخ التقرير") { copyReport() }))
            addView(cookieInfo)
            addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        }
        setContentView(root)
        handleShare(intent)

        Thread {
            try {
                YoutubeDL.getInstance().init(applicationContext)
                FFmpeg.getInstance().init(applicationContext)
                ready = true
                val v = YoutubeDL.getInstance().version(applicationContext)
                ui.post { status.text = "✅ المحرك جاهز • yt-dlp ${v ?: "?"}" }
            } catch (e: Throwable) {
                ui.post { status.text = "❌ فشل تجهيز المحرك: ${e.message}" }
                log("❌ فشل التجهيز: ${e}")
            }
        }.start()
    }

    override fun onResume() {
        super.onResume()
        val saved = Cookies.saved(this)
        cookieInfo.text = "جلسات محفوظة: " + if (saved.isEmpty()) "لا شي" else saved.joinToString(" ، ")
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    private fun handleShare(i: Intent?) {
        if (i?.action == Intent.ACTION_SEND) {
            val u = Regex("https?://\\S+").find(i.getStringExtra(Intent.EXTRA_TEXT) ?: "")?.value
            if (u != null) urlBox.setText(u)
        }
    }

    // ---------- أدوات واجهة ----------

    private fun btn(text: String, onClick: () -> Unit) = Button(this).apply {
        this.text = text
        textSize = 11f
        isAllCaps = false
        setOnClickListener { onClick() }
    }

    private fun row(vararg views: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        for (v in views) addView(v, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
    }

    private fun log(s: String) {
        ui.post {
            logView.append(s + "\n\n")
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        }
    }

    private fun say(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    // ---------- العمليات ----------

    private fun run(mode: String) {
        if (!ready) { say("المحرك لسا عم يتجهّز"); return }
        if (busy) { say("في عملية جارية"); return }
        val url = Regex("https?://\\S+").find(urlBox.text.toString())?.value
        if (url == null) { say("الصق رابط صالح"); return }

        busy = true
        val withCookies = useCookies.isChecked
        val tag = if (withCookies) "بحساب" else "بدون حساب"
        log("— $mode | $tag\n$url")

        Thread {
            val t0 = System.currentTimeMillis()
            val outDir = File(cacheDir, "labs").apply { mkdirs() }
            val before = outDir.listFiles()?.map { it.name }?.toSet() ?: emptySet()
            try {
                val req = YoutubeDLRequest(url)
                req.addOption("--no-playlist")
                if (withCookies) {
                    val cf = Cookies.build(this)
                    if (cf != null) req.addOption("--cookies", cf.absolutePath)
                    else log("⚠ ما في جلسة محفوظة، رح يكمل بدون حساب")
                }
                when (mode) {
                    "info" -> {
                        req.addOption("--simulate")
                        req.addOption("--print", "%(extractor)s | %(title).80s | %(uploader)s | %(duration)ss | %(width)sx%(height)s")
                    }
                    "video" -> {
                        req.addOption("-o", File(outDir, "%(title).60B [%(id)s].%(ext)s").absolutePath)
                        req.addOption("-f", "bv*[vcodec^=avc1]+ba[ext=m4a]/b[ext=mp4]/bv*+ba/b")
                        req.addOption("--merge-output-format", "mp4")
                    }
                    else -> {
                        req.addOption("-o", File(outDir, "%(title).60B [%(id)s].%(ext)s").absolutePath)
                        req.addOption("-x")
                        req.addOption("--audio-format", "mp3")
                        req.addOption("--audio-quality", "0")
                    }
                }

                val resp = YoutubeDL.getInstance().execute(req, processId) { p, eta, _ ->
                    ui.post { status.text = "⬇ ${p.toInt()}% • eta ${eta}s" }
                }
                val secs = (System.currentTimeMillis() - t0) / 1000

                if (mode == "info") {
                    val out = resp.out.trim()
                    log("✅ $out")
                    addReport(mode, tag, url, "✅ " + out.take(160), secs)
                } else {
                    val f = outDir.listFiles()
                        ?.filter { it.name !in before && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") }
                        ?.maxByOrNull { it.lastModified() }
                        ?: throw IllegalStateException("ما انحفظ ملف ناتج")
                    val where = saveToGallery(f)
                    log("✅ تم: ${f.name} (${f.length() / 1024} KB)\n→ $where")
                    addReport(mode, tag, url, "✅ ${f.length() / 1024}KB", secs)
                    f.delete()
                }
            } catch (e: Throwable) {
                val secs = (System.currentTimeMillis() - t0) / 1000
                val full = e.message ?: e.toString()
                val msg = full.lines().lastOrNull { it.contains("ERROR") } ?: full
                val kind = when {
                    msg.contains("login", true) || msg.contains("cookies", true) ||
                        msg.contains("sign in", true) || msg.contains("log in", true) -> "يحتاج تسجيل دخول"
                    msg.contains("Unsupported URL", true) -> "رابط غير مدعوم"
                    msg.contains("429") || msg.contains("rate", true) -> "حدّ الطلبات"
                    msg.contains("private", true) || msg.contains("not available", true) -> "غير متاح أو خاص"
                    else -> "فشل"
                }
                log("❌ [$kind]\n${msg.take(500)}")
                addReport(mode, tag, url, "❌ [$kind] ${msg.take(140)}", secs)
            } finally {
                busy = false
                ui.post { if (ready) status.text = "✅ جاهز" }
            }
        }.start()
    }

    private fun addReport(mode: String, tag: String, url: String, result: String, secs: Long) {
        val short = url.removePrefix("https://").removePrefix("http://").removePrefix("www.").take(70)
        report.add("$mode | $tag | $short | $result | ${secs}s")
    }

    private fun cancel() {
        try {
            YoutubeDL.getInstance().destroyProcessById(processId)
            log("⛔ طُلب الإيقاف")
        } catch (e: Throwable) {
            log("تعذّر الإيقاف: ${e.message}")
        }
    }

    private fun updateEngine() {
        if (!ready) { say("المحرك لسا عم يتجهّز"); return }
        if (busy) { say("في عملية جارية"); return }
        busy = true
        log("⟳ جاري تحديث yt-dlp…")
        Thread {
            try {
                val old = YoutubeDL.getInstance().version(applicationContext)
                val r = YoutubeDL.getInstance().updateYoutubeDL(applicationContext)
                val now = YoutubeDL.getInstance().version(applicationContext)
                log("✅ التحديث: $r\n$old → $now")
                ui.post { status.text = "✅ جاهز • yt-dlp ${now ?: "?"}" }
            } catch (e: Throwable) {
                log("❌ فشل التحديث:\n${e.message ?: e}")
            } finally {
                busy = false
            }
        }.start()
    }

    /** يشغّل yt-dlp بوضع verbose على رابط وهمي لنقرأ ترويسة التشخيص (نسخة بايثون وyt-dlp). */
    private fun diag() {
        if (!ready) { say("المحرك لسا عم يتجهّز"); return }
        if (busy) { say("في عملية جارية"); return }
        busy = true
        Thread {
            val text = try {
                val req = YoutubeDLRequest("https://example.com/")
                req.addOption("-v")
                req.addOption("--simulate")
                val r = YoutubeDL.getInstance().execute(req, null) { _, _, _ -> }
                r.out + "\n" + r.err
            } catch (e: Throwable) {
                e.message ?: e.toString()
            }
            val lines = text.lines().filter { it.contains("[debug]") || it.contains("Python") || it.contains("yt-dlp") }.take(14)
            log("🔎 تشخيص:\n" + lines.joinToString("\n").ifEmpty { text.take(400) })
            busy = false
        }.start()
    }

    private fun pickSite() {
        val labels = Cookies.SITES.map { it.label }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("تسجيل دخول بالموقع")
            .setItems(labels) { _, i ->
                startActivity(Intent(this, LoginActivity::class.java).putExtra("site", Cookies.SITES[i].key))
            }
            .show()
    }

    private fun clearSessions() {
        Cookies.clear(this)
        cookieInfo.text = "جلسات محفوظة: لا شي"
        say("انمسحت الجلسات")
    }

    private fun copyReport() {
        val v = try { YoutubeDL.getInstance().version(applicationContext) } catch (e: Throwable) { null }
        val head = "Labs • yt-dlp ${v ?: "?"} • ${Build.MODEL} • Android ${Build.VERSION.RELEASE}"
        val text = head + "\n" + if (report.isEmpty()) "(ما في نتائج)" else report.joinToString("\n")
        val cm = getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("labs-report", text))
        say("انسخ التقرير — الصقه وابعته")
    }

    /** ينسخ الملف الناتج لمعرض الجهاز (الأفلام/الموسيقى) لتشوفه. */
    private fun saveToGallery(f: File): String {
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "application/octet-stream"
        val isAudio = mime.startsWith("audio/")
        val isVideo = mime.startsWith("video/")
        if (!isAudio && !isVideo) return "ملف بالكاش فقط (${f.name})"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, f.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, if (isAudio) "Music/AmrtuneLabs" else "Movies/AmrtuneLabs")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = if (isAudio) MediaStore.Audio.Media.EXTERNAL_CONTENT_URI else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val uri = contentResolver.insert(collection, values) ?: return "فشل الحفظ بالمعرض"
        contentResolver.openOutputStream(uri)?.use { out -> f.inputStream().use { it.copyTo(out) } }
        contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        return if (isAudio) "الموسيقى ← AmrtuneLabs" else "الأفلام ← AmrtuneLabs"
    }
}
