/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.pages.MoodAndGenres
import com.metrolist.music.db.MusicDatabase
import com.metrolist.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import java.time.LocalDateTime
import javax.inject.Inject

@HiltViewModel
class MoodAndGenresViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val database: MusicDatabase,
) : ViewModel() {
    val moodAndGenres = MutableStateFlow<List<MoodAndGenres>?>(null)
    val categoryThumbnails = MutableStateFlow<Map<String, String>>(emptyMap())
    val replayThumbnail = MutableStateFlow<String?>(null)
    val chartsThumbnail = MutableStateFlow<String?>(null)
    val isRefreshing = MutableStateFlow(false)

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    init {
        val cacheValid = loadCachedThumbnails()
        loadAll(forceRefresh = !cacheValid)
    }

    fun refresh() {
        if (isRefreshing.value) return
        viewModelScope.launch(Dispatchers.IO) {
            isRefreshing.value = true
            try {
                coroutineScope {
                    launch { loadReplayThumbnail() }
                    launch { loadChartsThumbnail() }
                    launch {
                        YouTube
                            .moodAndGenres()
                            .onSuccess { groups ->
                                moodAndGenres.value = groups
                                val items = groups
                                    .flatMap { it.items }
                                    .distinctBy { categoryCacheKey(it) }
                                fetchMissingCategoryThumbnails(items, forceRefresh = false)
                            }.onFailure {
                                reportException(it)
                            }
                    }
                }
            } finally {
                isRefreshing.value = false
            }
        }
    }

    private fun loadAll(forceRefresh: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            loadReplayThumbnail()
        }

        viewModelScope.launch(Dispatchers.IO) {
            if (forceRefresh || chartsThumbnail.value.isNullOrBlank()) {
                loadChartsThumbnail()
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            YouTube
                .moodAndGenres()
                .onSuccess { groups ->
                    moodAndGenres.value = groups
                    val items = groups
                        .flatMap { it.items }
                        .distinctBy { categoryCacheKey(it) }
                    fetchMissingCategoryThumbnails(items, forceRefresh = forceRefresh)
                }.onFailure {
                    reportException(it)
                }
        }
    }

    private suspend fun loadReplayThumbnail() {
        runCatching {
            val recent = database
                .mostPlayedSongs(LocalDateTime.now().minusMonths(1), limit = 1)
                .firstOrNull()
                ?.firstOrNull()
                ?.song
                ?.thumbnailUrl
            val fallback = recent ?: database
                .mostPlayedSongs(LocalDateTime.now().minusYears(5), limit = 1)
                .firstOrNull()
                ?.firstOrNull()
                ?.song
                ?.thumbnailUrl
            if (!fallback.isNullOrBlank()) {
                replayThumbnail.value = fallback
            }
        }
    }

    private suspend fun loadChartsThumbnail() {
        YouTube.getChartsPage().onSuccess { page ->
            val thumb = page.sections
                .asSequence()
                .flatMap { it.items.asSequence() }
                .mapNotNull { it.thumbnail }
                .firstOrNull { it.isNotBlank() }
            if (!thumb.isNullOrBlank()) {
                chartsThumbnail.value = thumb
                saveCachedThumbnails()
            }
        }
    }

    private suspend fun fetchMissingCategoryThumbnails(
        items: List<MoodAndGenres.Item>,
        forceRefresh: Boolean,
    ) {
        val current = categoryThumbnails.value
        val pending = if (forceRefresh) {
            items
        } else {
            items.filter { current[categoryCacheKey(it)].isNullOrBlank() }
        }
        if (pending.isEmpty()) return

        // Cap parallel browse calls to keep memory, CPU, and radio usage low on entry-level devices.
        val semaphore = Semaphore(3)
        pending.chunked(6).forEach { batch ->
            val resolved = coroutineScope {
                batch.map { item ->
                    async {
                        semaphore.withPermit {
                            val key = categoryCacheKey(item)
                            val thumb = YouTube
                                .browse(item.endpoint.browseId, item.endpoint.params)
                                .getOrNull()
                                ?.items
                                ?.asSequence()
                                ?.flatMap { it.items.asSequence() }
                                ?.mapNotNull { it.thumbnail }
                                ?.firstOrNull { it.isNotBlank() }
                            if (!thumb.isNullOrBlank()) key to thumb else null
                        }
                    }
                }.awaitAll().filterNotNull()
            }

            if (resolved.isNotEmpty()) {
                categoryThumbnails.update { existing ->
                    existing + resolved
                }
                saveCachedThumbnails()
            }
        }
    }

    private fun loadCachedThumbnails(): Boolean {
        return runCatching {
            val cachedAt = prefs.getLong(KEY_CACHED_AT, 0L)
            val jsonStr = prefs.getString(KEY_THUMBS_JSON, null) ?: return false
            val json = JSONObject(jsonStr)
            val map = buildMap {
                json.keys().forEach { key ->
                    val value = json.optString(key)
                    if (value.isNotBlank()) {
                        if (key == KEY_CHARTS_THUMB) {
                            chartsThumbnail.value = value
                        } else {
                            put(key, value)
                        }
                    }
                }
            }
            if (map.isNotEmpty()) {
                categoryThumbnails.value = map
            }
            (System.currentTimeMillis() - cachedAt) < CACHE_TTL_MS
        }.getOrDefault(false)
    }

    private fun saveCachedThumbnails() {
        runCatching {
            val json = JSONObject()
            categoryThumbnails.value.forEach { (k, v) ->
                json.put(k, v)
            }
            chartsThumbnail.value?.let { json.put(KEY_CHARTS_THUMB, it) }
            prefs.edit()
                .putLong(KEY_CACHED_AT, System.currentTimeMillis())
                .putString(KEY_THUMBS_JSON, json.toString())
                .apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "search_browse_thumbs_cache"
        private const val KEY_CACHED_AT = "cached_at_ms"
        private const val KEY_THUMBS_JSON = "thumbs_json"
        private const val KEY_CHARTS_THUMB = "__charts__"
        private const val CACHE_TTL_MS = 24L * 60L * 60L * 1000L

        fun categoryCacheKey(item: MoodAndGenres.Item): String =
            "${item.endpoint.browseId}_${item.endpoint.params.orEmpty()}"
    }
}
