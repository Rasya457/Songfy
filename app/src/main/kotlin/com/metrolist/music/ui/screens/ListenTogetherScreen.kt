/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import coil3.compose.AsyncImage
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.SongItem
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalListenTogetherManager
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.R
import com.metrolist.music.constants.AppBarHeight
import com.metrolist.music.constants.ListenTogetherAutoApprovalKey
import com.metrolist.music.constants.ListenTogetherAutoApproveSuggestionsKey
import com.metrolist.music.constants.ListenTogetherInTopBarKey
import com.metrolist.music.constants.ListenTogetherSyncVolumeKey
import com.metrolist.music.constants.ListenTogetherUsernameKey
import com.metrolist.music.listentogether.ConnectionState
import com.metrolist.music.listentogether.JoinRequestPayload
import com.metrolist.music.listentogether.ListenTogetherEvent
import com.metrolist.music.listentogether.SuggestionReceivedPayload
import com.metrolist.music.listentogether.TrackInfo
import com.metrolist.music.listentogether.UserInfo
import com.metrolist.music.models.MediaMetadata
import com.metrolist.music.ui.component.DefaultDialog
import com.metrolist.music.ui.component.SettingsBadgeBg
import com.metrolist.music.ui.component.SettingsBg
import com.metrolist.music.ui.component.SettingsCardDark
import com.metrolist.music.ui.component.SettingsDividerColor
import com.metrolist.music.ui.component.SettingsGroupCard
import com.metrolist.music.ui.component.SettingsRowItem
import com.metrolist.music.ui.component.SettingsSectionLabel
import com.metrolist.music.ui.component.SettingsSwitchActive
import com.metrolist.music.ui.component.SettingsTextPrimary
import com.metrolist.music.ui.component.SettingsTextSecondary
import com.metrolist.music.ui.component.SettingsToggleItem
import com.metrolist.music.ui.component.SongfyPullToRefreshBox
import com.metrolist.music.ui.component.applePressScale
import com.metrolist.music.ui.menu.AddToPlaylistDialog
import com.metrolist.music.ui.utils.QrCodeGenerator
import com.metrolist.music.utils.SongfyLinks
import com.metrolist.music.utils.makeTimeString
import com.metrolist.music.utils.rememberPreference
import com.songfy.ui.isSongfyDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.IconButton as MaterialIconButton

private val StatusGreen = Color(0xFF34C759)
private val StatusAmber = Color(0xFFFF9F0A)
private val StatusRed = Color(0xFFFF453A)

