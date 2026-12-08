package com.metrolist.music.ui.screens.account

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.metrolist.music.db.MusicDatabase
import com.metrolist.music.db.entities.ArtistEntity
import com.metrolist.music.db.entities.PlaylistEntity
import com.metrolist.music.db.entities.PlaylistSongMap
import com.metrolist.music.db.entities.SongArtistMap
import com.metrolist.music.db.entities.SongEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Immutable
data class CloudUserProfile(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
)

@Immutable
data class CloudBackupSummary(
    val lastBackupAt: Long = 0L,
    val likedSongsCount: Int = 0,
    val playlistsCount: Int = 0,
)

sealed interface CloudSignInResult {
    data class Success(val user: CloudUserProfile) : CloudSignInResult
    data object Cancelled : CloudSignInResult
    data class Error(val message: String) : CloudSignInResult
}

sealed interface CloudSignOutResult {
    data class Success(
        val syncedBeforeLogout: Boolean,
        val clearedPlaylistsCount: Int,
    ) : CloudSignOutResult

    data class SyncFailedNeedsConfirmation(
        val errorMessage: String,
    ) : CloudSignOutResult
}

@Singleton
class CloudAccountRepository @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val database: MusicDatabase,
) {
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val autoSyncStarted = AtomicBoolean(false)
    private val isSuppressingAutoSync = AtomicBoolean(false)

    private val isFirebaseReady: Boolean
        get() = runCatching {
            FirebaseApp.getApps(appContext).isNotEmpty() || FirebaseApp.initializeApp(appContext) != null
        }.getOrDefault(false)

    private val auth: FirebaseAuth?
        get() = if (isFirebaseReady) FirebaseAuth.getInstance() else null

    private val firestore: FirebaseFirestore?
        get() = if (isFirebaseReady) FirebaseFirestore.getInstance() else null

    /**
     * Starts a single debounced Room observer that automatically syncs local playlists & liked songs
     * to Firestore whenever a signed-in Google user makes changes, while avoiding redundant writes.
     */
    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    fun startAutoSync() {
        if (!autoSyncStarted.compareAndSet(false, true)) return
        syncScope.launch {
            observeAuthUser()
                .distinctUntilChanged { old, new -> old?.uid == new?.uid }
                .flatMapLatest { user ->
                    if (user == null) {
                        emptyFlow()
                    } else {
                        combine(
                            database.playlistsByNameAsc(),
                            database.likedSongsCount(),
                        ) { playlists, likedCount ->
                            val localSignature = playlists
                                .filter { it.playlist.browseId == null || it.playlist.isLocal }
                                .map { pl ->
                                    "${pl.playlist.id}:${pl.playlist.name}:${pl.songCount}:${pl.playlist.lastUpdateTime}:${pl.playlist.thumbnailUrl}"
                                }
                            likedCount to localSignature
                        }
                            .distinctUntilChanged()
                            .drop(1) // Skip initial snapshot on login/app start
                            .debounce(AUTO_SYNC_DEBOUNCE_MS)
                            .map { user }
                    }
                }
                .collect { user ->
                    if (isSuppressingAutoSync.get()) return@collect
                    if (getCurrentUser()?.uid != user.uid) return@collect
                    backupLocalLibraryToCloud(user)
                        .onFailure { err ->
                            Timber.w(err, "[CLOUD_SYNC] Debounced auto-sync failed")
                        }
                }
        }
    }

    fun observeAuthUser(): Flow<CloudUserProfile?> = callbackFlow {
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val listener = FirebaseAuth.AuthStateListener { fa ->
            trySend(fa.currentUser?.toProfile())
        }
        firebaseAuth.addAuthStateListener(listener)
        trySend(firebaseAuth.currentUser?.toProfile())
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    fun getCurrentUser(): CloudUserProfile? = auth?.currentUser?.toProfile()

    private fun resolveWebClientId(context: Context): String {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId != 0) {
            val value = runCatching { context.getString(resId) }.getOrNull()
            if (!value.isNullOrBlank()) return value
        }
        return FALLBACK_WEB_CLIENT_ID
    }

    suspend fun signInWithGoogle(activity: Activity): CloudSignInResult {
        val firebaseAuth = auth
            ?: return CloudSignInResult.Error("Firebase belum terinisialisasi di build ini.")
        return try {
            val webClientId = resolveWebClientId(activity)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val credentialManager = CredentialManager.create(activity)
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential

            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val authResult = firebaseAuth.signInWithCredential(firebaseCred).await()
                val profile = authResult.user?.toProfile()
                    ?: return CloudSignInResult.Error("Gagal membaca profil akun Google.")
                CloudSignInResult.Success(profile)
            } else {
                CloudSignInResult.Error("Tipe kredensial Google tidak dikenali.")
            }
        } catch (_: GetCredentialCancellationException) {
            CloudSignInResult.Cancelled
        } catch (_: NoCredentialException) {
            CloudSignInResult.Error("Tidak ada akun Google aktif di perangkat ini.")
        } catch (t: Throwable) {
            val msg = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Gagal masuk dengan Google."
            CloudSignInResult.Error(msg)
        }
    }

    /**
     * Restores the signed-in Google account's cloud playlists/liked songs immediately after login.
     * If any legacy local playlists existed prior to sign-in, merges them and backs them up once.
     */
    suspend fun completeSignInSync(user: CloudUserProfile): Result<Pair<Int, Int>> =
        withContext(Dispatchers.IO) {
            isSuppressingAutoSync.set(true)
            try {
                val preExistingLocalCount = database.playlistsByNameAsc().first()
                    .count { it.playlist.browseId == null || it.playlist.isLocal }
                val restoreResult = restoreCloudLibraryToLocal(user)
                if (preExistingLocalCount > 0) {
                    backupLocalLibraryToCloud(user)
                }
                restoreResult
            } finally {
                isSuppressingAutoSync.set(false)
            }
        }

    /**
     * Performs a final cloud sync before signing out of Google, then clears local/cloud playlists
     * from this device while preserving YouTube Music playlists (browseId != null).
     */
    suspend fun signOutAndClearLocalPlaylists(
        activity: Activity?,
        forceIfSyncFails: Boolean = false,
    ): CloudSignOutResult = withContext(Dispatchers.IO) {
        isSuppressingAutoSync.set(true)
        try {
            val currentUser = getCurrentUser()
            val localPlaylists = database.playlistsByNameAsc().first()
                .filter { it.playlist.browseId == null || it.playlist.isLocal }
            val localLikedCount = database.likedSongsCount().first()
            var syncedBeforeLogout = false

            if (currentUser != null && !forceIfSyncFails && (localPlaylists.isNotEmpty() || localLikedCount > 0)) {
                val backupRes = backupLocalLibraryToCloud(currentUser)
                if (backupRes.isFailure) {
                    val err = backupRes.exceptionOrNull()?.localizedMessage
                        ?.takeIf { it.isNotBlank() }
                        ?: "Tidak dapat terhubung ke cloud."
                    return@withContext CloudSignOutResult.SyncFailedNeedsConfirmation(err)
                }
                syncedBeforeLogout = true
            }

            runCatching {
                auth?.signOut()
                if (activity != null) {
                    withContext(Dispatchers.Main) {
                        CredentialManager.create(activity)
                            .clearCredentialState(ClearCredentialStateRequest())
                    }
                }
            }

            val clearedCount = clearLocalCloudPlaylists()
            CloudSignOutResult.Success(
                syncedBeforeLogout = syncedBeforeLogout,
                clearedPlaylistsCount = clearedCount,
            )
        } finally {
            isSuppressingAutoSync.set(false)
        }
    }

    suspend fun clearLocalCloudPlaylists(): Int = withContext(Dispatchers.IO) {
        val localPlaylists = database.playlistsByNameAsc().first()
            .filter { it.playlist.browseId == null || it.playlist.isLocal }
        if (localPlaylists.isEmpty()) return@withContext 0
        database.transaction {
            localPlaylists.forEach { pl ->
                delete(pl.playlist)
            }
        }
        localPlaylists.size
    }

    suspend fun signOut(activity: Activity?) {
        signOutAndClearLocalPlaylists(activity, forceIfSyncFails = true)
    }

    suspend fun fetchCloudSummary(uid: String): Result<CloudBackupSummary?> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore tidak tersedia."))
        return runCatching {
            val doc = db.collection(USERS_COLLECTION).document(uid).get().await()
            if (!doc.exists()) return@runCatching null
            val lastBackupAt = doc.getLong("lastBackupAt") ?: 0L
            if (lastBackupAt <= 0L) return@runCatching null
            CloudBackupSummary(
                lastBackupAt = lastBackupAt,
                likedSongsCount = (doc.getLong("backedUpSongsCount") ?: 0L).toInt(),
                playlistsCount = (doc.getLong("backedUpPlaylistsCount") ?: 0L).toInt(),
            )
        }
    }

    /**
     * Backs up local liked songs & local playlists into the signed-in Google user's Firestore document.
     * Single batched write (2 docs) to stay well within Spark free-tier quotas.
     */
    suspend fun backupLocalLibraryToCloud(user: CloudUserProfile): Result<CloudBackupSummary> =
        withContext(Dispatchers.IO) {
            val db = firestore ?: return@withContext Result.failure(IllegalStateException("Firestore tidak tersedia."))
            runCatching {
                val likedSongs = database.likedSongsByCreateDateDesc(limit = 300, offset = 0)
                val allPlaylists = database.playlistsByNameAsc().first()
                    .filter { it.playlist.browseId == null || it.playlist.isLocal }
                    .take(50)

                val likedMaps = likedSongs.map { s ->
                    mapOf(
                        "id" to s.song.id,
                        "title" to s.song.title,
                        "duration" to s.song.duration,
                        "thumbnailUrl" to (s.song.thumbnailUrl ?: ""),
                        "albumId" to (s.song.albumId ?: ""),
                        "albumName" to (s.song.albumName ?: ""),
                        "totalPlayTime" to s.song.totalPlayTime,
                        "artists" to s.artists.map { a -> mapOf("id" to a.id, "name" to a.name) },
                    )
                }

                val playlistMaps = allPlaylists.map { pl ->
                    val plSongs = database.playlistSongs(pl.playlist.id, limit = 150, offset = 0)
                    mapOf(
                        "id" to pl.playlist.id,
                        "name" to pl.playlist.name,
                        "thumbnailUrl" to (pl.playlist.thumbnailUrl ?: ""),
                        "songs" to plSongs.map { ps ->
                            mapOf(
                                "id" to ps.song.song.id,
                                "title" to ps.song.song.title,
                                "duration" to ps.song.song.duration,
                                "thumbnailUrl" to (ps.song.song.thumbnailUrl ?: ""),
                                "albumId" to (ps.song.song.albumId ?: ""),
                                "albumName" to (ps.song.song.albumName ?: ""),
                                "artists" to ps.song.artists.map { a -> mapOf("id" to a.id, "name" to a.name) },
                            )
                        },
                    )
                }

                val now = System.currentTimeMillis()
                val userMeta = mapOf(
                    "uid" to user.uid,
                    "displayName" to user.displayName,
                    "email" to user.email,
                    "photoUrl" to (user.photoUrl ?: ""),
                    "lastBackupAt" to now,
                    "backedUpSongsCount" to likedMaps.size,
                    "backedUpPlaylistsCount" to playlistMaps.size,
                )
                val backupPayload = mapOf(
                    "updatedAt" to now,
                    "likedSongs" to likedMaps,
                    "playlists" to playlistMaps,
                )

                val userRef = db.collection(USERS_COLLECTION).document(user.uid)
                val backupRef = userRef.collection(BACKUP_SUBCOLLECTION).document(LIBRARY_DOC)
                val batch = db.batch()
                batch.set(userRef, userMeta, SetOptions.merge())
                batch.set(backupRef, backupPayload)
                batch.commit().await()

                CloudBackupSummary(
                    lastBackupAt = now,
                    likedSongsCount = likedMaps.size,
                    playlistsCount = playlistMaps.size,
                )
            }
        }

    /**
     * Restores backed-up Liked Songs and Local Playlists from Firestore into local Room DB without duplicating.
     */
    suspend fun restoreCloudLibraryToLocal(user: CloudUserProfile): Result<Pair<Int, Int>> =
        withContext(Dispatchers.IO) {
            val db = firestore ?: return@withContext Result.failure(IllegalStateException("Firestore tidak tersedia."))
            val wasSuppressed = isSuppressingAutoSync.getAndSet(true)
            try {
                runCatching {
                    val doc = db.collection(USERS_COLLECTION)
                        .document(user.uid)
                        .collection(BACKUP_SUBCOLLECTION)
                        .document(LIBRARY_DOC)
                        .get()
                        .await()

                    if (!doc.exists()) return@runCatching 0 to 0

                    val nowDate = LocalDateTime.now()
                    var restoredSongs = 0
                    var restoredPlaylists = 0

                    val likedList = (doc.get("likedSongs") as? List<*>)
                        ?.mapNotNull { it as? Map<*, *> }
                        .orEmpty()

                    likedList.forEach { m ->
                        val id = (m["id"] as? String)?.takeIf { it.isNotBlank() } ?: return@forEach
                        val title = (m["title"] as? String)?.takeIf { it.isNotBlank() } ?: return@forEach
                        val duration = ((m["duration"] as? Number)?.toInt()) ?: -1
                        val thumb = (m["thumbnailUrl"] as? String)?.takeIf { it.isNotBlank() }
                        val albumId = (m["albumId"] as? String)?.takeIf { it.isNotBlank() }
                        val albumName = (m["albumName"] as? String)?.takeIf { it.isNotBlank() }
                        val playTime = ((m["totalPlayTime"] as? Number)?.toLong()) ?: 0L

                        val existing = database.song(id).first()
                        if (existing == null) {
                            database.transaction {
                                insert(
                                    SongEntity(
                                        id = id,
                                        title = title,
                                        duration = duration,
                                        thumbnailUrl = thumb,
                                        albumId = albumId,
                                        albumName = albumName,
                                        liked = true,
                                        likedDate = nowDate,
                                        inLibrary = nowDate,
                                        totalPlayTime = playTime,
                                    ),
                                )
                                insertRestoredArtists(id, m["artists"])
                            }
                            restoredSongs++
                        } else if (!existing.song.liked) {
                            database.query {
                                update(existing.song.copy(liked = true, likedDate = existing.song.likedDate ?: nowDate))
                            }
                            restoredSongs++
                        }
                    }

                    val existingPlaylistNames = database.playlistsByNameAsc().first()
                        .map { it.playlist.name.lowercase() }
                        .toMutableSet()

                    val playlists = (doc.get("playlists") as? List<*>)
                        ?.mapNotNull { it as? Map<*, *> }
                        .orEmpty()

                    playlists.forEach { pm ->
                        val name = (pm["name"] as? String)?.takeIf { it.isNotBlank() } ?: return@forEach
                        if (name.lowercase() in existingPlaylistNames) return@forEach
                        val thumb = (pm["thumbnailUrl"] as? String)?.takeIf { it.isNotBlank() }
                        val songs = (pm["songs"] as? List<*>)
                            ?.mapNotNull { it as? Map<*, *> }
                            .orEmpty()

                        val newPlaylistId = PlaylistEntity.generatePlaylistId()
                        database.query {
                            insert(
                                PlaylistEntity(
                                    id = newPlaylistId,
                                    name = name,
                                    thumbnailUrl = thumb,
                                    bookmarkedAt = nowDate,
                                    lastUpdateTime = nowDate,
                                    isEditable = true,
                                    isLocal = true,
                                ),
                            )
                        }
                        songs.forEachIndexed { idx, sm ->
                            val sId = (sm["id"] as? String)?.takeIf { it.isNotBlank() } ?: return@forEachIndexed
                            val sTitle = (sm["title"] as? String)?.takeIf { it.isNotBlank() } ?: return@forEachIndexed
                            val sDur = ((sm["duration"] as? Number)?.toInt()) ?: -1
                            val sThumb = (sm["thumbnailUrl"] as? String)?.takeIf { it.isNotBlank() }
                            val sAlbumId = (sm["albumId"] as? String)?.takeIf { it.isNotBlank() }
                            val sAlbum = (sm["albumName"] as? String)?.takeIf { it.isNotBlank() }
                            val existing = database.song(sId).first()
                            if (existing == null) {
                                database.transaction {
                                    insert(
                                        SongEntity(
                                            id = sId,
                                            title = sTitle,
                                            duration = sDur,
                                            thumbnailUrl = sThumb,
                                            albumId = sAlbumId,
                                            albumName = sAlbum,
                                        ),
                                    )
                                    insertRestoredArtists(sId, sm["artists"])
                                }
                            }
                            database.query {
                                insert(
                                    PlaylistSongMap(
                                        playlistId = newPlaylistId,
                                        songId = sId,
                                        position = idx,
                                    ),
                                )
                            }
                        }
                        existingPlaylistNames.add(name.lowercase())
                        restoredPlaylists++
                    }

                    restoredSongs to restoredPlaylists
                }
            } finally {
                if (!wasSuppressed) {
                    isSuppressingAutoSync.set(false)
                }
            }
        }

    private fun com.metrolist.music.db.DatabaseDao.insertRestoredArtists(
        songId: String,
        rawArtists: Any?,
    ) {
        val list = (rawArtists as? List<*>)
            ?.mapNotNull { it as? Map<*, *> }
            .orEmpty()
        list.forEachIndexed { index, am ->
            val aName = (am["name"] as? String)?.takeIf { it.isNotBlank() } ?: return@forEachIndexed
            val aId = (am["id"] as? String)?.takeIf { it.isNotBlank() } ?: ArtistEntity.generateArtistId()
            insert(ArtistEntity(id = aId, name = aName))
            insert(SongArtistMap(songId = songId, artistId = aId, position = index))
        }
    }

    private fun FirebaseUser.toProfile(): CloudUserProfile =
        CloudUserProfile(
            uid = uid,
            displayName = displayName?.takeIf { it.isNotBlank() }
                ?: email?.substringBefore("@").orEmpty().ifBlank { "Pengguna Songfy" },
            email = email.orEmpty(),
            photoUrl = photoUrl?.toString(),
        )

    private companion object {
        const val USERS_COLLECTION = "users"
        const val BACKUP_SUBCOLLECTION = "cloud_backup"
        const val LIBRARY_DOC = "library"
        const val AUTO_SYNC_DEBOUNCE_MS = 6_000L
        const val FALLBACK_WEB_CLIENT_ID =
            "472815180109-4eqe8er7rsrlcc6j9jqqoibo3g02f8dj.apps.googleusercontent.com"
    }
}
