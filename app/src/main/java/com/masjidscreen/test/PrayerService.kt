package com.masjidscreen.test

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import fi.iki.elonen.NanoHTTPD

class PrayerService : Service() {

    companion object {
        const val ACTION_TEST = "com.masjidscreen.test.TEST"
        private const val CHANNEL = "main"
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var overlay: OverlayBar
    private var server: SetupServer? = null
    private var cacheKey = ""
    private var cache: List<PrayerCalc.Entry> = emptyList()
    private var lastShown = ""

    private val loop = object : Runnable {
        override fun run() {
            try {
                checkPrayerTime()
            } catch (_: Exception) {
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        overlay = OverlayBar(this)
        startAsForeground()
        server = SetupServer(this) { delay -> handler.post { scheduleTest(delay) } }
        try {
            server?.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
        } catch (_: Exception) {
        }
        handler.post(loop)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_TEST) {
            scheduleTest(intent.getIntExtra("delay", 0))
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        overlay.hide()
        server?.stop()
        super.onDestroy()
    }

    private fun scheduleTest(delaySeconds: Int) {
        handler.postDelayed({ showBar("maghrib", 10) }, delaySeconds * 1000L)
    }

    private fun showBar(prayerId: String, seconds: Int): Boolean {
        val city = Prefs.city(this)
        val lang = Prefs.lang(this)
        val n = PrayerCalc.names.getValue(prayerId)
        val msg = if (lang == "ar") {
            "دخل الآن وقت صلاة " + n.first + " حسب توقيت " + city.ar
        } else {
            "It is now time for " + n.second + " prayer in " + city.en
        }
        return overlay.show(
            msg,
            seconds,
            Themes.color(Prefs.theme(this)),
            Prefs.pos(this) == "top",
            lang == "ar"
        )
    }

    private fun checkPrayerTime() {
        val now = System.currentTimeMillis()
        val city = Prefs.city(this)
        val key = city.id + "|" + PrayerCalc.dayKey(city, now)
        if (key != cacheKey) {
            cache = PrayerCalc.forDay(city, now)
            cacheKey = key
        }
        for (e in cache) {
            val d = now - e.timeMs
            if (d in 0..9000) {
                val shownKey = key + "|" + e.id
                if (shownKey != lastShown) {
                    lastShown = shownKey
                    val left = (10 - d / 1000).toInt().coerceIn(1, 10)
                    showBar(e.id, left)
                }
            }
        }
    }

    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "شاشة المسجد", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, CHANNEL)
            .setContentTitle("شاشة المسجد - تجربة")
            .setContentText("تعمل في الخلفية لعرض شريط وقت الصلاة")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }
}
