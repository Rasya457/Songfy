package com.metrolist.music.ui.screens.account

import android.app.Activity
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.innertube.YouTube
import com.metrolist.music.constants.AccountChannelHandleKey
import com.metrolist.music.constants.AccountEmailKey
import com.metrolist.music.constants.AccountNameKey
import com.metrolist.music.constants.DataSyncIdKey
import com.metrolist.music.constants.HasCompletedAuthOnboardingKey
import com.metrolist.music.constants.InnerTubeCookieKey
import com.metrolist.music.constants.VisitorDataKey
import com.metrolist.music.db.MusicDatabase
import com.metrolist.music.utils.dataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@Immutable
data class AccountCloudUiState(
    val googleUser: CloudUserProfile? = null,
    val cloudSummary: CloudBackupSummary? = null,
    val localLikedCount: Int = 0,
    val localPlaylistsCount: Int = 0,
    val isYtmLoggedIn: Boolean = false,
    val ytmAccountName: String = "",
    val ytmAccountEmail: String = "",
    val isSigningIn: Boolean = false,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
    val error: String? = null,
)

@HiltViewModel
class AccountViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val repository: CloudAccountRepository,
    private val database: MusicDatabase,
) : ViewModel() {

    private val _state = MutableStateFlow(AccountCloudUiState(googleUser = repository.getCurrentUser()))
    val state: StateFlow<AccountCloudUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeAuthUser().collect { user ->
                _state.update { it.copy(googleUser = user, error = null) }
                if (user != null) {
                    refreshCloudSummary(user.uid)
                } else {
                    _state.update { it.copy(cloudSummary = null) }
                }
            }
        }

        viewModelScope.launch {
            combine(
                database.likedSongsCount(),
                database.playlistsByNameAsc(),
            ) { likedCount, playlists ->
                val localPlCount = playlists.count { it.playlist.browseId == null || it.playlist.isLocal }
                likedCount to localPlCount
            }.collect { (liked, localPl) ->
                _state.update { it.copy(localLikedCount = liked, localPlaylistsCount = localPl) }
            }
        }

        viewModelScope.launch {
            appContext.dataStore.data.collect { prefs ->
                val cookie = prefs[InnerTubeCookieKey].orEmpty()
                val loggedIn = cookie.contains("SAPISID")
                _state.update {
                    it.copy(
                        isYtmLoggedIn = loggedIn,
                        ytmAccountName = prefs[AccountNameKey].orEmpty(),
                        ytmAccountEmail = prefs[AccountEmailKey].orEmpty(),
                    )
                }
            }
        }
    }

    private fun refreshCloudSummary(uid: String) {
        viewModelScope.launch {
            repository.fetchCloudSummary(uid).onSuccess { summary ->
                _state.update { it.copy(cloudSummary = summary) }
            }
        }
    }

    fun completeOnboardingAsGuest(onDone: () -> Unit) {
        viewModelScope.launch {
            appContext.dataStore.edit { it[HasCompletedAuthOnboardingKey] = true }
            onDone()
        }
    }

    /**
     * Registers or signs in with Google. If local Guest data exists, migrates it automatically to the Google cloud account.
     */
    fun signInWithGoogle(
        activity: Activity,
        autoMigrateGuestData: Boolean = true,
        onSuccess: (() -> Unit)? = null,
    ) {
        if (_state.value.isSigningIn) return
        viewModelScope.launch {
            _state.update { it.copy(isSigningIn = true, error = null, statusMessage = null) }
            when (val result = repository.signInWithGoogle(activity)) {
                is CloudSignInResult.Success -> {
                    appContext.dataStore.edit { it[HasCompletedAuthOnboardingKey] = true }
                    val user = result.user
                    _state.update { it.copy(isSigningIn = false, googleUser = user) }
                    val hasGuestData = _state.value.localLikedCount > 0 || _state.value.localPlaylistsCount > 0
                    if (autoMigrateGuestData && hasGuestData) {
                        backupNow(isAutoMigration = true)
                    } else {
                        refreshCloudSummary(user.uid)
                    }
                    onSuccess?.invoke()
                }

                is CloudSignInResult.Cancelled -> {
                    _state.update { it.copy(isSigningIn = false) }
                }

                is CloudSignInResult.Error -> {
                    _state.update { it.copy(isSigningIn = false, error = result.message) }
                }
            }
        }
    }

    fun backupNow(isAutoMigration: Boolean = false) {
        val user = _state.value.googleUser ?: return
        if (_state.value.isSyncing) return
        viewModelScope.launch {
            _state.update { it.copy(isSyncing = true, error = null, statusMessage = null) }
            repository.backupLocalLibraryToCloud(user)
                .onSuccess { summary ->
                    val prefix = if (isAutoMigration) "Data Guest berhasil disimpan ke akun Google" else "Backup selesai"
                    _state.update {
                        it.copy(
                            isSyncing = false,
                            cloudSummary = summary,
                            statusMessage = "$prefix: ${summary.likedSongsCount} lagu, ${summary.playlistsCount} playlist.",
                        )
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            isSyncing = false,
                            error = formatError(err),
                        )
                    }
                }
        }
    }

    fun restoreNow() {
        val user = _state.value.googleUser ?: return
        if (_state.value.isSyncing) return
        viewModelScope.launch {
            _state.update { it.copy(isSyncing = true, error = null, statusMessage = null) }
            repository.restoreCloudLibraryToLocal(user)
                .onSuccess { (songs, playlists) ->
                    val msg = if (songs == 0 && playlists == 0) {
                        "Semua lagu & playlist cloud sudah ada di perangkat ini."
                    } else {
                        "Berhasil memulihkan $songs lagu & $playlists playlist ke perangkat."
                    }
                    _state.update { it.copy(isSyncing = false, statusMessage = msg) }
                }
                .onFailure { err ->
                    _state.update { it.copy(isSyncing = false, error = formatError(err)) }
                }
        }
    }

    fun signOutGoogle(activity: Activity?) {
        viewModelScope.launch {
            repository.signOut(activity)
            _state.update { it.copy(statusMessage = "Keluar dari akun Google. Kamu sekarang di mode Guest.") }
        }
    }

    fun logoutYouTubeMusic() {
        viewModelScope.launch {
            appContext.dataStore.edit { prefs ->
                prefs.remove(InnerTubeCookieKey)
                prefs.remove(AccountNameKey)
                prefs.remove(AccountEmailKey)
                prefs.remove(AccountChannelHandleKey)
                prefs.remove(DataSyncIdKey)
                prefs.remove(VisitorDataKey)
            }
            YouTube.cookie = null
            YouTube.dataSyncId = null
            YouTube.visitorData = null
            YouTube.useLoginForBrowse = false
            withContext(Dispatchers.Main) {
                runCatching {
                    val cookieManager = CookieManager.getInstance()
                    cookieManager.removeAllCookies(null)
                    cookieManager.flush()
                    WebStorage.getInstance().deleteAllData()
                }
            }
            _state.update {
                it.copy(
                    isYtmLoggedIn = false,
                    ytmAccountName = "",
                    ytmAccountEmail = "",
                    statusMessage = "Akun YouTube Music berhasil diputuskan.",
                )
            }
        }
    }

    private fun formatError(err: Throwable): String {
        val raw = err.localizedMessage.orEmpty()
        return if (raw.contains("PERMISSION_DENIED", ignoreCase = true)) {
            "Akses Firestore ditolak. Pastikan Firestore Rules mengizinkan user membaca/menulis dokumennya sendiri."
        } else if (raw.isNotBlank()) {
            raw
        } else {
            "Gagal terhubung ke cloud."
        }
    }
}
