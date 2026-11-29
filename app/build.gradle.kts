plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.masjidscreen.test"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.masjidscreen.test"
        minSdk = 26
        targetSdk = 34
        versionCode = 5
        versionName = "0.5-test"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // حساب مواقيت الصلاة داخل الجهاز (بدون نت)
    implementation("com.batoulapps.adhan:adhan:1.2.1")
    // سيرفر صغير داخل التلفزيون لصفحة الإعداد
    implementation("org.nanohttpd:nanohttpd:2.3.1")
    // رسم الباركود
    implementation("com.google.zxing:core:3.5.3")
}
