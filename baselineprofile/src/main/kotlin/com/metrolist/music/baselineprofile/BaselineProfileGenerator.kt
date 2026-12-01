/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the critical user journeys listed in the performance brief into a Baseline Profile.
 *
 * Run on a connected device with:
 *
 *     ./gradlew :app:generateFossBaselineProfile
 *
 * The result is copied to `app/src/foss/generated/baselineProfiles/`.
 *
 * The selectors below are derived from the real string resources (`home`, `filter_library`,
 * `search`, `settings`). They are the only part of this file that a device run can invalidate,
 * so if a journey throws "not found" on a real device, fix the selector, not the journey order.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    private val targetPackage: String
        get() =
            InstrumentationRegistry.getArguments().getString("targetPackage")
                ?: "com.songfy.music"

    @Test
    fun coldStartAndCoreJourneys() =
        baselineProfileRule.collect(
            packageName = targetPackage,
            includeInStartupProfile = true,
        ) {
            // Cold start -> Home.
            startActivityAndWait()
            device.waitForIdle()

            // Home vertical scroll, both directions.
            repeat(3) { device.swipeUpOnContent() }
            repeat(2) { device.swipeDownOnContent() }

            // Horizontal carousels / rows.
            repeat(3) { device.swipeLeftOnRow() }

            // Tab switches.
            device.tapTab("Library")
            device.waitForIdle()
            device.tapTab("Home")
            device.waitForIdle()

            // Open and collapse the bottom-sheet player.
            device.tapMiniPlayer()
            device.waitForIdle()
            device.pressBack()
            device.waitForIdle()

            // Settings push + pop.
            device.findObject(By.desc("Settings"))?.click()
            device.waitForIdle()
            device.pressBack()
            device.waitForIdle()

            // Album / artist push + pop (any card on Home).
            device.tapFirstContentCard()
            device.waitForIdle()
            device.pressBack()
            device.waitForIdle()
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

/**
 * The mini player is the widest clickable node inside the bottom navigation bar. Matching it by
 * bounds avoids depending on the currently playing title.
 */
internal fun UiDevice.tapMiniPlayer() {
    val threshold = (displayHeight * 0.75f).toInt()
    val target =
        findObjects(By.clickable(true))
            .filter { it.visibleBounds.top >= threshold }
            .maxByOrNull { it.visibleBounds.width() }
            ?: error("mini player not found")
    target.click()
}

/** Any large clickable card in the middle of the screen: opens album, artist, playlist or song. */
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
