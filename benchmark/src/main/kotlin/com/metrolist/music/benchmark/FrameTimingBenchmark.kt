/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Frame timing for the flows named in the performance brief. Run with:
 *
 *     ./gradlew :benchmark:connectedFossBenchmarkAndroidTest \
 *         -Pandroid.testInstrumentationRunnerArguments.class=com.metrolist.music.benchmark.FrameTimingBenchmark
 *
 * Each test reports frameDurationCpuMs / frameOverrunMs p50, p90, p99. The liquid-glass toggle is a
 * persisted app preference, not an instrumentation argument, so set it in the app before a run and
 * do the whole class twice: once with glass ON, once with glass OFF.
 */
@RunWith(AndroidJUnit4::class)
class FrameTimingBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    private val targetPackage: String
        get() =
            InstrumentationRegistry.getArguments().getString("targetPackage")
                ?: "com.songfy.music"

    @Test
    fun homeScroll() =
        measure {
            device.swipeUpOnContent()
            device.swipeUpOnContent()
            device.swipeDownOnContent()
            device.swipeDownOnContent()
            device.swipeLeftOnRow()
        }

    @Test
    fun tabSwitch() =
        measure {
            device.tapTab("Library")
            device.waitForIdle()
            device.tapTab("Home")
            device.waitForIdle()
        }

    @Test
    fun playerExpand() =
        measure {
            device.tapMiniPlayer()
            device.waitForIdle()
            device.pressBack()
            device.waitForIdle()
        }

    @Test
    fun navigationTransition() =
        measure {
            device.tapFirstContentCard()
            device.waitForIdle()
            device.pressBack()
            device.waitForIdle()
        }

    private fun measure(block: MacrobenchmarkScope.() -> Unit) =
        benchmarkRule.measureRepeated(
            packageName = targetPackage,
            metrics = listOf(FrameTimingMetric()),
            iterations = 5,
            startupMode = StartupMode.WARM,
            compilationMode = CompilationMode.Partial(),
        ) {
            pressHome()
            startActivityAndWait()
            device.waitForIdle()
            block()
        }
}

internal fun UiDevice.swipeUpOnContent() {
    val cx = displayWidth / 2
    swipe(cx, (displayHeight * 0.70f).toInt(), cx, (displayHeight * 0.35f).toInt(), 20)
}

internal fun UiDevice.swipeDownOnContent() {
    val cx = displayWidth / 2
    swipe(cx, (displayHeight * 0.35f).toInt(), cx, (displayHeight * 0.70f).toInt(), 20)
}

internal fun UiDevice.swipeLeftOnRow() {
    val y = (displayHeight * 0.40f).toInt()
    swipe((displayWidth * 0.85f).toInt(), y, (displayWidth * 0.15f).toInt(), y, 20)
}

internal fun UiDevice.tapTab(label: String) {
    val tab = findObject(By.text(label)) ?: error("nav tab '$label' not found")
    tab.click()
}

internal fun UiDevice.tapMiniPlayer() {
    val threshold = (displayHeight * 0.75f).toInt()
    val target =
        findObjects(By.clickable(true))
            .filter { it.visibleBounds.top >= threshold }
            .maxByOrNull { it.visibleBounds.width() }
            ?: error("mini player not found")
    target.click()
}

internal fun UiDevice.tapFirstContentCard() {
    val top = (displayHeight * 0.15f).toInt()
    val bottom = (displayHeight * 0.65f).toInt()
    val minWidth = (displayWidth * 0.3f).toInt()
    val target =
        findObjects(By.clickable(true))
            .filter {
                it.visibleBounds.top >= top &&
                    it.visibleBounds.bottom <= bottom &&
                    it.visibleBounds.width() >= minWidth
            }
            .minByOrNull { it.visibleBounds.top }
            ?: error("no content card found")
    target.click()
}
