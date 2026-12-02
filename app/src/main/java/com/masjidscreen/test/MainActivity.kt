package com.masjidscreen.test

import android.app.Activity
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
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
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

    private val refresh = object : Runnable {
        override fun run() {
            updateScreen()
            handler.postDelayed(this, 3000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Access.renew() // رمز جديد في الباركود كل مرة تُفتح فيها الشاشة
        try {
            startForegroundService(Intent(this, PrayerService::class.java))
        } catch (_: Exception) {
        }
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

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(Color.parseColor("#0F1A14"))
            setPadding(dp(40), dp(30), dp(40), dp(30))
            gravity = Gravity.CENTER_VERTICAL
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
        col.addView(text(30f, true).apply { this.text = "أذان البيت TV" })
        col.addView(text(19f).apply {
            this.text = "1) تأكد أن جوالك والتلفزيون على نفس الواي فاي،\n" +
                "    وإن لم يتوفر: شغّل نقطة اتصال في جوالك ووصّل التلفزيون عليها.\n" +
                "2) افتح كاميرا جوالك وامسح الباركود.\n" +
                "3) اختر المدينة واللون واضغط حفظ.\n" +
                "4) امنح إذن العرض فوق التطبيقات، ثم جرّب الشريط."
        })
        statusText = text(18f)
        col.addView(statusText)
        permText = text(19f, true)
        col.addView(permText)
        infoText = text(16f).apply { setTextColor(Color.parseColor("#FFD27A")) }
        col.addView(infoText)

        val btnTest = Button(this).apply {
            this.text = "جرّب الشريط بعد 20 ثانية"
            setOnClickListener { delayedTest() }
        }
        val btnPerm = Button(this).apply {
            this.text = "منح إذن العرض فوق التطبيقات"
            setOnClickListener { openPermission() }
        }
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(14) }
        col.addView(btnTest, lp)
        col.addView(btnPerm, lp)

        root.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        setContentView(root)
        btnTest.requestFocus()
    }

    private fun delayedTest() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "امنح إذن العرض فوق التطبيقات أولًا", Toast.LENGTH_LONG).show()
            return
        }
        try {
            startForegroundService(
                Intent(this, PrayerService::class.java)
                    .setAction(PrayerService.ACTION_TEST)
                    .putExtra("delay", 20)
            )
            Toast.makeText(
                this,
                "ارجع للشاشة الرئيسية وافتح يوتيوب. سيظهر الشريط بعد 20 ثانية",
                Toast.LENGTH_LONG
            ).show()
        } catch (e: Exception) {
            infoText.text = "تعذّر بدء الخدمة: " + e.message
        }
    }

    private fun openPermission() {
        try {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName))
            )
        } catch (e: Exception) {
            infoText.text = "هذا الجهاز لا يعرض شاشة هذا الإذن. هذه نتيجة مهمة للتجربة. " +
                "(طريقة بديلة عبر الكمبيوتر: adb shell appops set " + packageName +
                " SYSTEM_ALERT_WINDOW allow)"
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
                urlText.text = "لا يوجد اتصال بالواي فاي"
            }
        }

        if (!Prefs.hasCity(this)) {
            statusText.text = "لم تحدد مدينتك بعد.\nامسح الباركود، وابحث عن مدينتك أو قريتك، ثم اضغط حفظ."
        } else try {
            val city = Prefs.city(this)
            val fmt = SimpleDateFormat("HH:mm", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone(city.tz)
            val line = PrayerCalc.forDay(city, System.currentTimeMillis()).joinToString("   ") {
                PrayerCalc.names.getValue(it.id).first + " " + fmt.format(Date(it.timeMs))
            }
            statusText.text = "المدينة: " + city.ar + "\n" + line
        } catch (e: Exception) {
            statusText.text = "خطأ في حساب المواقيت: " + e.message
        }

        val ok = Settings.canDrawOverlays(this)
        permText.text = if (ok) "إذن العرض فوق التطبيقات: ممنوح ✓" else "إذن العرض فوق التطبيقات: غير ممنوح ✗"
        permText.setTextColor(if (ok) Color.parseColor("#7CFFB2") else Color.parseColor("#FF8A80"))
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
