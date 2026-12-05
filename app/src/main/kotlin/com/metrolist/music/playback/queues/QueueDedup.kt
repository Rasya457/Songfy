/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.playback.queues

import android.content.Context
import androidx.media3.common.MediaItem
import com.metrolist.music.extensions.metadata
import com.metrolist.music.models.MediaMetadata
import kotlin.random.Random

// Release-noise tags that do not make a different recording. Live/remix/acoustic tags are kept on purpose.
private val NoiseTag =
    Regex(
        """[(\[{][^)\]}]*\b(official|music video|video|audio|lyrics?|lyric video|visuali[sz]er|hd|hq|4k|mv|m/v)\b[^)\]}]*[)\]}]""",
        RegexOption.IGNORE_CASE,
    )
private val NonAlphanumeric = Regex("""[^\p{L}\p{N}]+""")

/**
 * Identity of a song regardless of which upload it came from, so the "Official Video" and the "Audio"
 * of the same track collapse into one entry. Null when there is no usable title.
 */
fun MediaMetadata.songKey(): String? {
    val cleanTitle = NonAlphanumeric.replace(NoiseTag.replace(title, " ").lowercase(), " ").trim()
    if (cleanTitle.isEmpty()) return null
    val artist = artists.firstOrNull()?.name?.lowercase()?.let { NonAlphanumeric.replace(it, " ").trim() }.orEmpty()
    return "$cleanTitle|$artist"
}

fun MediaItem.songKey(): String? = metadata?.songKey()

/** Keeps the first occurrence of each song, matched by video id and by [songKey]. */
fun List<MediaItem>.dedupeBySong(): List<MediaItem> {
    val seenIds = HashSet<String>()
    val seenKeys = HashSet<String>()
    return filter { item ->
        val key = item.songKey()
        seenIds.add(item.mediaId) && (key == null || seenKeys.add(key))
    }
}

/** Same as [dedupeBySong] but keeps [Queue.Status.mediaItemIndex] pointing at the song that was playing. */
fun Queue.Status.dedupeBySong(): Queue.Status {
    val deduped = items.dedupeBySong()
    if (deduped.size == items.size) return this
    val start = items.getOrNull(mediaItemIndex)
    val newIndex =
        start?.let { s ->
            deduped.indexOfFirst { it.mediaId == s.mediaId }.takeIf { it >= 0 }
                ?: s.songKey()?.let { key -> deduped.indexOfFirst { it.songKey() == key }.takeIf { it >= 0 } }
        } ?: 0
    return copy(items = deduped, mediaItemIndex = newIndex)
}

private const val RADIO_VARIETY_PREFS = "radio_variety_prefs"
private const val KEY_LRU_SEEDS = "lru_seeds"
private const val MAX_TRACKED_SEEDS = 24
private const val MAX_HISTORY_PER_SEED = 12
private const val RECORD_TOP_K = 6

/**
 * Re-orders genre-matched radio Up Next tracks so replaying the same seed song produces a fresh
 * sequence across sessions (even the next day), pushing recently queued front tracks behind unseen
 * candidates while preserving genre relevance and per-artist variety.
 */
fun diversifyRadioUpNext(
    context: Context,
    seedId: String,
    candidates: List<MediaItem>,
): List<MediaItem> {
    if (candidates.size <= 1 || seedId.isBlank()) return candidates

    val prefs = context.getSharedPreferences(RADIO_VARIETY_PREFS, Context.MODE_PRIVATE)
    val seedKey = "seed_$seedId"
    val recentKeysList = prefs.getString(seedKey, "")
        .orEmpty()
        .split("\n")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    val recentSet = recentKeysList.toHashSet()

    val indexed = candidates.mapIndexed { idx, item -> idx to item }
    val (seen, unseen) = indexed.partition { (_, item) ->
        (item.songKey() ?: item.mediaId) in recentSet
    }

    fun rankPool(pool: List<Pair<Int, MediaItem>>): List<MediaItem> {
        if (pool.size <= 1) return pool.map { it.second }
        val total = candidates.size.toFloat().coerceAtLeast(1f)
        val remaining = pool.map { (origIdx, item) ->
            // Earlier items in YouTube.related / RDAMVM are closest in genre; add bounded random
            // jitter so songs in the top genre band rotate freely across listens.
            val genreScore = (1f - (origIdx / total)) * 1.1f + Random.nextFloat() * 1.25f
            item to genreScore
        }.toMutableList()

        val result = ArrayList<MediaItem>(remaining.size)
        val artistCounts = HashMap<String, Int>()
        while (remaining.isNotEmpty()) {
            var bestIdx = 0
            var bestScore = Float.NEGATIVE_INFINITY
            for (i in remaining.indices) {
                val (item, baseScore) = remaining[i]
                val primaryArtist = item.metadata?.artists?.firstOrNull()?.let { it.id ?: it.name }
                val repeats = if (primaryArtist != null) artistCounts[primaryArtist] ?: 0 else 0
                val effectiveScore = baseScore - repeats * 0.95f
                if (effectiveScore > bestScore) {
                    bestScore = effectiveScore
                    bestIdx = i
                }
            }
            val (chosen, _) = remaining.removeAt(bestIdx)
            result.add(chosen)
            val primaryArtist = chosen.metadata?.artists?.firstOrNull()?.let { it.id ?: it.name }
            if (primaryArtist != null) {
                artistCounts[primaryArtist] = (artistCounts[primaryArtist] ?: 0) + 1
            }
        }
        return result
    }

    val diversified = rankPool(unseen) + rankPool(seen)

    // Persist the new top Up Next picks so the next play of this seed song rotates cleanly.
    val newPicks = diversified.take(RECORD_TOP_K).map { it.songKey() ?: it.mediaId }
    val updatedHistory = (recentKeysList.filter { it !in newPicks } + newPicks).takeLast(MAX_HISTORY_PER_SEED)
    val lru = prefs.getString(KEY_LRU_SEEDS, "")
        .orEmpty()
        .split("\n")
        .map { it.trim() }
        .filter { it.isNotEmpty() && it != seedId }
        .toMutableList()
    lru.add(seedId)

    val editor = prefs.edit()
        .putString(seedKey, updatedHistory.joinToString("\n"))
    while (lru.size > MAX_TRACKED_SEEDS) {
        val evicted = lru.removeAt(0)
        editor.remove("seed_$evicted")
    }
    editor.putString(KEY_LRU_SEEDS, lru.joinToString("\n")).apply()

    return diversified
}
