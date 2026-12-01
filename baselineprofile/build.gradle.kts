plugins {
    // AGP is already on the buildscript classpath, so it must be applied without a version.
    id("com.android.test")
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "com.metrolist.music.baselineprofile"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Same override the :app module honours, so the generator always targets the shipped package.
        testInstrumentationRunnerArguments["targetPackage"] =
            System.getenv("METROLIST_APPLICATION_ID")?.takeIf { it.isNotBlank() } ?: "com.songfy.music"
    }

    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true
}

baselineProfile {
    // Any physical device or emulator on API 33+ works; root is not required.
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.uiautomator)
    implementation(libs.benchmark.macro.junit4)
}
