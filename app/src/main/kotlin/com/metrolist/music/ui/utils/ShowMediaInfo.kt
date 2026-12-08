/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.utils

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.icu.text.CompactDecimalFormat
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.MediaInfo
import com.metrolist.music.LocalArtistNameAliases
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.LoudnessLevel
import com.metrolist.music.constants.LoudnessLevelKey
import com.metrolist.music.db.entities.FormatEntity
import com.metrolist.music.db.entities.Song
import com.metrolist.music.ui.component.LocalBottomSheetPageState
import com.metrolist.music.ui.component.shimmer.ShimmerHost
import com.metrolist.music.ui.component.shimmer.TextPlaceholder
import com.metrolist.music.utils.ArtistNameAliases
import com.metrolist.music.utils.rememberEnumPreference
import com.songfy.ui.isSongfyDarkTheme
import java.util.Locale

@Composable
fun getLoudnessLevelLabel(loudnessLevel: LoudnessLevel): String {
    return when (loudnessLevel) {
        LoudnessLevel.AGGRESSIVE -> stringResource(R.string.loudness_level_aggressive)
        LoudnessLevel.LOUD -> stringResource(R.string.loudness_level_loud)
        LoudnessLevel.BALANCED -> stringResource(R.string.loudness_level_balanced)
        LoudnessLevel.QUIET -> stringResource(R.string.loudness_level_quiet)
    }
}

private fun formatCompactMetric(value: Int, locale: Locale): String =
    runCatching {
        CompactDecimalFormat.getInstance(locale, CompactDecimalFormat.CompactStyle.SHORT)
            .apply { maximumFractionDigits = if (value >= 1_000_000) 1 else 0 }
            .format(value)
    }.getOrElse { numberFormatter(value) }

