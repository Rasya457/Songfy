/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.library

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalNavController
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.R
import com.metrolist.music.constants.LibraryFilter
import com.metrolist.music.constants.LibraryViewType
import com.metrolist.music.constants.PlaylistViewTypeKey
import com.metrolist.music.db.entities.Playlist
import com.metrolist.music.ui.component.CreatePlaylistDialog
import com.metrolist.music.ui.component.applePressScale
import com.metrolist.music.ui.screens.account.AccountViewModel
import com.metrolist.music.utils.rememberEnumPreference
import com.songfy.ui.isSongfyDarkTheme

private const val LIBRARY_PINS_PREFS = "library_pins_prefs"
private const val KEY_PINNED_IDS = "pinned_ids_csv"
private const val MAX_PINNED_ITEMS = 6

private data class LibraryItemTile(
    val id: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val isFavoriteSongs: Boolean = false,
    val route: String,
    val deletablePlaylist: Playlist? = null,
)

private data class LibraryCategoryRow(
    val title: String,
    val iconRes: Int,
    val filter: LibraryFilter? = null,
    val route: String? = null,
)

private fun loadPinnedIds(context: Context): List<String> {
    val prefs = context.getSharedPreferences(LIBRARY_PINS_PREFS, Context.MODE_PRIVATE)
    if (!prefs.contains(KEY_PINNED_IDS)) {
        return listOf("favorite_songs")
    }
    val raw = prefs.getString(KEY_PINNED_IDS, "").orEmpty()
    if (raw.isBlank()) return emptyList()
    return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_PINNED_ITEMS)
}

private fun savePinnedIds(context: Context, ids: List<String>) {
    context
        .getSharedPreferences(LIBRARY_PINS_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_PINNED_IDS, ids.distinct().take(MAX_PINNED_ITEMS).joinToString(","))
        .apply()
}

