package com.metrolist.music.ui.screens.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.metrolist.music.R
import com.metrolist.music.constants.DiscordUsernameKey
import com.metrolist.music.constants.EnableDiscordRPCKey
import com.metrolist.music.constants.EnableLastFMScrobblingKey
import com.metrolist.music.constants.LastFMSessionKey
import com.metrolist.music.constants.LastFMUsernameKey
import com.metrolist.music.constants.ListenTogetherSessionTokenKey
import com.metrolist.music.constants.ListenTogetherUsernameKey
import com.metrolist.music.ui.component.SettingsCardDark
import com.metrolist.music.ui.component.SettingsChevronColor
import com.metrolist.music.ui.component.SettingsDividerColor
import com.metrolist.music.ui.component.SettingsGroupCard
import com.metrolist.music.ui.component.SettingsSectionLabel
import com.metrolist.music.ui.component.SettingsSubScreenScaffold
import com.metrolist.music.ui.component.SettingsTextPrimary
import com.metrolist.music.ui.component.SettingsTextSecondary
import com.metrolist.music.ui.component.SongfyIosSwitch
import com.metrolist.music.ui.component.SpotifyImportDialog
import com.metrolist.music.ui.component.applePressScale
import com.metrolist.music.utils.rememberPreference
import com.songfy.ui.isSongfyDarkTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AccountCloudScreen(
    navController: NavController,
    viewModel: AccountViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val isDark = isSongfyDarkTheme()

    var showSpotifyImportDialog by rememberSaveable { mutableStateOf(false) }
    var showYtmDisconnectDialog by remember { mutableStateOf(false) }
    var showGoogleSignOutDialog by remember { mutableStateOf(false) }

    val (discordEnabled, onDiscordEnabledChange) = rememberPreference(EnableDiscordRPCKey, defaultValue = false)
    val discordUsername by rememberPreference(DiscordUsernameKey, defaultValue = "")
    val lastfmSession by rememberPreference(LastFMSessionKey, defaultValue = "")
    val lastfmUsername by rememberPreference(LastFMUsernameKey, defaultValue = "")
    val (lastfmScrobbling, onLastfmScrobblingChange) = rememberPreference(EnableLastFMScrobblingKey, defaultValue = false)
    val listenTogetherToken by rememberPreference(ListenTogetherSessionTokenKey, defaultValue = "")
    val listenTogetherUsername by rememberPreference(ListenTogetherUsernameKey, defaultValue = "")

    val primaryText = SettingsTextPrimary
    val secondaryText = SettingsTextSecondary
    val cardBg = SettingsCardDark
    val dividerColor = SettingsDividerColor
    val chevronColor = SettingsChevronColor
    val avatarCircleBg = if (isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)
    val accent = MaterialTheme.colorScheme.primary

    if (showSpotifyImportDialog) {
        SpotifyImportDialog(
            onDismiss = { showSpotifyImportDialog = false },
            onImported = { playlistId ->
                showSpotifyImportDialog = false
                navController.navigate("local_playlist/$playlistId")
            },
        )
    }

    if (showYtmDisconnectDialog) {
        AlertDialog(
            onDismissRequest = { showYtmDisconnectDialog = false },
            title = { Text("Putuskan YouTube Music?") },
            text = {
                Text(
                    "Apakah kamu yakin ingin memutuskan hubungan akun ${state.ytmAccountName.ifBlank { "YouTube Music" }} dari perangkat ini? Sesi dan cookie YouTube Music akan dihapus.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.logoutYouTubeMusic()
                        showYtmDisconnectDialog = false
                    },
                ) {
                    Text("Putuskan", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showYtmDisconnectDialog = false }) {
                    Text("Batal")
                }
            },
        )
    }

    if (showGoogleSignOutDialog) {
        val currentGoogle = state.googleUser
        AlertDialog(
            onDismissRequest = { showGoogleSignOutDialog = false },
            title = { Text("Keluar dari akun Google?") },
            text = {
                val accountLabel = currentGoogle?.email?.ifBlank { currentGoogle.displayName } ?: "akun Google"
                Text("Apakah kamu yakin ingin keluar dari $accountLabel? Kamu akan beralih ke mode Guest.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.signOutGoogle(activity)
                        showGoogleSignOutDialog = false
                    },
                ) {
                    Text("Keluar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showGoogleSignOutDialog = false }) {
                    Text("Batal")
                }
            },
        )
    }

    SettingsSubScreenScaffold(
        title = "Account & integrations",
        navController = navController,
    ) {
        // Status / Error banners
        state.statusMessage?.let { msg ->
            Text(
                text = msg,
                color = primaryText,
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(0.75.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
            )
            Spacer(Modifier.height(14.dp))
        }

        state.error?.let { err ->
            Text(
                text = err,
                color = MaterialTheme.colorScheme.error,
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                    .padding(14.dp),
            )
            Spacer(Modifier.height(14.dp))
        }

        // ── Top Card: Google Cloud Account (matches iOS Account card) ──────────
        SettingsGroupCard {
            val googleUser = state.googleUser
            if (googleUser == null) {
                val signInInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                        .clickable(
                            interactionSource = signInInteraction,
                            indication = null,
                            enabled = !state.isSigningIn && activity != null,
                        ) {
                            if (activity != null) {
                                viewModel.signInWithGoogle(activity, autoMigrateGuestData = true)
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(avatarCircleBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.person),
                            contentDescription = null,
                            tint = secondaryText,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.isSigningIn) "Signing in..." else "Not signed in",
                            color = primaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (state.localLikedCount > 0 || state.localPlaylistsCount > 0) {
                                "Tap to sign in with Google · ${state.localLikedCount} lagu & ${state.localPlaylistsCount} playlist lokal"
                            } else {
                                "Tap to sign in with Google"
                            },
                            color = secondaryText,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    if (state.isSigningIn) {
                        CircularProgressIndicator(
                            color = primaryText,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.navigate_next),
                            contentDescription = null,
                            tint = chevronColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(avatarCircleBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!googleUser.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = googleUser.photoUrl,
                                contentDescription = googleUser.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Text(
                                text = googleUser.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "S",
                                color = primaryText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = googleUser.displayName,
                            color = primaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val summary = state.cloudSummary
                        val detail = if (summary != null && summary.lastBackupAt > 0L) {
                            val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
                            "${googleUser.email} · Cloud: ${summary.likedSongsCount} lagu (${fmt.format(Date(summary.lastBackupAt))})"
                        } else {
                            googleUser.email.ifBlank { "${state.localLikedCount} lagu · ${state.localPlaylistsCount} playlist" }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = detail,
                            color = secondaryText,
                            fontSize = 12.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(start = 16.dp),
                    thickness = 0.5.dp,
                    color = dividerColor,
                )

                // Cloud Backup / Restore actions (Sign Out is separated at the bottom)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CloudPillAction(
                        label = if (state.isSyncing) "Syncing..." else "Simpan Cloud",
                        enabled = !state.isSyncing,
                        background = avatarCircleBg,
                        textColor = primaryText,
                        onClick = { viewModel.backupNow() },
                        modifier = Modifier.weight(1f),
                    )
                    CloudPillAction(
                        label = "Pulihkan",
                        enabled = !state.isSyncing,
                        background = avatarCircleBg,
                        textColor = primaryText,
                        onClick = { viewModel.restoreNow() },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Menyimpan lagu disukai & playlist lokal ke cloud. Riwayat putar online mengikuti akun YouTube Music.",
            color = secondaryText,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Spacer(Modifier.height(24.dp))

        // ── YOUTUBE MUSIC ──────────────────────────────────────────────────────
        SettingsSectionLabel("YOUTUBE MUSIC")
        Spacer(Modifier.height(8.dp))
        SettingsGroupCard {
            val ytmInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = ytmInteraction,
                        indication = null,
                        enabled = !state.isYtmLoggedIn,
                    ) {
                        navController.navigate("youtube_login")
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.play),
                    contentDescription = null,
                    tint = primaryText,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "YouTube Music",
                        color = primaryText,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (state.isYtmLoggedIn) {
                            state.ytmAccountName.ifBlank { state.ytmAccountEmail.ifBlank { "Connected" } }
                        } else {
                            "Tap to connect"
                        },
                        color = secondaryText,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!state.isYtmLoggedIn) {
                    Icon(
                        painter = painterResource(R.drawable.navigate_next),
                        contentDescription = null,
                        tint = chevronColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (state.isYtmLoggedIn) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 16.dp),
                    thickness = 0.5.dp,
                    color = dividerColor,
                )
                val disconnectInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(
                            interactionSource = disconnectInteraction,
                            indication = null,
                        ) { showYtmDisconnectDialog = true }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = "Putuskan YouTube Music",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Connect YouTube Music to sync your playlists, watch history, and recommendations.",
            color = secondaryText,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Spacer(Modifier.height(24.dp))

        // ── SPOTIFY ────────────────────────────────────────────────────────────
        SettingsSectionLabel("SPOTIFY")
        Spacer(Modifier.height(8.dp))
        SettingsGroupCard {
            val spotifyInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = spotifyInteraction,
                        indication = null,
                    ) { showSpotifyImportDialog = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.playlist_play),
                    contentDescription = null,
                    tint = primaryText,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Spotify Import",
                        color = primaryText,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Tap to import public playlists",
                        color = secondaryText,
                        fontSize = 13.sp,
                    )
                }
                Icon(
                    painter = painterResource(R.drawable.navigate_next),
                    contentDescription = null,
                    tint = chevronColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Import your Spotify playlists into Library. Playback uses YouTube Music.",
            color = secondaryText,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Spacer(Modifier.height(24.dp))

        // ── RICH PRESENCE ──────────────────────────────────────────────────────
        SettingsSectionLabel("RICH PRESENCE")
        Spacer(Modifier.height(8.dp))
        SettingsGroupCard {
            val discordInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = discordInteraction,
                        indication = null,
                    ) { navController.navigate("settings/integrations/discord") }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.discord),
                    contentDescription = null,
                    tint = primaryText,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Discord",
                        color = primaryText,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = when {
                            discordEnabled && discordUsername.isNotBlank() -> discordUsername
                            discordEnabled -> "Active · Tap to configure"
                            else -> "Tap to connect"
                        },
                        color = secondaryText,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    painter = painterResource(R.drawable.navigate_next),
                    contentDescription = null,
                    tint = chevronColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Show what you are playing on your Discord profile.",
            color = secondaryText,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Spacer(Modifier.height(24.dp))

        // ── SCROBBLING & CO-LISTENING ──────────────────────────────────────────
        SettingsSectionLabel("SCROBBLING")
        Spacer(Modifier.height(8.dp))
        SettingsGroupCard {
            val isLastfmLoggedIn = lastfmSession.isNotBlank()
            val lastfmInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = lastfmInteraction,
                        indication = null,
                    ) { navController.navigate("settings/integrations/lastfm") }
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.history),
                    contentDescription = null,
                    tint = primaryText,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Last.fm",
                        color = primaryText,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (isLastfmLoggedIn) {
                            lastfmUsername.ifBlank { "Signed in" }
                        } else {
                            "Tap to sign in"
                        },
                        color = secondaryText,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                SongfyIosSwitch(
                    checked = isLastfmLoggedIn && lastfmScrobbling,
                    onCheckedChange = { checked ->
                        if (isLastfmLoggedIn) {
                            onLastfmScrobblingChange(checked)
                        } else {
                            navController.navigate("settings/integrations/lastfm")
                        }
                    },
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(start = 52.dp),
                thickness = 0.5.dp,
                color = dividerColor,
            )

            val ltInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = ltInteraction,
                        indication = null,
                    ) { navController.navigate("settings/integrations/listen_together") }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.group),
                    contentDescription = null,
                    tint = primaryText,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Listen Together",
                        color = primaryText,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (listenTogetherToken.isNotBlank()) {
                            listenTogetherUsername.ifBlank { "Connected" }
                        } else {
                            "Tap to connect"
                        },
                        color = secondaryText,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    painter = painterResource(R.drawable.navigate_next),
                    contentDescription = null,
                    tint = chevronColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Scrobble your listens to Last.fm or listen in sync with friends.",
            color = secondaryText,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        if (state.googleUser != null) {
            Spacer(Modifier.height(28.dp))
            SettingsGroupCard {
                val signOutInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .applePressScale(signOutInteraction, pressedScale = 0.98f)
                        .clickable(
                            interactionSource = signOutInteraction,
                            indication = null,
                            enabled = !state.isSyncing,
                        ) { showGoogleSignOutDialog = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Keluar dari Akun Google",
                        color = if (!state.isSyncing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun CloudPillAction(
    label: String,
    enabled: Boolean,
    background: Color,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .applePressScale(interaction, pressedScale = 0.96f)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (enabled) textColor else textColor.copy(alpha = 0.45f),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
