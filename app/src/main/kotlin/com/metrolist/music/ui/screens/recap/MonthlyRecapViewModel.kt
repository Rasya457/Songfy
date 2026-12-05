/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.recap

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.music.db.MusicDatabase
import com.metrolist.music.db.entities.Artist
import com.metrolist.music.db.entities.SongWithStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

@Immutable
data class MonthlyRecapState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val availableMonths: List<YearMonth> = listOf(YearMonth.now()),
    val topSongs: List<SongWithStats> = emptyList(),
    val topArtists: List<Artist> = emptyList(),
    val totalMinutes: Long = 0L,
    val totalPlays: Int = 0,
    val vibeTitle: String = "Sound Explorer",
    val vibeSubtitle: String = "Keep listening to build your monthly vibe",
    val isLoading: Boolean = true,
) {
    val monthLabel: String
        get() = selectedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
}

@HiltViewModel
class MonthlyRecapViewModel @Inject constructor(
    private val database: MusicDatabase,
) : ViewModel() {

    private val _state = MutableStateFlow(MonthlyRecapState())
    val state: StateFlow<MonthlyRecapState> = _state.asStateFlow()

    init {
        loadAvailableMonths()
        loadMonth(YearMonth.now())
    }

    private fun loadAvailableMonths() {
        viewModelScope.launch(Dispatchers.IO) {
            val now = YearMonth.now()
            val firstTs = runCatching { database.firstEvent().first()?.event?.timestamp }.getOrNull()
            val earliest = if (firstTs != null) YearMonth.from(firstTs) else now
            val months = buildList {
                var cursor = now
                var count = 0
                while (!cursor.isBefore(earliest) && count < 12) {
                    add(cursor)
                    cursor = cursor.minusMonths(1)
                    count++
                }
            }.ifEmpty { listOf(now) }
            _state.update { it.copy(availableMonths = months) }
        }
    }

    fun selectMonth(month: YearMonth) {
        if (month == _state.value.selectedMonth && !_state.value.isLoading) return
        _state.update { it.copy(selectedMonth = month, isLoading = true) }
        loadMonth(month)
    }

    private fun loadMonth(month: YearMonth) {
        viewModelScope.launch(Dispatchers.IO) {
            val from: LocalDateTime = month.atDay(1).atStartOfDay()
            val to: LocalDateTime = month.atEndOfMonth().atTime(23, 59, 59)

            val songs = runCatching {
                database.mostPlayedSongsStats(
                    fromTimeStamp = from,
                    limit = 20,
                    toTimeStamp = to,
                ).first()
            }.getOrDefault(emptyList())

            val artists = runCatching {
                database.mostPlayedArtists(
                    fromTimeStamp = from,
                    limit = 5,
                    toTimeStamp = to,
                ).first()
            }.getOrDefault(emptyList())

            val totalMs = songs.sumOf { it.timeListened ?: 0L }
            val totalMinutes = totalMs / 60_000L
            val totalPlays = songs.sumOf { it.songCountListened }

            val topPlayShare = if (totalPlays > 0 && songs.isNotEmpty()) {
                songs.first().songCountListened.toFloat() / totalPlays.toFloat()
            } else 0f

            val (vibeTitle, vibeSubtitle) = when {
                songs.isEmpty() -> "Fresh Canvas" to "Belum ada lagu yang diputar di bulan ini"
                topPlayShare >= 0.35f -> "Loyal Repeater" to "Kalau sudah suka satu lagu, bisa diputar terus tanpa bosan"
                totalMinutes >= 1000L -> "Deep Listener" to "Musik selalu menemani hampir sepanjang bulanmu"
                artists.size >= 5 -> "Genre Explorer" to "Suka menjelajah banyak artis dan suasana berbeda"
                else -> "Chill Curator" to "Pilihan lagu yang santai dan pas menemani harimu"
            }

            _state.update {
                it.copy(
                    selectedMonth = month,
                    topSongs = songs.take(10),
                    topArtists = artists,
                    totalMinutes = totalMinutes,
                    totalPlays = totalPlays,
                    vibeTitle = vibeTitle,
                    vibeSubtitle = vibeSubtitle,
                    isLoading = false,
                )
            }
        }
    }
}
