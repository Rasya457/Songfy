/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings.integrations

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.metrolist.music.LocalListenTogetherManager
import com.metrolist.music.R
import com.metrolist.music.constants.ListenTogetherAutoApprovalKey
import com.metrolist.music.constants.ListenTogetherAutoApproveSuggestionsKey
import com.metrolist.music.constants.ListenTogetherSyncVolumeKey
import com.metrolist.music.constants.ListenTogetherUsernameKey
import com.metrolist.music.listentogether.ListenTogetherEvent
import com.metrolist.music.listentogether.RoomRole
import com.metrolist.music.ui.component.DefaultDialog
import com.metrolist.music.ui.component.IconButton
import com.metrolist.music.ui.component.SettingsBg
import com.metrolist.music.ui.component.SettingsCardDark
import com.metrolist.music.ui.component.SettingsDividerColor
import com.metrolist.music.ui.component.SettingsGroupCard
import com.metrolist.music.ui.component.SettingsRowItem
import com.metrolist.music.ui.component.SettingsSectionLabel
import com.metrolist.music.ui.component.SettingsSubScreenScaffold
import com.metrolist.music.ui.component.SettingsTextPrimary
import com.metrolist.music.ui.component.SettingsTextSecondary
import com.metrolist.music.ui.component.SettingsToggleItem
import com.metrolist.music.utils.rememberPreference
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListenTogetherSettings(navController: NavController) {
    val manager = LocalListenTogetherManager.current ?: return
    val context = LocalContext.current
    val cannotEditUsernameInRoomStr = stringResource(R.string.listen_together_cannot_edit_username_in_room)

    val roomState by manager.roomState.collectAsStateWithLifecycle()
    val role by manager.role.collectAsStateWithLifecycle()

    var username by rememberPreference(ListenTogetherUsernameKey, "")
    var autoApprovalJoins by rememberPreference(ListenTogetherAutoApprovalKey, false)
    var autoApproveSuggestions by rememberPreference(ListenTogetherAutoApproveSuggestionsKey, false)
    var syncHostVolume by rememberPreference(ListenTogetherSyncVolumeKey, true)

    var showUsernameDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        manager.events.collectLatest { event ->
            when (event) {
                is ListenTogetherEvent.JoinApproved -> {
                    Toast.makeText(context, "Joined room: ${event.roomCode}", Toast.LENGTH_SHORT).show()
                }

                is ListenTogetherEvent.JoinRejected -> {
                    Toast.makeText(context, "Join rejected: ${event.reason}", Toast.LENGTH_SHORT).show()
                }

                is ListenTogetherEvent.JoinRequestReceived -> {
                    Toast.makeText(context, "${event.username} wants to join", Toast.LENGTH_SHORT).show()
                }

                is ListenTogetherEvent.Kicked -> {
                    Toast.makeText(context, "Kicked: ${event.reason}", Toast.LENGTH_SHORT).show()
                }

                is ListenTogetherEvent.ConnectionError -> {
                    Toast.makeText(context, "Connection error: ${event.error}", Toast.LENGTH_SHORT).show()
                }

                is ListenTogetherEvent.ServerError -> {
                    Toast.makeText(context, "Error: ${event.message}", Toast.LENGTH_SHORT).show()
                }

                else -> {}
            }
        }
    }

    if (showUsernameDialog) {
        var tempUsername by rememberSaveable(showUsernameDialog) { mutableStateOf(username) }
        val accentColor = SettingsTextPrimary

        DefaultDialog(
            onDismiss = { showUsernameDialog = false },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.person),
                    contentDescription = null,
                    tint = accentColor,
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.listen_together_username),
                    fontWeight = FontWeight.Bold,
                    color = SettingsTextPrimary,
                )
            },
            buttons = {
                TextButton(
                    onClick = {
                        username = ""
                        showUsernameDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = SettingsTextSecondary),
                ) {
                    Text(stringResource(R.string.reset))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        username = tempUsername.trim()
                        showUsernameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SettingsTextPrimary,
                        contentColor = SettingsBg,
                    ),
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        ) {
            OutlinedTextField(
                value = tempUsername,
                onValueChange = { tempUsername = it },
                label = { Text(stringResource(R.string.listen_together_username)) },
                leadingIcon = {
                    Icon(painterResource(R.drawable.person), contentDescription = null, tint = accentColor)
                },
                trailingIcon = {
                    if (tempUsername.isNotBlank()) {
                        IconButton(onClick = { tempUsername = "" }, onLongClick = {}) {
                            Icon(painterResource(R.drawable.close), contentDescription = null)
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
        }
    }

    val isGuestInRoom = roomState != null && role == RoomRole.GUEST

    SettingsSubScreenScaffold(
        title = stringResource(R.string.listen_together),
        navController = navController,
    ) {
        // Active room banner if currently connected to a session
        roomState?.let { activeRoom ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SettingsCardDark)
                    .border(0.6.dp, Color(0xFF34C759).copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Icon(
                    painter = painterResource(if (role == RoomRole.HOST) R.drawable.crown else R.drawable.group),
                    contentDescription = null,
                    tint = Color(0xFF34C759),
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (role == RoomRole.HOST) "Sedang menjadi Host" else "Sedang bergabung di Room",
                        color = SettingsTextPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Kode Room: ${activeRoom.roomCode}",
                        color = SettingsTextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.5.sp,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        SettingsSectionLabel(
            text = "Profil",
            modifier = Modifier.padding(top = 4.dp),
        )
        SettingsGroupCard {
            SettingsRowItem(
                title = stringResource(R.string.listen_together_username),
                subtitle = username.ifEmpty { stringResource(R.string.not_set) },
                icon = painterResource(R.drawable.person),
                showDivider = false,
                onClick = {
                    if (roomState == null) {
                        showUsernameDialog = true
                    } else {
                        Toast.makeText(context, cannotEditUsernameInRoomStr, Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }

        SettingsSectionLabel(text = "Audio & Sinkronisasi")
        SettingsGroupCard {
            SettingsToggleItem(
                title = stringResource(R.string.listen_together_sync_volume),
                subtitle = stringResource(R.string.listen_together_sync_volume_desc),
                icon = painterResource(R.drawable.volume_up),
                checked = syncHostVolume,
                onCheckedChange = { syncHostVolume = it },
                showDivider = false,
            )
        }

        SettingsSectionLabel(text = "Kontrol Host")
        SettingsGroupCard {
            SettingsToggleItem(
                title = stringResource(R.string.listen_together_auto_approval_joins),
                subtitle = stringResource(R.string.listen_together_auto_approval_joins_desc),
                icon = painterResource(R.drawable.group_add),
                checked = autoApprovalJoins,
                onCheckedChange = { autoApprovalJoins = it },
                enabled = !isGuestInRoom,
                showDivider = true,
            )
            SettingsToggleItem(
                title = stringResource(R.string.listen_together_auto_approval_suggestions),
                subtitle = stringResource(R.string.listen_together_auto_approval_suggestions_desc),
                icon = painterResource(R.drawable.queue_music),
                checked = autoApproveSuggestions,
                onCheckedChange = { autoApproveSuggestions = it },
                enabled = !isGuestInRoom,
                showDivider = false,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
