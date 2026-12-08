/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.innertube.utils.YouTubeUrlParser
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalIsPlayerExpanded
import com.metrolist.music.LocalNavController
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.PauseSearchHistoryKey
import com.metrolist.music.constants.SearchSource
import com.metrolist.music.constants.SearchSourceKey
import com.metrolist.music.db.entities.SearchHistory
import com.metrolist.music.playback.queues.YouTubeQueue
import com.metrolist.music.ui.component.SongfyPullToRefreshBox
import com.metrolist.music.ui.component.applePressScale
import com.metrolist.music.ui.component.shimmer.ShimmerHost
import com.metrolist.music.ui.screens.account.AccountViewModel
import com.metrolist.music.utils.SearchRoutes
import com.metrolist.music.utils.rememberEnumPreference
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.viewmodels.MoodAndGenresViewModel
import com.songfy.ui.isSongfyDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

private data class BrowseCategoryPalette(
    val topStart: Color,
    val bottomEnd: Color,
)

private val AppleCategoryPalettes = listOf(
    BrowseCategoryPalette(Color(0xFFDF6893), Color(0xFFB73A69)), // Pop Rose
    BrowseCategoryPalette(Color(0xFFE0B43E), Color(0xFFA97B18)), // Hits Amber
    BrowseCategoryPalette(Color(0xFFD96E47), Color(0xFFA03B20)), // Rock Terracotta
    BrowseCategoryPalette(Color(0xFF8C1E2B), Color(0xFF470D14)), // Deep Crimson
    BrowseCategoryPalette(Color(0xFFE5394D), Color(0xFFA9192D)), // Radio Red
    BrowseCategoryPalette(Color(0xFF5283E8), Color(0xFF234B9E)), // Hip-Hop Cobalt
    BrowseCategoryPalette(Color(0xFF9C5D2D), Color(0xFF4E2B14)), // Warm Acoustic
    BrowseCategoryPalette(Color(0xFF3E6E5C), Color(0xFF1A3A30)), // Chill Emerald
    BrowseCategoryPalette(Color(0xFF6B3E6E), Color(0xFF33183A)), // Late Night Plum
    BrowseCategoryPalette(Color(0xFF46523C), Color(0xFF1F271A)), // Indie Olive
)

