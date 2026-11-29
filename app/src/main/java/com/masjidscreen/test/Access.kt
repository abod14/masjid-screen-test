package com.masjidscreen.test

import java.security.SecureRandom

// رمز قصير داخل الباركود: بدونه لا تفتح صفحة الإعداد ولا تحفظ شيئًا.
// يتجدد كل مرة تُفتح شاشة التطبيق على التلفزيون، وبعد 20 محاولة خاطئة.
object Access {
    private val rnd = SecureRandom()

    @Volatile
    var code: String = newCode()
        private set

    @Volatile
    private var fails = 0

    private fun newCode(): String = String.format("%06d", rnd.nextInt(1000000))

    fun renew() {
        code = newCode()
        fails = 0
    }

    // محاولة خاطئة: بعد 20 يتغير الرمز تلقائيًا
    fun fail() {
        fails++
        if (fails >= 20) renew()
    }
}
