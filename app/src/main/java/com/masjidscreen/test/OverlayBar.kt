package com.masjidscreen.test

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

// الشريط الصامت الذي يظهر فوق أي تطبيق مفتوح
class OverlayBar(private val ctx: Context) {

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var root: View? = null
    private var counter: TextView? = null
    private var remaining = 0

    private val tick = object : Runnable {
        override fun run() {
            remaining--
            if (remaining <= 0) {
                hide()
            } else {
                counter?.text = remaining.toString()
                handler.postDelayed(this, 1000)
            }
        }
    }

    fun canShow(): Boolean = Settings.canDrawOverlays(ctx)

    // يرجع false إذا لم يُمنح إذن العرض فوق التطبيقات
    fun show(message: String, seconds: Int, color: Int, atTop: Boolean, rtl: Boolean): Boolean {
        if (!canShow()) return false
        handler.removeCallbacks(tick)
        hide()

        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(color)
            layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            val pad = dp(24)
            setPadding(pad, dp(14), pad, dp(14))
        }

        val msg = TextView(ctx).apply {
            text = message
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val num = TextView(ctx).apply {
            text = seconds.toString()
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 40f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minWidth = dp(70)
        }

        bar.addView(msg)
        bar.addView(num)

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = if (atTop) Gravity.TOP else Gravity.BOTTOM

        return try {
            wm.addView(bar, lp)
            root = bar
            counter = num
            remaining = seconds
            handler.postDelayed(tick, 1000)
            true
        } catch (e: Exception) {
            root = null
            counter = null
            false
        }
    }

    fun hide() {
        handler.removeCallbacks(tick)
        root?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {
            }
        }
        root = null
        counter = null
    }

    private fun dp(v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()
}
