package com.metrolist.music.ui.screens.account

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.metrolist.innertube.YouTube
import com.metrolist.music.constants.AccountChannelHandleKey
import com.metrolist.music.constants.AccountEmailKey
import com.metrolist.music.constants.AccountImageUrlKey
import com.metrolist.music.constants.AccountNameKey
import com.metrolist.music.constants.DataSyncIdKey
import com.metrolist.music.constants.HasCompletedAuthOnboardingKey
import com.metrolist.music.constants.InnerTubeCookieKey
import com.metrolist.music.constants.VisitorDataKey
import com.metrolist.music.db.MusicDatabase
import com.metrolist.music.utils.SyncUtils
import com.metrolist.music.utils.dataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@Immutable
data class AccountCloudUiState(
    val googleUser: CloudUserProfile? = null,
    val localLikedCount: Int = 0,
    val localPlaylistsCount: Int = 0,
    val isYtmLoggedIn: Boolean = false,
    val ytmAccountName: String = "",
    val ytmAccountEmail: String = "",
    val ytmAccountHandle: String = "",
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
    val error: String? = null,
)

@HiltViewModel
class AccountViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val database: MusicDatabase,
    private val syncUtils: SyncUtils,
) : ViewModel() {

    private val _state = MutableStateFlow(AccountCloudUiState())
    val state: StateFlow<AccountCloudUiState> = _state.asStateFlow()

    private var hasFetchedMissingProfile = false

    init {
        viewModelScope.launch {
            combine(
                database.likedSongsCount(),
                database.playlistsByNameAsc(),
            ) { likedCount, playlists ->
                likedCount to playlists.size
            }.collect { (liked, plCount) ->
                _state.update { it.copy(localLikedCount = liked, localPlaylistsCount = plCount) }
            }
        }

        viewModelScope.launch {
            appContext.dataStore.data.collect { prefs ->
                val cookie = prefs[InnerTubeCookieKey].orEmpty()
                val loggedIn = cookie.contains("SAPISID")
                val name = prefs[AccountNameKey].orEmpty()
                val email = prefs[AccountEmailKey].orEmpty()
                val handle = prefs[AccountChannelHandleKey].orEmpty()
                val photoUrl = prefs[AccountImageUrlKey]?.takeIf { it.isNotBlank() }

                val unifiedProfile = if (loggedIn) {
                    CloudUserProfile(
                        uid = email.ifBlank { handle.ifBlank { name } },
                        displayName = name.ifBlank { email.substringBefore("@").ifBlank { "Akun Google" } },
                        email = email.ifBlank { handle },
                        photoUrl = photoUrl,
                    )
                } else {
                    null
                }

                _state.update {
                    it.copy(
                        googleUser = unifiedProfile,
                        isYtmLoggedIn = loggedIn,
                        ytmAccountName = name,
                        ytmAccountEmail = email,
                        ytmAccountHandle = handle,
                    )
                }

                if (loggedIn && photoUrl == null && !hasFetchedMissingProfile) {
                    hasFetchedMissingProfile = true
                    refreshAccountProfile()
                }
                if (!loggedIn) {
                    hasFetchedMissingProfile = false
                }
            }
        }
    }

    private fun refreshAccountProfile() {
        viewModelScope.launch(Dispatchers.IO) {
            val info = YouTube.accountInfo().getOrNull() ?: return@launch
            appContext.dataStore.edit { prefs ->
                info.name.takeIf { it.isNotBlank() }?.let { prefs[AccountNameKey] = it }
                info.email?.takeIf { it.isNotBlank() }?.let { prefs[AccountEmailKey] = it }
                info.channelHandle?.takeIf { it.isNotBlank() }?.let { prefs[AccountChannelHandleKey] = it }
                info.thumbnailUrl?.takeIf { it.isNotBlank() }?.let { prefs[AccountImageUrlKey] = it }
            }
        }
    }

    fun completeOnboardingAsGuest(onDone: () -> Unit) {
        viewModelScope.launch {
            appContext.dataStore.edit { it[HasCompletedAuthOnboardingKey] = true }
            onDone()
        }
    }

    fun syncNow() {
        if (!_state.value.isYtmLoggedIn || _state.value.isSyncing) return
        viewModelScope.launch {
            _state.update { it.copy(isSyncing = true, error = null, statusMessage = null) }
            try {
                withContext(Dispatchers.IO) {
                    val prefs = appContext.dataStore.data.first()
                    val cookie = prefs[InnerTubeCookieKey].orEmpty()
                    if (cookie.isNotBlank()) {
                        YouTube.cookie = cookie
                        YouTube.useLoginForBrowse = true
                    }
                    prefs[DataSyncIdKey]?.takeIf { it.isNotBlank() }?.let { YouTube.dataSyncId = it }
                    prefs[VisitorDataKey]?.takeIf { it.isNotBlank() }?.let { YouTube.visitorData = it }

                    syncUtils.performFullSyncSuspend()
                    val info = YouTube.accountInfo().getOrNull()
                    if (info != null) {
                        appContext.dataStore.edit { editPrefs ->
                            info.name.takeIf { it.isNotBlank() }?.let { editPrefs[AccountNameKey] = it }
                            info.email?.takeIf { it.isNotBlank() }?.let { editPrefs[AccountEmailKey] = it }
                            info.channelHandle?.takeIf { it.isNotBlank() }?.let { editPrefs[AccountChannelHandleKey] = it }
                            info.thumbnailUrl?.takeIf { it.isNotBlank() }?.let { editPrefs[AccountImageUrlKey] = it }
                        }
                    }
                }
                _state.update {
                    it.copy(
                        isSyncing = false,
                        statusMessage = "Sinkronisasi playlist & pustaka YouTube Music selesai.",
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSyncing = false,
                        error = e.localizedMessage ?: "Gagal menyinkronkan dengan YouTube Music.",
                    )
                }
            }
        }
    }

    fun signOutAccount() {
        if (_state.value.isSyncing) return
        viewModelScope.launch {
            _state.update { it.copy(isSyncing = true, error = null, statusMessage = null) }
            try {
                appContext.dataStore.edit { prefs ->
                    prefs.remove(InnerTubeCookieKey)
                    prefs.remove(AccountNameKey)
                    prefs.remove(AccountEmailKey)
                    prefs.remove(AccountChannelHandleKey)
                    prefs.remove(AccountImageUrlKey)
                    prefs.remove(DataSyncIdKey)
                    prefs.remove(VisitorDataKey)
                }
                YouTube.cookie = null
                YouTube.dataSyncId = null
                YouTube.visitorData = null
                YouTube.useLoginForBrowse = false

                runCatching { FirebaseAuth.getInstance().signOut() }

                withContext(Dispatchers.Main) {
                    runCatching {
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.removeAllCookies(null)
                        cookieManager.flush()
                        WebStorage.getInstance().deleteAllData()
                    }
                }

                syncUtils.clearAllLibraryData()
                appContext
                    .getSharedPreferences("library_pins_prefs", Context.MODE_PRIVATE)
                    .edit()
                    .remove("pinned_ids_csv")
                    .apply()

                _state.update {
                    it.copy(
                        googleUser = null,
                        isYtmLoggedIn = false,
                        ytmAccountName = "",
                        ytmAccountEmail = "",
                        ytmAccountHandle = "",
                        isSyncing = false,
                        statusMessage = "Keluar dari akun Google. Semua playlist & pustaka akun telah dikosongkan.",
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isSyncing = false,
                        error = e.localizedMessage ?: "Gagal keluar dari akun.",
                    )
                }
            }
        }
    }
}