@Composable
fun LibraryScreen(
    accountViewModel: AccountViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val navController = LocalNavController.current
    val database = LocalDatabase.current
    val isDark = isSongfyDarkTheme()
    val accountState by accountViewModel.state.collectAsStateWithLifecycle()

    var playlistViewType by rememberEnumPreference(PlaylistViewTypeKey, LibraryViewType.LIST)
    var activeSectionName by rememberSaveable { mutableStateOf<String?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }
    var pinnedIds by remember { mutableStateOf(loadPinnedIds(context)) }
    var playlistPendingDelete by remember { mutableStateOf<Playlist?>(null) }

    val activeSection = remember(activeSectionName) {
        activeSectionName?.let { name -> LibraryFilter.entries.firstOrNull { it.name == name } }
    }

    val playlists by remember(database) { database.playlistsByCreateDateAsc() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val albums by remember(database) { database.albumsByCreateDateAsc() }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val favoriteTile = remember {
        LibraryItemTile(
            id = "favorite_songs",
            title = "Favorite Songs",
            subtitle = "Liked songs",
            thumbnailUrl = null,
            isFavoriteSongs = true,
            route = "auto_playlist/liked",
        )
    }

    val allRecentTiles = remember(playlists, albums) {
        val recentPlaylists = playlists.asReversed().map { pl ->
            LibraryItemTile(
                id = "pl_${pl.id}",
                title = pl.playlist.name,
                subtitle = if (pl.songCount > 0) "Playlist · ${pl.songCount} lagu" else "Playlist",
                thumbnailUrl = pl.thumbnails.firstOrNull(),
                route = "local_playlist/${pl.id}",
                deletablePlaylist = pl,
            )
        }
        val recentAlbums = albums.asReversed().map { alb ->
            LibraryItemTile(
                id = "alb_${alb.id}",
                title = alb.album.title,
                subtitle = alb.artists.joinToString(", ") { it.name }.ifBlank { "Album" },
                thumbnailUrl = alb.album.thumbnailUrl,
                route = "album/${alb.id}",
            )
        }
        recentPlaylists + recentAlbums
    }

    val quickTiles = remember(pinnedIds, allRecentTiles, favoriteTile) {
        val allById = buildMap {
            put(favoriteTile.id, favoriteTile)
            allRecentTiles.forEach { put(it.id, it) }
        }
        pinnedIds.mapNotNull { allById[it] }.take(MAX_PINNED_ITEMS)
    }

    // Keep Favorite Songs reachable in Recently Added if the user unpins it from the top grid.
    val recentlyAddedTiles = remember(pinnedIds, allRecentTiles, favoriteTile) {
        if (favoriteTile.id in pinnedIds) allRecentTiles else listOf(favoriteTile) + allRecentTiles
    }

    val togglePin: (LibraryItemTile) -> Unit = { tile ->
        val updated = if (tile.id in pinnedIds) {
            pinnedIds - tile.id
        } else if (pinnedIds.size >= MAX_PINNED_ITEMS) {
            Toast.makeText(
                context,
                "Pin penuh (maks $MAX_PINNED_ITEMS). Lepas pin salah satu item di atas dulu.",
                Toast.LENGTH_SHORT,
            ).show()
            pinnedIds
        } else {
            pinnedIds + tile.id
        }
        if (updated != pinnedIds) {
            pinnedIds = updated
            savePinnedIds(context, updated)
        }
    }

    val categories = remember {
        listOf(
            LibraryCategoryRow("Playlists", R.drawable.queue_music, filter = LibraryFilter.PLAYLISTS),
            LibraryCategoryRow("Albums", R.drawable.album, filter = LibraryFilter.ALBUMS),
            LibraryCategoryRow("Artists", R.drawable.artist, filter = LibraryFilter.ARTISTS),
            LibraryCategoryRow("Songs", R.drawable.music_note, filter = LibraryFilter.SONGS),
            LibraryCategoryRow("Downloaded", R.drawable.offline, route = "auto_playlist/downloaded"),
            LibraryCategoryRow("Podcasts", R.drawable.radio, filter = LibraryFilter.PODCASTS),
        )
    }

    val bgColor = if (isDark) Color.Black else Color.White
    val primaryText = if (isDark) Color.White else Color(0xFF111115)
    val secondaryText = if (isDark) Color(0xFF9E9EA8) else Color(0xFF6B6B74)
    val circleButtonBg = if (isDark) Color(0xFF1C1C22) else Color(0xFFF2F2F7)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
    val themeAccent = MaterialTheme.colorScheme.primary
    val bottomInsetPadding = maxOf(
        LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding(),
        WindowInsets.systemBars.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding(),
    )

    BackHandler(enabled = activeSection != null) {
        activeSectionName = null
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            initialTextFieldValue = null,
            allowSyncing = true,
        )
    }

    playlistPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { playlistPendingDelete = null },
            title = { Text("Hapus playlist?") },
            text = {
                Text("Playlist \"${target.playlist.name}\" akan dihapus dari Library kamu.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val idToUnpin = "pl_${target.id}"
                        database.query {
                            delete(target.playlist)
                        }
                        if (idToUnpin in pinnedIds) {
                            val updated = pinnedIds - idToUnpin
                            pinnedIds = updated
                            savePinnedIds(context, updated)
                        }
                        playlistPendingDelete = null
                    },
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { playlistPendingDelete = null }) {
                    Text("Batal")
                }
            },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        AnimatedContent(
            targetState = activeSection,
            transitionSpec = {
                fadeIn(tween(180)) togetherWith fadeOut(tween(140))
            },
            label = "librarySectionTransition",
            modifier = Modifier.fillMaxSize(),
        ) { section ->
            if (section == null) {
                LazyColumn(
                    contentPadding = PaddingValues(
                        bottom = bottomInsetPadding + 28.dp,
                    ),
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                ) {
                    // Header: bold "Library" + "..." button + Profile Avatar
                    item(key = "library_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 16.dp, top = 12.dp, bottom = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Library",
                                color = primaryText,
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-0.8).sp,
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box {
                                    val moreInteraction = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .applePressScale(moreInteraction, pressedScale = 0.92f)
                                            .clip(CircleShape)
                                            .background(circleButtonBg)
                                            .clickable(
                                                interactionSource = moreInteraction,
                                                indication = null,
                                            ) {
                                                showOverflowMenu = true
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.more_horiz),
                                            contentDescription = "Library options",
                                            tint = primaryText,
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }

                                    DropdownMenu(
                                        expanded = showOverflowMenu,
                                        onDismissRequest = { showOverflowMenu = false },
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("New Playlist") },
                                            leadingIcon = {
                                                Icon(
                                                    painter = painterResource(R.drawable.playlist_add),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                showCreatePlaylistDialog = true
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Monthly Replay") },
                                            leadingIcon = {
                                                Icon(
                                                    painter = painterResource(R.drawable.trending_up),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                navController.navigate("monthly_recap")
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Songfy Blend") },
                                            leadingIcon = {
                                                Icon(
                                                    painter = painterResource(R.drawable.group),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                navController.navigate("blend")
                                            },
                                        )
                                    }
                                }

                                val avatarInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .applePressScale(avatarInteraction, pressedScale = 0.92f)
                                        .clip(CircleShape)
                                        .background(circleButtonBg)
                                        .border(
                                            width = 0.75.dp,
                                            color = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f),
                                            shape = CircleShape,
                                        )
                                        .clickable(
                                            interactionSource = avatarInteraction,
                                            indication = null,
                                        ) {
                                            navController.navigate("account_cloud")
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val photoUrl = accountState.googleUser?.photoUrl
                                    if (!photoUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = photoUrl,
                                            contentDescription = "Account",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(
                                            painter = painterResource(R.drawable.person),
                                            contentDescription = "Account",
                                            tint = primaryText.copy(alpha = 0.85f),
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3x2 Pinned / Quick Access Grid (max 6 tiles, long-press to Pin/Unpin or Delete)
                    if (quickTiles.isNotEmpty()) {
                        item(key = "library_quick_grid") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                quickTiles.chunked(3).forEach { rowTiles ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        rowTiles.forEach { tile ->
                                            AppleLibraryGridTile(
                                                tile = tile,
                                                isPinned = tile.id in pinnedIds,
                                                isDark = isDark,
                                                primaryText = primaryText,
                                                favoriteAccent = themeAccent,
                                                onClick = { navController.navigate(tile.route) },
                                                onTogglePin = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    togglePin(tile)
                                                },
                                                onRequestDelete = tile.deletablePlaylist?.let { pl ->
                                                    { playlistPendingDelete = pl }
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        repeat(3 - rowTiles.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }

                    // Clean Monochrome Category Rows (matching Home, Search, and Settings)
                    items(
                        count = categories.size,
                        key = { idx -> "cat_${categories[idx].title}" },
                    ) { idx ->
                        val cat = categories[idx]
                        val rowInteraction = remember { MutableInteractionSource() }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = rowInteraction,
                                        indication = null,
                                    ) {
                                        if (cat.route != null) {
                                            navController.navigate(cat.route)
                                        } else if (cat.filter != null) {
                                            activeSectionName = cat.filter.name
                                        }
                                    }
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painter = painterResource(cat.iconRes),
                                    contentDescription = null,
                                    tint = primaryText.copy(alpha = 0.88f),
                                    modifier = Modifier.size(23.dp),
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = cat.title,
                                    color = primaryText,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = (-0.2).sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    painter = painterResource(R.drawable.navigate_next),
                                    contentDescription = null,
                                    tint = secondaryText.copy(alpha = 0.55f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            if (idx < categories.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 57.dp, end = 16.dp),
                                    thickness = 0.5.dp,
                                    color = dividerColor,
                                )
                            }
                        }
                    }

                    // Recently Added (2-column scrollable grid below category list)
                    if (recentlyAddedTiles.isNotEmpty()) {
                        item(key = "recently_added_header") {
                            Spacer(modifier = Modifier.height(26.dp))
                            Text(
                                text = "Recently Added",
                                color = primaryText,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        val rows = recentlyAddedTiles.chunked(2)
                        items(
                            count = rows.size,
                            key = { rowIdx -> "recent_row_${rows[rowIdx].joinToString("_") { it.id }}" },
                        ) { rowIdx ->
                            val pair = rows[rowIdx]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                pair.forEach { tile ->
                                    RecentlyAddedCard(
                                        tile = tile,
                                        isPinned = tile.id in pinnedIds,
                                        isDark = isDark,
                                        primaryText = primaryText,
                                        secondaryText = secondaryText,
                                        favoriteAccent = themeAccent,
                                        onClick = { navController.navigate(tile.route) },
                                        onTogglePin = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            togglePin(tile)
                                        },
                                        onRequestDelete = tile.deletablePlaylist?.let { pl ->
                                            { playlistPendingDelete = pl }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            } else {
                val sectionTitle = when (section) {
                    LibraryFilter.PLAYLISTS -> "Playlists"
                    LibraryFilter.ALBUMS -> "Albums"
                    LibraryFilter.ARTISTS -> "Artists"
                    LibraryFilter.SONGS -> "Songs"
                    LibraryFilter.PODCASTS -> "Podcasts"
                    LibraryFilter.LIBRARY -> "Library"
                }

                val subHeader = @Composable {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val backInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .applePressScale(backInteraction, pressedScale = 0.94f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    interactionSource = backInteraction,
                                    indication = null,
                                ) {
                                    activeSectionName = null
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.arrow_back),
                                contentDescription = "Back to Library",
                                tint = primaryText,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Library",
                                color = primaryText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = sectionTitle,
                            color = primaryText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                when (section) {
                    LibraryFilter.LIBRARY,
                    LibraryFilter.PLAYLISTS -> LibraryPlaylistsScreen(
                        navController = navController,
                        filterContent = subHeader,
                        viewType = playlistViewType,
                        onViewTypeChange = { playlistViewType = it },
                        showAutoPlaylists = false,
                    )
                    LibraryFilter.SONGS -> Column(modifier = Modifier.fillMaxSize()) {
                        subHeader()
                        Box(modifier = Modifier.weight(1f)) {
                            LibrarySongsScreen(
                                navController = navController,
                                onDeselect = { activeSectionName = null },
                            )
                        }
                    }
                    LibraryFilter.ALBUMS -> Column(modifier = Modifier.fillMaxSize()) {
                        subHeader()
                        Box(modifier = Modifier.weight(1f)) {
                            LibraryAlbumsScreen(
                                navController = navController,
                                onDeselect = { activeSectionName = null },
                            )
                        }
                    }
                    LibraryFilter.ARTISTS -> Column(modifier = Modifier.fillMaxSize()) {
                        subHeader()
                        Box(modifier = Modifier.weight(1f)) {
                            LibraryArtistsScreen(
                                navController = navController,
                                onDeselect = { activeSectionName = null },
                            )
                        }
                    }
                    LibraryFilter.PODCASTS -> Column(modifier = Modifier.fillMaxSize()) {
                        subHeader()
                        Box(modifier = Modifier.weight(1f)) {
                            LibraryPodcastsScreen(
                                navController = navController,
                                onDeselect = { activeSectionName = null },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppleLibraryGridTile(
    tile: LibraryItemTile,
    isPinned: Boolean,
    isDark: Boolean,
    primaryText: Color,
    favoriteAccent: Color,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onRequestDelete: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    var menuExpanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val tileSurface = if (tile.isFavoriteSongs) {
        if (isDark) Color(0xFFEBEBF0) else Color(0xFFF2F2F7)
    } else {
        if (isDark) Color(0xFF1C1C22) else Color(0xFFF2F2F7)
    }

    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .applePressScale(interaction, pressedScale = 0.96f)
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick,
                    onLongClick = { menuExpanded = true },
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(shape)
                    .background(tileSurface)
                    .border(
                        width = 0.5.dp,
                        color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
                        shape = shape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (tile.isFavoriteSongs) {
                    Icon(
                        painter = painterResource(R.drawable.star),
                        contentDescription = null,
                        tint = favoriteAccent,
                        modifier = Modifier.size(54.dp),
                    )
                } else if (!tile.thumbnailUrl.isNullOrBlank()) {
                    val request = remember(tile.thumbnailUrl) {
                        ImageRequest.Builder(context)
                            .data(tile.thumbnailUrl)
                            .size(300)
                            .crossfade(200)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = tile.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.music_note),
                        contentDescription = null,
                        tint = primaryText.copy(alpha = 0.50f),
                        modifier = Modifier.size(36.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = tile.title,
                color = primaryText,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        LibraryTileContextMenu(
            expanded = menuExpanded,
            isPinned = isPinned,
            onDismiss = { menuExpanded = false },
            onTogglePin = {
                menuExpanded = false
                onTogglePin()
            },
            onRequestDelete = onRequestDelete?.let { deleteAction ->
                {
                    menuExpanded = false
                    deleteAction()
                }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentlyAddedCard(
    tile: LibraryItemTile,
    isPinned: Boolean,
    isDark: Boolean,
    primaryText: Color,
    secondaryText: Color,
    favoriteAccent: Color,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onRequestDelete: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    var menuExpanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val tileSurface = if (tile.isFavoriteSongs) {
        if (isDark) Color(0xFFEBEBF0) else Color(0xFFF2F2F7)
    } else {
        if (isDark) Color(0xFF1C1C22) else Color(0xFFF2F2F7)
    }

    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .applePressScale(interaction, pressedScale = 0.97f)
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick,
                    onLongClick = { menuExpanded = true },
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(shape)
                    .background(tileSurface)
                    .border(
                        width = 0.5.dp,
                        color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
                        shape = shape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (tile.isFavoriteSongs) {
                    Icon(
                        painter = painterResource(R.drawable.star),
                        contentDescription = null,
                        tint = favoriteAccent,
                        modifier = Modifier.size(64.dp),
                    )
                } else if (!tile.thumbnailUrl.isNullOrBlank()) {
                    val request = remember(tile.thumbnailUrl) {
                        ImageRequest.Builder(context)
                            .data(tile.thumbnailUrl)
                            .size(360)
                            .crossfade(200)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = tile.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.music_note),
                        contentDescription = null,
                        tint = primaryText.copy(alpha = 0.45f),
                        modifier = Modifier.size(44.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(7.dp))

            Text(
                text = tile.title,
                color = primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = tile.subtitle,
                color = secondaryText,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        LibraryTileContextMenu(
            expanded = menuExpanded,
            isPinned = isPinned,
            onDismiss = { menuExpanded = false },
            onTogglePin = {
                menuExpanded = false
                onTogglePin()
            },
            onRequestDelete = onRequestDelete?.let { deleteAction ->
                {
                    menuExpanded = false
                    deleteAction()
                }
            },
        )
    }
}

@Composable
private fun LibraryTileContextMenu(
    expanded: Boolean,
    isPinned: Boolean,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onRequestDelete: (() -> Unit)?,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
    ) {
        DropdownMenuItem(
            text = { Text(if (isPinned) "Lepas pin" else "Pin ke atas") },
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_push_pin),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            },
            onClick = onTogglePin,
        )
        if (onRequestDelete != null) {
            DropdownMenuItem(
                text = { Text("Hapus playlist", color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.delete),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                },
                onClick = onRequestDelete,
            )
        }
    }
}
