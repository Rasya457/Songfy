/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MornyeNowPlaying.kt
 * Apple Music / Mornye unified morphing Now Playing screen.
 * Single screen, 3 modes: PLAYER ↔ LYRICS ↔ QUEUE
 */

package com.metrolist.music.ui.player

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import com.metrolist.music.ui.component.applePressScale
import com.metrolist.music.ui.component.rememberReducedMotion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.metrolist.music.ui.utils.CoverBlurHelper
import com.metrolist.music.ui.utils.CoverPalette
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadService
import androidx.room.withTransaction
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalDownloadUtil
import com.metrolist.music.LocalListenTogetherManager
import com.metrolist.music.LocalNavController
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.CropAlbumArtKey
import com.metrolist.music.constants.HidePlayerThumbnailKey
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.ui.text.style.TextDecoration
import com.metrolist.music.constants.KeepScreenOn
import com.metrolist.music.constants.LyricsProviderOrderKey
import com.metrolist.music.constants.LyricsTranslationEnabledKey
import com.metrolist.music.lyrics.LyricsProviderRegistry
import kotlinx.coroutines.withTimeoutOrNull
import com.metrolist.music.constants.PlayerBackgroundStyle
import com.metrolist.music.constants.PlayerBackgroundStyleKey
import com.metrolist.music.constants.PlayerButtonsStyle
import com.metrolist.music.constants.PlayerButtonsStyleKey
import com.metrolist.music.constants.ArtworkStyle
import com.metrolist.music.constants.ArtworkStyleKey
import com.metrolist.music.constants.SliderStyle
import com.metrolist.music.constants.SliderStyleKey
import com.metrolist.music.constants.SquigglySliderKey
import com.metrolist.music.constants.SwipeThumbnailKey
import com.metrolist.music.constants.ThumbnailCornerRadius
import com.metrolist.music.utils.rememberEnumPreference
import com.metrolist.music.utils.rememberPreference
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.platform.LocalLayoutDirection
import com.metrolist.music.ui.component.SquigglySlider
import com.metrolist.music.ui.component.WavySlider
import com.metrolist.music.db.entities.LyricsEntity
import com.metrolist.music.extensions.toMediaItem
import com.metrolist.music.lyrics.LrcParser
import com.metrolist.music.lyrics.LyricsGoogleTranslator
import com.metrolist.music.lyrics.LyricsUtils
import com.metrolist.music.lyrics.SyncLine
import com.metrolist.music.lyrics.toSyncLine
import com.metrolist.music.playback.ExoDownloadService
import com.metrolist.music.playback.PlayerConnection
import com.metrolist.music.ui.component.BottomSheetState
import com.metrolist.music.ui.component.LocalLiquidNavState
import com.metrolist.music.ui.component.CastAudioDialog
import com.metrolist.music.ui.component.LocalBottomSheetPageState
import com.metrolist.music.ui.component.KaraokeLine
import com.metrolist.music.ui.component.LYRIC_SWITCH_LEAD_MS
import com.metrolist.music.ui.component.LyricsOffsetDialog
import com.metrolist.music.ui.component.PlayerSheetMotion
import com.metrolist.music.ui.component.PlayerSleepTimerDialog
import com.metrolist.music.ui.component.PlayerSliderTrack
import com.metrolist.music.ui.component.SongfyStyledSlider
import com.metrolist.music.ui.component.artworkShapeFor
import com.metrolist.music.ui.component.buildEffectiveKaraokeWords
import com.metrolist.music.ui.component.findActiveLyricIndex
import com.metrolist.music.ui.component.ShareLyricsSheet
import com.metrolist.music.ui.component.SongOptionsMenu
import com.metrolist.music.ui.component.SyncedLyricsView
import kotlinx.coroutines.isActive
import com.metrolist.music.ui.menu.AddToPlaylistDialog
import com.metrolist.music.ui.utils.ShowMediaInfo
import com.songfy.ui.icons.SongfyIconStyle
import com.songfy.ui.icons.SongfyIcons
import com.songfy.ui.icons.SongfyOutputKind
import com.songfy.ui.icons.SongfyPlayerGlyph
import com.songfy.ui.icons.rememberSongfyAudioOutputState
import androidx.compose.runtime.CompositionLocalProvider
import com.songfy.ui.LocalSongfyBackdrop
import com.songfy.ui.backdrop.backdrops.layerBackdrop
import com.songfy.ui.backdrop.backdrops.rememberLayerBackdrop
import com.songfy.ui.lyrics.SongfySlidingPlayerDeck
import com.songfy.ui.lyrics.rememberSongfyLyricsAutoHide
import com.songfy.ui.lyrics.songfyTapToRevealControls
import com.songfy.ui.songfyLiquidGlass
import com.songfy.ui.lyrics.songfyTrackLyricsDeckInteractions
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

enum class NowPlayingMode { PLAYER, LYRICS, QUEUE }

// In-memory cache for parsed lyrics to eliminate UI jank when opening the player
private val lyricsCache = LruCache<String, List<SyncLine>>(60)

private class MorphArtworkShape(
    private val cropProgress: Float,
    private val cornerRadiusPx: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val side = size.minDimension
        val dx = ((size.width - side) * 0.5f) * cropProgress
        val dy = ((size.height - side) * 0.5f) * cropProgress
        return Outline.Rounded(
            RoundRect(
                left = dx,
                top = dy,
                right = size.width - dx,
                bottom = size.height - dy,
                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
            )
        )
    }
}

private val translationCache = android.util.LruCache<String, List<String>>(24)

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.getDefault(), "%d:%02d", totalSec / 60, totalSec % 60)
}

