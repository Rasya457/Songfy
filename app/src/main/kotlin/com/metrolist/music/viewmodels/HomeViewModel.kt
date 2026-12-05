/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.AlbumItem
import com.metrolist.innertube.models.Artist
import com.metrolist.innertube.models.ArtistItem
import com.metrolist.innertube.models.PlaylistItem
import com.metrolist.innertube.models.SongItem
import kotlinx.coroutines.flow.combine
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.innertube.models.BrowseEndpoint
import com.metrolist.innertube.models.YTItem
import com.metrolist.innertube.models.filterExplicit
import com.metrolist.innertube.models.filterVideoSongs
import com.metrolist.innertube.models.filterYoutubeShorts
import com.metrolist.innertube.pages.ExplorePage
import com.metrolist.innertube.pages.HomePage
import com.metrolist.music.constants.HideExplicitKey
import com.metrolist.music.constants.HideVideoSongsKey
import com.metrolist.music.constants.HideYoutubeShortsKey
import com.metrolist.music.constants.QuickPicks
import com.metrolist.music.constants.QuickPicksKey
import com.metrolist.music.constants.ShowWrappedCardKey
import com.metrolist.music.constants.WrappedSeenKey
import com.metrolist.music.db.MusicDatabase
import com.metrolist.music.db.entities.Album
import com.metrolist.music.db.entities.LocalItem
import com.metrolist.music.db.entities.Song
import com.metrolist.music.db.entities.SpeedDialItem
import com.metrolist.music.extensions.filterVideoSongs
import com.metrolist.music.extensions.toEnum
import com.metrolist.music.models.SimilarRecommendation
import com.metrolist.music.ui.screens.wrapped.WrappedAudioService
import com.metrolist.music.ui.screens.wrapped.WrappedManager
import com.metrolist.music.utils.NetworkConnectivityObserver
import com.metrolist.music.utils.SyncUtils
import com.metrolist.music.utils.dataStore
import com.metrolist.music.utils.safeDataStoreEdit
import com.metrolist.music.utils.get
import com.metrolist.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import kotlin.random.Random

data class DailyDiscoverItem(
    val seed: Song,
    val recommendation: YTItem,
    val relatedEndpoint: BrowseEndpoint?
)

data class CommunityPlaylistItem(
    val playlist: PlaylistItem,
    val songs: List<SongItem>
)

