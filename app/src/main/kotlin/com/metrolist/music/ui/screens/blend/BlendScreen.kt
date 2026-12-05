/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.blend

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.extensions.toMediaItem
import com.metrolist.music.models.MediaMetadata
import com.metrolist.music.playback.queues.ListQueue
import com.metrolist.music.ui.component.SettingsSubScreenScaffold
import com.metrolist.music.ui.component.applePressScale
import com.songfy.ui.isSongfyDarkTheme

@Composable
fun BlendScreen(
    navController: NavController,
    viewModel: BlendViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current
    val isDark = isSongfyDarkTheme()
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val cardSurface = if (isDark) Color(0xFF16161B) else MaterialTheme.colorScheme.surfaceContainerLow
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)
    val secondaryBtnBg = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.07f)
    val primaryText = MaterialTheme.colorScheme.onSurface
    val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant
    val resultCardBrush = if (isDark) {
        Brush.linearGradient(listOf(Color(0xFF202028), Color(0xFF141419)))
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceContainerHighest,
                MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        )
    }

    SettingsSubScreenScaffold(
        title = "Songfy Blend",
        navController = navController,
    ) {
        // 1. Your Blend Code Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(cardSurface)
                .border(0.75.dp, cardBorder, RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "1. Bagikan Kode Blend Kamu",
                color = primaryText,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Kirim kode ini ke temanmu lewat WhatsApp atau Telegram (tanpa akun/server).",
                color = secondaryText,
                fontSize = 12.5.sp,
            )

            OutlinedTextField(
                value = state.displayName,
                onValueChange = { viewModel.updateDisplayName(it) },
                label = { Text("Namamu") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = secondaryText.copy(alpha = 0.35f),
                    focusedTextColor = primaryText,
                    unfocusedTextColor = primaryText,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            when {
                state.isLoading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 4.dp),
                    ) {
                        CircularProgressIndicator(
                            color = accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Menyiapkan kode Blend dari riwayat lagumu...",
                            color = secondaryText,
                            fontSize = 12.5.sp,
                        )
                    }
                }

                state.myCode.isBlank() -> {
                    Text(
                        text = "Putar beberapa lagu dulu supaya Songfy bisa membuat kode seleramu.",
                        color = secondaryText,
                        fontSize = 12.5.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(secondaryBtnBg)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        if (state.myCode.isNotBlank()) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Songfy Blend", state.myCode))
                            Toast.makeText(context, "Kode Blend disalin!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = state.myCode.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text("Salin Kode", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                }

                Button(
                    onClick = {
                        if (state.myCode.isNotBlank()) {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Yuk bikin Songfy Blend bareng!\n\n${state.myCode}")
                            }
                            context.startActivity(Intent.createChooser(intent, "Bagikan Kode Blend"))
                        }
                    },
                    enabled = state.myCode.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = secondaryBtnBg,
                        contentColor = primaryText,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.share),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Kirim", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 2. Paste Friend's Blend Code Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(cardSurface)
                .border(0.75.dp, cardBorder, RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val pasteInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "2. Gabungkan dengan Teman",
                    color = primaryText,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .applePressScale(pasteInteraction, pressedScale = 0.94f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.12f))
                        .clickable(
                            interactionSource = pasteInteraction,
                            indication = null,
                        ) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                            if (clip.isNotBlank()) viewModel.updatePartnerCode(clip)
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Tempel",
                        color = accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            OutlinedTextField(
                value = state.partnerCodeInput,
                onValueChange = { viewModel.updatePartnerCode(it) },
                placeholder = { Text("Tempel kode SONGFY-BLEND:...") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = secondaryText.copy(alpha = 0.35f),
                    focusedTextColor = primaryText,
                    unfocusedTextColor = primaryText,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            state.error?.let { err ->
                Text(
                    text = err,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.5.sp,
                )
            }

            Button(
                onClick = { viewModel.createBlend() },
                enabled = !state.isBlending && !state.isLoading && state.myCode.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                if (state.isBlending) {
                    CircularProgressIndicator(
                        color = onAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Mencocokkan selera...", fontWeight = FontWeight.Bold)
                } else {
                    Text("Buat Blend Sekarang", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                }
            }
        }

        // 3. Blend Result Card & Track List
        state.blendResult?.let { result ->
            Spacer(Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(resultCardBrush)
                    .border(0.75.dp, cardBorder, RoundedCornerShape(24.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${result.myName} + ${result.partnerName}",
                            color = primaryText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (result.sharedArtists.isNotEmpty()) {
                                "Artis sama: ${result.sharedArtists.take(3).joinToString()}"
                            } else {
                                "${result.tracks.size} lagu gabungan & rekomendasi jembatan"
                            },
                            color = secondaryText,
                            fontSize = 12.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f))
                            .border(1.5.dp, accent.copy(alpha = 0.72f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${result.matchPercent}%",
                                color = primaryText,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Black,
                            )
                            Text(
                                text = "Match",
                                color = secondaryText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            val items = result.tracks.map { item ->
                                MediaMetadata(
                                    id = item.track.id,
                                    title = item.track.t,
                                    artists = listOf(MediaMetadata.Artist(id = null, name = item.track.a)),
                                    duration = -1,
                                    thumbnailUrl = item.track.img,
                                ).toMediaItem()
                            }
                            if (items.isNotEmpty()) {
                                playerConnection?.playQueue(
                                    ListQueue(
                                        title = "Blend · ${result.myName} + ${result.partnerName}",
                                        items = items,
                                    ),
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.play),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Putar Blend", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }

                    Button(
                        onClick = {
                            viewModel.saveBlendAsPlaylist { savedName ->
                                Toast.makeText(context, "Disimpan ke Playlist: $savedName", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = secondaryBtnBg,
                            contentColor = primaryText,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.playlist_add),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Simpan", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(cardSurface)
                    .border(0.75.dp, cardBorder, RoundedCornerShape(20.dp))
                    .padding(vertical = 8.dp),
            ) {
                result.tracks.forEachIndexed { idx, item ->
                    val isSharedHighlight = item.source == BlendSource.BOTH || item.source == BlendSource.BRIDGE
                    val pillBg = if (isSharedHighlight) accent.copy(alpha = 0.16f) else secondaryBtnBg
                    val pillText = if (isSharedHighlight) accent else primaryText.copy(alpha = 0.82f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val items = result.tracks.map { t ->
                                    MediaMetadata(
                                        id = t.track.id,
                                        title = t.track.t,
                                        artists = listOf(MediaMetadata.Artist(id = null, name = t.track.a)),
                                        duration = -1,
                                        thumbnailUrl = t.track.img,
                                    ).toMediaItem()
                                }
                                playerConnection?.playQueue(
                                    ListQueue(
                                        title = "Blend · ${result.myName} + ${result.partnerName}",
                                        items = items,
                                        startIndex = idx,
                                    ),
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            model = item.track.img,
                            contentDescription = item.track.t,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.track.t,
                                color = primaryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.track.a,
                                color = secondaryText,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(pillBg)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = item.source.label,
                                color = pillText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}
