/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold start benchmarks. Runs against the shipped (minified) release build:
 *
 *     ./gradlew :benchmark:connectedFossBenchmarkAndroidTest
 *
 * Reports timeToInitialDisplayMs per iteration; compare the "NoProfile" and "BaselineProfile"
 * cases to see what the shipped profile is actually buying.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    private val targetPackage: String
        get() =
            InstrumentationRegistry.getArguments().getString("targetPackage")
                ?: "com.songfy.music"

    @Test
    fun coldStartupNoProfile() = coldStartup(CompilationMode.None())

    @Test
    fun coldStartupBaselineProfile() =
        coldStartup(CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require))

    private fun coldStartup(compilationMode: CompilationMode) =
        benchmarkRule.measureRepeated(
            packageName = targetPackage,
            metrics = listOf(StartupTimingMetric()),
            iterations = 10,
            startupMode = StartupMode.COLD,
            compilationMode = compilationMode,
        ) {
            pressHome()
            startActivityAndWait()
        }
}
