plugins {
    id("com.android.application")
    id("com.google.gms.google-services")
}
// The Android test runner (used by app/src/androidTest) puts its own Kotlin libraries in configurations
// named "_internal-...". Leave those alone, or the runner fails with ClassNotFoundException.
configurations.matching { !it.name.startsWith("_internal") }.configureEach {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk7")
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
}
android { namespace = "com.purrfolio.mco1"; compileSdk = 35
    defaultConfig { applicationId = "com.purrfolio.mco1"; minSdk = 24; targetSdk = 35; versionCode = 1; versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner" }
    buildFeatures { viewBinding = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}

dependencies {
    implementation("androidx.core:core:1.13.0");
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))
    implementation("com.google.firebase:firebase-auth:25.0.0")
    implementation("com.google.firebase:firebase-firestore:27.2.0")
    // 8.1 / 8.2 Pet ID QR: ZXing draws the QR, and its embedded camera screen scans one.
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")

    // Local unit tests (app/src/test). org.json gives the tests a working JSONObject;
    // Android's own copy only exists on a phone.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")

    // Instrumented tests (app/src/androidTest). They run on an emulator or phone, for checks that
    // need real Android views, such as what TalkBack reads from a row.
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
}
