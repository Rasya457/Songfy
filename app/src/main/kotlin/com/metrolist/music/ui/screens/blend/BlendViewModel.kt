/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.blend

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.music.db.MusicDatabase
import com.metrolist.music.db.entities.PlaylistEntity
import com.metrolist.music.db.entities.PlaylistSongMap
import com.metrolist.music.db.entities.SongEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.YearMonth
import javax.inject.Inject

data class BlendUiState(
    val displayName: String = "You",
    val mySnapshot: BlendSnapshot? = null,
    val myCode: String = "",
    val partnerCodeInput: String = "",
    val blendResult: BlendResult? = null,
    val isLoading: Boolean = true,
    val isBlending: Boolean = false,
    val savedPlaylistName: String? = null,
    val error: String? = null,
)

@HiltViewModel
class BlendViewModel @Inject constructor(
    private val database: MusicDatabase,
) : ViewModel() {

    private val _state = MutableStateFlow(BlendUiState())
    val state: StateFlow<BlendUiState> = _state.asStateFlow()

    init {
        loadMyTaste()
    }

    private fun loadMyTaste() {
        viewModelScope.launch(Dispatchers.IO) {
            val now = LocalDateTime.now()
            val last30 = now.minusDays(30)

            var songs = runCatching {
                database.mostPlayedSongsStats(fromTimeStamp = last30, limit = 20, toTimeStamp = now).first()
            }.getOrDefault(emptyList())

            if (songs.size < 5) {
                songs = runCatching {
                    database.mostPlayedSongsStats(
                        fromTimeStamp = LocalDateTime.of(2020, 1, 1, 0, 0),
                        limit = 20,
                        toTimeStamp = now,
                    ).first()
                }.getOrDefault(emptyList())
            }

            val artists = runCatching {
                database.mostPlayedArtists(fromTimeStamp = last30, limit = 10, toTimeStamp = now).first()
            }.getOrDefault(emptyList()).ifEmpty {
                runCatching {
                    database.mostPlayedArtists(
                        fromTimeStamp = LocalDateTime.of(2020, 1, 1, 0, 0),
                        limit = 10,
                        toTimeStamp = now,
                    ).first()
                }.getOrDefault(emptyList())
            }

            val tracks = songs.map { s ->
                BlendTrack(
                    id = s.id,
                    t = s.title,
                    a = s.artists.joinToString { it.name }.ifBlank { s.artistName.orEmpty() },
                    img = s.thumbnailUrl,
                )
            }
            val artistNames = artists.map { it.artist.name }
            val name = _state.value.displayName
            val snapshot = BlendSnapshot(
                name = name,
                month = YearMonth.now().toString(),
                songs = tracks,
                artists = artistNames,
            )
            val code = BlendCodec.encode(snapshot)
            _state.update {
                it.copy(
                    mySnapshot = snapshot,
                    myCode = code,
                    isLoading = false,
                )
            }
        }
    }

    fun updateDisplayName(name: String) {
        val currentSnap = _state.value.mySnapshot
        if (currentSnap != null) {
            val updated = currentSnap.copy(name = name.ifBlank { "You" })
            _state.update {
                it.copy(
                    displayName = name,
                    mySnapshot = updated,
                    myCode = BlendCodec.encode(updated),
                )
            }
        } else {
            _state.update { it.copy(displayName = name) }
        }
    }

    fun updatePartnerCode(code: String) {
        _state.update { it.copy(partnerCodeInput = code, error = null) }
    }

    fun createBlend() {
        val mine = _state.value.mySnapshot ?: return
        val input = _state.value.partnerCodeInput.trim()
        if (input.isBlank()) {
            _state.update { it.copy(error = "Tempel kode Blend temanmu terlebih dahulu.") }
            return
        }

        val decoded = BlendCodec.decode(input)
        val partner = decoded.getOrElse {
            _state.update { it.copy(error = "Kode Blend tidak valid. Pastikan seluruh kode SONGFY-BLEND:... tersalin.") }
            return
        }

        _state.update { it.copy(isBlending = true, error = null, savedPlaylistName = null) }

        viewModelScope.launch(Dispatchers.IO) {
            // Fetch bridge/discovery songs via YouTube.related using top seeds from both users
            val seedIds = listOfNotNull(
                mine.songs.firstOrNull()?.id,
                partner.songs.firstOrNull()?.id,
            ).distinct()

            val bridgeTracks = mutableListOf<BlendTrack>()
            for (seedId in seedIds) {
                runCatching {
                    val nextRes = YouTube.next(WatchEndpoint(videoId = seedId)).getOrNull()
                    val relatedEndpoint = nextRes?.relatedEndpoint
                    if (relatedEndpoint != null) {
                        val related = YouTube.related(relatedEndpoint).getOrNull()
                        related?.songs?.take(3)?.forEach { songItem: SongItem ->
                            bridgeTracks.add(
                                BlendTrack(
                                    id = songItem.id,
                                    t = songItem.title,
                                    a = songItem.artists.joinToString { it.name },
                                    img = songItem.thumbnail,
                                ),
                            )
                        }
                    }
                }
            }

            val result = BlendCodec.computeBlend(mine, partner, bridgeTracks)
            _state.update {
                it.copy(
                    blendResult = result,
                    isBlending = false,
                )
            }
        }
    }

    fun saveBlendAsPlaylist(onSaved: (String) -> Unit) {
        val result = _state.value.blendResult ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val playlistName = "Blend · ${result.myName} + ${result.partnerName}"
            val playlist = PlaylistEntity(
                name = playlistName,
                thumbnailUrl = result.tracks.firstOrNull()?.track?.img,
            )
            database.transaction {
                insert(playlist)
                result.tracks.forEachIndexed { idx, item ->
                    val existing = getSongByIdBlocking(item.track.id)
                    if (existing == null) {
                        insert(
                            SongEntity(
                                id = item.track.id,
                                title = item.track.t,
                                thumbnailUrl = item.track.img,
                            ),
                        )
                    }
                    insert(
                        PlaylistSongMap(
                            playlistId = playlist.id,
                            songId = item.track.id,
                            position = idx,
                        ),
                    )
                }
            }
            _state.update { it.copy(savedPlaylistName = playlistName) }
            withContext(Dispatchers.Main) {
                onSaved(playlistName)
            }
        }
    }
}