@Composable
private fun Modifier.pressableScale(
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    return this
        .applePressScale(interactionSource)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ListenTogetherScreen(
    navController: NavController,
    showTopBar: Boolean = false,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val listenTogetherManager = LocalListenTogetherManager.current
    val windowInsets = LocalPlayerAwareWindowInsets.current
    val joiningRoomTemplate = stringResource(R.string.joining_room)

    if (listenTogetherManager == null) {
        NotConfiguredContent()
        return
    }

    val connectionState by listenTogetherManager.connectionState.collectAsStateWithLifecycle()
    val roomState by listenTogetherManager.roomState.collectAsStateWithLifecycle()
    val roomHistory by listenTogetherManager.roomHistory.collectAsStateWithLifecycle()
    val userId by listenTogetherManager.userId.collectAsStateWithLifecycle()
    val pendingJoinRequests by listenTogetherManager.pendingJoinRequests.collectAsStateWithLifecycle()
    val pendingSuggestions by listenTogetherManager.pendingSuggestions.collectAsStateWithLifecycle()

    val (listenTogetherInTopBar) = rememberPreference(ListenTogetherInTopBarKey, defaultValue = true)
    val shouldShowTopBar = showTopBar || listenTogetherInTopBar

    var savedUsername by rememberPreference(ListenTogetherUsernameKey, "")
    var syncHostVolume by rememberPreference(ListenTogetherSyncVolumeKey, true)
    var autoApprovalJoins by rememberPreference(ListenTogetherAutoApprovalKey, false)
    var autoApproveSuggestions by rememberPreference(ListenTogetherAutoApproveSuggestionsKey, false)

    var roomCodeInput by rememberSaveable { mutableStateOf("") }
    var usernameInput by rememberSaveable { mutableStateOf(savedUsername) }

    var isCreatingRoom by rememberSaveable { mutableStateOf(false) }
    var isJoiningRoom by rememberSaveable { mutableStateOf(false) }
    var joinErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    var selectedUserForMenu by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedUsername by rememberSaveable { mutableStateOf<String?>(null) }

    var showQrDialog by rememberSaveable { mutableStateOf(false) }
    var showRequestSongDialog by rememberSaveable { mutableStateOf(false) }
    var trackForPlaylist by remember { mutableStateOf<TrackInfo?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }

    val waitingForApprovalText = stringResource(R.string.waiting_for_approval)
    val invalidRoomCodeText = stringResource(R.string.invalid_room_code)
    val joinRequestDeniedText = stringResource(R.string.join_request_denied)

    LaunchedEffect(savedUsername) {
        if (usernameInput.isBlank() && savedUsername.isNotBlank()) {
            usernameInput = savedUsername
        }
    }

    LaunchedEffect(listenTogetherManager) {
        listenTogetherManager.events.collect { event ->
            when (event) {
                is ListenTogetherEvent.JoinRejected -> {
                    val reason = event.reason
                    joinErrorMessage =
                        when {
                            reason.isNullOrBlank() -> joinRequestDeniedText
                            reason.contains("invalid", ignoreCase = true) -> invalidRoomCodeText
                            else -> "$joinRequestDeniedText: $reason"
                        }
                    isJoiningRoom = false
                    isCreatingRoom = false
                }

                is ListenTogetherEvent.JoinApproved -> {
                    isJoiningRoom = false
                    joinErrorMessage = null
                }

                is ListenTogetherEvent.RoomCreated -> {
                    isCreatingRoom = false
                    copyToClipboard(context, "ListenTogetherRoom", event.roomCode)
                }

                else -> {}
            }
        }
    }

    val isInRoom = roomState != null
    val isHost = roomState?.hostId == userId
    val accentColor = SettingsTextPrimary

    // Add to playlist dialog for Room History tracks
    trackForPlaylist?.let { historyTrack ->
        AddToPlaylistDialog(
            isVisible = true,
            onGetSong = {
                val metadata =
                    MediaMetadata(
                        id = historyTrack.id,
                        title = historyTrack.title,
                        artists = listOf(MediaMetadata.Artist(id = null, name = historyTrack.artist)),
                        duration = (historyTrack.duration / 1000L).toInt().coerceAtLeast(-1),
                        thumbnailUrl = historyTrack.thumbnail.takeIf { it.isNotBlank() },
                        album = historyTrack.album.takeIf { it.isNotBlank() }?.let { MediaMetadata.Album(id = "", title = it) },
                    )
                database.withTransaction {
                    insert(metadata)
                }
                listOf(historyTrack.id)
            },
            onGetSongIds = { listOf(historyTrack.id) },
            onDismiss = { trackForPlaylist = null },
        )
    }

    // QR Code Invite Dialog
    if (showQrDialog && roomState != null) {
        RoomQrDialog(
            roomCode = roomState!!.roomCode,
            inviteLink = SongfyLinks.listenUrl(roomState!!.roomCode),
            onCopyLink = {
                copyToClipboard(context, "Listen Together Link", SongfyLinks.listenUrl(roomState!!.roomCode))
                Toast.makeText(context, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show()
            },
            onShare = {
                shareRoomInvite(context, roomState!!.roomCode)
            },
            onDismiss = { showQrDialog = false },
        )
    }

    // Inline Guest Request Song Search Dialog
    if (showRequestSongDialog && isInRoom) {
        RequestSongDialog(
            onRequestSong = { song ->
                val trackInfo =
                    TrackInfo(
                        id = song.id,
                        title = song.title,
                        artist = song.artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" },
                        album = song.album?.name,
                        duration = (song.duration?.toLong() ?: 0L) * 1000L,
                        thumbnail = song.thumbnail,
                    )
                listenTogetherManager.suggestTrack(trackInfo)
                Toast.makeText(context, "Request dikirim: ${song.title}", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showRequestSongDialog = false },
        )
    }

    // User action menu dialog (Host)
    if (selectedUserForMenu != null && selectedUsername != null) {
        UserActionDialog(
            username = selectedUsername ?: "",
            onKick = {
                selectedUserForMenu?.let {
                    listenTogetherManager.kickUser(it, "Removed by host")
                }
                selectedUserForMenu = null
                selectedUsername = null
            },
            onPermanentKick = {
                selectedUserForMenu?.let { targetId ->
                    selectedUsername?.let { targetName ->
                        listenTogetherManager.blockUser(targetName)
                        listenTogetherManager.kickUser(targetId, context.getString(R.string.user_blocked_by_host))
                    }
                }
                selectedUserForMenu = null
                selectedUsername = null
            },
            onTransferOwnership = {
                selectedUserForMenu?.let {
                    listenTogetherManager.transferHost(it)
                }
                selectedUserForMenu = null
                selectedUsername = null
            },
            onDismiss = {
                selectedUserForMenu = null
                selectedUsername = null
            },
        )
    }

    val lazyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val bringIntoViewRequester = remember { BringIntoViewRequester() }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val scrollToTop = backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsStateWithLifecycle()

    LaunchedEffect(scrollToTop?.value) {
        if (scrollToTop?.value == true) {
            lazyListState.animateScrollToItem(0)
            backStackEntry?.savedStateHandle?.set("scrollToTop", false)
        }
    }

    SongfyPullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            if (!isRefreshing) {
                coroutineScope.launch {
                    isRefreshing = true
                    listenTogetherManager.forceReconnect()
                    delay(700L)
                    isRefreshing = false
                }
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsBg),
    ) {
        LazyColumn(
            state = lazyListState,
            modifier =
                Modifier
                    .fillMaxSize()
                    .imePadding(),
            contentPadding =
                PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = if (shouldShowTopBar) {
                        WindowInsets.systemBars.asPaddingValues().calculateTopPadding() + 16.dp
                    } else {
                        windowInsets.asPaddingValues().calculateTopPadding() + 16.dp
                    },
                    bottom = windowInsets.asPaddingValues().calculateBottomPadding() + 24.dp + AppBarHeight,
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (shouldShowTopBar) {
                item {
                    AppleStyleTopHeader(
                        title = stringResource(R.string.listen_together),
                        onBack = { navController.navigateUp() },
                        onOpenSettings = { navController.navigate("settings/integrations/listen_together") },
                    )
                }
            }

            // Hero Header (only when not in a room)
            if (!isInRoom) {
                item {
                    HeaderSection(accentColor = accentColor)
                }
            }

            // Connection status card
            item {
                ConnectionStatusCard(
                    connectionState = connectionState,
                    accentColor = accentColor,
                    onConnect = { listenTogetherManager.connect() },
                    onDisconnect = { listenTogetherManager.disconnect() },
                    onReconnect = { listenTogetherManager.forceReconnect() },
                )
            }

            if (connectionState == ConnectionState.CONNECTED && !isInRoom) {
                item {
                    Text(
                        text = stringResource(R.string.listen_together_background_disconnect_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = SettingsTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    )
                }
            }

            if (isInRoom) {
                roomState?.let { room ->
                    // Room status & invite / QR / Guest Request Lagu card
                    item {
                        RoomStatusCard(
                            roomCode = room.roomCode,
                            isHost = isHost,
                            accentColor = accentColor,
                            onShareInvite = { shareRoomInvite(context, room.roomCode) },
                            onShowQr = { showQrDialog = true },
                            onCopyLink = {
                                copyToClipboard(context, "Listen Together Link", SongfyLinks.listenUrl(room.roomCode))
                                Toast.makeText(context, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show()
                            },
                            onCopyCode = {
                                copyToClipboard(context, "Room Code", room.roomCode)
                                Toast.makeText(context, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show()
                            },
                            onRequestSong = { showRequestSongDialog = true },
                            onResyncHost = {
                                listenTogetherManager.requestSync()
                                Toast.makeText(context, "Menyinkronkan ulang dengan Host...", Toast.LENGTH_SHORT).show()
                            },
                        )
                    }

                    // Connected users
                    val connectedUsers = room.usersList.filter { it.isConnected }
                    val currentUserIdValue = userId ?: ""
                    item {
                        ConnectedUsersSection(
                            users = connectedUsers,
                            isHost = isHost,
                            currentUserId = currentUserIdValue,
                            accentColor = accentColor,
                            onUserClick = { clickedUserId, username ->
                                if (isHost && clickedUserId != currentUserIdValue) {
                                    selectedUserForMenu = clickedUserId
                                    selectedUsername = username
                                }
                            },
                        )
                    }

                    // Pending join requests (host only)
                    if (isHost && pendingJoinRequests.isNotEmpty()) {
                        item {
                            PendingJoinRequestsSection(
                                requests = pendingJoinRequests,
                                onApprove = { listenTogetherManager.approveJoin(it) },
                                onReject = { listenTogetherManager.rejectJoin(it, "Rejected by host") },
                            )
                        }
                    }

                    // Pending suggestions (host only)
                    if (isHost && pendingSuggestions.isNotEmpty()) {
                        item {
                            PendingSuggestionsSection(
                                suggestions = pendingSuggestions,
                                onApprove = { listenTogetherManager.approveSuggestion(it) },
                                onReject = { listenTogetherManager.rejectSuggestion(it, "Rejected by host") },
                            )
                        }
                    }

                    // Quick Room Toggles (1-tap inside room without leaving to Settings)
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SettingsSectionLabel(
                                text = "Pengaturan Cepat Room",
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            SettingsGroupCard {
                                SettingsToggleItem(
                                    title = stringResource(R.string.listen_together_sync_volume),
                                    subtitle = stringResource(R.string.listen_together_sync_volume_desc),
                                    icon = painterResource(R.drawable.volume_up),
                                    checked = syncHostVolume,
                                    onCheckedChange = { syncHostVolume = it },
                                    showDivider = isHost,
                                )
                                if (isHost) {
                                    SettingsToggleItem(
                                        title = stringResource(R.string.listen_together_auto_approval_joins),
                                        subtitle = stringResource(R.string.listen_together_auto_approval_joins_desc),
                                        icon = painterResource(R.drawable.group_add),
                                        checked = autoApprovalJoins,
                                        onCheckedChange = { autoApprovalJoins = it },
                                        showDivider = true,
                                    )
                                    SettingsToggleItem(
                                        title = stringResource(R.string.listen_together_auto_approval_suggestions),
                                        subtitle = stringResource(R.string.listen_together_auto_approval_suggestions_desc),
                                        icon = painterResource(R.drawable.queue_music),
                                        checked = autoApproveSuggestions,
                                        onCheckedChange = { autoApproveSuggestions = it },
                                        showDivider = false,
                                    )
                                }
                            }
                        }
                    }

                    // Room Track History with 1-tap Save to Playlist
                    if (roomHistory.isNotEmpty()) {
                        item {
                            RoomHistorySection(
                                tracks = roomHistory,
                                accentColor = accentColor,
                                onSaveToPlaylist = { trackForPlaylist = it },
                            )
                        }
                    }

                    // Leave room button (iOS destructive pill)
                    item {
                        Spacer(modifier = Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressableScale { listenTogetherManager.leaveRoom() }
                                .clip(RoundedCornerShape(16.dp))
                                .background(StatusRed.copy(alpha = 0.14f))
                                .border(0.75.dp, StatusRed.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                .padding(vertical = 15.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(R.drawable.logout),
                                    contentDescription = null,
                                    tint = StatusRed,
                                    modifier = Modifier.size(19.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.leave_room),
                                    color = StatusRed,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            } else {
                // Join/Create room section
                item {
                    JoinCreateRoomSection(
                        usernameInput = usernameInput,
                        onUsernameChange = { usernameInput = it },
                        roomCodeInput = roomCodeInput,
                        onRoomCodeChange = { roomCodeInput = it },
                        savedUsername = savedUsername,
                        isJoiningRoom = isJoiningRoom,
                        isCreatingRoom = isCreatingRoom,
                        joinErrorMessage = joinErrorMessage,
                        waitingForApprovalText = waitingForApprovalText,
                        bringIntoViewRequester = bringIntoViewRequester,
                        accentColor = accentColor,
                        onCreateRoom = {
                            val username = usernameInput.takeIf { it.isNotBlank() } ?: savedUsername
                            val finalUsername = username.trim()
                            if (finalUsername.isNotBlank()) {
                                savedUsername = finalUsername
                                Toast.makeText(context, R.string.creating_room, Toast.LENGTH_SHORT).show()
                                isCreatingRoom = true
                                isJoiningRoom = false
                                joinErrorMessage = null
                                listenTogetherManager.connect()
                                listenTogetherManager.createRoom(finalUsername)
                            } else {
                                Toast.makeText(context, R.string.error_username_empty, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onJoinRoom = {
                            val username = usernameInput.takeIf { it.isNotBlank() } ?: savedUsername
                            val finalUsername = username.trim()
                            if (finalUsername.isNotBlank()) {
                                savedUsername = finalUsername
                                Toast
                                    .makeText(
                                        context,
                                        String.format(joiningRoomTemplate, roomCodeInput),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                isJoiningRoom = true
                                isCreatingRoom = false
                                joinErrorMessage = null
                                listenTogetherManager.connect()
                                listenTogetherManager.joinRoom(roomCodeInput, finalUsername)
                            } else {
                                Toast.makeText(context, R.string.error_username_empty, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onFieldFocused = {
                            coroutineScope.launch {
                                bringIntoViewRequester.bringIntoView()
                            }
                        },
                    )
                }
            }

            // Settings link row
            item {
                SettingsGroupCard {
                    SettingsRowItem(
                        title = stringResource(R.string.settings),
                        subtitle = stringResource(R.string.listen_together_settings_desc),
                        icon = painterResource(R.drawable.settings),
                        showDivider = false,
                        onClick = { navController.navigate("settings/integrations/listen_together") },
                    )
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun shareRoomInvite(context: Context, roomCode: String) {
    val inviteLink = SongfyLinks.listenUrl(roomCode)
    val shareText = "Gabung sesi Listen Together di Songfy!\nKode Room: $roomCode\n$inviteLink"
    val sendIntent =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Listen Together — Songfy")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
    context.startActivity(Intent.createChooser(sendIntent, "Bagikan Undangan Room"))
}

@Composable
private fun AppleStyleTopHeader(
    title: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .pressableScale(onClick = onBack)
                    .clip(CircleShape)
                    .background(SettingsCardDark)
                    .border(0.6.dp, SettingsDividerColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.arrow_back),
                    contentDescription = stringResource(R.string.back),
                    tint = SettingsTextPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .pressableScale(onClick = onOpenSettings)
                    .clip(CircleShape)
                    .background(SettingsCardDark)
                    .border(0.6.dp, SettingsDividerColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.settings),
                    contentDescription = stringResource(R.string.settings),
                    tint = SettingsTextPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = title,
            color = SettingsTextPrimary,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 36.sp,
        )
    }
}

@Composable
private fun NotConfiguredContent() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsBg),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(SettingsCardDark),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.group),
                    contentDescription = null,
                    tint = SettingsTextPrimary,
                    modifier = Modifier.size(36.dp),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.listen_together),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = SettingsTextPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.listen_together_not_configured),
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                color = SettingsTextSecondary,
            )
        }
    }
}

@Composable
private fun HeaderSection(accentColor: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(SettingsCardDark)
                .border(0.75.dp, SettingsDividerColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.group_outlined),
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.listen_together_description),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            color = SettingsTextSecondary,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

@Composable
private fun ConnectionStatusCard(
    connectionState: ConnectionState,
    accentColor: Color,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onReconnect: () -> Unit,
) {
    val dotColor =
        when (connectionState) {
            ConnectionState.CONNECTED -> StatusGreen
            ConnectionState.CONNECTING, ConnectionState.RECONNECTING -> StatusAmber
            ConnectionState.ERROR -> StatusRed
            ConnectionState.DISCONNECTED -> SettingsTextSecondary
        }

    val statusText =
        when (connectionState) {
            ConnectionState.CONNECTED -> stringResource(R.string.listen_together_connected)
            ConnectionState.CONNECTING -> stringResource(R.string.listen_together_connecting)
            ConnectionState.RECONNECTING -> stringResource(R.string.listen_together_reconnecting)
            ConnectionState.ERROR -> stringResource(R.string.listen_together_error)
            ConnectionState.DISCONNECTED -> stringResource(R.string.listen_together_disconnected)
        }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SettingsCardDark)
            .border(0.6.dp, SettingsDividerColor, RoundedCornerShape(20.dp))
            .animateContentSize(
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
            )
            .padding(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = statusText,
                    color = SettingsTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (connectionState == ConnectionState.CONNECTED) {
                        "Tersambung ke server sinkronisasi global"
                    } else {
                        "Status koneksi server Listen Together"
                    },
                    color = SettingsTextSecondary,
                    fontSize = 12.sp,
                )
            }
        }

        if (connectionState == ConnectionState.CONNECTING || connectionState == ConnectionState.RECONNECTING) {
            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape),
                color = dotColor,
                trackColor = SettingsBadgeBg,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (connectionState == ConnectionState.DISCONNECTED || connectionState == ConnectionState.ERROR) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .pressableScale(onClick = onConnect)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.link),
                            contentDescription = null,
                            tint = SettingsBg,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.connect),
                            color = SettingsBg,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .pressableScale(onClick = onDisconnect)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SettingsBadgeBg)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.disconnect),
                        color = SettingsTextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .pressableScale(onClick = onReconnect)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SettingsBadgeBg)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Reconnect",
                        color = accentColor,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun RoomStatusCard(
    roomCode: String,
    isHost: Boolean,
    accentColor: Color,
    onShareInvite: () -> Unit,
    onShowQr: () -> Unit,
    onCopyLink: () -> Unit,
    onCopyCode: () -> Unit,
    onRequestSong: () -> Unit,
    onResyncHost: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(SettingsCardDark)
            .border(0.75.dp, SettingsDividerColor, RoundedCornerShape(22.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Role badge pill
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(SettingsBadgeBg)
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(if (isHost) R.drawable.crown else R.drawable.person),
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (isHost) stringResource(R.string.listen_together_you_are_host) else stringResource(R.string.listen_together_you_are_guest),
                color = accentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.room_code).uppercase(),
            color = SettingsTextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = roomCode,
            color = SettingsTextPrimary,
            fontSize = 32.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 6.sp,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Primary share row: Bagikan Link + QR Code
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .pressableScale(onClick = onShareInvite)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.share),
                        contentDescription = null,
                        tint = SettingsBg,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = "Undang",
                        color = SettingsBg,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .pressableScale(onClick = onShowQr)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SettingsBadgeBg)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QrMiniIcon(color = SettingsTextPrimary, size = 16.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = "QR Room",
                        color = SettingsTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Secondary copy pills
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .pressableScale(onClick = onCopyLink)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SettingsBg.copy(alpha = 0.45f))
                    .border(0.6.dp, SettingsDividerColor, RoundedCornerShape(12.dp))
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.link),
                        contentDescription = null,
                        tint = SettingsTextSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.copy_link),
                        color = SettingsTextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .pressableScale(onClick = onCopyCode)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SettingsBg.copy(alpha = 0.45f))
                    .border(0.6.dp, SettingsDividerColor, RoundedCornerShape(12.dp))
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.content_copy),
                        contentDescription = null,
                        tint = SettingsTextSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.copy_code),
                        color = SettingsTextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        // Prominent Request Lagu & Resync buttons for Guests
        if (!isHost) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .pressableScale(onClick = onRequestSong)
                        .clip(RoundedCornerShape(14.dp))
                        .background(StatusGreen.copy(alpha = 0.16f))
                        .border(0.75.dp, StatusGreen.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.queue_music),
                            contentDescription = null,
                            tint = StatusGreen,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "Request Lagu",
                            color = StatusGreen,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .pressableScale(onClick = onResyncHost)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SettingsBadgeBg)
                        .border(0.75.dp, SettingsDividerColor, RoundedCornerShape(14.dp))
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.sync),
                            contentDescription = null,
                            tint = SettingsTextPrimary,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "Sinkron Ulang",
                            color = SettingsTextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QrMiniIcon(
    color: Color,
    size: Dp,
) {
    Canvas(modifier = Modifier.size(size)) {
        val u = this.size.width / 7f
        // Top-left finder
        drawRect(color = color, topLeft = Offset(0f, 0f), size = Size(u * 2.5f, u * 2.5f))
        // Top-right finder
        drawRect(color = color, topLeft = Offset(u * 4.5f, 0f), size = Size(u * 2.5f, u * 2.5f))
        // Bottom-left finder
        drawRect(color = color, topLeft = Offset(0f, u * 4.5f), size = Size(u * 2.5f, u * 2.5f))
        // Data dots bottom-right
        drawRect(color = color, topLeft = Offset(u * 4.5f, u * 4.5f), size = Size(u * 1.1f, u * 1.1f))
        drawRect(color = color, topLeft = Offset(u * 5.9f, u * 5.9f), size = Size(u * 1.1f, u * 1.1f))
        drawRect(color = color, topLeft = Offset(u * 3.1f, u * 3.1f), size = Size(u * 1.0f, u * 1.0f))
    }
}

