/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * SyncedLyricsView.kt — Lirik per kata ala Apple Music.
 * - Draw-phase word sweep highlight (zero recomposition on playback ticks)
 * - Frame-clock subscribed draw phase for buttery 60/120 FPS continuous sweep
 * - Distance blur & dimming
 * - Smooth spring scroll to keep active line centered
 * - Interlude dots
 * - Tap to seek
 * - On-demand translation support (Google Translate, no API key)
 */

package com.metrolist.music.ui.component

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import com.metrolist.music.ui.utils.fadingEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import com.songfy.ui.songfyLiquidGlass
import com.metrolist.music.constants.LyricsClickKey
import com.metrolist.music.constants.LyricsLineSpacingKey
import com.metrolist.music.constants.LyricsScrollKey
import com.metrolist.music.constants.LyricsTextPositionKey
import com.metrolist.music.constants.LyricsTextSizeKey
import com.metrolist.music.ui.screens.settings.LyricsPosition
import com.metrolist.music.utils.rememberEnumPreference
import com.metrolist.music.utils.rememberPreference
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.music.R
import com.metrolist.music.lyrics.SyncLine
import com.metrolist.music.lyrics.SyncWord
import com.songfy.ui.icons.SongfyIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

// Drag distance (px) in one direction before the controls react, so tiny jitters never flicker them.
private const val DIRECTION_TRIGGER_PX = 36f

