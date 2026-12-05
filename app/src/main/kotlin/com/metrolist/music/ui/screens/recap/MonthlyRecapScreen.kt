/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.recap

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.graphics.ColorUtils
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.metrolist.music.R
import com.metrolist.music.ui.component.LiquidGlassDropdownMenu
import com.metrolist.music.ui.component.applePressScale
import com.metrolist.music.ui.component.rememberReducedMotion
import com.songfy.ui.isSongfyDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val TOTAL_SLIDES = 5
private val ReplayObsidian = Color(0xFF0A0A0D)
private val ReplayGlassFill = Color.White.copy(alpha = 0.08f)
private val ReplayGlassBorder = Color.White.copy(alpha = 0.14f)

@Composable
fun MonthlyRecapScreen(
    navController: NavController,
    viewModel: MonthlyRecapViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()

    var currentSlide by remember { mutableIntStateOf(0) }
    var showMonthMenu by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }

    // Drive ambient atmosphere directly from the user's real album/artist art (Apple Music Replay style)
    val ambientArtworkUrl = when (currentSlide) {
        3 -> state.topArtists.firstOrNull()?.artist?.thumbnailUrl ?: state.topSongs.firstOrNull()?.thumbnailUrl
        else -> state.topSongs.firstOrNull()?.thumbnailUrl
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ReplayObsidian)
            .pointerInput(state.topSongs.isEmpty()) {
                detectTapGestures { offset ->
                    if (state.topSongs.isEmpty()) return@detectTapGestures
                    if (offset.x < size.width * 0.35f) {
                        if (currentSlide > 0) currentSlide--
                    } else {
                        if (currentSlide < TOTAL_SLIDES - 1) currentSlide++
                    }
                }
            },
    ) {
        // Subtle album-art ambient glow layer (monochrome dark + real cover light, zero generic purple)
        if (!ambientArtworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = ambientArtworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .let { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) it.blur(72.dp) else it }
                    .graphicsLayer {
                        scaleX = 1.25f
                        scaleY = 1.25f
                        alpha = 0.30f
                    },
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0xFF09090B).copy(alpha = 0.72f),
                        0.45f to Color(0xFF0A0A0E).copy(alpha = 0.78f),
                        1.0f to Color(0xFF070709).copy(alpha = 0.96f),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            // Story progress segments
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                repeat(TOTAL_SLIDES) { idx ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (idx <= currentSlide) Color.White else Color.White.copy(alpha = 0.22f),
                            ),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Header: Month Picker pill + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box {
                    val monthInteraction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .applePressScale(monthInteraction, pressedScale = 0.95f)
                            .clip(RoundedCornerShape(50))
                            .background(ReplayGlassFill)
                            .border(0.5.dp, ReplayGlassBorder, RoundedCornerShape(50))
                            .clickable(
                                interactionSource = monthInteraction,
                                indication = null,
                            ) { showMonthMenu = true }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = state.monthLabel,
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            painter = painterResource(R.drawable.expand_more),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    LiquidGlassDropdownMenu(
                        expanded = showMonthMenu,
                        onDismissRequest = { showMonthMenu = false },
                    ) {
                        val fmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
                        state.availableMonths.forEach { month ->
                            DropdownMenuItem(
                                text = { Text(month.format(fmt)) },
                                onClick = {
                                    showMonthMenu = false
                                    currentSlide = 0
                                    viewModel.selectMonth(month)
                                },
                            )
                        }
                    }
                }

                IconButton(onClick = { navController.navigateUp() }) {
                    Icon(
                        painter = painterResource(R.drawable.close),
                        contentDescription = "Close",
                        tint = Color.White,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Main Slide Content
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    state.isLoading -> {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp)
                    }

                    state.topSongs.isEmpty() -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.music_note),
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.5f),
                                modifier = Modifier.size(52.dp),
                            )
                            Text(
                                text = "Belum ada recap di ${state.monthLabel}",
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Putar beberapa lagu dulu atau pilih bulan lain di atas.",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 13.5.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    else -> {
                        AnimatedContent(
                            targetState = currentSlide,
                            transitionSpec = {
                                if (reducedMotion) {
                                    fadeIn(tween(150)) togetherWith fadeOut(tween(120))
                                } else {
                                    val forward = targetState >= initialState
                                    val offsetFactor = if (forward) 1 else -1
                                    (slideInHorizontally(spring(dampingRatio = 1f, stiffness = 420f)) { (it * 0.18f * offsetFactor).toInt() } +
                                        fadeIn(tween(200))) togetherWith
                                        (slideOutHorizontally(tween(160)) { (-it * 0.14f * offsetFactor).toInt() } +
                                            fadeOut(tween(140)))
                                }
                            },
                            label = "recapSlide",
                        ) { slide ->
                            when (slide) {
                                0 -> ReplayIntroCollageSlide(state)
                                1 -> ReplayTopSongSlide(state)
                                2 -> ReplayTopSongsBarsSlide(state)
                                3 -> ReplayTopArtistsSlide(state)
                                else -> ReplaySummarySlide(
                                    state = state,
                                    isSharing = isSharing,
                                    onShare = {
                                        if (isSharing) return@ReplaySummarySlide
                                        isSharing = true
                                        scope.launch {
                                            val ok = shareReplayCardImage(context, state)
                                            isSharing = false
                                            if (!ok) {
                                                Toast.makeText(context, "Gagal membagikan kartu recap", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onOpenBlend = { navController.navigate("blend") },
                                )
                            }
                        }
                    }
                }
            }

            if (state.topSongs.isNotEmpty()) {
                Text(
                    text = if (currentSlide < TOTAL_SLIDES - 1) "Ketuk kanan untuk lanjut  •  ${currentSlide + 1}/$TOTAL_SLIDES" else "Songfy Replay",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun ReplayCoverCollage(
    thumbnailUrls: List<String>,
    modifier: Modifier = Modifier,
    cornerRadius: Int = 14,
) {
    val slots = remember(thumbnailUrls) {
        if (thumbnailUrls.isEmpty()) emptyList()
        else List(4) { idx -> thumbnailUrls[idx % thumbnailUrls.size] }
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (row in 0..1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (col in 0..1) {
                    val url = slots.getOrNull(row * 2 + col)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(cornerRadius.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.5.dp, ReplayGlassBorder, RoundedCornerShape(cornerRadius.dp)),
                    ) {
                        if (!url.isNullOrBlank()) {
                            AsyncImage(
                                model = url,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplayIntroCollageSlide(state: MonthlyRecapState) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ReplayCoverCollage(
            thumbnailUrls = state.topSongs.take(4).map { it.thumbnailUrl },
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .aspectRatio(1f)
                .align(Alignment.CenterHorizontally),
        )

        Spacer(Modifier.height(4.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "${state.monthLabel} · Replay",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "${state.totalMinutes} menit",
                color = Color.White,
                fontSize = 44.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp,
            )
            Text(
                text = "${state.totalPlays} kali putar  •  ${state.vibeTitle}",
                color = Color.White.copy(alpha = 0.80f),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ReplayGlassFill)
                .border(0.5.dp, ReplayGlassBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = state.vibeSubtitle,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 13.5.sp,
            )
        }
    }
}

@Composable
private fun ReplayTopSongSlide(state: MonthlyRecapState) {
    val top = state.topSongs.firstOrNull() ?: return
    val artistText = top.artists.joinToString { it.name }.ifBlank { top.artistName.orEmpty() }
    val mins = (top.timeListened ?: 0L) / 60_000L
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = "Top Song",
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        AsyncImage(
            model = top.thumbnailUrl,
            contentDescription = top.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(236.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(0.75.dp, ReplayGlassBorder, RoundedCornerShape(22.dp)),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = top.title,
                color = Color.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = artistText,
                color = Color.White.copy(alpha = 0.68f),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(ReplayGlassFill)
                .border(0.5.dp, ReplayGlassBorder, RoundedCornerShape(18.dp))
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${top.songCountListened}", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Text("Putar", color = Color.White.copy(alpha = 0.60f), fontSize = 12.sp)
            }
            Box(
                modifier = Modifier
                    .width(0.75.dp)
                    .height(34.dp)
                    .background(ReplayGlassBorder),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$mins", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Text("Menit", color = Color.White.copy(alpha = 0.60f), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ReplayTopSongsBarsSlide(state: MonthlyRecapState) {
    val top5 = state.topSongs.take(5)
    val maxMetric = top5.maxOfOrNull { (it.timeListened ?: 0L).coerceAtLeast(it.songCountListened.toLong()) }?.coerceAtLeast(1L) ?: 1L

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Top Songs",
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = state.monthLabel,
            color = Color.White,
            fontSize = 26.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.5).sp,
        )
        Spacer(Modifier.height(4.dp))

        top5.forEachIndexed { idx, song ->
            val artistText = song.artists.joinToString { it.name }.ifBlank { song.artistName.orEmpty() }
            val metric = (song.timeListened ?: 0L).coerceAtLeast(song.songCountListened.toLong())
            val ratio = (metric.toFloat() / maxMetric.toFloat()).coerceIn(0.18f, 1f)
            val mins = (song.timeListened ?: 0L) / 60_000L

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(0.5.dp, ReplayGlassBorder, RoundedCornerShape(16.dp)),
            ) {
                // Proportional frosted bar behind row (Apple Replay visual comparison)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(ratio)
                        .fillMaxHeight()
                        .background(Color.White.copy(alpha = if (idx == 0) 0.14f else 0.08f)),
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${idx + 1}",
                        color = if (idx == 0) Color.White else Color.White.copy(alpha = 0.74f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.width(22.dp),
                    )
                    AsyncImage(
                        model = song.thumbnailUrl,
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = artistText,
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (mins > 0) "${mins}m" else "${song.songCountListened}×",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReplayTopArtistsSlide(state: MonthlyRecapState) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Top Artists",
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        val topArtist = state.topArtists.firstOrNull()
        if (topArtist != null) {
            AsyncImage(
                model = topArtist.artist.thumbnailUrl,
                contentDescription = topArtist.artist.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(144.dp)
                    .clip(CircleShape)
                    .border(0.75.dp, ReplayGlassBorder, CircleShape),
            )
            Text(
                text = topArtist.artist.name,
                color = Color.White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.topArtists.drop(1).take(4).forEachIndexed { idx, artist ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ReplayGlassFill)
                        .border(0.5.dp, ReplayGlassBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${idx + 2}",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(24.dp),
                    )
                    if (!artist.artist.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = artist.artist.thumbnailUrl,
                            contentDescription = artist.artist.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape),
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        text = artist.artist.name,
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReplaySummarySlide(
    state: MonthlyRecapState,
    isSharing: Boolean,
    onShare: () -> Unit,
    onOpenBlend: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(ReplayGlassFill)
                .border(0.75.dp, ReplayGlassBorder, RoundedCornerShape(24.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ReplayCoverCollage(
                    thumbnailUrls = state.topSongs.take(4).map { it.thumbnailUrl },
                    cornerRadius = 8,
                    modifier = Modifier.size(84.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Songfy Replay",
                        color = Color.White.copy(alpha = 0.76f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = state.monthLabel,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "${state.totalMinutes} menit  •  ${state.vibeTitle}",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 12.5.sp,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.topSongs.take(5).forEachIndexed { idx, song ->
                    Text(
                        text = "${idx + 1}.  ${song.title}",
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            state.topArtists.firstOrNull()?.let { topA ->
                Text(
                    text = "Top Artist: ${topA.artist.name}",
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Button(
            onClick = onShare,
            enabled = !isSharing,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color(0xFF0A0A0D),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.share),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isSharing) "Menyiapkan kartu..." else "Bagikan Kartu Replay",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.5.sp,
            )
        }

        Button(
            onClick = onOpenBlend,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = ReplayGlassFill,
                contentColor = Color.White,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .border(0.5.dp, ReplayGlassBorder, CircleShape),
        ) {
            Icon(
                painter = painterResource(R.drawable.group),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Blend dengan Teman",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
        }
    }
}

private fun truncateToWidth(text: String, paint: Paint, maxWidth: Float): String {
    if (paint.measureText(text) <= maxWidth) return text
    val ellipsis = "…"
    val ellipsisW = paint.measureText(ellipsis)
    var end = text.length
    while (end > 1 && paint.measureText(text, 0, end) + ellipsisW > maxWidth) {
        end--
    }
    return text.substring(0, end).trimEnd() + ellipsis
}

private fun Canvas.drawRoundedBitmap(bitmap: Bitmap, dst: RectF, radius: Float) {
    val srcSize = minOf(bitmap.width, bitmap.height)
    val left = (bitmap.width - srcSize) / 2
    val top = (bitmap.height - srcSize) / 2
    val src = Rect(left, top, left + srcSize, top + srcSize)
    val path = Path().apply { addRoundRect(dst, radius, radius, Path.Direction.CW) }
    save()
    clipPath(path)
    drawBitmap(bitmap, src, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    restore()
}

private suspend fun loadCardBitmap(context: Context, url: String?, sizePx: Int = 400): Bitmap? {
    if (url.isNullOrBlank()) return null
    return runCatching {
        val req = ImageRequest.Builder(context)
            .data(url)
            .allowHardware(false)
            .size(sizePx)
            .build()
        context.imageLoader.execute(req).image?.toBitmap()
    }.getOrNull()
}

private suspend fun shareReplayCardImage(context: Context, state: MonthlyRecapState): Boolean =
    withContext(Dispatchers.IO) {
        val width = 1080
        val height = 1620
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bmp)
            val coverUrls = state.topSongs.take(4).map { it.thumbnailUrl }
            val coverBitmaps = coverUrls.map { loadCardBitmap(context, it, 420) }
            val topArtistBmp = loadCardBitmap(context, state.topArtists.firstOrNull()?.artist?.thumbnailUrl, 240)

            // Music-driven dark obsidian backdrop (tinted gently from user's #1 cover art, never generic purple)
            val extractedRgb = coverBitmaps.firstOrNull()?.let { first ->
                runCatching {
                    val palette = Palette.from(first).maximumColorCount(8).generate()
                    palette.darkMutedSwatch?.rgb ?: palette.dominantSwatch?.rgb
                }.getOrNull()
            } ?: 0xFF1E222A.toInt()
            val topTint = ColorUtils.blendARGB(extractedRgb, 0xFF0A0A0D.toInt(), 0.72f)
            val midTint = ColorUtils.blendARGB(extractedRgb, 0xFF0A0A0D.toInt(), 0.88f)

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(topTint, midTint, 0xFF070709.toInt()),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

            // Main frosted container
            val cardRect = RectF(64f, 84f, width - 64f, height - 124f)
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x14FFFFFF }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x28FFFFFF
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            canvas.drawRoundRect(cardRect, 48f, 48f, cardPaint)
            canvas.drawRoundRect(cardRect, 48f, 48f, borderPaint)

            // 2x2 Album Cover Collage at top-left
            val collageLeft = 112f
            val collageTop = 140f
            val tileSize = 152f
            val tileGap = 14f
            val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x1AFFFFFF }
            for (row in 0..1) {
                for (col in 0..1) {
                    val idx = row * 2 + col
                    val x = collageLeft + col * (tileSize + tileGap)
                    val y = collageTop + row * (tileSize + tileGap)
                    val dst = RectF(x, y, x + tileSize, y + tileSize)
                    val cover = if (coverBitmaps.isNotEmpty()) coverBitmaps[idx % coverBitmaps.size] else null
                    if (cover != null) {
                        canvas.drawRoundedBitmap(cover, dst, 22f)
                    } else {
                        canvas.drawRoundRect(dst, 22f, 22f, placeholderPaint)
                    }
                    canvas.drawRoundRect(dst, 22f, 22f, borderPaint)
                }
            }

            // Editorial header stats next to collage
            val headerX = collageLeft + tileSize * 2 + tileGap + 40f
            val headerMaxW = (cardRect.right - 48f) - headerX
            val kickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xCCFFFFFF.toInt()
                textSize = 30f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val monthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt()
                textSize = 54f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val metricPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt()
                textSize = 68f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xCCFFFFFF.toInt()
                textSize = 32f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }

            canvas.drawText("Songfy Replay", headerX, collageTop + 42f, kickerPaint)
            canvas.drawText(truncateToWidth(state.monthLabel, monthPaint, headerMaxW), headerX, collageTop + 114f, monthPaint)
            canvas.drawText(truncateToWidth("${state.totalMinutes} min", metricPaint, headerMaxW), headerX, collageTop + 216f, metricPaint)
            canvas.drawText(
                truncateToWidth("${state.totalPlays} putar · ${state.vibeTitle}", subPaint, headerMaxW),
                headerX,
                collageTop + 276f,
                subPaint,
            )

            // Divider
            val divY = collageTop + tileSize * 2 + tileGap + 52f
            val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x22FFFFFF }
            canvas.drawRect(112f, divY, width - 112f, divY + 2f, divPaint)

            // Top Songs section with proportional frosted bars
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xCCFFFFFF.toInt()
                textSize = 34f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xCCFFFFFF.toInt()
                textSize = 36f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val songTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt()
                textSize = 36f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val songArtistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xB8FFFFFF.toInt()
                textSize = 27f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            val rightStatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xE6FFFFFF.toInt()
                textSize = 30f
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val top5 = state.topSongs.take(5)
            val maxMetric = top5.maxOfOrNull { (it.timeListened ?: 0L).coerceAtLeast(it.songCountListened.toLong()) }?.coerceAtLeast(1L) ?: 1L

            canvas.drawText("Top Songs", 112f, divY + 62f, sectionPaint)

            val rowLeft = 112f
            val rowRight = width - 112f
            val rowW = rowRight - rowLeft
            val rowH = 112f
            val rowGap = 18f
            var curY = divY + 92f

            top5.forEachIndexed { idx, song ->
                val metric = (song.timeListened ?: 0L).coerceAtLeast(song.songCountListened.toLong())
                val ratio = (metric.toFloat() / maxMetric.toFloat()).coerceIn(0.20f, 1f)
                val rowRect = RectF(rowLeft, curY, rowRight, curY + rowH)
                val baseBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x0EFFFFFF }
                val fillBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (idx == 0) 0x26FFFFFF else 0x16FFFFFF
                }
                canvas.drawRoundRect(rowRect, 24f, 24f, baseBarPaint)
                val fillRect = RectF(rowLeft, curY, rowLeft + rowW * ratio, curY + rowH)
                canvas.save()
                val clip = Path().apply { addRoundRect(rowRect, 24f, 24f, Path.Direction.CW) }
                canvas.clipPath(clip)
                canvas.drawRect(fillRect, fillBarPaint)
                canvas.restore()
                canvas.drawRoundRect(rowRect, 24f, 24f, borderPaint)

                // Rank
                canvas.drawText("${idx + 1}", rowLeft + 28f, curY + 68f, rankPaint)

                // Duration / Play count right-aligned
                val mins = (song.timeListened ?: 0L) / 60_000L
                val statText = if (mins > 0) "${mins}m" else "${song.songCountListened}×"
                canvas.drawText(statText, rowRight - 28f, curY + 66f, rightStatPaint)

                // Title + Artist safely truncated by pixel width
                val textStartX = rowLeft + 84f
                val statReserve = rightStatPaint.measureText(statText) + 48f
                val maxTextW = (rowRight - textStartX - statReserve).coerceAtLeast(120f)
                val artistText = song.artists.joinToString { it.name }.ifBlank { song.artistName.orEmpty() }
                canvas.drawText(truncateToWidth(song.title, songTitlePaint, maxTextW), textStartX, curY + 50f, songTitlePaint)
                canvas.drawText(truncateToWidth(artistText, songArtistPaint, maxTextW), textStartX, curY + 88f, songArtistPaint)

                curY += rowH + rowGap
            }

            // Top Artist block at bottom of card
            state.topArtists.firstOrNull()?.let { artist ->
                val artistY = curY + 34f
                val artistBox = RectF(rowLeft, artistY, rowRight, artistY + 136f)
                val artistBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x12FFFFFF }
                canvas.drawRoundRect(artistBox, 28f, 28f, artistBgPaint)
                canvas.drawRoundRect(artistBox, 28f, 28f, borderPaint)

                var textX = rowLeft + 30f
                if (topArtistBmp != null) {
                    val avatarRect = RectF(rowLeft + 24f, artistY + 24f, rowLeft + 112f, artistY + 112f)
                    canvas.drawRoundedBitmap(topArtistBmp, avatarRect, 44f)
                    textX = rowLeft + 136f
                }
                val maxArtistW = (rowRight - textX - 28f).coerceAtLeast(120f)
                canvas.drawText("Top Artist", textX, artistY + 56f, songArtistPaint)
                canvas.drawText(truncateToWidth(artist.artist.name, songTitlePaint, maxArtistW), textX, artistY + 102f, songTitlePaint)
            }

            // Footer watermark
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xB3FFFFFF.toInt()
                textSize = 30f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("Songfy", 112f, height - 56f, footerPaint)

            val outDir = File(context.cacheDir, "recap_share").apply { mkdirs() }
            val outFile = File(outDir, "songfy_replay_${state.selectedMonth}.png")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(Intent.createChooser(intent, "Bagikan Songfy Replay"))
            }
            true
        } catch (_: Throwable) {
            false
        } finally {
            bmp.recycle()
        }
    }

/**
 * Shared compact monochrome-glass dual-card row for Monthly Replay & Songfy Blend (Library & Stats).
 */
@Composable
fun RecapAndBlendQuickRow(
    onRecapClick: () -> Unit,
    onBlendClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isSongfyDarkTheme()
    val replayBg = if (dark) {
        Brush.linearGradient(listOf(Color(0xFF1D1D24), Color(0xFF131318)))
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceContainerHighest,
                MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        )
    }
    val blendBg = if (dark) Color(0xFF141419) else MaterialTheme.colorScheme.surfaceContainerLow
    val cardBorder = if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
    val iconPillBg = if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.07f)
    val primaryText = MaterialTheme.colorScheme.onSurface
    val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant
    val replayInteraction = remember { MutableInteractionSource() }
    val blendInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Primary editorial card: Monthly Replay (asymmetric 1.15x weight)
        Row(
            modifier = Modifier
                .weight(1.15f)
                .heightIn(min = 58.dp)
                .applePressScale(replayInteraction, pressedScale = 0.96f)
                .clip(RoundedCornerShape(18.dp))
                .background(replayBg)
                .border(0.75.dp, cardBorder, RoundedCornerShape(18.dp))
                .clickable(
                    interactionSource = replayInteraction,
                    indication = null,
                    onClick = onRecapClick,
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconPillBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.trending_up),
                    contentDescription = null,
                    tint = primaryText,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "Replay",
                    color = primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = "Kilas balik bulanan",
                    color = secondaryText,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Secondary social card: Songfy Blend with dual-overlap emblem
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 58.dp)
                .applePressScale(blendInteraction, pressedScale = 0.96f)
                .clip(RoundedCornerShape(18.dp))
                .background(blendBg)
                .border(0.75.dp, cardBorder, RoundedCornerShape(18.dp))
                .clickable(
                    interactionSource = blendInteraction,
                    indication = null,
                    onClick = onBlendClick,
                )
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.width(36.dp).height(26.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(primaryText.copy(alpha = 0.22f))
                        .border(1.dp, cardBorder, CircleShape),
                )
                Box(
                    modifier = Modifier
                        .offset(x = 12.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.72f))
                        .border(1.dp, cardBorder, CircleShape),
                )
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = "Blend",
                    color = primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = "2 pengguna",
                    color = secondaryText,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