@Composable
private fun RoomQrDialog(
    roomCode: String,
    inviteLink: String,
    onCopyLink: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    val qrMatrix = remember(inviteLink) { QrCodeGenerator.encode(inviteLink) }

    DefaultDialog(
        onDismiss = onDismiss,
        title = {
            Text(
                text = "QR Code Room",
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                color = SettingsTextPrimary,
            )
        },
        buttons = {
            TextButton(
                onClick = onCopyLink,
                colors = ButtonDefaults.textButtonColors(contentColor = SettingsTextPrimary),
            ) {
                Text(stringResource(R.string.copy_link))
            }
            TextButton(
                onClick = onShare,
                colors = ButtonDefaults.textButtonColors(contentColor = SettingsTextPrimary),
            ) {
                Text("Bagikan")
            }
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = SettingsTextSecondary),
            ) {
                Text("Tutup")
            }
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Scan QR ini dari HP teman untuk langsung gabung ke room.",
                color = SettingsTextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))

            if (qrMatrix != null) {
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val n = qrMatrix.size
                        val cell = size.width / n
                        for (y in 0 until n) {
                            for (x in 0 until n) {
                                if (qrMatrix[y][x]) {
                                    drawRect(
                                        color = Color.Black,
                                        topLeft = Offset(x * cell, y * cell),
                                        size = Size(cell + 0.5f, cell + 0.5f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = roomCode,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                letterSpacing = 4.sp,
                color = SettingsTextPrimary,
            )
        }
    }
}

@Composable
private fun RequestSongDialog(
    onRequestSong: (SongItem) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    val requestedIds = remember { mutableStateListOf<String>() }
    val accentColor = SettingsTextPrimary

    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            results = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(350L)
        val found =
            withContext(Dispatchers.IO) {
                YouTube
                    .search(trimmed, YouTube.SearchFilter.FILTER_SONG)
                    .getOrNull()
                    ?.items
                    ?.filterIsInstance<SongItem>()
                    ?.take(15)
                    .orEmpty()
            }
        results = found
        isSearching = false
    }

    DefaultDialog(
        onDismiss = onDismiss,
        title = {
            Text(
                text = "Request Lagu",
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                color = SettingsTextPrimary,
            )
        },
        buttons = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = SettingsTextPrimary),
            ) {
                Text("Tutup")
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cari lagu atau artis...", color = SettingsTextSecondary, fontSize = 14.sp) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.search),
                        contentDescription = null,
                        tint = SettingsTextSecondary,
                        modifier = Modifier.size(19.dp),
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        MaterialIconButton(onClick = { query = "" }) {
                            Icon(
                                painter = painterResource(R.drawable.close),
                                contentDescription = null,
                                tint = SettingsTextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors =
                    OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = SettingsDividerColor,
                        focusedLabelColor = accentColor,
                        cursorColor = accentColor,
                        focusedContainerColor = SettingsCardDark,
                        unfocusedContainerColor = SettingsCardDark,
                        focusedTextColor = SettingsTextPrimary,
                        unfocusedTextColor = SettingsTextPrimary,
                    ),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 320.dp),
            ) {
                when {
                    isSearching -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(140.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 2.5.dp,
                                color = accentColor,
                            )
                        }
                    }

                    query.trim().length < 2 -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(140.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Ketik minimal 2 huruf untuk mencari lagu",
                                color = SettingsTextSecondary,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    results.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(140.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Tidak ada lagu ditemukan",
                                color = SettingsTextSecondary,
                                fontSize = 13.sp,
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(results, key = { it.id }) { song ->
                                val alreadySent = song.id in requestedIds
                                val artistNames = song.artists.joinToString(", ") { it.name }
                                val durationText = song.duration?.let { makeTimeString(it * 1000L) }
                                val subtitle =
                                    listOfNotNull(artistNames.takeIf { it.isNotBlank() }, durationText)
                                        .joinToString(" • ")

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SettingsCardDark.copy(alpha = 0.7f))
                                        .clickable(enabled = !alreadySent) {
                                            requestedIds.add(song.id)
                                            onRequestSong(song)
                                        }
                                        .padding(8.dp),
                                ) {
                                    AsyncImage(
                                        model = song.thumbnail,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(SettingsBadgeBg),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            color = SettingsTextPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (subtitle.isNotBlank()) {
                                            Text(
                                                text = subtitle,
                                                color = SettingsTextSecondary,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                if (alreadySent) StatusGreen.copy(alpha = 0.18f) else accentColor.copy(alpha = 0.18f),
                                            )
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = if (alreadySent) "Terkirim" else "Request",
                                            color = if (alreadySent) StatusGreen else accentColor,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedUsersSection(
    users: List<UserInfo>,
    isHost: Boolean,
    currentUserId: String,
    accentColor: Color,
    onUserClick: (String, String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SettingsSectionLabel(
            text = "${stringResource(R.string.connected_users)} (${users.size})",
            modifier = Modifier.padding(top = 4.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SettingsCardDark)
                .border(0.6.dp, SettingsDividerColor, RoundedCornerShape(18.dp))
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                users.forEach { user ->
                    UserAvatar(
                        user = user,
                        isCurrentUser = user.userId == currentUserId,
                        isClickable = isHost && user.userId != currentUserId,
                        accentColor = accentColor,
                        onClick = { onUserClick(user.userId, user.username) },
                    )
                }
            }
            if (isHost && users.size > 1) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Ketuk peserta untuk kelola atau pindah Host",
                    color = SettingsTextSecondary,
                    fontSize = 11.5.sp,
                )
            }
        }
    }
}

@Composable
private fun UserAvatar(
    user: UserInfo,
    isCurrentUser: Boolean,
    isClickable: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(68.dp)
            .pressableScale(enabled = isClickable, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = CircleShape,
                color =
                    when {
                        user.isHost -> accentColor
                        isCurrentUser -> StatusGreen.copy(alpha = 0.85f)
                        else -> SettingsBadgeBg
                    },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Text(
                        text = user.username.take(1).uppercase(),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color =
                            when {
                                user.isHost -> SettingsBg
                                isCurrentUser -> Color.White
                                else -> SettingsTextPrimary
                            },
                    )
                }
            }

            if (user.isHost || isCurrentUser) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
                        .size(20.dp),
                    shape = CircleShape,
                    color = if (user.isHost) accentColor else StatusGreen,
                    shadowElevation = 2.dp,
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            painter = painterResource(if (user.isHost) R.drawable.crown else R.drawable.person),
                            contentDescription = null,
                            tint = if (user.isHost) SettingsBg else Color.White,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        Text(
            text = user.username,
            fontSize = 12.5.sp,
            fontWeight = if (isCurrentUser || user.isHost) FontWeight.SemiBold else FontWeight.Medium,
            color = SettingsTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )

        if (user.isHost) {
            Text(
                text = stringResource(R.string.host_label),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                color = accentColor,
            )
        } else if (isCurrentUser) {
            Text(
                text = stringResource(R.string.you_label),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                color = StatusGreen,
            )
        }
    }
}

