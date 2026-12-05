/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.blend

import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.roundToInt

@Serializable
data class BlendTrack(
    val id: String,
    val t: String,
    val a: String,
    val img: String? = null,
)

@Serializable
data class BlendSnapshot(
    val v: Int = 1,
    val name: String,
    val month: String,
    val songs: List<BlendTrack>,
    val artists: List<String>,
)

enum class BlendSource(val label: String) {
    BOTH("Both"),
    YOU("You"),
    FRIEND("Friend"),
    BRIDGE("Bridge"),
}

data class BlendedTrack(
    val track: BlendTrack,
    val source: BlendSource,
)

data class BlendResult(
    val myName: String,
    val partnerName: String,
    val matchPercent: Int,
    val sharedArtists: List<String>,
    val tracks: List<BlendedTrack>,
)

object BlendCodec {
    private const val PREFIX = "SONGFY-BLEND:"
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(snapshot: BlendSnapshot): String {
        val raw = json.encodeToString(snapshot).toByteArray(Charsets.UTF_8)
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { it.write(raw) }
        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP or Base64.URL_SAFE)
        return "$PREFIX$b64"
    }

    fun decode(input: String): Result<BlendSnapshot> = runCatching {
        val trimmed = input.trim()
        val payload = when {
            trimmed.startsWith(PREFIX) -> trimmed.removePrefix(PREFIX)
            trimmed.contains(PREFIX) -> trimmed.substringAfter(PREFIX).substringBefore(" ").substringBefore("\n")
            else -> trimmed
        }
        val compressed = Base64.decode(payload, Base64.NO_WRAP or Base64.URL_SAFE)
        val raw = GZIPInputStream(ByteArrayInputStream(compressed)).use { it.readBytes() }
        json.decodeFromString<BlendSnapshot>(raw.toString(Charsets.UTF_8))
    }

    fun computeBlend(
        mine: BlendSnapshot,
        partner: BlendSnapshot,
        bridgeTracks: List<BlendTrack> = emptyList(),
    ): BlendResult {
        val myIds = mine.songs.map { it.id }.toSet()
        val partnerIds = partner.songs.map { it.id }.toSet()
        val sharedIds = myIds.intersect(partnerIds)
        val unionIds = myIds.union(partnerIds)

        val myArtistsNorm = mine.artists.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        val partnerArtistsNorm = partner.artists.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        val sharedArtistsNorm = myArtistsNorm.intersect(partnerArtistsNorm)
        val unionArtistsNorm = myArtistsNorm.union(partnerArtistsNorm)

        val songRatio = if (unionIds.isNotEmpty()) sharedIds.size.toFloat() / unionIds.size else 0f
        val artistRatio = if (unionArtistsNorm.isNotEmpty()) sharedArtistsNorm.size.toFloat() / unionArtistsNorm.size else 0f

        // Weighted taste match with a friendly floor when both users have listening history
        val rawScore = (songRatio * 0.55f + artistRatio * 0.45f)
        val matchPercent = if (mine.songs.isEmpty() || partner.songs.isEmpty()) {
            0
        } else {
            (28f + rawScore * 72f).roundToInt().coerceIn(15, 100)
        }

        val sharedArtistNames = mine.artists.filter { it.trim().lowercase() in sharedArtistsNorm }.distinct()

        // Build interleaved track list: Shared first, then alternating You / Friend, with Bridge tracks woven in
        val seen = HashSet<String>()
        val merged = mutableListOf<BlendedTrack>()

        mine.songs.filter { it.id in sharedIds }.forEach { t ->
            if (seen.add(t.id)) merged.add(BlendedTrack(t, BlendSource.BOTH))
        }

        val myUnique = mine.songs.filter { it.id !in seen }
        val partnerUnique = partner.songs.filter { it.id !in seen }
        val bridgeQueue = bridgeTracks.filter { it.id !in seen }.toMutableList()

        val maxLen = maxOf(myUnique.size, partnerUnique.size)
        for (i in 0 until maxLen) {
            if (i < myUnique.size && seen.add(myUnique[i].id)) {
                merged.add(BlendedTrack(myUnique[i], BlendSource.YOU))
            }
            if (i < partnerUnique.size && seen.add(partnerUnique[i].id)) {
                merged.add(BlendedTrack(partnerUnique[i], BlendSource.FRIEND))
            }
            if (i % 2 == 1 && bridgeQueue.isNotEmpty()) {
                val b = bridgeQueue.removeAt(0)
                if (seen.add(b.id)) merged.add(BlendedTrack(b, BlendSource.BRIDGE))
            }
        }
        bridgeQueue.forEach { b ->
            if (seen.add(b.id)) merged.add(BlendedTrack(b, BlendSource.BRIDGE))
        }

        return BlendResult(
            myName = mine.name.ifBlank { "You" },
            partnerName = partner.name.ifBlank { "Friend" },
            matchPercent = matchPercent,
            sharedArtists = sharedArtistNames,
            tracks = merged.take(36),
        )
    }
}
