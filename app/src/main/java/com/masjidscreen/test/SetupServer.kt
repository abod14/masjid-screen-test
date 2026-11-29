package com.masjidscreen.test

import android.content.Context
import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.IHTTPSession
import fi.iki.elonen.NanoHTTPD.Response

// سيرفر صغير داخل التلفزيون: الجوال (على نفس الواي فاي) يفتح هذه الصفحة بعد مسح الباركود
class SetupServer(
    private val ctx: Context,
    private val onTest: (Int, String?, Boolean) -> Unit
) : NanoHTTPD(PORT) {

    companion object {
        const val PORT = 8080
    }

    override fun serve(session: IHTTPSession): Response {
        return try {
            val p = session.parms
            when (session.uri) {
                "/save" -> {
                    Prefs.saveAll(ctx, p)
                    redirect("/?saved=1")
                }
                "/test" -> {
                    val delay = (p["delay"]?.toIntOrNull() ?: 0).coerceIn(0, 120)
                    onTest(delay, p["theme"], p["pin"] == "1")
                    redirect("/?test=" + delay)
                }
                else -> html(page(p["saved"] != null, p["test"]))
            }
        } catch (e: Exception) {
            NanoHTTPD.newFixedLengthResponse(
                Response.Status.INTERNAL_ERROR,
                "text/plain; charset=utf-8",
                "error: " + e.message
            )
        }
    }

    private fun html(body: String): Response =
        NanoHTTPD.newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", body)

    private fun redirect(to: String): Response {
        val r = NanoHTTPD.newFixedLengthResponse(Response.Status.REDIRECT_SEE_OTHER, "text/plain; charset=utf-8", "")
        r.addHeader("Location", to)
        return r
    }

    private fun opt(value: String, label: String, selected: Boolean): String =
        "<option value='" + value + "'" + (if (selected) " selected" else "") + ">" + label + "</option>"

    private fun page(saved: Boolean, test: String?): String {
        val city = Prefs.city(ctx).id
        val lang = Prefs.lang(ctx)
        val theme = Prefs.theme(ctx)
        val pos = Prefs.pos(ctx)
        val pin = Prefs.pin(ctx)
        val auto = Prefs.auto(ctx)

        val sb = StringBuilder()
        sb.append("<!DOCTYPE html><html lang='ar' dir='rtl'><head><meta charset='utf-8'>")
        sb.append("<meta name='viewport' content='width=device-width,initial-scale=1'>")
        sb.append("<title>أذان البيت TV - الإعداد</title><style>")
        sb.append("body{font-family:sans-serif;background:#0f1a14;color:#fff;margin:0;padding:20px;}")
        sb.append("h1{font-size:22px;margin:0 0 16px;}h2{font-size:18px;margin:26px 0 4px;color:#ffd27a;}")
        sb.append("label{display:block;margin:16px 0 6px;font-size:16px;}")
        sb.append("select,input{width:100%;box-sizing:border-box;padding:12px;font-size:17px;border-radius:8px;border:0;}")
        sb.append(".btn{display:block;width:100%;box-sizing:border-box;text-align:center;padding:14px;margin-top:12px;")
        sb.append("font-size:18px;border-radius:10px;border:0;background:#0b6b3a;color:#fff;text-decoration:none;}")
        sb.append(".alt{background:#33443a;}")
        sb.append(".ok{background:#1d4d33;padding:10px;border-radius:8px;margin-bottom:12px;}")
        sb.append(".note{font-size:14px;color:#bcd;margin-top:4px;}")
        sb.append("</style></head><body>")
        sb.append("<h1>أذان البيت TV - إعداد التلفزيون</h1>")

        if (saved) sb.append("<div class='ok'>تم الحفظ ✓</div>")
        if (test != null) {
            if (test == "0") {
                sb.append("<div class='ok'>تم إرسال أمر التجربة الآن. شاهد التلفزيون.</div>")
            } else {
                sb.append("<div class='ok'>سيظهر الشريط بعد " + test + " ثانية. افتح يوتيوب على التلفزيون وانتظر.</div>")
            }
        }

        sb.append("<form action='/save' method='get'>")

        sb.append("<label>المدينة</label><select name='city'>")
        for (c in Cities.all) sb.append(opt(c.id, c.ar + " - " + c.en, c.id == city))
        sb.append("</select>")

        sb.append("<label>لغة الشريط</label><select name='lang'>")
        sb.append(opt("ar", "العربية", lang == "ar"))
        sb.append(opt("en", "English", lang == "en"))
        sb.append("</select>")

        sb.append("<label>الثيم</label><select name='theme'>")
        for ((id, name) in Themes.labels) sb.append(opt(id, name, id == theme))
        sb.append("</select>")

        sb.append("<label>ثيم رمضان والعيدين تلقائيًا</label><select name='auto'>")
        sb.append(opt("1", "نعم (يتغير وحده في رمضان والعيد)", auto))
        sb.append(opt("0", "لا (أستخدم الثيم المختار دائمًا)", !auto))
        sb.append("</select>")
        sb.append("<div class='note'>يعتمد على التقويم الهجري (أم القرى) وقد يختلف يومًا عن الرؤية.</div>")

        sb.append("<label>مكان الشريط</label><select name='pos'>")
        sb.append(opt("top", "أعلى الشاشة", pos == "top"))
        sb.append(opt("bottom", "أسفل الشاشة", pos == "bottom"))
        sb.append("</select>")

        sb.append("<label>مدة ظهور الشريط</label><select name='pin'>")
        sb.append(opt("0", "20 ثانية ثم يختفي", !pin))
        sb.append(opt("1", "يثبت حتى الإقامة بعدّاد تنازلي ثم يختفي", pin))
        sb.append("</select>")

        sb.append("<h2>دقائق الإقامة بعد الأذان</h2>")
        for ((id, n) in PrayerCalc.names) {
            sb.append("<label>" + n.first + "</label>")
            sb.append("<input type='number' name='iq_" + id + "' min='1' max='90' value='" + Prefs.iqama(ctx, id) + "'>")
        }

        sb.append("<button class='btn' type='submit'>حفظ</button>")
        sb.append("</form>")

        sb.append("<h2>تجارب (اضغط ثم افتح يوتيوب على التلفزيون)</h2>")
        sb.append("<a class='btn alt' href='/test?delay=0'>جرّب الشريط الآن</a>")
        sb.append("<a class='btn alt' href='/test?delay=20'>جرّب الشريط بعد 20 ثانية</a>")
        sb.append("<a class='btn alt' href='/test?delay=20&pin=1'>جرّب التثبيت حتى الإقامة بعد 20 ثانية (عدّاد 90 ثانية للتجربة)</a>")
        sb.append("<a class='btn alt' href='/test?delay=20&theme=ramadan'>معاينة ثيم رمضان بعد 20 ثانية</a>")
        sb.append("<a class='btn alt' href='/test?delay=20&theme=eid'>معاينة ثيم العيد بعد 20 ثانية</a>")
        sb.append("<div class='note'>الشريط صامت دائمًا، لا يوجد أي صوت أذان.</div>")
        sb.append("</body></html>")
        return sb.toString()
    }
}
