package com.masjidscreen.test

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.app.AlertDialog
import android.text.Editable
import android.text.TextWatcher
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var qrView: ImageView
    private lateinit var urlText: TextView
    private lateinit var statusText: TextView
    private lateinit var permText: TextView
    private lateinit var infoText: TextView
    private var shownUrl = ""
    private lateinit var titleText: TextView
    private lateinit var steps: TextView
    private lateinit var btnTest: Button
    private lateinit var btnPerm: Button
    private lateinit var btnCity: Button
    private lateinit var btnLang: Button
    // بعد الضبط: شاشة «التطبيق مضبوط» مع مثال للشريط
    private lateinit var doneBox: LinearLayout
    private lateinit var doneCity: TextView
    private lateinit var previewBar: LinearLayout
    private lateinit var previewMsg: TextView
    private lateinit var previewTv: FrameLayout
    // مواقيت اليوم: اسم الصلاة ووقتها
    private lateinit var timesRow: LinearLayout
    private val timeCells = ArrayList<Pair<TextView, TextView>>()
    // النصوص في مساحة مرنة، والأزرار ثابتة أسفلها حتى تبقى ظاهرة دائمًا
    private lateinit var contentArea: ScrollView
    private lateinit var content: LinearLayout
    private var lang = "en"
    private fun tr(k: String) = L.t(lang, k)

    private val refresh = object : Runnable {
        override fun run() {
            updateScreen()
            handler.postDelayed(this, 3000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Tz.init(this)
        Access.renew() // رمز جديد في الباركود كل مرة تُفتح فيها الشاشة
        try {
            startForegroundService(Intent(this, PrayerService::class.java))
        } catch (_: Exception) {
        }
        lang = Prefs.lang(this)
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        handler.post(refresh)
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        super.onPause()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun text(size: Float, bold: Boolean = false): TextView = TextView(this).apply {
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        setPadding(0, dp(6), 0, dp(6))
    }

    private fun button(onClick: () -> Unit): Button = Button(this).apply {
        isAllCaps = false
        maxLines = 2
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        setOnClickListener { onClick() }
    }

    private fun buttonRow(vararg buttons: Button): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.isBaselineAligned = false
        for (b in buttons) {
            row.addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        }
        return row
    }

    // إذا طال النص في لغة ما نُصغّره ليتسع، بدل أن يُقص أو يدفع الأزرار خارج الشاشة
    private fun fitContent() {
        val available = contentArea.height
        val needed = content.height
        if (available <= 0 || needed <= 0) return
        val scale = if (needed > available) available.toFloat() / needed else 1f
        content.pivotX = if (L.isRtl(lang)) content.width.toFloat() else 0f
        content.pivotY = 0f
        content.scaleX = scale
        content.scaleY = scale
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = if (L.isRtl(lang)) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            setBackgroundColor(Color.parseColor("#0F1A14"))
            setPadding(dp(40), dp(30), dp(40), dp(30))
            gravity = Gravity.CENTER_VERTICAL
            isBaselineAligned = false
        }

        // العمود الأول: الباركود
        val qrCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        qrView = ImageView(this)
        qrCol.addView(qrView, LinearLayout.LayoutParams(dp(300), dp(300)))
        urlText = text(18f).apply { gravity = Gravity.CENTER }
        qrCol.addView(urlText)
        root.addView(qrCol, LinearLayout.LayoutParams(dp(330), LinearLayout.LayoutParams.WRAP_CONTENT))

        // العمود الثاني: النصوص والأزرار
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(30), 0, dp(30), 0)
        }
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleText = text(28f, true)
        content.addView(titleText)

        doneBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        doneBox.addView(text(24f, true).apply {
            text = tr("tv_done")
            setTextColor(Color.parseColor("#7FF0DC"))
            setPadding(dp(18), dp(8), dp(18), dp(8))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(40).toFloat(); setColor(Color.parseColor("#123D33")); setStroke(dp(2), Color.parseColor("#2FB3A6"))
            }
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        doneCity = text(22f, true).apply { setTextColor(Color.parseColor("#F08A3C")) }
        doneBox.addView(doneCity)
        timesRow = LinearLayout(this)
        timesRow.orientation = LinearLayout.HORIZONTAL
        for (i in 0 until 5) {
            val name = text(14f).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, 0) }
            val time = text(18f, true).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, 0) }
            val cell = LinearLayout(this)
            cell.orientation = LinearLayout.VERTICAL
            cell.addView(name, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            cell.addView(time, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            timesRow.addView(cell, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            timeCells.add(Pair(name, time))
        }
        doneBox.addView(timesRow, LinearLayout.LayoutParams(dp(420), LinearLayout.LayoutParams.WRAP_CONTENT))
        doneBox.addView(text(17f).apply { text = tr("tv_done_note"); setTextColor(Color.parseColor("#A9C8C3")) })
        doneBox.addView(text(15f).apply { text = tr("tv_example"); setTextColor(Color.parseColor("#F08A3C")) })
        previewTv = FrameLayout(this).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#3C6E8F"), Color.parseColor("#1B3448"), Color.parseColor("#0E1A24"))
            ).apply { cornerRadius = dp(8).toFloat(); setStroke(dp(6), Color.parseColor("#0B0B0B")) }
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        previewTv.addView(text(13f).apply { text = tr("tv_watching"); setTextColor(Color.parseColor("#88FFFFFF")); gravity = Gravity.CENTER },
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        previewBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        previewMsg = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        previewBar.addView(previewMsg, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        previewBar.addView(TextView(this).apply {
            text = "0:20"; setTextColor(Color.WHITE); setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f); typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        previewTv.addView(previewBar, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        doneBox.addView(previewTv, LinearLayout.LayoutParams(dp(420), dp(130)).apply { topMargin = dp(4) })
        content.addView(doneBox)
        steps = text(19f)
        content.addView(steps)
        statusText = text(18f)
        content.addView(statusText)
        permText = text(19f, true)
        content.addView(permText)
        infoText = text(16f).apply { setTextColor(Color.parseColor("#FFD27A")) }
        content.addView(infoText)

        contentArea = ScrollView(this).apply {
            isFocusable = false // الريموت ينتقل بين الأزرار فقط
            isVerticalScrollBarEnabled = false
        }
        contentArea.addView(content)
        content.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> fitContent() }
        contentArea.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> fitContent() }
        col.addView(contentArea, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        btnTest = button { delayedTest() }
        btnPerm = button { openPermission() }
        btnCity = button { showCityPicker() }
        btnLang = button { showLangPicker() }
        col.addView(buttonRow(btnCity, btnLang))
        col.addView(buttonRow(btnPerm, btnTest))
        // البريد للتواصل تحت الأزرار
        col.addView(TextView(this).apply {
            text = tr("contact") + " sabt2@hotmail.com"
            setTextColor(Color.parseColor("#A9C8C3"))
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, 0)
        })
        applyTexts()

        root.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        setContentView(root)
        btnCity.requestFocus()
    }

    private fun applyTexts() {
        titleText.text = L.app(lang)
        steps.text = tr("tv_s1") + "\n" + tr("tv_s2") + "\n" + tr("tv_s3") + "\n" + tr("tv_s4")
        btnTest.text = tr("tv_btn_test")
        btnPerm.text = tr("tv_btn_perm")
        btnCity.text = tr("tv_btn_city")
        btnLang.text = tr("tv_btn_lang").replace("{l}", L.langs.getValue(lang))
    }

    // اختيار اللغة من قائمة بالريموت
    private fun showLangPicker() {
        val codes = L.langs.keys.toList()
        AlertDialog.Builder(this)
            .setTitle(tr("lang"))
            .setSingleChoiceItems(L.langs.values.toTypedArray(), codes.indexOf(lang)) { dlg, i ->
                dlg.dismiss()
                if (codes[i] != lang) {
                    Prefs.saveAll(this, mapOf("lang" to codes[i]))
                    recreate()
                }
            }
            .setNegativeButton(tr("tv_close"), null)
            .show()
    }

    // اختيار المدينة من التلفزيون بالريموت (بحث بلوحة مفاتيح التلفزيون)
    private fun showCityPicker() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(12), dp(24), dp(12))
        }
        val input = EditText(this).apply {
            hint = tr("tv_search_hint")
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
        }
        val status = TextView(this).apply { setPadding(0, dp(6), 0, dp(6)); visibility = View.GONE }
        fun showStatus(s: String) {
            status.text = s
            status.visibility = if (s.isEmpty()) View.GONE else View.VISIBLE
        }
        val list = ListView(this)
        box.addView(input)
        box.addView(status)
        box.addView(list, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(300)))

        val dlg = AlertDialog.Builder(this)
            .setTitle(tr("tv_search_title"))
            .setView(box)
            .setNegativeButton(tr("tv_close"), null)
            .create()

        var found: List<Place> = emptyList()
        var seq = 0
        var submitted = false // ضغط «بحث»: نُخفي لوحة المفاتيح وننتقل إلى النتائج
        input.setOnEditorActionListener { _, _, _ ->
            submitted = true
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .hideSoftInputFromWindow(input.windowToken, 0)
            if (found.isNotEmpty()) list.requestFocus()
            true
        }
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun afterTextChanged(e: Editable?) {
                val q = e?.toString()?.trim() ?: ""
                val my = ++seq
                submitted = false
                if (q.length < 2) {
                    list.adapter = null
                    showStatus("")
                    return
                }
                showStatus(tr("searching"))
                Thread {
                    var res: List<Place> = emptyList()
                    var err: String? = null
                    try {
                        res = CityDb.search(this@MainActivity, q)
                    } catch (t: Throwable) {
                        err = t.toString()
                    }
                    val errMsg: String? = err
                    val result: List<Place> = res
                    handler.post {
                        if (my != seq) return@post
                        if (errMsg != null) {
                            showStatus(tr("tv_err").replace("{e}", errMsg))
                            return@post
                        }
                        found = result
                        showStatus(if (result.isEmpty()) tr("nores") else "")
                        val labels = result.map { pl ->
                            val nm = if (lang == "ar" && pl.ar.isNotEmpty()) pl.ar + " (" + pl.name + ")" else pl.name
                            nm + " - " + Locale("", pl.cc).getDisplayCountry(Locale(lang))
                        }
                        list.adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_list_item_1, labels)
                        if (submitted && result.isNotEmpty()) list.requestFocus()
                    }
                }.start()
            }
        })
        list.setOnItemClickListener { _, _, pos, _ ->
            val pl = found.getOrNull(pos) ?: return@setOnItemClickListener
            val m = HashMap<String, String>()
            m["c_name"] = pl.name
            m["c_ar"] = pl.ar
            m["c_cc"] = pl.cc
            m["c_lat"] = pl.lat.toString()
            m["c_lng"] = pl.lng.toString()
            m["c_tz"] = pl.tz
            Prefs.saveAll(this, m)
            Toast.makeText(this, tr("tv_saved").replace("{c}", Prefs.cityName(this)), Toast.LENGTH_LONG).show()
            dlg.dismiss()
            updateScreen()
        }
        dlg.show()
        input.requestFocus()
    }

    private fun delayedTest() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, tr("tv_perm_first"), Toast.LENGTH_LONG).show()
            return
        }
        try {
            startForegroundService(
                Intent(this, PrayerService::class.java)
                    .setAction(PrayerService.ACTION_TEST)
                    .putExtra("delay", 20)
            )
            Toast.makeText(this, tr("tv_test_toast"), Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            infoText.text = e.message ?: ""
        }
    }

    private fun openPermission() {
        try {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName))
            )
        } catch (e: Exception) {
            infoText.text = tr("tv_no_overlay") + " (adb shell appops set " + packageName + " SYSTEM_ALERT_WINDOW allow)"
        }
    }

    private fun updateScreen() {
        val ip = localIp()
        val url = if (ip != null) "http://" + ip + ":" + SetupServer.PORT + "/?k=" + Access.code else ""
        if (url != shownUrl) {
            shownUrl = url
            if (url.isNotEmpty()) {
                qrView.setImageBitmap(makeQr(url, 600))
                urlText.text = url
            } else {
                qrView.setImageBitmap(null)
                urlText.text = tr("tv_nowifi")
            }
        }

        if (!Prefs.hasCity(this)) {
            statusText.text = tr("tv_nocity")
        } else try {
            val city = Prefs.city(this)
            val fmt = SimpleDateFormat("HH:mm", Locale.US)
            fmt.timeZone = Tz.zone(city.tz, System.currentTimeMillis())
            val line = PrayerCalc.forDay(city, System.currentTimeMillis()).joinToString("   ") {
                tr(it.id) + " " + fmt.format(Date(it.timeMs))
            }
            statusText.text = tr("tv_city").replace("{c}", Prefs.cityName(this)) + "\n" + line
        } catch (e: Exception) {
            statusText.text = tr("tv_calc_err").replace("{e}", e.message ?: "")
        }

        val ok = Settings.canDrawOverlays(this)
        // بعد الضبط والإذن: نُظهر «التطبيق مضبوط» ونُخفي خطوات أول مرة
        val done = ok && Prefs.hasCity(this)
        doneBox.visibility = if (done) View.VISIBLE else View.GONE
        steps.visibility = if (done) View.GONE else View.VISIBLE
        statusText.visibility = if (done) View.GONE else View.VISIBLE
        btnTest.visibility = if (done) View.GONE else View.VISIBLE
        btnPerm.visibility = if (ok) View.GONE else View.VISIBLE
        if (done) {
            doneCity.text = tr("tv_city").replace("{c}", Prefs.cityName(this) + " - " + Prefs.countryName(this))
            previewMsg.text = tr("now").replace("{p}", tr("asr")) + tr("incity").replace("{c}", Prefs.cityName(this))
            previewBar.background = BarBackground(Prefs.effectiveTheme(this))
            previewBar.layoutDirection = if (L.isRtl(lang)) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            val top = Prefs.pos(this) == "top"
            (previewBar.layoutParams as FrameLayout.LayoutParams).gravity = if (top) Gravity.TOP else Gravity.BOTTOM
            previewBar.requestLayout()
            showTimes()
        }
        infoText.visibility = if (infoText.text.isEmpty()) View.GONE else View.VISIBLE
        permText.visibility = if (done) View.GONE else View.VISIBLE
        permText.text = if (ok) tr("tv_perm_ok") else tr("tv_perm_no")
        permText.setTextColor(if (ok) Color.parseColor("#7CFFB2") else Color.parseColor("#FF8A80"))
    }

    // مواقيت اليوم في شاشة «التطبيق مضبوط»، والصلاة القادمة بلون مميز
    private fun showTimes() {
        try {
            val city = Prefs.city(this)
            val now = System.currentTimeMillis()
            val fmt = SimpleDateFormat("HH:mm", Locale.US)
            fmt.timeZone = Tz.zone(city.tz, System.currentTimeMillis())
            val times = PrayerCalc.forDay(city, now)
            val next = times.firstOrNull { it.timeMs > now }?.id
            times.forEachIndexed { i, entry ->
                val (name, time) = timeCells[i]
                val color = if (entry.id == next) Color.parseColor("#F08A3C") else Color.WHITE
                name.text = tr(entry.id)
                name.setTextColor(color)
                time.text = fmt.format(Date(entry.timeMs))
                time.setTextColor(color)
            }
            timesRow.visibility = View.VISIBLE
        } catch (e: Exception) {
            timesRow.visibility = View.GONE
        }
    }

    private fun localIp(): String? {
        try {
            val list = Collections.list(NetworkInterface.getNetworkInterfaces())
            for (ni in list) {
                if (!ni.isUp || ni.isLoopback) continue
                for (a in Collections.list(ni.inetAddresses)) {
                    if (a is Inet4Address && !a.isLoopbackAddress) return a.hostAddress
                }
            }
        } catch (_: Exception) {
        }
        return null
    }

    private fun makeQr(content: String, size: Int): Bitmap {
        val m = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
        for (x in 0 until size) {
            for (y in 0 until size) {
                bmp.setPixel(x, y, if (m.get(x, y)) Color.BLACK else Color.WHITE)
            }
        }
        return bmp
    }
}
