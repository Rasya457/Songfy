/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.component

import android.widget.Toast
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import com.metrolist.innertube.utils.parseCookieString
import com.metrolist.music.LocalNavController
import com.metrolist.music.LocalSyncUtils
import com.metrolist.music.R
import com.metrolist.music.constants.InnerTubeCookieKey
import com.metrolist.music.db.entities.PlaylistEntity
import com.metrolist.music.utils.rememberPreference
import java.time.LocalDateTime

@Composable
fun rememberIsGoogleSignedIn(): Boolean {
    val innerTubeCookie by rememberPreference(InnerTubeCookieKey, "")
    return remember(innerTubeCookie) {
        "SAPISID" in parseCookieString(innerTubeCookie)
    }
}

@Composable
fun GoogleLoginRequiredDialog(
    onDismiss: () -> Unit,
) {
    val navController = LocalNavController.current
    val menuState = LocalMenuState.current

    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                painter = painterResource(R.drawable.person),
                contentDescription = null,
            )
        },
        title = {
            Text(text = "Login Google Diperlukan")
        },
        text = {
            Text(
                text = "Masuk dengan akun Google (YouTube Music) terlebih dahulu untuk membuat dan menyinkronkan playlist.",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    menuState.dismiss()
                    navController.navigate("youtube_login")
                },
            ) {
                Text(
                    text = "Masuk dengan Google",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    initialTextFieldValue: String? = null,
    allowSyncing: Boolean = true,
    onPlaylistCreated: ((String) -> Unit)? = null,
) {
    val isSignedIn = rememberIsGoogleSignedIn()

    if (!isSignedIn) {
        GoogleLoginRequiredDialog(onDismiss = onDismiss)
        return
    }

    val syncUtils = LocalSyncUtils.current
    val context = LocalContext.current
    val playlistCreatedLocallyStr = stringResource(R.string.playlist_created_locally)

    TextFieldDialog(
        icon = { Icon(painter = painterResource(R.drawable.add), contentDescription = null) },
        title = { Text(text = stringResource(R.string.create_playlist)) },
        initialTextFieldValue = TextFieldValue(initialTextFieldValue ?: ""),
        onDismiss = onDismiss,
        onDone = { playlistName ->
            syncUtils.createPlaylist(
                playlist = PlaylistEntity(
                    name = playlistName,
                    bookmarkedAt = LocalDateTime.now(),
                    isEditable = true,
                ),
                syncWithYouTube = allowSyncing,
            ) { playlistId, remoteCreated ->
                if (allowSyncing && !remoteCreated) {
                    Toast.makeText(context, playlistCreatedLocallyStr, Toast.LENGTH_LONG).show()
                }
                onPlaylistCreated?.invoke(playlistId)
            }
        },
    )
}
