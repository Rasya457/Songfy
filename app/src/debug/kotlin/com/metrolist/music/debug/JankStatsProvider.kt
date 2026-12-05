/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.debug

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.metrics.performance.FrameData
import androidx.metrics.performance.JankStats
import java.util.Locale
import java.util.WeakHashMap

/**
 * Debug-only frame timing instrumentation.
 *
 * Attaches one [JankStats] tracker per Activity window and logs the jank rate plus frame duration
 * percentiles for that window every [REPORT_INTERVAL_MS]. Lives in the `debug` source set, so it is
 * never compiled into a release build.
 *
 * Read with:
 *
 *     adb logcat -s SongfyJank
 *
 * Attribution is per Activity, not per screen: the app is a single Activity with Compose
 * navigation, and the current route is not exposed to the debug source set. Per-scenario numbers
 * come from the `:benchmark` module instead.
 */
class JankStatsProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        val application = context?.applicationContext as? Application ?: return false
        application.registerActivityLifecycleCallbacks(ActivityFrames())
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    private class ActivityFrames : Application.ActivityLifecycleCallbacks {
        private val recorders = WeakHashMap<Activity, JankStats>()
        private val frames = WeakHashMap<Activity, FrameWindow>()

        override fun onActivityResumed(activity: Activity) {
            val window = frames.getOrPut(activity) { FrameWindow(activity.javaClass.simpleName) }
            val stats =
                recorders.getOrPut(activity) {
                    JankStats.createAndTrack(activity.window) { frame -> window.record(frame) }
                }
            stats.isTrackingEnabled = true
        }

        override fun onActivityPaused(activity: Activity) {
            recorders[activity]?.isTrackingEnabled = false
            frames[activity]?.flush()
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

        override fun onActivityStarted(activity: Activity) = Unit

        override fun onActivityStopped(activity: Activity) = Unit

        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

        override fun onActivityDestroyed(activity: Activity) {
            recorders.remove(activity)?.isTrackingEnabled = false
            frames.remove(activity)?.flush()
        }
    }

    private class FrameWindow(private val label: String) {
        private val durationsUs = ArrayList<Long>(WINDOW_FRAMES)
        private var jankyFrames = 0
        private var windowStart = SystemClock.elapsedRealtime()

        fun record(frame: FrameData) {
            durationsUs.add(frame.frameDurationUiNanos / 1_000)
            if (frame.isJank) jankyFrames++
            val elapsed = SystemClock.elapsedRealtime() - windowStart
            if (durationsUs.size >= WINDOW_FRAMES || elapsed >= REPORT_INTERVAL_MS) {
                flush()
                windowStart = SystemClock.elapsedRealtime()
            }
        }

        fun flush() {
            val count = durationsUs.size
            if (count == 0) return
            val sorted = durationsUs.sorted()
            val jankRate = jankyFrames * 100.0 / count
            Log.i(
                TAG,
                String.format(
                    Locale.US,
                    "%s frames=%d jank=%.1f%% p50=%dus p90=%dus p99=%dus",
                    label,
                    count,
                    jankRate,
                    sorted[count / 2],
                    sorted[count * 9 / 10],
                    sorted[(count * 99 / 100).coerceAtMost(count - 1)],
                ),
            )
            durationsUs.clear()
            jankyFrames = 0
        }
    }

    private companion object {
        const val TAG = "SongfyJank"
        const val REPORT_INTERVAL_MS = 5_000L
        const val WINDOW_FRAMES = 300
    }
}
