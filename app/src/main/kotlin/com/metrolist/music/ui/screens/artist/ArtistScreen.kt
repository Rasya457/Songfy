/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.artist

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Matrix
import android.view.TextureView
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import com.metrolist.music.ui.component.applePressScale
import com.metrolist.music.ui.component.rememberPlaylistCoverColors
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.songfy.ui.PillShape
import com.songfy.ui.icons.SongfyIcons
import com.songfy.ui.isSongfyDarkTheme
import com.songfy.ui.songfyGlassContainer
import timber.log.Timber
import kotlin.math.min
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.AlbumItem
import com.metrolist.innertube.models.ArtistItem
import com.metrolist.innertube.models.EpisodeItem
import com.metrolist.innertube.models.PlaylistItem
import com.metrolist.innertube.models.PodcastItem
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalArtistNameAliases
import com.metrolist.music.LocalListenTogetherManager
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.AppBarHeight
import com.metrolist.music.constants.HideExplicitKey
import com.metrolist.music.constants.ListItemHeight
import com.metrolist.music.constants.ShowArtistDescriptionKey
import com.metrolist.music.constants.ShowArtistSubscriberCountKey
import com.metrolist.music.constants.ShowMonthlyListenersKey
import com.metrolist.music.extensions.toMediaItem
import com.metrolist.music.models.toMediaMetadata
import com.metrolist.music.playback.queues.ListQueue
import com.metrolist.music.playback.queues.YouTubeQueue
import com.metrolist.music.ui.component.ExpandableText
import com.metrolist.music.ui.component.HideOnScrollFAB
import com.metrolist.music.ui.component.IconButton
import com.metrolist.music.ui.component.LinkSegment
import com.metrolist.music.ui.component.LocalMenuState
import com.metrolist.music.ui.component.SongfyPullToRefreshBox
import com.metrolist.music.ui.component.SongListItem
import com.metrolist.music.ui.component.YouTubeListItem
import com.metrolist.music.ui.component.shimmer.ButtonPlaceholder
import com.metrolist.music.ui.component.shimmer.ListItemPlaceHolder
import com.metrolist.music.ui.component.shimmer.ShimmerHost
import com.metrolist.music.ui.component.shimmer.TextPlaceholder
import com.metrolist.music.ui.menu.AlbumMenu
import com.metrolist.music.ui.menu.SongMenu
import com.metrolist.music.ui.menu.YouTubeAlbumMenu
import com.metrolist.music.ui.menu.YouTubeArtistMenu
import com.metrolist.music.ui.menu.YouTubePlaylistMenu
import com.metrolist.music.ui.menu.YouTubeSongMenu
import com.metrolist.music.ui.utils.SnapLayoutInfoProvider
import com.metrolist.music.ui.utils.backToMain
import com.metrolist.music.ui.utils.fadingEdge
import com.metrolist.music.ui.utils.isScrollingUp
import com.metrolist.music.ui.utils.resize
import com.metrolist.music.utils.ArtistNameAliases
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.viewmodels.ArtistViewModel
import com.valentinilk.shimmer.shimmer
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ArtistScreen(
    navController: NavController,
    viewModel: ArtistViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val playerConnection = LocalPlayerConnection.current ?: return
    val listenTogetherManager = LocalListenTogetherManager.current
    val isGuest = listenTogetherManager?.isInRoom == true && !listenTogetherManager.isHost
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val artistPage = viewModel.artistPage
    val motionVideoUrl = viewModel.motionVideoUrl
    val libraryArtist by viewModel.libraryArtist.collectAsStateWithLifecycle()
    val artistNameAliases = LocalArtistNameAliases.current
    val displayArtistName =
        ArtistNameAliases.resolve(
            artistNameAliases,
            viewModel.artistId,
            artistPage?.artist?.title ?: libraryArtist?.artist?.name.orEmpty(),
        ).ifEmpty { null }
    val librarySongs by viewModel.librarySongs.collectAsStateWithLifecycle()
    val libraryAlbums by viewModel.libraryAlbums.collectAsStateWithLifecycle()
    val isChannelSubscribed by viewModel.isChannelSubscribed.collectAsStateWithLifecycle()
    val hideExplicit by rememberPreference(key = HideExplicitKey, defaultValue = false)
    val showArtistDescription by rememberPreference(key = ShowArtistDescriptionKey, defaultValue = true)
    val showArtistSubscriberCount by rememberPreference(key = ShowArtistSubscriberCountKey, defaultValue = true)
    val showMonthlyListeners by rememberPreference(key = ShowMonthlyListenersKey, defaultValue = true)

    val lazyListState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showLocal by rememberSaveable { mutableStateOf(false) }
    val density = LocalDensity.current

    // Calculate the offset value outside of the offset lambda
    val systemBarsTopPadding = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
    val headerOffset =
        with(density) {
            -(systemBarsTopPadding + AppBarHeight).roundToPx()
        }

    val transparentAppBar by remember {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset < 100
        }
    }

    val distinctItemsBySection = remember(artistPage?.sections) {
        artistPage?.sections?.map { section ->
            section.items.distinctBy { it.id }
        } ?: emptyList()
    }

    LaunchedEffect(libraryArtist) {
        // always show local page for local artists. Show local page remote artist when offline
        showLocal = libraryArtist?.artist?.isLocal == true
    }

    val isLowTierDevice = com.songfy.ui.rememberIsLowTierDevice()
    LaunchedEffect(displayArtistName, showLocal, isLowTierDevice) {
        if (!showLocal && !isLowTierDevice && !displayArtistName.isNullOrBlank()) {
            viewModel.loadMotionVideoIfNeeded(displayArtistName)
        }
    }

    val onSurface = MaterialTheme.colorScheme.onSurface
    val featuredRelease =
        remember(artistPage?.sections) {
            artistPage?.sections
                ?.flatMap { section -> section.items.filterIsInstance<AlbumItem>().map { it to section.title } }
                ?.maxByOrNull { it.first.year ?: 0 }
        }
    val firstSongSectionIndex =
        remember(artistPage?.sections) {
            artistPage?.sections?.indexOfFirst { (it.items.firstOrNull() as? SongItem)?.album != null } ?: -1
        }
    val canPlayAll =
        !isGuest && (
            (showLocal && librarySongs.isNotEmpty()) ||
                (
                    !showLocal && artistPage?.sections?.any {
                        (it.items.firstOrNull() as? SongItem)?.album != null
                    } == true
                )
        )
    val onPlayAllClick: () -> Unit = {
        if (!isGuest) {
            if (showLocal) {
                if (librarySongs.isNotEmpty()) {
                    playerConnection.playQueue(
                        ListQueue(
                            title = displayArtistName ?: "Unknown Artist",
                            items = librarySongs.map { it.toMediaItem() },
                        ),
                    )
                }
            } else if (artistPage != null) {
                val songSection =
                    artistPage.sections.find { section ->
                        (section.items.firstOrNull() as? SongItem)?.album != null
                    }

                val moreEndpoint = songSection?.moreEndpoint
                if (moreEndpoint != null) {
                    coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        val result = YouTube.artistItems(moreEndpoint).getOrNull()
                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                            if (result != null && result.items.isNotEmpty()) {
                                val songs = result.items.filterIsInstance<SongItem>().map { it.toMediaItem() }
                                playerConnection.playQueue(
                                    ListQueue(
                                        title = displayArtistName ?: artistPage.artist.title,
                                        items = songs,
                                    ),
                                )
                            } else {
                                // Fallback to loaded items
                                val songs = songSection.items.filterIsInstance<SongItem>().map { it.toMediaItem() }
                                if (songs.isNotEmpty()) {
                                    playerConnection.playQueue(
                                        ListQueue(
                                            title = displayArtistName ?: artistPage.artist.title,
                                            items = songs,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                } else if (songSection != null) {
                    // Use loaded items if no more endpoint
                    val songs = songSection.items.filterIsInstance<SongItem>().map { it.toMediaItem() }
                    playerConnection.playQueue(
                        ListQueue(
                            title = displayArtistName ?: artistPage.artist.title,
                            items = songs,
                        ),
                    )
                } else {
                    // Fallback to shuffle endpoint (stripped) if no song section found
                    val shuffleEndpoint = artistPage.artist.shuffleEndpoint
                    if (shuffleEndpoint != null) {
                        val endpoint =
                            if (shuffleEndpoint.playlistId != null) {
                                WatchEndpoint(
                                    playlistId = shuffleEndpoint.playlistId,
                                    params = null, // Remove shuffle params to play in order
                                    videoId = null, // Ensure videoId is null to start from beginning of playlist
                                )
                            } else {
                                shuffleEndpoint
                            }
                        playerConnection.playQueue(YouTubeQueue(endpoint))
                    }
                }
            }
        }
    }
    val onShuffleClick: () -> Unit = {
        if (!isGuest) {
            if (showLocal) {
                if (librarySongs.isNotEmpty()) {
                    playerConnection.playQueue(
                        ListQueue(
                            title = displayArtistName ?: "Unknown Artist",
                            items = librarySongs.shuffled().map { it.toMediaItem() },
                        ),
                    )
                }
            } else {
                artistPage?.artist?.shuffleEndpoint?.let { playerConnection.playQueue(YouTubeQueue(it)) }
            }
        }
    }

    val playerBottomPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
    val heroHeight = 430.dp + systemBarsTopPadding
    val isDark = isSongfyDarkTheme()
    val heroThumbnail = artistPage?.artist?.thumbnail ?: libraryArtist?.artist?.thumbnailUrl
    val coverPalette = rememberPlaylistCoverColors(heroThumbnail?.resize(400, 400))
    val bgColor = if (isDark) {
        lerp(coverPalette.midColor, Color(0xFF100E14), 0.35f)
    } else {
        MaterialTheme.colorScheme.background
    }
    val layoutDirection = LocalLayoutDirection.current
    val horizontalSystemBars = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues()
    val shelfPadding = PaddingValues(
        start = horizontalSystemBars.calculateStartPadding(layoutDirection) + 16.dp,
        end = horizontalSystemBars.calculateEndPadding(layoutDirection) + 16.dp,
    )
    val listShelfPadding = PaddingValues(
        start = horizontalSystemBars.calculateStartPadding(layoutDirection) + 2.dp,
        end = horizontalSystemBars.calculateEndPadding(layoutDirection) + 2.dp,
    )

    var isRefreshing by remember { mutableStateOf(false) }

    SongfyPullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            if (!isRefreshing) {
                coroutineScope.launch {
                    isRefreshing = true
                    viewModel.fetchArtistsFromYTM()
                    kotlinx.coroutines.delay(700L)
                    isRefreshing = false
                }
            }
        },
        indicatorColor = if (isDark) Color.White else MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
    ) {
        val songGridWidth = if (maxWidth * 0.475f >= 320.dp) maxWidth * 0.475f else maxWidth * 0.86f
        LazyColumn(
            state = lazyListState,
            contentPadding = PaddingValues(bottom = playerBottomPadding),
        ) {
            if (artistPage == null && !showLocal) {
                item(key = "shimmer") {
                    ShimmerHost(
                        modifier =
                            Modifier
                                .offset {
                                    IntOffset(x = 0, y = headerOffset)
                                },
                    ) {
                        // Artist Image Placeholder
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.1f),
                        ) {
                            Spacer(
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .shimmer()
                                        .background(MaterialTheme.colorScheme.onSurface)
                                        .fadingEdge(
                                            top = systemBarsTopPadding + AppBarHeight,
                                            bottom = 200.dp,
                                        ),
                            )
                        }
                        // Artist Name and Controls Section
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                        ) {
                            // Artist Name Placeholder
                            TextPlaceholder(
                                height = 36.dp,
                                modifier =
                                    Modifier
                                        .fillMaxWidth(0.7f)
                                        .padding(bottom = 16.dp),
                            )

                            // Buttons Row Placeholder
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Subscribe Button Placeholder
                                ButtonPlaceholder(
                                    modifier =
                                        Modifier
                                            .width(120.dp)
                                            .height(40.dp),
                                )

                                Spacer(modifier = Modifier.weight(1f))

                                // Right side buttons
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    // Radio Button Placeholder
                                    ButtonPlaceholder(
                                        modifier =
                                            Modifier
                                                .width(100.dp)
                                                .height(40.dp),
                                    )

                                    // Shuffle Button Placeholder
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(48.dp)
                                                .shimmer()
                                                .background(
                                                    MaterialTheme.colorScheme.onSurface,
                                                    RoundedCornerShape(24.dp),
                                                ),
                                    )
                                }
                            }
                        }
                        // Songs List Placeholder
                        repeat(6) {
                            ListItemPlaceHolder()
                        }
                    }
                }
            } else {
                item(key = "header") {
                    val thumbnail = artistPage?.artist?.thumbnail ?: libraryArtist?.artist?.thumbnailUrl

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(heroHeight)
                            .clipToBounds(),
                    ) {
                        if (thumbnail != null) {
                            val infiniteTransition = rememberInfiniteTransition(label = "artistHeroKenBurns")
                            val kenBurnsScale by infiniteTransition.animateFloat(
                                initialValue = 1.0f,
                                targetValue = 1.05f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(durationMillis = 12000, easing = LinearEasing),
                                    repeatMode = RepeatMode.Reverse,
                                ),
                                label = "kenBurnsScale",
                            )
                            AsyncImage(
                                model = thumbnail.resize(1200, 1200),
                                contentDescription = displayArtistName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        if (motionVideoUrl == null) {
                                            scaleX = kenBurnsScale
                                            scaleY = kenBurnsScale
                                        }
                                    },
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                            )
                        }

                        if (!motionVideoUrl.isNullOrBlank()) {
                            ArtistHeroMotionVideo(
                                videoUrl = motionVideoUrl,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        // Top status-bar scrim + seamless bottom fade into bgColor
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Black.copy(alpha = 0.42f),
                                            0.22f to Color.Transparent,
                                            0.50f to bgColor.copy(alpha = 0.22f),
                                            0.76f to bgColor.copy(alpha = 0.84f),
                                            0.92f to bgColor,
                                            1.0f to bgColor,
                                        ),
                                    ),
                                ),
                        )

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = displayArtistName ?: "Unknown",
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 40.sp,
                                lineHeight = 44.sp,
                                letterSpacing = (-0.8).sp,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    shadow = Shadow(
                                        color = Color.Black.copy(alpha = 0.45f),
                                        blurRadius = 18f,
                                    ),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp)
                                    .padding(bottom = 18.dp),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val secondaryBtnBg = if (isDark) Color.White.copy(alpha = 0.14f) else onSurface.copy(alpha = 0.12f)
                                val secondaryBtnTint = if (isDark) Color.White else onSurface
                                ArtistControlButton(
                                    size = 48.dp,
                                    background = secondaryBtnBg,
                                    onClick = onShuffleClick,
                                ) {
                                    Icon(
                                        SongfyIcons.Shuffle,
                                        contentDescription = "Shuffle",
                                        tint = secondaryBtnTint,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                                ArtistControlButton(
                                    size = 68.dp,
                                    background = if (isDark) Color.White else onSurface,
                                    onClick = onPlayAllClick,
                                ) {
                                    Icon(
                                        SongfyIcons.Play,
                                        contentDescription = "Play",
                                        tint = if (isDark) Color(0xFF111114) else MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                                ArtistControlButton(
                                    size = 48.dp,
                                    background = secondaryBtnBg,
                                    onClick = { viewModel.toggleChannelSubscription() },
                                ) {
                                    Icon(
                                        painter = painterResource(if (isChannelSubscribed) R.drawable.star else R.drawable.star_border),
                                        contentDescription = stringResource(if (isChannelSubscribed) R.string.subscribed else R.string.subscribe),
                                        tint = if (isChannelSubscribed) MaterialTheme.colorScheme.primary else secondaryBtnTint,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Featured Release card
                if (!showLocal) {
                    featuredRelease?.let { (album, _) ->
                        item(key = "featured_release") {
                            val shape = RoundedCornerShape(18.dp)
                            val cardInteraction = remember { MutableInteractionSource() }
                            val cardBg = if (isDark) Color.White.copy(alpha = 0.09f) else onSurface.copy(alpha = 0.08f)
                            val cardBorder = if (isDark) Color.White.copy(alpha = 0.14f) else onSurface.copy(alpha = 0.12f)
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .padding(top = 6.dp, bottom = 18.dp)
                                        .applePressScale(cardInteraction, pressedScale = 0.98f)
                                        .clip(shape)
                                        .background(cardBg)
                                        .border(0.75.dp, cardBorder, shape)
                                        .clickable(
                                            interactionSource = cardInteraction,
                                            indication = null,
                                        ) { navController.navigate("album/${album.id}") }
                                        .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AsyncImage(
                                    model = album.thumbnail.resize(300, 300),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier =
                                        Modifier
                                            .size(76.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    album.year?.let { year ->
                                        Text(
                                            text = year.toString(),
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                    Text(
                                        text = album.title,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = stringResource(R.string.artist_latest_release),
                                        fontSize = 12.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                // About Artist Section
                if (!showLocal && (showArtistDescription || showArtistSubscriberCount || showMonthlyListeners)) {
                    val description = artistPage?.description
                    val descriptionRuns = artistPage?.descriptionRuns
                    val subscriberCount = artistPage?.subscriberCountText
                    val monthlyListeners = artistPage?.monthlyListenerCount

                    if ((showArtistDescription && !description.isNullOrEmpty()) ||
                        (showArtistSubscriberCount && !subscriberCount.isNullOrEmpty()) ||
                        (showMonthlyListeners && !monthlyListeners.isNullOrEmpty())
                    ) {
                        item(key = "about_artist") {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .padding(bottom = 16.dp)
                                        .animateItem(),
                            ) {
                                if (showArtistDescription && (!description.isNullOrEmpty() || !descriptionRuns.isNullOrEmpty())) {
                                    Text(
                                        text = stringResource(R.string.about_artist),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                }

                                if (showArtistSubscriberCount && !subscriberCount.isNullOrEmpty()) {
                                    Text(
                                        text = subscriberCount,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(bottom = 4.dp),
                                    )
                                }

                                if (showMonthlyListeners && !monthlyListeners.isNullOrEmpty()) {
                                    Text(
                                        text = monthlyListeners,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier =
                                            Modifier.padding(
                                                bottom =
                                                    if (showArtistDescription &&
                                                        !description.isNullOrEmpty()
                                                    ) {
                                                        8.dp
                                                    } else {
                                                        0.dp
                                                    },
                                            ),
                                    )
                                }

                                if (showArtistDescription && (!description.isNullOrEmpty() || !descriptionRuns.isNullOrEmpty())) {
                                    ExpandableText(
                                        text = description.orEmpty(),
                                        runs =
                                            descriptionRuns?.map {
                                                LinkSegment(
                                                    text = it.text,
                                                    url = it.navigationEndpoint?.urlEndpoint?.url,
                                                )
                                            },
                                        collapsedMaxLines = 3,
                                    )
                                }
                            }
                        }
                    }
                }

                // Show loading shimmer for sections when API hasn't returned yet
                if (artistPage == null && !showLocal) {
                    item(key = "section_shimmer") {
                        ShimmerHost {
                            repeat(4) { ListItemPlaceHolder() }
                        }
                    }
                }

                if (showLocal) {
                    if (librarySongs.isNotEmpty()) {
                        item(key = "local_songs_title") {
                            ArtistSectionTitle(
                                title = stringResource(R.string.songs),
                                modifier = Modifier.animateItem(),
                                onClick = {
                                    navController.navigate("artist/${viewModel.artistId}/songs")
                                },
                            )
                        }

                        val filteredLibrarySongs =
                            if (hideExplicit) {
                                librarySongs.filter { !it.song.explicit }
                            } else {
                                librarySongs
                            }
                        itemsIndexed(
                            items = filteredLibrarySongs,
                            key = { index, item -> "local_song_${item.id}_$index" },
                        ) { index, song ->
                            SongListItem(
                                song = song,
                                showInLibraryIcon = true,
                                isActive = song.id == mediaMetadata?.id,
                                isPlaying = isPlaying,
                                trailingContent = {
                                    IconButton(
                                        onClick = {
                                            menuState.show {
                                                SongMenu(
                                                    originalSong = song,
                                                    onDismiss = menuState::dismiss,
                                                )
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = SongfyIcons.Ellipsis,
                                            contentDescription = null,
                                            tint = onSurface.copy(alpha = 0.6f),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                if (!isGuest) {
                                                    if (song.id == mediaMetadata?.id) {
                                                        playerConnection.togglePlayPause()
                                                    } else {
                                                        playerConnection.playQueue(
                                                            ListQueue(
                                                                title = displayArtistName ?: "Unknown Artist",
                                                                items = librarySongs.map { it.toMediaItem() },
                                                                startIndex = index,
                                                            ),
                                                        )
                                                    }
                                                }
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                menuState.show {
                                                    SongMenu(
                                                        originalSong = song,
                                                        onDismiss = menuState::dismiss,
                                                    )
                                                }
                                            },
                                        ).animateItem(),
                            )
                        }
                    }

                    if (libraryAlbums.isNotEmpty()) {
                        item(key = "local_albums_title") {
                            ArtistSectionTitle(
                                title = stringResource(R.string.albums),
                                modifier = Modifier.animateItem(),
                                onClick = {
                                    navController.navigate("artist/${viewModel.artistId}/albums")
                                },
                            )
                        }

                        item(key = "local_albums_list") {
                            val filteredLibraryAlbums =
                                if (hideExplicit) {
                                    libraryAlbums.filter { !it.album.explicit }
                                } else {
                                    libraryAlbums
                                }
                            LazyRow(
                                contentPadding = shelfPadding,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(
                                    items = filteredLibraryAlbums,
                                    key = { "local_album_${it.id}_${filteredLibraryAlbums.indexOf(it)}" },
                                ) { album ->
                                    ArtistCoverCard(
                                        title = album.album.title,
                                        subtitle = album.album.year?.toString(),
                                        thumbnailUrl = album.album.thumbnailUrl,
                                        isActive = mediaMetadata?.album?.id == album.id,
                                        isPlaying = isPlaying,
                                        onClick = { navController.navigate("album/${album.id}") },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            menuState.show {
                                                AlbumMenu(
                                                    originalAlbum = album,
                                                    onDismiss = menuState::dismiss,
                                                )
                                            }
                                        },
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    artistPage?.sections?.forEachIndexed { index, section ->
                        if (section.items.isNotEmpty()) {
                            item(key = "section_${section.title}") {
                                ArtistSectionTitle(
                                    title = if (index == firstSongSectionIndex) stringResource(R.string.artist_top_songs) else section.title,
                                    modifier = Modifier.animateItem(),
                                    onClick =
                                        section.moreEndpoint?.let {
                                            {
                                                navController.navigate(
                                                    "artist/${viewModel.artistId}/items?browseId=${it.browseId}?params=${it.params}",
                                                )
                                            }
                                        },
                                )
                            }
                        }

                        if ((section.items.firstOrNull() as? SongItem)?.album != null) {
                            val sectionSongs = (distinctItemsBySection.getOrNull(index) ?: section.items)
                                .filterIsInstance<SongItem>()
                            if (sectionSongs.isNotEmpty()) {
                                item(key = "section_songs_${section.title}") {
                                    val rows = min(4, sectionSongs.size)
                                    val gridState = remember("artist_songs_${section.title}") { LazyGridState() }
                                    val snapProvider = remember(gridState) {
                                        SnapLayoutInfoProvider(
                                            lazyGridState = gridState,
                                            positionInLayout = { layoutSize, itemSize ->
                                                (layoutSize * 0.86f / 2f - itemSize / 2f)
                                            },
                                        )
                                    }
                                    LazyHorizontalGrid(
                                        state = gridState,
                                        rows = GridCells.Fixed(rows),
                                        flingBehavior = rememberSnapFlingBehavior(snapProvider),
                                        contentPadding = listShelfPadding,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(ListItemHeight * rows),
                                    ) {
                                        items(
                                            items = sectionSongs,
                                            key = { "youtube_song_${it.id}" },
                                        ) { song ->
                                            YouTubeListItem(
                                                item = song,
                                                isActive = mediaMetadata?.id == song.id,
                                                isPlaying = isPlaying,
                                                isSwipeable = false,
                                                trailingContent = {
                                                    IconButton(
                                                        onClick = {
                                                            menuState.show {
                                                                YouTubeSongMenu(
                                                                    song = song,
                                                                    onDismiss = menuState::dismiss,
                                                                )
                                                            }
                                                        },
                                                    ) {
                                                        Icon(
                                                            imageVector = SongfyIcons.Ellipsis,
                                                            contentDescription = null,
                                                            tint = onSurface.copy(alpha = 0.6f),
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                },
                                                modifier =
                                                    Modifier
                                                        .width(songGridWidth)
                                                        .combinedClickable(
                                                            onClick = {
                                                                if (!isGuest) {
                                                                    if (song.id == mediaMetadata?.id) {
                                                                        playerConnection.togglePlayPause()
                                                                    } else {
                                                                        playerConnection.playQueue(
                                                                            YouTubeQueue(
                                                                                WatchEndpoint(videoId = song.id),
                                                                                song.toMediaMetadata(),
                                                                            ),
                                                                        )
                                                                    }
                                                                }
                                                            },
                                                            onLongClick = {
                                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                menuState.show {
                                                                    YouTubeSongMenu(
                                                                        song = song,
                                                                        onDismiss = menuState::dismiss,
                                                                    )
                                                                }
                                                            },
                                                        ),
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            item(key = "section_list_${section.title}") {
                                LazyRow(
                                    contentPadding = shelfPadding,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(
                                        items = distinctItemsBySection.getOrNull(index) ?: section.items,
                                        key = { "youtube_album_${it.id}" },
                                    ) { item ->
                                        val subtitle = when (item) {
                                            is SongItem -> item.artists.joinToString(", ") { it.name }
                                            is AlbumItem -> listOfNotNull(
                                                item.artists?.joinToString(", ") { it.name }?.takeIf { it.isNotBlank() },
                                                item.year?.toString(),
                                            ).joinToString(" • ")
                                            is ArtistItem -> null
                                            is PlaylistItem -> item.author?.name
                                            is PodcastItem -> item.author?.name
                                            is EpisodeItem -> item.author?.name
                                        }
                                        ArtistCoverCard(
                                            title = item.title,
                                            subtitle = subtitle,
                                            thumbnailUrl = item.thumbnail,
                                            isArtist = item is ArtistItem,
                                            isActive =
                                                when (item) {
                                                    is SongItem -> mediaMetadata?.id == item.id
                                                    is AlbumItem -> mediaMetadata?.album?.id == item.id
                                                    else -> false
                                                },
                                            isPlaying = isPlaying,
                                            onClick = {
                                                when (item) {
                                                    is SongItem -> {
                                                        if (!isGuest) {
                                                            playerConnection.playQueue(
                                                                YouTubeQueue(
                                                                    WatchEndpoint(videoId = item.id),
                                                                    item.toMediaMetadata(),
                                                                ),
                                                            )
                                                        }
                                                    }
                                                    is AlbumItem -> navController.navigate("album/${item.id}")
                                                    is ArtistItem -> navController.navigate("artist/${item.id}")
                                                    is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
                                                    is PodcastItem -> navController.navigate("online_podcast/${item.id}")
                                                    is EpisodeItem -> {
                                                        if (!isGuest) {
                                                            playerConnection.playQueue(
                                                                YouTubeQueue(
                                                                    WatchEndpoint(videoId = item.id),
                                                                    item.toMediaMetadata(),
                                                                ),
                                                            )
                                                        }
                                                    }
                                                }
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                menuState.show {
                                                    when (item) {
                                                        is SongItem -> YouTubeSongMenu(song = item, onDismiss = menuState::dismiss)
                                                        is AlbumItem -> YouTubeAlbumMenu(albumItem = item, onDismiss = menuState::dismiss)
                                                        is ArtistItem -> YouTubeArtistMenu(artist = item, onDismiss = menuState::dismiss)
                                                        is PlaylistItem -> YouTubePlaylistMenu(playlist = item, coroutineScope = coroutineScope, onDismiss = menuState::dismiss)
                                                        is PodcastItem -> YouTubePlaylistMenu(playlist = item.asPlaylistItem(), coroutineScope = coroutineScope, onDismiss = menuState::dismiss)
                                                        is EpisodeItem -> YouTubeSongMenu(song = item.asSongItem(), onDismiss = menuState::dismiss)
                                                    }
                                                }
                                            },
                                            modifier = Modifier.animateItem(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val showLocalFab = librarySongs.isNotEmpty() && libraryArtist?.artist?.isLocal != true

        // Library/Local Toggle FAB
        HideOnScrollFAB(
            visible = showLocalFab,
            lazyListState = lazyListState,
            icon = if (showLocal) R.drawable.language else R.drawable.library_music,
            onClick = {
                showLocal = showLocal.not()
                if (!showLocal && artistPage == null) viewModel.fetchArtistsFromYTM()
            },
        )


        SnackbarHost(
            hostState = snackbarHostState,
            modifier =
                Modifier
                    .windowInsetsPadding(LocalPlayerAwareWindowInsets.current)
                    .align(Alignment.BottomCenter),
        )
    }
    }

    val topBarBgColor by animateColorAsState(
        targetValue = if (transparentAppBar) Color.Transparent else bgColor.copy(alpha = 0.92f),
        animationSpec = tween(220),
        label = "artistTopBarBg",
    )

    TopAppBar(
        title = {
            AnimatedVisibility(
                visible = !transparentAppBar,
                enter = fadeIn(tween(180)) + slideInVertically(spring(dampingRatio = 1f, stiffness = 420f)) { it / 3 },
                exit = fadeOut(tween(120)),
            ) {
                Text(
                    text = displayArtistName.orEmpty(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        navigationIcon = {
            ArtistControlButton(
                size = 40.dp,
                background = if (transparentAppBar) Color.Black.copy(alpha = 0.38f) else onSurface.copy(alpha = 0.12f),
                onClick = navController::navigateUp,
                onLongClick = navController::backToMain,
                modifier = Modifier.padding(start = 8.dp),
            ) {
                Icon(
                    painterResource(R.drawable.arrow_back),
                    contentDescription = null,
                    tint = if (transparentAppBar) Color.White else onSurface,
                )
            }
        },
        actions = {
            Row(
                modifier =
                    Modifier
                        .padding(end = 8.dp)
                        .songfyGlassContainer(shape = PillShape, shadowElevation = 10.dp)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        viewModel.artistPage?.artist?.shareLink?.let { link ->
                            val songfyLink = com.metrolist.music.utils.SongfyLinks.fromYouTubeUrl(link)
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("Artist Link", songfyLink)
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(context, R.string.link_copied, Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        SongfyIcons.Share,
                        contentDescription = null,
                        tint = onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
                artistPage?.artist?.let { artist ->
                    IconButton(
                        onClick = {
                            menuState.show {
                                YouTubeArtistMenu(
                                    artist = artist,
                                    onDismiss = menuState::dismiss,
                                )
                            }
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            SongfyIcons.Account,
                            contentDescription = null,
                            tint = onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = topBarBgColor),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ArtistControlButton(
    size: Dp,
    background: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier =
            modifier
                .size(size)
                .applePressScale(interactionSource, pressedScale = 0.90f)
                .clip(CircleShape)
                .background(background)
                .border(0.5.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick,
                ),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun ArtistHeroMotionVideo(
    videoUrl: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val exoPlayer = remember(context, videoUrl) {
        ExoPlayer.Builder(context).build().apply {
            trackSelectionParameters = trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                .setMaxVideoSize(720, 720)
                .setMaxVideoBitrate(1_500_000)
                .build()
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            setMediaItem(MediaItem.fromUri(videoUrl))
            prepare()
            playWhenReady = true
        }
    }

    var isVideoReady by remember(videoUrl) { mutableStateOf(false) }
    var videoWidth by remember(videoUrl) { mutableStateOf(0) }
    var videoHeight by remember(videoUrl) { mutableStateOf(0) }
    var textureViewRef by remember(videoUrl) { mutableStateOf<TextureView?>(null) }

    fun updateCenterCropTransform(view: TextureView?, vw: Int, vh: Int) {
        if (view == null || vw <= 0 || vh <= 0 || view.width <= 0 || view.height <= 0) return
        val videoAspect = vw.toFloat() / vh.toFloat()
        val viewAspect = view.width.toFloat() / view.height.toFloat()
        val scaleX: Float
        val scaleY: Float
        if (videoAspect > viewAspect) {
            scaleX = videoAspect / viewAspect
            scaleY = 1f
        } else {
            scaleX = 1f
            scaleY = viewAspect / videoAspect
        }
        val matrix = Matrix().apply {
            setScale(scaleX, scaleY, view.width / 2f, view.height / 2f)
        }
        view.setTransform(matrix)
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                videoWidth = videoSize.width
                videoHeight = videoSize.height
                updateCenterCropTransform(textureViewRef, videoWidth, videoHeight)
            }

            override fun onRenderedFirstFrame() {
                isVideoReady = true
            }

            override fun onPlayerError(error: PlaybackException) {
                Timber.w(error, "Artist motion video playback error")
                isVideoReady = false
            }
        }
        exoPlayer.addListener(listener)
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> exoPlayer.play()
                Lifecycle.Event.ON_PAUSE -> exoPlayer.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(listener)
            exoPlayer.clearVideoTextureView(textureViewRef)
            exoPlayer.release()
        }
    }

    val videoAlpha by animateFloatAsState(
        targetValue = if (isVideoReady) 1f else 0f,
        animationSpec = tween(durationMillis = 450),
        label = "artistMotionVideoAlpha",
    )

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                textureViewRef = this
                exoPlayer.setVideoTextureView(this)
                addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                    updateCenterCropTransform(this, videoWidth, videoHeight)
                }
            }
        },
        modifier = modifier.alpha(videoAlpha),
    )
}

@Composable
private fun ArtistSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 10.dp),
    ) {
        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (onClick != null) {
            Icon(
                painter = painterResource(R.drawable.arrow_forward),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ArtistCoverCard(
    title: String,
    subtitle: String?,
    thumbnailUrl: String?,
    isArtist: Boolean = false,
    isActive: Boolean = false,
    isPlaying: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSongfyDarkTheme()
    val artworkShape = if (isArtist) CircleShape else RoundedCornerShape(12.dp)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.08f)
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .width(144.dp)
            .applePressScale(interactionSource, pressedScale = 0.96f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        horizontalAlignment = if (isArtist) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Box(
            modifier = Modifier
                .size(144.dp)
                .clip(artworkShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(0.75.dp, borderColor, artworkShape),
        ) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.68f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPlaying) SongfyIcons.Pause else SongfyIcons.Play,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (isArtist) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
        )

        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.60f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (isArtist) TextAlign.Center else TextAlign.Start,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