@Composable
fun SearchScreen(
    pureBlack: Boolean,
    savedStateHandle: SavedStateHandle,
    moodAndGenresViewModel: MoodAndGenresViewModel = hiltViewModel(),
    accountViewModel: AccountViewModel = hiltViewModel(),
) {
    val navController = LocalNavController.current
    val database = LocalDatabase.current
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val playerConnection = LocalPlayerConnection.current
    val isPlayerExpanded = LocalIsPlayerExpanded.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDark = isSongfyDarkTheme()

    val moodAndGenresList by moodAndGenresViewModel.moodAndGenres.collectAsStateWithLifecycle()
    val isRefreshing by moodAndGenresViewModel.isRefreshing.collectAsStateWithLifecycle()
    val categoryThumbnails by moodAndGenresViewModel.categoryThumbnails.collectAsStateWithLifecycle()
    val replayThumbnail by moodAndGenresViewModel.replayThumbnail.collectAsStateWithLifecycle()
    val chartsThumbnail by moodAndGenresViewModel.chartsThumbnail.collectAsStateWithLifecycle()
    val accountState by accountViewModel.state.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()

    val scrollToTopCount by savedStateHandle.getStateFlow("scrollToTopCount", 0).collectAsStateWithLifecycle(initialValue = 0)
    var lastHandledCount by rememberSaveable { mutableIntStateOf(0) }
    var isSearchMode by rememberSaveable { mutableStateOf(false) }
    var searchSource by rememberEnumPreference(SearchSourceKey, SearchSource.ONLINE)
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }
    val pauseSearchHistory by rememberPreference(PauseSearchHistoryKey, defaultValue = false)

    // Re-tapping Search tab scrolls to top or activates search input cleanly
    LaunchedEffect(scrollToTopCount) {
        if (scrollToTopCount > lastHandledCount) {
            lastHandledCount = scrollToTopCount
            if (!isSearchMode) {
                if (gridState.firstVisibleItemIndex > 0) {
                    gridState.animateScrollToItem(0)
                } else if (!isPlayerExpanded) {
                    isSearchMode = true
                }
            } else if (!isPlayerExpanded) {
                try {
                    focusRequester.requestFocus()
                    keyboardController?.show()
                } catch (_: Exception) {
                }
            }
        }
    }

    LaunchedEffect(isSearchMode) {
        if (isSearchMode && !isPlayerExpanded) {
            kotlinx.coroutines.delay(60)
            try {
                focusRequester.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) {
            }
        } else if (!isSearchMode) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    BackHandler(enabled = isSearchMode || query.text.isNotEmpty()) {
        query = TextFieldValue("")
        isSearchMode = false
    }

    fun handleSearch(searchQuery: String) {
        if (searchQuery.isEmpty()) return
        focusManager.clearFocus()
        keyboardController?.hide()

        when (val parsedUrl = YouTubeUrlParser.parse(searchQuery)) {
            is YouTubeUrlParser.ParsedUrl.Video -> {
                playerConnection?.playQueue(
                    YouTubeQueue(WatchEndpoint(videoId = parsedUrl.id)),
                )
            }
            is YouTubeUrlParser.ParsedUrl.Playlist -> {
                navController.navigate("online_playlist/${parsedUrl.id}")
            }
            is YouTubeUrlParser.ParsedUrl.Album -> {
                navController.navigate("album/MPREb_${parsedUrl.id}")
            }
            is YouTubeUrlParser.ParsedUrl.Artist -> {
                navController.navigate("artist/${parsedUrl.id}")
            }
            null -> {
                navController.navigate(SearchRoutes.resultRoute(searchQuery))
            }
        }

        if (!pauseSearchHistory) {
            coroutineScope.launch(Dispatchers.IO) {
                database.query { insert(SearchHistory(query = searchQuery)) }
            }
        }
    }

    val pageBg = if (pureBlack) Color.Black else if (isDark) Color(0xFF0A0A0D) else MaterialTheme.colorScheme.background
    val searchPillBg = if (isDark) Color(0xFF19191F) else MaterialTheme.colorScheme.surfaceContainerHigh
    val searchPillBorder = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)
    val primaryText = MaterialTheme.colorScheme.onSurface
    val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant

    val isIndonesian = Locale.getDefault().language == "in" || Locale.getDefault().language == "id"
    val searchHint = when (searchSource) {
        SearchSource.LOCAL -> stringResource(R.string.search_library)
        SearchSource.ONLINE -> if (isIndonesian) {
            stringResource(R.string.search_hint_online_id)
        } else {
            stringResource(R.string.search_hint_online)
        }
    }

    val bottomInsetPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
    val flattenedCategories = remember(moodAndGenresList) {
        moodAndGenresList
            ?.flatMap { it.items }
            ?.distinctBy { "${it.title}_${it.endpoint.browseId}_${it.endpoint.params}" }
            .orEmpty()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
            .statusBarsPadding(),
    ) {
        // Header: Apple Music bold "Search" title + circular Profile Avatar (hidden when typing for max results space)
        if (!isSearchMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.search),
                    color = primaryText,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.8).sp,
                )

                val avatarInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .applePressScale(avatarInteraction, pressedScale = 0.90f)
                        .clip(CircleShape)
                        .background(searchPillBg)
                        .border(0.75.dp, searchPillBorder, CircleShape)
                        .clickable(
                            interactionSource = avatarInteraction,
                            indication = null,
                        ) { navController.navigate("account_cloud") },
                    contentAlignment = Alignment.Center,
                ) {
                    val photoUrl = accountState.googleUser?.photoUrl
                    if (!photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = "Akun",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.person),
                            contentDescription = "Akun",
                            tint = primaryText,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Apple Music-inspired floating rounded search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = if (isSearchMode) 10.dp else 2.dp,
                    bottom = 10.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(searchPillBg)
                    .border(0.75.dp, searchPillBorder, RoundedCornerShape(24.dp))
                    .clickable(
                        enabled = !isSearchMode,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { isSearchMode = true }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isSearchMode) {
                    IconButton(
                        onClick = {
                            query = TextFieldValue("")
                            isSearchMode = false
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.arrow_back),
                            contentDescription = stringResource(R.string.dismiss),
                            tint = primaryText,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    Icon(
                        painter = painterResource(R.drawable.search),
                        contentDescription = null,
                        tint = secondaryText,
                        modifier = Modifier
                            .padding(start = 4.dp, end = 8.dp)
                            .size(20.dp),
                    )
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (isSearchMode) {
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                            textStyle = TextStyle(
                                color = primaryText,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            singleLine = true,
                            decorationBox = { innerTextField ->
                                if (query.text.isEmpty()) {
                                    Text(
                                        text = searchHint,
                                        color = secondaryText,
                                        fontSize = 15.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                innerTextField()
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { handleSearch(query.text) }),
                        )
                    } else {
                        Text(
                            text = searchHint,
                            color = secondaryText,
                            fontSize = 15.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (isSearchMode && query.text.isNotEmpty()) {
                    IconButton(
                        onClick = { query = TextFieldValue("") },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.close),
                            contentDescription = null,
                            tint = secondaryText,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // Online / Local source toggle
                IconButton(
                    onClick = {
                        searchSource = if (searchSource == SearchSource.ONLINE) {
                            SearchSource.LOCAL
                        } else {
                            SearchSource.ONLINE
                        }
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        painter = painterResource(
                            when (searchSource) {
                                SearchSource.LOCAL -> R.drawable.library_music
                                SearchSource.ONLINE -> R.drawable.language
                            },
                        ),
                        contentDescription = null,
                        tint = secondaryText,
                        modifier = Modifier.size(19.dp),
                    )
                }

                // Song Recognition (Mic) right inside the search pill like Apple Music
                IconButton(
                    onClick = { navController.navigate("recognition") },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.mic),
                        contentDescription = "Kenali Lagu",
                        tint = primaryText,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }

        // Main Content: Apple Music 2-column Browse Grid vs Active Search Suggestions
        AnimatedContent(
            targetState = isSearchMode,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
            label = "searchBrowseSwitch",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { searching ->
            if (searching) {
                when (searchSource) {
                    SearchSource.LOCAL -> {
                        LocalSearchScreen(
                            query = query.text,
                            onDismiss = {
                                query = TextFieldValue("")
                                isSearchMode = false
                            },
                            pureBlack = pureBlack,
                        )
                    }

                    SearchSource.ONLINE -> {
                        OnlineSearchScreen(
                            query = query.text,
                            onQueryChange = { query = it },
                            onSearch = { handleSearch(it) },
                            onDismiss = { },
                            pureBlack = pureBlack,
                        )
                    }
                }
            } else {
                SongfyPullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = moodAndGenresViewModel::refresh,
                    topPadding = 10.dp,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = bottomInsetPadding + 24.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                    // Featured Row: Replay (Apple Music sunrise gradient) & Charts
                    item(key = "featured_replay") {
                        AppleBrowseCard(
                            title = "Replay",
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFF4B942),
                                    Color(0xFFE97BA4),
                                    Color(0xFF7B6DF6),
                                    Color(0xFF66D3E8),
                                ),
                                start = Offset(0f, 0f),
                                end = Offset(520f, 340f),
                            ),
                            fadeColor = Color(0xFFE97BA4),
                            thumbnailUrl = replayThumbnail,
                            accentIcon = R.drawable.trending_up,
                            onClick = { navController.navigate("monthly_recap") },
                        )
                    }

                    item(key = "featured_charts") {
                        AppleBrowseCard(
                            title = "Charts",
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFFD63649), Color(0xFF741422)),
                                start = Offset(0f, 0f),
                                end = Offset(420f, 320f),
                            ),
                            fadeColor = Color(0xFFB32537),
                            thumbnailUrl = chartsThumbnail,
                            accentIcon = R.drawable.music_note,
                            onClick = { navController.navigate("charts_screen") },
                        )
                    }

                    if (moodAndGenresList == null) {
                        // Loading shimmer placeholders (8 tiles in 2-column grid)
                        items(8, key = { "shimmer_$it" }) {
                            ShimmerHost {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(110.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(searchPillBg),
                                )
                            }
                        }
                    } else if (flattenedCategories.isEmpty()) {
                        item(span = { GridItemSpan(2) }, key = "empty_categories") {
                            Text(
                                text = "Ketuk kolom pencarian di atas untuk mulai mencari lagu, artis, atau album.",
                                color = secondaryText,
                                fontSize = 13.5.sp,
                                modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp),
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = flattenedCategories,
                            key = { idx, item -> "cat_${idx}_${item.endpoint.browseId}_${item.endpoint.params}" },
                        ) { index, item ->
                            val fallback = AppleCategoryPalettes[index % AppleCategoryPalettes.size]
                            val stripe = if (item.stripeColor != 0L) Color(item.stripeColor) else null
                            val fadeBase = stripe?.copy(alpha = 0.94f) ?: fallback.topStart
                            val cardBrush = if (stripe != null) {
                                Brush.linearGradient(
                                    colors = listOf(
                                        stripe.copy(alpha = 0.96f),
                                        Color(
                                            red = (stripe.red * 0.56f).coerceIn(0f, 1f),
                                            green = (stripe.green * 0.56f).coerceIn(0f, 1f),
                                            blue = (stripe.blue * 0.56f).coerceIn(0f, 1f),
                                            alpha = 1f,
                                        ),
                                    ),
                                    start = Offset(0f, 0f),
                                    end = Offset(440f, 320f),
                                )
                            } else {
                                Brush.linearGradient(
                                    colors = listOf(fallback.topStart, fallback.bottomEnd),
                                    start = Offset(0f, 0f),
                                    end = Offset(440f, 320f),
                                )
                            }
                            val thumbUrl = categoryThumbnails[MoodAndGenresViewModel.categoryCacheKey(item)]

                            AppleBrowseCard(
                                title = item.title,
                                brush = cardBrush,
                                fadeColor = fadeBase,
                                thumbnailUrl = thumbUrl,
                                accentIcon = null,
                                onClick = {
                                    navController.navigate(
                                        "youtube_browse/${item.endpoint.browseId}?params=${item.endpoint.params}",
                                    )
                                },
                            )
                        }
                    }
                }
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, isPlayerExpanded) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (isPlayerExpanded) {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (isPlayerExpanded) {
            keyboardController?.hide()
            focusManager.clearFocus()
        }
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

@Composable
private fun AppleBrowseCard(
    title: String,
    brush: Brush,
    fadeColor: Color,
    thumbnailUrl: String?,
    accentIcon: Int?,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .applePressScale(interaction, pressedScale = 0.96f)
            .clip(shape)
            .background(brush)
            .border(0.5.dp, Color.White.copy(alpha = 0.14f), shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
    ) {
        if (!thumbnailUrl.isNullOrBlank()) {
            val request = remember(thumbnailUrl) {
                ImageRequest.Builder(context)
                    .data(thumbnailUrl)
                    .size(320)
                    .crossfade(220)
                    .build()
            }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.70f)
                    .align(Alignment.CenterEnd),
            ) {
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // Smoothly blend the left edge of the artwork into the category color
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0.0f to fadeColor,
                                0.28f to fadeColor.copy(alpha = 0.72f),
                                0.65f to Color.Transparent,
                            ),
                        ),
                )
            }
        } else {
            // Subtle editorial top-right studio highlight while thumbnail is absent
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(340f, 40f),
                            radius = 260f,
                        ),
                    ),
            )

            if (accentIcon != null) {
                Icon(
                    painter = painterResource(accentIcon),
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.22f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(44.dp),
                )
            }
        }

        // Bottom readability scrim so white bold label always passes WCAG AA contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.45f to Color.Black.copy(alpha = 0.10f),
                        1.0f to Color.Black.copy(alpha = 0.56f),
                    ),
                ),
        )

        Text(
            text = title,
            color = Color.White,
            fontSize = 16.5.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 13.dp, vertical = 12.dp),
        )
    }
}