@Composable
fun SyncedLyricsView(
    lines: List<SyncLine>,
    positionProvider: () -> Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    isLoading: Boolean = false,
    enableBlur: Boolean = !com.songfy.ui.rememberIsLowTierDevice(),
    // Translation params (all optional for backward compat)
    translations: List<String>? = null,
    showTranslation: Boolean = false,
    isTranslating: Boolean = false,
    onTranslateClick: (() -> Unit)? = null,
    bottomContentPadding: Dp = 160.dp,
    onUserInteraction: (() -> Unit)? = null,
    onScrollUp: (() -> Unit)? = null,
    onScrollDown: (() -> Unit)? = null,
    showFloatingActions: Boolean = true,
    isSelectionMode: Boolean = false,
    selectedIndices: Set<Int> = emptySet(),
    onToggleLineSelection: (Int) -> Unit = {},
) {
    if (isLoading) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                color = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.size(36.dp),
                strokeWidth = 3.dp,
            )
        }
        return
    }

    if (lines.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.lyrics_not_found),
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 16.sp,
            )
        }
        return
    }

    val lyricsPosition by rememberEnumPreference(LyricsTextPositionKey, LyricsPosition.LEFT)
    val lyricsClick by rememberPreference(LyricsClickKey, defaultValue = true)
    val lyricsScroll by rememberPreference(LyricsScrollKey, defaultValue = true)
    val lyricsTextSize by rememberPreference(LyricsTextSizeKey, defaultValue = 24f)
    val lyricsLineSpacing by rememberPreference(LyricsLineSpacingKey, defaultValue = 1.2f)

    val currentIsPlaying = rememberUpdatedState(isPlaying)
    val currentPositionProvider = rememberUpdatedState(positionProvider)

    // VSYNC clock + sub-frame position interpolator (matches horizontal ExperimentalLyrics smoothness):
    // advances smoothly every 60/120Hz frame instead of snapping on coarse Media3 position ticks,
    // and is read ONLY in Canvas draw phase so scrolling/playback triggers zero recomposition.
    val initialActiveIndex = remember(lines) {
        findActiveLyricIndex(lines, positionProvider() + LYRIC_SWITCH_LEAD_MS)
    }
    var smoothPosMs by remember(lines) { mutableLongStateOf(positionProvider()) }
    var activeIndex by remember(lines) { mutableIntStateOf(initialActiveIndex) }
    LaunchedEffect(lines) {
        var lastRawPos = currentPositionProvider.value()
        var lastWallMs = System.currentTimeMillis()
        while (isActive) {
            withFrameNanos {
                val raw = currentPositionProvider.value()
                val now = System.currentTimeMillis()
                if (raw != lastRawPos) {
                    lastRawPos = raw
                    lastWallMs = now
                }
                val interpolated = if (currentIsPlaying.value) {
                    lastRawPos + (now - lastWallMs).coerceIn(0L, 450L)
                } else {
                    lastRawPos
                }
                smoothPosMs = interpolated
                val idx = findActiveLyricIndex(lines, interpolated + LYRIC_SWITCH_LEAD_MS)
                if (idx != activeIndex) activeIndex = idx
            }
        }
    }
    val smoothPositionProvider: () -> Long = remember(lines) { { smoothPosMs } }

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialActiveIndex.coerceAtLeast(0),
    )
    var hasCompletedInitialSnap by remember(lines) { mutableStateOf(initialActiveIndex < 0) }
    val lyricItemInteraction = remember { MutableInteractionSource() }
    val currentOnUserInteraction = rememberUpdatedState(onUserInteraction)
    val currentOnScrollUp = rememberUpdatedState(onScrollUp)
    val currentOnScrollDown = rememberUpdatedState(onScrollDown)
    var isAutoFollowing by remember(lines) { mutableStateOf(true) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    var userTouching by remember { mutableStateOf(false) }
    var isResyncTransition by remember { mutableStateOf(false) }
    var resyncNonce by remember(lines) { mutableIntStateOf(0) }
    val resyncScope = rememberCoroutineScope()
    val resyncIconRotation = remember { Animatable(0f) }

    val nestedScrollConnection = remember(listState) {
        object : NestedScrollConnection {
            // Accumulates drag distance per direction so tiny jitters never flicker the controls.
            private var directionAcc = 0f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && abs(available.y) > 0.5f) {
                    isAutoFollowing = false
                    val dy = available.y
                    if (dy * directionAcc < 0f) directionAcc = 0f
                    directionAcc += dy
                    // dy < 0: finger moves up, list scrolls toward later lyrics (scroll down).
                    // dy > 0: finger moves down, list scrolls toward earlier lyrics (scroll up).
                    if (directionAcc <= -DIRECTION_TRIGGER_PX) {
                        directionAcc = 0f
                        currentOnScrollDown.value?.invoke()
                    } else if (directionAcc >= DIRECTION_TRIGGER_PX) {
                        directionAcc = 0f
                        currentOnScrollUp.value?.invoke()
                    }
                }
                return Offset.Zero
            }
        }
    }

    // Pause auto-follow only on genuine user drag/fling, never on interrupted programmatic scrolls.
    LaunchedEffect(listState) {
        var wasUserScrolling = false
        snapshotFlow { listState.isScrollInProgress to userTouching }
            .distinctUntilChanged()
            .collect { (scrolling, touching) ->
                if (scrolling && touching) {
                    isAutoFollowing = false
                    wasUserScrolling = true
                } else if (!scrolling && wasUserScrolling) {
                    wasUserScrolling = false
                    currentOnUserInteraction.value?.invoke()
                }
            }
    }

    LaunchedEffect(lines, isAutoFollowing, listState.isScrollInProgress, userTouching, isSelectionMode, lyricsScroll) {
        if (lyricsScroll && !isSelectionMode && !isAutoFollowing && !listState.isScrollInProgress && !userTouching) {
            delay(5000L)
            isResyncTransition = true
            isAutoFollowing = true
            resyncNonce++
        }
    }

    // Instant initial snap on open so lyrics open directly centered on the currently playing line (never scrolling from line 0).
    LaunchedEffect(lines) {
        if (hasCompletedInitialSnap) return@LaunchedEffect
        val targetIdx = activeIndex
        if (targetIdx !in lines.indices) {
            hasCompletedInitialSnap = true
            return@LaunchedEffect
        }
        snapshotFlow { listState.layoutInfo.viewportSize.height }.first { it > 0 }
        isProgrammaticScroll = true
        try {
            val viewport = listState.layoutInfo
            val vpSpan = (viewport.viewportEndOffset - viewport.viewportStartOffset).toFloat()
            val visibleItems = viewport.visibleItemsInfo
            val avgItemHeight = if (visibleItems.isNotEmpty()) {
                visibleItems.sumOf { it.size } / visibleItems.size
            } else {
                120
            }
            val centeredOffset = -(vpSpan * 0.42f - avgItemHeight * 0.5f).roundToInt()
            listState.scrollToItem(index = targetIdx, scrollOffset = centeredOffset)
            // Fine-tune exact item center immediately in the same layout cycle
            withFrameNanos { }
            val settled = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIdx }
            if (settled != null) {
                val settledViewport = listState.layoutInfo
                val settledSpan = (settledViewport.viewportEndOffset - settledViewport.viewportStartOffset).toFloat()
                val targetOffset = settledViewport.viewportStartOffset + settledSpan * 0.42f - settled.size * 0.5f
                val residual = settled.offset - targetOffset
                if (abs(residual) > 2f) {
                    listState.scrollBy(residual)
                }
            }
        } finally {
            isProgrammaticScroll = false
            hasCompletedInitialSnap = true
        }
    }

    // Keep active line locked in place immediately when translations appear/toggle without an upward offset jump.
    LaunchedEffect(showTranslation, translations) {
        if (!hasCompletedInitialSnap || isSelectionMode || !lyricsScroll || !isAutoFollowing || userTouching) return@LaunchedEffect
        val targetIdx = activeIndex
        if (targetIdx !in lines.indices) return@LaunchedEffect
        withFrameNanos { }
        val activeItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIdx } ?: return@LaunchedEffect
        val viewport = listState.layoutInfo
        val vpSpan = (viewport.viewportEndOffset - viewport.viewportStartOffset).toFloat()
        val targetOffset = viewport.viewportStartOffset + vpSpan * 0.42f - activeItem.size * 0.5f
        val delta = activeItem.offset - targetOffset
        if (abs(delta) > 2f) {
            isProgrammaticScroll = true
            try {
                listState.scrollBy(delta)
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    // Smoothly center active lyric line on subsequent line changes and when auto-follow resumes.
    LaunchedEffect(lines, activeIndex, isAutoFollowing, lyricsScroll, isSelectionMode, hasCompletedInitialSnap, resyncNonce, userTouching) {
        if (!hasCompletedInitialSnap || isSelectionMode || !lyricsScroll || !isAutoFollowing || activeIndex !in lines.indices) return@LaunchedEffect
        if (userTouching && !isResyncTransition) return@LaunchedEffect
        isProgrammaticScroll = true
        val resyncEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
        try {
            val activeItem = listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == activeIndex }
            if (activeItem != null) {
                val viewport = listState.layoutInfo
                val vpSpan = (viewport.viewportEndOffset - viewport.viewportStartOffset).toFloat()
                val targetOffset = viewport.viewportStartOffset + vpSpan * 0.42f - activeItem.size * 0.5f
                val distance = activeItem.offset - targetOffset
                if (abs(distance) > 2f) {
                    val duration = if (isResyncTransition) {
                        (380 + (abs(distance) * 0.18f).roundToInt()).coerceIn(380, 620)
                    } else {
                        lyricScrollLead(lines, activeIndex)
                    }
                    listState.animateScrollBy(
                        value = distance,
                        animationSpec = tween(
                            durationMillis = duration,
                            easing = if (isResyncTransition) resyncEasing else LyricEasing,
                        ),
                    )
                }
            } else {
                val viewport = listState.layoutInfo
                val vpHeight = viewport.viewportSize.height
                val visibleItems = viewport.visibleItemsInfo
                val avgItemHeight = if (visibleItems.isNotEmpty()) {
                    visibleItems.sumOf { it.size } / visibleItems.size
                } else {
                    120
                }
                // Pre-center scrollOffset using measured average item height so off-screen resync lands in one fluid glide.
                val centeredOffset = if (vpHeight > 0) {
                    -(vpHeight * 0.42f - avgItemHeight * 0.5f).roundToInt()
                } else {
                    -160
                }
                listState.animateScrollToItem(
                    index = activeIndex,
                    scrollOffset = centeredOffset,
                )
                val settled = listState.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.index == activeIndex }
                if (settled != null) {
                    val vpSpan = (viewport.viewportEndOffset - viewport.viewportStartOffset).toFloat()
                    val targetOffset = viewport.viewportStartOffset + vpSpan * 0.42f - settled.size * 0.5f
                    val residual = settled.offset - targetOffset
                    if (abs(residual) > 8f) {
                        listState.animateScrollBy(
                            value = residual,
                            animationSpec = tween(durationMillis = 220, easing = resyncEasing),
                        )
                    }
                }
            }
        } finally {
            isProgrammaticScroll = false
            isResyncTransition = false
        }
    }

    // Keep the active lyric centered in real time as the controls deck slides open/closed.
    LaunchedEffect(lines) {
        var previousHeight = 0
        snapshotFlow { listState.layoutInfo.viewportSize.height }
            .distinctUntilChanged()
            .collect { height ->
                if (
                    previousHeight > 0 &&
                    height != previousHeight &&
                    isAutoFollowing &&
                    activeIndex in lines.indices &&
                    !listState.isScrollInProgress &&
                    !userTouching &&
                    !isProgrammaticScroll
                ) {
                    val activeItem = listState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.index == activeIndex }
                    if (activeItem != null) {
                        val viewport = listState.layoutInfo
                        val vpSpan = (viewport.viewportEndOffset - viewport.viewportStartOffset).toFloat()
                        val targetOffset = viewport.viewportStartOffset + vpSpan * 0.42f - activeItem.size * 0.5f
                        val delta = activeItem.offset - targetOffset
                        if (abs(delta) > 1f) {
                            isProgrammaticScroll = true
                            try {
                                listState.scrollBy(delta)
                            } finally {
                                isProgrammaticScroll = false
                            }
                        }
                    }
                }
                previousHeight = height
            }
    }

    BoxWithConstraints(
        modifier = modifier
            .nestedScroll(nestedScrollConnection)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
                    userTouching = true
                    currentOnUserInteraction.value?.invoke()
                    try {
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.none { it.pressed }) {
                                currentOnUserInteraction.value?.invoke()
                                break
                            }
                        } while (true)
                    } finally {
                        userTouching = false
                    }
                }
            },
    ) {
        val reducedMotion = rememberReducedMotion()
        val isLowTierDevice = com.songfy.ui.rememberIsLowTierDevice()
        val isBrowsingLyrics = userTouching || !isAutoFollowing
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 36.dp, bottom = bottomContentPadding, start = 20.dp, end = 20.dp),
            verticalArrangement = Arrangement.spacedBy((20f * lyricsLineSpacing).dp),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (hasCompletedInitialSnap || activeIndex < 0) 1f else 0f
                }
                .fadingEdge(top = 36.dp, bottom = 56.dp),
        ) {
            itemsIndexed(
                items = lines,
                key = { i, line -> "${line.startMs}_$i" },
            ) { index, line ->
                val isUnsynced = lines.isNotEmpty() && lines.all { it.startMs < 0L }
                val distance = if (activeIndex >= 0) abs(index - activeIndex) else 2
                val isCurrent = index == activeIndex
                val isConcurrentBgActive by remember(line.isBackground, line.startMs, line.endMs, isCurrent) {
                    derivedStateOf {
                        !isCurrent && line.isBackground && line.startMs >= 0L &&
                            smoothPosMs in line.startMs..line.endMs
                    }
                }
                val isLineActivelySinging = isCurrent || isConcurrentBgActive

                // Interlude gap check (derivedStateOf avoids per-frame recomposition while idle)
                val nextLine = lines.getOrNull(index + 1)
                val showInterludeAfter = nextLine != null && (nextLine.startMs - line.endMs) >= 4500L
                val isInterludeActive by remember(isCurrent, showInterludeAfter, line.endMs) {
                    derivedStateOf { isCurrent && showInterludeAfter && smoothPosMs >= line.endMs }
                }

                val targetAlpha = when {
                    isUnsynced -> 0.90f
                    isCurrent -> 1.0f
                    isConcurrentBgActive -> 0.85f
                    isBrowsingLyrics -> 0.72f
                    distance == 1 -> 0.45f
                    distance == 2 -> 0.28f
                    else -> 0.16f
                }
                val animAlpha by animateFloatAsState(
                    targetValue = targetAlpha,
                    animationSpec = if (reducedMotion) {
                        tween(160)
                    } else {
                        spring(dampingRatio = 1f, stiffness = 320f)
                    },
                    label = "lyricsLineAlpha",
                )

                // Animated scale anchored to alignment edge so text never wobbles sideways
                val targetScale = when {
                    isUnsynced || reducedMotion -> 1.0f
                    isCurrent -> 1.0f
                    isBrowsingLyrics -> 0.97f
                    distance == 1 -> 0.95f
                    else -> 0.92f
                }
                val animScale by animateFloatAsState(
                    targetValue = targetScale,
                    animationSpec = if (reducedMotion) {
                        tween(120)
                    } else {
                        spring(dampingRatio = 0.92f, stiffness = 360f)
                    },
                    label = "lyricsLineScale",
                )

                // Distance-based blur (unblurs smoothly while user scrolls manually)
                val targetBlurRadius: Dp = if (!isUnsynced && !isBrowsingLyrics && enableBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    when {
                        isLineActivelySinging -> 0.dp
                        distance == 1 -> 1.2.dp
                        distance == 2 -> 2.5.dp
                        else -> 4.5.dp
                    }
                } else 0.dp
                val blurRadius by animateDpAsState(
                    targetValue = targetBlurRadius,
                    animationSpec = if (reducedMotion) {
                        tween(140)
                    } else {
                        tween(durationMillis = if (isBrowsingLyrics) 220 else LYRIC_SETTLE_MS, easing = LyricEasing)
                    },
                    label = "lyricsLineBlur",
                )

                val columnAlignment = when (lyricsPosition) {
                    LyricsPosition.LEFT -> Alignment.Start
                    LyricsPosition.CENTER -> Alignment.CenterHorizontally
                    LyricsPosition.RIGHT -> Alignment.End
                }
                val textAlignment = when (lyricsPosition) {
                    LyricsPosition.LEFT -> TextAlign.Start
                    LyricsPosition.CENTER -> TextAlign.Center
                    LyricsPosition.RIGHT -> TextAlign.End
                }
                val scalePivot = when (lyricsPosition) {
                    LyricsPosition.LEFT -> TransformOrigin(0f, 0.5f)
                    LyricsPosition.CENTER -> TransformOrigin(0.5f, 0.5f)
                    LyricsPosition.RIGHT -> TransformOrigin(1f, 0.5f)
                }

                val effectiveWords = remember(line.text, line.words, line.startMs, line.endMs) {
                    buildEffectiveKaraokeWords(line)
                }
                val useKaraokeCanvas = isLineActivelySinging && !isSelectionMode && effectiveWords.isNotEmpty()

                val isLineSelected = index in selectedIndices
                // Keep active karaoke canvas at 1.0f alpha so swept words are immediately 100% pure white;
                // unsung dim base inside SyncedKaraokeLine handles the gentle transition from 0.45f.
                val effectiveAlpha = when {
                    isSelectionMode -> if (isLineSelected) 1.0f else 0.65f
                    useKaraokeCanvas -> if (line.isBackground && !isCurrent) 0.85f else 1.0f
                    else -> animAlpha
                }
                val effectiveScale = if (isSelectionMode) 1.0f else animScale
                val effectiveBlur = if (isSelectionMode || isLowTierDevice) 0.dp else blurRadius

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = effectiveAlpha
                            scaleX = effectiveScale
                            scaleY = effectiveScale
                            transformOrigin = scalePivot
                        }
                        .let {
                            if (effectiveBlur > 0.dp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                it.blur(effectiveBlur)
                            } else it
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .let { base ->
                            if (isSelectionMode) {
                                base
                                    .background(
                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                            colors = if (isLineSelected) {
                                                listOf(
                                                    Color.White.copy(alpha = 0.16f),
                                                    Color.White.copy(alpha = 0.08f),
                                                )
                                            } else {
                                                listOf(
                                                    Color.Black.copy(alpha = 0.24f),
                                                    Color.Black.copy(alpha = 0.14f),
                                                )
                                            },
                                        ),
                                    )
                                    .border(
                                        width = if (isLineSelected) 1.dp else 0.5.dp,
                                        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                                            colors = if (isLineSelected) {
                                                listOf(
                                                    Color.White.copy(alpha = 0.45f),
                                                    Color.White.copy(alpha = 0.12f),
                                                )
                                            } else {
                                                listOf(
                                                    Color.White.copy(alpha = 0.14f),
                                                    Color.White.copy(alpha = 0.04f),
                                                )
                                            },
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            } else base
                        }
                        .clickable(
                            enabled = isSelectionMode || (lyricsClick && line.startMs >= 0),
                            interactionSource = lyricItemInteraction,
                            indication = null,
                        ) {
                            if (isSelectionMode) {
                                onToggleLineSelection(index)
                            } else {
                                isAutoFollowing = true
                                onSeek(line.startMs)
                            }
                        },
                    horizontalAlignment = columnAlignment,
                ) {
                    val baseSize = if (line.isBackground) (lyricsTextSize + 3f) else (lyricsTextSize + 8f)
                    val mainFontSize = baseSize.sp
                    val mainLineHeight = (baseSize * 1.18f).sp
                    val lineTextStyle = LocalTextStyle.current.copy(
                        fontSize = mainFontSize,
                        lineHeight = mainLineHeight,
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Normal,
                        textAlign = textAlignment,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                        lineHeightStyle = LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Center,
                            trim = LineHeightStyle.Trim.Both,
                        ),
                    )
                    if (useKaraokeCanvas) {
                        SyncedKaraokeLine(
                            text = line.text,
                            words = effectiveWords,
                            textStyle = lineTextStyle,
                            positionProvider = smoothPositionProvider,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text(
                            text = line.text,
                            color = Color.White,
                            style = lineTextStyle,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // Translation line rendered directly (no AnimatedVisibility height jitter) so it stays rigidly locked to its lyric line
                    val translationText = if (showTranslation) {
                        translations?.getOrNull(index)?.takeIf { it.isNotBlank() }
                    } else null
                    if (translationText != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = translationText,
                            color = Color.White.copy(alpha = if (isLineActivelySinging) 0.78f else 0.42f),
                            fontSize = (lyricsTextSize * 0.75f).sp,
                            fontStyle = FontStyle.Normal,
                            fontWeight = FontWeight.Normal,
                            textAlign = textAlignment,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // SyncLine.translation field (from existing DB translation, legacy)
                    if (translationText == null) {
                        line.translation?.let { tr ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = tr,
                                color = Color.White.copy(alpha = if (isCurrent) 0.70f else 0.35f),
                                fontSize = (lyricsTextSize * 0.70f).sp,
                                fontStyle = FontStyle.Italic,
                                textAlign = textAlignment,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    // Instrumental interlude dots
                    if (showInterludeAfter && (isCurrent || index + 1 == activeIndex)) {
                        Spacer(modifier = Modifier.height(10.dp))
                        InterludeDots(isActive = isInterludeActive)
                    }
                }
            }
        }

        // Translate button — bottom-right corner of the lyrics area; tucks away while the user reads ahead
        if (onTranslateClick != null) {
            AnimatedVisibility(
                visible = showFloatingActions,
                enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = 0.85f, stiffness = 450f)),
                exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.88f, animationSpec = tween(160)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 20.dp),
            ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (showTranslation) 0.22f else 0.10f))
                    .border(
                        width = 1.dp,
                        color = if (showTranslation) Color.White.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.18f),
                        shape = CircleShape,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTranslateClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (isTranslating) {
                    CircularProgressIndicator(
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = SongfyIcons.Translate,
                        contentDescription = if (showTranslation)
                            stringResource(R.string.lyrics_hide_translation)
                        else
                            stringResource(R.string.lyrics_translate),
                        tint = if (showTranslation) Color.White else Color.White.copy(alpha = 0.70f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            }
        }

        // Floating "Sinkron ulang" pill when user scrolls away from active lyric
        // Uses a single consistent Dark Frosted Obsidian palette across all songs for guaranteed contrast.
        AnimatedVisibility(
            visible = lyricsScroll && !isAutoFollowing && !isSelectionMode && activeIndex in lines.indices,
            enter = fadeIn(tween(220)) +
                scaleIn(
                    initialScale = 0.88f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                ) +
                slideInVertically(
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
                ) { it / 2 },
            exit = fadeOut(tween(180)) +
                scaleOut(targetScale = 0.90f, animationSpec = tween(180)) +
                slideOutVertically(animationSpec = tween(180)) { it / 3 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
        ) {
            val resyncInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .applePressScale(resyncInteraction, pressedScale = 0.94f)
                    .shadow(12.dp, CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(Color(0xDE181820))
                    .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                    .clickable(
                        interactionSource = resyncInteraction,
                        indication = null,
                    ) {
                        resyncScope.launch {
                            resyncIconRotation.snapTo(0f)
                            resyncIconRotation.animateTo(
                                targetValue = 360f,
                                animationSpec = tween(durationMillis = 420, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
                            )
                        }
                        userTouching = false
                        isResyncTransition = true
                        isAutoFollowing = true
                        resyncNonce++
                    }
                    .padding(horizontal = 18.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.sync),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer { rotationZ = resyncIconRotation.value },
                )
                Text(
                    text = "Sinkron ulang",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.1).sp,
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Single-Pass Draw-Phase Karaoke Sweep — delegates to shared KaraokeLine.kt
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SyncedKaraokeLine(
    text: String,
    words: List<SyncWord>,
    textStyle: TextStyle,
    positionProvider: () -> Long,
    modifier: Modifier = Modifier,
) {
    KaraokeLine(
        text = text,
        words = words,
        textStyle = textStyle,
        positionProvider = positionProvider,
        modifier = modifier,
        dimAlpha = 0.36f,
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Interlude Indicator: 3 pulsing breathing dots ala Apple Music
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun InterludeDots(
    isActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "interludeDots")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.2831853f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    Row(
        modifier = modifier.padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0..2) {
            val sine = kotlin.math.sin(phase + i * 0.85f).coerceIn(-1f, 1f)
            val dotScale = if (isActive) (0.85f + 0.35f * ((sine + 1f) / 2f)) else 0.85f
            val dotAlpha = if (isActive) (0.35f + 0.65f * ((sine + 1f) / 2f)) else 0.25f

            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer {
                        scaleX = dotScale
                        scaleY = dotScale
                        alpha = dotAlpha
                    }
                    .background(Color.White, CircleShape),
            )
        }
    }
}
