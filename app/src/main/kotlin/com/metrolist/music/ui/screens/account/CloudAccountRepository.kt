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
import com.metrolist.music.db.entities.PlaylistEntity
import com.metrolist.music.db.entities.PlaylistSongMap
import com.metrolist.music.db.entities.SongEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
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

@Singleton
class CloudAccountRepository @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val database: MusicDatabase,
) {
    private val isFirebaseReady: Boolean
        get() = runCatching {
            FirebaseApp.getApps(appContext).isNotEmpty() || FirebaseApp.initializeApp(appContext) != null
        }.getOrDefault(false)

    private val auth: FirebaseAuth?
        get() = if (isFirebaseReady) FirebaseAuth.getInstance() else null

    private val firestore: FirebaseFirestore?
        get() = if (isFirebaseReady) FirebaseFirestore.getInstance() else null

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

    suspend fun signOut(activity: Activity?) {
        runCatching {
            auth?.signOut()
            if (activity != null) {
                CredentialManager.create(activity)
                    .clearCredentialState(ClearCredentialStateRequest())
            }
        }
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
     * Migrates / backs up local Guest songs & local playlists into the signed-in Google user's Firestore document.
     * Single batched write to stay well within Spark free-tier quotas.
     */
    suspend fun backupLocalLibraryToCloud(user: CloudUserProfile): Result<CloudBackupSummary> =
        withContext(Dispatchers.IO) {
            val db = firestore ?: return@withContext Result.failure(IllegalStateException("Firestore tidak tersedia."))
            runCatching {
                val likedSongs = database.likedSongsByCreateDateDesc(limit = 300, offset = 0)
                val allPlaylists = database.playlistsByNameAsc().first()
                    .filter { it.playlist.browseId == null || it.playlist.isLocal }
                    .take(30)

                val likedMaps = likedSongs.map { s ->
                    mapOf(
                        "id" to s.song.id,
                        "title" to s.song.title,
                        "duration" to s.song.duration,
                        "thumbnailUrl" to (s.song.thumbnailUrl ?: ""),
                        "albumName" to (s.song.albumName ?: ""),
                        "totalPlayTime" to s.song.totalPlayTime,
                    )
                }

                val playlistMaps = allPlaylists.map { pl ->
                    val plSongs = database.playlistSongs(pl.playlist.id, limit = 100, offset = 0)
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
                                "albumName" to (ps.song.song.albumName ?: ""),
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
                    val albumName = (m["albumName"] as? String)?.takeIf { it.isNotBlank() }
                    val playTime = ((m["totalPlayTime"] as? Number)?.toLong()) ?: 0L

                    val existing = database.song(id).first()
                    if (existing == null) {
                        database.query {
                            insert(
                                SongEntity(
                                    id = id,
                                    title = title,
                                    duration = duration,
                                    thumbnailUrl = thumb,
                                    albumName = albumName,
                                    liked = true,
                                    likedDate = nowDate,
                                    inLibrary = nowDate,
                                    totalPlayTime = playTime,
                                ),
                            )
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
                                isLocal = true,
                            ),
                        )
                    }
                    songs.forEachIndexed { idx, sm ->
                        val sId = (sm["id"] as? String)?.takeIf { it.isNotBlank() } ?: return@forEachIndexed
                        val sTitle = (sm["title"] as? String)?.takeIf { it.isNotBlank() } ?: return@forEachIndexed
                        val sDur = ((sm["duration"] as? Number)?.toInt()) ?: -1
                        val sThumb = (sm["thumbnailUrl"] as? String)?.takeIf { it.isNotBlank() }
                        val sAlbum = (sm["albumName"] as? String)?.takeIf { it.isNotBlank() }
                        val existing = database.song(sId).first()
                        if (existing == null) {
                            database.query {
                                insert(
                                    SongEntity(
                                        id = sId,
                                        title = sTitle,
                                        duration = sDur,
                                        thumbnailUrl = sThumb,
                                        albumName = sAlbum,
                                    ),
                                )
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
        const val FALLBACK_WEB_CLIENT_ID =
            "472815180109-4eqe8er7rsrlcc6j9jqqoibo3g02f8dj.apps.googleusercontent.com"
    }
}
