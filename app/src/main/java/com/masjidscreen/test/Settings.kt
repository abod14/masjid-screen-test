package com.masjidscreen.test

import android.content.Context

data class City(
    val id: String,
    val ar: String,
    val en: String,
    val lat: Double,
    val lng: Double,
    val tz: String,
    val method: String
)

object Cities {
    // مدن للتجربة فقط. الطرق المستخدمة: UMM_AL_QURA, MUSLIM_WORLD_LEAGUE, EGYPTIAN, KARACHI, NORTH_AMERICA, SINGAPORE
    val all = listOf(
        City("riyadh", "الرياض", "Riyadh", 24.7136, 46.6753, "Asia/Riyadh", "UMM_AL_QURA"),
        City("makkah", "مكة المكرمة", "Makkah", 21.3891, 39.8579, "Asia/Riyadh", "UMM_AL_QURA"),
        City("madinah", "المدينة المنورة", "Madinah", 24.5247, 39.5692, "Asia/Riyadh", "UMM_AL_QURA"),
        City("jeddah", "جدة", "Jeddah", 21.4858, 39.1925, "Asia/Riyadh", "UMM_AL_QURA"),
        City("dammam", "الدمام", "Dammam", 26.4207, 50.0888, "Asia/Riyadh", "UMM_AL_QURA"),
        City("abha", "أبها", "Abha", 18.2164, 42.5053, "Asia/Riyadh", "UMM_AL_QURA"),
        City("tabuk", "تبوك", "Tabuk", 28.3838, 36.5550, "Asia/Riyadh", "UMM_AL_QURA"),
        City("buraydah", "بريدة", "Buraydah", 26.3260, 43.9750, "Asia/Riyadh", "UMM_AL_QURA"),
        City("dubai", "دبي", "Dubai", 25.2048, 55.2708, "Asia/Dubai", "MUSLIM_WORLD_LEAGUE"),
        City("kuwait", "الكويت", "Kuwait City", 29.3759, 47.9774, "Asia/Kuwait", "MUSLIM_WORLD_LEAGUE"),
        City("doha", "الدوحة", "Doha", 25.2854, 51.5310, "Asia/Qatar", "MUSLIM_WORLD_LEAGUE"),
        City("muscat", "مسقط", "Muscat", 23.5880, 58.3829, "Asia/Muscat", "MUSLIM_WORLD_LEAGUE"),
        City("cairo", "القاهرة", "Cairo", 30.0444, 31.2357, "Africa/Cairo", "EGYPTIAN"),
        City("amman", "عمّان", "Amman", 31.9454, 35.9284, "Asia/Amman", "MUSLIM_WORLD_LEAGUE"),
        City("baghdad", "بغداد", "Baghdad", 33.3152, 44.3661, "Asia/Baghdad", "MUSLIM_WORLD_LEAGUE"),
        City("istanbul", "إسطنبول", "Istanbul", 41.0082, 28.9784, "Europe/Istanbul", "MUSLIM_WORLD_LEAGUE"),
        City("casablanca", "الدار البيضاء", "Casablanca", 33.5731, -7.5898, "Africa/Casablanca", "MUSLIM_WORLD_LEAGUE"),
        City("khartoum", "الخرطوم", "Khartoum", 15.5007, 32.5599, "Africa/Khartoum", "EGYPTIAN"),
        City("london", "لندن", "London", 51.5072, -0.1276, "Europe/London", "MUSLIM_WORLD_LEAGUE"),
        City("paris", "باريس", "Paris", 48.8566, 2.3522, "Europe/Paris", "MUSLIM_WORLD_LEAGUE"),
        City("newyork", "نيويورك", "New York", 40.7128, -74.0060, "America/New_York", "NORTH_AMERICA"),
        City("karachi", "كراتشي", "Karachi", 24.8607, 67.0011, "Asia/Karachi", "KARACHI"),
        City("dhaka", "دكا", "Dhaka", 23.8103, 90.4125, "Asia/Dhaka", "KARACHI"),
        City("jakarta", "جاكرتا", "Jakarta", -6.2088, 106.8456, "Asia/Jakarta", "SINGAPORE"),
        City("kualalumpur", "كوالالمبور", "Kuala Lumpur", 3.1390, 101.6869, "Asia/Kuala_Lumpur", "SINGAPORE")
    )

    fun byId(id: String): City = all.firstOrNull { it.id == id } ?: all.first()
}

object Themes {
    // اسم الثيم -> (اللون, الاسم بالعربي)
    val all = linkedMapOf(
        "green" to Pair(0xE60B6B3A.toInt(), "أخضر"),
        "blue" to Pair(0xE61F4E8C.toInt(), "أزرق"),
        "gold" to Pair(0xE68A6D1D.toInt(), "ذهبي"),
        "dark" to Pair(0xE6222222.toInt(), "داكن")
    )

    fun color(id: String): Int = (all[id] ?: all.getValue("green")).first
}

object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)

    fun city(c: Context): City = Cities.byId(p(c).getString("city", "riyadh") ?: "riyadh")
    fun lang(c: Context): String = p(c).getString("lang", "ar") ?: "ar"
    fun theme(c: Context): String = p(c).getString("theme", "green") ?: "green"
    fun pos(c: Context): String = p(c).getString("pos", "top") ?: "top"

    fun save(c: Context, city: String?, lang: String?, theme: String?, pos: String?) {
        val e = p(c).edit()
        if (city != null && Cities.all.any { it.id == city }) e.putString("city", city)
        if (lang == "ar" || lang == "en") e.putString("lang", lang)
        if (theme != null && Themes.all.containsKey(theme)) e.putString("theme", theme)
        if (pos == "top" || pos == "bottom") e.putString("pos", pos)
        e.apply()
    }
}
