/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEachReversed
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalDownloadUtil
import com.metrolist.music.LocalListenTogetherManager
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.HideExplicitKey
import com.metrolist.music.constants.HideVideoSongsKey
import com.metrolist.music.db.entities.Album
import com.metrolist.music.extensions.toMediaItem
import com.metrolist.music.playback.ExoDownloadService
import com.metrolist.music.playback.queues.LocalAlbumRadio
import com.metrolist.music.ui.component.ClickableArtistText
import com.metrolist.music.ui.component.LocalMenuState
import com.metrolist.music.ui.component.NavigationTitle
import com.metrolist.music.ui.component.PlaylistDynamicBackground
import com.metrolist.music.ui.component.SongfyPullToRefreshBox
import com.metrolist.music.ui.component.PlaylistFloatingTopBar
import com.metrolist.music.ui.component.YouTubeGridItem
import com.metrolist.music.ui.component.applePressScale
import com.metrolist.music.ui.component.rememberPlaylistCoverColors
import com.metrolist.music.ui.menu.AlbumMenu
import com.metrolist.music.ui.menu.SelectionSongMenu
import com.metrolist.music.ui.menu.SongMenu
import com.metrolist.music.ui.menu.YouTubeAlbumMenu
import com.metrolist.music.ui.utils.resize
import com.metrolist.music.utils.SongfyLinks
import com.metrolist.music.utils.makeTimeString
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.viewmodels.AlbumViewModel
import com.songfy.ui.LocalSongfyBackdrop
import com.songfy.ui.backdrop.backdrops.layerBackdrop
import com.songfy.ui.backdrop.backdrops.rememberLayerBackdrop
import com.metrolist.music.playback.queues.ListQueue
import com.metrolist.music.db.entities.Song

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlbumScreen(
    navController: NavController,
    viewModel: AlbumViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val menuState = LocalMenuState.current
    val database = LocalDatabase.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val playerConnection = LocalPlayerConnection.current ?: return
    val listenTogetherManager = LocalListenTogetherManager.current
    val isListenTogetherGuest = listenTogetherManager?.let { it.isInRoom && !it.isHost } ?: false

    val scope = rememberCoroutineScope()

    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

    val playlistId by viewModel.playlistId.collectAsStateWithLifecycle()
    val albumWithSongs by viewModel.albumWithSongs.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val otherVersions by viewModel.otherVersions.collectAsStateWithLifecycle()
    val hideExplicit by rememberPreference(key = HideExplicitKey, defaultValue = false)
    val hideVideoSongs by rememberPreference(key = HideVideoSongsKey, defaultValue = false)

    val filteredSongs =
        remember(albumWithSongs, hideExplicit, hideVideoSongs) {
            var songs = albumWithSongs?.songs ?: emptyList()
            if (hideExplicit) {
                songs = songs.filter { !it.song.explicit }
            }
            if (hideVideoSongs) {
                songs = songs.filter { !it.song.isVideo }
            }
            songs
        }

    var inSelectMode by rememberSaveable { mutableStateOf(false) }
    val selection =
        rememberSaveable(
            saver =
                listSaver<MutableList<String>, String>(
                    save = { it.toList() },
                    restore = { it.toMutableStateList() },
                ),
        ) { mutableStateListOf() }
    val onExitSelectionMode = {
        inSelectMode = false
        selection.clear()
    }
    if (inSelectMode) {
        BackHandler(onBack = onExitSelectionMode)
    }

    LaunchedEffect(filteredSongs) {
        selection.fastForEachReversed { songId ->
            if (filteredSongs.find { it.id == songId } == null) {
                selection.remove(songId)
            }
        }
    }

    val downloadUtil = LocalDownloadUtil.current
    var downloadState by remember {
        mutableIntStateOf(Download.STATE_STOPPED)
    }

    LaunchedEffect(albumWithSongs) {
        val songs = albumWithSongs?.songs?.map { it.id }
        if (songs.isNullOrEmpty()) return@LaunchedEffect
        downloadUtil.downloads.collect { downloads ->
            downloadState =
                if (songs.all { downloads[it]?.state == Download.STATE_COMPLETED }) {
                    Download.STATE_COMPLETED
                } else if (songs.all {
                        downloads[it]?.state == Download.STATE_QUEUED ||
                            downloads[it]?.state == Download.STATE_DOWNLOADING ||
                            downloads[it]?.state == Download.STATE_COMPLETED
                    }
                ) {
                    Download.STATE_DOWNLOADING
                } else {
                    Download.STATE_STOPPED
                }
        }
    }

    val lazyListState = rememberLazyListState()
    val showTopTitle by remember {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex > 0 || lazyListState.firstVisibleItemScrollOffset > 420
        }
    }
    val coverPalette = rememberPlaylistCoverColors(albumWithSongs?.album?.thumbnailUrl)
    val backdrop = rememberLayerBackdrop()
    val useBackdrop = com.songfy.ui.rememberShouldUseBackdrop()
    val dummyFocusRequester = remember { FocusRequester() }
    val emptyQuery = remember { TextFieldValue() }

    Box(modifier = Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (useBackdrop) Modifier.layerBackdrop(backdrop) else Modifier),
            ) {
                PlaylistDynamicBackground(
                    coverUrl = albumWithSongs?.album?.thumbnailUrl,
                    palette = coverPalette,
                )

                SongfyPullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = viewModel::refresh,
                    indicatorColor = Color.White,
                    modifier = Modifier.fillMaxSize(),
                ) {
                LazyColumn(
                    state = lazyListState,
                    contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val albumWithSongs = albumWithSongs
                    if (albumWithSongs != null && albumWithSongs.songs.isNotEmpty()) {
                        item(key = "album_header") {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .padding(top = 64.dp, bottom = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                // Album Thumbnail - Apple Music centered rounded artwork with ambient shadow
                                val coverShape = RoundedCornerShape(14.dp)
                                Surface(
                                    modifier =
                                        Modifier
                                            .size(236.dp)
                                            .shadow(
                                                elevation = 28.dp,
                                                shape = coverShape,
                                                ambientColor = Color.Black.copy(alpha = 0.65f),
                                                spotColor = Color.Black.copy(alpha = 0.7f),
                                            )
                                            .border(0.75.dp, Color.White.copy(alpha = 0.16f), coverShape),
                                    shape = coverShape,
                                    color = Color(0xFF1A1C20),
                                ) {
                                    AsyncImage(
                                        model = albumWithSongs.album.thumbnailUrl?.resize(1080, 1080),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                Spacer(modifier = Modifier.height(20.dp))

                                // Album Name (Apple Music centered bold title)
                                Text(
                                    text = albumWithSongs.album.title,
                                    color = Color.White,
                                    fontSize = 23.sp,
                                    lineHeight = 27.sp,
                                    letterSpacing = (-0.4).sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 24.dp),
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                // Artist Name - clean translucent white matching Playlist header
                                ClickableArtistText(
                                    artists = albumWithSongs.artists,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                    ),
                                    color = Color.White.copy(alpha = 0.88f),
                                    maxLines = 2,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp),
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                // Compact Apple-style metadata line
                                val totalDuration = albumWithSongs.songs.sumOf { it.song.duration }
                                Text(
                                    text =
                                        buildString {
                                            if (albumWithSongs.album.year != null) {
                                                append(albumWithSongs.album.year.toString())
                                                append(" • ")
                                            }
                                            append(
                                                pluralStringResource(
                                                    R.plurals.n_song,
                                                    albumWithSongs.songs.size,
                                                    albumWithSongs.songs.size,
                                                ),
                                            )
                                            if (totalDuration > 0) {
                                                append(" • ")
                                                append(makeTimeString(totalDuration * 1000L))
                                            }
                                        },
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.58f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 24.dp),
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                // Apple Music 50/50 Play + Shuffle glass pills + compact Favorite toggle
                                val playInteraction = remember { MutableInteractionSource() }
                                val shuffleInteraction = remember { MutableInteractionSource() }
                                val likeInteraction = remember { MutableInteractionSource() }
                                val pillShape = RoundedCornerShape(14.dp)

                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        onClick = {
                                            if (!isListenTogetherGuest) {
                                                playerConnection.service.getAutomix(playlistId)
                                                playerConnection.playQueue(
                                                    LocalAlbumRadio(albumWithSongs),
                                                )
                                            }
                                        },
                                        interactionSource = playInteraction,
                                        color = Color.White.copy(alpha = 0.16f),
                                        shape = pillShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .applePressScale(playInteraction, pressedScale = 0.96f)
                                            .border(0.6.dp, Color.White.copy(alpha = 0.18f), pillShape),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.fillMaxSize(),
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.play),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(19.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.play),
                                                color = Color.White,
                                                fontSize = 15.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = {
                                            if (!isListenTogetherGuest && filteredSongs.isNotEmpty()) {
                                                playerConnection.service.getAutomix(playlistId)
                                                playerConnection.playQueue(
                                                    ListQueue(
                                                        title = albumWithSongs.album.title,
                                                        items = filteredSongs.shuffled().map(Song::toMediaItem),
                                                    ),
                                                )
                                            }
                                        },
                                        interactionSource = shuffleInteraction,
                                        color = Color.White.copy(alpha = 0.16f),
                                        shape = pillShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .applePressScale(shuffleInteraction, pressedScale = 0.96f)
                                            .border(0.6.dp, Color.White.copy(alpha = 0.18f), pillShape),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.fillMaxSize(),
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.shuffle),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(19.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.shuffle),
                                                color = Color.White,
                                                fontSize = 15.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = {
                                            database.query {
                                                update(albumWithSongs.album.toggleLike())
                                            }
                                        },
                                        interactionSource = likeInteraction,
                                        shape = pillShape,
                                        color = Color.White.copy(alpha = 0.16f),
                                        modifier = Modifier
                                            .size(48.dp)
                                            .applePressScale(likeInteraction, pressedScale = 0.92f)
                                            .border(0.6.dp, Color.White.copy(alpha = 0.18f), pillShape),
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                painter =
                                                    painterResource(
                                                        if (albumWithSongs.album.bookmarkedAt != null) {
                                                            R.drawable.favorite
                                                        } else {
                                                            R.drawable.favorite_border
                                                        },
                                                    ),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(21.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

            if (filteredSongs.isNotEmpty()) {
                val primaryArtistNames = albumWithSongs.artists.map { it.name.lowercase() }.toSet()

                item(key = "tracks_top_divider") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .height(0.5.dp)
                            .background(Color.White.copy(alpha = 0.12f)),
                    )
                }

                itemsIndexed(
                    items = filteredSongs,
                    key = { index, song -> "${song.id}_$index" },
                ) { index, song ->
                    val onCheckedChange: (Boolean) -> Unit = {
                        if (it) {
                            selection.add(song.id)
                        } else {
                            selection.remove(song.id)
                        }
                    }
                    val isActiveTrack = song.id == mediaMetadata?.id
                    val trackArtistNames = song.orderedArtists.map { it.name }
                    val showArtistSubtitle =
                        trackArtistNames.isNotEmpty() &&
                            trackArtistNames.map { it.lowercase() }.toSet() != primaryArtistNames

                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .animateItem(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isActiveTrack) Color.White.copy(alpha = 0.08f) else Color.Transparent,
                                    )
                                    .combinedClickable(
                                        onClick = {
                                            if (inSelectMode) {
                                                onCheckedChange(song.id !in selection)
                                            } else if (!isListenTogetherGuest) {
                                                if (isActiveTrack) {
                                                    playerConnection.togglePlayPause()
                                                } else {
                                                    playerConnection.service.getAutomix(playlistId)
                                                    playerConnection.playQueue(
                                                        LocalAlbumRadio(albumWithSongs, startIndex = index),
                                                    )
                                                }
                                            }
                                        },
                                        onLongClick = {
                                            if (!inSelectMode) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                inSelectMode = true
                                                onCheckedChange(true)
                                            }
                                        },
                                    )
                                    .padding(start = 20.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
                        ) {
                            // Track index / active indicator
                            Box(
                                modifier = Modifier.width(28.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (isActiveTrack) {
                                    Icon(
                                        painter = painterResource(if (isPlaying) R.drawable.graphic_eq else R.drawable.pause),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else {
                                    Text(
                                        text = (index + 1).toString(),
                                        color = Color.White.copy(alpha = 0.50f),
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = song.song.title,
                                        color = if (isActiveTrack) Color.White else Color.White.copy(alpha = 0.92f),
                                        fontSize = 15.5.sp,
                                        fontWeight = if (isActiveTrack) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (song.song.explicit) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .background(
                                                    Color.White.copy(alpha = 0.22f),
                                                    RoundedCornerShape(3.dp),
                                                )
                                                .padding(horizontal = 4.dp, vertical = 1.dp),
                                        ) {
                                            Text(
                                                text = "E",
                                                color = Color.White.copy(alpha = 0.85f),
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                                if (showArtistSubtitle) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = trackArtistNames.joinToString(", "),
                                        color = Color.White.copy(alpha = 0.58f),
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            if (inSelectMode) {
                                Checkbox(
                                    checked = song.id in selection,
                                    onCheckedChange = onCheckedChange,
                                )
                            } else {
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
                                        imageVector = com.songfy.ui.icons.SongfyIcons.Ellipsis,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.68f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        if (index < filteredSongs.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 52.dp, end = 20.dp)
                                    .height(0.5.dp)
                                    .background(Color.White.copy(alpha = 0.10f)),
                            )
                        }
                    }
                }

                item(key = "album_footer") {
                    val totalDuration = filteredSongs.sumOf { it.song.duration }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(Color.White.copy(alpha = 0.12f)),
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        albumWithSongs.album.year?.let { year ->
                            Text(
                                text = year.toString(),
                                color = Color.White.copy(alpha = 0.50f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Normal,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                        }
                        Text(
                            text = buildString {
                                append(
                                    pluralStringResource(
                                        R.plurals.n_song,
                                        filteredSongs.size,
                                        filteredSongs.size,
                                    ),
                                )
                                if (totalDuration > 0) {
                                    append(", ")
                                    append(makeTimeString(totalDuration * 1000L))
                                }
                            },
                            color = Color.White.copy(alpha = 0.50f),
                            fontSize = 13.sp,
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }
            }

            if (otherVersions.isNotEmpty()) {
                item(key = "other_versions_title") {
                    NavigationTitle(
                        title = stringResource(R.string.other_versions),
                        modifier = Modifier.animateItem(),
                    )
                }
                item(key = "other_versions_list") {
                    LazyRow(
                        contentPadding = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues(),
                    ) {
                        items(
                            items = otherVersions.distinctBy { it.id },
                            key = { "album_other_${it.id}" },
                        ) { item ->
                            YouTubeGridItem(
                                item = item,
                                isActive = mediaMetadata?.album?.id == item.id,
                                isPlaying = isPlaying,
                                coroutineScope = scope,
                                modifier =
                                    Modifier
                                        .combinedClickable(
                                            onClick = { navController.navigate("album/${item.id}") },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                menuState.show {
                                                    YouTubeAlbumMenu(
                                                        albumItem = item,
                                                        onDismiss = menuState::dismiss,
                                                    )
                                                }
                                            },
                                        ).animateItem(),
                            )
                        }
                    }
                }
            }
        } else {
            item(key = "loading") {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ContainedLoadingIndicator()
                }
            }
        }
    }
                }

            }
        }

        CompositionLocalProvider(LocalSongfyBackdrop provides if (useBackdrop) backdrop else null) {
            PlaylistFloatingTopBar(
                title = albumWithSongs?.album?.title.orEmpty(),
                showTitle = showTopTitle,
                inSelectMode = inSelectMode,
                selectedCount = selection.size,
                allSelected = selection.size == filteredSongs.size && selection.isNotEmpty(),
                isSearching = false,
                query = emptyQuery,
                onQueryChange = {},
                focusRequester = dummyFocusRequester,
                onBackClick = {
                    if (inSelectMode) {
                        onExitSelectionMode()
                    } else {
                        navController.navigateUp()
                    }
                },
                onSelectAllChange = {
                    if (selection.size == filteredSongs.size) {
                        selection.clear()
                    } else {
                        selection.clear()
                        selection.addAll(filteredSongs.map { it.id })
                    }
                },
                onSelectionMoreClick = {
                    menuState.show {
                        SelectionSongMenu(
                            songSelection =
                                selection.mapNotNull { songId ->
                                    filteredSongs.find { it.id == songId }
                                },
                            onDismiss = menuState::dismiss,
                            clearAction = onExitSelectionMode,
                        )
                    }
                },
                onSearchClick = null,
                onShareClick = {
                    albumWithSongs?.album?.playlistId?.let { plId ->
                        val intent = Intent().apply {
                            action = Intent.ACTION_SEND
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, SongfyLinks.playlistUrl(plId))
                        }
                        context.startActivity(Intent.createChooser(intent, null))
                    }
                },
                onMoreClick = {
                    albumWithSongs?.let { aws ->
                        menuState.show {
                            AlbumMenu(
                                originalAlbum = Album(aws.album, aws.artists),
                                onDismiss = menuState::dismiss,
                            )
                        }
                    }
                },
            )
        }
    }
}
