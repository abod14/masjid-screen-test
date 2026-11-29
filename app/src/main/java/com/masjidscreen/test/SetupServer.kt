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
            if (session.uri == "/favicon.ico") {
                return NanoHTTPD.newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "")
            }
            // الرمز القصير من الباركود شرط لكل الصفحات
            if (p["k"] != Access.code) {
                Access.fail()
                return NanoHTTPD.newFixedLengthResponse(
                    Response.Status.FORBIDDEN,
                    "text/html; charset=utf-8",
                    "<html dir='rtl'><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'></head>" +
                        "<body style='font-family:sans-serif;padding:24px;background:#0f1a14;color:#fff'>" +
                        "<h2>الرمز غير صحيح أو انتهت صلاحيته</h2>" +
                        "<p>امسح الباركود من شاشة التلفزيون من جديد.</p></body></html>"
                )
            }
            when (session.uri) {
                "/save" -> {
                    Prefs.saveAll(ctx, p)
                    redirect("/?saved=1&k=" + Access.code)
                }
                "/search" -> {
                    var body = ""
                    try {
                        val arr = org.json.JSONArray()
                        for (pl in CityDb.search(ctx, p["q"] ?: "")) {
                            val o = org.json.JSONObject()
                            o.put("n", pl.name)
                            o.put("ar", pl.ar)
                            o.put("cc", pl.cc)
                            o.put("cn", java.util.Locale("", pl.cc).getDisplayCountry(java.util.Locale("ar")))
                            o.put("lat", pl.lat)
                            o.put("lng", pl.lng)
                            o.put("tz", pl.tz)
                            o.put("pop", pl.pop)
                            arr.put(o)
                        }
                        body = arr.toString()
                    } catch (e: Throwable) {
                        // يظهر الخطأ في الصفحة بدل أن يبقى البحث صامتًا
                        val o = org.json.JSONObject()
                        o.put("error", e.toString())
                        body = o.toString()
                    }
                    NanoHTTPD.newFixedLengthResponse(
                        Response.Status.OK,
                        "application/json; charset=utf-8",
                        body
                    )
                }
                "/test" -> {
                    val delay = (p["delay"]?.toIntOrNull() ?: 0).coerceIn(0, 120)
                    onTest(delay, p["theme"], p["pin"] == "1")
                    redirect("/?test=" + delay + "&k=" + Access.code)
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
        val cur = Prefs.city(ctx)
        val cityLabel = if (Prefs.hasCity(ctx)) cur.ar + " - " + Prefs.countryName(ctx) else "لم تحدد مدينتك بعد - ابحث عنها واختر"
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
        sb.append(".it{background:#1d2b24;padding:12px;margin-top:6px;border-radius:8px;font-size:16px;}")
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
        sb.append("<input type='hidden' name='k' value='" + Access.code + "'>")

        sb.append("<label>المكان الحالي</label>")
        sb.append("<div id='sel' class='ok'>" + cityLabel + "</div>")
        sb.append("<label>ابحث عن مدينتك أو قريتك (عربي أو إنجليزي)</label>")
        sb.append("<input id='q' type='text' placeholder='اكتب الاسم ثم اختر من النتائج' oninput='s()' onkeydown='if(event.keyCode==13){return false;}'>")
        sb.append("<div id='res'></div>")
        sb.append("<input type='hidden' name='c_name' id='c_name'>")
        sb.append("<input type='hidden' name='c_ar' id='c_ar'>")
        sb.append("<input type='hidden' name='c_cc' id='c_cc'>")
        sb.append("<input type='hidden' name='c_lat' id='c_lat'>")
        sb.append("<input type='hidden' name='c_lng' id='c_lng'>")
        sb.append("<input type='hidden' name='c_tz' id='c_tz'>")
        sb.append("<div class='note'>القرية غير الموجودة: اختر أقرب مدينة لها، فالفرق في الوقت دقائق قليلة.</div>")

        sb.append("<label>طريقة حساب المواقيت</label><select name='method'>")
        val curMethod = Prefs.method(ctx)
        for ((id, name) in Prefs.methods) sb.append(opt(id, name, id == curMethod))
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
        sb.append("<a class='btn alt' href='/test?delay=0&k=" + Access.code + "'>جرّب الشريط الآن</a>")
        sb.append("<a class='btn alt' href='/test?delay=20&k=" + Access.code + "'>جرّب الشريط بعد 20 ثانية</a>")
        sb.append("<a class='btn alt' href='/test?delay=20&pin=1&k=" + Access.code + "'>جرّب التثبيت حتى الإقامة بعد 20 ثانية (عدّاد 90 ثانية للتجربة)</a>")
        sb.append("<a class='btn alt' href='/test?delay=20&theme=ramadan&k=" + Access.code + "'>معاينة ثيم رمضان بعد 20 ثانية</a>")
        sb.append("<a class='btn alt' href='/test?delay=20&theme=eid&k=" + Access.code + "'>معاينة ثيم العيد بعد 20 ثانية</a>")
        sb.append("<div class='note'>الشريط صامت دائمًا، لا يوجد أي صوت أذان.</div>")
        sb.append("<div class='note'>بيانات المدن والقرى: GeoNames.org (ترخيص CC BY 4.0)</div>")
        // بحث المدن: كل علامات الاقتباس مفردة، ولا توجد علامة الدولار
        sb.append("<script>")
        sb.append("var t;var R=[];")
        sb.append("function s(){clearTimeout(t);t=setTimeout(function(){")
        sb.append("var q=document.getElementById('q').value;")
        sb.append("if(q.length<2){document.getElementById('res').innerHTML='';return;}")
        sb.append("document.getElementById('res').innerHTML='<div class=note>جاري البحث...</div>';")
        sb.append("fetch('/search?k=" + Access.code + "&q='+encodeURIComponent(q)).then(function(r){return r.json();}).then(function(a){")
        sb.append("if(a.error){document.getElementById('res').innerHTML='<div class=note>خطأ: '+a.error+'</div>';return;}")
        sb.append("R=a;var h='';")
        sb.append("for(var i=0;i<a.length;i++){var x=a[i];")
        sb.append("var nm=x.ar?(x.ar+' ('+x.n+')'):x.n;")
        sb.append("h+='<div class=it onclick=pick('+i+')>'+nm+' - '+x.cn+' - سكان: '+x.pop+'</div>';}")
        sb.append("if(a.length==0){h='<div class=note>لا توجد نتائج</div>';}")
        sb.append("document.getElementById('res').innerHTML=h;}).catch(function(e){")
        sb.append("document.getElementById('res').innerHTML='<div class=note>تعذر البحث: '+e+'</div>';});},350);}")
        sb.append("function pick(i){var x=R[i];")
        sb.append("document.getElementById('c_name').value=x.n;document.getElementById('c_ar').value=x.ar;")
        sb.append("document.getElementById('c_cc').value=x.cc;document.getElementById('c_lat').value=x.lat;")
        sb.append("document.getElementById('c_lng').value=x.lng;document.getElementById('c_tz').value=x.tz;")
        sb.append("document.getElementById('sel').innerText='المحدد: '+(x.ar?x.ar:x.n)+' - '+x.cn+' (اضغط حفظ)';")
        sb.append("document.getElementById('res').innerHTML='';}")
        sb.append("</script>")
        sb.append("</body></html>")
        return sb.toString()
    }
}
