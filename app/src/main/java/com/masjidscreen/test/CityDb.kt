package com.masjidscreen.test

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

data class Place(
    val name: String,
    val ar: String,
    val cc: String,
    val lat: Double,
    val lng: Double,
    val tz: String,
    val pop: Int
)

// قاعدة مدن وقرى العالم من GeoNames (https://www.geonames.org - CC BY 4.0)، مضغوطة داخل التطبيق: البحث بدون نت
object CityDb {

    fun norm(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s.lowercase()) {
            when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ى' -> sb.append('ي')
                'ة' -> sb.append('ه')
                'ً', 'ٌ', 'ٍ', 'َ', 'ُ', 'ِ', 'ّ', 'ْ', 'ـ' -> {
                }
                else -> sb.append(ch)
            }
        }
        return sb.toString().trim()
    }

    // النتائج مرتبة من الأكبر سكانًا للأصغر
    fun search(ctx: Context, query: String, max: Int = 25): List<Place> {
        val q = norm(query)
        if (q.length < 2) return emptyList()
        val out = ArrayList<Place>()
        try {
            ctx.assets.open("cities.tsv.gz").use { raw ->
                BufferedReader(InputStreamReader(GZIPInputStream(raw), Charsets.UTF_8)).use { br ->
                    var line = br.readLine()
                    while (line != null && out.size < max) {
                        val p = line.split('\t')
                        if (p.size >= 7) {
                            if (norm(p[0]).contains(q) || (p[1].isNotEmpty() && norm(p[1]).contains(q))) {
                                val lat = p[3].toDoubleOrNull()
                                val lng = p[4].toDoubleOrNull()
                                if (lat != null && lng != null) {
                                    out.add(Place(p[0], p[1], p[2], lat, lng, p[5], p[6].toIntOrNull() ?: 0))
                                }
                            }
                        }
                        line = br.readLine()
                    }
                }
            }
        } catch (_: Exception) {
        }
        return out
    }
}