@Composable
private fun PendingJoinRequestsSection(
    requests: List<JoinRequestPayload>,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SettingsSectionLabel(
            text = stringResource(R.string.listen_together_join_requests),
            modifier = Modifier.padding(top = 4.dp),
        )
        SettingsGroupCard {
            requests.forEachIndexed { index, request ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(SettingsBadgeBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = request.username.take(1).uppercase(),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = SettingsTextPrimary,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = request.username,
                        color = SettingsTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    CircleActionIcon(
                        iconRes = R.drawable.check,
                        tint = StatusGreen,
                        contentDescription = stringResource(R.string.approve),
                        onClick = { onApprove(request.userId) },
                    )
                    Spacer(Modifier.width(8.dp))
                    CircleActionIcon(
                        iconRes = R.drawable.close,
                        tint = StatusRed,
                        contentDescription = stringResource(R.string.reject),
                        onClick = { onReject(request.userId) },
                    )
                }
                if (index < requests.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 66.dp)
                            .height(0.5.dp)
                            .background(SettingsDividerColor),
                    )
                }
            }
        }
    }
}

@Composable
private fun PendingSuggestionsSection(
    suggestions: List<SuggestionReceivedPayload>,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SettingsSectionLabel(
            text = stringResource(R.string.pending_suggestions),
            modifier = Modifier.padding(top = 4.dp),
        )
        SettingsGroupCard {
            suggestions.forEachIndexed { index, suggestion ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    if (suggestion.trackInfo.thumbnail.isNotBlank()) {
                        AsyncImage(
                            model = suggestion.trackInfo.thumbnail,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(SettingsBadgeBg),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(SettingsBadgeBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.queue_music),
                                contentDescription = null,
                                tint = SettingsTextPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = suggestion.trackInfo.title,
                            color = SettingsTextPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${suggestion.trackInfo.artist} • Request ${suggestion.fromUsername}",
                            color = SettingsTextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    CircleActionIcon(
                        iconRes = R.drawable.check,
                        tint = StatusGreen,
                        contentDescription = stringResource(R.string.approve),
                        onClick = { onApprove(suggestion.suggestionId) },
                    )
                    Spacer(Modifier.width(8.dp))
                    CircleActionIcon(
                        iconRes = R.drawable.close,
                        tint = StatusRed,
                        contentDescription = stringResource(R.string.reject),
                        onClick = { onReject(suggestion.suggestionId) },
                    )
                }
                if (index < suggestions.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 70.dp)
                            .height(0.5.dp)
                            .background(SettingsDividerColor),
                    )
                }
            }
        }
    }
}