internal fun buildSpeedDialItems(
    pinned: List<YTItem>,
    keepListening: List<YTItem>,
    quickPicks: List<YTItem>,
    home: List<YTItem>,
): List<YTItem> {
    // Prioritize personal listening history & quick picks; only backfill with YouTube home items if needed
    val personal = mutableListOf<YTItem>()
    val maxPersonal = maxOf(keepListening.size, quickPicks.size)
    for (i in 0 until maxPersonal) {
        if (i < keepListening.size) personal.add(keepListening[i])
        if (i < quickPicks.size) personal.add(quickPicks[i])
    }
    return (pinned + personal + home)
        .distinctBy { it.id }
        .take(27)
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext val context: Context,
    val database: MusicDatabase,
    val wrappedManager: WrappedManager,
    private val wrappedAudioService: WrappedAudioService,
    private val networkConnectivity: NetworkConnectivityObserver,
) : ViewModel() {
    val isRefreshing = MutableStateFlow(false)
    val isLoading = MutableStateFlow(false)
    val isRandomizing = MutableStateFlow(false)

    private val quickPicksEnum = context.dataStore.data.map {
        it[QuickPicksKey].toEnum(QuickPicks.QUICK_PICKS)
    }.distinctUntilChanged()

    val quickPicks = MutableStateFlow<List<Song>?>(null)
    val dailyDiscover = MutableStateFlow<List<DailyDiscoverItem>?>(null)
    val forgottenFavorites = MutableStateFlow<List<Song>?>(null)
    val keepListening = MutableStateFlow<List<LocalItem>?>(null)
    val similarRecommendations = MutableStateFlow<List<SimilarRecommendation>?>(null)
    val homePage = MutableStateFlow<HomePage?>(null)
    val explorePage = MutableStateFlow<ExplorePage?>(null)
    val communityPlaylists = MutableStateFlow<List<CommunityPlaylistItem>?>(null)
    val selectedChip = MutableStateFlow<HomePage.Chip?>(null)
    private val previousHomePage = MutableStateFlow<HomePage?>(null)

    // Official API data for podcast sections
    val savedPodcastShows = MutableStateFlow<List<com.metrolist.innertube.models.PodcastItem>>(emptyList())
    val episodesForLater = MutableStateFlow<List<SongItem>>(emptyList())

    val allLocalItems = MutableStateFlow<List<LocalItem>>(emptyList())
    val allYtItems = MutableStateFlow<List<YTItem>>(emptyList())

    val pinnedSpeedDialItems: StateFlow<List<SpeedDialItem>> =
        database.speedDialDao.getAll()
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val speedDialItems: StateFlow<List<YTItem>> =
        combine(
            pinnedSpeedDialItems,
            keepListening,
            quickPicks,
            homePage,
        ) { pinned, keepListening, quick, home ->
            buildSpeedDialItems(
                pinned = pinned.map { it.toYTItem() },
                keepListening =
                    keepListening.orEmpty().mapNotNull { item ->
                        when (item) {
                            is Song ->
                                SongItem(
                                    id = item.id,
                                    title = item.title,
                                    artists = item.artists.map { Artist(name = it.name, id = it.id) },
                                    thumbnail = item.thumbnailUrl ?: "",
                                )

                            is Album ->
                                AlbumItem(
                                    browseId = item.id,
                                    playlistId = item.album.playlistId ?: "",
                                    title = item.title,
                                    artists = item.artists.map { Artist(name = it.name, id = it.id) },
                                    year = item.album.year,
                                    thumbnail = item.thumbnailUrl ?: "",
                                )

                            is com.metrolist.music.db.entities.Artist ->
                                ArtistItem(
                                    id = item.id,
                                    title = item.title,
                                    thumbnail = item.thumbnailUrl,
                                    shuffleEndpoint = null,
                                    radioEndpoint = null,
                                )

                            else -> null
                        }
                    },
                quickPicks =
                    quick.orEmpty().map { song ->
                        SongItem(
                            id = song.id,
                            title = song.title,
                            artists = song.artists.map { Artist(name = it.name, id = it.id) },
                            thumbnail = song.thumbnailUrl ?: "",
                        )
                    },
                home = home?.sections.orEmpty().flatMap { it.items },
            )
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    suspend fun getRandomItem(): YTItem? {
        try {
            isRandomizing.value = true
            // Visual feedback for the animation
            kotlinx.coroutines.delay(1000)

            val userSongs = mutableListOf<YTItem>()
            val otherSources = mutableListOf<YTItem>()

            quickPicks.value?.let { songs ->
                userSongs.addAll(songs.map { song ->
                    SongItem(
                        id = song.id,
                        title = song.title,
                        artists = song.artists.map { Artist(name = it.name, id = it.id) },
                        thumbnail = song.thumbnailUrl ?: "",
                        explicit = false
                    )
                })
            }

            keepListening.value?.let { items ->
                items.forEach { item ->
                    when (item) {
                        is Song -> userSongs.add(SongItem(
                            id = item.id,
                            title = item.title,
                            artists = item.artists.map { Artist(name = it.name, id = it.id) },
                            thumbnail = item.thumbnailUrl ?: "",
                            explicit = false
                        ))
                        is Album -> otherSources.add(AlbumItem(
                            browseId = item.id,
                            playlistId = item.album.playlistId ?: "",
                            title = item.title,
                            artists = item.artists.map { Artist(name = it.name, id = it.id) },
                            year = item.album.year,
                            thumbnail = item.thumbnailUrl ?: ""
                        ))
                        is com.metrolist.music.db.entities.Artist -> otherSources.add(ArtistItem(
                            id = item.id,
                            title = item.title,
                            thumbnail = item.thumbnailUrl,
                            shuffleEndpoint = null,
                            radioEndpoint = null
                        ))
                        else -> {}
                    }
                }
            }

            otherSources.addAll(allYtItems.value)

            // Probability: 80% User Songs, 20% Other Sources
            val item = if (userSongs.isNotEmpty() && (otherSources.isEmpty() || Random.nextFloat() < 0.8f)) {
                userSongs.distinctBy { it.id }.shuffled().firstOrNull()
            } else {
                otherSources.distinctBy { it.id }.shuffled().firstOrNull()
            } ?: userSongs.firstOrNull() ?: otherSources.firstOrNull()

            return item
        } finally {
            isRandomizing.value = false
        }
    }

	val showWrappedCard: StateFlow<Boolean> = context.dataStore.data.map { prefs ->
        val showWrappedPref = prefs[ShowWrappedCardKey] ?: false
        val seen = prefs[WrappedSeenKey] ?: false
        val isBeforeDate = LocalDate.now().isBefore(LocalDate.of(2026, 2, 1))

        isBeforeDate && (!seen || showWrappedPref)
    }.stateIn(viewModelScope, SharingStarted.Lazily, false)

    val wrappedSeen: StateFlow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[WrappedSeenKey] ?: false
    }.stateIn(viewModelScope, SharingStarted.Lazily, false)

    fun markWrappedAsSeen() {
        viewModelScope.launch(Dispatchers.IO) {
            context.safeDataStoreEdit {
                it[WrappedSeenKey] = true
            }
        }
    }
    private suspend fun getDailyDiscover(hideVideoSongs: Boolean = false) {
        val seeds = database.randomLikedSongs(5).first()
        if (seeds.isEmpty()) return

        // Use a synchronized list to collect results safely from concurrent coroutines
        val items = java.util.Collections.synchronizedList(mutableListOf<DailyDiscoverItem>())

        supervisorScope {
            seeds.map { seed ->
                launch(Dispatchers.IO) {
                    withTimeoutOrNull(8_000L) {
                        val endpoint = YouTube.next(WatchEndpoint(videoId = seed.id)).getOrNull()?.relatedEndpoint
                        if (endpoint != null) {
                            YouTube.related(endpoint).onSuccess { page ->
                                val recommendations = page.songs
                                    .filter { item ->
                                        if (hideVideoSongs && item.isVideoSong) return@filter false
                                        if (item.explicit) return@filter false
                                        true
                                    }
                                    .shuffled()

                                val recommendation = recommendations.firstOrNull { rec ->
                                    rec.id != seed.id
                                }

                                if (recommendation != null) {
                                    items.add(
                                        DailyDiscoverItem(
                                            seed = seed,
                                            recommendation = recommendation,
                                            relatedEndpoint = endpoint
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }.forEach { it.join() }
        }

        // Final deduplication just in case multiple seeds recommended the same song
        dailyDiscover.value = items.toList().distinctBy { it.recommendation.id }.shuffled()
    }

    private suspend fun getQuickPicks(
        hideVideoSongs: Boolean = false,
        prefetchedForgotten: List<Song>? = null,
        prefetchedRelatedPage: com.metrolist.innertube.pages.RelatedPage? = null,
    ) {
        when (quickPicksEnum.first()) {
            QuickPicks.QUICK_PICKS -> {
                val relatedSongs = database.quickPicks().first().filterVideoSongs(hideVideoSongs)
                val forgotten = (prefetchedForgotten ?: database.forgottenFavorites().first().filterVideoSongs(hideVideoSongs)).take(8)

                // Get similar songs from YouTube based on recent listening
                val recentSong = database.latestEvent().first()?.song
                val ytSimilarSongs = mutableListOf<Song>()

                if (recentSong != null) {
                    if (database.hasRelatedSongs(recentSong.id)) {
                        ytSimilarSongs.addAll(
                            database.getRelatedSongs(recentSong.id).first()
                                .filterVideoSongs(hideVideoSongs)
                                .take(10)
                        )
                    }
                    val relatedPage = prefetchedRelatedPage ?: run {
                        val endpoint = YouTube.next(WatchEndpoint(videoId = recentSong.id)).getOrNull()?.relatedEndpoint
                        if (endpoint != null) YouTube.related(endpoint).getOrNull() else null
                    }
                    if (relatedPage != null) {
                        val ytSongIds = relatedPage.songs.take(10).map { it.id }
                        if (ytSongIds.isNotEmpty()) {
                            val localSongsById = database.getSongsByIds(ytSongIds).associateBy { it.id }
                            ytSongIds.forEach { id ->
                                localSongsById[id]?.let { localSong ->
                                    if (!hideVideoSongs || !localSong.song.isVideo) {
                                        ytSimilarSongs.add(localSong)
                                    }
                                }
                            }
                        }
                    }
                }

                // Combine sources with Hybrid Recommendation (Content-Based + Collaborative + Diversity)
                val topArtistWeights = database.mostPlayedArtists(LocalDateTime.now().minusWeeks(4), limit = 15)
                    .first()
                    .mapIndexed { index, artist -> artist.id to (1.5f - index * 0.08f).coerceAtLeast(0.25f) }
                    .toMap()

                val combined = rankQuickPicksHybrid(
                    localRelated = relatedSongs,
                    forgottenFavorites = forgotten,
                    collaborativeSongs = ytSimilarSongs,
                    artistWeights = topArtistWeights,
                )

                quickPicks.value = combined.ifEmpty { relatedSongs.shuffled().take(20) }
            }
            QuickPicks.LAST_LISTEN -> {
                val song = database.latestEvent().first()?.song
                if (song != null && database.hasRelatedSongs(song.id)) {
                    quickPicks.value = database.getRelatedSongs(song.id).first().filterVideoSongs(hideVideoSongs).shuffled().take(20)
                }
            }
        }
    }

    /**
     * Hybrid Recommendation reranker combining:
     * 1. Content-Based affinity (top artists, liked/library status, play time)
     * 2. Collaborative signal (songs from YouTube Music `related` endpoint)
     * 3. Diversity penalty per artist + light exploration jitter
     */
    private fun rankQuickPicksHybrid(
        localRelated: List<Song>,
        forgottenFavorites: List<Song>,
        collaborativeSongs: List<Song>,
        artistWeights: Map<String, Float>,
        limit: Int = 20,
    ): List<Song> {
        val collaborativeIds = collaborativeSongs.mapTo(HashSet()) { it.id }
        val forgottenIds = forgottenFavorites.mapTo(HashSet()) { it.id }
        val candidates = (localRelated + forgottenFavorites + collaborativeSongs).distinctBy { it.id }
        if (candidates.isEmpty()) return emptyList()

        val baseScores = candidates.associate { song ->
            var score = 0f
            // Content-Based: artist affinity + liked/library + play duration
            val artistAffinity = song.artists.maxOfOrNull { artistWeights[it.id] ?: 0f } ?: 0f
            score += artistAffinity * 2.0f
            if (song.song.liked) score += 2.2f
            if (song.song.inLibrary != null) score += 0.9f
            val minutesPlayed = (song.song.totalPlayTime / 60_000f).coerceAtLeast(0f)
            score += kotlin.math.ln(minutesPlayed + 1f).coerceAtMost(2.0f)

            // Collaborative & Rediscovery signals
            if (song.id in collaborativeIds) score += 2.4f
            if (song.id in forgottenIds) score += 1.4f

            // Light exploration jitter so each refresh feels fresh
            score += kotlin.random.Random.nextFloat() * 0.9f
            song.id to score
        }

        // Greedy selection with per-artist diversity penalty
        val remaining = candidates.toMutableList()
        val selected = mutableListOf<Song>()
        val artistCounts = HashMap<String, Int>()

        while (selected.size < limit && remaining.isNotEmpty()) {
            val best = remaining.maxByOrNull { song ->
                val primaryArtistId = song.artists.firstOrNull()?.id
                val repeats = if (primaryArtistId != null) artistCounts[primaryArtistId] ?: 0 else 0
                (baseScores[song.id] ?: 0f) - repeats * 1.6f
            } ?: break

            remaining.remove(best)
            selected.add(best)
            best.artists.firstOrNull()?.id?.let { artistId ->
                artistCounts[artistId] = (artistCounts[artistId] ?: 0) + 1
            }
        }
        return selected
    }

    private suspend fun load() {
        isLoading.value = true
        val prefs = context.dataStore.data.first()
        val hideExplicit = prefs[HideExplicitKey] ?: false
        val hideVideoSongs = prefs[HideVideoSongsKey] ?: false
        val hideYoutubeShorts = prefs[HideYoutubeShortsKey] ?: false
        val fromTimeStamp = LocalDateTime.now().minusWeeks(2)

        // Phase 1: Load essential sections in parallel — local DB (fast) + YouTube home page.
        // isLoading is set to false as soon as all Phase 1 tasks complete so the UI appears quickly.
        supervisorScope {
            val forgottenDeferred = async(Dispatchers.IO) {
                database.forgottenFavorites().first().filterVideoSongs(hideVideoSongs)
            }

            launch(Dispatchers.IO) {
                val forgotten = forgottenDeferred.await()
                forgottenFavorites.value = forgotten.shuffled().take(20)
            }

            launch(Dispatchers.IO) {
                getQuickPicks(hideVideoSongs, prefetchedForgotten = forgottenDeferred.await())
            }

            launch(Dispatchers.IO) {
                val songs = database.mostPlayedSongs(fromTimeStamp = fromTimeStamp, limit = 15, offset = 5, toTimeStamp = LocalDateTime.now()).first()
                    .filterVideoSongs(hideVideoSongs).shuffled().take(10)
                val albums = database.mostPlayedAlbums(fromTimeStamp, limit = 8, offset = 2).first()
                    .filter { it.album.thumbnailUrl != null }.shuffled().take(5)
                val artists = database.mostPlayedArtists(fromTimeStamp).first()
                    .filter { it.artist.isYouTubeArtist && it.artist.thumbnailUrl != null }.shuffled().take(5)
                keepListening.value = (songs + albums + artists).shuffled()
            }

            launch(Dispatchers.IO) {
                YouTube.home().onSuccess { page ->
                    homePage.value = page.copy(
                        sections = page.sections.mapNotNull { section ->
                            if (section.isCommunitySection()) return@mapNotNull null
                            val filtered = section.items
                                .filterOutNulls()
                                .filterExplicit(hideExplicit)
                                .filterVideoSongs(hideVideoSongs)
                                .filterYoutubeShorts(hideYoutubeShorts)
                            if (filtered.isEmpty()) null else section.copy(items = filtered)
                        }
                    )
                }.onFailure { reportException(it) }
            }
        }

        allLocalItems.value = (quickPicks.value.orEmpty() + forgottenFavorites.value.orEmpty() + keepListening.value.orEmpty())
            .filter { it is Song || it is Album }
        communityPlaylists.value = emptyList()
        isLoading.value = false

        // Phase 2: Heavy multi-request operations — defer briefly so initial UI entry stays smooth,
        // and parallelize with bounded concurrency + timeouts so one slow endpoint never blocks the rest.
        viewModelScope.launch(Dispatchers.IO) {
            delay(500)
            supervisorScope {
                launch {
                    try {
                        getDailyDiscover(hideVideoSongs)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        reportException(e)
                    }
                }

                launch {
                    try {
                        YouTube.explore().onSuccess { page ->
                            explorePage.value = page.copy(
                                newReleaseAlbums = page.newReleaseAlbums.filterOutNulls().filterExplicit(hideExplicit),
                                moodAndGenres = page.moodAndGenres.filterOutNulls()
                            )
                        }.onFailure { reportException(it) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        reportException(e)
                    }
                }

                launch {
                    try {
                        val limiter = Semaphore(4)
                        val artistSeeds = database.mostPlayedArtists(fromTimeStamp, limit = 15).first()
                            .filter { it.artist.isYouTubeArtist }
                            .shuffled().take(4)
                        val songSeeds = database.mostPlayedSongs(fromTimeStamp = fromTimeStamp, limit = 15, offset = 0, toTimeStamp = LocalDateTime.now()).first()
                            .filter { it.album != null }
                            .shuffled().take(3)
                        val albumSeeds = database.mostPlayedAlbums(fromTimeStamp, limit = 10).first()
                            .filter { it.album.thumbnailUrl != null }
                            .shuffled().take(2)

                        val (artistRecommendations, songRecommendations, albumRecommendations) = supervisorScope {
                            val artistJobs = artistSeeds.map { artist ->
                                async {
                                    limiter.withPermit {
                                        withTimeoutOrNull(8_000L) {
                                            val items = mutableListOf<YTItem>()
                                            YouTube.artist(artist.id).onSuccess { page ->
                                                page.sections.takeLast(3).forEach { section -> items += section.items }
                                            }
                                            val filtered = items
                                                .distinctBy { item -> item.id }
                                                .filterExplicit(hideExplicit)
                                                .filterVideoSongs(hideVideoSongs)
                                                .shuffled().take(12)
                                            if (filtered.isEmpty()) null else SimilarRecommendation(title = artist, items = filtered)
                                        }
                                    }
                                }
                            }

                            val songJobs = songSeeds.map { song ->
                                async {
                                    limiter.withPermit {
                                        withTimeoutOrNull(8_000L) {
                                            val endpoint = YouTube.next(WatchEndpoint(videoId = song.id)).getOrNull()?.relatedEndpoint
                                                ?: return@withTimeoutOrNull null
                                            val page = YouTube.related(endpoint).getOrNull() ?: return@withTimeoutOrNull null
                                            val filtered = (page.songs.shuffled().take(10) +
                                                    page.albums.shuffled().take(5) +
                                                    page.artists.shuffled().take(3) +
                                                    page.playlists.shuffled().take(3))
                                                .distinctBy { it.id }
                                                .filterExplicit(hideExplicit)
                                                .filterVideoSongs(hideVideoSongs)
                                                .shuffled()
                                            if (filtered.isEmpty()) null else SimilarRecommendation(title = song, items = filtered)
                                        }
                                    }
                                }
                            }

                            val albumJobs = albumSeeds.map { album ->
                                async {
                                    limiter.withPermit {
                                        withTimeoutOrNull(8_000L) {
                                            val items = mutableListOf<YTItem>()
                                            YouTube.album(album.id).onSuccess { page ->
                                                page.otherVersions.let { items += it }
                                            }
                                            album.artists.firstOrNull()?.id?.let { artistId ->
                                                YouTube.artist(artistId).onSuccess { page ->
                                                    page.sections.lastOrNull()?.items?.let { items += it }
                                                }
                                            }
                                            val filtered = items
                                                .distinctBy { it.id }
                                                .filterExplicit(hideExplicit)
                                                .filterVideoSongs(hideVideoSongs)
                                                .shuffled().take(10)
                                            if (filtered.isEmpty()) null else SimilarRecommendation(title = album, items = filtered)
                                        }
                                    }
                                }
                            }

                            Triple(
                                artistJobs.awaitAll().filterNotNull(),
                                songJobs.awaitAll().filterNotNull(),
                                albumJobs.awaitAll().filterNotNull(),
                            )
                        }

                        similarRecommendations.value = (artistRecommendations + songRecommendations + albumRecommendations).shuffled()
                        allYtItems.value = similarRecommendations.value?.flatMap { it.items }.orEmpty() +
                            homePage.value?.sections?.flatMap { it.items }.orEmpty()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        reportException(e)
                    }
                }
            }
        }
    }

    private val _isLoadingMore = MutableStateFlow(false)
    fun loadMoreYouTubeItems(continuation: String?) {
        if (continuation == null || !_isLoadingMore.compareAndSet(false, true)) return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val prefs = context.dataStore.data.first()
                val hideExplicit = prefs[HideExplicitKey] ?: false
                val hideVideoSongs = prefs[HideVideoSongsKey] ?: false
                val hideYoutubeShorts = prefs[HideYoutubeShortsKey] ?: false
                val nextSections = YouTube.home(continuation).getOrNull() ?: return@launch

                // Filter only the NEW sections before appending instead of re-filtering existing sections
                val filteredNewSections = nextSections.sections.mapNotNull { section ->
                    if (section.isCommunitySection()) return@mapNotNull null
                    val filteredItems = section.items
                        .filterOutNulls()
                        .filterExplicit(hideExplicit)
                        .filterVideoSongs(hideVideoSongs)
                        .filterYoutubeShorts(hideYoutubeShorts)
                    if (filteredItems.isEmpty()) null else section.copy(items = filteredItems)
                }

                homePage.value = nextSections.copy(
                    chips = homePage.value?.chips,
                    sections = homePage.value?.sections.orEmpty() + filteredNewSections,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportException(e)
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    fun toggleChip(chip: HomePage.Chip?) {
        if (chip == null || chip == selectedChip.value && previousHomePage.value != null) {
            homePage.value = previousHomePage.value
            previousHomePage.value = null
            selectedChip.value = null
            return
        }

        if (selectedChip.value == null) {
            previousHomePage.value = homePage.value
        }

        viewModelScope.launch(Dispatchers.IO) {
            val prefs = context.dataStore.data.first()
            val hideExplicit = prefs[HideExplicitKey] ?: false
            val hideVideoSongs = prefs[HideVideoSongsKey] ?: false
            val hideYoutubeShorts = prefs[HideYoutubeShortsKey] ?: false
            val nextSections = YouTube.home(params = chip.endpoint?.params).getOrNull() ?: return@launch

            homePage.value = nextSections.copy(
                chips = homePage.value?.chips,
                sections = nextSections.sections.mapNotNull { section ->
                    if (section.isCommunitySection()) return@mapNotNull null
                    val filtered = section.items.filterOutNulls().filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs).filterYoutubeShorts(hideYoutubeShorts)
                    if (filtered.isEmpty()) null else section.copy(items = filtered)
                }
            )
            selectedChip.value = chip

            // Fetch podcast-specific data when podcasts chip is selected
            if (chip.title.contains("Podcast", ignoreCase = true)) {
                fetchPodcastData()
            }
        }
    }

    private suspend fun fetchPodcastData() {
        // Fetch saved podcast shows from official API
        YouTube.savedPodcastShows().onSuccess { shows ->
            savedPodcastShows.value = shows.filterOutNulls()
        }.onFailure {
            reportException(it)
        }

        // Fetch episodes for later from official API
        YouTube.episodesForLater().onSuccess { episodes ->
            episodesForLater.value = episodes.filterOutNulls()
        }.onFailure {
            reportException(it)
        }
    }

    private fun HomePage.Section.isCommunitySection(): Boolean {
        val text = "$title ${label.orEmpty()}".lowercase()
        return text.contains("community") || text.contains("komunitas")
    }

    /**
     * Safely filters out null items from a list whose type says non-null
     * but may contain nulls at runtime due to JSON parsing.
     */
    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> List<T>.filterOutNulls(): List<T> =
        (this as List<T?>).filterNotNull()

    fun refresh() {
        if (!isRefreshing.compareAndSet(false, true)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // If a chip is selected, reload the chip's content instead of the default home
                val currentChip = selectedChip.value
                if (currentChip != null) {
                    val prefs = context.dataStore.data.first()
                    val hideExplicit = prefs[HideExplicitKey] ?: false
                    val hideVideoSongs = prefs[HideVideoSongsKey] ?: false
                    val hideYoutubeShorts = prefs[HideYoutubeShortsKey] ?: false
                    val nextSections = YouTube.home(params = currentChip.endpoint?.params).getOrNull()
                    if (nextSections != null) {
                        homePage.value = nextSections.copy(
                            chips = homePage.value?.chips,
                            sections = nextSections.sections.mapNotNull { section ->
                                if (section.isCommunitySection()) return@mapNotNull null
                                val filtered = section.items.filterOutNulls().filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs).filterYoutubeShorts(hideYoutubeShorts)
                                if (filtered.isEmpty()) null else section.copy(items = filtered)
                            }
                        )
                    }
                } else {
                    load()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportException(e)
            } finally {
                isRefreshing.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        wrappedManager.dispose()
    }

    init {
        var wasOffline = !networkConnectivity.networkStatus.value
        viewModelScope.launch(Dispatchers.IO) {
            networkConnectivity.networkStatus.collect { isConnected ->
                if (!isConnected) {
                    wasOffline = true
                } else if (wasOffline) {
                    wasOffline = false
                    refresh()
                }
            }
        }

        // Reactively adapt Quick Picks & Similar Recommendations to newly played songs (debounced to ignore rapid skips)
        viewModelScope.launch(Dispatchers.IO) {
            var initialized = false
            database.latestEvent()
                .map { it?.song }
                .distinctUntilChanged { old, new -> old?.id == new?.id }
                .collectLatest { recentSong ->
                    if (!initialized) {
                        initialized = true
                        return@collectLatest
                    }
                    val song = recentSong ?: return@collectLatest
                    delay(12_000L)
                    if (!isHomeDataLoaded || selectedChip.value != null) return@collectLatest

                    val prefs = context.dataStore.data.first()
                    val hideExplicit = prefs[HideExplicitKey] ?: false
                    val hideVideoSongs = prefs[HideVideoSongsKey] ?: false

                    // Share a single YouTube.next + YouTube.related round-trip between Quick Picks & Similar Recommendations
                    val relatedPage = runCatching {
                        val endpoint = YouTube.next(WatchEndpoint(videoId = song.id)).getOrNull()?.relatedEndpoint
                        if (endpoint != null) YouTube.related(endpoint).getOrNull() else null
                    }.getOrNull()

                    runCatching { getQuickPicks(hideVideoSongs, prefetchedRelatedPage = relatedPage) }

                    if (relatedPage == null) return@collectLatest

                    val items = (relatedPage.songs.take(10) +
                            relatedPage.albums.take(4) +
                            relatedPage.artists.take(2) +
                            relatedPage.playlists.take(2))
                        .distinctBy { it.id }
                        .filter { it.id != song.id }
                        .filterExplicit(hideExplicit)
                        .filterVideoSongs(hideVideoSongs)

                    if (items.isNotEmpty()) {
                        val freshRec = SimilarRecommendation(title = song, items = items)
                        val existing = similarRecommendations.value.orEmpty()
                            .filterNot { it.title.id == song.id }
                        similarRecommendations.value = (listOf(freshRec) + existing).take(8)
                    }
                }
        }

        // Prepare wrapped data in background
        viewModelScope.launch(Dispatchers.IO) {
            showWrappedCard.collect { shouldShow ->
                if (shouldShow && !wrappedManager.state.value.isDataReady) {
                    try {
                        wrappedManager.prepare()
                        val state = wrappedManager.state.first { it.isDataReady }
                        val trackMap = state.trackMap
                        if (trackMap.isNotEmpty()) {
                            val firstTrackId = trackMap.entries.first().value
                            wrappedAudioService.prepareTrack(firstTrackId)
                        }
                    } catch (e: Exception) {
                        reportException(e)
                    }
                }
            }
        }
    }

    @Volatile
    private var isHomeDataLoaded = false

    fun loadHomeData() {
        if (isHomeDataLoaded) return
        isHomeDataLoaded = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                load()
            } catch (e: CancellationException) {
                isHomeDataLoaded = false
                throw e
            } catch (e: Exception) {
                isHomeDataLoaded = false
                Timber.e(e, "Failed to load home data")
            }
        }
    }
}