@Composable
fun ShowMediaInfo(videoId: String) {
    if (videoId.isBlank()) return

    var info by remember(videoId) { mutableStateOf<MediaInfo?>(null) }
    var isLoaded by remember(videoId) { mutableStateOf(false) }
    var showTechnicalDetails by remember(videoId) { mutableStateOf(false) }

    val database = LocalDatabase.current
    var song by remember(videoId) { mutableStateOf<Song?>(null) }
    var currentFormat by remember(videoId) { mutableStateOf<FormatEntity?>(null) }

    val playerConnection = LocalPlayerConnection.current
    val currentStreamClient by playerConnection?.currentStreamClient?.collectAsState()
        ?: remember { mutableStateOf(null) }
    val bottomSheetPageState = LocalBottomSheetPageState.current
    val context = LocalContext.current
    val artistNameAliases = LocalArtistNameAliases.current
    val platformLocale = LocalLocale.current.platformLocale

    val loudnessLevel by rememberEnumPreference(
        LoudnessLevelKey,
        defaultValue = LoudnessLevel.BALANCED,
    )
    val targetLufs: Float = loudnessLevel.targetLufs

    LaunchedEffect(videoId) {
        info = YouTube.getMediaInfo(videoId).getOrNull()
        isLoaded = true
    }

    LaunchedEffect(videoId) {
        database.song(videoId).collect {
            song = it
        }
    }

    LaunchedEffect(videoId) {
        database.format(videoId).collect {
            currentFormat = it
        }
    }

    val isDark = isSongfyDarkTheme()
    val primaryTextColor = if (isDark) Color.White else Color(0xFF111318)
    val secondaryTextColor = if (isDark) Color.White.copy(alpha = 0.68f) else Color(0xFF111318).copy(alpha = 0.62f)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
    val donePillBg = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)
    val donePillBorder = if (isDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.10f)

    val unknownStr = stringResource(R.string.unknown)
    val notAvailableStr = stringResource(R.string.not_available)
    val cm = remember(context) {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    }
    val copyToClipboard: (String) -> Unit = { text ->
        cm.setPrimaryClip(ClipData.newPlainText("text", text))
        Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
    }

    val displayTitle = song?.title?.takeIf { it.isNotBlank() }
        ?: info?.title?.takeIf { it.isNotBlank() }
        ?: unknownStr
    val displayArtists = song?.artists?.takeIf { it.isNotEmpty() }?.joinToString(" & ") {
        ArtistNameAliases.resolve(artistNameAliases, it.id, it.name)
    } ?: info?.author?.let {
        ArtistNameAliases.resolve(artistNameAliases, null, it)
    } ?: unknownStr
    val albumDisplay = song?.album?.title?.takeIf { it.isNotBlank() }
        ?: song?.song?.albumName?.takeIf { it.isNotBlank() }
        ?: notAvailableStr
    val releaseDateDisplay = info?.uploadDate?.takeIf { it.isNotBlank() }
        ?: song?.song?.year?.toString()
        ?: notAvailableStr
    val viewsDisplay = info?.viewCount?.let { formatCompactMetric(it, platformLocale) } ?: notAvailableStr
    val likesDisplay = info?.like?.let { formatCompactMetric(it, platformLocale) } ?: notAvailableStr

    val audioSummary = currentFormat?.let { fmt ->
        val bitrate = "${fmt.bitrate / 1000} Kbps"
        val codec = fmt.codecs.substringBefore(".").ifBlank { fmt.mimeType.substringAfter("/") }
        if (codec.isNotBlank()) "$bitrate · $codec" else bitrate
    } ?: notAvailableStr

    val measuredLufs: Double? = currentFormat?.perceptualLoudnessDb
        ?: currentFormat?.loudnessDb?.let { it + LoudnessLevel.AGGRESSIVE.targetLufs }

    val technicalItems = buildList {
        add(stringResource(R.string.media_id) to (song?.id ?: info?.videoId ?: unknownStr))
        if (currentFormat != null) {
            add("Itag" to (currentFormat?.itag?.toString() ?: unknownStr))
            add(stringResource(R.string.stream_client) to (currentStreamClient ?: unknownStr))
            add(stringResource(R.string.mime_type) to (currentFormat?.mimeType ?: unknownStr))
            add(stringResource(R.string.codecs) to (currentFormat?.codecs ?: unknownStr))
            add(stringResource(R.string.bitrate) to (currentFormat?.bitrate?.let { "${it / 1000} Kbps" } ?: unknownStr))
            add(stringResource(R.string.sample_rate) to (currentFormat?.sampleRate?.let { "$it Hz" } ?: unknownStr))
            add(
                stringResource(R.string.loudness) to (
                    measuredLufs?.let { String.format(platformLocale, "%.2f dB", it - targetLufs) } ?: unknownStr
                ),
            )
            add(stringResource(R.string.loudness_level) to getLoudnessLevelLabel(loudnessLevel))
            add(
                stringResource(R.string.volume) to (
                    if (playerConnection != null) "${(playerConnection.player.volume * 100).toInt()}%" else unknownStr
                ),
            )
            add(
                stringResource(R.string.file_size) to (
                    currentFormat?.contentLength?.let { Formatter.formatShortFileSize(context, it) } ?: unknownStr
                ),
            )
        }
        info?.dislike?.let {
            add(stringResource(R.string.dislikes) to formatCompactMetric(it, platformLocale))
        }
        info?.description?.takeIf { it.isNotBlank() }?.let {
            add(stringResource(R.string.description) to it)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // BitChord-style centered header: Song Info + title + artists
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.song_info),
                color = primaryTextColor,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = displayTitle,
                color = primaryTextColor,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = displayArtists,
                color = secondaryTextColor,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }

        SongInfoDivider(dividerColor)

        if (!isLoaded && song == null) {
            ShimmerHost {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    repeat(4) {
                        TextPlaceholder()
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                SongInfoRow(
                    label = stringResource(R.string.artist_type_album),
                    value = albumDisplay,
                    labelColor = secondaryTextColor,
                    valueColor = primaryTextColor,
                    onClick = { copyToClipboard(albumDisplay) },
                )
                SongInfoDivider(dividerColor)

                SongInfoRow(
                    label = stringResource(R.string.release_date),
                    value = releaseDateDisplay,
                    labelColor = secondaryTextColor,
                    valueColor = primaryTextColor,
                    onClick = { copyToClipboard(releaseDateDisplay) },
                )
                SongInfoDivider(dividerColor)

                SongInfoRow(
                    label = stringResource(R.string.plays_views),
                    value = viewsDisplay,
                    labelColor = secondaryTextColor,
                    valueColor = primaryTextColor,
                    onClick = { copyToClipboard(info?.viewCount?.let(::numberFormatter) ?: viewsDisplay) },
                )
                SongInfoDivider(dividerColor)

                SongInfoRow(
                    label = stringResource(R.string.likes),
                    value = likesDisplay,
                    labelColor = secondaryTextColor,
                    valueColor = primaryTextColor,
                    onClick = { copyToClipboard(info?.like?.let(::numberFormatter) ?: likesDisplay) },
                )
                SongInfoDivider(dividerColor)

                SongInfoRow(
                    label = stringResource(R.string.audio_format),
                    value = audioSummary,
                    labelColor = secondaryTextColor,
                    valueColor = primaryTextColor,
                    onClick = { showTechnicalDetails = !showTechnicalDetails },
                )

                AnimatedVisibility(visible = showTechnicalDetails) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        technicalItems.forEach { (label, value) ->
                            SongInfoDivider(dividerColor)
                            SongInfoRow(
                                label = label,
                                value = value,
                                labelColor = secondaryTextColor,
                                valueColor = primaryTextColor,
                                maxLines = if (label == stringResource(R.string.description)) 6 else 2,
                                onClick = { copyToClipboard(value) },
                            )
                        }
                    }
                }
            }
        }

        SongInfoDivider(dividerColor)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(donePillBg)
                    .border(0.75.dp, donePillBorder, RoundedCornerShape(14.dp))
                    .clickable { bottomSheetPageState.dismiss() },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.done),
                    color = primaryTextColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun SongInfoRow(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color,
    maxLines: Int = 1,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = labelColor,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun SongInfoDivider(color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(color),
    )
}