@Composable
private fun RoomHistorySection(
    tracks: List<TrackInfo>,
    accentColor: Color,
    onSaveToPlaylist: (TrackInfo) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SettingsSectionLabel(
            text = "Riwayat Lagu Room (${tracks.size})",
            modifier = Modifier.padding(top = 4.dp),
        )
        SettingsGroupCard {
            tracks.forEachIndexed { index, track ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    if (track.thumbnail.isNotBlank()) {
                        AsyncImage(
                            model = track.thumbnail,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(SettingsBadgeBg),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(SettingsBadgeBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.music_note),
                                contentDescription = null,
                                tint = SettingsTextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            color = SettingsTextPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle =
                            if (track.suggestedBy.isNotBlank()) {
                                "${track.artist} • Request ${track.suggestedBy}"
                            } else {
                                track.artist
                            }
                        Text(
                            text = subtitle,
                            color = SettingsTextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .pressableScale { onSaveToPlaylist(track) }
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.playlist_add),
                            contentDescription = "Simpan ke Playlist",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (index < tracks.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 70.dp)
                            .height(0.5.dp)
                            .background(SettingsDividerColor),
                    )
                }
            }
        }
    }
}

@Composable
private fun CircleActionIcon(
    iconRes: Int,
    tint: Color,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .pressableScale(onClick = onClick)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun JoinCreateRoomSection(
    usernameInput: String,
    onUsernameChange: (String) -> Unit,
    roomCodeInput: String,
    onRoomCodeChange: (String) -> Unit,
    savedUsername: String,
    isJoiningRoom: Boolean,
    isCreatingRoom: Boolean,
    joinErrorMessage: String?,
    waitingForApprovalText: String,
    bringIntoViewRequester: BringIntoViewRequester,
    accentColor: Color,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onFieldFocused: () -> Unit = {},
) {
    val isDark = isSongfyDarkTheme()
    val fieldBg = if (isDark) Color(0xFF141416) else Color.White

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(SettingsCardDark)
            .border(0.6.dp, SettingsDividerColor, RoundedCornerShape(22.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Username input
        OutlinedTextField(
            value = usernameInput,
            onValueChange = onUsernameChange,
            label = { Text(stringResource(R.string.username)) },
            placeholder = { Text(stringResource(R.string.enter_username), color = SettingsTextSecondary) },
            leadingIcon = {
                Icon(
                    painterResource(R.drawable.person),
                    null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp),
                )
            },
            trailingIcon = {
                if (usernameInput.isNotBlank()) {
                    MaterialIconButton(onClick = { onUsernameChange("") }) {
                        Icon(painterResource(R.drawable.close), null, tint = SettingsTextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = SettingsDividerColor,
                    focusedLabelColor = accentColor,
                    cursorColor = accentColor,
                    focusedContainerColor = fieldBg,
                    unfocusedContainerColor = fieldBg,
                    focusedTextColor = SettingsTextPrimary,
                    unfocusedTextColor = SettingsTextPrimary,
                ),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { if (it.isFocused) onFieldFocused() },
        )

        // Room code input
        OutlinedTextField(
            value = roomCodeInput,
            onValueChange = { if (it.length <= 8) onRoomCodeChange(it.uppercase().filter(Char::isLetterOrDigit)) },
            label = { Text(stringResource(R.string.room_code)) },
            placeholder = { Text(stringResource(R.string.enter_room_code), color = SettingsTextSecondary) },
            leadingIcon = {
                Icon(
                    painterResource(R.drawable.group),
                    null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp),
                )
            },
            trailingIcon = {
                if (roomCodeInput.isNotBlank()) {
                    MaterialIconButton(onClick = { onRoomCodeChange("") }) {
                        Icon(painterResource(R.drawable.close), null, tint = SettingsTextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = SettingsDividerColor,
                    focusedLabelColor = accentColor,
                    cursorColor = accentColor,
                    focusedContainerColor = fieldBg,
                    unfocusedContainerColor = fieldBg,
                    focusedTextColor = SettingsTextPrimary,
                    unfocusedTextColor = SettingsTextPrimary,
                ),
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(bringIntoViewRequester)
                .onFocusChanged { if (it.isFocused) onFieldFocused() },
        )

        // Waiting for approval indicator
        AnimatedVisibility(
            visible = isJoiningRoom || isCreatingRoom,
            enter = fadeIn() + slideInVertically(),
            exit = fadeOut() + slideOutVertically(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.14f))
                    .padding(14.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = accentColor,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (isCreatingRoom) stringResource(R.string.creating_room) else waitingForApprovalText,
                    fontSize = 13.5.sp,
                    color = SettingsTextPrimary,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Error message
        AnimatedVisibility(
            visible = joinErrorMessage != null,
            enter = fadeIn() + slideInVertically(),
            exit = fadeOut() + slideOutVertically(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StatusRed.copy(alpha = 0.14f))
                    .padding(14.dp),
            ) {
                Icon(
                    painterResource(R.drawable.error),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = StatusRed,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = joinErrorMessage ?: "",
                    fontSize = 13.5.sp,
                    color = StatusRed,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
            }
        }

        val hasUsername = usernameInput.trim().isNotBlank() || savedUsername.isNotBlank()
        val hasRoomCode = roomCodeInput.length == 8

        AnimatedVisibility(visible = hasUsername && !hasRoomCode) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressableScale(enabled = hasUsername, onClick = onCreateRoom)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.add),
                        contentDescription = null,
                        tint = SettingsBg,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.create_room),
                        color = SettingsBg,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        AnimatedVisibility(visible = hasUsername && hasRoomCode) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressableScale(enabled = hasUsername && hasRoomCode, onClick = onJoinRoom)
                    .clip(RoundedCornerShape(14.dp))
                    .background(StatusGreen)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.login),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.join_room),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun UserActionDialog(
    username: String,
    onKick: () -> Unit,
    onPermanentKick: () -> Unit,
    onTransferOwnership: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accentColor = SettingsTextPrimary

    DefaultDialog(
        onDismiss = onDismiss,
        icon = {
            Icon(
                painter = painterResource(R.drawable.group),
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(26.dp),
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.manage_user),
                    fontWeight = FontWeight.Bold,
                    color = SettingsTextPrimary,
                )
                Text(
                    text = username,
                    fontSize = 14.sp,
                    color = SettingsTextSecondary,
                )
            }
        },
        buttons = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = SettingsTextPrimary),
            ) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            UserActionOptionCard(
                iconRes = R.drawable.crown,
                title = stringResource(R.string.transfer_ownership),
                subtitle = stringResource(R.string.transfer_ownership_desc),
                tint = accentColor,
                containerColor = accentColor.copy(alpha = 0.14f),
                onClick = onTransferOwnership,
            )
            UserActionOptionCard(
                iconRes = R.drawable.close,
                title = stringResource(R.string.kick_user),
                subtitle = stringResource(R.string.kick_user_desc),
                tint = StatusRed,
                containerColor = StatusRed.copy(alpha = 0.14f),
                onClick = onKick,
            )
            UserActionOptionCard(
                iconRes = R.drawable.close,
                title = stringResource(R.string.permanently_kick_user),
                subtitle = stringResource(R.string.permanently_kick_user_desc),
                tint = StatusRed,
                containerColor = SettingsBadgeBg,
                onClick = onPermanentKick,
            )
        }
    }
}

@Composable
private fun UserActionOptionCard(
    iconRes: Int,
    title: String,
    subtitle: String,
    tint: Color,
    containerColor: Color,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .pressableScale(onClick = onClick)
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .padding(14.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = tint,
            )
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                color = SettingsTextSecondary,
            )
        }
    }
}
