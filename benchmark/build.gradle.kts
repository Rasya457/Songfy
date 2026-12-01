plugins {
    // AGP is already on the buildscript classpath, so it must be applied without a version.
    id("com.android.test")
}

android {
    namespace = "com.metrolist.music.benchmark"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        testInstrumentationRunnerArguments["targetPackage"] =
            System.getenv("METROLIST_APPLICATION_ID")?.takeIf { it.isNotBlank() } ?: "com.songfy.music"
    }

    // Mirrors :app so benchmark variants line up 1:1 with the app variants.
    flavorDimensions += listOf("variant")
    productFlavors {
        create("foss") { dimension = "variant" }
        create("gms") { dimension = "variant" }
        create("izzy") { dimension = "variant" }
    }

    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true

    buildTypes {
        // Matches :app's `benchmark` build type so this module tests that variant.
        create("benchmark") {
            isDebuggable = true
            signingConfig = getByName("debug").signingConfig
            matchingFallbacks += listOf("release")
        }
    }
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.uiautomator)
    implementation(libs.benchmark.macro.junit4)
}
