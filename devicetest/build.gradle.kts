plugins {
    id("sleep.android.test")
}

android {
    namespace = "com.sujal.sleeptimer.devicetest"
    buildFeatures.buildConfig = true
    defaultConfig {
        buildConfigField("String", "TARGET_PACKAGE", "\"com.sujal.sleeptimer.benchmark\"")
    }
    buildTypes.create("benchmarkRelease") {
        isDebuggable = true
        signingConfig = signingConfigs.getByName("debug")
        matchingFallbacks += "release"
    }
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.truth)
}

// The tests need something to stop, so the player goes to the phone together with the app.
tasks.matching { it.name.startsWith("connected") && it.name.endsWith("AndroidTest") }.configureEach {
    dependsOn(":tools:testplayer:installDebug")
}