// ─────────────────────────────────────────────────────────────────────────────
// Main entry point
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun MornyeNowPlaying(
    state: BottomSheetState,
    positionState: MutableLongState,
    durationState: MutableLongState,
    effectivePositionProvider: () -> Long,
    onClose: () -> Unit,
    miniPlayerHeight: Dp,
    miniPlayerHorizontalPadding: Dp,
    miniPlayerBottomMargin: Dp,
    morphToMiniPlayer: Boolean = true,
    nowPlayingMode: NowPlayingMode = NowPlayingMode.PLAYER,
    onModeChange: (NowPlayingMode) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val isPlaying by playerConnection.isPlaying.collectAsStateWithLifecycle()
    val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
    val repeatMode by playerConnection.repeatMode.collectAsStateWithLifecycle()
    val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
    val currentSong by playerConnection.currentSong.collectAsStateWithLifecycle(initialValue = null)
    val currentFormat by playerConnection.currentFormat.collectAsStateWithLifecycle(initialValue = null)

    val bottomSheetPageState = LocalBottomSheetPageState.current
    val context = LocalContext.current
    val database = LocalDatabase.current
    val listenTogetherManager = LocalListenTogetherManager.current
    val ltRoomState by (
        listenTogetherManager?.roomState
            ?: remember { kotlinx.coroutines.flow.MutableStateFlow(null) }
    ).collectAsStateWithLifecycle()
    val requesterName = remember(mediaMetadata?.id, mediaMetadata?.suggestedBy, ltRoomState) {
        if (ltRoomState == null) {
            null
        } else {
            mediaMetadata?.suggestedBy?.takeIf { it.isNotBlank() }
                ?: ltRoomState?.currentTrack
                    ?.takeIf { it.id == mediaMetadata?.id && it.suggestedBy.isNotBlank() }
                    ?.suggestedBy
        }
    }
    val coroutineScope = rememberCoroutineScope()
    val navController = LocalNavController.current
    val downloadUtil = LocalDownloadUtil.current
    val download by downloadUtil.getDownload(mediaMetadata?.id ?: "").collectAsStateWithLifecycle(initialValue = null)

    var showSongOptionsMenu by rememberSaveable { mutableStateOf(false) }
    var showLyricsOffsetDialog by rememberSaveable { mutableStateOf(false) }
    var showSleepTimerDialog by rememberSaveable { mutableStateOf(false) }
    var showCastDialog by rememberSaveable { mutableStateOf(false) }
    var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }
    var showProviderPicker by rememberSaveable { mutableStateOf(false) }
    var switchingProviderName by remember { mutableStateOf<String?>(null) }
    var isSelectingLyricsForShare by remember { mutableStateOf(false) }
    var selectedLyricIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var showShareLyricsSheet by remember { mutableStateOf(false) }
    val (providerOrder, onProviderOrderChange) = rememberPreference(LyricsProviderOrderKey, defaultValue = "")
    var keepScreenOn by rememberPreference(KeepScreenOn, false)
    val playerBackground by rememberEnumPreference(PlayerBackgroundStyleKey, PlayerBackgroundStyle.BLUR)
    val playerButtonsStyle by rememberEnumPreference(PlayerButtonsStyleKey, PlayerButtonsStyle.DEFAULT)
    val sliderStyle by rememberEnumPreference(SliderStyleKey, SliderStyle.DEFAULT)
    val artworkStyle by rememberEnumPreference(ArtworkStyleKey, ArtworkStyle.FULL)
    val squigglySlider by rememberPreference(SquigglySliderKey, defaultValue = false)
    val hidePlayerThumbnail by rememberPreference(HidePlayerThumbnailKey, defaultValue = false)
    val cropAlbumArt by rememberPreference(CropAlbumArtKey, defaultValue = false)
    val swipeThumbnail by rememberPreference(SwipeThumbnailKey, defaultValue = true)
    val layoutDirection = LocalLayoutDirection.current

    // Translation state (persisted across song changes & restarts until explicitly turned off)
    var showTranslation by rememberPreference(LyricsTranslationEnabledKey, false)
    var isTranslating by remember { mutableStateOf(false) }
    var translatedLines by remember { mutableStateOf<List<String>?>(null) }
    var showTranslationToastPending by remember { mutableStateOf(false) }

    val mode = nowPlayingMode
    val isPlayerMode = mode == NowPlayingMode.PLAYER

    LaunchedEffect(mode, mediaMetadata?.id) {
        if (mode != NowPlayingMode.LYRICS) {
            isSelectingLyricsForShare = false
            selectedLyricIndices = emptySet()
        }
    }
    LaunchedEffect(mediaMetadata?.id) {
        isSelectingLyricsForShare = false
        selectedLyricIndices = emptySet()
        showShareLyricsSheet = false
    }

    // Return to Now Playing before collapsing the sheet when viewing Lyrics or Queue
    BackHandler(enabled = !isPlayerMode && !state.isClosingOrCollapsed) {
        if (showShareLyricsSheet) {
            showShareLyricsSheet = false
        } else if (isSelectingLyricsForShare) {
            isSelectingLyricsForShare = false
            selectedLyricIndices = emptySet()
        } else {
            onModeChange(NowPlayingMode.PLAYER)
        }
    }
    // Close Audio Output, 3-dots menu, Provider Picker, or dialogs back to Now Playing before exiting
    BackHandler(
        enabled = !state.isClosingOrCollapsed && (
            showProviderPicker ||
                showSongOptionsMenu ||
                showCastDialog ||
                showLyricsOffsetDialog ||
                showSleepTimerDialog ||
                showChoosePlaylistDialog
            ),
    ) {
        when {
            showProviderPicker && switchingProviderName == null -> showProviderPicker = false
            showSongOptionsMenu -> showSongOptionsMenu = false
            showCastDialog -> showCastDialog = false
            showLyricsOffsetDialog -> showLyricsOffsetDialog = false
            showSleepTimerDialog -> showSleepTimerDialog = false
            showChoosePlaylistDialog -> showChoosePlaylistDialog = false
        }
    }
    val artworkPulse = remember { Animatable(0f) }
    var isScrubbing by remember { mutableStateOf(false) }
    var isVolumeDragging by remember { mutableStateOf(false) }
    val lyricsAutoHide = rememberSongfyLyricsAutoHide(
        isLyricsOpen = mode == NowPlayingMode.LYRICS && !isSelectingLyricsForShare,
        isInteracting = isScrubbing || isVolumeDragging,
    )
    // True while the user is reading ahead (scrolled down); cleared as soon as the controls come back.
    var lyricsReadingAhead by remember { mutableStateOf(false) }
    LaunchedEffect(lyricsAutoHide.controlsOpen) {
        if (lyricsAutoHide.controlsOpen) lyricsReadingAhead = false
    }

    LaunchedEffect(isPlaying, isPlayerMode) {
        if (isPlaying && isPlayerMode) {
            while (true) {
                artworkPulse.animateTo(1f, tween(6500, easing = FastOutSlowInEasing))
                artworkPulse.animateTo(0f, tween(6500, easing = FastOutSlowInEasing))
            }
        } else {
            artworkPulse.animateTo(0f, spring(dampingRatio = Spring.DampingRatioNoBouncy))
        }
    }

    val closeInteraction = remember { MutableInteractionSource() }
    val artTitleInteraction = remember { MutableInteractionSource() }
    var rawCoverPalette by remember { mutableStateOf(CoverPalette()) }
    val artworkAccent by animateColorAsState(
        targetValue = rawCoverPalette.primary,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "artworkAccent",
    )
    val artworkSecondary by animateColorAsState(
        targetValue = rawCoverPalette.secondary,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "artworkSecondary",
    )
    val artworkTertiary by animateColorAsState(
        targetValue = rawCoverPalette.tertiary,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "artworkTertiary",
    )
    val artworkDeep by animateColorAsState(
        targetValue = rawCoverPalette.deep,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "artworkDeep",
    )

    LaunchedEffect(mediaMetadata?.id, currentLyrics) {
        if (mediaMetadata != null && currentLyrics == null) {
            delay(500)
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val ep = EntryPointAccessors.fromApplication(
                        context.applicationContext,
                        com.metrolist.music.di.LyricsHelperEntryPoint::class.java,
                    )
                    val result = ep.lyricsHelper().getLyrics(mediaMetadata!!)
                    database.query {
                        upsert(LyricsEntity(mediaMetadata!!.id, result.lyrics, result.provider))
                    }
                } catch (_: Exception) {}
            }
        }
    }

    // Cached ImageRequests for ultra-smooth 60fps opening & morphing
    val coverImageRequest = remember(mediaMetadata?.thumbnailUrl) {
        ImageRequest.Builder(context)
            .data(mediaMetadata?.thumbnailUrl)
            .crossfade(200)
            .build()
    }

    // Pre-computed artwork blur (worker thread 3-pass box blur, LruCache(8), 360ms crossfade)
    var currentBlurredBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previousBlurredBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val crossfadeAnim = remember { Animatable(1f) }

    LaunchedEffect(mediaMetadata?.thumbnailUrl) {
        val url = mediaMetadata?.thumbnailUrl
        if (url.isNullOrBlank()) {
            currentBlurredBitmap = null
            previousBlurredBitmap = null
            rawCoverPalette = CoverPalette()
            return@LaunchedEffect
        }
        CoverBlurHelper.getCachedPalette(url)?.let { rawCoverPalette = it }
        val fastCached = CoverBlurHelper.getCached(url)
        val targetBitmap = if (fastCached != null && CoverBlurHelper.getCachedPalette(url) != null) {
            fastCached
        } else {
            CoverBlurHelper.getOrComputeBlur(context, url)
        }
        CoverBlurHelper.getCachedPalette(url)?.let { rawCoverPalette = it }
        if (targetBitmap != null && targetBitmap != currentBlurredBitmap) {
            if (currentBlurredBitmap != null) {
                previousBlurredBitmap = currentBlurredBitmap
                currentBlurredBitmap = targetBitmap
                crossfadeAnim.snapTo(0f)
                crossfadeAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                )
                previousBlurredBitmap = null
            } else {
                currentBlurredBitmap = targetBitmap
                crossfadeAnim.snapTo(1f)
            }
        }
    }

    // Smootherstep (6t^5 - 15t^4 + 10t^3) gradient stops for feathering sharp hero artwork into backdrop
    val smootherstepStops = remember {
        val stops = mutableListOf<Pair<Float, Color>>()
        stops.add(0.0f to Color.White)
        stops.add(0.40f to Color.White)
        val steps = 16
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val fraction = 0.40f + 0.60f * t
            val st = t * t * t * (t * (t * 6f - 15f) + 10f)
            val alpha = (1f - st).coerceIn(0f, 1f)
            stops.add(fraction to Color.White.copy(alpha = alpha))
        }
        stops.toTypedArray()
    }

    // 8-step Top Scrim gradient behind status bar with alpha proportional to (1 - progress)^1.5
    val topScrimStops = remember {
        Array(8) { i ->
            val progress = i / 7f
            val a = (1f - progress).toDouble().pow(1.5).toFloat() * 0.75f
            progress to Color.Black.copy(alpha = a)
        }
    }

    // Lyrics caching: check LruCache first (0ms), otherwise parse off the UI thread
    val lrcText = remember(currentLyrics, mediaMetadata?.id) {
        currentLyrics?.takeIf { it.id == mediaMetadata?.id }?.lyrics?.trim()
    }
    var parsedLyrics by remember(mediaMetadata?.id) {
        mutableStateOf(emptyList<SyncLine>())
    }

    LaunchedEffect(mediaMetadata?.id, lrcText) {
        val songId = mediaMetadata?.id ?: return@LaunchedEffect
        if (lrcText == null) {
            parsedLyrics = emptyList()
            return@LaunchedEffect
        }
        val id = "$songId:${lrcText.hashCode()}"
        val cached = lyricsCache.get(id)
        if (cached != null) {
            parsedLyrics = cached
            return@LaunchedEffect
        }

        if (lrcText.isNullOrBlank() || lrcText == LyricsEntity.LYRICS_NOT_FOUND) {
            parsedLyrics = emptyList()
            return@LaunchedEffect
        }

        val parsed = withContext(Dispatchers.Default) {
            try {
                val entries = LyricsUtils.parseLyrics(lrcText)
                if (entries.isNotEmpty()) {
                    entries.mapIndexed { idx, entry ->
                        val nextEntryTime = entries.getOrNull(idx + 1)?.time ?: (entry.time + 3500L)
                        entry.toSyncLine(nextEntryTime)
                    }
                } else {
                    val lrcLines = LrcParser.parse(lrcText)
                    if (lrcLines.isNotEmpty()) {
                        lrcLines
                    } else {
                        lrcText.lines().mapNotNull { line ->
                            val trimmed = line.trim()
                            if (trimmed.isNotBlank() && !trimmed.startsWith("[")) {
                                SyncLine(startMs = -1L, endMs = -1L, text = trimmed)
                            } else null
                        }
                    }
                }
            } catch (_: Exception) {
                lrcText.lines().mapNotNull { line ->
                    val trimmed = line.trim()
                    if (trimmed.isNotBlank() && !trimmed.startsWith("[")) {
                        SyncLine(startMs = -1L, endMs = -1L, text = trimmed)
                    } else null
                }
            }
        }
        lyricsCache.put(id, parsed)
        parsedLyrics = parsed
    }

    // 60/120Hz sub-frame position interpolator for the 1-line Now Playing karaoke preview.
    // Runs only while in PLAYER mode with parsed lyrics so it uses zero work when collapsed or in full lyrics.
    var previewSmoothPosMs by remember(parsedLyrics) { mutableLongStateOf(positionState.longValue) }
    var previewActiveIndex by remember(parsedLyrics) { mutableIntStateOf(-1) }
    val previewIsPlayingState = rememberUpdatedState(isPlaying)
    LaunchedEffect(parsedLyrics, isPlayerMode, state.isCollapsed) {
        if (!isPlayerMode || state.isCollapsed || parsedLyrics.isEmpty()) {
            previewActiveIndex = if (parsedLyrics.isEmpty()) -1 else findActiveLyricIndex(
                parsedLyrics,
                positionState.longValue + LYRIC_SWITCH_LEAD_MS,
            )
            return@LaunchedEffect
        }
        var lastRawPos = positionState.longValue
        var lastWallMs = System.currentTimeMillis()
        while (isActive) {
            withFrameNanos {
                val raw = positionState.longValue
                val now = System.currentTimeMillis()
                if (raw != lastRawPos) {
                    lastRawPos = raw
                    lastWallMs = now
                }
                val interpolated = if (previewIsPlayingState.value) {
                    lastRawPos + (now - lastWallMs).coerceIn(0L, 450L)
                } else {
                    lastRawPos
                }
                previewSmoothPosMs = interpolated
                val idx = findActiveLyricIndex(parsedLyrics, interpolated + LYRIC_SWITCH_LEAD_MS)
                if (idx != previewActiveIndex) previewActiveIndex = idx
            }
        }
    }
    val previewPositionProvider: () -> Long = remember(parsedLyrics) { { previewSmoothPosMs } }

    // Clear cached lines when song changes while keeping showTranslation enabled
    LaunchedEffect(mediaMetadata?.id) {
        isTranslating = false
        translatedLines = null
    }

    // Auto-translate whenever translation is enabled and a song's lyrics are loaded
    LaunchedEffect(showTranslation, mediaMetadata?.id, parsedLyrics) {
        if (!showTranslation || parsedLyrics.isEmpty() || translatedLines != null || isTranslating) {
            return@LaunchedEffect
        }
        val songId = mediaMetadata?.id ?: return@LaunchedEffect
        val cacheKey = "$songId:${lrcText?.hashCode() ?: 0}"
        val cachedTranslation = translationCache.get(cacheKey)
        if (cachedTranslation != null) {
            translatedLines = cachedTranslation
            showTranslationToastPending = false
            return@LaunchedEffect
        }
        isTranslating = true
        try {
            val linesToTranslate = parsedLyrics.map { it.text }
            val detectedLang = LyricsGoogleTranslator.detectLanguage(linesToTranslate)
            if (detectedLang == "id") {
                translationCache.put(cacheKey, emptyList())
                translatedLines = emptyList()
                if (showTranslationToastPending) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.lyrics_translation_already_indonesian),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                return@LaunchedEffect
            }
            val result = LyricsGoogleTranslator.translate(
                context = context,
                songId = songId,
                lines = linesToTranslate,
            )
            if (result != null) {
                translationCache.put(cacheKey, result)
                translatedLines = result
            } else if (showTranslationToastPending) {
                Toast.makeText(
                    context,
                    context.getString(R.string.lyrics_translation_network_error),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        } finally {
            isTranslating = false
            showTranslationToastPending = false
        }
    }

    val isEpisode = currentSong?.song?.isEpisode == true
    val isFavorite = if (isEpisode) currentSong?.song?.inLibrary != null else currentSong?.song?.liked == true

    val losslessLabel = remember(currentFormat) {
        val mime = currentFormat?.mimeType?.lowercase().orEmpty()
        val codecs = currentFormat?.codecs?.lowercase().orEmpty()
        val isLossless =
            mime.contains("flac") ||
                mime.contains("alac") ||
                mime.contains("wav") ||
                mime.contains("aiff") ||
                mime.contains("pcm") ||
                codecs.contains("flac") ||
                codecs.contains("alac")
        if (!isLossless) {
            null
        } else if ((currentFormat?.sampleRate ?: 0) > 48_000) {
            "Hi-Res Lossless"
        } else {
            "Lossless"
        }
    }

    val lyricsOffset = currentSong?.song?.lyricsOffset ?: 0
    val currentEffectiveProvider by rememberUpdatedState(effectivePositionProvider)

    val positionMs = positionState.longValue
    val durationMs = durationState.longValue

    val title = mediaMetadata?.title?.takeIf { it.isNotBlank() } ?: "Unknown Title"
    val artist = mediaMetadata?.artists?.joinToString { it.name }?.takeIf { it.isNotBlank() } ?: "Unknown Artist"

    val onMoreClick: () -> Unit = {
        showSongOptionsMenu = true
    }

    // Cover morph animation: 0f = PLAYER (large, center), 1f = COMPACT (small, top-left)
    val transitionProgress by animateFloatAsState(
        targetValue = if (isPlayerMode) 0f else 1f,
        animationSpec = PlayerSheetMotion.CoverMorphSpring,
        label = "coverTransition",
    )
    var portraitBodyTopPx by remember { mutableFloatStateOf(-1f) }
    var fullHeroCenterY by remember { mutableFloatStateOf(-1f) }
    var framedHeroCenterY by remember { mutableFloatStateOf(-1f) }
    var compactThumbCenterX by remember { mutableFloatStateOf(-1f) }
    var compactThumbCenterY by remember { mutableFloatStateOf(-1f) }

    // Smooth animation progress for 3-dots menu popover and background blur
    val menuAnimProgress by animateFloatAsState(
        targetValue = if (showSongOptionsMenu) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 300f,
        ),
        label = "menuAnim",
    )

    // Smooth animation progress for audio output dialog and background blur
    val castAnimProgress by animateFloatAsState(
        targetValue = if (showCastDialog) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 300f,
        ),
        label = "castAnim",
    )

    // Smooth animation progress for lyrics sync offset dialog and background blur
    val offsetDialogAnimProgress by animateFloatAsState(
        targetValue = if (showLyricsOffsetDialog) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 300f,
        ),
        label = "offsetDialogAnim",
    )

    // Combined overlay progress and blur radius for floating menus & dialogs
    var suppressMenuOverlayForNav by remember { mutableStateOf(false) }
    LaunchedEffect(showSongOptionsMenu) {
        if (showSongOptionsMenu) {
            suppressMenuOverlayForNav = false
        }
    }
    LaunchedEffect(state.isExpanded) {
        if (state.isExpanded) {
            suppressMenuOverlayForNav = false
        }
    }
    val effectiveMenuOverlayProgress = if (suppressMenuOverlayForNav) 0f else menuAnimProgress
    val overlayAnimProgress = maxOf(effectiveMenuOverlayProgress, castAnimProgress, offsetDialogAnimProgress)
    val overlayBlurRadius = (overlayAnimProgress * 25f).dp

    val showOverlayAndControls by remember(state, morphToMiniPlayer) {
        derivedStateOf { !morphToMiniPlayer || !(state.isClosingOrCollapsed && state.progress <= 0.64f) }
    }

    // Do NOT drawRect(Color.Black) here: LayerBackdrop composites onDraw directly onto screen,
    // which previously painted solid black over Home throughout the entire collapse animation.
    val nowPlayingBackdrop = rememberLayerBackdrop()
    val useNowPlayingBackdrop = com.songfy.ui.rememberShouldUseBackdrop() &&
        ((!suppressMenuOverlayForNav && (showSongOptionsMenu || menuAnimProgress > 0.001f)) || castAnimProgress > 0.001f || offsetDialogAnimProgress > 0.001f)

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
    ) {
        val screenMaxHeight = maxHeight
        val screenMaxWidth = maxWidth
        val isLandscapeLayout = maxWidth > maxHeight
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (useNowPlayingBackdrop) Modifier.layerBackdrop(nowPlayingBackdrop) else Modifier),
        ) {
        // ── Layer 1: Pure black base (fades out immediately on collapse so no black flash appears over Home) ──
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = if (morphToMiniPlayer) state.progress.coerceIn(0f, 1f) else 1f
                    alpha = if (!morphToMiniPlayer) {
                        1f
                    } else if (state.isClosingOrCollapsed) {
                        smoothstep(0.82f, 0.99f, p)
                    } else {
                        smoothstep(0.35f, 0.90f, p)
                    }
                }
                .background(Color.Black),
        )

        // ── Layer 2: Background according to PlayerBackgroundStyleKey ──
        val bgFadeModifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = if (morphToMiniPlayer) state.progress.coerceIn(0f, 1f) else 1f
                alpha = if (!morphToMiniPlayer) {
                    1f
                } else if (state.isClosingOrCollapsed) {
                    smoothstep(0.45f, 0.96f, p)
                } else {
                    smoothstep(0.05f, 0.85f, p)
                }
            }

        when (playerBackground) {
            PlayerBackgroundStyle.DEFAULT -> {
                Box(
                    modifier = bgFadeModifier.background(Color(0xFF111116)),
                )
            }

            PlayerBackgroundStyle.COLOR -> {
                val topTint = androidx.compose.ui.graphics.lerp(artworkDeep, artworkAccent, 0.72f)
                val midTint = androidx.compose.ui.graphics.lerp(artworkDeep, artworkSecondary, 0.56f)
                Box(
                    modifier = bgFadeModifier.background(
                        Brush.verticalGradient(
                            0.0f to topTint,
                            0.55f to midTint,
                            1.0f to artworkDeep,
                        ),
                    ),
                )
            }

            PlayerBackgroundStyle.TRANSPARENT,
            PlayerBackgroundStyle.BLUR -> {
                val isTransparentTheme = playerBackground == PlayerBackgroundStyle.TRANSPARENT
                val prevBmp = previousBlurredBitmap
                val currBmp = currentBlurredBitmap

                // Fallback cover-colored base before blur bitmap finishes loading
                Box(
                    modifier = bgFadeModifier.background(
                        Brush.verticalGradient(
                            0.0f to artworkAccent.copy(alpha = 0.65f),
                            0.55f to artworkSecondary.copy(alpha = 0.72f),
                            1.0f to artworkDeep,
                        ),
                    ),
                )

                if (prevBmp != null && !prevBmp.isRecycled) {
                    Image(
                        bitmap = prevBmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .scale(1.18f)
                            .graphicsLayer {
                                val p = if (morphToMiniPlayer) state.progress.coerceIn(0f, 1f) else 1f
                                alpha = if (!morphToMiniPlayer) {
                                    1f
                                } else if (state.isClosingOrCollapsed) {
                                    smoothstep(0.45f, 0.96f, p)
                                } else {
                                    smoothstep(0.06f, 0.78f, p)
                                }
                            },
                    )
                }
                if (currBmp != null && !currBmp.isRecycled) {
                    Image(
                        bitmap = currBmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .scale(1.18f)
                            .graphicsLayer {
                                val p = if (morphToMiniPlayer) state.progress.coerceIn(0f, 1f) else 1f
                                val bgFade = if (!morphToMiniPlayer) {
                                    1f
                                } else if (state.isClosingOrCollapsed) {
                                    smoothstep(0.45f, 0.96f, p)
                                } else {
                                    smoothstep(0.05f, 0.85f, p)
                                }
                                alpha = bgFade * if (prevBmp != null) crossfadeAnim.value else 1f
                            },
                    )
                }
                // Full-bleed creamy blur veil: keeps cover colors flowing smoothly all the way to the bottom (BitChord style)
                Box(
                    modifier = bgFadeModifier.background(
                        if (isTransparentTheme) {
                            Brush.verticalGradient(
                                0.0f to artworkDeep.copy(alpha = 0.34f),
                                0.55f to artworkDeep.copy(alpha = 0.52f),
                                1.0f to artworkDeep.copy(alpha = 0.70f),
                            )
                        } else {
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.16f),
                                0.50f to artworkDeep.copy(alpha = 0.34f),
                                1.0f to artworkDeep.copy(alpha = 0.58f),
                            )
                        },
                    ),
                )
                if (isTransparentTheme) {
                    Box(
                        modifier = bgFadeModifier.background(
                            Brush.linearGradient(
                                0.0f to Color.White.copy(alpha = 0.10f),
                                0.45f to Color.Transparent,
                                1.0f to artworkAccent.copy(alpha = 0.14f),
                            ),
                        ),
                    )
                }
            }

            PlayerBackgroundStyle.GRADIENT -> {
                Box(
                    modifier = bgFadeModifier.background(
                        Brush.verticalGradient(
                            0.0f to artworkAccent,
                            0.45f to artworkSecondary,
                            0.82f to artworkTertiary.copy(alpha = 0.72f),
                            1.0f to artworkDeep,
                        ),
                    ),
                )
                Box(modifier = bgFadeModifier.background(Color.Black.copy(alpha = 0.18f)))
            }

            PlayerBackgroundStyle.GLOW -> {
                Canvas(modifier = bgFadeModifier) {
                    drawRect(color = artworkDeep)
                    val phase = artworkPulse.value
                    val topOrbCenter = Offset(
                        x = size.width * (0.28f + phase * 0.34f),
                        y = size.height * (0.22f + sin(phase * Math.PI.toFloat()) * 0.05f),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                artworkAccent.copy(alpha = 0.78f),
                                artworkAccent.copy(alpha = 0.32f),
                                Color.Transparent,
                            ),
                            center = topOrbCenter,
                            radius = size.maxDimension * 0.62f,
                        ),
                        radius = size.maxDimension * 0.62f,
                        center = topOrbCenter,
                    )
                    val bottomOrbCenter = Offset(
                        x = size.width * (0.76f - phase * 0.30f),
                        y = size.height * 0.78f,
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                artworkSecondary.copy(alpha = 0.72f),
                                artworkTertiary.copy(alpha = 0.24f),
                                Color.Transparent,
                            ),
                            center = bottomOrbCenter,
                            radius = size.maxDimension * 0.60f,
                        ),
                        radius = size.maxDimension * 0.60f,
                        center = bottomOrbCenter,
                    )
                    drawRect(color = Color.Black.copy(alpha = 0.16f))
                }
            }

            PlayerBackgroundStyle.MESH -> {
                Canvas(modifier = bgFadeModifier) {
                    drawRect(color = artworkDeep)
                    val phase = artworkPulse.value
                    val angle = phase * Math.PI.toFloat()
                    val nodes = listOf(
                        Triple(
                            Offset(size.width * (0.16f + 0.16f * sin(angle)), size.height * 0.16f),
                            artworkAccent.copy(alpha = 0.85f),
                            size.maxDimension * 0.62f,
                        ),
                        Triple(
                            Offset(size.width * (0.86f - 0.14f * sin(angle)), size.height * 0.32f),
                            artworkSecondary.copy(alpha = 0.78f),
                            size.maxDimension * 0.58f,
                        ),
                        Triple(
                            Offset(size.width * (0.22f + 0.12f * sin(angle)), size.height * 0.76f),
                            artworkTertiary.copy(alpha = 0.76f),
                            size.maxDimension * 0.60f,
                        ),
                        Triple(
                            Offset(size.width * (0.82f - 0.16f * sin(angle)), size.height * 0.88f),
                            artworkAccent.copy(alpha = 0.64f),
                            size.maxDimension * 0.56f,
                        ),
                    )
                    nodes.forEach { (center, color, radius) ->
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(color, color.copy(alpha = color.alpha * 0.38f), Color.Transparent),
                                center = center,
                                radius = radius,
                            ),
                            radius = radius,
                            center = center,
                        )
                    }
                    drawRect(color = Color.Black.copy(alpha = 0.22f))
                }
            }
        }

        if (playerBackground == PlayerBackgroundStyle.BLUR || playerBackground == PlayerBackgroundStyle.GRADIENT) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = if (morphToMiniPlayer) state.progress.coerceIn(0f, 1f) else 1f
                        alpha = if (!morphToMiniPlayer) {
                            1f
                        } else if (state.isClosingOrCollapsed) {
                            smoothstep(0.45f, 0.96f, p)
                        } else {
                            smoothstep(0.05f, 0.85f, p)
                        }
                    },
            ) {
                val phase = artworkPulse.value
                val topCenter = Offset(
                    x = size.width * (0.25f + phase * 0.5f),
                    y = size.height * (0.24f + sin(phase * Math.PI.toFloat()) * 0.035f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            artworkAccent.copy(alpha = 0.28f),
                            artworkSecondary.copy(alpha = 0.10f),
                            Color.Transparent,
                        ),
                        center = topCenter,
                        radius = size.minDimension * 0.62f,
                    ),
                    radius = size.minDimension * 0.62f,
                    center = topCenter,
                )
                val bottomCenter = Offset(
                    x = size.width * (0.75f - phase * 0.45f),
                    y = size.height * 0.82f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            artworkTertiary.copy(alpha = 0.24f),
                            artworkSecondary.copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                        center = bottomCenter,
                        radius = size.minDimension * 0.65f,
                    ),
                    radius = size.minDimension * 0.65f,
                    center = bottomCenter,
                )
            }
        }

        // ── Layer 3: Hero Banner / Framed Artwork (portrait morphs between Mini Player thumbnail, full Hero, and 54.dp Compact Lyrics/Queue thumbnail) ──
        val liquidNavState = LocalLiquidNavState.current
        val reducedMotion = rememberReducedMotion()
        val playPauseArtworkScale by animateFloatAsState(
            targetValue = if (isPlaying || reducedMotion) 1f else 0.87f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 340f),
            label = "appleArtworkPlayScale",
        )
        if (!isLandscapeLayout && mediaMetadata?.thumbnailUrl != null) {
            if (artworkStyle == ArtworkStyle.FULL) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.58f)
                        .onGloballyPositioned { coords ->
                            if (transitionProgress < 0.01f && state.progress > 0.99f && coords.size.height > 0) {
                                fullHeroCenterY = coords.positionInRoot().y + coords.size.height / 2f
                            }
                        }
                        .graphicsLayer {
                            val p = state.progress.coerceIn(0f, 1f)
                            // Normalize morph progress so artwork reaches 100% exact MiniPlayer position/size at p == 0.02f before handoff.
                            val mp = ((p - 0.02f) / 0.98f).coerceIn(0f, 1f)
                            val tp = transitionProgress.coerceIn(0f, 1f)
                            val collapseProgress = 1f - mp
                            val expandedWeight = mp
                            val breath = artworkPulse.value * 0.042f * (1f - tp)
                            val fullPlayFactor = 1f + ((playPauseArtworkScale - 1f) * 0.30f) * expandedWeight * (1f - tp)
                            val compactScale = 54.dp.toPx() / size.minDimension.coerceAtLeast(1f)
                            val heroScale = (1f + (breath * expandedWeight)) * fullPlayFactor
                            val startScale = heroScale + (compactScale - heroScale) * tp
                            val measuredArtSizePx = liquidNavState?.miniArtSizePx ?: 0f
                            val targetArtPx = if (measuredArtSizePx > 0f) measuredArtSizePx else 40.dp.toPx()
                            val targetScale = targetArtPx / size.minDimension.coerceAtLeast(1f)
                            val s = targetScale + (startScale - targetScale) * mp
                            scaleX = s
                            scaleY = s

                            val measuredX = liquidNavState?.miniArtCenterX ?: 0f
                            val measuredY = liquidNavState?.miniArtCenterY ?: 0f
                            val targetCenterX = if (measuredX > 0f) measuredX else miniPlayerHorizontalPadding.toPx() + 28.dp.toPx()
                            val targetCenterY = if (measuredY > 0f) measuredY else screenMaxHeight.toPx() - miniPlayerBottomMargin.toPx() - miniPlayerHeight.toPx() / 2f
                            val pathProgress = collapseProgress
                            val fallbackCompactX = if (layoutDirection == LayoutDirection.Rtl) {
                                size.width - 47.dp.toPx()
                            } else {
                                47.dp.toPx()
                            }
                            val destX = if (compactThumbCenterX > 0f) compactThumbCenterX else fallbackCompactX
                            val destY = if (compactThumbCenterY > 0f) {
                                compactThumbCenterY
                            } else {
                                (if (portraitBodyTopPx > 0f) portraitBodyTopPx else 78.dp.toPx()) + 35.dp.toPx()
                            }
                            val restY = if (fullHeroCenterY > 0f) fullHeroCenterY else size.height / 2f
                            val kenBurnsX = sin(artworkPulse.value * Math.PI.toFloat()) * 4.dp.toPx() * expandedWeight * (1f - tp)
                            val expandedX = kenBurnsX + (destX - size.width / 2f) * tp
                            val expandedY = ((artworkPulse.value - 0.5f) * 7.dp.toPx() * expandedWeight * (1f - tp)) +
                                (destY - restY) * tp

                            translationX = expandedX * (1f - pathProgress) + (targetCenterX - size.width / 2f) * pathProgress
                            translationY = expandedY * (1f - pathProgress) + (targetCenterY - restY) * pathProgress

                            // Atomic handoff at p <= 0.02f matching MiniPlayerContent.hideArtwork when cover is already 100% aligned.
                            val morphFade = if (p > 0.02f) 1f else 0f
                            val collapseReveal = if (collapseProgress > 0.01f) {
                                smoothstep(0.02f, 0.22f, collapseProgress)
                            } else 0f
                            // Atomic handoff at tp >= 0.995f so two covers NEVER overlap/ghost
                            val lyricsHandoffAlpha = if (tp < 0.995f) 1f else 0f
                            val baseAlpha = maxOf(lyricsHandoffAlpha, collapseReveal)
                            alpha = baseAlpha * morphFade
                            if (collapseProgress > 0.001f || tp > 0.001f) {
                                val cropProgress = maxOf(
                                    1f - smoothstep(0.0f, 0.72f, mp),
                                    smoothstep(0.0f, 0.55f, tp),
                                )
                                val cornerDp = (12.dp * smoothstep(0.0f, 0.65f, tp)) +
                                    (10.dp * smoothstep(0.0f, 0.85f, collapseProgress) * (1f - tp))
                                val unscaledCorner = cornerDp.toPx() / s.coerceAtLeast(0.05f)
                                shape = MorphArtworkShape(cropProgress = cropProgress, cornerRadiusPx = unscaledCorner)
                                clip = true
                            } else {
                                clip = false
                            }
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .drawWithContent {
                            drawContent()
                            val cp = (1f - state.progress.coerceIn(0f, 1f)).coerceIn(0f, 1f)
                            val tp = transitionProgress.coerceIn(0f, 1f)
                            val morphOut = maxOf(cp, tp)
                            if (morphOut <= 0.001f) {
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colorStops = smootherstepStops,
                                        startY = 0f,
                                        endY = size.height,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            } else if (morphOut < 0.35f) {
                                val feather = (1f - morphOut / 0.35f).coerceIn(0f, 1f)
                                val fadedStops = Array(smootherstepStops.size) { idx ->
                                    val stop = smootherstepStops[idx]
                                    val a = 1f + (stop.second.alpha - 1f) * feather
                                    stop.first to Color.White.copy(alpha = a)
                                }
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colorStops = fadedStops,
                                        startY = 0f,
                                        endY = size.height,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                        },
                ) {
                    if (!hidePlayerThumbnail) {
                        SwipeableArtworkImage(
                            coverImageRequest = coverImageRequest,
                            title = title,
                            mediaId = mediaMetadata?.id,
                            playerConnection = playerConnection,
                            swipeEnabled = swipeThumbnail && isPlayerMode,
                            artworkStyle = ArtworkStyle.FULL,
                        )
                    }
                }
            } else {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.54f)
                        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                        .padding(top = 56.dp, bottom = 12.dp, start = 28.dp, end = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val artSize = minOf(maxWidth, maxHeight, 320.dp)
                    Box(
                        modifier = Modifier
                            .size(artSize)
                            .onGloballyPositioned { coords ->
                                if (transitionProgress < 0.01f && state.progress > 0.99f && coords.size.height > 0) {
                                    framedHeroCenterY = coords.positionInRoot().y + coords.size.height / 2f
                                }
                            }
                            .graphicsLayer {
                                val p = state.progress.coerceIn(0f, 1f)
                                val mp = ((p - 0.02f) / 0.98f).coerceIn(0f, 1f)
                                val tp = transitionProgress.coerceIn(0f, 1f)
                                val collapseProgress = 1f - mp
                                val expandedWeight = mp
                                val breath = artworkPulse.value * 0.032f * (1f - tp)
                                val playFactor = 1f + (playPauseArtworkScale - 1f) * expandedWeight * (1f - tp)
                                val compactScale = 54.dp.toPx() / size.minDimension.coerceAtLeast(1f)
                                val heroScale = (1f + (breath * expandedWeight)) * playFactor
                                val startScale = heroScale + (compactScale - heroScale) * tp
                                val measuredArtSizePx = liquidNavState?.miniArtSizePx ?: 0f
                                val targetArtPx = if (measuredArtSizePx > 0f) measuredArtSizePx else 40.dp.toPx()
                                val targetScale = targetArtPx / size.minDimension.coerceAtLeast(1f)
                                val s = targetScale + (startScale - targetScale) * mp
                                scaleX = s
                                scaleY = s

                                val measuredX = liquidNavState?.miniArtCenterX ?: 0f
                                val measuredY = liquidNavState?.miniArtCenterY ?: 0f
                                val targetCenterX = if (measuredX > 0f) measuredX else miniPlayerHorizontalPadding.toPx() + 28.dp.toPx()
                                val targetCenterY = if (measuredY > 0f) measuredY else screenMaxHeight.toPx() - miniPlayerBottomMargin.toPx() - miniPlayerHeight.toPx() / 2f
                                val pathProgress = collapseProgress
                                val screenW = screenMaxWidth.toPx()
                                val restCenterY = if (framedHeroCenterY > 0f) framedHeroCenterY else screenMaxHeight.toPx() * 0.30f
                                val fallbackCompactX = if (layoutDirection == LayoutDirection.Rtl) {
                                    screenW - 47.dp.toPx()
                                } else {
                                    47.dp.toPx()
                                }
                                val destX = if (compactThumbCenterX > 0f) compactThumbCenterX else fallbackCompactX
                                val destY = if (compactThumbCenterY > 0f) {
                                    compactThumbCenterY
                                } else {
                                    (if (portraitBodyTopPx > 0f) portraitBodyTopPx else 78.dp.toPx()) + 35.dp.toPx()
                                }

                                val expandedX = (destX - screenW / 2f) * tp
                                val expandedY = ((artworkPulse.value - 0.5f) * 5.dp.toPx() * expandedWeight * (1f - tp)) +
                                    (destY - restCenterY) * tp

                                translationX = expandedX * (1f - pathProgress) + (targetCenterX - screenW / 2f) * pathProgress
                                translationY = expandedY * (1f - pathProgress) + (targetCenterY - restCenterY) * pathProgress

                                // Atomic handoff at p <= 0.02f matching MiniPlayerContent.hideArtwork when cover is already 100% aligned.
                                val morphFade = if (p > 0.02f) 1f else 0f
                                val collapseReveal = if (collapseProgress > 0.01f) {
                                    smoothstep(0.02f, 0.22f, collapseProgress)
                                } else 0f
                                // Atomic handoff at tp >= 0.995f so two covers NEVER overlap/ghost
                                val lyricsHandoffAlpha = if (tp < 0.995f) 1f else 0f
                                val baseAlpha = maxOf(lyricsHandoffAlpha, collapseReveal)
                                alpha = baseAlpha * morphFade
                                if (collapseProgress > 0.001f) {
                                    val cornerDp = 10.dp + (24.dp - 10.dp) * mp
                                    shape = RoundedCornerShape(cornerDp.toPx() / s.coerceAtLeast(0.05f))
                                    clip = true
                                } else {
                                    clip = false
                                }
                            },
                    ) {
                        if (!hidePlayerThumbnail) {
                            SwipeableArtworkImage(
                                coverImageRequest = coverImageRequest,
                                title = title,
                                mediaId = mediaMetadata?.id,
                                playerConnection = playerConnection,
                                swipeEnabled = swipeThumbnail && isPlayerMode,
                                artworkStyle = artworkStyle,
                                cornerRadius = 24.dp,
                                shadowScale = ((1f - transitionProgress) * state.progress.coerceIn(0f, 1f)).coerceIn(0f, 1f),
                            )
                        }
                    }
                }
            }
        }

        // ── Layer 4: Top Scrim (8-step gradient behind status bar) ──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isLandscapeLayout) 72.dp else 130.dp)
                .graphicsLayer {
                    val p = if (morphToMiniPlayer) state.progress.coerceIn(0f, 1f) else 1f
                    alpha = if (!morphToMiniPlayer) {
                        1f
                    } else if (state.isClosingOrCollapsed) {
                        smoothstep(0.55f, 0.98f, p)
                    } else {
                        smoothstep(0.20f, 0.85f, p)
                    }
                }
                .background(
                    Brush.verticalGradient(colorStops = topScrimStops),
                ),
        )

        // ── Layer 5: Content Layer (detached once invisible while closing so touches pass straight through) ──
        if (showOverlayAndControls) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .let {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && overlayBlurRadius > 0.dp) {
                        it.blur(overlayBlurRadius)
                    } else it
                }
                .graphicsLayer {
                    val p = if (morphToMiniPlayer) state.progress.coerceIn(0f, 1f) else 1f
                    val contentFade = if (!morphToMiniPlayer) {
                        1f
                    } else if (state.isClosingOrCollapsed) {
                        smoothstep(0.64f, 0.98f, p)
                    } else {
                        smoothstep(0.36f, 0.98f, p)
                    }
                    val collapseScale = 1f - ((1f - p) * 0.04f)
                    val s = (1f - (overlayAnimProgress * 0.035f)) * collapseScale
                    scaleX = s
                    scaleY = s
                    translationY = if (!morphToMiniPlayer) {
                        0f
                    } else if (state.isClosingOrCollapsed) {
                        (1f - p) * 64.dp.toPx()
                    } else {
                        (1f - contentFade) * 36.dp.toPx()
                    }
                    alpha = (1f - (overlayAnimProgress * 0.20f)) * contentFade
                },
        ) {
            val renderBottomControls: @Composable (compact: Boolean) -> Unit = { compact ->
                BottomControls(
                    positionMs = positionMs,
                    durationMs = durationMs,
                    isPlaying = isPlaying,
                    losslessLabel = losslessLabel,
                    controlsEnabled = (compact || mode != NowPlayingMode.LYRICS || lyricsAutoHide.controlsOpen) && !state.isClosingOrCollapsed,
                    onScrubbingChanged = { isScrubbing = it },
                    onVolumeDraggingChanged = { isVolumeDragging = it },
                    onSeek = { playerConnection.player.seekTo(it) },
                    onPlayPause = { playerConnection.togglePlayPause() },
                    onNext = { playerConnection.player.seekToNext() },
                    onPrev = { playerConnection.player.seekToPrevious() },
                    mode = mode,
                    sliderStyle = sliderStyle,
                    squigglySlider = squigglySlider,
                    playerButtonsStyle = playerButtonsStyle,
                    showTranslationLabel = showTranslation,
                    currentProvider = currentLyrics?.takeIf { it.id == mediaMetadata?.id }?.provider?.takeIf { it.isNotBlank() },
                    onProviderClick = { showProviderPicker = true },
                    onLyricsClick = {
                        onModeChange(if (mode == NowPlayingMode.LYRICS) NowPlayingMode.PLAYER else NowPlayingMode.LYRICS)
                    },
                    onCastClick = { showCastDialog = true },
                    onQueueClick = {
                        onModeChange(if (mode == NowPlayingMode.QUEUE) NowPlayingMode.PLAYER else NowPlayingMode.QUEUE)
                    },
                    compact = compact,
                )
            }

            val renderCompactHeader: @Composable (compact: Boolean) -> Unit = { compact ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (compact) 12.dp else 20.dp,
                            vertical = if (compact) 4.dp else 8.dp,
                        )
                        .clickable(
                            interactionSource = artTitleInteraction,
                            indication = null,
                            onClick = { onModeChange(NowPlayingMode.PLAYER) },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val compactThumbShape = if (artworkStyle == ArtworkStyle.FULL) {
                        RoundedCornerShape(if (compact) 10.dp else 12.dp)
                    } else {
                        artworkShapeFor(artworkStyle, defaultCornerRadius = if (compact) 10.dp else 12.dp)
                    }
                    AsyncImage(
                        model = coverImageRequest,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(if (compact) 44.dp else 54.dp)
                            .onGloballyPositioned { coords ->
                                if (!compact && coords.size.width > 0) {
                                    val pos = coords.positionInRoot()
                                    compactThumbCenterX = pos.x + coords.size.width / 2f
                                    compactThumbCenterY = pos.y + coords.size.height / 2f
                                }
                            }
                            .graphicsLayer {
                                // Atomic handoff at tp >= 0.995f so two covers NEVER overlap or ghost
                                alpha = if (compact || transitionProgress >= 0.995f) 1f else 0f
                            }
                            .clip(compactThumbShape),
                    )
                    Spacer(modifier = Modifier.width(if (compact) 10.dp else 12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = if (compact) 14.sp else 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))
                        Text(
                            text = artist,
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = if (compact) 12.sp else 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val btnSize = if (compact) 34.dp else 40.dp
                    val showLyricsShareButton = mode == NowPlayingMode.LYRICS &&
                        (compact || !lyricsAutoHide.controlsOpen || isSelectingLyricsForShare)
                    if (showLyricsShareButton) {
                        IconButton(
                            onClick = {
                                if (isSelectingLyricsForShare) {
                                    isSelectingLyricsForShare = false
                                    selectedLyricIndices = emptySet()
                                } else {
                                    selectedLyricIndices = emptySet()
                                    isSelectingLyricsForShare = true
                                }
                            },
                            modifier = Modifier.size(btnSize),
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (isSelectingLyricsForShare) R.drawable.close else R.drawable.share,
                                ),
                                contentDescription = if (isSelectingLyricsForShare) "Batal" else "Share lyrics",
                                tint = Color.White,
                                modifier = Modifier.size(if (compact) 18.dp else 20.dp),
                            )
                        }
                    }
                    if (compact || !showLyricsShareButton) {
                        IconButton(
                            onClick = { playerConnection.toggleLike() },
                            modifier = Modifier.size(btnSize),
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (isFavorite) R.drawable.favorite else R.drawable.favorite_border,
                                ),
                                contentDescription = if (isFavorite) "Unlike" else "Like",
                                tint = if (isFavorite) Color(0xFFFF3B5C) else Color.White,
                                modifier = Modifier.size(if (compact) 19.dp else 21.dp),
                            )
                        }
                        IconButton(
                            onClick = onMoreClick,
                            modifier = Modifier.size(btnSize),
                        ) {
                            Icon(
                                imageVector = SongfyIcons.Ellipsis,
                                contentDescription = "More",
                                tint = Color.White,
                                modifier = Modifier.size(if (compact) 20.dp else 22.dp),
                            )
                        }
                    }
                }
            }

            val renderLyricsAndQueueBody: @Composable (compact: Boolean) -> Unit = { compact ->
                AnimatedContent(
                    targetState = mode,
                    transitionSpec = {
                        (
                            fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                                androidx.compose.animation.slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it / 18 }
                            ) togetherWith (
                            fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                                androidx.compose.animation.slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { -it / 18 }
                            )
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "lyricsQueueBody",
                ) { activeMode ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (activeMode == NowPlayingMode.LYRICS) {
                            SyncedLyricsView(
                                lines = parsedLyrics,
                                positionProvider = { currentEffectiveProvider() + lyricsOffset },
                                isPlaying = isPlaying,
                                onSeek = { playerConnection.player.seekTo((it - lyricsOffset).coerceAtLeast(0L)) },
                                isLoading = lrcText == null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .songfyTapToRevealControls(
                                        enabled = !compact && !lyricsAutoHide.controlsOpen && !isSelectingLyricsForShare,
                                        onReveal = lyricsAutoHide::reveal,
                                    ),
                                translations = translatedLines,
                                showTranslation = showTranslation,
                                isTranslating = isTranslating,
                                bottomContentPadding = if (isSelectingLyricsForShare) 88.dp else 24.dp,
                                isSelectionMode = isSelectingLyricsForShare,
                                selectedIndices = selectedLyricIndices,
                                onToggleLineSelection = { idx ->
                                    selectedLyricIndices = if (idx in selectedLyricIndices) {
                                        selectedLyricIndices - idx
                                    } else if (selectedLyricIndices.size < 7) {
                                        selectedLyricIndices + idx
                                    } else {
                                        Toast.makeText(context, "Maksimal 7 baris lirik", Toast.LENGTH_SHORT).show()
                                        selectedLyricIndices
                                    }
                                },
                                onUserInteraction = {
                                    if (!compact && !isSelectingLyricsForShare && lyricsAutoHide.controlsOpen) {
                                        lyricsAutoHide.userInteracted()
                                    }
                                },
                                onScrollUp = {
                                    if (!compact && !isSelectingLyricsForShare) lyricsAutoHide.reveal()
                                },
                                onScrollDown = {
                                    if (!compact && !isSelectingLyricsForShare) {
                                        lyricsReadingAhead = true
                                        lyricsAutoHide.conceal()
                                    }
                                },
                                showFloatingActions = compact || isSelectingLyricsForShare || !lyricsReadingAhead,
                                onTranslateClick = {
                                    if (isTranslating) return@SyncedLyricsView
                                    if (!compact && lyricsAutoHide.controlsOpen) lyricsAutoHide.userInteracted()
                                    if (showTranslation) {
                                        showTranslation = false
                                    } else {
                                        if (translatedLines == null) {
                                            showTranslationToastPending = true
                                        }
                                        showTranslation = true
                                    }
                                },
                            )

                            androidx.compose.animation.AnimatedVisibility(
                                visible = isSelectingLyricsForShare,
                                enter = androidx.compose.animation.fadeIn(tween(180)) +
                                    androidx.compose.animation.slideInVertically { it / 2 },
                                exit = androidx.compose.animation.fadeOut(tween(140)) +
                                    androidx.compose.animation.slideOutVertically { it / 2 },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 24.dp, vertical = 14.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 360.dp)
                                        .songfyLiquidGlass(
                                            dark = true,
                                            shadowElevation = 18.dp,
                                            shape = RoundedCornerShape(24.dp),
                                        )
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Color.White.copy(alpha = 0.12f))
                                            .clickable {
                                                isSelectingLyricsForShare = false
                                                selectedLyricIndices = emptySet()
                                            }
                                            .padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.close),
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Batal",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }

                                    val canShare = selectedLyricIndices.isNotEmpty()
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                if (canShare) Color.White else Color.White.copy(alpha = 0.25f),
                                            )
                                            .clickable(enabled = canShare) {
                                                showShareLyricsSheet = true
                                            }
                                            .padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.share),
                                            contentDescription = null,
                                            tint = if (canShare) Color.Black else Color.White.copy(alpha = 0.5f),
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Bagikan",
                                            color = if (canShare) Color.Black else Color.White.copy(alpha = 0.5f),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        } else if (activeMode == NowPlayingMode.QUEUE) {
                            QueueContent(
                                playerConnection = playerConnection,
                                shuffleModeEnabled = shuffleModeEnabled,
                                repeatMode = repeatMode,
                                nestedScrollConnection = remember { object : NestedScrollConnection {} },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            val renderPlayerTitleAndPreview: @Composable (horizontalPadding: Dp, compact: Boolean) -> Unit = { hPad, compact ->
                // Title, Artist, Circular ♥ Favorite & Circular ⋯ button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = if (compact) 17.sp else 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))
                        Text(
                            text = artist,
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = if (compact) 13.5.sp else 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!requesterName.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(if (compact) 4.dp else 6.dp))
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(0.6.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                    .padding(horizontal = 9.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.group),
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Direquest oleh $requesterName",
                                    color = Color.White.copy(alpha = 0.90f),
                                    fontSize = if (compact) 11.sp else 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    val actionSize = if (compact) 32.dp else 36.dp
                    Box(
                        modifier = Modifier
                            .size(actionSize)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true, radius = 18.dp),
                                onClick = { playerConnection.toggleLike() },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(
                                if (isFavorite) R.drawable.favorite else R.drawable.favorite_border,
                            ),
                            contentDescription = if (isFavorite) "Unlike" else "Like",
                            tint = if (isFavorite) Color(0xFFFF3B5C) else Color.White,
                            modifier = Modifier.size(if (compact) 17.dp else 19.dp),
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                        modifier = Modifier
                            .size(actionSize)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true, radius = 18.dp),
                                onClick = onMoreClick,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = SongfyIcons.Ellipsis,
                            contentDescription = "More options",
                            tint = Color.White,
                            modifier = Modifier.size(if (compact) 18.dp else 20.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (compact) 6.dp else 18.dp))

                // Single-line lyrics preview — matches SyncedLyricsView karaoke sweep + trailing ">" affordance
                val arrivingSoonText = stringResource(R.string.lyrics_arriving_soon)
                val arrivingSoonId = if (Locale.getDefault().language == "in" ||
                    Locale.getDefault().language == "id") "Kata-katanya segera tiba" else arrivingSoonText
                val activePreviewLine = parsedLyrics.getOrNull(previewActiveIndex)?.takeIf { it.text.isNotBlank() }
                val previewKey = if (activePreviewLine != null) previewActiveIndex else -1
                val previewEasing = remember {
                    androidx.compose.animation.core.CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
                }
                val previewHeight = with(androidx.compose.ui.platform.LocalDensity.current) {
                    (if (compact) 38.sp else 46.sp).toDp()
                }
                val previewTextStyle = LocalTextStyle.current.copy(
                    fontSize = if (compact) 14.5.sp else 17.sp,
                    lineHeight = if (compact) 18.sp else 22.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Start,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.Both,
                    ),
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(previewHeight)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            onModeChange(NowPlayingMode.LYRICS)
                        },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    AnimatedContent(
                        targetState = previewKey,
                        transitionSpec = {
                            (
                                androidx.compose.animation.slideInVertically(
                                    tween(520, easing = previewEasing),
                                ) { it / 2 } + fadeIn(tween(420, delayMillis = 80, easing = previewEasing))
                                ) togetherWith (
                                androidx.compose.animation.slideOutVertically(
                                    tween(440, easing = previewEasing),
                                ) { -it / 2 } + fadeOut(tween(300, easing = previewEasing))
                                )
                        },
                        label = "lyricsPreview",
                    ) { lineIdx ->
                        val line = parsedLyrics.getOrNull(lineIdx)?.takeIf { it.text.isNotBlank() }
                        val effectiveWords = remember(line?.text, line?.words, line?.startMs, line?.endMs) {
                            if (line != null) buildEffectiveKaraokeWords(line) else emptyList()
                        }
                        if (line != null && effectiveWords.isNotEmpty()) {
                            KaraokeLine(
                                text = line.text,
                                words = effectiveWords,
                                textStyle = previewTextStyle,
                                positionProvider = previewPositionProvider,
                                dimAlpha = 0.38f,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = hPad),
                            )
                        } else {
                            val fallbackText = line?.text ?: arrivingSoonId
                            Text(
                                text = fallbackText,
                                color = Color.White.copy(alpha = 0.82f),
                                style = previewTextStyle,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = hPad),
                            )
                        }
                    }
                }
            }

            // Drag handle pill and "Playing from ..." header text
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = if (isLandscapeLayout) 2.dp else 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .clickable(
                            interactionSource = closeInteraction,
                            indication = null,
                        ) { onClose() }
                        .padding(horizontal = 28.dp, vertical = if (isLandscapeLayout) 3.dp else 6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 4.5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.40f)),
                    )
                }

                if (!isLandscapeLayout) {
                    Spacer(modifier = Modifier.height(6.dp))
                }

                val albumText = mediaMetadata?.album?.title?.takeIf { it.isNotBlank() } ?: mediaMetadata?.title ?: ""
                if (albumText.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.playing_from, albumText),
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = if (isLandscapeLayout) 10.5.sp else 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (isLandscapeLayout) {
                // Landscape layout: Controls & Lyrics/Queue on Left; Hero Artwork & Compact Header+Controls on Right
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Bottom))
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Left column: Title + Lyrics Preview + Controls (PLAYER) -> SyncedLyricsView / QueueContent (LYRICS/QUEUE)
                    Box(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight()
                            .then(
                                if (!isPlayerMode) {
                                    Modifier.pointerInput(Unit) {
                                        detectVerticalDragGestures { _, _ -> }
                                    }
                                } else {
                                    Modifier
                                }
                            ),
                    ) {
                        if (transitionProgress < 0.99f) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val outAlpha = 1f - smoothstep(0.05f, 0.72f, transitionProgress)
                                        translationY = -transitionProgress * 32.dp.toPx()
                                        alpha = outAlpha
                                        val s = 1f - transitionProgress * 0.04f
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.Center,
                            ) {
                                renderPlayerTitleAndPreview(14.dp, true)
                                Spacer(modifier = Modifier.height(4.dp))
                                renderBottomControls(true)
                            }
                        }

                        if (transitionProgress > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val inAlpha = smoothstep(0.14f, 0.90f, transitionProgress)
                                        translationY = (1f - transitionProgress) * 64.dp.toPx()
                                        alpha = inAlpha
                                    },
                            ) {
                                renderLyricsAndQueueBody(true)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Right column: Hero Artwork (PLAYER) -> morphs to Compact Header + Controls (LYRICS/QUEUE)
                    Box(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (transitionProgress < 0.99f && !hidePlayerThumbnail && mediaMetadata?.thumbnailUrl != null) {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val breath = artworkPulse.value * 0.036f
                                        val s = (1f - transitionProgress * 0.14f) * (1f + breath)
                                        scaleX = s
                                        scaleY = s
                                        translationY = ((artworkPulse.value - 0.5f) * 6.dp.toPx()) - (transitionProgress * 28.dp.toPx())
                                        alpha = 1f - smoothstep(0.05f, 0.75f, transitionProgress)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                val artSize = minOf(maxWidth * 0.88f, maxHeight * 0.92f, 320.dp)
                                val landscapeStyle = if (artworkStyle == ArtworkStyle.FULL) ArtworkStyle.DEFAULT else artworkStyle
                                Box(
                                    modifier = Modifier.size(artSize),
                                ) {
                                    SwipeableArtworkImage(
                                        coverImageRequest = coverImageRequest,
                                        title = title,
                                        mediaId = mediaMetadata?.id,
                                        playerConnection = playerConnection,
                                        swipeEnabled = swipeThumbnail && isPlayerMode,
                                        artworkStyle = landscapeStyle,
                                        cornerRadius = 22.dp,
                                    )
                                }
                            }
                        }

                        if (transitionProgress > 0.01f) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val inAlpha = smoothstep(0.14f, 0.90f, transitionProgress)
                                        translationY = (1f - transitionProgress) * 32.dp.toPx()
                                        alpha = inAlpha
                                    }
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                renderCompactHeader(true)
                                renderBottomControls(true)
                            }
                        }
                    }
                }
            } else {
                // Portrait layout: Morphs between Hero Player mode & Compact Lyrics/Queue mode
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .onGloballyPositioned { coords ->
                            val y = coords.positionInRoot().y
                            if (y > 0f) portraitBodyTopPx = y
                        }
                        .then(
                            if (!isPlayerMode) {
                                // Absorb vertical drags in Lyrics/Queue body so only the top "Playing from" header can dismiss Now Playing
                                Modifier.pointerInput(Unit) {
                                    detectVerticalDragGestures { _, _ -> }
                                }
                            } else {
                                Modifier
                            }
                        ),
                ) {
                    if (transitionProgress > 0.01f) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    // Keep header stationary vertically so the morphing cover lands on an exact fixed target
                                    alpha = ((transitionProgress - 0.12f) * 1.25f).coerceIn(0f, 1f)
                                },
                        ) {
                            renderCompactHeader(false)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .graphicsLayer {
                                        translationY = (1f - transitionProgress) * 40.dp.toPx()
                                    },
                            ) {
                                renderLyricsAndQueueBody(false)
                            }
                        }
                    }

                    if (transitionProgress < 0.99f) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationY = -transitionProgress * 60.dp.toPx()
                                    alpha = (1f - transitionProgress * 1.45f).coerceIn(0f, 1f)
                                },
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            renderPlayerTitleAndPreview(24.dp, false)
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }

                if (mode == NowPlayingMode.LYRICS) {
                    SongfySlidingPlayerDeck(
                        visible = lyricsAutoHide.controlsOpen,
                        modifier = Modifier
                            .fillMaxWidth()
                            .songfyTrackLyricsDeckInteractions(lyricsAutoHide),
                    ) {
                        renderBottomControls(false)
                    }
                } else {
                    renderBottomControls(false)
                }
            }
        }
        }
        }

        if (showSleepTimerDialog) {
            PlayerSleepTimerDialog(
                onDismiss = { showSleepTimerDialog = false },
            )
        }

        CompositionLocalProvider(LocalSongfyBackdrop provides if (useNowPlayingBackdrop) nowPlayingBackdrop else null) {
            if (castAnimProgress > 0.005f) {
                CastAudioDialog(
                    animProgress = castAnimProgress,
                    onDismiss = { showCastDialog = false },
                )
            }

            if (offsetDialogAnimProgress > 0.005f) {
                LyricsOffsetDialog(
                    initialOffsetMs = lyricsOffset,
                    animProgress = offsetDialogAnimProgress,
                    onDismiss = { showLyricsOffsetDialog = false },
                    onSaveOffset = { newOffset ->
                        currentSong?.song?.let { song ->
                            coroutineScope.launch(Dispatchers.IO) {
                                database.query {
                                    update(song.copy(lyricsOffset = newOffset))
                                }
                            }
                        }
                    },
                )
            }

            // Floating 3-dots Menu Popover with Liquid Glass & screen blur
            if (!suppressMenuOverlayForNav && menuAnimProgress > 0.005f && mediaMetadata != null) {
                val meta = mediaMetadata!!
                val isDownloaded = download?.state == Download.STATE_COMPLETED
                val isCached = currentSong?.song?.dateDownload != null || runCatching {
                    playerConnection.service.playerCache.isCached(meta.id, 0, 1024)
                }.getOrDefault(false)
                val isLocal = currentSong?.song?.isLocal == true

                SongOptionsMenu(
                    albumName = meta.album?.title ?: meta.title,
                    artistName = meta.artists.joinToString { it.name }.takeIf { it.isNotBlank() } ?: "Unknown Artist",
                    animProgress = menuAnimProgress,
                    isLyricsOrQueueMode = !isPlayerMode,
                    isCached = isCached,
                    isDownloaded = isDownloaded,
                    isLocal = isLocal,
                    keepScreenOn = keepScreenOn,
                    onDismiss = { showSongOptionsMenu = false },
                    onAction = { action ->
                        showSongOptionsMenu = false
                        when (action) {
                            "share" -> {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, com.metrolist.music.utils.SongfyLinks.watchUrl(meta.id))
                                }
                                context.startActivity(Intent.createChooser(intent, null))
                            }
                            "info" -> {
                                bottomSheetPageState.show { ShowMediaInfo(meta.id) }
                            }
                            "playlist" -> {
                                showChoosePlaylistDialog = true
                            }
                            "play_next" -> {
                                playerConnection.playNext(meta.toMediaItem())
                                Toast.makeText(context, "Playing next", Toast.LENGTH_SHORT).show()
                            }
                            "queue" -> {
                                playerConnection.addToQueue(meta.toMediaItem())
                                Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
                            }
                            "download" -> {
                                downloadUtil.download(meta)
                                Toast.makeText(context, "Downloading...", Toast.LENGTH_SHORT).show()
                            }
                            "remove_download" -> {
                                DownloadService.sendRemoveDownload(
                                    context,
                                    ExoDownloadService::class.java,
                                    meta.id,
                                    false,
                                )
                            }
                            "remove_cache" -> {
                                runCatching {
                                    playerConnection.service.playerCache.removeResource(meta.id)
                                }
                                coroutineScope.launch(Dispatchers.IO) {
                                    database.query {
                                        getSongByIdBlocking(meta.id)?.let { update(it.song.copy(dateDownload = null)) }
                                    }
                                }
                                Toast.makeText(context, "Removed from cache", Toast.LENGTH_SHORT).show()
                            }
                            "album" -> {
                                val albumId = meta.album?.id
                                    ?: currentSong?.album?.id
                                    ?: currentSong?.song?.albumId
                                if (!albumId.isNullOrBlank()) {
                                    suppressMenuOverlayForNav = true
                                    state.collapseSoftAndThen {
                                        navController.navigate("album/$albumId") { launchSingleTop = true }
                                    }
                                } else {
                                    Toast.makeText(context, "Album tidak tersedia", Toast.LENGTH_SHORT).show()
                                }
                            }
                            "artist" -> {
                                val artistId = meta.artists.firstOrNull { !it.id.isNullOrBlank() }?.id
                                    ?: currentSong?.artists?.firstOrNull { it.id.isNotBlank() }?.id
                                if (!artistId.isNullOrBlank()) {
                                    suppressMenuOverlayForNav = true
                                    state.collapseSoftAndThen {
                                        navController.navigate("artist/$artistId") { launchSingleTop = true }
                                    }
                                } else {
                                    Toast.makeText(context, "Artis tidak tersedia", Toast.LENGTH_SHORT).show()
                                }
                            }
                            "sleep" -> {
                                showSleepTimerDialog = true
                            }
                            "equalizer" -> {
                                suppressMenuOverlayForNav = true
                                state.collapseSoftAndThen {
                                    navController.navigate("equalizer") { launchSingleTop = true }
                                }
                            }
                            "keep_screen_on" -> {
                                keepScreenOn = !keepScreenOn
                            }
                            "lyrics_offset" -> {
                                showLyricsOffsetDialog = true
                            }
                        }
                    },
                )
            }
        }

        if (showShareLyricsSheet && selectedLyricIndices.isNotEmpty()) {
            val pickedLines = selectedLyricIndices
                .sorted()
                .mapNotNull { idx -> parsedLyrics.getOrNull(idx)?.text }
            if (pickedLines.isNotEmpty()) {
                ShareLyricsSheet(
                    selectedLines = pickedLines,
                    songTitle = title,
                    artistName = artist,
                    coverUrl = mediaMetadata?.thumbnailUrl,
                    accentColor = artworkAccent,
                    secondaryColor = artworkSecondary,
                    onDismiss = {
                        showShareLyricsSheet = false
                    },
                )
            }
        }

        if (mediaMetadata != null) {
            LyricsProviderPickerOverlay(
                visible = showProviderPicker,
                currentProvider = currentLyrics?.takeIf { it.id == mediaMetadata?.id }?.provider?.takeIf { it.isNotBlank() },
                preferredProvider = LyricsProviderRegistry.deserializeProviderOrder(providerOrder).firstOrNull(),
                switchingProviderName = switchingProviderName,
                onSelectProvider = { pickedName ->
                    val meta = mediaMetadata ?: return@LyricsProviderPickerOverlay
                    val currentOrder = LyricsProviderRegistry.deserializeProviderOrder(providerOrder)
                    val newOrder = listOf(pickedName) + currentOrder.filter { it != pickedName }
                    onProviderOrderChange(LyricsProviderRegistry.serializeProviderOrder(newOrder))
                    switchingProviderName = pickedName
                    coroutineScope.launch(Dispatchers.IO) {
                        var loadedLyrics: String? = null
                        var loadedProvider: String? = null
                        try {
                            val cleanedTitle = LyricsUtils.cleanTitleForSearch(meta.title)
                            val artistNames = meta.artists.joinToString { it.name }
                            val candidates = newOrder.mapNotNull { LyricsProviderRegistry.getProviderByName(it) }
                            for (provider in candidates) {
                                val res = try {
                                    withTimeoutOrNull(8000L) {
                                        provider.getLyrics(
                                            context,
                                            meta.id,
                                            cleanedTitle,
                                            artistNames,
                                            meta.duration,
                                            meta.album?.title,
                                        )
                                    }
                                } catch (_: Exception) {
                                    null
                                }
                                val text = res?.getOrNull()?.takeIf { it.isNotBlank() }
                                if (text != null) {
                                    loadedLyrics = LyricsUtils.filterLyricsCreditLines(text)
                                    loadedProvider = provider.name
                                    break
                                }
                            }
                            if (loadedLyrics != null && loadedProvider != null) {
                                database.query {
                                    upsert(LyricsEntity(meta.id, loadedLyrics, loadedProvider))
                                }
                                withContext(Dispatchers.Main) {
                                    translatedLines = null
                                    val msg = if (loadedProvider == pickedName) {
                                        "Lirik dimuat dari ${lyricsProviderDisplayName(loadedProvider)}"
                                    } else {
                                        "${lyricsProviderDisplayName(pickedName)} tidak tersedia, otomatis beralih ke ${lyricsProviderDisplayName(loadedProvider)}"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(context, "Lirik tidak ditemukan di semua penyedia", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } finally {
                            withContext(Dispatchers.Main) {
                                switchingProviderName = null
                                showProviderPicker = false
                            }
                        }
                    }
                },
                onDismiss = {
                    if (switchingProviderName == null) {
                        showProviderPicker = false
                    }
                },
            )
        }

        if (mediaMetadata != null) {
            AddToPlaylistDialog(
                isVisible = showChoosePlaylistDialog,
                onGetSong = {
                    database.withTransaction {
                        insert(mediaMetadata!!)
                    }
                    listOf(mediaMetadata!!.id)
                },
                onGetSongIds = { listOf(mediaMetadata!!.id) },
                onDismiss = {
                    showChoosePlaylistDialog = false
                },
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Swipeable Artwork (shared between Portrait Hero & Landscape Hero)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SwipeableArtworkImage(
    coverImageRequest: ImageRequest,
    title: String,
    mediaId: String?,
    playerConnection: PlayerConnection,
    swipeEnabled: Boolean,
    artworkStyle: ArtworkStyle = ArtworkStyle.FULL,
    cornerRadius: Dp = 24.dp,
    shadowScale: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val layoutDirection = LocalLayoutDirection.current
    val coverSwipeOffsetX = remember { Animatable(0f) }
    var heroWidthPx by remember { mutableFloatStateOf(1080f) }

    val cardShape = remember(artworkStyle, cornerRadius) {
        artworkShapeFor(artworkStyle, defaultCornerRadius = cornerRadius)
    }
    val gapPx = with(density) {
        when (artworkStyle) {
            ArtworkStyle.FULL -> 0.dp.toPx()
            ArtworkStyle.DEFAULT -> 28.dp.toPx()
            ArtworkStyle.CIRCLE -> 36.dp.toPx()
            ArtworkStyle.SHAPE -> 32.dp.toPx()
        }
    }
    val stridePx = (heroWidthPx + gapPx).coerceAtLeast(360f)

    val queueWindows by playerConnection.queueWindows.collectAsStateWithLifecycle()
    val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
    val (prevCoverUrl, nextCoverUrl) = remember(mediaId, queueWindows, shuffleModeEnabled) {
        val p = playerConnection.player
        val prevIdx = p.previousMediaItemIndex
        val nextIdx = p.nextMediaItemIndex
        val prevUrl = if (prevIdx != androidx.media3.common.C.INDEX_UNSET && prevIdx in 0 until p.mediaItemCount) {
            p.getMediaItemAt(prevIdx).mediaMetadata.artworkUri?.toString()
        } else null
        val nextUrl = if (nextIdx != androidx.media3.common.C.INDEX_UNSET && nextIdx in 0 until p.mediaItemCount) {
            p.getMediaItemAt(nextIdx).mediaMetadata.artworkUri?.toString()
        } else null
        prevUrl to nextUrl
    }

    val dragOffset = coverSwipeOffsetX.value
    val isSwipingToNext = if (layoutDirection == LayoutDirection.Rtl) dragOffset > 0f else dragOffset < 0f
    val peekCoverUrl = if (isSwipingToNext) nextCoverUrl else prevCoverUrl

    Box(modifier = modifier.fillMaxSize()) {
        if (kotlin.math.abs(dragOffset) > 2f && peekCoverUrl != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(peekCoverUrl)
                    .crossfade(false)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val offset = coverSwipeOffsetX.value
                        val sign = if (offset < 0f) 1f else -1f
                        val frac = (kotlin.math.abs(offset) / stridePx).coerceIn(0f, 1f)
                        val incomingFrac = (1f - frac).coerceIn(0f, 1f)
                        translationX = sign * stridePx + offset
                        when (artworkStyle) {
                            ArtworkStyle.FULL -> {
                                val peekScale = 0.94f + frac * 0.06f
                                scaleX = peekScale
                                scaleY = peekScale
                                alpha = 0.55f + frac * 0.45f
                            }
                            ArtworkStyle.DEFAULT -> {
                                val peekScale = 0.88f + frac * 0.12f
                                scaleX = peekScale
                                scaleY = peekScale
                                rotationZ = sign * incomingFrac * 5.5f
                                alpha = 0.60f + frac * 0.40f
                                shape = cardShape
                                clip = true
                                shadowElevation = 18.dp.toPx() * frac
                            }
                            ArtworkStyle.CIRCLE -> {
                                val peekScale = 0.84f + frac * 0.16f
                                scaleX = peekScale
                                scaleY = peekScale
                                rotationZ = sign * incomingFrac * 42f
                                alpha = 0.65f + frac * 0.35f
                                shape = cardShape
                                clip = true
                                shadowElevation = 18.dp.toPx() * frac
                            }
                            ArtworkStyle.SHAPE -> {
                                val peekScale = 0.76f + frac * 0.24f
                                scaleX = peekScale
                                scaleY = peekScale
                                rotationZ = -sign * incomingFrac * 22f
                                alpha = 0.50f + frac * 0.50f
                                shape = cardShape
                                clip = true
                            }
                        }
                    },
            )
        }

        AsyncImage(
            model = coverImageRequest,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { sz ->
                    if (sz.width > 0) heroWidthPx = sz.width.toFloat()
                }
                .graphicsLayer {
                    val offset = coverSwipeOffsetX.value
                    val frac = (kotlin.math.abs(offset) / stridePx).coerceIn(0f, 1f)
                    val signedFrac = (offset / stridePx).coerceIn(-1f, 1f)
                    translationX = offset
                    when (artworkStyle) {
                        ArtworkStyle.FULL -> {
                            val s = 1f - frac * 0.06f
                            scaleX = s
                            scaleY = s
                            alpha = 1f - frac * 0.35f
                        }
                        ArtworkStyle.DEFAULT -> {
                            val s = 1f - frac * 0.08f
                            scaleX = s
                            scaleY = s
                            rotationZ = signedFrac * 5.5f
                            alpha = 1f - frac * 0.32f
                            shape = cardShape
                            clip = true
                            shadowElevation = 18.dp.toPx() * (1f - frac * 0.4f) * shadowScale
                        }
                        ArtworkStyle.CIRCLE -> {
                            val s = 1f - frac * 0.10f
                            scaleX = s
                            scaleY = s
                            rotationZ = signedFrac * 42f
                            alpha = 1f - frac * 0.30f
                            shape = cardShape
                            clip = true
                            shadowElevation = 18.dp.toPx() * (1f - frac * 0.4f) * shadowScale
                        }
                        ArtworkStyle.SHAPE -> {
                            val s = 1f - frac * 0.18f
                            scaleX = s
                            scaleY = s
                            rotationZ = signedFrac * 24f
                            alpha = 1f - frac * 0.45f
                            shape = cardShape
                            clip = true
                        }
                    }
                }
                .let { base ->
                    if (swipeEnabled) {
                        base.pointerInput(layoutDirection, playerConnection, nextCoverUrl, prevCoverUrl, stridePx) {
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    coroutineScope.launch { coverSwipeOffsetX.stop() }
                                },
                                onDragEnd = {
                                    val threshold = (heroWidthPx * 0.22f).coerceIn(90f, 210f)
                                    val currentOffset = coverSwipeOffsetX.value
                                    val directed = if (layoutDirection == LayoutDirection.Rtl) -currentOffset else currentOffset
                                    coroutineScope.launch {
                                        if (directed < -threshold && playerConnection.player.hasNextMediaItem()) {
                                            coverSwipeOffsetX.animateTo(
                                                targetValue = if (layoutDirection == LayoutDirection.Rtl) stridePx else -stridePx,
                                                animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
                                            )
                                            playerConnection.player.seekToNext()
                                            coverSwipeOffsetX.snapTo(0f)
                                        } else if (directed > threshold && playerConnection.player.hasPreviousMediaItem()) {
                                            coverSwipeOffsetX.animateTo(
                                                targetValue = if (layoutDirection == LayoutDirection.Rtl) -stridePx else stridePx,
                                                animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
                                            )
                                            playerConnection.player.seekToPrevious()
                                            coverSwipeOffsetX.snapTo(0f)
                                        } else {
                                            coverSwipeOffsetX.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 400f),
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    coroutineScope.launch {
                                        coverSwipeOffsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 400f),
                                        )
                                    }
                                },
                                onHorizontalDrag = { _, dragAmount ->
                                    coroutineScope.launch {
                                        coverSwipeOffsetX.snapTo(
                                            (coverSwipeOffsetX.value + dragAmount).coerceIn(-stridePx, stridePx)
                                        )
                                    }
                                },
                            )
                        }
                    } else base
                },
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Queue Content
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun QueueContent(
    playerConnection: PlayerConnection,
    shuffleModeEnabled: Boolean,
    repeatMode: Int,
    nestedScrollConnection: NestedScrollConnection,
    modifier: Modifier = Modifier,
) {
    val queueWindows by playerConnection.queueWindows.collectAsStateWithLifecycle()
    val currentWindowIndex by playerConnection.currentWindowIndex.collectAsStateWithLifecycle(initialValue = -1)
    val listState = rememberLazyListState()

    LaunchedEffect(currentWindowIndex) {
        if (currentWindowIndex in queueWindows.indices) listState.animateScrollToItem(currentWindowIndex)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (shuffleModeEnabled) MaterialTheme.colorScheme.primary.copy(0.35f) else Color.White.copy(0.12f))
                    .clickable { playerConnection.player.shuffleModeEnabled = !shuffleModeEnabled }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(SongfyIcons.Shuffle, null, tint = if (shuffleModeEnabled) MaterialTheme.colorScheme.primary else Color.White, modifier = Modifier.size(22.dp))
            }

            val repeatActive = repeatMode != Player.REPEAT_MODE_OFF
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (repeatActive) MaterialTheme.colorScheme.primary.copy(0.35f) else Color.White.copy(0.12f))
                    .clickable {
                        playerConnection.player.repeatMode = when (repeatMode) {
                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                            else -> Player.REPEAT_MODE_OFF
                        }
                    }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (repeatMode == Player.REPEAT_MODE_ONE) SongfyIcons.RepeatOne else SongfyIcons.Repeat, null, tint = if (repeatActive) MaterialTheme.colorScheme.primary else Color.White, modifier = Modifier.size(22.dp))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("Continue Playing", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
        Spacer(modifier = Modifier.height(10.dp))

        if (queueWindows.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("Queue is empty", color = Color.White.copy(0.60f), fontSize = 16.sp)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .nestedScroll(nestedScrollConnection),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(queueWindows, key = { i, w -> w.uid.hashCode() + i }) { index, window ->
                    val meta = window.mediaItem.mediaMetadata
                    val isCurrent = index == currentWindowIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isCurrent) Color.White.copy(0.15f) else Color.Transparent)
                            .clickable { playerConnection.player.seekToDefaultPosition(index) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(model = meta.artworkUri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(meta.title?.toString().orEmpty(), color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.White, fontSize = 14.sp, fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(meta.artist?.toString().orEmpty(), color = Color.White.copy(0.60f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (isCurrent) Icon(SongfyIcons.Play, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Bottom Controls
// ─────────────────────────────────────────────────────────────────────────────

/**
 * instantTap — Custom pointer input modifier that guarantees immediate 1-tap responsiveness
 * for critical player actions inside draggable bottom sheets.
 *
 * Prevents parent drag gestures (like BottomSheet's detectVerticalDragGestures) from stealing
 * touches caused by natural thumb rolling during tap-down.
 */
@Composable
private fun Modifier.instantTap(
    interactionSource: MutableInteractionSource? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier {
    val currentOnClick = rememberUpdatedState(onClick)
    val currentInteractionSource = rememberUpdatedState(interactionSource)
    return this.pointerInput(enabled) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            val press = PressInteraction.Press(down.position)
            currentInteractionSource.value?.tryEmit(press)
            var movedFar = false
            val maxSlop = viewConfiguration.touchSlop * 2.5f

            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed) {
                    change?.consume()
                    currentInteractionSource.value?.tryEmit(
                        if (!movedFar) PressInteraction.Release(press) else PressInteraction.Cancel(press)
                    )
                    if (!movedFar) {
                        currentOnClick.value()
                    }
                    break
                }
                val dx = change.position.x - down.position.x
                val dy = change.position.y - down.position.y
                if (hypot(dx, dy) > maxSlop) {
                    movedFar = true
                }
                change.consume()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BottomControls(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    losslessLabel: String?,
    controlsEnabled: Boolean,
    onScrubbingChanged: (Boolean) -> Unit,
    onVolumeDraggingChanged: (Boolean) -> Unit,
    onSeek: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    mode: NowPlayingMode,
    sliderStyle: SliderStyle = SliderStyle.DEFAULT,
    squigglySlider: Boolean = false,
    playerButtonsStyle: PlayerButtonsStyle = PlayerButtonsStyle.DEFAULT,
    showTranslationLabel: Boolean = false,
    currentProvider: String? = null,
    onProviderClick: () -> Unit = {},
    onLyricsClick: () -> Unit,
    onCastClick: () -> Unit,
    onQueueClick: () -> Unit,
    compact: Boolean = false,
) {
    val context = LocalContext.current
    val prevInteraction = remember { MutableInteractionSource() }
    val playInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }
    val lyricsInteraction = remember { MutableInteractionSource() }
    val castInteraction = remember { MutableInteractionSource() }
    val queueInteraction = remember { MutableInteractionSource() }
    val playerConnection = LocalPlayerConnection.current
    val castHandler = remember(playerConnection) {
        try {
            playerConnection?.service?.castConnectionHandler
        } catch (_: Exception) {
            null
        }
    }
    val isCasting by castHandler?.isCasting?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat().coerceAtLeast(1f) }

    val audioOutput by rememberSongfyAudioOutputState()
    val isExternalOutputActive = audioOutput.kind != SongfyOutputKind.PHONE && !isCasting

    var volumeUi by remember {
        mutableFloatStateOf((audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol).coerceIn(0f, 1f))
    }

    DisposableEffect(context, audioManager, maxVol) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                val current = (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol).coerceIn(0f, 1f)
                volumeUi = current
            }
        }
        val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
        } catch (_: Exception) {}
        onDispose {
            try { context.unregisterReceiver(receiver) } catch (_: Exception) {}
        }
    }

    LaunchedEffect(audioManager, maxVol) {
        while (true) {
            delay(350)
            val current = (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol).coerceIn(0f, 1f)
            if (kotlin.math.abs(current - volumeUi) > 0.02f) volumeUi = current
        }
    }

    var dragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(0f) }
    var pendingSeekPos by remember { mutableStateOf<Float?>(null) }

    // Clear pending seek hold once ExoPlayer catches up (or after a short safety timeout)
    LaunchedEffect(positionMs, pendingSeekPos) {
        val target = pendingSeekPos ?: return@LaunchedEffect
        if (kotlin.math.abs(positionMs.toFloat() - target) < 1200f) {
            pendingSeekPos = null
        }
    }
    LaunchedEffect(pendingSeekPos) {
        if (pendingSeekPos != null) {
            delay(750)
            pendingSeekPos = null
        }
    }

    val maxRange = durationMs.coerceAtLeast(1L).toFloat()
    val sliderRange = 0f..maxRange
    val smoothPosition by animateFloatAsState(
        targetValue = positionMs.toFloat().coerceIn(sliderRange),
        animationSpec = tween(durationMillis = 120, easing = LinearEasing),
        label = "smoothSeekPos",
    )
    val currentSliderVal = when {
        dragging -> dragPosition
        pendingSeekPos != null -> pendingSeekPos!!
        else -> smoothPosition
    }.coerceIn(sliderRange)

    val onSliderChange: (Float) -> Unit = {
        dragging = true
        pendingSeekPos = null
        onScrubbingChanged(true)
        dragPosition = it
    }
    val onSliderFinish: () -> Unit = {
        val target = dragPosition.coerceIn(sliderRange)
        dragging = false
        pendingSeekPos = target
        onScrubbingChanged(false)
        onSeek(target.toLong())
    }

    val sliderState = remember(sliderRange) { SliderState(value = currentSliderVal, trackRange = sliderRange) }
    sliderState.value = currentSliderVal

    var volumeDragging by remember { mutableStateOf(false) }
    var volumeDragPosition by remember { mutableFloatStateOf(0f) }
    val currentVolumeVal = if (volumeDragging) volumeDragPosition else volumeUi * maxVol
    val volumeRange = 0f..maxVol
    val volumeSliderState = remember(maxVol) { SliderState(value = currentVolumeVal, trackRange = volumeRange) }
    volumeSliderState.value = currentVolumeVal.coerceIn(volumeRange)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 14.dp else 24.dp)
            .then(
                if (compact) Modifier else Modifier.windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Bottom)),
            ),
    ) {
        // "Diterjemahkan ke Indonesia" (or lyrics provider label in Lyrics mode) — underlined & clickable to pick lyrics provider
        val showProviderHint = showTranslationLabel || mode == NowPlayingMode.LYRICS
        androidx.compose.animation.AnimatedVisibility(
            visible = showProviderHint,
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(300)),
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(200)),
        ) {
            val labelText = if (showTranslationLabel) {
                val base = androidx.compose.ui.res.stringResource(R.string.lyrics_translated_to_id)
                if (currentProvider != null) "$base · ${lyricsProviderDisplayName(currentProvider)}" else base
            } else {
                "Penyedia lirik: ${currentProvider?.let(::lyricsProviderDisplayName) ?: "Otomatis"}"
            }
            Text(
                text = labelText,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = if (compact) 10.sp else 11.sp,
                fontWeight = FontWeight.Medium,
                textDecoration = TextDecoration.Underline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(bottom = if (compact) 2.dp else 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = controlsEnabled, onClick = onProviderClick)
                    .padding(vertical = 2.dp, horizontal = 2.dp),
            )
        }

        val sliderColors = SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = Color.White,
            inactiveTrackColor = Color.White.copy(alpha = 0.25f),
        )
        val minSliderComponentSize = if (compact) 28.dp else 48.dp
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides minSliderComponentSize) {
            when (sliderStyle) {
                SliderStyle.DEFAULT -> {
                    Slider(
                        value = currentSliderVal,
                        valueRange = sliderRange,
                        enabled = controlsEnabled,
                        onValueChange = onSliderChange,
                        onValueChangeFinished = onSliderFinish,
                        colors = sliderColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SliderStyle.WAVY -> {
                    if (squigglySlider) {
                        SquigglySlider(
                            value = currentSliderVal,
                            valueRange = sliderRange,
                            enabled = controlsEnabled,
                            onValueChange = onSliderChange,
                            onValueChangeFinished = onSliderFinish,
                            colors = sliderColors,
                            isPlaying = isPlaying,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        WavySlider(
                            value = currentSliderVal,
                            valueRange = sliderRange,
                            enabled = controlsEnabled,
                            onValueChange = onSliderChange,
                            onValueChangeFinished = onSliderFinish,
                            colors = sliderColors,
                            isPlaying = isPlaying,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                SliderStyle.SLIM -> {
                    Slider(
                        state = sliderState,
                        enabled = controlsEnabled,
                        onValueChange = onSliderChange,
                        onValueChangeFinished = onSliderFinish,
                        thumb = { Spacer(modifier = Modifier.size(0.dp)) },
                        track = { state ->
                            PlayerSliderTrack(
                                sliderState = state,
                                trackHeight = 5.dp,
                                colors = sliderColors,
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SliderStyle.CAPSULE,
                SliderStyle.LINE,
                SliderStyle.WAVEFORM,
                SliderStyle.NEW_BAR -> {
                    SongfyStyledSlider(
                        style = sliderStyle,
                        value = currentSliderVal,
                        valueRange = sliderRange,
                        enabled = controlsEnabled,
                        onValueChange = onSliderChange,
                        onValueChangeFinished = onSliderFinish,
                        colors = sliderColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = if (compact) 0.dp else 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val displayPos = when {
                dragging -> dragPosition.toLong()
                pendingSeekPos != null -> pendingSeekPos!!.toLong()
                else -> positionMs
            }
            Text(formatTime(displayPos), color = Color.White.copy(0.80f), fontSize = if (compact) 11.sp else 12.sp, fontWeight = FontWeight.Medium)
            if (losslessLabel != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.graphic_eq),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.size(if (compact) 9.dp else 10.dp),
                    )
                    Text(
                        text = losslessLabel,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = if (compact) 9.sp else 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp,
                        maxLines = 1,
                    )
                }
            }
            Text("-" + formatTime((durationMs - displayPos).coerceAtLeast(0L)), color = Color.White.copy(0.80f), fontSize = if (compact) 11.sp else 12.sp, fontWeight = FontWeight.Medium)
        }

        Spacer(modifier = Modifier.height(if (compact) 2.dp else 4.dp))

        // Playback controls (Apple Music iOS bold solid icons, no circle background, as in screenshot)
        val controlTint = when (playerButtonsStyle) {
            PlayerButtonsStyle.DEFAULT -> Color.White
            PlayerButtonsStyle.PRIMARY -> MaterialTheme.colorScheme.primary
            PlayerButtonsStyle.TERTIARY -> MaterialTheme.colorScheme.tertiary
        }
        val skipBoxSize = if (compact) 46.dp else 64.dp
        val skipIconSize = if (compact) 28.dp else 38.dp
        val playBoxSize = if (compact) 54.dp else 76.dp
        val playIconSize = if (compact) 38.dp else 52.dp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = if (compact) 2.dp else 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Previous Button (◀◀ double arrows)
            Box(
                modifier = Modifier
                    .size(skipBoxSize)
                    .applePressScale(prevInteraction, pressedScale = 0.82f)
                    .clickable(
                        enabled = controlsEnabled,
                        interactionSource = prevInteraction,
                        indication = ripple(bounded = false, radius = skipBoxSize / 2),
                        onClick = onPrev,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_apple_backward),
                    contentDescription = "Previous",
                    tint = controlTint,
                    modifier = Modifier.size(skipIconSize),
                )
            }

            // Play / Pause Button (▶ / ❚❚ large solid white icon with Apple spring morph)
            Box(
                modifier = Modifier
                    .size(playBoxSize)
                    .applePressScale(playInteraction, pressedScale = 0.84f)
                    .clickable(
                        enabled = controlsEnabled,
                        interactionSource = playInteraction,
                        indication = ripple(bounded = false, radius = playBoxSize / 2),
                        onClick = onPlayPause,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = isPlaying,
                    transitionSpec = {
                        (scaleIn(spring(dampingRatio = 0.78f, stiffness = 500f), initialScale = 0.76f) + fadeIn(tween(110))) togetherWith
                            (scaleOut(tween(90), targetScale = 0.76f) + fadeOut(tween(90)))
                    },
                    label = "applePlayPauseMorph",
                ) { playing ->
                    Icon(
                        painter = painterResource(if (playing) R.drawable.ic_apple_pause else R.drawable.ic_apple_play),
                        contentDescription = if (playing) "Pause" else "Play",
                        tint = controlTint,
                        modifier = Modifier.size(playIconSize),
                    )
                }
            }

            // Next Button (▶▶ double arrows)
            Box(
                modifier = Modifier
                    .size(skipBoxSize)
                    .applePressScale(nextInteraction, pressedScale = 0.82f)
                    .clickable(
                        enabled = controlsEnabled,
                        interactionSource = nextInteraction,
                        indication = ripple(bounded = false, radius = skipBoxSize / 2),
                        onClick = onNext,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_apple_forward),
                    contentDescription = "Next",
                    tint = controlTint,
                    modifier = Modifier.size(skipIconSize),
                )
            }
        }

        if (!compact) {
            Spacer(modifier = Modifier.height(4.dp))
        }

        // System volume slider
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = SongfyIcons.SpeakerLow, contentDescription = null, tint = Color.White.copy(0.65f), modifier = Modifier.size(if (compact) 16.dp else 18.dp))
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides minSliderComponentSize) {
                Slider(
                    state = volumeSliderState,
                    enabled = controlsEnabled,
                    onValueChange = { newVal ->
                        volumeDragging = true
                        onVolumeDraggingChanged(true)
                        volumeDragPosition = newVal
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVal.roundToInt().coerceIn(0, maxVol.toInt()), 0)
                    },
                    onValueChangeFinished = {
                        volumeDragging = false
                        onVolumeDraggingChanged(false)
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volumeDragPosition.roundToInt().coerceIn(0, maxVol.toInt()), 0)
                    },
                    thumb = { Spacer(modifier = Modifier.size(0.dp)) },
                    track = { state ->
                        PlayerSliderTrack(
                            sliderState = state,
                            trackHeight = 5.dp,
                            colors = SliderDefaults.colors(
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                            ),
                        )
                    },
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                )
            }
            Icon(imageVector = SongfyIcons.SpeakerHigh, contentDescription = null, tint = Color.White.copy(0.65f), modifier = Modifier.size(if (compact) 16.dp else 18.dp))
        }

        Spacer(modifier = Modifier.height(if (compact) 2.dp else 6.dp))

        // Mode switch bar: Lyrics | Audio Output (AirPods / Buds / Speaker / Cast) | Queue ("Continue Music")
        val modeRowHeight = if (compact) 44.dp else 60.dp
        val modeCircleSize = if (compact) 42.dp else 56.dp
        val modeGlyphSize = if (compact) 22.dp else SongfyIconStyle.PlayerGlyphSize
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = if (compact) 2.dp else 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 1. Lyrics Toggle
            Box(
                modifier = Modifier.weight(1f).height(modeRowHeight),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(modeCircleSize)
                        .applePressScale(lyricsInteraction, pressedScale = 0.88f)
                        .clip(CircleShape)
                        .background(
                            if (mode == NowPlayingMode.LYRICS) Color.White.copy(alpha = 0.22f)
                            else Color.Transparent,
                        )
                        .let {
                            if (mode == NowPlayingMode.LYRICS) it.border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            else it
                        }
                        .instantTap(
                            enabled = controlsEnabled,
                            interactionSource = lyricsInteraction,
                            onClick = onLyricsClick,
                        )
                        .indication(lyricsInteraction, ripple(bounded = true, radius = modeCircleSize / 2)),
                    contentAlignment = Alignment.Center,
                ) {
                    SongfyPlayerGlyph(
                        icon = SongfyIcons.LyricsQuote,
                        contentDescription = "Lyrics",
                        tint = if (mode == NowPlayingMode.LYRICS) Color.White else SongfyIconStyle.PlayerGlyphTint,
                        size = modeGlyphSize,
                    )
                }
            }

            // 2. Audio Output Glyph
            val outputKind = if (isCasting) SongfyOutputKind.OTHER else audioOutput.kind
            Box(
                modifier = Modifier.weight(1f).height(modeRowHeight),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(modeCircleSize)
                        .applePressScale(castInteraction, pressedScale = 0.88f)
                        .clip(CircleShape)
                        .background(
                            if (isCasting || isExternalOutputActive) Color.White.copy(alpha = 0.16f)
                            else Color.Transparent,
                        )
                        .instantTap(
                            enabled = controlsEnabled,
                            interactionSource = castInteraction,
                            onClick = onCastClick,
                        )
                        .indication(castInteraction, ripple(bounded = true, radius = modeCircleSize / 2)),
                    contentAlignment = Alignment.Center,
                ) {
                    SongfyPlayerGlyph(
                        icon = SongfyIcons.outputGlyph(outputKind),
                        contentDescription = "Audio Output",
                        tint = SongfyIconStyle.PlayerGlyphTint,
                        size = modeGlyphSize,
                    )
                }
            }

            // 3. Queue Toggle ("Continue Music")
            Box(
                modifier = Modifier.weight(1f).height(modeRowHeight),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(modeCircleSize)
                        .applePressScale(queueInteraction, pressedScale = 0.88f)
                        .clip(CircleShape)
                        .background(
                            if (mode == NowPlayingMode.QUEUE) Color.White.copy(alpha = 0.22f)
                            else Color.Transparent,
                        )
                        .let {
                            if (mode == NowPlayingMode.QUEUE) it.border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            else it
                        }
                        .instantTap(
                            enabled = controlsEnabled,
                            interactionSource = queueInteraction,
                            onClick = onQueueClick,
                        )
                        .indication(queueInteraction, ripple(bounded = true, radius = modeCircleSize / 2)),
                    contentAlignment = Alignment.Center,
                ) {
                    SongfyPlayerGlyph(
                        icon = SongfyIcons.Queue,
                        contentDescription = "Continue Playing",
                        tint = if (mode == NowPlayingMode.QUEUE) Color.White else SongfyIconStyle.PlayerGlyphTint,
                        size = modeGlyphSize,
                    )
                }
            }
        }

        if (!compact) {
            Spacer(modifier = Modifier.height(2.dp))
        }

        val currentDeviceName = when {
            isCasting -> "Google Cast"
            isExternalOutputActive -> audioOutput.deviceName
            else -> null
        }
        val displayDeviceText = currentDeviceName ?: stringResource(R.string.this_phone)

        val deviceInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = if (compact) 2.dp else 6.dp)
                .height(if (compact) 20.dp else 32.dp)
                .instantTap(enabled = controlsEnabled, interactionSource = deviceInteraction, onClick = onCastClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = displayDeviceText,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = if (compact) 10.sp else 11.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

private fun lyricsProviderDisplayName(name: String): String = when (name) {
    "LrcLib" -> "LRCLIB"
    "Paxsenix" -> "PaxSenix"
    "LyricsPlus" -> "LyricsPlus / BiniLyrics"
    "YouTubeSubtitle" -> "YouTube Subtitle"
    else -> name
}

@Composable
private fun LyricsProviderPickerOverlay(
    visible: Boolean,
    currentProvider: String?,
    preferredProvider: String?,
    switchingProviderName: String?,
    onSelectProvider: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)),
        exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.58f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .systemBarsPadding()
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = visible,
                enter = scaleIn(
                    initialScale = 0.90f,
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = 0.82f,
                        stiffness = 420f,
                    ),
                ) + androidx.compose.animation.slideInVertically(
                    initialOffsetY = { it / 10 },
                    animationSpec = androidx.compose.animation.core.tween(220),
                ) + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)),
                exit = scaleOut(targetScale = 0.94f) +
                    androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
                        .widthIn(max = 440.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xF016161C))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                ) {
                    Text(
                        text = "Penyedia Lirik",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pilih penyedia utama. Jika gagal atau kosong, otomatis beralih ke penyedia lain.",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val providers = remember { LyricsProviderRegistry.getDefaultProviderOrder() }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        providers.forEach { providerName ->
                            val isActive = currentProvider.equals(providerName, ignoreCase = true)
                            val isPreferred = preferredProvider.equals(providerName, ignoreCase = true)
                            val isLoading = switchingProviderName == providerName
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            isActive -> Color.White.copy(alpha = 0.16f)
                                            isPreferred -> Color.White.copy(alpha = 0.08f)
                                            else -> Color.White.copy(alpha = 0.04f)
                                        },
                                    )
                                    .clickable(enabled = switchingProviderName == null) {
                                        onSelectProvider(providerName)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = lyricsProviderDisplayName(providerName),
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = if (isActive || isPreferred) FontWeight.SemiBold else FontWeight.Normal,
                                )
                                when {
                                    isLoading -> {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    isActive -> {
                                        Text(
                                            text = "Aktif",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    isPreferred -> {
                                        Text(
                                            text = "Utama",
                                            color = Color.White.copy(alpha = 0.65f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
